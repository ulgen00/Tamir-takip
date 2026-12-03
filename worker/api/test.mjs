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
const inv = mails.at(-1); assert.equal(inv.purpose, "invite"); assert.equal(inv.to, "usta@ornek.com"); assert.match(inv.subject, /sizi Cihazio'ya davet etti/);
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
assert.deepEqual((await call("POST", "/api/sync", { since: 0 }, staff)).body.me, { role: "staff", perms: { stok_ekle: true, kasa_gor: false }, branches: [{ id: "ana", name: "Merkez" }] });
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

// Başka işletme göremez
await call("POST", "/api/register", { shopName: "Öteki", email: "oteki@ornek.com", password: "123456" });
const other = (await call("POST", "/api/verify", { email: "oteki@ornek.com", code: lastCode("oteki@ornek.com", "verify") })).body.token;
r = await call("POST", "/api/sync", { since: 0, changes: [{ c: "repairs", i: "r1", d: "{\"x\":1}" }] }, other);
assert.equal(r.body.changes.length, 1); assert.equal(r.body.seq, 1);
assert.equal(JSON.parse((await call("POST", "/api/sync", { since: 0 }, owner)).body.changes.find((x) => x.i === "r1").d).name, "Ali Veli");
assert.equal((await call("DELETE", `/api/users/${ustaId}`, null, other)).status, 404);
ok("işletmeler birbirini görmez");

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

// Mağazalar: kayıtlar ayrı; çalışan yalnızca kendi mağazaları; sahip toplu özet ve transfer
{
  await call("POST", "/api/register", { shopName: "Zincir", email: "zincir@ornek.com", password: "123456" });
  const own = (await call("POST", "/api/verify", { email: "zincir@ornek.com", code: lastCode("zincir@ornek.com", "verify") })).body;
  assert.deepEqual(own.user.branches, [{ id: "ana", name: "Merkez" }]);
  const tok = own.token;
  r = await call("POST", "/api/branches", { name: "Kadıköy" }, tok); assert.equal(r.status, 200); const kd = r.body.branch.id;
  assert.deepEqual((await call("GET", "/api/branches", null, tok)).body.branches.map((b) => b.name), ["Merkez", "Kadıköy"]);
  // Ayrı kayıtlar
  await call("POST", "/api/sync", { since: 0, branch: "ana", changes: [
    { c: "tx", i: "a1", d: JSON.stringify({ id: "a1", type: "in", amt: 1000, date: "2026-11-05" }) },
    { c: "stock", i: "s1", d: JSON.stringify({ id: "s1", kind: "parca", name: "iPhone 11 ekran", qty: 5, cost: 800, price: 0, min: 0, note: "" }) },
    { c: "repairs", i: "r1", d: JSON.stringify({ id: "r1", st: 0 }) },
  ] }, tok);
  await call("POST", "/api/sync", { since: 0, branch: kd, changes: [
    { c: "tx", i: "k1", d: JSON.stringify({ id: "k1", type: "in", amt: 300, date: "2026-11-09" }) },
    { c: "tx", i: "k2", d: JSON.stringify({ id: "k2", type: "out", amt: 100, date: "2026-11-09" }) },
    { c: "tx", i: "k3", d: JSON.stringify({ id: "k3", type: "in", amt: 999, date: "2026-10-09" }) },
  ] }, tok);
  assert.deepEqual((await call("POST", "/api/sync", { since: 0, branch: "ana" }, tok)).body.changes.map((x) => x.i).sort(), ["a1", "r1", "s1"]);
  assert.deepEqual((await call("POST", "/api/sync", { since: 0, branch: kd }, tok)).body.changes.map((x) => x.i).sort(), ["k1", "k2", "k3"]);
  // Aynı kimlik iki mağazada ayrı kayıt
  await call("POST", "/api/sync", { since: 0, branch: kd, changes: [{ c: "repairs", i: "r1", d: JSON.stringify({ id: "r1", st: 3 }) }] }, tok);
  assert.equal(JSON.parse((await call("POST", "/api/sync", { since: 0, branch: "ana" }, tok)).body.changes.find((x) => x.i === "r1").d).st, 0);
  // Çalışan: yalnızca Kadıköy
  await call("POST", "/api/users", { email: "kd@ornek.com" }, tok);
  const st = (await call("POST", "/api/reset", { email: "kd@ornek.com", code: lastCode("kd@ornek.com", "invite"), password: "123456" })).body;
  assert.deepEqual(st.user.branches.map((b) => b.id), ["ana"]);   // varsayılan merkez
  const sid = st.user.id;
  assert.equal((await call("POST", `/api/users/${sid}/branches`, { branches: [kd] }, st.token)).status, 403);
  assert.equal((await call("POST", `/api/users/${sid}/branches`, { branches: [] }, tok)).status, 400);
  assert.equal((await call("POST", `/api/users/${sid}/branches`, { branches: [kd, "yokyok"] }, tok)).status, 200);
  assert.deepEqual((await call("GET", "/api/users", null, tok)).body.users.find((u) => u.id === sid).branches, [kd]);
  assert.equal((await call("POST", "/api/sync", { since: 0, branch: "ana" }, st.token)).status, 403);
  r = await call("POST", "/api/sync", { since: 0, branch: kd }, st.token);
  assert.equal(r.status, 200); assert.deepEqual(r.body.me.branches, [{ id: kd, name: "Kadıköy" }]);
  // Toplu özet (yalnızca sahip)
  assert.equal((await call("GET", "/api/summary?month=2026-11", null, st.token)).status, 403);
  r = await call("GET", "/api/summary?month=2026-11", null, tok);
  assert.deepEqual(r.body.branches.map((b) => [b.name, b.income, b.expense, b.open]), [["Merkez", 1000, 0, 1], ["Kadıköy", 300, 100, 0]]);
  // Transfer: merkezden Kadıköy'e 2 ekran; hedefte aynı adlı ürün yoksa açılır, varsa eklenir
  assert.equal((await call("POST", "/api/transfer", { from: "ana", to: kd, id: "s1", qty: 9 }, tok)).status, 400);
  r = await call("POST", "/api/transfer", { from: "ana", to: kd, id: "s1", qty: 2 }, tok);
  assert.equal(r.status, 200); assert.equal(r.body.from.qty, 3); assert.equal(r.body.to.qty, 2);
  r = await call("POST", "/api/transfer", { from: "ana", to: kd, id: "s1", qty: 1 }, tok);
  assert.equal(r.body.to.qty, 3);
  const kdStock = (await call("POST", "/api/sync", { since: 0, branch: kd }, tok)).body.changes.filter((x) => x.c === "stock");
  assert.equal(kdStock.length, 1); assert.equal(JSON.parse(kdStock[0].d).qty, 3); assert.equal(JSON.parse(kdStock[0].d).cost, 800);
  const logs = (await call("POST", "/api/sync", { since: 0, branch: "ana" }, tok)).body.changes.filter((x) => x.c === "stockLog").map((x) => JSON.parse(x.d));
  assert.deepEqual(logs.map((l) => [l.delta, l.note]), [[-2, "Kadıköy mağazasına gönderildi"], [-1, "Kadıköy mağazasına gönderildi"]]);
  assert.equal((await call("POST", "/api/transfer", { from: "ana", to: kd, id: "s1", qty: 1 }, st.token)).status, 403);
  // Bütün işletme özeti: iki mağazanın parası, birleşik stok ve stok giriş-çıkışları (yalnızca sahip)
  assert.equal((await call("GET", "/api/overview?month=" + new Date().toISOString().slice(0, 7), null, st.token)).status, 403);
  r = await call("GET", "/api/overview?month=2026-11", null, tok);
  assert.equal(r.status, 200);
  assert.deepEqual(r.body.branches.map((b) => [b.name, b.income, b.expense, b.open]), [["Merkez", 1000, 0, 1], ["Kadıköy", 300, 100, 0]]);
  assert.equal(r.body.tx.length, 3); assert.ok(r.body.tx.every((x) => x.b && x.type));
  assert.equal(r.body.cats.reduce((t, c) => t + (c.type === "in" ? c.total : 0), 0), 1300);
  const ekran = r.body.stock.find((x) => x.per.length === 2);
  assert.ok(ekran, JSON.stringify(r.body.stock)); assert.equal(ekran.qty, 5);   // merkezde 2 + Kadıköy'de 3
  const month = new Date(Date.now() + 3 * 3600000).toISOString().slice(0, 7);
  const mv = (await call("GET", "/api/overview?month=" + month, null, tok)).body.moves;
  assert.ok(mv.some((m) => m.delta === 3 || m.delta === 2), JSON.stringify(mv)); assert.ok(mv.every((m) => m.name !== "Silinmiş ürün"));
  // Mağaza silme: kaydı varsa olmaz, merkez hiç silinmez; ad değişir
  assert.equal((await call("DELETE", `/api/branches/${kd}`, null, tok)).status, 400);
  assert.equal((await call("DELETE", "/api/branches/ana", null, tok)).status, 400);
  assert.equal((await call("POST", `/api/branches/${kd}`, { name: "Kadıköy Mağaza" }, tok)).status, 200);
  const bos = (await call("POST", "/api/branches", { name: "Boş" }, tok)).body.branch.id;
  assert.equal((await call("DELETE", `/api/branches/${bos}`, null, tok)).status, 200);
  assert.deepEqual((await call("GET", "/api/branches", null, tok)).body.branches.map((b) => b.name), ["Merkez", "Kadıköy Mağaza"]);
  // Davette yetki ve mağaza: katıldığı anda geçerli
  r = await call("POST", "/api/users", { email: "yeni@ornek.com", name: "Yeni", perms: { kasa_gor: true, stok_ekle: false }, branches: [kd] }, tok);
  assert.equal(r.status, 200); assert.deepEqual(r.body.user.perms, { kasa_gor: true, stok_ekle: false }); assert.deepEqual(r.body.user.branches, [kd]);
  const yeni = (await call("POST", "/api/reset", { email: "yeni@ornek.com", code: lastCode("yeni@ornek.com", "invite"), password: "123456" })).body;
  assert.deepEqual(yeni.user.perms, { kasa_gor: true, stok_ekle: false }); assert.deepEqual(yeni.user.branches.map((x) => x.id), [kd]);
  assert.equal((await call("POST", "/api/users", { email: "kotu@ornek.com", perms: { "X": 1 } }, tok)).status, 400);
  assert.equal((await call("POST", "/api/users", { email: "kotu@ornek.com", branches: ["yokyok"] }, tok)).status, 400);
  ok("mağazalar, çalışan mağazaları, toplu özet, transfer, davette yetki/mağaza");
}

// Var olan veritabanının mağazalara taşınması (migrate-0003); eski şema dosyası verilirse (ESKI_SEMA=...)
if (process.env.ESKI_SEMA) {
  const { DatabaseSync } = await import("node:sqlite");
  const { readFileSync } = await import("node:fs");
  const db = new DatabaseSync(":memory:");
  db.exec(readFileSync(process.env.ESKI_SEMA, "utf8"));
  db.exec("INSERT INTO shops VALUES ('d1', 'Eski', 1); INSERT INTO meta VALUES ('d1', 2);");
  db.exec("INSERT INTO users (id, shop_id, email, role, created) VALUES ('u1', 'd1', 'e@x.co', 'owner', 1)");
  db.exec("INSERT INTO records (shop_id, coll, id, data, deleted, seq, updated_at) VALUES ('d1', 'repairs', 'r1', '{}', 0, 1, 1), ('d1', 'tx', 't1', '{}', 0, 2, 1)");
  db.exec(readFileSync(new URL("./migrate-0003-subeler.sql", import.meta.url), "utf8"));
  assert.deepEqual(db.prepare("SELECT branch, id FROM records ORDER BY seq").all().map((x) => [x.branch, x.id]), [["ana", "r1"], ["ana", "t1"]]);
  assert.deepEqual(db.prepare("SELECT shop_id, id, name FROM branches").all().map((x) => ({ ...x })), [{ shop_id: "d1", id: "ana", name: "Merkez" }]);
  assert.equal(db.prepare("SELECT branches FROM users").get().branches, "");
  ok("eski veritabanının taşınması");
}

// Fotoğraflar: yükle, indir, başka işletme göremez, sil
{
  const tok = (await call("POST", "/api/login", { email: "zincir@ornek.com", password: "123456" })).body.token;
  const img = Buffer.from("sahte-jpeg-" + "x".repeat(5000)).toString("base64");
  assert.equal((await call("PUT", "/api/photos/abc123", { data: img }, tok)).status, 200);
  assert.equal((await call("GET", "/api/photos/abc123", null, tok)).body.data, img);
  const other = (await call("POST", "/api/login", { email: "ahmet@ornek.com", password: "baska123" })).body.token;
  assert.equal((await call("GET", "/api/photos/abc123", null, other)).status, 404);
  assert.equal((await call("PUT", "/api/photos/abc123", { data: "a".repeat(1_400_001) }, tok)).status, 400);
  assert.equal((await call("PUT", "/api/photos/abc123", { data: "<script>" }, tok)).status, 400);
  assert.equal((await call("GET", "/api/photos/abc123")).status, 401);
  assert.equal((await call("DELETE", "/api/photos/abc123", null, tok)).status, 200);
  assert.equal((await call("GET", "/api/photos/abc123", null, tok)).status, 404);
  ok("fotoğraflar");
}

// Hesap silme: çalışan kendi hesabını, sahip bütün işletmeyi; web formu; sayfalar
{
  const reg = async (email, shop) => { await call("POST", "/api/register", { shopName: shop, email, password: "123456" }); return (await call("POST", "/api/verify", { email, code: lastCode(email, "verify") })).body.token; };
  const t = await reg("sil@ornek.com", "Silinecek");
  await call("POST", "/api/users", { email: "silusta@ornek.com" }, t);
  const st = (await call("POST", "/api/reset", { email: "silusta@ornek.com", code: lastCode("silusta@ornek.com", "invite"), password: "123456" })).body.token;
  await call("POST", "/api/sync", { since: 0, changes: [{ c: "repairs", i: "r1", d: "{}" }] }, t);
  await call("PUT", "/api/photos/silfoto1", { data: "aGVsbG8=" }, t);
  // Çalışan: yanlış şifre olmaz; doğru şifreyle yalnızca kendisi silinir
  assert.equal((await call("POST", "/api/account/delete", { password: "yanlis" }, st)).status, 401);
  r = await call("POST", "/api/account/delete", { password: "123456" }, st);
  assert.equal(r.status, 200); assert.equal(r.body.message, "Hesabınız silindi.");
  assert.equal((await call("GET", "/api/me", null, st)).status, 401);
  assert.equal((await call("POST", "/api/sync", { since: 0 }, t)).body.changes.length, 1);   // işletme kayıtları duruyor
  // Sahip: web formundan; işletmenin her şeyi silinir
  assert.equal((await call("POST", "/api/account/delete-web", { email: "sil@ornek.com", password: "x" })).status, 401);
  r = await call("POST", "/api/account/delete-web", { email: "SIL@ornek.com", password: "123456" });
  assert.equal(r.status, 200); assert.equal(r.body.message, "Hesabınız ve işletmenin bütün kayıtları silindi.");
  const db = env.DB.db;
  for (const [tbl, w] of [["shops", "name = 'Silinecek'"], ["users", "email LIKE 'sil%@ornek.com'"], ["photos", "id = 'silfoto1'"], ["records", "shop_id NOT IN (SELECT id FROM shops)"], ["branches", "shop_id NOT IN (SELECT id FROM shops)"]])
    assert.equal(db.prepare(`SELECT count(*) n FROM ${tbl} WHERE ${w}`).get().n, 0, tbl);
  assert.equal((await call("POST", "/api/login", { email: "sil@ornek.com", password: "123456" })).status, 401);
  // Sayfalar
  for (const path of ["/gizlilik", "/hesap-sil"]) {
    const res = await worker.fetch(new Request("https://x.test" + path), env);
    assert.equal(res.status, 200); assert.match(res.headers.get("Content-Type"), /text\/html/);
    const html = await res.text(); assert.match(html, path === "/gizlilik" ? /bağlantılı değildir/ : /Hesabımı kalıcı olarak sil/);
  }
  // Tanıtım sitesi: ana sayfa, ekran görüntüleri, www yönlendirmesi
  { const res = await worker.fetch(new Request("https://cihazio.com/"), env); assert.equal(res.status, 200); assert.match(await res.text(), /mağazanızın <span>defteri/); }
  { const res = await worker.fetch(new Request("https://cihazio.com/img/tamir.jpg"), env); assert.equal(res.status, 200); assert.equal(res.headers.get("Content-Type"), "image/jpeg");
    const b = new Uint8Array(await res.arrayBuffer()); assert.deepEqual([b[0], b[1]], [0xff, 0xd8]); }
  assert.equal((await worker.fetch(new Request("https://cihazio.com/img/yok.jpg"), env)).status, 404);
  { const res = await worker.fetch(new Request("https://www.cihazio.com/gizlilik?a=1"), env); assert.equal(res.status, 301); assert.equal(res.headers.get("Location"), "https://cihazio.com/gizlilik?a=1"); }
  ok("hesap silme ve web sayfaları");
}

// Cihaz testi: oturum aç, sayfa açılır, sonuç gönderilir, uygulama okur; başka işletme göremez; süre dolunca kapanır
{
  const reg = async (email, shop) => { await call("POST", "/api/register", { shopName: shop, email, password: "123456" }); return (await call("POST", "/api/verify", { email, code: lastCode(email, "verify") })).body.token; };
  const t = await reg("testci@ornek.com", "Test Dükkanı");
  await call("POST", "/api/sync", { since: 0, changes: [{ c: "repairs", i: "rt1", d: JSON.stringify({ id: "rt1", model: "iPhone 13", name: "Gizli Müşteri" }) }] }, t);
  assert.equal((await call("POST", "/api/tests", { repair: "rt1", branch: "yok" }, t)).status, 403);
  r = await call("POST", "/api/tests", { repair: "rt1" }, t);
  assert.equal(r.status, 200); const tok = r.body.token; assert.match(r.body.url, /\/t\/[0-9a-f]{20}$/);
  assert.equal((await call("GET", "/api/tests/" + tok, null, t)).body.status, "waiting");
  let res = await worker.fetch(new Request("https://x.test/t/" + tok), env);
  assert.equal(res.status, 200); let html = await res.text();
  assert.match(html, /Cihaz testi/); assert.match(html, /iPhone 13/); assert.match(html, /Test Dükkanı/); assert.doesNotMatch(html, /Gizli Müşteri/);
  res = await worker.fetch(new Request("https://x.test/t/" + tok + "/sonuc", { method: "POST", headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ items: [{ k: "dokunmatik", t: "Dokunmatik", r: "ok" }, { k: "hoparlor", t: "Hoparlör", r: "fail", n: "cızırtı" }, { k: "<x>", t: "kötü", r: "ok" }], note: "arka cam çatlak", device: "iPhone (iOS 18.1)" }) }), env);
  assert.equal(res.status, 200);
  r = await call("GET", "/api/tests/" + tok, null, t);
  assert.equal(r.body.status, "done"); assert.equal(r.body.result.items.length, 2); assert.equal(r.body.result.items[1].n, "cızırtı"); assert.equal(r.body.result.note, "arka cam çatlak");
  // Başka işletme bu testi okuyamaz
  const t2 = await reg("baskasi@ornek.com", "Başka");
  assert.equal((await call("GET", "/api/tests/" + tok, null, t2)).status, 404);
  // Süre dolunca sayfa açılmaz, sonuç gönderilemez
  env.DB.db.prepare("UPDATE tests SET expires = 1 WHERE token = ?").run(tok);
  assert.equal((await worker.fetch(new Request("https://x.test/t/" + tok), env)).status, 404);
  assert.equal((await worker.fetch(new Request("https://x.test/t/" + tok + "/sonuc", { method: "POST", body: "{}" }), env)).status, 404);
  assert.equal((await worker.fetch(new Request("https://x.test/t/0000000000000000000a"), env)).status, 404);
  // Satın alınacak telefon: kayıt henüz yokken gönderilen model sayfada görünür
  r = await call("POST", "/api/tests", { repair: "yenitel1", kind: "phones", model: "Samsung Galaxy S21" }, t);
  assert.equal(r.status, 200);
  html = await (await worker.fetch(new Request("https://x.test/t/" + r.body.token), env)).text();
  assert.match(html, /Samsung Galaxy S21/);
  ok("cihaz testi (QR)");
}

