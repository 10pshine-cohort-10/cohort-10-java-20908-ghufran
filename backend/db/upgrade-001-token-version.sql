-- Run this ONCE, only on a database that was created before tokens had versions.
-- A new database made from schema.sql already has both changes.
-- Works on MySQL and SQL Server. Select your database first (MySQL: mysql -u root -p contact_db).
--
-- IF IT STOPS HALF WAY: do not simply run the whole file again. MySQL saves ALTER TABLE as soon as it
-- finishes, so the column can exist while the index is still missing. A second run then stops with
-- "Duplicate column name 'token_version'" before it reaches the index. In that case:
--   1. check that the column exists (MySQL: SHOW COLUMNS FROM users LIKE 'token_version';)
--   2. run ONLY the CREATE INDEX line below.
-- If that line says the index already exists, the upgrade is complete.
ALTER TABLE users ADD token_version INT NOT NULL DEFAULT 0;
CREATE INDEX ix_contacts_deleted_at ON contacts(deleted_at);
