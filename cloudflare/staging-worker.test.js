import test from "node:test";
import assert from "node:assert/strict";
import worker from "./staging-worker.js";

class FakeD1 {
  constructor() {
    this.users = new Map();
    this.sessions = new Map();
    this.subscriptions = new Map();
    this.data = new Map();
  }
  prepare(sql) {
    const db = this;
    const statement = {
      bind(...args) {
        return {
          async run() {
            if (sql.startsWith("INSERT INTO app_users")) {
              const [id, username, password_hash] = args;
              if ([...db.users.values()].some(user => user.username === username)) throw new Error("UNIQUE constraint failed");
              db.users.set(id, { id, username, password_hash });
              return { success: true };
            }
            if (sql.startsWith("INSERT INTO sessions")) {
              const [token, user_id] = args;
              db.sessions.set(token, { user_id });
              return { success: true };
            }
            if (sql.startsWith("INSERT OR IGNORE INTO app_subscriptions")) {
              const [user_id, updated_at_ms] = args;
              if (!db.subscriptions.has(user_id)) {
                db.subscriptions.set(user_id, {
                  plan: "free", status: "free", trial_started_at_ms: null,
                  trial_ends_at_ms: null, trial_used: 0, updated_at_ms
                });
              }
              return { success: true };
            }
            if (sql.startsWith("UPDATE app_subscriptions")) {
              const [started, ends, updated, user_id] = args;
              const row = db.subscriptions.get(user_id);
              if (row && row.trial_used === 0 && row.status === "free") {
                Object.assign(row, {
                  plan: "premium", status: "trial", trial_started_at_ms: started,
                  trial_ends_at_ms: ends, trial_used: 1, updated_at_ms: updated
                });
              }
              return { success: true };
            }
            if (sql.startsWith("DELETE FROM sessions")) {
              db.sessions.delete(args[0]);
              return { success: true };
            }
            if (sql.startsWith("INSERT INTO app_data")) {
              const [id, user_id, data_json] = args;
              db.data.set(user_id, { id, data_json, updated_at: new Date().toISOString() });
              return { success: true };
            }
            throw new Error("Unexpected SQL run: " + sql);
          },
          async first() {
            if (sql.startsWith("SELECT 1 AS ok")) return { ok: 1 };
            if (sql.startsWith("SELECT COUNT(*) AS n FROM app_users")) return { n: db.users.size };
            if (sql.startsWith("SELECT id,username,password_hash")) {
              return [...db.users.values()].find(user => user.username === args[0]) || null;
            }
            if (sql.startsWith("SELECT user_id FROM sessions")) {
              return db.sessions.get(args[0]) || null;
            }
            if (sql.startsWith("SELECT plan,status,trial_started_at_ms")) {
              const row = db.subscriptions.get(args[0]);
              return row ? { ...row } : null;
            }
            if (sql.startsWith("SELECT data_json,updated_at FROM app_data")) {
              return db.data.get(args[0]) || null;
            }
            throw new Error("Unexpected SQL first: " + sql);
          }
        };
      }
    };
    statement.first = async () => statement.bind().first();
    return statement;
  }
}

async function send(db, path, method = "GET", body = undefined, token = undefined) {
  const headers = new Headers();
  if (body !== undefined) headers.set("Content-Type", "application/json");
  if (token) headers.set("Authorization", "Bearer " + token);
  const request = new Request("https://staging.test" + path, {
    method, headers, body: body === undefined ? undefined : JSON.stringify(body)
  });
  const response = await worker.fetch(request, { DB: db });
  return { status: response.status, body: await response.json() };
}

test("staging health endpoint checks its isolated database", async () => {
  const result = await send(new FakeD1(), "/health");
  assert.equal(result.status, 200);
  assert.equal(result.body.ok, true);
});

test("setup creates an account and login returns a valid session", async () => {
  const db = new FakeD1();
  const setup = await send(db, "/setup", "POST", { username: "trialuser", password: "correct-horse-battery" });
  assert.equal(setup.status, 200);
  assert.ok(setup.body.token);
  const login = await send(db, "/login", "POST", { username: "trialuser", password: "correct-horse-battery" });
  assert.equal(login.status, 200);
  assert.ok(login.body.token);
  const invalid = await send(db, "/login", "POST", { username: "trialuser", password: "wrong-password" });
  assert.equal(invalid.status, 401);
});

test("staging registration supports multiple isolated test accounts and rejects duplicate names", async () => {
  const db = new FakeD1();
  const first = await send(db, "/register", "POST", { username: "trialuser", password: "correct-horse-battery" });
  assert.equal(first.status, 200);
  assert.ok(first.body.token);
  const duplicate = await send(db, "/register", "POST", { username: "trialuser", password: "another-correct-password" });
  assert.equal(duplicate.status, 409);
  const shortPassword = await send(db, "/register", "POST", { username: "seconduser", password: "short" });
  assert.equal(shortPassword.status, 400);
  const second = await send(db, "/register", "POST", { username: "seconduser", password: "another-correct-password" });
  assert.equal(second.status, 200);
  const secondPlan = await send(db, "/subscription", "GET", undefined, second.body.token);
  assert.equal(secondPlan.body.subscription.plan, "free");
  assert.equal(secondPlan.body.subscription.trialAvailable, true);
});

test("trial starts once for seven days and repeated starts never extend it", async () => {
  const db = new FakeD1();
  const setup = await send(db, "/setup", "POST", { username: "trialuser", password: "correct-horse-battery" });
  const first = await send(db, "/trial/start", "POST", {}, setup.body.token);
  assert.equal(first.status, 200);
  assert.equal(first.body.subscription.serverVerified, true);
  assert.equal(first.body.subscription.plan, "premium");
  assert.equal(first.body.subscription.trialEndsAtMillis - first.body.subscription.trialStartedAtMillis, 7 * 24 * 60 * 60 * 1000);
  const firstEnd = first.body.subscription.trialEndsAtMillis;
  const repeated = await send(db, "/trial/start", "POST", {}, setup.body.token);
  assert.equal(repeated.status, 200);
  assert.equal(repeated.body.subscription.trialEndsAtMillis, firstEnd);
});

test("expired trial falls back to Free and cannot be restarted", async () => {
  const db = new FakeD1();
  const setup = await send(db, "/setup", "POST", { username: "trialuser", password: "correct-horse-battery" });
  await send(db, "/trial/start", "POST", {}, setup.body.token);
  db.subscriptions.get([...db.users.keys()][0]).trial_ends_at_ms = Date.now() - 1000;
  const status = await send(db, "/subscription", "GET", undefined, setup.body.token);
  assert.equal(status.body.subscription.plan, "free");
  assert.equal(status.body.subscription.status, "expired");
  const restart = await send(db, "/trial/start", "POST", {}, setup.body.token);
  assert.equal(restart.status, 409);
});

test("unauthenticated requests cannot inspect or start subscriptions", async () => {
  const db = new FakeD1();
  assert.equal((await send(db, "/subscription")).status, 401);
  assert.equal((await send(db, "/trial/start", "POST", {})).status, 401);
});
