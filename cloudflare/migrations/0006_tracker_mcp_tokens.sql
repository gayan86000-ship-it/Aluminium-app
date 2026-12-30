-- Scoped bearer credentials for the ChatGPT tracker MCP bridge.
-- Tokens are stored only as SHA-256 hashes and can be rotated/revoked by a verified owner.
CREATE TABLE IF NOT EXISTS tracker_api_tokens (
  id TEXT PRIMARY KEY NOT NULL,
  owner_email TEXT NOT NULL,
  token_hash TEXT NOT NULL UNIQUE,
  created_at_ms INTEGER NOT NULL,
  revoked_at_ms INTEGER
);
CREATE INDEX IF NOT EXISTS index_tracker_api_tokens_owner
  ON tracker_api_tokens(owner_email, revoked_at_ms);
