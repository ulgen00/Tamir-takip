-- Cihaz testi oturumları (QR ile açılan test sayfası). Bir kez çalıştırılır; var olan verilere dokunmaz.
CREATE TABLE IF NOT EXISTS tests (
  token TEXT PRIMARY KEY,
  shop_id TEXT NOT NULL,
  branch TEXT NOT NULL,
  repair_id TEXT NOT NULL,
  created INTEGER NOT NULL,
  expires INTEGER NOT NULL,
  result TEXT,
  done_at INTEGER
);
CREATE INDEX IF NOT EXISTS tests_shop ON tests(shop_id, repair_id);
