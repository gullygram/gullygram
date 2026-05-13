-- V29: Co-host & host model
--
-- Two changes:
--   1. Per-huddle "host" — the operational owner of a single huddle, distinct
--      from the huddle creator and from the circle owner. Defaults to NULL
--      (in which case the creator is treated as host at the application layer).
--   2. CircleMember.CircleRole.ADMIN is promoted to a real role; this migration
--      doesn't touch existing data, but downstream permission checks in
--      HuddleService/CircleService now treat OWNER and ADMIN identically for
--      operational actions (edit huddle, QR generation, recap recipient).
--
-- Idempotent so re-runs on partially-migrated environments are safe.

ALTER TABLE huddle
    ADD COLUMN IF NOT EXISTS host_id UUID;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_name = 'fk_huddle_host'
          AND table_name = 'huddle'
    ) THEN
        ALTER TABLE huddle
            ADD CONSTRAINT fk_huddle_host
            FOREIGN KEY (host_id) REFERENCES users(id) ON DELETE SET NULL;
    END IF;
END$$;

CREATE INDEX IF NOT EXISTS idx_huddle_host_id ON huddle(host_id);
