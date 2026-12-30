-- Additive owner-admin identity verification and per-account Premium activation codes.
-- Existing account IDs, passwords, sessions, and business data remain unchanged.
ALTER TABLE app_users ADD COLUMN email TEXT;
ALTER TABLE app_users ADD COLUMN email_verified_at_ms INTEGER;
ALTER TABLE app_users ADD COLUMN email_verification_code_hash TEXT;
ALTER TABLE app_users ADD COLUMN email_verification_expires_at_ms INTEGER;
ALTER TABLE app_users ADD COLUMN email_verification_attempts INTEGER NOT NULL DEFAULT 0;
ALTER TABLE app_users ADD COLUMN premium_code TEXT;

CREATE UNIQUE INDEX IF NOT EXISTS index_app_users_email_unique
    ON app_users(email COLLATE NOCASE)
    WHERE email IS NOT NULL AND email <> '';

CREATE UNIQUE INDEX IF NOT EXISTS index_app_users_premium_code_unique
    ON app_users(premium_code)
    WHERE premium_code IS NOT NULL AND premium_code <> '';
