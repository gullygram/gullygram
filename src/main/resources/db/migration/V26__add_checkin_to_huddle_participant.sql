ALTER TABLE huddle_participant
    ADD COLUMN checked_in BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN checked_in_at TIMESTAMP;
