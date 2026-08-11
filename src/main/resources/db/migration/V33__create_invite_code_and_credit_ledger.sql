-- V33: Per-person invite codes + credit ledger (B2).
--
-- Every circle member gets one code (e.g. "karan"). When someone installs
-- via gullygram.com/i/<code>, their first signup increments the inviter's
-- successful_installs counter and writes a credit row to invite_credit_ledger.
-- Credits are redeemable against future paid huddles; they cost ₹0 today.
--
-- The code column is globally unique so the redirect handler needs no extra
-- context beyond the slug itself.

CREATE TABLE IF NOT EXISTS invite_code (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code             VARCHAR(32) NOT NULL UNIQUE,
    owner_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    circle_id        UUID REFERENCES circles(id) ON DELETE SET NULL,
    created_at       TIMESTAMP NOT NULL DEFAULT now(),
    successful_installs INTEGER NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_invite_code_owner ON invite_code(owner_id);
CREATE INDEX IF NOT EXISTS idx_invite_code_circle ON invite_code(circle_id);

-- One credit row per successful install attributed to the inviter.
-- credited_user_id is the person who installed via the link.
CREATE TABLE IF NOT EXISTS invite_credit_ledger (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    invite_code_id   UUID NOT NULL REFERENCES invite_code(id) ON DELETE CASCADE,
    credited_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at       TIMESTAMP NOT NULL DEFAULT now(),
    redeemed         BOOLEAN NOT NULL DEFAULT FALSE,
    redeemed_at      TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_invite_credit_code ON invite_credit_ledger(invite_code_id);
CREATE INDEX IF NOT EXISTS idx_invite_credit_user ON invite_credit_ledger(credited_user_id);
