-- V31: Paste-or-type post-run submission (Strava-hybrid v0).
--
-- The running circle's after-action report and leaderboards both need
-- per-participant distance and time. Users can submit either by pasting
-- their public Strava activity URL (kept as a reference for now; a future
-- migration plugs in OAuth + auto-import) or by typing the numbers
-- manually. Either path stores the same canonical fields below so the
-- leaderboard service can treat them identically.
--
-- Fields live on huddle_participant (1:1 with a user's record for one
-- huddle) rather than a separate table — keeps the leaderboard joins
-- cheap and matches how the existing check-in fields are laid out.
--
-- Idempotent for safe re-runs.

ALTER TABLE huddle_participant
    ADD COLUMN IF NOT EXISTS run_distance_km    DECIMAL(6, 2);

ALTER TABLE huddle_participant
    ADD COLUMN IF NOT EXISTS run_duration_seconds INTEGER;

-- Pace stored explicitly (rather than computed each read) because the
-- leaderboard "fastest pace" query needs a MIN() and computing on the fly
-- forces a table scan. Kept in sync at write time by RunSubmissionService.
ALTER TABLE huddle_participant
    ADD COLUMN IF NOT EXISTS run_pace_seconds_per_km INTEGER;

ALTER TABLE huddle_participant
    ADD COLUMN IF NOT EXISTS run_source VARCHAR(20);

ALTER TABLE huddle_participant
    ADD COLUMN IF NOT EXISTS run_strava_url VARCHAR(500);

-- Numeric id parsed out of the Strava URL at submission time. Lets us
-- de-dupe in v1 when the OAuth-driven webhook auto-import lands without
-- another schema migration.
ALTER TABLE huddle_participant
    ADD COLUMN IF NOT EXISTS run_strava_activity_id BIGINT;

ALTER TABLE huddle_participant
    ADD COLUMN IF NOT EXISTS run_submitted_at TIMESTAMP;

-- Composite index for the per-circle weekly leaderboard query: filter by
-- huddle (joined to circle + endTime window), then aggregate by user. The
-- WHERE clause keeps the index tight to rows that actually carry run data.
CREATE INDEX IF NOT EXISTS idx_huddle_participant_run_huddle
    ON huddle_participant(huddle_id)
    WHERE run_submitted_at IS NOT NULL;