// Müşteri cihaz durumu sayfası: kayıttaki "pub" kodu eşitlemede bağlanır; ilk ad, durum, ücret görünür; telefon, IMEI, kilit görünmez
{
  const reg = async (email, shop) => { await call("POST", "/api/register", { shopName: shop, email, password: "123456" }); return (await call("POST", "/api/verify", { email, code: lastCode(email, "verify") })).body.token; };
  const t = await reg("durum@ornek.com", "Durum Telekom");
  const pub = "0123456789abcdef0123";
  const rec = { id: "rd1", date: "2026-12-01", name: "Ayşe Yılmaz", phone: "05321234567", model: "iPhone 13", issue: "Ekran kırık", imei: "356015060194519",
    price: 2500, deposit: 500, st: 4, lockType: "pin", lock: "4321", changed: ["Ekran", "Flex kablo"], pub };
  await call("POST", "/api/sync", { since: 0, changes: [{ c: "repairs", i: "rd1", d: JSON.stringify(rec) }] }, t);
  let res = await worker.fetch(new Request("https://cihazio.com/d/" + pub), env);
  assert.equal(res.status, 200); let html = await res.text();
  for (const s of ["Merhaba Ayşe", "Durum Telekom", "iPhone 13", "Parça bekleniyor", "2.500 ₺", "Teslimde ödenecek", "2.000 ₺", "Flex kablo"]) assert.ok(html.includes(s), s);
  for (const s of ["Yılmaz", "0532", "356015060194519", "4321"]) assert.ok(!html.includes(s), "gizli: " + s);
  // Durum değişince sayfa da değişir; teslimde garanti görünür
  await call("POST", "/api/sync", { since: 0, changes: [{ c: "repairs", i: "rd1", d: JSON.stringify({ ...rec, st: 3, doneDate: "2026-12-05", warranty: 3 }) }] }, t);
  html = await (await worker.fetch(new Request("https://cihazio.com/d/" + pub), env)).text();
  assert.match(html, /Teslim edildi/); assert.match(html, /05\.03\.2027 tarihine kadar/); assert.doesNotMatch(html, /Teslimde ödenecek/);
  // Başka işletme aynı kodu kendi kaydına bağlayamaz
  const t2 = await reg("korsan@ornek.com", "Korsan");
  await call("POST", "/api/sync", { since: 0, changes: [{ c: "repairs", i: "x1", d: JSON.stringify({ id: "x1", model: "Sahte", name: "Kötü", pub }) }] }, t2);
  html = await (await worker.fetch(new Request("https://cihazio.com/d/" + pub), env)).text();
  assert.match(html, /iPhone 13/); assert.doesNotMatch(html, /Sahte/);
  // Kayıt silinince ya da kod bilinmiyorsa sayfa açılmaz
  await call("POST", "/api/sync", { since: 0, changes: [{ c: "repairs", i: "rd1", d: null }] }, t);
  assert.equal((await worker.fetch(new Request("https://cihazio.com/d/" + pub), env)).status, 404);
  assert.equal((await worker.fetch(new Request("https://cihazio.com/d/ffffffffffffffffffff"), env)).status, 404);
  ok("müşteri cihaz durumu sayfası");
}

