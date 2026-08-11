-- V50: "My Society" umbrella. A Society is an Academy with a home community circle
-- (where residents are members and facilities live), and batches gain an audience
-- so child classes (KIDS) and adult classes (ADULTS) sit under the same society.

ALTER TABLE academies ADD COLUMN IF NOT EXISTS home_circle_id UUID REFERENCES circles(id);

ALTER TABLE circles ADD COLUMN IF NOT EXISTS audience VARCHAR(12) NOT NULL DEFAULT 'KIDS';
CREATE INDEX IF NOT EXISTS idx_circles_audience ON circles (audience);
