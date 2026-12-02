-- Müşteri cihaz durumu bağlantıları: cihazio.com/d/<token> (token tamir kaydındaki "pub" alanı; eşitlemede eklenir)
CREATE TABLE IF NOT EXISTS links (
  token TEXT PRIMARY KEY,
  shop_id TEXT NOT NULL,
  branch TEXT NOT NULL,
  coll TEXT NOT NULL,
  id TEXT NOT NULL,
  created INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS links_shop ON links(shop_id);
