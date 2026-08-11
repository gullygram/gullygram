-- V32: Community invite URL gated behind first RSVP (B1 install-leak fix).
--
-- The WhatsApp community link lives here, not in WhatsApp. Hosts set it
-- once via circle settings. The API only returns it to users who have
-- already joined at least one huddle in this circle — the "first RSVP" gate
-- that closes the install bypass (WhatsApp link → install → RSVP → then link).
--
-- Idempotent for safe re-runs.

ALTER TABLE circles
    ADD COLUMN IF NOT EXISTS community_invite_url VARCHAR(500);
