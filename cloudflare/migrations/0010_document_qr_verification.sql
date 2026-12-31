-- Opaque, revocable document verification tokens for BizFlow ERP.
-- Apply to the BizFlow staging and production D1 databases before deploying the matching Worker.
-- Only SHA-256 token hashes are stored; raw bearer tokens are returned once to the authenticated app.
CREATE TABLE IF NOT EXISTS document_qr_verifications (
  token_hash TEXT PRIMARY KEY NOT NULL,
  owner_user_id TEXT NOT NULL,
  business_id TEXT NOT NULL,
  document_type TEXT NOT NULL CHECK (document_type IN ('INVOICE','QUOTATION','PURCHASE_ORDER')),
  document_id TEXT NOT NULL,
  document_number TEXT NOT NULL,
  issue_date TEXT NOT NULL,
  total_amount REAL NOT NULL CHECK (total_amount >= 0),
  currency_code TEXT NOT NULL CHECK (currency_code IN ('LKR','USD','INR')),
  document_status TEXT NOT NULL CHECK (document_status IN ('ISSUED','PAID','PARTIALLY_PAID','APPROVED','COMPLETED')),
  expires_at_ms INTEGER NOT NULL,
  revoked_at_ms INTEGER,
  created_at_ms INTEGER NOT NULL,
  FOREIGN KEY (owner_user_id) REFERENCES app_users(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS index_document_qr_owner_document
  ON document_qr_verifications(owner_user_id,business_id,document_type,document_id,created_at_ms DESC);
CREATE INDEX IF NOT EXISTS index_document_qr_expiry
  ON document_qr_verifications(expires_at_ms);

-- Store a one-minute rolling request counter against a hash of the client IP, not the raw IP.
CREATE TABLE IF NOT EXISTS document_qr_rate_limits (
  ip_hash TEXT NOT NULL,
  window_start_ms INTEGER NOT NULL,
  request_count INTEGER NOT NULL DEFAULT 0,
  PRIMARY KEY (ip_hash,window_start_ms)
);
CREATE INDEX IF NOT EXISTS index_document_qr_rate_limits_window
  ON document_qr_rate_limits(window_start_ms);
