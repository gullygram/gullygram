-- Admin-provisioned coach profiles: one per COACH user account, with the
-- sports they can coach and optional certification/achievement documents
-- per sport. Files live in storage (local disk / Cloudinary); rows keep URLs.
CREATE TABLE coach_profiles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL UNIQUE REFERENCES users(id),
    name VARCHAR(100) NOT NULL,
    created_by UUID REFERENCES users(id),
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE TABLE coach_sports (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    coach_profile_id UUID NOT NULL REFERENCES coach_profiles(id) ON DELETE CASCADE,
    sport_name VARCHAR(60) NOT NULL
);

CREATE INDEX idx_coach_sports_profile ON coach_sports (coach_profile_id);

CREATE TABLE coach_sport_documents (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    coach_sport_id UUID NOT NULL REFERENCES coach_sports(id) ON DELETE CASCADE,
    document_name VARCHAR(120),
    document_url VARCHAR(500) NOT NULL
);

CREATE INDEX idx_coach_sport_documents_sport ON coach_sport_documents (coach_sport_id);
