-- V41: Widen payments.plan to fit circle-subscription plan codes.
--
-- Circle plans use the form CIRCLE_<uuid>_MONTHLY which is 51 characters —
-- one over the original VARCHAR(50). Widen to 80 for headroom.
--
-- Idempotent for safe re-runs.

ALTER TABLE payments
    ALTER COLUMN plan TYPE VARCHAR(80);
