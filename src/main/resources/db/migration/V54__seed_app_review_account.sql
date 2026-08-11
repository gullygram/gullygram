-- Apple App Store review account: email/password login (no SMS OTP needed)
-- Login: review@gullygram.test / GullyReview2026!
INSERT INTO users (id, email, password_hash, status, account_type, email_verified)
VALUES (
    gen_random_uuid(),
    'review@gullygram.test',
    '$2a$10$GcEn9JicSf/FugqmstiTU.IoAyZtgjFu6CZPyk9dD/uFNhWiZi3IO',
    'ACTIVE',
    'INDIVIDUAL',
    true
);

INSERT INTO user_profile (user_id, alias, real_name, default_radius_km)
SELECT id, 'app_reviewer', 'App Reviewer', 10
FROM users WHERE email = 'review@gullygram.test';
