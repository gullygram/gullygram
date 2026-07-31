-- Coach attendance + progress for society roster members.
--
-- Enrollment is session-based: a member holds a balance of prepaid sessions and
-- each attended class consumes one. Only presence is recorded — absence is the
-- absence of a row — so there is no register and no "sessions held" denominator
-- (attendance percentage is deliberately not computable; counts and streaks are).

-- One row per member per sport per day. Only presence is written.
CREATE TABLE society_attendance (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    society_sport_id UUID NOT NULL REFERENCES society_sports(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    session_date DATE NOT NULL,
    -- Whether this attendance consumed a prepaid session. Recorded at write
    -- time, NOT derived from the member's current status: a trial session is
    -- free, and deriving it would retroactively charge those sessions the day
    -- the member converts to ENROLLED.
    consumed_session BOOLEAN NOT NULL DEFAULT TRUE,
    marked_by UUID REFERENCES users(id) ON DELETE SET NULL,
    -- Corrections void rather than delete, so "why did my balance not change?"
    -- stays answerable. Voided rows are excluded from the consumption count.
    voided_at TIMESTAMP,
    voided_by UUID REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

-- Partial unique: a day can be voided and then re-marked, while the voided
-- attempt remains visible.
CREATE UNIQUE INDEX uq_society_attendance_live
    ON society_attendance (society_sport_id, user_id, session_date)
    WHERE voided_at IS NULL;
CREATE INDEX idx_society_attendance_member
    ON society_attendance (user_id, society_sport_id, session_date DESC);
CREATE INDEX idx_society_attendance_sport_date
    ON society_attendance (society_sport_id, session_date DESC);

-- Session grants ledger. Balance is derived from this minus live consumption,
-- never stored: a cached counter drifts from history with no way to tell which
-- is right. `sessions` may be negative so a mis-typed grant is corrected by a
-- compensating row rather than an edit.
CREATE TABLE society_session_grants (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    society_member_id UUID NOT NULL REFERENCES society_members(id) ON DELETE CASCADE,
    sessions INTEGER NOT NULL,
    note VARCHAR(200),
    granted_by UUID REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_society_session_grants_member
    ON society_session_grants (society_member_id, created_at DESC);

-- The per-sport progression ladder, ordered. A sport with no rows has no
-- ladder, and attendance still works — progression is never a prerequisite.
CREATE TABLE society_sport_stages (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    society_sport_id UUID NOT NULL REFERENCES society_sports(id) ON DELETE CASCADE,
    position INTEGER NOT NULL,
    name VARCHAR(60) NOT NULL,
    CONSTRAINT uq_society_sport_stages_name UNIQUE (society_sport_id, name)
);
CREATE INDEX idx_society_sport_stages_sport ON society_sport_stages (society_sport_id, position);

-- A member's current rung. Stores the stage NAME, not an index: an index would
-- silently shift every child's level if an admin inserts a rung.
CREATE TABLE society_member_progress (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    society_member_id UUID NOT NULL UNIQUE REFERENCES society_members(id) ON DELETE CASCADE,
    current_stage VARCHAR(60),
    note VARCHAR(300),
    updated_by UUID REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP
);

-- Promotion trail, so the parent view can say "Confident since 12 March".
CREATE TABLE society_member_progress_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    society_member_id UUID NOT NULL REFERENCES society_members(id) ON DELETE CASCADE,
    stage VARCHAR(60) NOT NULL,
    note VARCHAR(300),
    changed_by UUID REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_society_member_progress_history_member
    ON society_member_progress_history (society_member_id, created_at DESC);
