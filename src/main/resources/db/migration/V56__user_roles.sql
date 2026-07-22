-- Global authorization role (spec: 2026-07-22-role-based-auth-design.md).
-- Orthogonal to account_type (INDIVIDUAL/COMPANY) and academy_staff.role.
ALTER TABLE users ADD COLUMN role VARCHAR(20) NOT NULL DEFAULT 'USER';