-- Society user flow (Phase 1): coach↔society link, per-user family members,
-- demo/enroll requests with member snapshots, and a per-society activity log.

-- Many-to-many: which societies a coach is assigned to (admin-managed).
CREATE TABLE coach_societies (
    coach_profile_id UUID NOT NULL REFERENCES coach_profiles(id) ON DELETE CASCADE,
    society_id UUID NOT NULL REFERENCES societies(id) ON DELETE CASCADE,
    PRIMARY KEY (coach_profile_id, society_id)
);
CREATE INDEX idx_coach_societies_society ON coach_societies (society_id);

-- Per-user saved "My Family" members. Category is derived from age at read
-- time (config-driven), never stored.
CREATE TABLE family_members (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name VARCHAR(100) NOT NULL,
    age INTEGER NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_family_members_user ON family_members (user_id);

-- Demo / enroll requests for a sport within a society.
CREATE TABLE enrollment_requests (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    society_id UUID NOT NULL REFERENCES societies(id) ON DELETE CASCADE,
    sport_name VARCHAR(60) NOT NULL,
    type VARCHAR(10) NOT NULL,     -- DEMO | ENROLL
    status VARCHAR(12) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_enrollment_requests_lookup
    ON enrollment_requests (user_id, society_id, sport_name);

-- Member snapshot per request (stable even if the family member later changes).
CREATE TABLE enrollment_request_members (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id UUID NOT NULL REFERENCES enrollment_requests(id) ON DELETE CASCADE,
    name VARCHAR(100) NOT NULL,
    age INTEGER NOT NULL,
    category VARCHAR(10) NOT NULL  -- INFANT | CHILD | ADULT (snapshot)
);
CREATE INDEX idx_enrollment_request_members_request
    ON enrollment_request_members (request_id);

-- Per-society activity log (auto-written on demo/enroll).
CREATE TABLE society_activity (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    society_id UUID NOT NULL REFERENCES societies(id) ON DELETE CASCADE,
    user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    message VARCHAR(300) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_society_activity_society ON society_activity (society_id, created_at DESC);
