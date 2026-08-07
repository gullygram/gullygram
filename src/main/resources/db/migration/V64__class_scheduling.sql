-- Class scheduling: weekly recurring classes and individual class sessions
-- Classes repeat by day_of_week (MONDAY...SUNDAY), sessions are tracked per date

CREATE TABLE society_class (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    society_id UUID NOT NULL REFERENCES societies(id) ON DELETE CASCADE,
    sport_id UUID NOT NULL REFERENCES society_sports(id) ON DELETE CASCADE,
    name VARCHAR(255) NOT NULL,
    day_of_week VARCHAR(10) NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    max_students INTEGER,
    coach_id UUID REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW(),
    deleted BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE INDEX idx_society_class_sport ON society_class(sport_id) WHERE deleted = FALSE;
CREATE INDEX idx_society_class_coach ON society_class(coach_id) WHERE deleted = FALSE;
CREATE INDEX idx_society_class_society ON society_class(society_id) WHERE deleted = FALSE;

-- Individual class sessions for tracking attendance on specific dates
CREATE TABLE society_class_session (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    class_id UUID NOT NULL REFERENCES society_class(id) ON DELETE CASCADE,
    session_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'SCHEDULED',
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_society_class_session_unique ON society_class_session(class_id, session_date);
CREATE INDEX idx_society_class_session_date ON society_class_session(session_date);

-- Link attendance to specific class sessions and add attendance status
ALTER TABLE society_attendance ADD COLUMN session_id UUID REFERENCES society_class_session(id) ON DELETE SET NULL;
ALTER TABLE society_attendance ADD COLUMN status VARCHAR(20) DEFAULT 'PRESENT';

-- Create index for efficient session lookup
CREATE INDEX idx_society_attendance_session ON society_attendance(session_id);
