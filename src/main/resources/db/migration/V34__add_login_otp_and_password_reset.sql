-- Login OTP table for 2FA step after email+password verification
CREATE TABLE login_otp (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    otp_code        VARCHAR(6) NOT NULL,
    verified        BOOLEAN NOT NULL DEFAULT FALSE,
    expires_at      TIMESTAMP NOT NULL,
    created_at      TIMESTAMP NOT NULL DEFAULT NOW(),
    verified_at     TIMESTAMP
);

CREATE INDEX idx_login_otp_user_id ON login_otp(user_id);

-- Password reset columns on users
ALTER TABLE users
    ADD COLUMN password_reset_token       VARCHAR(255),
    ADD COLUMN password_reset_expires_at  TIMESTAMP;

CREATE INDEX idx_users_password_reset_token ON users(password_reset_token);
