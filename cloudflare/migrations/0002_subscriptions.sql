-- BizFlow ERP subscription state.
-- Apply only to a staging D1 database first. This migration is intentionally additive:
-- it does not modify app_users, app_data, sessions, or any existing business records.
CREATE TABLE IF NOT EXISTS app_subscriptions (
    user_id TEXT PRIMARY KEY NOT NULL,
    plan TEXT NOT NULL DEFAULT 'free' CHECK (plan IN ('free', 'premium')),
    status TEXT NOT NULL DEFAULT 'free' CHECK (status IN ('free', 'trial', 'active', 'expired', 'pending')),
    trial_started_at_ms INTEGER,
    trial_ends_at_ms INTEGER,
    trial_used INTEGER NOT NULL DEFAULT 0 CHECK (trial_used IN (0, 1)),
    provider TEXT,
    provider_customer_id TEXT,
    provider_subscription_id TEXT,
    updated_at_ms INTEGER NOT NULL,
    FOREIGN KEY (user_id) REFERENCES app_users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS index_app_subscriptions_status
    ON app_subscriptions(status);

-- Existing cloud accounts receive Free + one unused Premium trial.
-- The trial starts only when the account owner explicitly starts it.
INSERT OR IGNORE INTO app_subscriptions (
    user_id, plan, status, trial_used, updated_at_ms
)
SELECT id, 'free', 'free', 0, CAST(strftime('%s','now') AS INTEGER) * 1000
FROM app_users;
