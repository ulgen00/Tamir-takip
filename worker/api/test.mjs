// Sunucu testleri: D1 yerine Node'un SQLite'ı (aynı SQL), mailler bellekte. Çalıştırma: node --no-warnings worker/api/test.mjs
import assert from "node:assert/strict";
import worker from "./api-worker.js";
import { fakeD1 } from "./fake-d1.mjs";

const mails = [];
const env = { DB: fakeD1(), sendMail: async (m) => { mails.push(m); } };
const lastCode = (to, purpose) => [...mails].reverse().find((m) => m.to === to && (!purpose || m.purpose === purpose))?.code;
/** Tekrar gönderme beklemesini atlamak için kodun gönderilme zamanını geri al */
const age = (email) => env.DB.db.prepare("UPDATE codes SET sent_at = sent_at - 120000 WHERE email = ?").run(email);
async function call(method, path, body, token) {
  const res = await worker.fetch(new Request("https://x.test" + path, {
    method, body: body ? JSON.stringify(body) : undefined,
    headers: { "Content-Type": "application/json", ...(token ? { Authorization: "Bearer " + token } : {}) },
  }), env);
  return { status: res.status, body: await res.json() };
}
let n = 0; const ok = (name) => console.log(`✓ ${++n} ${name}`);

// Kayıt: kod gider, doğrulanmadan giriş yok
let r = await call("POST", "/api/register", { shopName: "Cep Atölyesi", name: "Ahmet", email: " Ahmet@Ornek.com ", password: "gizli123" });
assert.equal(r.status, 200); assert.deepEqual(r.body, { needVerify: true, email: "ahmet@ornek.com" });
assert.equal(mails.length, 1); assert.equal(mails[0].purpose, "verify"); assert.match(mails[0].code, /^\d{6}$/);
assert.equal(env.DB.db.prepare("SELECT count(*) n FROM codes WHERE code_hash = ?").get(mails[0].code).n, 0);   // kod açık saklanmıyor
r = await call("POST", "/api/login", { email: "ahmet@ornek.com", password: "gizli123" });
assert.equal(r.status, 403); assert.equal(r.body.needVerify, true);
assert.equal(mails.length, 1);   // 60 sn dolmadan yeni kod gitmez, eski kod geçerli
ok("kayıt ve doğrulanmamış giriş");
assert.equal((await call("POST", "/api/register", { shopName: "B", email: "kotu-adres", password: "123456" })).status, 400);
assert.equal((await call("POST", "/api/register", { shopName: "B", email: "b@ornek.com", password: "123" })).status, 400);
ok("kayıt kuralları");

// Yanlış kod, sonra doğru kod
assert.equal((await call("POST", "/api/verify", { email: "ahmet@ornek.com", code: "000000" })).body.error, "Kod hatalı.");
r = await call("POST", "/api/verify", { email: "ahmet@ornek.com", code: lastCode("ahmet@ornek.com") });
assert.equal(r.status, 200); assert.equal(r.body.user.email, "ahmet@ornek.com"); assert.equal(r.body.user.role, "owner"); assert.equal(r.body.shop.name, "Cep Atölyesi");
const owner = r.body.token; assert.match(owner, /^[0-9a-f]{64}$/);
assert.equal((await call("POST", "/api/verify", { email: "ahmet@ornek.com", code: "123456" })).status, 409);
assert.equal((await call("POST", "/api/register", { shopName: "X", email: "ahmet@ornek.com", password: "123456" })).status, 409);
ok("e-posta doğrulama");

// Giriş
assert.equal((await call("POST", "/api/login", { email: "ahmet@ornek.com", password: "yanlis" })).status, 401);
assert.equal((await call("POST", "/api/login", { email: "yok@ornek.com", password: "gizli123" })).status, 401);
r = await call("POST", "/api/login", { email: "AHMET@ornek.com", password: "gizli123" });
assert.equal(r.status, 200); const owner2 = r.body.token;
assert.equal((await call("GET", "/api/me", null, owner2)).body.user.email, "ahmet@ornek.com");
assert.equal((await call("GET", "/api/me")).status, 401);
ok("giriş");

// Yarım kalmış kayıt aynı e-postayla tekrar yapılabilir
await call("POST", "/api/register", { shopName: "Yarım", email: "yarim@ornek.com", password: "123456" });
r = await call("POST", "/api/register", { shopName: "Yarım 2", email: "yarim@ornek.com", password: "654321" });
assert.equal(r.status, 200);
assert.equal(env.DB.db.prepare("SELECT count(*) n FROM shops WHERE name LIKE 'Yarım%'").get().n, 1);
ok("yarım kalmış kaydın yenilenmesi");

