-- V40: Paid circle support — trial → paid subscription lifecycle.
--
-- Adds coach-side config on the circle (WhatsApp DM number, trial session
-- allowance, payout bank details) and per-member subscription state
-- (trial usage counter + paid expiry timestamp). The subscription_status
-- column is already a VARCHAR(20), so the new TRIAL / TRIAL_EXPIRED enum
-- values need no schema change — only the entity enum widens.
--
-- Idempotent for safe re-runs.

ALTER TABLE circles
    ADD COLUMN IF NOT EXISTS coach_whatsapp_number   VARCHAR(20),
    ADD COLUMN IF NOT EXISTS trial_sessions_allowed  INTEGER NOT NULL DEFAULT 1,
    ADD COLUMN IF NOT EXISTS coach_bank_account_holder VARCHAR(120),
    ADD COLUMN IF NOT EXISTS coach_bank_account_number VARCHAR(40),
    ADD COLUMN IF NOT EXISTS coach_bank_ifsc           VARCHAR(15);

ALTER TABLE circle_members
    ADD COLUMN IF NOT EXISTS trial_sessions_used     INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS subscription_expires_at TIMESTAMP;

-- Speeds up the nightly expiry sweep (ACTIVE rows past their expiry).
CREATE INDEX IF NOT EXISTS idx_circle_members_sub_expiry
    ON circle_members (subscription_status, subscription_expires_at);
