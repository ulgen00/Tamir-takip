-- Cihaz fotoğrafları tablosu (bir kez çalıştırılır)
CREATE TABLE IF NOT EXISTS photos (shop_id TEXT NOT NULL, id TEXT NOT NULL, data TEXT NOT NULL, size INTEGER NOT NULL,
  created INTEGER NOT NULL, created_by TEXT NOT NULL DEFAULT '', PRIMARY KEY (shop_id, id));
