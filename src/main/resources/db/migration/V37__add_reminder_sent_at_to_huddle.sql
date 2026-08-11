-- V37: T-2h huddle reminder bookkeeping.
--
-- HuddleReminderScheduler runs every 5 minutes, picks huddles whose
-- start_time is in the next ~2h window, pushes the owner an FCM "remind
-- your group" nudge, then stamps reminder_sent_at so the same huddle isn't
-- re-notified on the next tick.
--
-- The partial index keeps the scheduler query cheap as the huddle table
-- grows — once reminder_sent_at is set, the row drops out of the index.

ALTER TABLE huddle
    ADD COLUMN IF NOT EXISTS reminder_sent_at TIMESTAMP;

CREATE INDEX IF NOT EXISTS idx_huddle_reminder_pending
    ON huddle (start_time)
    WHERE reminder_sent_at IS NULL;
