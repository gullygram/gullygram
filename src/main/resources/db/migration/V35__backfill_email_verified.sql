-- Email-verification columns. These were originally added implicitly by
-- Hibernate ddl-auto on some environments and not at all on others, so this
-- migration creates them idempotently and enforces the entity's NOT NULL
-- contract on email_verified.

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS email_verified BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS email_verification_token VARCHAR(255);

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS email_verification_expires_at TIMESTAMP;

-- Belt-and-braces: if the column already existed as nullable (Hibernate added
-- it without the constraint), backfill and enforce NOT NULL now.
UPDATE users SET email_verified = FALSE WHERE email_verified IS NULL;

ALTER TABLE users
    ALTER COLUMN email_verified SET DEFAULT FALSE,
    ALTER COLUMN email_verified SET NOT NULL;
