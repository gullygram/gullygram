-- Admin-managed societies (admin panel). Independent of the legacy
-- academy/"My Society" umbrella — that flow is untouched and will be
-- reconciled later. Soft-deleted so future coach/user references never break.
CREATE TABLE societies (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(120) NOT NULL UNIQUE,
    full_address TEXT NOT NULL,
    banner_url VARCHAR(500),
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    created_by UUID REFERENCES users(id),
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_societies_deleted ON societies (deleted);
