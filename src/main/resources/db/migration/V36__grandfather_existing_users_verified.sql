-- Users who existed before email verification was introduced have no
-- email_verification_token (it was never generated for them).  Treat them as
-- already verified so they are not locked out after the V35 migration.
UPDATE users
SET email_verified = TRUE
WHERE email_verified = FALSE
  AND email_verification_token IS NULL;
