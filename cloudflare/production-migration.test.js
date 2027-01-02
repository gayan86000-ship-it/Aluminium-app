import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { DatabaseSync } from "node:sqlite";

test("production migration 0009 is additive and preserves existing account data", () => {
  const db = new DatabaseSync(":memory:");
  db.exec(`
    PRAGMA foreign_keys = ON;
    CREATE TABLE app_users (
      id TEXT PRIMARY KEY NOT NULL,
      username TEXT NOT NULL,
      email TEXT,
      email_verified_at_ms INTEGER
    );
    CREATE TABLE sessions (token TEXT PRIMARY KEY, user_id TEXT NOT NULL);
    CREATE TABLE app_data (id TEXT PRIMARY KEY, user_id TEXT NOT NULL, data_json TEXT NOT NULL);
    CREATE TABLE backup_log (id INTEGER PRIMARY KEY, user_id TEXT NOT NULL, created_at TEXT);
    INSERT INTO app_users(id,username,email,email_verified_at_ms)
      VALUES('00000000-0000-0000-0000-000000000001','owner','gayan86000@gmail.com',123);
    INSERT INTO sessions(token,user_id) VALUES('preserve-session','00000000-0000-0000-0000-000000000001');
    INSERT INTO app_data(id,user_id,data_json) VALUES('existing-data','00000000-0000-0000-0000-000000000001','{"keep":true}');
    INSERT INTO backup_log(id,user_id,created_at) VALUES(1,'00000000-0000-0000-0000-000000000001','2026-12-31');
  `);
  const migration = readFileSync(new URL("./migrations/0009_production_admin_subscriptions.sql", import.meta.url), "utf8");
  db.exec(migration);

  const count = (table) => db.prepare(`SELECT COUNT(*) AS n FROM ${table}`).get().n;
  assert.equal(count("app_users"), 1);
  assert.equal(count("sessions"), 1);
  assert.equal(count("app_data"), 1);
  assert.equal(count("backup_log"), 1);
  assert.equal(count("app_subscriptions"), 1);
  assert.equal(count("payment_requests"), 0);
  assert.equal(count("tracker_tasks"), 14);
  assert.equal(count("tracker_task_events"), 0);
  assert.equal(count("tracker_api_tokens"), 0);
  assert.equal(count("admin_action_audit"), 0);
  assert.equal(db.prepare("SELECT plan,status FROM app_subscriptions WHERE user_id=?").get("00000000-0000-0000-0000-000000000001").status, "free");
  assert.equal(db.prepare("SELECT email FROM app_users WHERE id=?").get("00000000-0000-0000-0000-000000000001").email, "gayan86000@gmail.com");
  db.close();
});