// Sitede tamir takibi: kayıt no (son 6 hane) + telefon ile sorgu
{
  const post = (no, tel, ip = "1.1.1.1") => worker.fetch(new Request("https://cihazio.com/takip", { method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded", "CF-Connecting-IP": ip }, body: new URLSearchParams({ no, tel }) }), env);
  let res = await worker.fetch(new Request("https://cihazio.com/takip"), env);
  assert.equal(res.status, 200); assert.match(await res.text(), /name="no"/);
  assert.match(await (await worker.fetch(new Request("https://cihazio.com/"), env)).text(), /id="takip"[\s\S]*action="\/takip"/);
  const t = (await call("POST", "/api/login", { email: "durum@ornek.com", password: "123456" })).body.token;
  const rec = { id: "mk1x9zq3ab7k2p", date: "2026-12-01", name: "Mehmet Kaya", phone: "0 (544) 111 22 33", model: "Redmi Note 12", issue: "Şarj olmuyor", price: 900, st: 2 };
  await call("POST", "/api/sync", { since: 0, changes: [{ c: "repairs", i: rec.id, d: JSON.stringify(rec) }] }, t);
  res = await post("ab7k2p", "+90 544 111 2233");
  assert.equal(res.status, 200); let html = await res.text();
  for (const s of ["Merhaba Mehmet", "Redmi Note 12", "Durum Telekom", "Hazır"]) assert.ok(html.includes(s), s);
  for (const s of ["Kaya", "544"]) assert.ok(!html.includes(s), "gizli: " + s);
  assert.equal((await post("AB7K2P", "05441112299")).status, 404);   // telefon tutmuyor
  assert.equal((await post("ZZZZZZ", "05441112233")).status, 404);   // numara yok
  assert.equal((await post("ab", "0544")).status, 400);
  // Durum bağlantısı varsa ona yönlendirilir
  const pub = "fedcba9876543210fedc";
  await call("POST", "/api/sync", { since: 0, changes: [{ c: "repairs", i: rec.id, d: JSON.stringify({ ...rec, pub }) }] }, t);
  res = await post("AB7K2P", "05441112233");
  assert.equal(res.status, 303); assert.equal(res.headers.get("Location"), "/d/" + pub);
  // Çok deneme engellenir
  let last; for (let i = 0; i < 16; i++) last = await post("QQQQQQ", "05441112233", "9.9.9.9");
  assert.equal(last.status, 429);
  ok("sitede tamir takibi");
}

// Mail gönderilemezse kayıt hata verir (gerçek ortamda anahtar yoksa)
const env2 = { DB: fakeD1() };
const r2 = await worker.fetch(new Request("https://x.test/api/register", { method: "POST", body: JSON.stringify({ shopName: "A", email: "a@ornek.com", password: "123456" }) }), env2);
assert.equal(r2.status, 502); assert.match((await r2.json()).error, /E-posta gönderilemedi/);
ok("mail ayarı yoksa anlaşılır hata");
console.log("Hepsi geçti");
