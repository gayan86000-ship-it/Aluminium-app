-- Production BizFlow subscription, payments and owner-admin data.
-- Additive only: preserves all existing app_users, sessions, app_data and backup_log rows.
ALTER TABLE app_users ADD COLUMN premium_code TEXT;
CREATE UNIQUE INDEX IF NOT EXISTS index_app_users_premium_code_unique
  ON app_users(premium_code) WHERE premium_code IS NOT NULL AND premium_code <> '';

CREATE TABLE IF NOT EXISTS app_subscriptions (
  user_id TEXT PRIMARY KEY NOT NULL,
  plan TEXT NOT NULL DEFAULT 'free' CHECK (plan IN ('free','premium')),
  status TEXT NOT NULL DEFAULT 'free' CHECK (status IN ('free','trial','active','expired','pending')),
  trial_started_at_ms INTEGER,
  trial_ends_at_ms INTEGER,
  trial_used INTEGER NOT NULL DEFAULT 0 CHECK (trial_used IN (0,1)),
  premium_until_ms INTEGER,
  provider TEXT,
  provider_customer_id TEXT,
  provider_subscription_id TEXT,
  updated_at_ms INTEGER NOT NULL,
  FOREIGN KEY (user_id) REFERENCES app_users(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS index_app_subscriptions_status
  ON app_subscriptions(status);
INSERT OR IGNORE INTO app_subscriptions(user_id,plan,status,trial_used,updated_at_ms)
SELECT id,'free','free',0,CAST(strftime('%s','now') AS INTEGER)*1000 FROM app_users;

CREATE TABLE IF NOT EXISTS payment_requests (
  id TEXT PRIMARY KEY NOT NULL,
  user_id TEXT NOT NULL,
  plan TEXT NOT NULL CHECK (plan='premium'),
  billing_period TEXT NOT NULL CHECK (billing_period IN ('monthly','two_months','three_months','annual')),
  amount_lkr INTEGER NOT NULL CHECK (amount_lkr>0),
  currency TEXT NOT NULL DEFAULT 'LKR' CHECK (currency='LKR'),
  payer_name TEXT NOT NULL,
  transfer_reference TEXT NOT NULL,
  payment_date TEXT NOT NULL,
  status TEXT NOT NULL DEFAULT 'pending' CHECK (status IN ('pending','approved','rejected')),
  reviewer_user_id TEXT,
  decision_note TEXT,
  review_decision_id TEXT,
  created_at_ms INTEGER NOT NULL,
  updated_at_ms INTEGER NOT NULL,
  FOREIGN KEY (user_id) REFERENCES app_users(id) ON DELETE CASCADE
);
CREATE UNIQUE INDEX IF NOT EXISTS index_payment_requests_user_reference
  ON payment_requests(user_id,transfer_reference);
CREATE UNIQUE INDEX IF NOT EXISTS index_payment_requests_review_decision
  ON payment_requests(review_decision_id) WHERE review_decision_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS index_payment_requests_status_created
  ON payment_requests(status,created_at_ms);
CREATE INDEX IF NOT EXISTS index_payment_requests_user_created
  ON payment_requests(user_id,created_at_ms);

CREATE TABLE IF NOT EXISTS tracker_tasks (
  id TEXT PRIMARY KEY NOT NULL,
  title TEXT NOT NULL,
  description TEXT NOT NULL DEFAULT '',
  category TEXT NOT NULL DEFAULT 'General',
  status TEXT NOT NULL DEFAULT 'pending'
    CHECK (status IN ('pending','in_progress','blocked','verification','completed')),
  sort_order INTEGER NOT NULL DEFAULT 0,
  updated_at_ms INTEGER NOT NULL,
  verification_json TEXT
);
CREATE TABLE IF NOT EXISTS tracker_task_events (
  id TEXT PRIMARY KEY NOT NULL,
  task_id TEXT NOT NULL,
  actor_email TEXT NOT NULL,
  event_type TEXT NOT NULL,
  previous_status TEXT,
  new_status TEXT,
  note TEXT,
  evidence_json TEXT,
  created_at_ms INTEGER NOT NULL,
  FOREIGN KEY (task_id) REFERENCES tracker_tasks(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS index_tracker_tasks_status_order
  ON tracker_tasks(status,sort_order);
CREATE INDEX IF NOT EXISTS index_tracker_events_task_time
  ON tracker_task_events(task_id,created_at_ms DESC);
INSERT OR IGNORE INTO tracker_tasks
(id,title,description,category,status,sort_order,updated_at_ms)
VALUES
('invoice-quotation','Invoices & Quotations','Complete invoice and quotation screens, numbering, compact item rows, validation and PDF/JPG output.','Sales','pending',10,0),
('customers-suppliers','Customers & Suppliers','Complete customer/supplier records, account history, statements and balances.','Contacts','pending',20,0),
('finance-expenses','Finance & Expenses','Complete finance, expense, receipts, payments, profit/loss and cash flow workflows.','Finance','pending',30,0),
('reports-backups','Reports & Backups','Complete reports, year filters, exports, backup and restore reliability.','Reports','pending',40,0),
('sap-ui-navigation','SAP-style UI & Navigation','Complete consistent responsive layouts and navigation states for mobile and tablet.','Experience','pending',50,0),
('dashboard-charts','Dashboard Charts','Use real business-scoped data for income, expenses, profit and outstanding payment charts.','Dashboard','pending',60,0),
('multi-business-isolation','Multi-business Isolation','Verify every list, detail, search, export, report, backup and sync is isolated by business.','Security','pending',70,0),
('languages','Languages','Complete translation coverage across every screen and report.','Localization','pending',80,0),
('currencies','Currencies','Propagate selected currency formatting and calculations across invoices, finance and reports.','Localization','pending',90,0),
('subscriptions','Subscriptions','Verify trial, Free/Premium limits, payment approvals and annual resets.','Commercial','pending',100,0),
('owner-admin','Owner Admin','Verify owner email OTP, owner-only access and Premium account controls.','Administration','pending',110,0),
('reminders-notifications','Reminders & Notifications','Complete reminders and notification workflows.','Experience','pending',120,0),
('android-regression','Android Regression','Run device-level regression tests and verify existing local data remains intact.','Quality','pending',130,0),
('release-candidate','Release Candidate','Produce and install-test a release candidate after required checks pass.','Release','pending',140,0);

CREATE TABLE IF NOT EXISTS tracker_api_tokens (
  id TEXT PRIMARY KEY NOT NULL,
  owner_email TEXT NOT NULL,
  token_hash TEXT NOT NULL UNIQUE,
  created_at_ms INTEGER NOT NULL,
  revoked_at_ms INTEGER
);
CREATE INDEX IF NOT EXISTS index_tracker_api_tokens_owner
  ON tracker_api_tokens(owner_email,revoked_at_ms);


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
