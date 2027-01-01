-- Add an expiry timestamp for approved Premium subscriptions.
-- Existing Premium rows keep NULL and remain active for backward compatibility.
ALTER TABLE app_subscriptions ADD COLUMN premium_until_ms INTEGER;
