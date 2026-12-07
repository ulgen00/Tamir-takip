// Cihazio online sistem sunucusu (Cloudflare Worker + D1)
//
// İşletme sahibi uygulamadan e-postayla kaydolur, e-postasına gelen kodla doğrular. Çalışanları e-postayla davet eder;
// çalışan e-postasına gelen davet koduyla kendi şifresini belirler. Herkes e-posta ve şifreyle girer.
// Şifre unutulursa e-postaya gelen kodla yenilenir. Mailler Brevo ile gönderilir (BREVO_KEY gizli anahtar, MAIL_FROM gönderici).
// Kayıtlar (tamir, kasa, alım-satım, stok...) kayıt kayıt eşitlenir: istemci değişenleri gönderir, sunucu her
// değişikliğe işletme içinde artan bir numara (seq) verir, istemci "şu numaradan sonrasını ver" diye çeker.
// Aynı kayıt iki yerden değişirse sunucuya son ulaşan geçerli olur.

import { testPage, testGone } from "./test-sayfasi.js";
import { sitePage, siteImage } from "./site.js";
import { statusHtml, statusGone, trackForm } from "./durum-sayfasi.js";

const ITER = 100000;                       // PBKDF2 tur sayısı (Workers'ın izin verdiği en yüksek değer)
const SESSION_DAYS = 90;
const COLLS = new Set(["repairs", "tx", "phones", "stock", "stockLog", "tac", "cari", "cariLog", "prices", "services", "techs", "contacts"]);
const MAX_CHANGES = 500;                   // tek istekte gönderilebilecek değişiklik
const MAX_DATA = 64 * 1024;                // tek kaydın en büyük boyu (bayt)
const PULL_LIMIT = 2000;                   // tek yanıtta dönen kayıt
const CODE_MIN = { verify: 30, reset: 30, invite: 7 * 24 * 60 };   // kodların geçerlilik süresi (dakika)
const CODE_TRIES = 5;                      // bir kod için en fazla deneme
const RESEND_SEC = 60;                     // aynı adrese iki kod arasında en az bekleme

const enc = new TextEncoder();
const now = () => Date.now();
const hex = (buf) => [...new Uint8Array(buf)].map((b) => b.toString(16).padStart(2, "0")).join("");
const rand = (n) => { const a = new Uint8Array(n); crypto.getRandomValues(a); return a; };
const newId = () => hex(rand(12));

async function sha256(s) { return hex(await crypto.subtle.digest("SHA-256", enc.encode(s))); }
async function pbkdf2(password, saltHex, iter) {
  const key = await crypto.subtle.importKey("raw", enc.encode(password), "PBKDF2", false, ["deriveBits"]);
  const salt = new Uint8Array(saltHex.match(/../g).map((h) => parseInt(h, 16)));
  return hex(await crypto.subtle.deriveBits({ name: "PBKDF2", hash: "SHA-256", salt, iterations: iter }, key, 256));
}
function sameStr(a, b) {                   // sabit sürede karşılaştırma
  if (a.length !== b.length) return false;
  let r = 0; for (let i = 0; i < a.length; i++) r |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return r === 0;
}

