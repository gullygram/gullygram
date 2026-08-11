-- Auto-enrollment preferences and settings
-- User preferences for automatic class enrollment based on sport membership

CREATE TABLE auto_enrollment_preference (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    auto_enroll_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    show_unenrolled_classes BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_auto_enroll_user ON auto_enrollment_preference(user_id);

-- Add column to track enrollment source (manual vs auto)
ALTER TABLE user_class_enrollment ADD COLUMN IF NOT EXISTS enrollment_source VARCHAR(50) DEFAULT 'MANUAL';
