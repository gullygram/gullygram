-- V45: Standalone run logs for challenges.
--
-- Members self-log runs toward a challenge directly (no session / no QR / no
-- coach present). Each log carries distance + time; the service computes pace
-- and flags implausible entries (kept in standings but marked for review).
-- Challenge standings sum these per user. Idempotent for safe re-runs.

CREATE TABLE IF NOT EXISTS challenge_run_logs (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    challenge_id         UUID NOT NULL REFERENCES circle_challenges(id) ON DELETE CASCADE,
    user_id              UUID NOT NULL REFERENCES users(id),
    distance_km          NUMERIC(6,2) NOT NULL,
    duration_seconds     INTEGER,
    pace_seconds_per_km  INTEGER,
    source               VARCHAR(20) NOT NULL DEFAULT 'MANUAL',
    flagged              BOOLEAN NOT NULL DEFAULT FALSE,
    flag_reason          VARCHAR(120),
    logged_at            TIMESTAMP NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_challenge_run_logs_challenge ON challenge_run_logs (challenge_id);
