-- Run this ONCE, only on a database that was created before tokens had versions.
-- A new database made from schema.sql already has both changes.
-- Works on MySQL and SQL Server. Select your database first (MySQL: mysql -u root -p contact_db).
ALTER TABLE users ADD token_version INT NOT NULL DEFAULT 0;
CREATE INDEX ix_contacts_deleted_at ON contacts(deleted_at);
