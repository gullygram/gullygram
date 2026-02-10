-- Create Circles Table
CREATE TABLE circles (
    id UUID PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    description TEXT,
    is_public BOOLEAN DEFAULT TRUE,
    banner_url VARCHAR(255),
    price_per_month DECIMAL(10, 2) DEFAULT 0.00,
    created_by UUID NOT NULL REFERENCES users(id),
    lat DOUBLE PRECISION,
    lon DOUBLE PRECISION,
    geohash VARCHAR(12),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP
);

-- Create Circle Members Table
CREATE TABLE circle_members (
    id UUID PRIMARY KEY,
    circle_id UUID NOT NULL REFERENCES circles(id),
    user_id UUID NOT NULL REFERENCES users(id),
    role VARCHAR(20) NOT NULL DEFAULT 'MEMBER',
    subscription_status VARCHAR(20) NOT NULL DEFAULT 'FREE',
    joined_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP,
    UNIQUE(circle_id, user_id)
);

-- Update Huddle to belong to a Circle (Optional for now, but good to have)
ALTER TABLE huddle ADD COLUMN circle_id UUID REFERENCES circles(id);

-- Update User Profile for Reputation
ALTER TABLE user_profile ADD COLUMN reputation_score INTEGER DEFAULT 100;
ALTER TABLE user_profile ADD COLUMN attendance_rate DOUBLE PRECISION DEFAULT 0.0;
