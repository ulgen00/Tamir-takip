-- Mağazalar (bir kez çalıştırılır). Var olan kayıtlar her işletmenin "ana" (Merkez) mağazasına geçer.
CREATE TABLE IF NOT EXISTS branches (shop_id TEXT NOT NULL, id TEXT NOT NULL, name TEXT NOT NULL, created INTEGER NOT NULL, PRIMARY KEY (shop_id, id));
INSERT OR IGNORE INTO branches (shop_id, id, name, created) SELECT id, 'ana', 'Merkez', created FROM shops;
ALTER TABLE users ADD COLUMN branches TEXT NOT NULL DEFAULT '';
CREATE TABLE records_new (shop_id TEXT NOT NULL, branch TEXT NOT NULL DEFAULT 'ana', coll TEXT NOT NULL, id TEXT NOT NULL, data TEXT,
  deleted INTEGER NOT NULL DEFAULT 0, seq INTEGER NOT NULL, updated_by TEXT NOT NULL DEFAULT '', updated_at INTEGER NOT NULL,
  PRIMARY KEY (shop_id, branch, coll, id));
INSERT INTO records_new (shop_id, branch, coll, id, data, deleted, seq, updated_by, updated_at)
  SELECT shop_id, 'ana', coll, id, data, deleted, seq, updated_by, updated_at FROM records;
DROP TABLE records;
ALTER TABLE records_new RENAME TO records;
CREATE INDEX IF NOT EXISTS records_seq ON records(shop_id, branch, seq);
