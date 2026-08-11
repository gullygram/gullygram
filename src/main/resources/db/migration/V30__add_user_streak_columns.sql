-- V30: Daily-streak tracking on users.
--
-- Three columns on the existing `users` table (chosen over a separate
-- table for v0 since reads happen on every profile fetch and we don't
-- yet need historical streak data).
--
--   streak_count          : current streak length in days.
--   streak_last_action_date : the calendar date of the user's most recent
--                             streak-qualifying action (RSVP, check-in,
--                             daily prompt, photo).
--   streak_grace_used_at  : the date of the most recent missed day the
--                             system "forgave" for this user. Combined with
--                             ISO-week math at the service layer, this
--                             enforces a one-grace-day-per-week rule.
--
-- All columns nullable / default-zero so existing users start at streak=0
-- and tick on their first qualifying action.
--
-- Idempotent so re-runs on partially-migrated environments are safe.

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS streak_count INTEGER NOT NULL DEFAULT 0;

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS streak_last_action_date DATE;

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS streak_grace_used_at DATE;

-- Scheduler queries by `streak_last_action_date < cutoff` to find users
-- whose streak should be reset; index keeps that nightly job cheap as the
-- table grows.
CREATE INDEX IF NOT EXISTS idx_users_streak_last_action
    ON users(streak_last_action_date)
    WHERE streak_count > 0;
