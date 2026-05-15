-- Backfill email_verified for rows created before the column existed as NOT NULL.
-- The column was originally created by Hibernate ddl-auto as nullable; the
-- entity now declares nullable=false, which fails on existing NULL rows.

UPDATE users SET email_verified = FALSE WHERE email_verified IS NULL;

ALTER TABLE users
    ALTER COLUMN email_verified SET DEFAULT FALSE,
    ALTER COLUMN email_verified SET NOT NULL;