test("production subscription repair preserves legacy rows and enables all final billing periods", () => {
  const db = new DatabaseSync(":memory:");
  db.exec(`
    PRAGMA foreign_keys = ON;
    CREATE TABLE app_users (
      id TEXT PRIMARY KEY NOT NULL,
      username TEXT UNIQUE NOT NULL,
      password_hash TEXT NOT NULL,
      created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
      email TEXT,
      email_verified_at_ms INTEGER,
      email_verification_code_hash TEXT,
      email_verification_expires_at_ms INTEGER,
      email_verification_attempts INTEGER NOT NULL DEFAULT 0,
      premium_code TEXT,
      last_email_backup_at_ms INTEGER
    );
    CREATE TABLE app_subscriptions (
      user_id TEXT PRIMARY KEY NOT NULL,
      plan TEXT NOT NULL DEFAULT 'free' CHECK (plan IN ('free','premium')),
      status TEXT NOT NULL DEFAULT 'free' CHECK (status IN ('free','trial','active','expired','pending')),
      trial_started_at_ms INTEGER,
      trial_ends_at_ms INTEGER,
      trial_used INTEGER NOT NULL DEFAULT 0 CHECK (trial_used IN (0,1)),
      provider TEXT,
      provider_customer_id TEXT,
      provider_subscription_id TEXT,
      updated_at_ms INTEGER NOT NULL,
      FOREIGN KEY(user_id) REFERENCES app_users(id) ON DELETE CASCADE
    );
    CREATE TABLE payment_requests (
      id TEXT PRIMARY KEY NOT NULL,
      user_id TEXT NOT NULL,
      plan TEXT NOT NULL CHECK (plan = 'premium'),
      billing_period TEXT NOT NULL CHECK (billing_period IN ('monthly','annual')),
      amount_lkr INTEGER NOT NULL CHECK (amount_lkr > 0),
      currency TEXT NOT NULL DEFAULT 'LKR' CHECK (currency = 'LKR'),
      payer_name TEXT NOT NULL,
      transfer_reference TEXT NOT NULL,
      payment_date TEXT NOT NULL,
      status TEXT NOT NULL DEFAULT 'pending' CHECK (status IN ('pending','approved','rejected')),
      reviewer_user_id TEXT,
      decision_note TEXT,
      created_at_ms INTEGER NOT NULL,
      updated_at_ms INTEGER NOT NULL,
      FOREIGN KEY(user_id) REFERENCES app_users(id) ON DELETE CASCADE
    );
    CREATE UNIQUE INDEX index_payment_requests_user_reference
      ON payment_requests(user_id, transfer_reference);
    CREATE INDEX index_payment_requests_status_created
      ON payment_requests(status, created_at_ms);
    CREATE INDEX index_payment_requests_user_created
      ON payment_requests(user_id, created_at_ms);

    INSERT INTO app_users(id,username,password_hash) VALUES('owner-1','owner','hash');
    INSERT INTO app_subscriptions(user_id,plan,status,trial_used,updated_at_ms)
      VALUES('owner-1','free','free',0,100);
    INSERT INTO payment_requests(
      id,user_id,plan,billing_period,amount_lkr,currency,payer_name,
      transfer_reference,payment_date,status,reviewer_user_id,decision_note,created_at_ms,updated_at_ms
    ) VALUES('payment-1','owner-1','premium','monthly',1000,'LKR','Owner','REF-1000','2027-01-01','pending',NULL,NULL,200,201);
  `);

  const migration = readFileSync(new URL("./production-migrations/0001_repair_subscription_billing_schema.sql", import.meta.url), "utf8");
  db.exec(migration);

  const subscription = db.prepare("SELECT plan,status,trial_used,updated_at_ms,premium_until_ms FROM app_subscriptions WHERE user_id='owner-1'").get();
  assert.equal(subscription.plan, "free");
  assert.equal(subscription.status, "free");
  assert.equal(subscription.trial_used, 0);
  assert.equal(subscription.updated_at_ms, 100);
  assert.equal(subscription.premium_until_ms, null);

  const payment = db.prepare("SELECT id,user_id,billing_period,amount_lkr,transfer_reference,status,created_at_ms,updated_at_ms,review_decision_id FROM payment_requests WHERE id='payment-1'").get();
  assert.equal(payment.id, "payment-1");
  assert.equal(payment.user_id, "owner-1");
  assert.equal(payment.billing_period, "monthly");
  assert.equal(payment.amount_lkr, 1000);
  assert.equal(payment.transfer_reference, "REF-1000");
  assert.equal(payment.status, "pending");
  assert.equal(payment.created_at_ms, 200);
  assert.equal(payment.updated_at_ms, 201);
  assert.equal(payment.review_decision_id, null);

  for (const [id, period, amount] of [["payment-2","two_months",2000],["payment-3","three_months",3000],["payment-4","annual",10000]]) {
    db.prepare(`INSERT INTO payment_requests(
      id,user_id,plan,billing_period,amount_lkr,payer_name,transfer_reference,payment_date,created_at_ms,updated_at_ms
    ) VALUES(?,?,'premium',?,?, 'Test',?,'2027-01-02',300,301)`).run(id,"owner-1",period,amount,"REF-"+id);
  }
  assert.equal(db.prepare("SELECT COUNT(*) AS n FROM payment_requests").get().n, 4);
  assert.throws(() => db.prepare(`INSERT INTO payment_requests(
    id,user_id,plan,billing_period,amount_lkr,payer_name,transfer_reference,payment_date,created_at_ms,updated_at_ms
  ) VALUES('invalid','owner-1','premium','weekly',500,'Test','REF-INVALID','2027-01-02',400,401)`).run(), /CHECK constraint failed/);
  assert.equal(db.prepare("SELECT COUNT(*) AS n FROM sqlite_master WHERE type='index' AND name='index_payment_requests_user_reference'").get().n, 1);
  assert.equal(db.prepare("SELECT COUNT(*) AS n FROM sqlite_master WHERE type='index' AND name='index_payment_requests_review_decision'").get().n, 1);
  db.close();
});
