// Cep Atölyesi online sistem sunucusu (Cloudflare Worker + D1)
//
// Dükkan hesabı (sahip) uygulamadan kaydolur, çalışanlarını kendisi ekler. Herkes kullanıcı adı ve şifreyle girer.
// Kayıtlar (tamir, kasa, alım-satım, stok...) kayıt kayıt eşitlenir: istemci değişenleri gönderir, sunucu her
// değişikliğe dükkan içinde artan bir numara (seq) verir, istemci "şu numaradan sonrasını ver" diye çeker.
// Aynı kayıt iki yerden değişirse sunucuya son ulaşan geçerli olur.

const ITER = 100000;                       // PBKDF2 tur sayısı (Workers'ın izin verdiği en yüksek değer)
const SESSION_DAYS = 90;
const COLLS = new Set(["repairs", "tx", "phones", "stock", "stockLog", "tac"]);
const MAX_CHANGES = 500;                   // tek istekte gönderilebilecek değişiklik
const MAX_DATA = 64 * 1024;                // tek kaydın en büyük boyu (bayt)
const PULL_LIMIT = 2000;                   // tek yanıtta dönen kayıt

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
  "Access-Control-Allow-Methods": "GET, POST, DELETE, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type, Authorization",
};
const json = (o, status = 200) => new Response(JSON.stringify(o), { status, headers: { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store", ...CORS } });
const fail = (msg, status = 400) => json({ error: msg }, status);

const USER_RE = /^[a-z0-9._-]{3,32}$/;
function cleanUser(u) { return String(u ?? "").trim().toLocaleLowerCase("tr").replace(/ı/g, "i"); }
function checkPassword(p) {
  if (typeof p !== "string" || p.length < 6) return "Şifre en az 6 karakter olmalı.";
  if (p.length > 128) return "Şifre çok uzun.";
  return null;
}

async function body(req) { try { return await req.json(); } catch { return null; } }

/** Oturum açar: rastgele anahtar istemciye, özeti veritabanına */
async function startSession(env, user, device) {
  const token = hex(rand(32));
  const t = now();
  await env.DB.prepare("INSERT INTO sessions (token_hash, user_id, shop_id, created, last_used, expires, device) VALUES (?, ?, ?, ?, ?, ?, ?)")
    .bind(await sha256(token), user.id, user.shop_id, t, t, t + SESSION_DAYS * 86400000, String(device ?? "").slice(0, 80)).run();
  return token;
}

async function whoami(env, shopId, userId) {
  const u = await env.DB.prepare("SELECT u.id, u.username, u.name, u.role, s.id AS shop_id, s.name AS shop_name FROM users u JOIN shops s ON s.id = u.shop_id WHERE u.id = ?").bind(userId).first();
  return { user: { id: u.id, username: u.username, name: u.name, role: u.role }, shop: { id: u.shop_id, name: u.shop_name } };
}

/** Authorization: Bearer <anahtar> → oturum; süresi dolmamışsa kullanıcı bilgisi */
async function auth(req, env) {
  const h = req.headers.get("Authorization") || "";
  const m = h.match(/^Bearer ([0-9a-f]{64})$/);
  if (!m) return null;
  const th = await sha256(m[1]);
  const s = await env.DB.prepare("SELECT s.token_hash, s.user_id, s.shop_id, s.last_used, s.expires, u.role, u.username FROM sessions s JOIN users u ON u.id = s.user_id WHERE s.token_hash = ?").bind(th).first();
  if (!s || s.expires < now()) return null;
  // Kullanıldıkça süre uzar (günde en fazla bir yazma)
  if (now() - s.last_used > 86400000) {
    await env.DB.prepare("UPDATE sessions SET last_used = ?, expires = ? WHERE token_hash = ?").bind(now(), now() + SESSION_DAYS * 86400000, th).run();
  }
  return s;
}

async function register(req, env) {
  const b = await body(req); if (!b) return fail("Geçersiz istek.");
  const shopName = String(b.shopName ?? "").trim().slice(0, 60);
  const username = cleanUser(b.username);
  if (!shopName) return fail("Dükkan adını yazın.");
  if (!USER_RE.test(username)) return fail("Kullanıcı adı 3-32 karakter olmalı; harf, rakam, nokta, tire ve alt çizgi kullanılabilir.");
  const pe = checkPassword(b.password); if (pe) return fail(pe);
  if (await env.DB.prepare("SELECT 1 FROM users WHERE username = ?").bind(username).first()) return fail("Bu kullanıcı adı alınmış.", 409);
  const shopId = newId(), userId = newId(), salt = hex(rand(16)), t = now();
  const hash = await pbkdf2(b.password, salt, ITER);
  try {
    await env.DB.batch([
      env.DB.prepare("INSERT INTO shops (id, name, created) VALUES (?, ?, ?)").bind(shopId, shopName, t),
      env.DB.prepare("INSERT INTO meta (shop_id, seq) VALUES (?, 0)").bind(shopId),
      env.DB.prepare("INSERT INTO users (id, shop_id, username, name, role, hash, salt, iter, created) VALUES (?, ?, ?, ?, 'owner', ?, ?, ?, ?)")
        .bind(userId, shopId, username, String(b.name ?? "").trim().slice(0, 60), hash, salt, ITER, t),
    ]);
  } catch (e) {
    if (String(e).includes("UNIQUE")) return fail("Bu kullanıcı adı alınmış.", 409);
    throw e;
  }
  const user = { id: userId, shop_id: shopId };
  return json({ token: await startSession(env, user, b.device), ...(await whoami(env, shopId, userId)) });
}

async function login(req, env) {
  const b = await body(req); if (!b) return fail("Geçersiz istek.");
  const username = cleanUser(b.username);
  const u = await env.DB.prepare("SELECT * FROM users WHERE username = ?").bind(username).first();
  if (u && u.locked_until > now()) return fail("Çok fazla hatalı deneme. Birkaç dakika sonra tekrar deneyin.", 429);
  // Kullanıcı yoksa da aynı sürede yanıt ver (kullanıcı adı tahmin edilemesin)
  const hash = await pbkdf2(String(b.password ?? ""), u ? u.salt : "00".repeat(16), u ? u.iter : ITER);
  if (!u || !sameStr(hash, u.hash)) {
    if (u) {
      const fails = u.fails + 1;
      await env.DB.prepare("UPDATE users SET fails = ?, locked_until = ? WHERE id = ?").bind(fails >= 10 ? 0 : fails, fails >= 10 ? now() + 15 * 60000 : 0, u.id).run();
    }
    return fail("Kullanıcı adı ya da şifre hatalı.", 401);
  }
  if (u.fails) await env.DB.prepare("UPDATE users SET fails = 0 WHERE id = ?").bind(u.id).run();
  return json({ token: await startSession(env, u, b.device), ...(await whoami(env, u.shop_id, u.id)) });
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
  const r = await env.DB.prepare("SELECT id, username, name, role, created FROM users WHERE shop_id = ? ORDER BY role DESC, created").bind(s.shop_id).all();
  return json({ users: r.results });
}

async function addUser(req, env, s) {
  if (s.role !== "owner") return fail("Bu işlemi yalnızca dükkan sahibi yapabilir.", 403);
  const b = await body(req); if (!b) return fail("Geçersiz istek.");
  const username = cleanUser(b.username);
  if (!USER_RE.test(username)) return fail("Kullanıcı adı 3-32 karakter olmalı; harf, rakam, nokta, tire ve alt çizgi kullanılabilir.");
  const pe = checkPassword(b.password); if (pe) return fail(pe);
  if (await env.DB.prepare("SELECT 1 FROM users WHERE username = ?").bind(username).first()) return fail("Bu kullanıcı adı alınmış.", 409);
  const role = b.role === "owner" ? "owner" : "staff";
  const id = newId(), salt = hex(rand(16));
  await env.DB.prepare("INSERT INTO users (id, shop_id, username, name, role, hash, salt, iter, created) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")
    .bind(id, s.shop_id, username, String(b.name ?? "").trim().slice(0, 60), role, await pbkdf2(b.password, salt, ITER), salt, ITER, now()).run();
  return json({ user: { id, username, name: String(b.name ?? "").trim().slice(0, 60), role } });
}

async function deleteUser(env, s, id) {
  if (s.role !== "owner") return fail("Bu işlemi yalnızca dükkan sahibi yapabilir.", 403);
  if (id === s.user_id) return fail("Kendi hesabınızı silemezsiniz.");
  const u = await env.DB.prepare("SELECT id FROM users WHERE id = ? AND shop_id = ?").bind(id, s.shop_id).first();
  if (!u) return fail("Kullanıcı bulunamadı.", 404);
  await env.DB.batch([
    env.DB.prepare("DELETE FROM sessions WHERE user_id = ?").bind(id),
    env.DB.prepare("DELETE FROM users WHERE id = ?").bind(id),
  ]);
  return json({ ok: true });
}

async function resetPassword(req, env, s, id) {
  if (s.role !== "owner") return fail("Bu işlemi yalnızca dükkan sahibi yapabilir.", 403);
  const b = await body(req); if (!b) return fail("Geçersiz istek.");
  const pe = checkPassword(b.password); if (pe) return fail(pe);
  const u = await env.DB.prepare("SELECT id FROM users WHERE id = ? AND shop_id = ?").bind(id, s.shop_id).first();
  if (!u) return fail("Kullanıcı bulunamadı.", 404);
  const salt = hex(rand(16));
  await env.DB.batch([
    env.DB.prepare("UPDATE users SET hash = ?, salt = ?, iter = ?, fails = 0, locked_until = 0 WHERE id = ?").bind(await pbkdf2(b.password, salt, ITER), salt, ITER, id),
    env.DB.prepare("DELETE FROM sessions WHERE user_id = ?").bind(id),
  ]);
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
  if (rows.length) {
    const n = rows.length, t = now();
    // Sayaç artırımı ve kayıtlar tek işlemde: başka bir istek bu numaraları yarım göremez
    await env.DB.batch([
      env.DB.prepare("UPDATE meta SET seq = seq + ? WHERE shop_id = ?").bind(n, s.shop_id),
      env.DB.prepare(
        `INSERT INTO records (shop_id, coll, id, data, deleted, seq, updated_by, updated_at)
         SELECT ?1, j.value ->> 'c', j.value ->> 'i', j.value ->> 'd', (j.value ->> 'd') IS NULL,
                (SELECT seq FROM meta WHERE shop_id = ?1) - ?2 + j.key + 1, ?3, ?4
         FROM json_each(?5) AS j WHERE true
         ON CONFLICT (shop_id, coll, id) DO UPDATE SET data = excluded.data, deleted = excluded.deleted, seq = excluded.seq,
           updated_by = excluded.updated_by, updated_at = excluded.updated_at`
      ).bind(s.shop_id, n, s.username, t, JSON.stringify(rows)),
    ]);
  }
  const r = await env.DB.prepare("SELECT coll AS c, id AS i, data AS d, deleted, seq AS s FROM records WHERE shop_id = ? AND seq > ? ORDER BY seq LIMIT ?")
    .bind(s.shop_id, since, PULL_LIMIT + 1).all();
  const list = r.results.slice(0, PULL_LIMIT).map((x) => ({ c: x.c, i: x.i, d: x.deleted ? null : x.d, s: x.s }));
  const more = r.results.length > PULL_LIMIT;
  const seq = list.length ? list[list.length - 1].s : since;
  return json({ seq, changes: list, more });
}

export default {
  async fetch(req, env) {
    if (req.method === "OPTIONS") return new Response(null, { headers: CORS });
    const url = new URL(req.url);
    const p = url.pathname.replace(/\/+$/, "");
    try {
      if (p === "/api/health") return json({ ok: true });
      if (p === "/api/register" && req.method === "POST") return await register(req, env);
      if (p === "/api/login" && req.method === "POST") return await login(req, env);
      const s = await auth(req, env);
      if (!s) return fail("Oturum kapanmış. Lütfen tekrar giriş yapın.", 401);
      if (p === "/api/me" && req.method === "GET") return json(await whoami(env, s.shop_id, s.user_id));
      if (p === "/api/logout" && req.method === "POST") {
        await env.DB.prepare("DELETE FROM sessions WHERE token_hash = ?").bind(s.token_hash).run();
        return json({ ok: true });
      }
      if (p === "/api/password" && req.method === "POST") return await changePassword(req, env, s);
      if (p === "/api/users" && req.method === "GET") return await listUsers(env, s);
      if (p === "/api/users" && req.method === "POST") return await addUser(req, env, s);
      let m;
      if ((m = p.match(/^\/api\/users\/([0-9a-f]{24})$/)) && req.method === "DELETE") return await deleteUser(env, s, m[1]);
      if ((m = p.match(/^\/api\/users\/([0-9a-f]{24})\/password$/)) && req.method === "POST") return await resetPassword(req, env, s, m[1]);
      if (p === "/api/sync" && req.method === "POST") return await sync(req, env, s);
      return fail("Bulunamadı.", 404);
    } catch (e) {
      console.error(e);
      return fail("Sunucu hatası. Biraz sonra tekrar deneyin.", 500);
    }
  },
};
