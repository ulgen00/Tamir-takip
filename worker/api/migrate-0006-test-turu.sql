-- Cihaz testi: satın alınacak telefonlar için de (kind: repairs | phones); kaydedilmemiş cihazın modeli. Bir kez çalıştırılır.
ALTER TABLE tests ADD COLUMN kind TEXT NOT NULL DEFAULT 'repairs';
ALTER TABLE tests ADD COLUMN model TEXT NOT NULL DEFAULT '';
