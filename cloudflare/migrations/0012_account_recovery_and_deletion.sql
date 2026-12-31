-- One-time password recovery codes and per-IP throttling for BizFlow accounts.
CREATE TABLE IF NOT EXISTS account_recovery_codes (
  user_id TEXT PRIMARY KEY NOT NULL,
  code_hash TEXT NOT NULL,
  expires_at_ms INTEGER NOT NULL,
  attempts INTEGER NOT NULL DEFAULT 0,
  created_at_ms INTEGER NOT NULL,
  FOREIGN KEY (user_id) REFERENCES app_users(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS index_account_recovery_codes_expiry
  ON account_recovery_codes(expires_at_ms);

CREATE TABLE IF NOT EXISTS account_recovery_attempts (
  ip_hash TEXT NOT NULL,
  attempted_at_ms INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS index_account_recovery_attempts_ip_time
  ON account_recovery_attempts(ip_hash, attempted_at_ms);
