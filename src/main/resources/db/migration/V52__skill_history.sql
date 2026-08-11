-- V52: Progress history. Each skill update snapshots the student's stage + skill bars,
-- so reports can show a timeline instead of only the current state (DEF-06).

CREATE TABLE IF NOT EXISTS student_skill_history (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    circle_id   UUID NOT NULL REFERENCES circles(id) ON DELETE CASCADE,
    user_id     UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    stage       VARCHAR(120),
    skills_json TEXT,
    updated_by  UUID REFERENCES users(id),
    created_at  TIMESTAMP NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_skillhist_circle_user ON student_skill_history (circle_id, user_id, created_at);