// Çalışan daveti: davet kodu gider, çalışan kodla şifresini belirler
r = await call("POST", "/api/users", { email: "usta@ornek.com", name: "Usta" }, owner);
assert.equal(r.status, 200); const ustaId = r.body.user.id; assert.equal(r.body.user.verified, false);
const inv = mails.at(-1); assert.equal(inv.purpose, "invite"); assert.equal(inv.to, "usta@ornek.com"); assert.match(inv.subject, /Cep Atölyesi sizi/);
assert.equal((await call("POST", "/api/login", { email: "usta@ornek.com", password: "" })).status, 401);   // şifresiz giriş yok
assert.equal((await call("POST", "/api/register", { shopName: "U", email: "usta@ornek.com", password: "123456" })).status, 409);
r = await call("POST", "/api/reset", { email: "usta@ornek.com", code: inv.code, password: "usta1234" });
assert.equal(r.status, 200); assert.equal(r.body.user.role, "staff"); const staff = r.body.token;
assert.equal((await call("POST", "/api/users", { email: "usta2@ornek.com" }, staff)).status, 403);
r = await call("GET", "/api/users", null, owner);
assert.deepEqual(r.body.users.map((u) => [u.email, u.role, u.verified]), [["ahmet@ornek.com", "owner", true], ["usta@ornek.com", "staff", true]]);
ok("çalışan daveti ve şifre belirleme");

// Yetkiler: sahip verir/alır; çalışan girişte ve eşitlemede görür; sahibinki değişmez, çalışan değiştiremez
assert.deepEqual((await call("GET", "/api/me", null, staff)).body.user.perms, {});
assert.equal((await call("POST", `/api/users/${ustaId}/perms`, { perms: { stok_ekle: true, kasa_gor: false } }, owner)).status, 200);
assert.deepEqual((await call("GET", "/api/me", null, staff)).body.user.perms, { stok_ekle: true, kasa_gor: false });
assert.deepEqual((await call("POST", "/api/sync", { since: 0 }, staff)).body.me, { role: "staff", perms: { stok_ekle: true, kasa_gor: false } });
assert.deepEqual((await call("GET", "/api/users", null, owner)).body.users.find((u) => u.id === ustaId).perms, { stok_ekle: true, kasa_gor: false });
assert.equal((await call("POST", `/api/users/${ustaId}/perms`, { perms: { stok_ekle: true } }, staff)).status, 403);
assert.equal((await call("POST", `/api/users/${ustaId}/perms`, { perms: { "Kötü": 1 } }, owner)).status, 400);
const ownerId = (await call("GET", "/api/me", null, owner)).body.user.id;
assert.equal((await call("POST", `/api/users/${ownerId}/perms`, { perms: { stok_ekle: false } }, owner)).status, 400);
ok("çalışan yetkileri");

// Davet tekrar gönderme yalnızca şifresini belirlememişe
r = await call("POST", "/api/users", { email: "cirak@ornek.com" }, owner); const cirakId = r.body.user.id;
age("cirak@ornek.com");
assert.equal((await call("POST", `/api/users/${cirakId}/invite`, null, owner)).status, 200);
assert.equal(mails.at(-1).to, "cirak@ornek.com");
assert.equal((await call("POST", `/api/users/${ustaId}/invite`, null, owner)).status, 400);
ok("daveti tekrar gönderme");

// Eşitleme: sahip yazar, çalışan çeker; kim değiştirdi
r = await call("POST", "/api/sync", { since: 0, changes: [
  { c: "repairs", i: "r1", d: JSON.stringify({ id: "r1", name: "Ali" }) },
  { c: "tx", i: "t1", d: JSON.stringify({ id: "t1", amt: 100 }) },
] }, owner);
assert.equal(r.status, 200); assert.equal(r.body.seq, 2);
r = await call("POST", "/api/sync", { since: 0, changes: [] }, staff);
assert.deepEqual(r.body.changes.map((x) => [x.c, x.i]), [["repairs", "r1"], ["tx", "t1"]]);
r = await call("POST", "/api/sync", { since: 2, changes: [{ c: "repairs", i: "r1", d: JSON.stringify({ id: "r1", name: "Ali Veli" }) }, { c: "tx", i: "t1", d: null }] }, staff);
assert.equal(r.body.seq, 4);
r = await call("POST", "/api/sync", { since: 2, changes: [] }, owner);
assert.deepEqual(r.body.changes.map((x) => [x.i, x.d && JSON.parse(x.d).name, x.s]), [["r1", "Ali Veli", 3], ["t1", null, 4]]);
assert.equal(env.DB.db.prepare("SELECT updated_by FROM records WHERE id = 'r1'").get().updated_by, "usta@ornek.com");
ok("eşitleme, değişiklik ve silme");

// Başka dükkan göremez
await call("POST", "/api/register", { shopName: "Öteki", email: "oteki@ornek.com", password: "123456" });
const other = (await call("POST", "/api/verify", { email: "oteki@ornek.com", code: lastCode("oteki@ornek.com", "verify") })).body.token;
r = await call("POST", "/api/sync", { since: 0, changes: [{ c: "repairs", i: "r1", d: "{\"x\":1}" }] }, other);
assert.equal(r.body.changes.length, 1); assert.equal(r.body.seq, 1);
assert.equal(JSON.parse((await call("POST", "/api/sync", { since: 0 }, owner)).body.changes.find((x) => x.i === "r1").d).name, "Ali Veli");
assert.equal((await call("DELETE", `/api/users/${ustaId}`, null, other)).status, 404);
ok("dükkanlar birbirini görmez");

