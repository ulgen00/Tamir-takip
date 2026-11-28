-- Var olan veritabanına çalışan yetkileri sütunu (bir kez çalıştırılır)
ALTER TABLE users ADD COLUMN perms TEXT NOT NULL DEFAULT '';
