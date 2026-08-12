-- V65: Batch layer. A SocietyClass is a "batch" (e.g. "Beginners · 7am") under a
-- sport; it now owns its own coach list and its own student roster, and can run on
-- multiple days a week. Multiple batches per sport, each with distinct students and
-- coaches (the excalidraw Batch → coach/coach2 + studentId list).

-- Multi-day frequency (comma-separated day names). day_of_week keeps the first day.
ALTER TABLE society_class ADD COLUMN IF NOT EXISTS days_of_week VARCHAR(80);
UPDATE society_class SET days_of_week = day_of_week WHERE days_of_week IS NULL;

-- Many coaches per batch.
CREATE TABLE IF NOT EXISTS society_class_coach (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    class_id    UUID NOT NULL REFERENCES society_class(id) ON DELETE CASCADE,
    coach_id    UUID NOT NULL REFERENCES users(id),
    role        VARCHAR(20) NOT NULL DEFAULT 'ASSISTANT',
    assigned_at TIMESTAMP NOT NULL DEFAULT now(),
    CONSTRAINT uq_society_class_coach UNIQUE (class_id, coach_id)
);
CREATE INDEX IF NOT EXISTS idx_society_class_coach_class ON society_class_coach (class_id);
CREATE INDEX IF NOT EXISTS idx_society_class_coach_coach ON society_class_coach (coach_id);

-- Each batch's own student roster.
CREATE TABLE IF NOT EXISTS society_class_member (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    class_id          UUID NOT NULL REFERENCES society_class(id) ON DELETE CASCADE,
    society_member_id UUID NOT NULL REFERENCES society_members(id) ON DELETE CASCADE,
    enrolled_at       TIMESTAMP NOT NULL DEFAULT now(),
    CONSTRAINT uq_society_class_member UNIQUE (class_id, society_member_id)
);
CREATE INDEX IF NOT EXISTS idx_society_class_member_class ON society_class_member (class_id);
CREATE INDEX IF NOT EXISTS idx_society_class_member_member ON society_class_member (society_member_id);

-- Backfill: the existing single coach on each batch becomes its HEAD coach.
INSERT INTO society_class_coach (id, class_id, coach_id, role, assigned_at)
SELECT gen_random_uuid(), sc.id, sc.coach_id, 'HEAD', now()
FROM society_class sc
WHERE sc.coach_id IS NOT NULL
ON CONFLICT (class_id, coach_id) DO NOTHING;