// Geçersiz eşitleme istekleri, parça parça çekme
assert.equal((await call("POST", "/api/sync", { since: 0, changes: [{ c: "kotu", i: "x", d: "{}" }] }, owner)).status, 400);
assert.equal((await call("POST", "/api/sync", { since: 0, changes: Array.from({ length: 501 }, (_, k) => ({ c: "tx", i: "k" + k, d: "{}" })) }, owner)).status, 413);
for (let k = 0; k < 5; k++) await call("POST", "/api/sync", { since: 0, changes: Array.from({ length: 500 }, (_, j) => ({ c: "stockLog", i: `m${j}_${k}`, d: "{}" })) }, other);
r = await call("POST", "/api/sync", { since: 0 }, other);
assert.equal(r.body.changes.length, 2000); assert.equal(r.body.more, true);
r = await call("POST", "/api/sync", { since: r.body.seq }, other);
assert.equal(r.body.changes.length, 501); assert.equal(r.body.more, false);
ok("eşitleme sınırları");

// Şifremi unuttum: kayıtlı olmayana da aynı yanıt; kodla yeni şifre, eski oturumlar kapanır
const before = mails.length;
assert.equal((await call("POST", "/api/code", { email: "kimse@ornek.com", purpose: "reset" })).status, 200);
assert.equal(mails.length, before);
assert.equal((await call("POST", "/api/code", { email: "ahmet@ornek.com", purpose: "reset" })).status, 200);
assert.equal((await call("POST", "/api/code", { email: "ahmet@ornek.com", purpose: "reset" })).status, 429);   // hemen tekrar olmaz
const rc = lastCode("ahmet@ornek.com", "reset");
for (let k = 0; k < 4; k++) await call("POST", "/api/reset", { email: "ahmet@ornek.com", code: "11111" + k, password: "yeni1234" });
assert.equal((await call("POST", "/api/reset", { email: "ahmet@ornek.com", code: "999999", password: "yeni1234" })).body.error, "Çok fazla hatalı kod girildi. Yeni kod isteyin.");
assert.equal((await call("POST", "/api/reset", { email: "ahmet@ornek.com", code: rc, password: "yeni1234" })).status, 400);   // 5 hatadan sonra doğru kod da geçmez
age("ahmet@ornek.com");
await call("POST", "/api/code", { email: "ahmet@ornek.com", purpose: "reset" });
r = await call("POST", "/api/reset", { email: "ahmet@ornek.com", code: lastCode("ahmet@ornek.com", "reset"), password: "yeni1234" });
assert.equal(r.status, 200);
assert.equal((await call("GET", "/api/me", null, owner)).status, 401);
assert.equal((await call("POST", "/api/login", { email: "ahmet@ornek.com", password: "yeni1234" })).status, 200);
ok("şifremi unuttum");

// Süresi dolmuş kod
age("oteki@ornek.com"); await call("POST", "/api/code", { email: "oteki@ornek.com", purpose: "reset" });
env.DB.db.prepare("UPDATE codes SET expires = 1 WHERE email = 'oteki@ornek.com'").run();
assert.match((await call("POST", "/api/reset", { email: "oteki@ornek.com", code: lastCode("oteki@ornek.com", "reset"), password: "123456" })).body.error, /süresi dolmuş/);
ok("süresi dolmuş kod");

// Şifre değiştirme, çalışan silme, kilit, çıkış
const o3 = (await call("POST", "/api/login", { email: "ahmet@ornek.com", password: "yeni1234" })).body.token;
assert.equal((await call("POST", "/api/password", { old: "yanlis", new: "baska123" }, o3)).status, 401);
assert.equal((await call("POST", "/api/password", { old: "yeni1234", new: "baska123" }, o3)).status, 200);
assert.equal((await call("DELETE", `/api/users/${ustaId}`, null, o3)).status, 200);
assert.equal((await call("GET", "/api/me", null, staff)).status, 401);
assert.equal((await call("POST", "/api/login", { email: "usta@ornek.com", password: "usta1234" })).status, 401);
for (let k = 0; k < 10; k++) await call("POST", "/api/login", { email: "oteki@ornek.com", password: "x" + k });
assert.equal((await call("POST", "/api/login", { email: "oteki@ornek.com", password: "123456" })).status, 429);
assert.equal((await call("POST", "/api/logout", null, o3)).status, 200);
assert.equal((await call("GET", "/api/me", null, o3)).status, 401);
ok("şifre değiştirme, silme, kilit, çıkış");

// Mail gönderilemezse kayıt hata verir (gerçek ortamda anahtar yoksa)
const env2 = { DB: fakeD1() };
const r2 = await worker.fetch(new Request("https://x.test/api/register", { method: "POST", body: JSON.stringify({ shopName: "A", email: "a@ornek.com", password: "123456" }) }), env2);
assert.equal(r2.status, 502); assert.match((await r2.json()).error, /E-posta gönderilemedi/);
ok("mail ayarı yoksa anlaşılır hata");
console.log("Hepsi geçti");
