-- Expand payment periods without losing existing payment history.
-- This migration rebuilds the staging payment table with the new billing-period constraint.
CREATE TABLE payment_requests_v2 (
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
    review_decision_id TEXT,
    created_at_ms INTEGER NOT NULL,
    updated_at_ms INTEGER NOT NULL,
    FOREIGN KEY (user_id) REFERENCES app_users(id) ON DELETE CASCADE
);

INSERT INTO payment_requests_v2 (
    id, user_id, plan, billing_period, amount_lkr, currency, payer_name,
    transfer_reference, payment_date, status, reviewer_user_id, decision_note,
    created_at_ms, updated_at_ms
)
SELECT
    id, user_id, plan, billing_period, amount_lkr, currency, payer_name,
    transfer_reference, payment_date, status, reviewer_user_id, decision_note,
    created_at_ms, updated_at_ms
FROM payment_requests;

DROP TABLE payment_requests;
ALTER TABLE payment_requests_v2 RENAME TO payment_requests;

CREATE UNIQUE INDEX index_payment_requests_user_reference
    ON payment_requests(user_id, transfer_reference);
CREATE UNIQUE INDEX index_payment_requests_review_decision
    ON payment_requests(review_decision_id) WHERE review_decision_id IS NOT NULL;
CREATE INDEX index_payment_requests_status_created
    ON payment_requests(status, created_at_ms);
CREATE INDEX index_payment_requests_user_created
    ON payment_requests(user_id, created_at_ms);
