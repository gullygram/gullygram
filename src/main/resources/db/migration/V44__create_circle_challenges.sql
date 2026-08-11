-- V44: Circle Challenges.
--
-- A circle/club owner defines a challenge (v1 metric = DISTANCE), posts it to the
-- circle, and members compete on a leaderboard over a period. Standings are
-- computed live from logged runs (no new capture) — this table only stores the
-- challenge definition. Idempotent for safe re-runs.

CREATE TABLE IF NOT EXISTS circle_challenges (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    circle_id        UUID NOT NULL REFERENCES circles(id) ON DELETE CASCADE,
    title            VARCHAR(100) NOT NULL,
    description      TEXT,
    metric           VARCHAR(20) NOT NULL DEFAULT 'DISTANCE',  -- DISTANCE (v1); ATTENDANCE/STREAK/PACE later
    goal_value       NUMERIC(9,2),        -- optional personal target -> progress bar
    collective_goal  NUMERIC(11,2),       -- optional club total -> club bar
    start_date       DATE NOT NULL,
    end_date         DATE NOT NULL,
    reward           VARCHAR(280),
    status           VARCHAR(12) NOT NULL DEFAULT 'ACTIVE',    -- ACTIVE | CLOSED
    created_by       UUID NOT NULL REFERENCES users(id),
    created_at       TIMESTAMP NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_circle_challenges_circle_status
    ON circle_challenges (circle_id, status);
