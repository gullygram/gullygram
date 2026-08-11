-- V42: Academy layer + student skill tracking.
--
-- An ACADEMY is the umbrella above many batches (circles). It carries one
-- payout bank account and a staff roster (OWNER / MANAGER / COACH). Batches
-- are grouped into optional PROGRAMS. Circles gain nullable academy_id /
-- program_id so a standalone (solo-coach) circle keeps working unchanged.
--
-- Skill tracking lets a coach record each student's swim progression: a
-- ladder STAGE plus per-skill levels, scoped to a (circle, student) pair.
--
-- Idempotent for safe re-runs.

-- ── Academy ───────────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS academies (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name                    VARCHAR(120) NOT NULL UNIQUE,
    slug                    VARCHAR(140),
    description             TEXT,
    banner_url              VARCHAR(500),
    category                VARCHAR(40),
    lat                     DOUBLE PRECISION,
    lon                     DOUBLE PRECISION,
    geohash                 VARCHAR(12),
    owner_user_id           UUID NOT NULL REFERENCES users(id),
    bank_account_holder     VARCHAR(120),
    bank_account_number     VARCHAR(40),
    bank_ifsc               VARCHAR(15),
    default_whatsapp_number VARCHAR(20),
    created_at              TIMESTAMP NOT NULL DEFAULT now(),
    updated_at              TIMESTAMP NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_academies_owner ON academies (owner_user_id);

-- ── Academy staff (the coach roster) ──────────────────────────────────────
CREATE TABLE IF NOT EXISTS academy_staff (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    academy_id  UUID NOT NULL REFERENCES academies(id) ON DELETE CASCADE,
    user_id     UUID NOT NULL REFERENCES users(id),
    role        VARCHAR(20) NOT NULL DEFAULT 'COACH',
    created_at  TIMESTAMP NOT NULL DEFAULT now(),
    CONSTRAINT uq_academy_staff UNIQUE (academy_id, user_id)
);
CREATE INDEX IF NOT EXISTS idx_academy_staff_academy ON academy_staff (academy_id);
CREATE INDEX IF NOT EXISTS idx_academy_staff_user    ON academy_staff (user_id);

-- ── Program (grouping of batches) ─────────────────────────────────────────
CREATE TABLE IF NOT EXISTS programs (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    academy_id  UUID NOT NULL REFERENCES academies(id) ON DELETE CASCADE,
    name        VARCHAR(120) NOT NULL,
    description TEXT,
    level       VARCHAR(40),
    created_at  TIMESTAMP NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_programs_academy ON programs (academy_id);

-- ── Link circles (batches) to an academy / program ────────────────────────
ALTER TABLE circles
    ADD COLUMN IF NOT EXISTS academy_id UUID REFERENCES academies(id),
    ADD COLUMN IF NOT EXISTS program_id UUID REFERENCES programs(id);
CREATE INDEX IF NOT EXISTS idx_circles_academy ON circles (academy_id);

-- ── Student skill profile (one per student per batch) ─────────────────────
CREATE TABLE IF NOT EXISTS student_skill_profiles (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    circle_id       UUID NOT NULL REFERENCES circles(id) ON DELETE CASCADE,
    user_id         UUID NOT NULL REFERENCES users(id),
    current_stage   VARCHAR(40),
    updated_by      UUID REFERENCES users(id),
    created_at      TIMESTAMP NOT NULL DEFAULT now(),
    updated_at      TIMESTAMP NOT NULL DEFAULT now(),
    CONSTRAINT uq_student_skill_profile UNIQUE (circle_id, user_id)
);
CREATE INDEX IF NOT EXISTS idx_skill_profile_circle ON student_skill_profiles (circle_id);

-- ── Per-skill level entries (e.g. Freestyle Lvl 4 · 80%) ──────────────────
CREATE TABLE IF NOT EXISTS student_skills (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    profile_id   UUID NOT NULL REFERENCES student_skill_profiles(id) ON DELETE CASCADE,
    skill_name   VARCHAR(60) NOT NULL,
    level        INTEGER NOT NULL DEFAULT 0,
    progress_pct INTEGER NOT NULL DEFAULT 0,
    updated_at   TIMESTAMP NOT NULL DEFAULT now(),
    CONSTRAINT uq_student_skill UNIQUE (profile_id, skill_name)
);
