CREATE TABLE circle_moments (
    id UUID PRIMARY KEY,
    circle_id UUID NOT NULL REFERENCES circles(id),
    uploader_id UUID NOT NULL REFERENCES users(id),
    image_url VARCHAR(1000) NOT NULL,
    caption VARCHAR(500),
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_circle_moments_circle_id ON circle_moments(circle_id);
