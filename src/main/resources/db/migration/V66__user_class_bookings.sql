-- User class session bookings
-- Tracks attendance and booking status for specific class sessions

CREATE TABLE user_class_booking (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    session_id UUID NOT NULL REFERENCES society_class_session(id) ON DELETE CASCADE,
    booking_status VARCHAR(50) NOT NULL DEFAULT 'CONFIRMED',
    checked_in BOOLEAN DEFAULT FALSE,
    checked_in_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_user_booking ON user_class_booking(user_id, session_id);
CREATE INDEX idx_booking_user ON user_class_booking(user_id);
CREATE INDEX idx_booking_session ON user_class_booking(session_id);
CREATE INDEX idx_booking_status ON user_class_booking(booking_status);
