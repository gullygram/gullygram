-- V48: Facility / court booking.
--
-- A FACILITY (Court 1 / Pool / Turf) is a bookable, exclusive resource on a
-- society/venue circle. A FACILITY_BOOKING reserves a slot; overlapping
-- bookings on the same facility are rejected (conflict detection). A coaching
-- booking links a huddle; a casual booking does not. Sessions (huddle/series)
-- can carry a facility_id so a class reserves the court. Idempotent re-runs.

CREATE TABLE IF NOT EXISTS facilities (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    circle_id    UUID NOT NULL REFERENCES circles(id) ON DELETE CASCADE,
    name         VARCHAR(100) NOT NULL,
    type         VARCHAR(40),
    open_time    VARCHAR(5) NOT NULL DEFAULT '06:00',
    close_time   VARCHAR(5) NOT NULL DEFAULT '22:00',
    slot_minutes INTEGER NOT NULL DEFAULT 60,
    created_by   UUID NOT NULL REFERENCES users(id),
    created_at   TIMESTAMP NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_facilities_circle ON facilities (circle_id);

CREATE TABLE IF NOT EXISTS facility_bookings (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    facility_id UUID NOT NULL REFERENCES facilities(id) ON DELETE CASCADE,
    start_time  TIMESTAMP NOT NULL,
    end_time    TIMESTAMP NOT NULL,
    booked_by   UUID NOT NULL REFERENCES users(id),
    huddle_id   UUID REFERENCES huddle(id),
    status      VARCHAR(12) NOT NULL DEFAULT 'BOOKED',  -- BOOKED | CANCELLED
    created_at  TIMESTAMP NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_facility_bookings_facility_time
    ON facility_bookings (facility_id, start_time, end_time);

ALTER TABLE huddle        ADD COLUMN IF NOT EXISTS facility_id UUID REFERENCES facilities(id);
ALTER TABLE huddle_series ADD COLUMN IF NOT EXISTS facility_id UUID REFERENCES facilities(id);
