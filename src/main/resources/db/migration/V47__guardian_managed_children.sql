-- V47: Guardian / managed-child model.
--
-- Kids don't use the app: a "managed child" is a User with no credentials,
-- owned by a parent via users.managed_by_user_id. The coach creates the kid
-- and shares a code; the parent links via that code. All existing student
-- infra (circle_members, huddle_participant, student_skill_profiles) keeps
-- working since a managed child is still a User. Idempotent for safe re-runs.

ALTER TABLE users ADD COLUMN IF NOT EXISTS managed_by_user_id UUID REFERENCES users(id);
CREATE INDEX IF NOT EXISTS idx_users_managed_by ON users (managed_by_user_id);

CREATE TABLE IF NOT EXISTS guardian_invites (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    child_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    code          VARCHAR(12) NOT NULL UNIQUE,
    contact       VARCHAR(120),
    created_by    UUID NOT NULL REFERENCES users(id),
    status        VARCHAR(12) NOT NULL DEFAULT 'PENDING',  -- PENDING | LINKED
    created_at    TIMESTAMP NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_guardian_invites_child ON guardian_invites (child_user_id);
