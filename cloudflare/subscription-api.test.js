import test from "node:test";
import assert from "node:assert/strict";
import { handleSubscriptionRequest, subscriptionTrialDurationMillis } from "./subscription-api.js";

class FakeD1 {
  constructor() { this.rows = new Map(); }
  prepare(sql) {
    const db = this;
    return {
      bind(...args) {
        return {
          async run() {
            if (sql.startsWith("INSERT OR IGNORE INTO app_subscriptions")) {
              const [userId, now] = args;
              if (!db.rows.has(userId)) {
                db.rows.set(userId, {
                  plan: "free", status: "free", trial_started_at_ms: null,
                  trial_ends_at_ms: null, trial_used: 0, updated_at_ms: now
                });
              }
              return { success: true };
            }
            if (sql.startsWith("UPDATE app_subscriptions")) {
              const [startedAt, endsAt, updatedAt, userId] = args;
              const row = db.rows.get(userId);
              if (row && row.trial_used === 0 && row.status === "free") {
                Object.assign(row, {
                  plan: "premium", status: "trial", trial_started_at_ms: startedAt,
                  trial_ends_at_ms: endsAt, trial_used: 1, updated_at_ms: updatedAt
                });
              }
              return { success: true };
            }
            throw new Error("Unexpected SQL run: " + sql);
          },
          async first() {
            if (sql.startsWith("SELECT plan, status")) return db.rows.get(args[0]) || null;
            throw new Error("Unexpected SQL first: " + sql);
          }
        };
      }
    };
  }
}

async function call(db, path, method, userId = "user-1") {
  const request = new Request("https://staging.example" + path, { method });
  const response = await handleSubscriptionRequest({ request, env: { DB: db }, userId, path });
  return { status: response.status, body: await response.json() };
}

test("new account receives Free and one unused trial", async () => {
  const db = new FakeD1();
  const result = await call(db, "/subscription", "GET");
  assert.equal(result.status, 200);
  assert.equal(result.body.subscription.plan, "free");
  assert.equal(result.body.subscription.trialAvailable, true);
  assert.equal(result.body.subscription.serverVerified, true);
});

test("trial starts once for exactly seven days and repeated start cannot extend it", async () => {
  const db = new FakeD1();
  const started = await call(db, "/trial/start", "POST");
  assert.equal(started.status, 200);
  const firstEnd = started.body.subscription.trialEndsAtMillis;
  assert.equal(firstEnd - started.body.subscription.trialStartedAtMillis, subscriptionTrialDurationMillis);
  assert.equal(subscriptionTrialDurationMillis, 7 * 24 * 60 * 60 * 1000);

  const repeated = await call(db, "/trial/start", "POST");
  assert.equal(repeated.status, 200);
  assert.equal(repeated.body.subscription.trialEndsAtMillis, firstEnd);
});

test("expired trial falls back to Free and cannot be restarted", async () => {
  const db = new FakeD1();
  await call(db, "/trial/start", "POST");
  const row = db.rows.get("user-1");
  row.trial_ends_at_ms = Date.now() - 1000;

  const status = await call(db, "/subscription", "GET");
  assert.equal(status.body.subscription.plan, "free");
  assert.equal(status.body.subscription.status, "expired");
  assert.equal(status.body.subscription.trialAvailable, false);

  const restart = await call(db, "/trial/start", "POST");
  assert.equal(restart.status, 409);
});

test("subscription records are isolated by authenticated user ID", async () => {
  const db = new FakeD1();
  await call(db, "/trial/start", "POST", "user-1");
  const second = await call(db, "/subscription", "GET", "user-2");
  assert.equal(second.body.subscription.plan, "free");
  assert.equal(second.body.subscription.trialAvailable, true);
});

test("missing authenticated user is rejected", async () => {
  const db = new FakeD1();
  const result = await call(db, "/subscription", "GET", "");
  assert.equal(result.status, 503);
});
