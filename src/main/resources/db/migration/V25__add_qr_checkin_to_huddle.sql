ALTER TABLE huddle
    ADD COLUMN qr_token VARCHAR(64),
    ADD COLUMN qr_expires_at TIMESTAMP;
