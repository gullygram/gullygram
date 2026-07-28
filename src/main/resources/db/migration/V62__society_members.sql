-- Enrollment approval + society roster. Admin decides demo/enroll requests;
-- approved members land on a per-sport roster. People without an app account
-- (kids, offline students) get a credential-less users row, the same shape
-- GuardianService already creates for coach-managed kids, so attendance and
-- skill tracking can attach to them later without a second identity scheme.

-- The roster: one row per (society sport, person).
CREATE TABLE society_members (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    society_sport_id UUID NOT NULL REFERENCES society_sports(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    age INTEGER NOT NULL,
    status VARCHAR(12) NOT NULL DEFAULT 'ENROLLED',  -- TRIAL | ENROLLED | INACTIVE
    source VARCHAR(10) NOT NULL,                     -- REQUEST | ADMIN
    enrollment_request_id UUID REFERENCES enrollment_requests(id) ON DELETE SET NULL,
    added_by UUID REFERENCES users(id) ON DELETE SET NULL,
    joined_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP,
    CONSTRAINT uq_society_members_sport_user UNIQUE (society_sport_id, user_id)
);
CREATE INDEX idx_society_members_sport ON society_members (society_sport_id, status);
CREATE INDEX idx_society_members_user ON society_members (user_id);

-- Identity anchor: the credential-less account created for a family member the
-- first time they are approved onto any roster. Reused on every later approval
-- so one person never becomes two rows with split history.
ALTER TABLE family_members
    ADD COLUMN managed_user_id UUID REFERENCES users(id) ON DELETE SET NULL;

-- Provenance on the request snapshot, so approval can resolve a snapshot back
-- to its family member (and therefore to managed_user_id). Nullable: members
-- added directly by an admin have no family record.
ALTER TABLE enrollment_request_members
    ADD COLUMN family_member_id UUID REFERENCES family_members(id) ON DELETE SET NULL;

-- Decision trail. The note is the reject reason and is shown to the parent,
-- so it is required on reject (enforced in the service, not the schema, since
-- approvals leave it null).
ALTER TABLE enrollment_requests
    ADD COLUMN decided_at TIMESTAMP,
    ADD COLUMN decided_by UUID REFERENCES users(id) ON DELETE SET NULL,
    ADD COLUMN decision_note VARCHAR(300);

CREATE INDEX idx_enrollment_requests_society_status
    ON enrollment_requests (society_id, status, created_at DESC);
