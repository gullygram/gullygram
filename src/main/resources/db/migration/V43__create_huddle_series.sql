-- V43: Recurring sessions (huddle series).
--
-- A HUDDLE_SERIES is a repeating schedule (e.g. "MWF 7 AM") attached to a
-- batch. A nightly generator materialises concrete `huddle` rows for a rolling
-- window from the series, linked back via huddle.series_id (idempotent — never
-- double-creates a date already generated).
--
-- Idempotent for safe re-runs.

CREATE TABLE IF NOT EXISTS huddle_series (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    circle_id        UUID NOT NULL REFERENCES circles(id) ON DELETE CASCADE,
    creator_id       UUID NOT NULL REFERENCES users(id),
    host_id          UUID REFERENCES users(id),
    title            VARCHAR(100) NOT NULL,
    description      TEXT,
    lat              DOUBLE PRECISION NOT NULL,
    lon              DOUBLE PRECISION NOT NULL,
    geohash          VARCHAR(12),
    location_name    VARCHAR(255),
    start_time_local VARCHAR(5)  NOT NULL,           -- "HH:mm" local time of day
    duration_minutes INTEGER     NOT NULL DEFAULT 60,
    days_of_week     VARCHAR(7)  NOT NULL,           -- Mon..Sun bitmask, e.g. "1010100"
    start_date       DATE        NOT NULL,
    end_date         DATE,
    max_participants INTEGER     NOT NULL DEFAULT 30,
    gender_filter    VARCHAR(20) NOT NULL DEFAULT 'EVERYONE',
    entry_fee        NUMERIC(10,2) DEFAULT 0,
    active           BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMP   NOT NULL DEFAULT now(),
    updated_at       TIMESTAMP   NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_huddle_series_active ON huddle_series (active);
CREATE INDEX IF NOT EXISTS idx_huddle_series_circle ON huddle_series (circle_id);

ALTER TABLE huddle
    ADD COLUMN IF NOT EXISTS series_id UUID REFERENCES huddle_series(id);
CREATE INDEX IF NOT EXISTS idx_huddle_series_id ON huddle (series_id);
