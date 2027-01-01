-- Add the audit table required by Owner Admin actions in the isolated BizFlow production database.
-- This migration is additive and does not alter existing customer or business data.
CREATE TABLE IF NOT EXISTS admin_action_audit (
  id TEXT PRIMARY KEY NOT NULL,
  actor_user_id TEXT NOT NULL,
  action TEXT NOT NULL,
  target_user_id TEXT,
  target_payment_id TEXT,
  details_json TEXT,
  created_at_ms INTEGER NOT NULL,
  FOREIGN KEY (actor_user_id) REFERENCES app_users(id)
);
CREATE INDEX IF NOT EXISTS index_admin_audit_created
  ON admin_action_audit(created_at_ms DESC);
CREATE INDEX IF NOT EXISTS index_admin_audit_actor_created
  ON admin_action_audit(actor_user_id,created_at_ms DESC);
