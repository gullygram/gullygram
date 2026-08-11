-- V39: WhatsApp share-click tracking.
--
-- Every shared link carries `?ref=wa&src=<source>&u=<sharerId>`. When a friend
-- taps the link, they hit ShareController (/share/c/{id} or /share/h/{id})
-- which logs one row here before rendering the OG preview HTML and redirecting
-- into the SPA. The table answers:
--   - which Huddles/Circles drive the most WhatsApp clicks
--   - which `src` (broadcast / rsvp_invite / reminder) converts best
--   - per-sharer attribution (eventually feeds a referral leaderboard)
--
-- `became_user` is left FALSE on insert; a future job can flip it when a fresh
-- signup matches an IP/UA recently logged here (out of scope for v0).

CREATE TABLE IF NOT EXISTS share_click (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    entity_type     VARCHAR(20)  NOT NULL,   -- 'circle' | 'huddle'
    entity_id       UUID         NOT NULL,
    ref             VARCHAR(40)  NOT NULL,   -- 'broadcast' | 'rsvp_invite' | 'reminder' | 'circle_invite'
    sharer_user_id  UUID,                    -- nullable; not always known
    became_user     BOOLEAN      NOT NULL DEFAULT FALSE,
    user_agent      TEXT,
    created_at      TIMESTAMP    NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_share_click_entity
    ON share_click(entity_type, entity_id);

CREATE INDEX IF NOT EXISTS idx_share_click_ref_created
    ON share_click(ref, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_share_click_sharer
    ON share_click(sharer_user_id)
    WHERE sharer_user_id IS NOT NULL;
