-- Additive owner-email verification fields for the legacy production D1 schema.
-- Existing accounts and cloud backup rows are preserved.
ALTER TABLE app_users ADD COLUMN email TEXT;
ALTER TABLE app_users ADD COLUMN email_verified_at_ms INTEGER;
ALTER TABLE app_users ADD COLUMN email_verification_code_hash TEXT;
ALTER TABLE app_users ADD COLUMN email_verification_expires_at_ms INTEGER;
ALTER TABLE app_users ADD COLUMN email_verification_attempts INTEGER NOT NULL DEFAULT 0;

CREATE UNIQUE INDEX IF NOT EXISTS idx_app_users_email_unique
ON app_users(lower(email))
WHERE email IS NOT NULL;
