-- Enable the owner-only BizFlow development tracker in the isolated production database.
-- Only project task metadata is seeded; no customer or business data is copied.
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
CREATE TABLE IF NOT EXISTS tracker_api_tokens (
  id TEXT PRIMARY KEY NOT NULL,
  owner_email TEXT NOT NULL,
  token_hash TEXT NOT NULL UNIQUE,
  created_at_ms INTEGER NOT NULL,
  revoked_at_ms INTEGER
);
CREATE INDEX IF NOT EXISTS index_tracker_api_tokens_owner
  ON tracker_api_tokens(owner_email,revoked_at_ms);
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
('owner-admin','Owner Admin','Verify owner email OTP, owner-only access and Premium account controls in production.','Administration','pending',110,0),
('reminders-notifications','Reminders & Notifications','Complete reminders and notification workflows.','Experience','pending',120,0),
('android-regression','Android Regression','Run device-level regression tests and verify existing local data remains intact.','Quality','pending',130,0),
('release-candidate','Release Candidate','Produce and install-test a release candidate after all required checks pass.','Release','pending',140,0);
