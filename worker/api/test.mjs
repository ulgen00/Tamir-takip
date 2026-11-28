// Sunucu testleri: D1 yerine Node'un SQLite'ı (aynı SQL). Çalıştırma: node --no-warnings worker/api/test.mjs
import { fakeD1 } from "./fake-d1.mjs";
import assert from "node:assert/strict";
import worker from "./api-worker.js";

const env = { DB: fakeD1() };
async function call(method, path, body, token) {
  const res = await worker.fetch(new Request("https://x.test" + path, {
    method, body: body ? JSON.stringify(body) : undefined,
    headers: { "Content-Type": "application/json", ...(token ? { Authorization: "Bearer " + token } : {}) },
  }), env);
  return { status: res.status, body: await res.json() };
}
let n = 0; const ok = (name) => console.log(`✓ ${++n} ${name}`);

// Kayıt
let r = await call("POST", "/api/register", { shopName: "Cep Atölyesi", username: "Ahmet", password: "gizli123", device: "test" });
assert.equal(r.status, 200); assert.equal(r.body.user.username, "ahmet"); assert.equal(r.body.user.role, "owner"); assert.equal(r.body.shop.name, "Cep Atölyesi");
const owner = r.body.token; assert.match(owner, /^[0-9a-f]{64}$/);
assert.equal(env.DB.db.prepare("SELECT count(*) n FROM sessions WHERE token_hash = ?").get(owner).n, 0);   // anahtarın kendisi saklanmıyor
ok("kayıt");
assert.equal((await call("POST", "/api/register", { shopName: "B", username: "ahmet", password: "123456" })).status, 409);
assert.equal((await call("POST", "/api/register", { shopName: "B", username: "a", password: "123456" })).status, 400);
assert.equal((await call("POST", "/api/register", { shopName: "B", username: "mehmet", password: "123" })).status, 400);
ok("kayıt kuralları");

// Giriş
assert.equal((await call("POST", "/api/login", { username: "ahmet", password: "yanlis" })).status, 401);
assert.equal((await call("POST", "/api/login", { username: "yok", password: "gizli123" })).status, 401);
r = await call("POST", "/api/login", { username: " AHMET ", password: "gizli123" });
assert.equal(r.status, 200); const owner2 = r.body.token;
assert.equal((await call("GET", "/api/me", null, owner2)).body.shop.name, "Cep Atölyesi");
assert.equal((await call("GET", "/api/me", null, "f".repeat(64))).status, 401);
assert.equal((await call("GET", "/api/me")).status, 401);
ok("giriş");

// Çalışan
r = await call("POST", "/api/users", { username: "usta1", password: "usta1234", name: "Usta" }, owner);
assert.equal(r.status, 200); const ustaId = r.body.user.id; assert.equal(r.body.user.role, "staff");
const staff = (await call("POST", "/api/login", { username: "usta1", password: "usta1234" })).body.token;
assert.equal((await call("POST", "/api/users", { username: "usta2", password: "123456" }, staff)).status, 403);
assert.equal((await call("GET", "/api/users", null, staff)).body.users.length, 2);
ok("çalışan ekleme ve yetki");

// Eşitleme: sahip yazar, çalışan çeker
r = await call("POST", "/api/sync", { since: 0, changes: [
  { c: "repairs", i: "r1", d: JSON.stringify({ id: "r1", name: "Ali" }) },
  { c: "tx", i: "t1", d: JSON.stringify({ id: "t1", amt: 100 }) },
] }, owner);
assert.equal(r.status, 200); assert.equal(r.body.seq, 2); assert.equal(r.body.changes.length, 2);
r = await call("POST", "/api/sync", { since: 0, changes: [] }, staff);
assert.deepEqual(r.body.changes.map((x) => [x.c, x.i, JSON.parse(x.d).id]), [["repairs", "r1", "r1"], ["tx", "t1", "t1"]]);
// Çalışan değiştirir ve siler; sahip yalnızca yenileri alır
r = await call("POST", "/api/sync", { since: 2, changes: [
  { c: "repairs", i: "r1", d: JSON.stringify({ id: "r1", name: "Ali Veli" }) },
  { c: "tx", i: "t1", d: null },
] }, staff);
assert.equal(r.body.seq, 4);
r = await call("POST", "/api/sync", { since: 2, changes: [] }, owner);
assert.deepEqual(r.body.changes.map((x) => [x.i, x.d && JSON.parse(x.d).name, x.s]), [["r1", "Ali Veli", 3], ["t1", null, 4]]);
assert.equal(env.DB.db.prepare("SELECT updated_by FROM records WHERE id = 'r1'").get().updated_by, "usta1");
ok("eşitleme, değişiklik ve silme");

