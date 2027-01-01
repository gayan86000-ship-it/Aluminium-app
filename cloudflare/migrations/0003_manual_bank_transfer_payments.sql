-- Manual bank-transfer requests for BizFlow staging.
-- No bank account details or proof files are stored in this table.
CREATE TABLE IF NOT EXISTS payment_requests (
    id TEXT PRIMARY KEY NOT NULL,
    user_id TEXT NOT NULL,
    plan TEXT NOT NULL CHECK (plan = 'premium'),
    billing_period TEXT NOT NULL CHECK (billing_period IN ('monthly', 'two_months', 'three_months', 'annual')),
    amount_lkr INTEGER NOT NULL CHECK (amount_lkr > 0),
    currency TEXT NOT NULL DEFAULT 'LKR' CHECK (currency = 'LKR'),
    payer_name TEXT NOT NULL,
    transfer_reference TEXT NOT NULL,
    payment_date TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'approved', 'rejected')),
    reviewer_user_id TEXT,
    decision_note TEXT,
    created_at_ms INTEGER NOT NULL,
    updated_at_ms INTEGER NOT NULL,
    FOREIGN KEY (user_id) REFERENCES app_users(id) ON DELETE CASCADE
);

CREATE UNIQUE INDEX IF NOT EXISTS index_payment_requests_user_reference
    ON payment_requests(user_id, transfer_reference);
CREATE INDEX IF NOT EXISTS index_payment_requests_status_created
    ON payment_requests(status, created_at_ms);
CREATE INDEX IF NOT EXISTS index_payment_requests_user_created
    ON payment_requests(user_id, created_at_ms);
