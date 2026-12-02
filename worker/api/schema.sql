-- Cihazio online sistem veritabanı (Cloudflare D1 / SQLite)

CREATE TABLE IF NOT EXISTS shops (
  id TEXT PRIMARY KEY,
  name TEXT NOT NULL,
  created INTEGER NOT NULL
);

-- Mağazalar: her işletmenin en az bir mağazası vardır ("ana", adı "Merkez"). Kayıtlar mağazaya göre ayrıdır.
CREATE TABLE IF NOT EXISTS branches (
  shop_id TEXT NOT NULL,
  id TEXT NOT NULL,
  name TEXT NOT NULL,
  created INTEGER NOT NULL,
  PRIMARY KEY (shop_id, id)
);

-- Kullanıcılar: işletme sahibi (owner) ve çalışanlar (staff). E-postayla girilir; e-posta kodla doğrulanır.
-- Şifre PBKDF2-SHA256 ile saklanır. Davet edilen çalışanın şifresi, davet kodunu girene kadar boştur.
CREATE TABLE IF NOT EXISTS users (
  id TEXT PRIMARY KEY,
  shop_id TEXT NOT NULL REFERENCES shops(id),
  email TEXT NOT NULL UNIQUE,
  name TEXT NOT NULL DEFAULT '',
  role TEXT NOT NULL,
  hash TEXT NOT NULL DEFAULT '',
  salt TEXT NOT NULL DEFAULT '',
  iter INTEGER NOT NULL DEFAULT 0,
  verified INTEGER NOT NULL DEFAULT 0,
  -- Çalışan yetkileri: JSON {"stok_ekle": true, ...}; boş = uygulamanın varsayılanları. Sahip her şeyi yapabilir.
  perms TEXT NOT NULL DEFAULT '',
  -- Çalışanın erişebildiği mağazalar: JSON ["ana", ...]; boş = yalnızca "ana". Sahip hepsine erişir.
  branches TEXT NOT NULL DEFAULT '',
  created INTEGER NOT NULL,
  fails INTEGER NOT NULL DEFAULT 0,
  locked_until INTEGER NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS users_shop ON users(shop_id);

-- Oturumlar: istemcide rastgele anahtar, burada yalnızca SHA-256 özeti tutulur
CREATE TABLE IF NOT EXISTS sessions (
  token_hash TEXT PRIMARY KEY,
  user_id TEXT NOT NULL,
  shop_id TEXT NOT NULL,
  created INTEGER NOT NULL,
  last_used INTEGER NOT NULL,
  expires INTEGER NOT NULL,
  device TEXT NOT NULL DEFAULT ''
);
CREATE INDEX IF NOT EXISTS sessions_user ON sessions(user_id);

-- Her işletmenin değişiklik sayacı: her kayıt değişikliği bir sonraki numarayı alır
CREATE TABLE IF NOT EXISTS meta (
  shop_id TEXT PRIMARY KEY,
  seq INTEGER NOT NULL DEFAULT 0
);

-- Kayıtlar: tamir, kasa, telefon, stok... her biri JSON metin; silinen kayıt deleted=1 olarak kalır
CREATE TABLE IF NOT EXISTS records (
  shop_id TEXT NOT NULL,
  branch TEXT NOT NULL DEFAULT 'ana',
  coll TEXT NOT NULL,
  id TEXT NOT NULL,
  data TEXT,
  deleted INTEGER NOT NULL DEFAULT 0,
  seq INTEGER NOT NULL,
  updated_by TEXT NOT NULL DEFAULT '',
  updated_at INTEGER NOT NULL,
  PRIMARY KEY (shop_id, branch, coll, id)
);
CREATE INDEX IF NOT EXISTS records_seq ON records(shop_id, branch, seq);

-- E-postayla gönderilen kodlar: verify (kayıt doğrulama), reset (şifremi unuttum), invite (çalışan daveti)
CREATE TABLE IF NOT EXISTS codes (
  email TEXT NOT NULL,
  purpose TEXT NOT NULL,
  code_hash TEXT NOT NULL,
  expires INTEGER NOT NULL,
  tries INTEGER NOT NULL DEFAULT 0,
  sent_at INTEGER NOT NULL,
  PRIMARY KEY (email, purpose)
);

-- Cihaz fotoğrafları (JPEG, base64). Kayıtlarda yalnızca kimlikleri tutulur; resimler ayrı indirilir.
CREATE TABLE IF NOT EXISTS photos (
  shop_id TEXT NOT NULL,
  id TEXT NOT NULL,
  data TEXT NOT NULL,
  size INTEGER NOT NULL,
  created INTEGER NOT NULL,
  created_by TEXT NOT NULL DEFAULT '',
  PRIMARY KEY (shop_id, id)
);

-- Cihaz testi oturumları: QR ile test edilen telefonda açılan sayfa sonuçları buraya yazar (2 saat geçerli)
CREATE TABLE IF NOT EXISTS tests (
  token TEXT PRIMARY KEY,
  shop_id TEXT NOT NULL,
  branch TEXT NOT NULL,
  repair_id TEXT NOT NULL,
  created INTEGER NOT NULL,
  expires INTEGER NOT NULL,
  result TEXT,
  done_at INTEGER,
  -- repairs (tamir) | phones (alım-satım); model: kayıt henüz kaydedilmediyse sayfada görünen model
  kind TEXT NOT NULL DEFAULT 'repairs',
  model TEXT NOT NULL DEFAULT ''
);
CREATE INDEX IF NOT EXISTS tests_shop ON tests(shop_id, repair_id);
CREATE TABLE IF NOT EXISTS links (
  token TEXT PRIMARY KEY,
  shop_id TEXT NOT NULL,
  branch TEXT NOT NULL,
  coll TEXT NOT NULL,
  id TEXT NOT NULL,
  created INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS links_shop ON links(shop_id);
