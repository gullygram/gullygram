-- User class enrollments tracking
-- Links users to classes they're enrolled in (auto or manual)

CREATE TABLE user_class_enrollment (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    class_id UUID NOT NULL REFERENCES society_class(id) ON DELETE CASCADE,
    enrollment_status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    enrollment_type VARCHAR(50) NOT NULL DEFAULT 'MANUAL',
    enrolled_at TIMESTAMP NOT NULL DEFAULT NOW(),
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_user_class_enrollment ON user_class_enrollment(user_id, class_id) WHERE enrollment_status != 'CANCELLED';
CREATE INDEX idx_user_enrollment_user ON user_class_enrollment(user_id);
CREATE INDEX idx_user_enrollment_class ON user_class_enrollment(class_id);
CREATE INDEX idx_user_enrollment_status ON user_class_enrollment(enrollment_status);
