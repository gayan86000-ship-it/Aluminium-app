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
      VALUES('00000000-0000-0000-0000-000000000001','owner','gayan75000@gmail.com',123);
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
  assert.equal(db.prepare("SELECT email FROM app_users WHERE id=?").get("00000000-0000-0000-0000-000000000001").email, "gayan75000@gmail.com");
  db.close();
});