// Başka dükkan göremez
const other = (await call("POST", "/api/register", { shopName: "Öteki", username: "oteki", password: "123456" })).body.token;
r = await call("POST", "/api/sync", { since: 0, changes: [{ c: "repairs", i: "r1", d: "{\"x\":1}" }] }, other);
assert.equal(r.body.changes.length, 1); assert.equal(r.body.seq, 1);
assert.equal(JSON.parse((await call("POST", "/api/sync", { since: 0 }, owner)).body.changes.find((x) => x.i === "r1").d).name, "Ali Veli");
ok("dükkanlar birbirini görmez");

// Geçersiz istekler
assert.equal((await call("POST", "/api/sync", { since: 0, changes: [{ c: "kotu", i: "x", d: "{}" }] }, owner)).status, 400);
assert.equal((await call("POST", "/api/sync", { since: 0, changes: [{ c: "tx", i: "x", d: "a".repeat(70000) }] }, owner)).status, 400);
assert.equal((await call("POST", "/api/sync", { since: 0, changes: Array.from({ length: 501 }, (_, k) => ({ c: "tx", i: "k" + k, d: "{}" })) }, owner)).status, 413);
ok("geçersiz istekler");

// Çok kayıt: parça parça çekme
const many = Array.from({ length: 500 }, (_, k) => ({ c: "stockLog", i: "m" + k, d: "{}" }));
for (let k = 0; k < 5; k++) await call("POST", "/api/sync", { since: 0, changes: many.map((x) => ({ ...x, i: x.i + "_" + k })) }, other);
r = await call("POST", "/api/sync", { since: 0 }, other);
assert.equal(r.body.changes.length, 2000); assert.equal(r.body.more, true);
r = await call("POST", "/api/sync", { since: r.body.seq }, other);
assert.equal(r.body.changes.length, 501); assert.equal(r.body.more, false); assert.equal(r.body.seq, 2501);
ok("büyük veride parça parça çekme");

// Şifre değiştirme: diğer oturumlar kapanır
assert.equal((await call("POST", "/api/password", { old: "yanlis", new: "yeni1234" }, owner)).status, 401);
assert.equal((await call("POST", "/api/password", { old: "gizli123", new: "yeni1234" }, owner)).status, 200);
assert.equal((await call("GET", "/api/me", null, owner)).status, 200);
assert.equal((await call("GET", "/api/me", null, owner2)).status, 401);
assert.equal((await call("POST", "/api/login", { username: "ahmet", password: "yeni1234" })).status, 200);
ok("şifre değiştirme");

// Sahip çalışanın şifresini sıfırlar, sonra siler
assert.equal((await call("POST", `/api/users/${ustaId}/password`, { password: "sifirla1" }, owner)).status, 200);
assert.equal((await call("GET", "/api/me", null, staff)).status, 401);
assert.equal((await call("POST", "/api/login", { username: "usta1", password: "sifirla1" })).status, 200);
const meId = (await call("GET", "/api/me", null, owner)).body.user.id;
assert.equal((await call("DELETE", `/api/users/${meId}`, null, owner)).status, 400);
assert.equal((await call("DELETE", `/api/users/${ustaId}`, null, other)).status, 404);   // başka dükkanın kullanıcısı
assert.equal((await call("DELETE", `/api/users/${ustaId}`, null, owner)).status, 200);
assert.equal((await call("POST", "/api/login", { username: "usta1", password: "sifirla1" })).status, 401);
ok("şifre sıfırlama ve çalışan silme");

// 10 hatalı denemede kilit
for (let k = 0; k < 10; k++) await call("POST", "/api/login", { username: "oteki", password: "x" + k });
assert.equal((await call("POST", "/api/login", { username: "oteki", password: "123456" })).status, 429);
ok("hatalı denemede kilit");

// Çıkış
assert.equal((await call("POST", "/api/logout", null, other)).status, 200);
assert.equal((await call("GET", "/api/me", null, other)).status, 401);
ok("çıkış");
console.log("Hepsi geçti");
