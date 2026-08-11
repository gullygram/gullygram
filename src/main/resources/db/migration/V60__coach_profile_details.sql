-- Coach display details for the society home (admin-entered): photo, years of
-- experience, and a per-sport class count.
ALTER TABLE coach_profiles ADD COLUMN photo_url VARCHAR(500);
ALTER TABLE coach_profiles ADD COLUMN experience_years INTEGER;
ALTER TABLE coach_sports ADD COLUMN class_count INTEGER NOT NULL DEFAULT 0;
