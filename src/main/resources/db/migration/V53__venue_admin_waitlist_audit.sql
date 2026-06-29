-- V53: Venue operations layer — maintenance mode, admin blocks (offline reconciliation),
-- a booking waitlist, and an audit trail of admin actions.

-- Facility maintenance window (kept "single source of truth" so online bookings respect it).
ALTER TABLE facilities ADD COLUMN IF NOT EXISTS under_maintenance BOOLEAN NOT NULL DEFAULT false;
ALTER TABLE facilities ADD COLUMN IF NOT EXISTS maintenance_note VARCHAR(300);
ALTER TABLE facilities ADD COLUMN IF NOT EXISTS maintenance_until TIMESTAMP;

-- A booking row can be a real BOOKING or an admin BLOCK (offline/walk-in/maintenance).
ALTER TABLE facility_bookings ADD COLUMN IF NOT EXISTS kind VARCHAR(16) NOT NULL DEFAULT 'BOOKING';
ALTER TABLE facility_bookings ADD COLUMN IF NOT EXISTS note VARCHAR(300);

CREATE TABLE IF NOT EXISTS facility_waitlist (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    facility_id UUID NOT NULL REFERENCES facilities(id) ON DELETE CASCADE,
    start_time  TIMESTAMP NOT NULL,
    end_time    TIMESTAMP NOT NULL,
    user_id     UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status      VARCHAR(12) NOT NULL DEFAULT 'WAITING',
    created_at  TIMESTAMP NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_waitlist_facility_time ON facility_waitlist (facility_id, start_time);

CREATE TABLE IF NOT EXISTS audit_log (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    academy_id  UUID,
    actor_id    UUID,
    action      VARCHAR(60) NOT NULL,
    entity_type VARCHAR(40),
    entity_id   UUID,
    detail      VARCHAR(400),
    created_at  TIMESTAMP NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_audit_academy_time ON audit_log (academy_id, created_at);