const CORS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, PUT, DELETE, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type, Authorization",
};
const json = (o, status = 200) => new Response(JSON.stringify(o), { status, headers: { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store", ...CORS } });
const fail = (msg, status = 400) => json({ error: msg }, status);

const EMAIL_RE = /^[^\s@]{1,64}@[^\s@]+\.[^\s@]{2,}$/;
function cleanEmail(e) { return String(e ?? "").trim().toLowerCase(); }
function checkPassword(p) {
  if (typeof p !== "string" || p.length < 6) return "Şifre en az 6 karakter olmalı.";
  if (p.length > 128) return "Şifre çok uzun.";
  return null;
}

async function body(req) { try { return await req.json(); } catch { return null; } }

// ---- E-posta ----
function esc(s) { return String(s).replace(/[&<>"]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[c])); }
function mailText(purpose, code, shopName) {
  const shop = shopName || "Cihazio";
  if (purpose === "invite") return {
    subject: `${shop} sizi Cihazio'ya davet etti`,
    lines: [`${shop} işletmesi sizi Cihazio uygulamasına çalışan olarak ekledi.`,
      `Uygulamada giriş ekranındaki "Şifremi unuttum / Davet kodum var" bağlantısına dokunun, bu e-posta adresini ve aşağıdaki kodu yazıp kendi şifrenizi belirleyin.`,
      `Kod 7 gün geçerlidir.`],
  };
  if (purpose === "reset") return {
    subject: "Cihazio şifre yenileme kodu",
    lines: ["Şifrenizi yenilemek için uygulamaya aşağıdaki kodu yazın.", "Kod 30 dakika geçerlidir. Bu isteği siz yapmadıysanız bu e-postayı dikkate almayın."],
  };
  return {
    subject: "Cihazio e-posta doğrulama kodu",
    lines: [`${shop} hesabınızı doğrulamak için uygulamaya aşağıdaki kodu yazın.`, "Kod 30 dakika geçerlidir. Bu kaydı siz yapmadıysanız bu e-postayı dikkate almayın."],
  };
}
/** Maili gönderir. Testte env.sendMail kullanılır; gerçekte Brevo. */
async function sendMail(env, to, purpose, code, shopName) {
  const m = mailText(purpose, code, shopName);
  if (env.sendMail) return env.sendMail({ to, purpose, code, subject: m.subject });
  if (!env.BREVO_KEY || !env.MAIL_FROM) throw new Error("mail-ayarsiz");
  const html = `<div style="font-family:Arial,sans-serif;font-size:15px;color:#2b211b">${m.lines.slice(0, 1).map((l) => `<p>${esc(l)}</p>`).join("")}
    <p style="font-size:30px;font-weight:bold;letter-spacing:6px;margin:18px 0">${code}</p>${m.lines.slice(1).map((l) => `<p style="color:#6b5b50">${esc(l)}</p>`).join("")}</div>`;
  const r = await fetch("https://api.brevo.com/v3/smtp/email", {
    method: "POST",
    headers: { "api-key": env.BREVO_KEY, "Content-Type": "application/json", Accept: "application/json" },
    body: JSON.stringify({
      sender: { name: env.MAIL_NAME || "Cihazio", email: env.MAIL_FROM }, to: [{ email: to }], subject: m.subject,
      htmlContent: html, textContent: m.lines[0] + "\n\nKod: " + code + "\n\n" + m.lines.slice(1).join("\n"),
    }),
  });
  if (!r.ok) throw new Error("brevo " + r.status + " " + (await r.text()).slice(0, 200));
}
const codeHash = (email, purpose, code) => sha256(`${purpose}:${email}:${code}`);

/** Yeni kod üretip mailler. Çok sık istenirse hata metni döner. */
async function issueCode(env, email, purpose, shopName) {
  const old = await env.DB.prepare("SELECT sent_at FROM codes WHERE email = ? AND purpose = ?").bind(email, purpose).first();
  if (old && now() - old.sent_at < RESEND_SEC * 1000) return `Yeni kod için ${Math.ceil((RESEND_SEC * 1000 - (now() - old.sent_at)) / 1000)} saniye bekleyin.`;
  const code = String(100000 + (new Uint32Array(rand(4).buffer)[0] % 900000));
  await env.DB.prepare("INSERT INTO codes (email, purpose, code_hash, expires, tries, sent_at) VALUES (?, ?, ?, ?, 0, ?) ON CONFLICT (email, purpose) DO UPDATE SET code_hash = excluded.code_hash, expires = excluded.expires, tries = 0, sent_at = excluded.sent_at")
    .bind(email, purpose, await codeHash(email, purpose, code), now() + CODE_MIN[purpose] * 60000, now()).run();
  try { await sendMail(env, email, purpose, code, shopName); } catch (e) {
    console.error(e);
    await env.DB.prepare("DELETE FROM codes WHERE email = ? AND purpose = ?").bind(email, purpose).run();
    return "E-posta gönderilemedi. Adresi kontrol edip biraz sonra tekrar deneyin.";
  }
  return null;
}
/** Kodu kontrol eder; doğruysa siler. Hata metni ya da null döner. */
async function useCode(env, email, purposes, code) {
  for (const purpose of purposes) {
    const c = await env.DB.prepare("SELECT * FROM codes WHERE email = ? AND purpose = ?").bind(email, purpose).first();
    if (!c) continue;
    if (c.expires < now() || c.tries >= CODE_TRIES) continue;
    if (sameStr(await codeHash(email, purpose, String(code ?? "").trim()), c.code_hash)) {
      await env.DB.prepare("DELETE FROM codes WHERE email = ? AND purpose = ?").bind(email, purpose).run();
      return null;
    }
    await env.DB.prepare("UPDATE codes SET tries = tries + 1 WHERE email = ? AND purpose = ?").bind(email, purpose).run();
    return c.tries + 1 >= CODE_TRIES ? "Çok fazla hatalı kod girildi. Yeni kod isteyin." : "Kod hatalı.";
  }
  return "Kodun süresi dolmuş ya da kod yok. Yeni kod isteyin.";
}
async function shopNameOf(env, shopId) { return (await env.DB.prepare("SELECT name FROM shops WHERE id = ?").bind(shopId).first())?.name ?? ""; }

/** Oturum açar: rastgele anahtar istemciye, özeti veritabanına */
async function startSession(env, user, device) {
  const token = hex(rand(32));
  const t = now();
  await env.DB.prepare("INSERT INTO sessions (token_hash, user_id, shop_id, created, last_used, expires, device) VALUES (?, ?, ?, ?, ?, ?, ?)")
    .bind(await sha256(token), user.id, user.shop_id, t, t, t + SESSION_DAYS * 86400000, String(device ?? "").slice(0, 80)).run();
  return token;
}

/** Saklanan yetki metni → nesne (boş/bozuksa {} = varsayılanlar) */
function permsOf(t) { try { const o = JSON.parse(t || "{}"); return o && typeof o === "object" && !Array.isArray(o) ? o : {}; } catch { return {}; } }

const BRANCH_RE = /^[a-z0-9]{3,24}$/;
/** Kullanıcının erişebildiği mağazalar [{id, name}]: sahip hepsi; çalışan kendi listesi (boşsa yalnızca "ana") */
async function branchesFor(env, shopId, role, branchesText) {
  const all = (await env.DB.prepare("SELECT id, name FROM branches WHERE shop_id = ? ORDER BY (id = 'ana') DESC, created").bind(shopId).all()).results;
  if (role === "owner") return all;
  let mine; try { mine = JSON.parse(branchesText || "[]"); } catch { mine = []; }
  if (!Array.isArray(mine) || !mine.length) mine = ["ana"];
  return all.filter((b) => mine.includes(b.id));
}

async function whoami(env, shopId, userId) {
  const u = await env.DB.prepare("SELECT u.id, u.email, u.name, u.role, u.perms, u.branches, s.id AS shop_id, s.name AS shop_name FROM users u JOIN shops s ON s.id = u.shop_id WHERE u.id = ?").bind(userId).first();
  return {
    user: { id: u.id, email: u.email, name: u.name, role: u.role, perms: permsOf(u.perms), branches: await branchesFor(env, u.shop_id, u.role, u.branches) },
    shop: { id: u.shop_id, name: u.shop_name },
  };
}
async function signedIn(env, u, device) { return json({ token: await startSession(env, u, device), ...(await whoami(env, u.shop_id, u.id)) }); }

/** Authorization: Bearer <anahtar> → oturum; süresi dolmamışsa kullanıcı bilgisi */
async function auth(req, env) {
  const h = req.headers.get("Authorization") || "";
  const m = h.match(/^Bearer ([0-9a-f]{64})$/);
  if (!m) return null;
  const th = await sha256(m[1]);
  const s = await env.DB.prepare("SELECT s.token_hash, s.user_id, s.shop_id, s.last_used, s.expires, u.role, u.email, u.perms, u.branches FROM sessions s JOIN users u ON u.id = s.user_id WHERE s.token_hash = ?").bind(th).first();
  if (!s || s.expires < now()) return null;
  // Kullanıldıkça süre uzar (günde en fazla bir yazma)
  if (now() - s.last_used > 86400000) {
    await env.DB.prepare("UPDATE sessions SET last_used = ?, expires = ? WHERE token_hash = ?").bind(now(), now() + SESSION_DAYS * 86400000, th).run();
  }
  return s;
}

/** Kayıt: işletme ve doğrulanmamış sahip hesabı açılır, e-postaya kod gider. Giriş kod doğrulanınca olur. */
async function register(req, env) {
  const b = await body(req); if (!b) return fail("Geçersiz istek.");
  const shopName = String(b.shopName ?? "").trim().slice(0, 60);
  const email = cleanEmail(b.email);
  if (!shopName) return fail("İşletme adını yazın.");
  if (!EMAIL_RE.test(email) || email.length > 120) return fail("Geçerli bir e-posta adresi yazın.");
  const pe = checkPassword(b.password); if (pe) return fail(pe);
  const old = await env.DB.prepare("SELECT id, shop_id, role, verified FROM users WHERE email = ?").bind(email).first();
  if (old && old.verified) return fail("Bu e-postayla zaten bir hesap var. Giriş yapın ya da şifrenizi yenileyin.", 409);
  if (old && old.role !== "owner") return fail("Bu e-posta bir işletmeye çalışan olarak davet edilmiş. Giriş ekranında “Davet kodum var” ile şifrenizi belirleyin.", 409);
  if (old) {
    // Doğrulanmamış eski kayıt (ör. yanlış yazılmış ya da yarım kalmış): yerine yenisi açılır
    await env.DB.batch([
      env.DB.prepare("DELETE FROM sessions WHERE shop_id = ?").bind(old.shop_id),
      env.DB.prepare("DELETE FROM users WHERE shop_id = ?").bind(old.shop_id),
      env.DB.prepare("DELETE FROM records WHERE shop_id = ?").bind(old.shop_id),
      env.DB.prepare("DELETE FROM meta WHERE shop_id = ?").bind(old.shop_id),
      env.DB.prepare("DELETE FROM branches WHERE shop_id = ?").bind(old.shop_id),
      env.DB.prepare("DELETE FROM shops WHERE id = ?").bind(old.shop_id),
      env.DB.prepare("DELETE FROM codes WHERE email = ?").bind(email),
    ]);
  }
  const shopId = newId(), userId = newId(), salt = hex(rand(16)), t = now();
  const hash = await pbkdf2(b.password, salt, ITER);
  try {
    await env.DB.batch([
      env.DB.prepare("INSERT INTO shops (id, name, created) VALUES (?, ?, ?)").bind(shopId, shopName, t),
      env.DB.prepare("INSERT INTO meta (shop_id, seq) VALUES (?, 0)").bind(shopId),
      env.DB.prepare("INSERT INTO branches (shop_id, id, name, created) VALUES (?, 'ana', 'Merkez', ?)").bind(shopId, t),
      env.DB.prepare("INSERT INTO users (id, shop_id, email, name, role, hash, salt, iter, verified, created) VALUES (?, ?, ?, ?, 'owner', ?, ?, ?, 0, ?)")
        .bind(userId, shopId, email, String(b.name ?? "").trim().slice(0, 60), hash, salt, ITER, t),
    ]);
  } catch (e) {
    if (String(e).includes("UNIQUE")) return fail("Bu e-postayla zaten bir hesap var.", 409);
    throw e;
  }
  const err = await issueCode(env, email, "verify", shopName);
  if (err) return fail(err, 502);
  return json({ needVerify: true, email });
}

/** E-posta doğrulama: kod doğruysa hesap açılır ve giriş yapılır */
async function verify(req, env) {
  const b = await body(req); if (!b) return fail("Geçersiz istek.");
  const email = cleanEmail(b.email);
  const u = await env.DB.prepare("SELECT * FROM users WHERE email = ?").bind(email).first();
  if (!u) return fail("Hesap bulunamadı.", 404);
  if (u.verified) return fail("Bu hesap zaten doğrulanmış. Giriş yapın.", 409);
  const ce = await useCode(env, email, ["verify"], b.code); if (ce) return fail(ce, 400);
  await env.DB.prepare("UPDATE users SET verified = 1 WHERE id = ?").bind(u.id).run();
  return signedIn(env, u, b.device);
}

/** Kodu tekrar gönder: purpose verify (doğrulanmamış hesap) ya da reset (şifremi unuttum / davet) */
async function sendCode(req, env) {
  const b = await body(req); if (!b) return fail("Geçersiz istek.");
  const email = cleanEmail(b.email);
  if (!EMAIL_RE.test(email)) return fail("Geçerli bir e-posta adresi yazın.");
  const u = await env.DB.prepare("SELECT * FROM users WHERE email = ?").bind(email).first();
  if (b.purpose === "verify") {
    if (!u || u.verified || !u.hash) return json({ ok: true });
    const err = await issueCode(env, email, "verify", await shopNameOf(env, u.shop_id));
    return err ? fail(err, 429) : json({ ok: true });
  }
  // Şifremi unuttum: hesap yoksa da aynı yanıt (kayıtlı e-postalar tahmin edilemesin)
  if (!u) return json({ ok: true });
  const err = await issueCode(env, email, "reset", await shopNameOf(env, u.shop_id));
  return err ? fail(err, 429) : json({ ok: true });
}

/** Kodla yeni şifre (şifremi unuttum ve çalışan daveti); e-posta da doğrulanmış olur, diğer oturumlar kapanır */
async function resetWithCode(req, env) {
  const b = await body(req); if (!b) return fail("Geçersiz istek.");
  const email = cleanEmail(b.email);
  const pe = checkPassword(b.password); if (pe) return fail(pe);
  const u = await env.DB.prepare("SELECT * FROM users WHERE email = ?").bind(email).first();
  if (!u) return fail("Kodun süresi dolmuş ya da kod yok. Yeni kod isteyin.", 400);
  const ce = await useCode(env, email, ["reset", "invite"], b.code); if (ce) return fail(ce, 400);
  const salt = hex(rand(16));
  await env.DB.batch([
    env.DB.prepare("UPDATE users SET hash = ?, salt = ?, iter = ?, verified = 1, fails = 0, locked_until = 0 WHERE id = ?").bind(await pbkdf2(b.password, salt, ITER), salt, ITER, u.id),
    env.DB.prepare("DELETE FROM sessions WHERE user_id = ?").bind(u.id),
  ]);
  return signedIn(env, u, b.device);
}

async function login(req, env) {
  const b = await body(req); if (!b) return fail("Geçersiz istek.");
  const email = cleanEmail(b.email);
  const u = await env.DB.prepare("SELECT * FROM users WHERE email = ?").bind(email).first();
  if (u && u.locked_until > now()) return fail("Çok fazla hatalı deneme. Birkaç dakika sonra tekrar deneyin.", 429);
  // Hesap yoksa (ya da davet edilip şifre belirlenmemişse) da aynı sürede yanıt ver
  const has = u && u.hash;
  const hash = await pbkdf2(String(b.password ?? ""), has ? u.salt : "00".repeat(16), has ? u.iter : ITER);
  if (!has || !sameStr(hash, u.hash)) {
    if (has) {
      const fails = u.fails + 1;
      await env.DB.prepare("UPDATE users SET fails = ?, locked_until = ? WHERE id = ?").bind(fails >= 10 ? 0 : fails, fails >= 10 ? now() + 15 * 60000 : 0, u.id).run();
    }
    return fail("E-posta ya da şifre hatalı.", 401);
  }
  if (u.fails) await env.DB.prepare("UPDATE users SET fails = 0 WHERE id = ?").bind(u.id).run();
  if (!u.verified) {
    // Doğrulanmamış hesap: yeni kod gönderilir (çok sıksa eski kod geçerli kalır)
    await issueCode(env, email, "verify", await shopNameOf(env, u.shop_id));
    return json({ error: "E-posta adresiniz henüz doğrulanmadı. E-postanıza gelen kodu yazın.", needVerify: true, email }, 403);
  }
  return signedIn(env, u, b.device);
}

async function changePassword(req, env, s) {
  const b = await body(req); if (!b) return fail("Geçersiz istek.");
  const u = await env.DB.prepare("SELECT * FROM users WHERE id = ?").bind(s.user_id).first();
  if (!sameStr(await pbkdf2(String(b.old ?? ""), u.salt, u.iter), u.hash)) return fail("Şu anki şifre hatalı.", 401);
  const pe = checkPassword(b.new); if (pe) return fail(pe);
  const salt = hex(rand(16));
  await env.DB.batch([
    env.DB.prepare("UPDATE users SET hash = ?, salt = ?, iter = ? WHERE id = ?").bind(await pbkdf2(b.new, salt, ITER), salt, ITER, u.id),
    // Diğer cihazlardaki oturumlar kapanır, bu cihazınki kalır
    env.DB.prepare("DELETE FROM sessions WHERE user_id = ? AND token_hash != ?").bind(u.id, s.token_hash),
  ]);
  return json({ ok: true });
}

async function listUsers(env, s) {
  const r = await env.DB.prepare("SELECT id, email, name, role, verified, perms, branches, created FROM users WHERE shop_id = ? ORDER BY (role = 'owner') DESC, created").bind(s.shop_id).all();
  const users = [];
  for (const u of r.results) users.push({ ...u, verified: !!u.verified, perms: permsOf(u.perms), branches: (await branchesFor(env, s.shop_id, u.role, u.branches)).map((b) => b.id) });
  return json({ users });
}

/** Sahip, çalışanın yetkilerini değiştirir: { perms: { anahtar: true/false } } */
async function setPerms(req, env, s, id) {
  if (s.role !== "owner") return fail("Bu işlemi yalnızca işletme sahibi yapabilir.", 403);
  const b = await body(req); if (!b || !b.perms || typeof b.perms !== "object" || Array.isArray(b.perms)) return fail("Geçersiz istek.");
  const keys = Object.keys(b.perms);
  if (keys.length > 60 || keys.some((k) => !/^[a-z_]{2,30}$/.test(k) || typeof b.perms[k] !== "boolean")) return fail("Geçersiz yetki.");
  const u = await env.DB.prepare("SELECT id, role FROM users WHERE id = ? AND shop_id = ?").bind(id, s.shop_id).first();
  if (!u) return fail("Kullanıcı bulunamadı.", 404);
  if (u.role === "owner") return fail("İşletme sahibinin yetkileri değiştirilemez.");
  await env.DB.prepare("UPDATE users SET perms = ? WHERE id = ?").bind(JSON.stringify(b.perms), id).run();
  return json({ ok: true, perms: b.perms });
}

/** Çalışan daveti: hesap şifresiz açılır, e-postasına davet kodu gider */
async function addUser(req, env, s) {
  if (s.role !== "owner") return fail("Bu işlemi yalnızca işletme sahibi yapabilir.", 403);
  const b = await body(req); if (!b) return fail("Geçersiz istek.");
  const email = cleanEmail(b.email);
  if (!EMAIL_RE.test(email) || email.length > 120) return fail("Geçerli bir e-posta adresi yazın.");
  if (await env.DB.prepare("SELECT 1 FROM users WHERE email = ?").bind(email).first()) return fail("Bu e-postayla zaten bir hesap var.", 409);
  // İsteğe bağlı: katıldığı andan geçerli yetkiler ve mağazalar
  let perms = {};
  if (b.perms !== undefined) {
    if (!b.perms || typeof b.perms !== "object" || Array.isArray(b.perms)) return fail("Geçersiz yetki.");
    const keys = Object.keys(b.perms);
    if (keys.length > 60 || keys.some((k) => !/^[a-z_]{2,30}$/.test(k) || typeof b.perms[k] !== "boolean")) return fail("Geçersiz yetki.");
    perms = b.perms;
  }
  let branches = [];
  if (b.branches !== undefined) {
    if (!Array.isArray(b.branches) || b.branches.some((x) => typeof x !== "string" || !BRANCH_RE.test(x))) return fail("Geçersiz mağaza.");
    const all = (await env.DB.prepare("SELECT id FROM branches WHERE shop_id = ?").bind(s.shop_id).all()).results.map((x) => x.id);
    branches = [...new Set(b.branches)].filter((x) => all.includes(x));
    if (!branches.length) return fail("En az bir mağaza seçin.");
  }
  const id = newId(), name = String(b.name ?? "").trim().slice(0, 60);
  await env.DB.prepare("INSERT INTO users (id, shop_id, email, name, role, verified, perms, branches, created) VALUES (?, ?, ?, ?, 'staff', 0, ?, ?, ?)")
    .bind(id, s.shop_id, email, name, Object.keys(perms).length ? JSON.stringify(perms) : "", branches.length ? JSON.stringify(branches) : "", now()).run();
  const err = await issueCode(env, email, "invite", await shopNameOf(env, s.shop_id));
  if (err) { await env.DB.prepare("DELETE FROM users WHERE id = ?").bind(id).run(); return fail(err, 502); }
  return json({ user: { id, email, name, role: "staff", verified: false, perms, branches: branches.length ? branches : ["ana"] } });
}

/** Daveti tekrar gönder (şifresini henüz belirlememiş çalışan) */
async function reinvite(env, s, id) {
  if (s.role !== "owner") return fail("Bu işlemi yalnızca işletme sahibi yapabilir.", 403);
  const u = await env.DB.prepare("SELECT * FROM users WHERE id = ? AND shop_id = ?").bind(id, s.shop_id).first();
  if (!u) return fail("Kullanıcı bulunamadı.", 404);
  if (u.hash) return fail("Bu kişi şifresini belirlemiş; şifresini unuttuysa giriş ekranından yenileyebilir.");
  const err = await issueCode(env, u.email, "invite", await shopNameOf(env, s.shop_id));
  return err ? fail(err, 429) : json({ ok: true });
}

async function deleteUser(env, s, id) {
  if (s.role !== "owner") return fail("Bu işlemi yalnızca işletme sahibi yapabilir.", 403);
  if (id === s.user_id) return fail("Kendi hesabınızı silemezsiniz.");
  const u = await env.DB.prepare("SELECT id, email FROM users WHERE id = ? AND shop_id = ?").bind(id, s.shop_id).first();
  if (!u) return fail("Kullanıcı bulunamadı.", 404);
  await env.DB.batch([
    env.DB.prepare("DELETE FROM sessions WHERE user_id = ?").bind(id),
    env.DB.prepare("DELETE FROM codes WHERE email = ?").bind(u.email),
    env.DB.prepare("DELETE FROM users WHERE id = ?").bind(id),
  ]);
  return json({ ok: true });
}

/** Kayıtları yazar: rows [{b: mağaza, c: koleksiyon, i: kimlik, d: JSON metni ya da null}]. Sayaç ve kayıtlar tek işlemde. */
async function writeRows(env, shopId, who, rows) {
  if (!rows.length) return;
  const n = rows.length;
  await env.DB.batch([
    env.DB.prepare("UPDATE meta SET seq = seq + ? WHERE shop_id = ?").bind(n, shopId),
    env.DB.prepare(
      `INSERT INTO records (shop_id, branch, coll, id, data, deleted, seq, updated_by, updated_at)
       SELECT ?1, j.value ->> 'b', j.value ->> 'c', j.value ->> 'i', j.value ->> 'd', (j.value ->> 'd') IS NULL,
              (SELECT seq FROM meta WHERE shop_id = ?1) - ?2 + j.key + 1, ?3, ?4
       FROM json_each(?5) AS j WHERE true
       ON CONFLICT (shop_id, branch, coll, id) DO UPDATE SET data = excluded.data, deleted = excluded.deleted, seq = excluded.seq,
         updated_by = excluded.updated_by, updated_at = excluded.updated_at`
    ).bind(shopId, n, who, now(), JSON.stringify(rows)),
  ]);
}

// ---- Mağazalar ----
const ownerOnly = (s) => s.role !== "owner" ? fail("Bu işlemi yalnızca işletme sahibi yapabilir.", 403) : null;
async function listBranches(env, s) { return json({ branches: await branchesFor(env, s.shop_id, s.role, s.branches) }); }
async function addBranch(req, env, s) {
  const no = ownerOnly(s); if (no) return no;
  const b = await body(req); const name = String(b?.name ?? "").trim().slice(0, 40);
  if (!name) return fail("Mağaza adını yazın.");
  const count = (await env.DB.prepare("SELECT count(*) n FROM branches WHERE shop_id = ?").bind(s.shop_id).first()).n;
  if (count >= 50) return fail("En fazla 50 mağaza açılabilir.");
  const id = newId();
  await env.DB.prepare("INSERT INTO branches (shop_id, id, name, created) VALUES (?, ?, ?, ?)").bind(s.shop_id, id, name, now()).run();
  return json({ branch: { id, name } });
}
async function renameBranch(req, env, s, id) {
  const no = ownerOnly(s); if (no) return no;
  const b = await body(req); const name = String(b?.name ?? "").trim().slice(0, 40);
  if (!name) return fail("Mağaza adını yazın.");
  const r = await env.DB.prepare("UPDATE branches SET name = ? WHERE shop_id = ? AND id = ?").bind(name, s.shop_id, id).run();
  if (!r.meta?.changes && !r.changes) return fail("Mağaza bulunamadı.", 404);
  return json({ ok: true });
}
async function deleteBranch(env, s, id) {
  const no = ownerOnly(s); if (no) return no;
  if (id === "ana") return fail("Merkez mağaza silinemez; adını değiştirebilirsiniz.");
  if (!await env.DB.prepare("SELECT 1 FROM branches WHERE shop_id = ? AND id = ?").bind(s.shop_id, id).first()) return fail("Mağaza bulunamadı.", 404);
  const left = (await env.DB.prepare("SELECT count(*) n FROM records WHERE shop_id = ? AND branch = ? AND deleted = 0").bind(s.shop_id, id).first()).n;
  if (left > 0) return fail(`Bu mağazada ${left} kayıt var. Mağazayı silmek için önce kayıtlarını silin.`);
  await env.DB.batch([
    env.DB.prepare("DELETE FROM records WHERE shop_id = ? AND branch = ?").bind(s.shop_id, id),
    env.DB.prepare("DELETE FROM branches WHERE shop_id = ? AND id = ?").bind(s.shop_id, id),
  ]);
  return json({ ok: true });
}
async function setUserBranches(req, env, s, id) {
  const no = ownerOnly(s); if (no) return no;
  const b = await body(req);
  if (!b || !Array.isArray(b.branches) || !b.branches.length || b.branches.some((x) => typeof x !== "string" || !BRANCH_RE.test(x))) return fail("En az bir mağaza seçin.");
  const all = (await env.DB.prepare("SELECT id FROM branches WHERE shop_id = ?").bind(s.shop_id).all()).results.map((x) => x.id);
  const list = [...new Set(b.branches)].filter((x) => all.includes(x));
  if (!list.length) return fail("En az bir mağaza seçin.");
  const u = await env.DB.prepare("SELECT id, role FROM users WHERE id = ? AND shop_id = ?").bind(id, s.shop_id).first();
  if (!u) return fail("Kullanıcı bulunamadı.", 404);
  if (u.role === "owner") return fail("İşletme sahibi bütün mağazalara erişir.");
  await env.DB.prepare("UPDATE users SET branches = ? WHERE id = ?").bind(JSON.stringify(list), id).run();
  return json({ ok: true, branches: list });
}

/** Tüm mağazalar toplu özet (ay): gelir, gider, açık tamir sayısı */
async function summary(url, env, s) {
  const no = ownerOnly(s); if (no) return no;
  const month = url.searchParams.get("month") || "";
  if (!/^\d{4}-\d{2}$/.test(month)) return fail("Ay YYYY-AA biçiminde olmalı.");
  const branches = await branchesFor(env, s.shop_id, s.role, "");
  const money = (await env.DB.prepare(
    `SELECT branch, json_extract(data, '$.type') AS type, sum(json_extract(data, '$.amt')) AS total FROM records
     WHERE shop_id = ? AND coll = 'tx' AND deleted = 0 AND json_extract(data, '$.date') LIKE ? GROUP BY branch, type`).bind(s.shop_id, month + "%").all()).results;
  const open = (await env.DB.prepare(
    `SELECT branch, count(*) AS n FROM records WHERE shop_id = ? AND coll = 'repairs' AND deleted = 0
     AND coalesce(json_extract(data, '$.st'), 0) NOT IN (3, 5) GROUP BY branch`).bind(s.shop_id).all()).results;
  return json({ month, branches: branches.map((b) => {
    const inc = money.find((m) => m.branch === b.id && m.type === "in")?.total ?? 0;
    const out = money.find((m) => m.branch === b.id && m.type === "out")?.total ?? 0;
    return { id: b.id, name: b.name, income: inc, expense: out, open: open.find((o) => o.branch === b.id)?.n ?? 0 };
  }) });
}

/**
 * Bütün işletme (yalnızca sahip): seçilen ayın mağaza mağaza gelir-gideri, kategoriler, bütün kasa hareketleri,
 * mağazaların stoğu (aynı adlı ürünler birleşik) ve stok giriş-çıkışları.
 */
async function overview(url, env, s) {
  const no = ownerOnly(s); if (no) return no;
  const month = url.searchParams.get("month") || "";
  if (!/^\d{4}-\d{2}$/.test(month)) return fail("Ay YYYY-AA biçiminde olmalı.");
  const branches = await branchesFor(env, s.shop_id, s.role, "");
  const rows = async (coll, monthField) => (await env.DB.prepare(
    `SELECT branch, data FROM records WHERE shop_id = ? AND coll = ? AND deleted = 0` + (monthField ? ` AND json_extract(data, '$.${monthField}') LIKE ?` : ""))
    .bind(...[s.shop_id, coll, ...(monthField ? [month + "%"] : [])]).all()).results.map((r) => ({ b: r.branch, ...JSON.parse(r.data) }));
  const [tx, stock, moves, phones] = [await rows("tx", "date"), await rows("stock"), await rows("stockLog", "date"), await rows("phones")];
  const open = (await env.DB.prepare(
    `SELECT branch, count(*) AS n FROM records WHERE shop_id = ? AND coll = 'repairs' AND deleted = 0
     AND coalesce(json_extract(data, '$.st'), 0) NOT IN (3, 5) GROUP BY branch`).bind(s.shop_id).all()).results;
  const num = (v) => Number(v) || 0;
  const sum = (l, f) => l.reduce((t, x) => t + f(x), 0);
  const out = branches.map((b) => {
    const t = tx.filter((x) => x.b === b.id), st = stock.filter((x) => x.b === b.id), ph = phones.filter((x) => x.b === b.id && !x.sold);
    return {
      id: b.id, name: b.name,
      income: sum(t.filter((x) => x.type === "in"), (x) => num(x.amt)), expense: sum(t.filter((x) => x.type === "out"), (x) => num(x.amt)),
      open: open.find((o) => o.branch === b.id)?.n ?? 0,
      stockQty: sum(st, (x) => num(x.qty)), stockValue: sum(st, (x) => num(x.qty) * num(x.cost)),
      low: st.filter((x) => num(x.min) > 0 && num(x.qty) <= num(x.min)).length,
      phones: ph.length, phonesValue: sum(ph, (x) => num(x.buyPrice)),
    };
  });
  const ids = new Set(branches.map((b) => b.id));
  const cats = {};
  for (const x of tx) if (ids.has(x.b)) { const k = (x.type === "in" ? "in" : "out") + "|" + (x.cat || "Diğer"); cats[k] = (cats[k] ?? 0) + num(x.amt); }
  const items = {};
  for (const x of stock) if (ids.has(x.b)) {
    const k = (x.kind || "") + "|" + String(x.name || "").trim().toLocaleLowerCase("tr");
    const it = items[k] ??= { name: String(x.name || "").trim(), kind: x.kind || "", qty: 0, value: 0, low: false, per: [] };
    it.qty += num(x.qty); it.value += num(x.qty) * num(x.cost);
    if (num(x.min) > 0 && num(x.qty) <= num(x.min)) it.low = true;
    it.per.push({ b: x.b, qty: num(x.qty) });
  }
  const names = new Map(stock.map((x) => [x.b + "|" + x.id, x.name]));
  const byDate = (a, b) => String(b.date).localeCompare(String(a.date));
  return json({
    month, branches: out,
    cats: Object.entries(cats).map(([k, total]) => ({ type: k.split("|")[0], cat: k.slice(k.indexOf("|") + 1), total })).sort((a, b) => b.total - a.total),
    tx: tx.filter((x) => ids.has(x.b)).sort(byDate).slice(0, 500).map((x) => ({ b: x.b, id: x.id, type: x.type === "in" ? "in" : "out", amt: num(x.amt), cat: x.cat || "", date: x.date || "", note: x.note || "" })),
    stock: Object.values(items).sort((a, b) => a.name.localeCompare(b.name, "tr")),
    moves: moves.filter((x) => ids.has(x.b)).sort(byDate).slice(0, 500).map((x) => ({ b: x.b, date: x.date || "", delta: num(x.delta), kind: x.kind || "", note: x.note || "", name: names.get(x.b + "|" + x.sid) || "Silinmiş ürün" })),
  });
}

/** Mağazalar arası stok transferi: kaynak mağazadan düşer, hedefte aynı adlı ürüne eklenir (yoksa açılır); iki mağazanın geçmişine yazılır */
async function transfer(req, env, s) {
  const no = ownerOnly(s); if (no) return no;
  const b = await body(req); if (!b) return fail("Geçersiz istek.");
  const qty = Number(b.qty);
  if (!Number.isInteger(qty) || qty <= 0) return fail("Adedi yazın.");
  if (b.from === b.to) return fail("Aynı mağazaya gönderilemez.");
  const br = await branchesFor(env, s.shop_id, s.role, "");
  const from = br.find((x) => x.id === b.from), to = br.find((x) => x.id === b.to);
  if (!from || !to) return fail("Mağaza bulunamadı.", 404);
  const src = await env.DB.prepare("SELECT data FROM records WHERE shop_id = ? AND branch = ? AND coll = 'stock' AND id = ? AND deleted = 0").bind(s.shop_id, from.id, String(b.id ?? "")).first();
  if (!src) return fail("Ürün bulunamadı. Önce eşitleyin.", 404);
  const item = JSON.parse(src.data);
  if ((item.qty ?? 0) < qty) return fail(`${from.name} mağazasında ${item.qty ?? 0} adet var.`);
  const tgt = await env.DB.prepare(
    `SELECT data FROM records WHERE shop_id = ? AND branch = ? AND coll = 'stock' AND deleted = 0
     AND lower(json_extract(data, '$.name')) = lower(?) AND json_extract(data, '$.kind') = ? LIMIT 1`).bind(s.shop_id, to.id, item.name, item.kind).first();
  const dest = tgt ? JSON.parse(tgt.data) : { id: newId(), kind: item.kind, name: item.name, qty: 0, cost: item.cost ?? 0, price: item.price ?? 0, min: item.min ?? 0, note: "" };
  dest.qty = (dest.qty ?? 0) + qty;
  item.qty = item.qty - qty;
  // Telefonun tarihi (diğer kayıtlarla aynı güne düşsün); gönderilmezse Türkiye saati
  const date = /^\d{4}-\d{2}-\d{2}$/.test(String(b.date ?? "")) ? b.date : new Date(now() + 3 * 3600000).toISOString().slice(0, 10);
  const mv = (sid, delta, note) => ({ id: newId(), sid, date, delta, kind: "transfer", note, rid: "" });
  await writeRows(env, s.shop_id, s.email, [
    { b: from.id, c: "stock", i: item.id, d: JSON.stringify(item) },
    { b: to.id, c: "stock", i: dest.id, d: JSON.stringify(dest) },
    ...[mv(item.id, -qty, `${to.name} mağazasına gönderildi`)].map((m) => ({ b: from.id, c: "stockLog", i: m.id, d: JSON.stringify(m) })),
    ...[mv(dest.id, qty, `${from.name} mağazasından geldi`)].map((m) => ({ b: to.id, c: "stockLog", i: m.id, d: JSON.stringify(m) })),
  ]);
  return json({ ok: true, from: { id: from.id, qty: item.qty }, to: { id: to.id, itemId: dest.id, qty: dest.qty } });
}

// ---- Hesap silme (Google Play şartı: uygulama içinden ve web sayfasından) ----
/** Sahip silerse işletmenin bütün verisi (çalışan hesapları, mağazalar, kayıtlar, fotoğraflar) silinir; çalışan yalnızca kendi hesabını siler */
async function deleteAccountData(env, u) {
  if (u.role === "owner") {
    const emails = (await env.DB.prepare("SELECT email FROM users WHERE shop_id = ?").bind(u.shop_id).all()).results.map((x) => x.email);
    await env.DB.batch([
      env.DB.prepare("DELETE FROM sessions WHERE shop_id = ?").bind(u.shop_id),
      env.DB.prepare("DELETE FROM records WHERE shop_id = ?").bind(u.shop_id),
      env.DB.prepare("DELETE FROM photos WHERE shop_id = ?").bind(u.shop_id),
      env.DB.prepare("DELETE FROM links WHERE shop_id = ?").bind(u.shop_id),
      env.DB.prepare("DELETE FROM tests WHERE shop_id = ?").bind(u.shop_id),
      env.DB.prepare("DELETE FROM branches WHERE shop_id = ?").bind(u.shop_id),
      env.DB.prepare("DELETE FROM meta WHERE shop_id = ?").bind(u.shop_id),
      env.DB.prepare("DELETE FROM codes WHERE email IN (SELECT value FROM json_each(?))").bind(JSON.stringify(emails)),
      env.DB.prepare("DELETE FROM users WHERE shop_id = ?").bind(u.shop_id),
      env.DB.prepare("DELETE FROM shops WHERE id = ?").bind(u.shop_id),
    ]);
  } else {
    await env.DB.batch([
      env.DB.prepare("DELETE FROM sessions WHERE user_id = ?").bind(u.id),
      env.DB.prepare("DELETE FROM codes WHERE email = ?").bind(u.email),
      env.DB.prepare("DELETE FROM users WHERE id = ?").bind(u.id),
    ]);
  }
  return u.role === "owner" ? "Hesabınız ve işletmenin bütün kayıtları silindi." : "Hesabınız silindi.";
}
/** Şifreyi doğrular (hatalı denemeler girişle aynı kilide sayılır); hata metni ya da null */
async function checkUserPassword(env, u, password) {
  if (!u || !u.hash) return "E-posta ya da şifre hatalı.";
  if (u.locked_until > now()) return "Çok fazla hatalı deneme. Birkaç dakika sonra tekrar deneyin.";
  if (sameStr(await pbkdf2(String(password ?? ""), u.salt, u.iter), u.hash)) return null;
  const fails = u.fails + 1;
  await env.DB.prepare("UPDATE users SET fails = ?, locked_until = ? WHERE id = ?").bind(fails >= 10 ? 0 : fails, fails >= 10 ? now() + 15 * 60000 : 0, u.id).run();
  return "E-posta ya da şifre hatalı.";
}
async function deleteAccount(req, env, s) {
  const b = await body(req);
  const u = await env.DB.prepare("SELECT * FROM users WHERE id = ?").bind(s.user_id).first();
  const e = await checkUserPassword(env, u, b?.password); if (e) return fail(e === "E-posta ya da şifre hatalı." ? "Şifre hatalı." : e, 401);
  return json({ ok: true, message: await deleteAccountData(env, u) });
}
async function deleteAccountWeb(req, env) {
  const b = await body(req); if (!b) return fail("Geçersiz istek.");
  const u = await env.DB.prepare("SELECT * FROM users WHERE email = ?").bind(cleanEmail(b.email)).first();
  const e = await checkUserPassword(env, u, b.password); if (e) return fail(e, 401);
  return json({ ok: true, message: await deleteAccountData(env, u) });
}

// ---- Web sayfaları: gizlilik politikası ve hesap silme ----
const SITE_HOST = "cihazio.com";
const page = (title, inner) => new Response(`<!doctype html><html lang="tr"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>${title} – Cihazio</title><style>
body{font-family:system-ui,-apple-system,Segoe UI,Roboto,sans-serif;background:#F3EBDD;color:#2b211b;margin:0;line-height:1.6}
main{max-width:720px;margin:0 auto;padding:24px 18px 48px}h1{color:#7A4A2A;font-size:26px}h2{font-size:18px;margin-top:28px}
.kart{background:#FBF6EE;border:1px solid #E2D6C4;border-radius:14px;padding:18px}label{display:block;margin-top:12px;font-weight:600}
input{width:100%;box-sizing:border-box;padding:12px;border:1px solid #CDBFA9;border-radius:10px;font-size:16px;background:#fff}
button{margin-top:16px;background:#B3261E;color:#fff;border:0;border-radius:24px;padding:12px 20px;font-size:16px;font-weight:700}
.not{color:#6b5b50;font-size:14px}#sonuc{margin-top:14px;font-weight:700}a{color:#7A4A2A}
</style></head><body><main>${inner}</main></body></html>`, { headers: { "Content-Type": "text/html; charset=utf-8", "Cache-Control": "no-store" } });

function deletePage() {
  return page("Hesap silme", `<h1>Cihazio hesabını silme</h1>
<p>Hesabınızı uygulamadan da silebilirsiniz: <b>Ayarlar › Hesap › Hesabı sil</b>. Uygulamaya ulaşamıyorsanız bu sayfayı kullanın.</p>
<div class="kart"><form id="f"><label for="e">E-posta</label><input id="e" type="email" autocomplete="username" required>
<label for="p">Şifre</label><input id="p" type="password" autocomplete="current-password" required>
<p class="not">İşletme sahibi hesabı silinirse işletmenin <b>bütün kayıtları</b> (tamir, alım-satım, stok, kasa, fotoğraflar, mağazalar) ve çalışan hesapları da kalıcı olarak silinir. Çalışan hesabı silinirse yalnızca o kişinin hesabı silinir; işletmenin kayıtları kalır. Bu işlem geri alınamaz.</p>
<button type="submit">Hesabımı kalıcı olarak sil</button><div id="sonuc" role="status"></div></form></div>
<p class="not">Şifrenizi unuttuysanız uygulamada “Şifremi unuttum” ile yenileyip sonra silebilirsiniz. Ayrıntılar: <a href="/gizlilik">Gizlilik politikası</a></p>
<script>document.getElementById('f').onsubmit=async(ev)=>{ev.preventDefault();const o=document.getElementById('sonuc');
if(!confirm('Hesap kalıcı olarak silinsin mi? Bu işlem geri alınamaz.'))return;o.textContent='Siliniyor…';
try{const r=await fetch('/api/account/delete-web',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({email:document.getElementById('e').value,password:document.getElementById('p').value})});
const j=await r.json();o.style.color=r.ok?'#2E7D32':'#B3261E';o.textContent=r.ok?j.message:(j.error||'Silinemedi.');}catch(e){o.textContent='Bağlantı hatası. Tekrar deneyin.';}};</script>`);
}

function privacyPage(env) {
  const mail = env.MAIL_FROM || "";
  return page("Gizlilik politikası", `<h1>Cihazio gizlilik politikası</h1><p class="not">Son güncelleme: 29 Kasım 2026</p>
<p>Cihazio, telefon tamir ve alım-satım işletmelerinin kayıtlarını tutmaları için hazırlanmış bir uygulamadır. Bu sayfa hangi bilgilerin toplandığını, nerede saklandığını ve nasıl silindiğini anlatır.</p>
<h2>Toplanan bilgiler</h2><ul>
<li><b>Hesap bilgileri:</b> e-posta adresi, ad, işletme ve mağaza adları. Şifreler açık olarak saklanmaz; geri döndürülemez biçimde (PBKDF2) saklanır.</li>
<li><b>İşletmenin girdiği kayıtlar:</b> müşteri adı ve telefon numarası, cihaz modeli, IMEI, arıza, ekran kilidi (PIN, şifre ya da desen; yalnızca işletme girerse), ücret, ön ödeme, garanti, stok, alım-satım (satan kişinin TC kimlik numarası ve kimlik kartı fotoğrafı dahil, girilirse), kasa kayıtları ve cihaz fotoğrafları. Kimlik kartındaki yazı yalnızca telefonda, uygulamanın içinde okunur; hiçbir yere gönderilmez. Bu bilgileri işletme girer; işletme, müşterilerine karşı bu bilgilerden sorumludur.</li>
<li><b>Teknik bilgiler:</b> oturum anahtarının özeti, giriş yapılan cihazın modeli, kaydı kimin değiştirdiği ve zamanı.</li></ul>
<h2>Kullanım amacı</h2><p>Bilgiler yalnızca uygulamanın çalışması için kullanılır: kayıtların işletmenin telefonları arasında eşitlenmesi, giriş ve e-posta doğrulama, şifre yenileme ve çalışan daveti. Reklam gösterilmez; bilgiler satılmaz, pazarlama için kullanılmaz ve üçüncü kişilerle paylaşılmaz.</p>
<h2>Saklama ve hizmet sağlayıcılar</h2><ul>
<li>Kayıtlar <b>Cloudflare</b> sunucularında (Workers ve D1 veritabanı) saklanır; sunucular Türkiye dışında olabilir. Uygulama ile sunucu arasındaki bütün bağlantılar şifrelidir (HTTPS).</li>
<li>Doğrulama, şifre yenileme ve davet e-postaları <b>Brevo</b> üzerinden gönderilir; Brevo'ya yalnızca alıcı e-posta adresi ve kod iletilir.</li>
<li>IMEI ile kayıt durumu sorgulandığında IMEI, herkese açık e-Devlet sorgu sayfasına sunucumuz üzerinden iletilir; sonuç sunucuda saklanmaz. <b>Cihazio, T.C. devleti, e-Devlet Kapısı ya da herhangi bir kamu kurumuyla bağlantılı değildir.</b></li>
<li>Barkod okuma telefonun içinde yapılır (Google ML Kit); kamera görüntüsü gönderilmez.</li>
<li>Kayıtların bir kopyası, çevrimdışı çalışabilmek için işletmenin telefonlarında da tutulur.</li></ul>
<h2>Saklama süresi ve silme</h2><p>Kayıtlar, işletme silene ya da hesap silinene kadar saklanır. Hesabınızı uygulamada <b>Ayarlar › Hesap › Hesabı sil</b> ile ya da <a href="/hesap-sil">hesap silme sayfasından</a> silebilirsiniz. İşletme sahibi hesabı silindiğinde işletmenin bütün kayıtları, fotoğrafları ve çalışan hesapları hemen silinir; teknik yedeklerden en geç 30 gün içinde kalkar.</p>
<h2>Haklarınız</h2><p>6698 sayılı Kişisel Verilerin Korunması Kanunu kapsamında bilgilerinize erişme, düzeltilmesini ve silinmesini isteme hakkınız vardır. İşletmenin kayıtlarındaki müşteri bilgileri için önce ilgili işletmeye başvurun.</p>
<h2>Çocuklar</h2><p>Uygulama işletmeler için hazırlanmıştır; çocuklara yönelik değildir.</p>
<h2>İletişim</h2><p>${mail ? `Sorularınız için: <a href="mailto:${esc(mail)}">${esc(mail)}</a>` : "Sorularınız için uygulamadaki iletişim bilgilerini kullanın."}</p>`);
}

// ---- Cihaz testi (QR) ----
const TEST_MIN = 120;                       // test bağlantısının geçerlilik süresi (dakika)
const TOKEN_RE = /^[0-9a-f]{20}$/;
/** Tamir kaydı için test oturumu açar: QR'daki adres döner */
async function createTest(req, env, s) {
  const b = await body(req);
  const repair = String(b?.repair ?? ""); const branch = String(b?.branch || "ana");
  if (!/^[A-Za-z0-9_-]{1,64}$/.test(repair)) return fail("Kayıt bulunamadı.");
  const mine = await branchesFor(env, s.shop_id, s.role, s.branches);
  if (!mine.some((x) => x.id === branch)) return fail("Bu mağazaya erişiminiz yok.", 403);
  await env.DB.prepare("DELETE FROM tests WHERE expires < ?").bind(now() - 30 * 86400000).run();   // eski oturumlar
  const kind = b?.kind === "phones" ? "phones" : "repairs";
  const model = String(b?.model ?? "").slice(0, 80);
  const token = hex(rand(10)); const exp = now() + TEST_MIN * 60000;
  await env.DB.prepare("INSERT INTO tests (token, shop_id, branch, repair_id, created, expires, kind, model) VALUES (?, ?, ?, ?, ?, ?, ?, ?)")
    .bind(token, s.shop_id, branch, repair, now(), exp, kind, model).run();
  // Test bağlantısı: cihazio.com adresinden (uygulama api.cihazio.com'a bağlansa da); başka adreste (test, workers.dev) o adres
  const o = new URL(req.url);
  const base = o.hostname.endsWith(SITE_HOST) || o.hostname.endsWith(".workers.dev") ? "https://" + SITE_HOST : o.origin;
  return json({ token, url: base + "/t/" + token, expires: exp });
}
/** Uygulama sonucu bekler: waiting | done */
async function getTest(env, s, token) {
  const r = await env.DB.prepare("SELECT * FROM tests WHERE token = ? AND shop_id = ?").bind(token, s.shop_id).first();
  if (!r) return fail("Test bulunamadı.", 404);
  return json({ status: r.result ? "done" : (r.expires < now() ? "expired" : "waiting"), result: r.result ? JSON.parse(r.result) : null, doneAt: r.done_at ?? 0 });
}
/** Test sayfası (herkese açık; kod bilen açar) */
async function openTestPage(env, token) {
  const r = await env.DB.prepare("SELECT * FROM tests WHERE token = ?").bind(token).first();
  if (!r || r.expires < now()) return testGone();
  const shop = (await env.DB.prepare("SELECT name FROM branches WHERE shop_id = ? AND id = ?").bind(r.shop_id, r.branch).first())?.name;
  const shopName = await shopNameOf(env, r.shop_id);
  const coll = r.kind === "phones" ? "phones" : "repairs";
  const rec = await env.DB.prepare("SELECT data FROM records WHERE shop_id = ? AND branch = ? AND coll = ? AND id = ? AND deleted = 0").bind(r.shop_id, r.branch, coll, r.repair_id).first();
  let model = r.model || ""; try { if (rec) model = String(JSON.parse(rec.data).model || "") || model; } catch {}
  return testPage(token, shop && shop !== "Merkez" ? `${shopName} – ${shop}` : shopName, model);
}
const TEST_KEYS = /^[a-z]{2,20}$/;
/** Test sayfasının gönderdiği sonuç (süresi içinde tekrar gönderilirse üzerine yazar) */
async function submitTest(req, env, token) {
  const r = await env.DB.prepare("SELECT expires FROM tests WHERE token = ?").bind(token).first();
  if (!r || r.expires < now()) return fail("Test bağlantısının süresi doldu.", 404);
  const b = await body(req);
  if (!b || !Array.isArray(b.items) || b.items.length > 40) return fail("Geçersiz sonuç.");
  const items = b.items.filter((x) => x && TEST_KEYS.test(String(x.k)) && ["ok", "fail", "skip"].includes(x.r))
    .map((x) => ({ k: String(x.k), t: String(x.t ?? "").slice(0, 60), r: x.r, n: String(x.n ?? "").slice(0, 200) }));
  const result = { items, note: String(b.note ?? "").slice(0, 500), device: String(b.device ?? "").slice(0, 80), at: now() };
  await env.DB.prepare("UPDATE tests SET result = ?, done_at = ? WHERE token = ?").bind(JSON.stringify(result), now(), token).run();
  return json({ ok: true });
}

// ---- Fotoğraflar ----
const PHOTO_RE = /^[a-z0-9]{6,40}$/;
const MAX_PHOTO = 1_400_000;   // base64 karakter (~1 MB JPEG)
async function putPhoto(req, env, s, id) {
  const b = await body(req);
  const data = typeof b?.data === "string" ? b.data : "";
  if (!data || data.length > MAX_PHOTO || !/^[A-Za-z0-9+/=]+$/.test(data.slice(0, 200))) return fail("Geçersiz ya da çok büyük fotoğraf.");
  await env.DB.prepare(`INSERT INTO photos (shop_id, id, data, size, created, created_by) VALUES (?, ?, ?, ?, ?, ?)
    ON CONFLICT (shop_id, id) DO UPDATE SET data = excluded.data, size = excluded.size`).bind(s.shop_id, id, data, data.length, now(), s.email).run();
  return json({ ok: true });
}
async function getPhoto(env, s, id) {
  const r = await env.DB.prepare("SELECT data FROM photos WHERE shop_id = ? AND id = ?").bind(s.shop_id, id).first();
  return r ? json({ data: r.data }) : fail("Fotoğraf bulunamadı.", 404);
}
async function deletePhoto(env, s, id) {
  await env.DB.prepare("DELETE FROM photos WHERE shop_id = ? AND id = ?").bind(s.shop_id, id).run();
  return json({ ok: true });
}

/**
 * Eşitleme. İstek: { since: <son alınan numara>, changes: [{ c: koleksiyon, i: kimlik, d: JSON metni ya da null (silindi) }] }
 * Yanıt: { seq: <yeni son numara>, changes: [{ c, i, d, s }], more: true ise aynı istek tekrar gönderilmeli (kalanlar) }
 */
async function sync(req, env, s) {
  const b = await body(req); if (!b) return fail("Geçersiz istek.");
  const since = Number.isInteger(b.since) && b.since >= 0 ? b.since : 0;
  const changes = Array.isArray(b.changes) ? b.changes : [];
  if (changes.length > MAX_CHANGES) return fail(`Tek seferde en fazla ${MAX_CHANGES} değişiklik gönderilebilir.`, 413);
  const rows = [];
  for (const ch of changes) {
    if (!ch || !COLLS.has(ch.c) || typeof ch.i !== "string" || !ch.i || ch.i.length > 80) return fail("Geçersiz kayıt.");
    if (ch.d !== null && (typeof ch.d !== "string" || ch.d.length > MAX_DATA)) return fail("Geçersiz ya da çok büyük kayıt.");
    rows.push({ c: ch.c, i: ch.i, d: ch.d });
  }
  const branch = typeof b.branch === "string" && b.branch ? b.branch : "ana";
  const mine = await branchesFor(env, s.shop_id, s.role, s.branches);
  if (!mine.some((x) => x.id === branch)) return fail("Bu mağazaya erişiminiz yok.", 403);
  await writeRows(env, s.shop_id, s.email, rows.map((r) => ({ ...r, b: branch })));
  await linkRows(env, s.shop_id, branch, rows);
  const r = await env.DB.prepare("SELECT coll AS c, id AS i, data AS d, deleted, seq AS s FROM records WHERE shop_id = ? AND branch = ? AND seq > ? ORDER BY seq LIMIT ?")
    .bind(s.shop_id, branch, since, PULL_LIMIT + 1).all();
  const list = r.results.slice(0, PULL_LIMIT).map((x) => ({ c: x.c, i: x.i, d: x.deleted ? null : x.d, s: x.s }));
  const more = r.results.length > PULL_LIMIT;
  const seq = list.length ? list[list.length - 1].s : since;
  // Yetkiler ve mağazalar değişmiş olabilir: her eşitlemede güncel hali gider
  return json({ seq, changes: list, more, me: { role: s.role, perms: permsOf(s.perms), branches: mine } });
}

// ---- Müşteri cihaz durumu (cihazio.com/d/<token>) ----
const LINK_RE = /^[0-9a-f]{16,32}$/;
/** Tamir kaydındaki "pub" kodunu kayda bağlar (aynı kod başka işletmenin kaydına bağlanamaz) */
async function linkRows(env, shop, branch, rows) {
  const st = [];
  for (const r of rows) {
    if (r.c !== "repairs" || !r.d) continue;
    let pub = ""; try { pub = String(JSON.parse(r.d).pub || ""); } catch {}
    if (LINK_RE.test(pub)) st.push(env.DB.prepare("INSERT INTO links (token, shop_id, branch, coll, id, created) VALUES (?, ?, ?, 'repairs', ?, ?) ON CONFLICT(token) DO UPDATE SET branch = excluded.branch WHERE links.shop_id = excluded.shop_id AND links.id = excluded.id")
      .bind(pub, shop, branch, r.i, now()));
  }
  if (st.length) await env.DB.batch(st);
}
async function statusPage(env, token) {
  const l = await env.DB.prepare("SELECT * FROM links WHERE token = ?").bind(token).first();
  const rec = l && await env.DB.prepare("SELECT data FROM records WHERE shop_id = ? AND branch = ? AND coll = ? AND id = ? AND deleted = 0").bind(l.shop_id, l.branch, l.coll, l.id).first();
  let r = null; try { r = rec && JSON.parse(rec.data); } catch {}
  if (!r || r.pub !== token) return statusGone();
  const br = (await env.DB.prepare("SELECT name FROM branches WHERE shop_id = ? AND id = ?").bind(l.shop_id, l.branch).first())?.name;
  const shopName = await shopNameOf(env, l.shop_id);
  return statusHtml(br && br !== "Merkez" ? `${shopName} – ${br}` : shopName, r);
}

// Tamir takibi: kayıt no (kaydın son 6 hanesi) + telefon. Aynı IP'den kısa sürede çok deneme engellenir (sunucu örneği başına, yaklaşık).
const trackTries = new Map();
function trackLimited(ip) {
  const now = Date.now(), t = (trackTries.get(ip) || []).filter((x) => now - x < 10 * 60e3);
  t.push(now); trackTries.set(ip, t);
  if (trackTries.size > 5000) trackTries.clear();
  return t.length > 15;
}
async function trackLookup(env, req) {
  const f = await req.formData().catch(() => null);
  const no = String(f?.get("no") || "").trim().toUpperCase().replace(/[^0-9A-Z]/g, "");
  const telRaw = String(f?.get("tel") || "").trim();
  const tel = telRaw.replace(/\D/g, "").slice(-10);
  if (no.length < 4 || no.length > 12 || tel.length < 10) return trackForm("Kayıt numarasını ve telefon numaranızı eksiksiz yazın.", no, telRaw, 400);
  if (trackLimited(req.headers.get("CF-Connecting-IP") || "?")) return trackForm("Çok fazla deneme yapıldı. Lütfen biraz sonra tekrar deneyin.", no, telRaw, 429);
  const { results } = await env.DB.prepare("SELECT shop_id, branch, id, data FROM records WHERE coll = 'repairs' AND deleted = 0 AND id LIKE ? LIMIT 50")
    .bind("%" + no.toLowerCase()).all();
  let best = null;
  for (const row of results) {
    if (!row.id.toUpperCase().endsWith(no)) continue;
    let r; try { r = JSON.parse(row.data); } catch { continue; }
    if (String(r.phone || "").replace(/\D/g, "").slice(-10) !== tel) continue;
    if (!best || String(r.date || "") > String(best.r.date || "")) best = { row, r };
  }
  if (!best) return trackForm("Bu kayıt numarası ve telefonla eşleşen cihaz bulunamadı. Numaraları kontrol edin ya da mağazayı arayın.", no, telRaw, 404);
  if (typeof best.r.pub === "string" && /^[0-9a-f]{16,32}$/.test(best.r.pub)) {
    const l = await env.DB.prepare("SELECT token FROM links WHERE token = ? AND shop_id = ? AND id = ?").bind(best.r.pub, best.row.shop_id, best.row.id).first();
    if (l) return new Response(null, { status: 303, headers: { Location: "/d/" + best.r.pub } });
  }
  const br = (await env.DB.prepare("SELECT name FROM branches WHERE shop_id = ? AND id = ?").bind(best.row.shop_id, best.row.branch).first())?.name;
  const shopName = await shopNameOf(env, best.row.shop_id);
  return statusHtml(br && br !== "Merkez" ? `${shopName} – ${br}` : shopName, best.r);
}

// ---- Web paneli dosyaları (deploy.py KV'ye yazar) ----
const PANEL_TYPES = { html: "text/html; charset=utf-8", js: "text/javascript; charset=utf-8", mjs: "text/javascript; charset=utf-8", wasm: "application/wasm",
  json: "application/json; charset=utf-8", txt: "text/plain; charset=utf-8", map: "application/json", png: "image/png", svg: "image/svg+xml", ttf: "font/ttf", ico: "image/x-icon" };
async function panelFile(env, pathname) {
  if (!env.PANEL) return fail("Bulunamadı.", 404);
  let key = pathname.replace(/^\/+/, "");
  if (key.endsWith("/")) key += "index.html";
  if (key.includes("..") || key.endsWith("/.manifest")) return fail("Bulunamadı.", 404);
  const body = await env.PANEL.get(key, { type: "arrayBuffer", cacheTtl: 300 });
  if (!body) return fail("Bulunamadı.", 404);
  const ext = key.split(".").pop();
  // Adı içeriğe göre değişen wasm dosyaları uzun süre, IMEI veritabanı bir gün, sayfa ve yükleyici kısa süre önbellekte
  const cache = ext === "wasm" ? "public, max-age=31536000, immutable" : key.startsWith("panel/tac/") ? "public, max-age=86400" : "no-cache";
  return new Response(body, { headers: { "Content-Type": PANEL_TYPES[ext] || "application/octet-stream", "Cache-Control": cache } });
}

// ---- Dolar kuru: Harem Altın canlı yayını (socket.io), alınamazsa TCMB; 1 dakika önbellek ----
async function haremUsd() {
  const r = await fetch("https://hrmsocketonly.haremaltin.com/socket.io/?EIO=4&transport=websocket",
    { headers: { Upgrade: "websocket", Origin: "https://www.haremaltin.com", "User-Agent": "Mozilla/5.0" } });
  const ws = r.webSocket;
  if (!ws) throw new Error("harem " + r.status);
  ws.accept();
  return await new Promise((resolve, reject) => {
    const done = (f, v) => { clearTimeout(t); try { ws.close(1000); } catch {} f(v); };
    const t = setTimeout(() => done(reject, new Error("harem zaman aşımı")), 8000);
    ws.addEventListener("message", (e) => {
      const m = String(e.data);
      if (m.startsWith("0{")) ws.send("40");
      else if (m === "2") ws.send("3");
      else if (m.startsWith("42")) {
        try {
          const [ev, d] = JSON.parse(m.slice(2));
          const u = ev === "price_changed" && d && d.data && d.data.USDTRY;
          if (!u) return;
          const buy = parseFloat(u.alis), sell = parseFloat(u.satis);
          if (!(buy > 0 && sell > 0)) return;
          done(resolve, { source: "harem", buy, sell, prevClose: parseFloat(u.kapanis) || 0, time: String(u.tarih || "") });
        } catch {}
      }
    });
    ws.addEventListener("close", () => done(reject, new Error("harem kapandı")));
    ws.addEventListener("error", () => done(reject, new Error("harem hata")));
  });
}
async function tcmbUsd() {
  const r = await fetch("https://www.tcmb.gov.tr/kurlar/today.xml", { headers: { "User-Agent": "Mozilla/5.0" } });
  const x = await r.text();
  const m = x.match(/CurrencyCode="USD"[\s\S]*?<ForexBuying>([\d.]+)<\/ForexBuying>\s*<ForexSelling>([\d.]+)<\/ForexSelling>/);
  if (!m) throw new Error("tcmb " + r.status);
  const d = (x.match(/Tarih="([^"]+)"/) || [])[1] || "";
  return { source: "tcmb", buy: parseFloat(m[1]), sell: parseFloat(m[2]), prevClose: 0, time: d };
}
async function usdRate() {
  const cache = caches.default, key = new Request("https://cihazio.com/__kur/usd");
  const hit = await cache.match(key);
  if (hit) return new Response(hit.body, { headers: { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store", ...CORS } });
  let k = null;
  try { k = await haremUsd(); } catch (e) { console.error(e); }
  if (!k) { try { k = await tcmbUsd(); } catch (e) { console.error(e); } }
  if (!k) return fail("Kur alınamadı.", 503);
  const body = JSON.stringify(k);
  await cache.put(key, new Response(body, { headers: { "Content-Type": "application/json", "Cache-Control": "max-age=" + (k.source === "harem" ? 60 : 600) } }));
  return new Response(body, { headers: { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store", ...CORS } });
}

export default {
  async fetch(req, env) {
    if (req.method === "OPTIONS") return new Response(null, { headers: CORS });
    const url = new URL(req.url);
    const p = url.pathname.replace(/\/+$/, "");
    // www.cihazio.com -> cihazio.com
    if (url.hostname === "www." + SITE_HOST) return Response.redirect("https://" + SITE_HOST + url.pathname + url.search, 301);
    try {
      if (p === "" && req.method === "GET") return sitePage(env);
      // Web paneli (Kotlin/Wasm): dosyalar Cloudflare KV'de (PANEL); /panel -> /panel/
      if (p === "/panel" && !url.pathname.endsWith("/")) return Response.redirect("https://" + url.host + "/panel/", 301);
      if ((p === "/panel" || p.startsWith("/panel/")) && req.method === "GET") return await panelFile(env, url.pathname);
      const im = p.match(/^\/img\/([a-z]+)\.jpg$/);
      if (im && req.method === "GET") return siteImage(im[1]) || fail("Bulunamadı.", 404);
      if (p === "/api/health") return json({ ok: true });
      if (p === "/api/kur" && req.method === "GET") return await usdRate();
      if (p === "/takip" && req.method === "GET") return trackForm();
      if (p === "/takip" && req.method === "POST") return trackLookup(env, req);
      if ((p === "/gizlilik" || p === "/privacy") && req.method === "GET") return privacyPage(env);
      if ((p === "/hesap-sil" || p === "/delete-account") && req.method === "GET") return deletePage();
      // Cihaz testi sayfası ve sonucu (giriş gerekmez; 2 saat geçerli kodla)
      const dm = p.match(/^\/d\/([0-9a-f]{16,32})$/);
      if (dm && req.method === "GET") return await statusPage(env, dm[1]);
      const tm = p.match(/^\/t\/([0-9a-f]{20})(\/sonuc)?$/);
      if (tm && !tm[2] && req.method === "GET") return await openTestPage(env, tm[1]);
      if (tm && tm[2] && req.method === "POST") return await submitTest(req, env, tm[1]);
      if (p === "/api/account/delete-web" && req.method === "POST") return await deleteAccountWeb(req, env);
      if (p === "/api/register" && req.method === "POST") return await register(req, env);
      if (p === "/api/login" && req.method === "POST") return await login(req, env);
      if (p === "/api/verify" && req.method === "POST") return await verify(req, env);
      if (p === "/api/code" && req.method === "POST") return await sendCode(req, env);
      if (p === "/api/reset" && req.method === "POST") return await resetWithCode(req, env);
      const s = await auth(req, env);
      if (!s) return fail("Oturum kapanmış. Lütfen tekrar giriş yapın.", 401);
      if (p === "/api/me" && req.method === "GET") return json(await whoami(env, s.shop_id, s.user_id));
      if (p === "/api/logout" && req.method === "POST") {
        await env.DB.prepare("DELETE FROM sessions WHERE token_hash = ?").bind(s.token_hash).run();
        return json({ ok: true });
      }
      if (p === "/api/password" && req.method === "POST") return await changePassword(req, env, s);
      if (p === "/api/account/delete" && req.method === "POST") return await deleteAccount(req, env, s);
      if (p === "/api/users" && req.method === "GET") return await listUsers(env, s);
      if (p === "/api/users" && req.method === "POST") return await addUser(req, env, s);
      let m;
      if ((m = p.match(/^\/api\/users\/([0-9a-f]{24})$/)) && req.method === "DELETE") return await deleteUser(env, s, m[1]);
      if ((m = p.match(/^\/api\/users\/([0-9a-f]{24})\/invite$/)) && req.method === "POST") return await reinvite(env, s, m[1]);
      if ((m = p.match(/^\/api\/users\/([0-9a-f]{24})\/perms$/)) && req.method === "POST") return await setPerms(req, env, s, m[1]);
      if (p === "/api/sync" && req.method === "POST") return await sync(req, env, s);
      if (p === "/api/branches" && req.method === "GET") return await listBranches(env, s);
      if (p === "/api/branches" && req.method === "POST") return await addBranch(req, env, s);
      if ((m = p.match(/^\/api\/branches\/([a-z0-9]{3,24})$/)) && req.method === "POST") return await renameBranch(req, env, s, m[1]);
      if ((m = p.match(/^\/api\/branches\/([a-z0-9]{3,24})$/)) && req.method === "DELETE") return await deleteBranch(env, s, m[1]);
      if ((m = p.match(/^\/api\/users\/([0-9a-f]{24})\/branches$/)) && req.method === "POST") return await setUserBranches(req, env, s, m[1]);
      if (p === "/api/summary" && req.method === "GET") return await summary(url, env, s);
      if (p === "/api/overview" && req.method === "GET") return await overview(url, env, s);
      if (p === "/api/tests" && req.method === "POST") return await createTest(req, env, s);
      if ((m = p.match(/^\/api\/tests\/([0-9a-f]{20})$/)) && req.method === "GET") return await getTest(env, s, m[1]);
      if ((m = p.match(/^\/api\/photos\/([a-z0-9]{6,40})$/))) {
        if (req.method === "PUT") return await putPhoto(req, env, s, m[1]);
        if (req.method === "GET") return await getPhoto(env, s, m[1]);
        if (req.method === "DELETE") return await deletePhoto(env, s, m[1]);
      }
      if (p === "/api/transfer" && req.method === "POST") return await transfer(req, env, s);
      return fail("Bulunamadı.", 404);
    } catch (e) {
      console.error(e);
      return fail("Sunucu hatası. Biraz sonra tekrar deneyin.", 500);
    }
  },
};
