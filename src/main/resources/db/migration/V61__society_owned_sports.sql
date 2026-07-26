-- Sports become society-owned: each society defines its sports (name + logo +
-- class count). Coaches tag which of a society's sports they coach. Documents
-- move from per-sport to coach level.

CREATE TABLE society_sports (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    society_id UUID NOT NULL REFERENCES societies(id) ON DELETE CASCADE,
    name VARCHAR(60) NOT NULL,
    logo_url VARCHAR(500),
    class_count INTEGER NOT NULL DEFAULT 0
);
CREATE INDEX idx_society_sports_society ON society_sports (society_id);

-- Coaches tag which of a society's sports they coach.
CREATE TABLE coach_society_sports (
    coach_profile_id UUID NOT NULL REFERENCES coach_profiles(id) ON DELETE CASCADE,
    society_sport_id UUID NOT NULL REFERENCES society_sports(id) ON DELETE CASCADE,
    PRIMARY KEY (coach_profile_id, society_sport_id)
);
CREATE INDEX idx_coach_society_sports_sport ON coach_society_sports (society_sport_id);

-- Coach certification/achievement documents (was per-sport, now per coach).
CREATE TABLE coach_documents (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    coach_profile_id UUID NOT NULL REFERENCES coach_profiles(id) ON DELETE CASCADE,
    name VARCHAR(120),
    url VARCHAR(500) NOT NULL
);
CREATE INDEX idx_coach_documents_coach ON coach_documents (coach_profile_id);

-- Retire the old free-text coach sports + per-sport documents (superseded).
DROP TABLE IF EXISTS coach_sport_documents;
DROP TABLE IF EXISTS coach_sports;
