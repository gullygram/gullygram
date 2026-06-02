-- V46: Saved routes + auto-credit.
--
-- A circle owner saves named routes (map path + distance). A route can be
-- attached to a session (huddle) or a recurring schedule (huddle_series).
-- On session completion, QR-checked-in attendees are auto-credited the route
-- distance (idempotent via huddle_participant.route_credited).
-- Idempotent for safe re-runs.

CREATE TABLE IF NOT EXISTS routes (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    circle_id   UUID NOT NULL REFERENCES circles(id) ON DELETE CASCADE,
    name        VARCHAR(100) NOT NULL,
    distance_km NUMERIC(6,2) NOT NULL,
    path        TEXT,                 -- JSON array of [lat,lon] points (the polyline)
    start_lat   DOUBLE PRECISION,
    start_lon   DOUBLE PRECISION,
    created_by  UUID NOT NULL REFERENCES users(id),
    created_at  TIMESTAMP NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_routes_circle ON routes (circle_id);

ALTER TABLE huddle        ADD COLUMN IF NOT EXISTS route_id UUID REFERENCES routes(id);
ALTER TABLE huddle_series ADD COLUMN IF NOT EXISTS route_id UUID REFERENCES routes(id);
ALTER TABLE huddle_participant ADD COLUMN IF NOT EXISTS route_credited BOOLEAN NOT NULL DEFAULT FALSE;
