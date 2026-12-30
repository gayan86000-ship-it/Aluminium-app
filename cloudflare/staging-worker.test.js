import test from "node:test";
import assert from "node:assert/strict";
import worker from "./staging-worker.js";

class FakeD1 {
  constructor() {
    this.users = new Map();
    this.sessions = new Map();
    this.subscriptions = new Map();
    this.data = new Map();
    this.paymentRequests = new Map();
  }
  async batch(statements) {
    const results = [];
    for (const statement of statements) results.push(await statement.run());
    return results;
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
            if (sql.startsWith("INSERT OR IGNORE INTO app_subscriptions (user_id,plan,status,trial_used,updated_at_ms) VALUES")) {
              const [user_id, updated_at_ms] = args;
              if (!db.subscriptions.has(user_id)) {
                db.subscriptions.set(user_id, {
                  plan: "free", status: "free", trial_started_at_ms: null,
                  trial_ends_at_ms: null, trial_used: 0, updated_at_ms
                });
              }
              return { success: true };
            }
            if (sql.startsWith("UPDATE app_subscriptions SET plan='premium',status='trial'")) {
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
            if (sql.startsWith("UPDATE app_subscriptions SET plan='premium',status='active'")) {
              const [updated_at_ms, requestId] = args;
              const payment = db.paymentRequests.get(requestId);
              const row = payment?.status === "approved" ? db.subscriptions.get(payment.user_id) : null;
              if (row) Object.assign(row, { plan: "premium", status: "active", trial_used: 1, updated_at_ms });
              return { success: true };
            }
            if (sql.startsWith("DELETE FROM sessions")) {
              db.sessions.delete(args[0]);
              return { success: true };
            }
            if (sql.startsWith("INSERT INTO payment_requests")) {
              const [id, user_id, billing_period, amount_lkr, payer_name, transfer_reference, payment_date, created_at_ms, updated_at_ms] = args;
              if ([...db.paymentRequests.values()].some(row => row.user_id === user_id && row.transfer_reference === transfer_reference)) throw new Error("UNIQUE constraint failed");
              db.paymentRequests.set(id, { id, user_id, plan: "premium", billing_period, amount_lkr, currency: "LKR", payer_name, transfer_reference, payment_date, status: "pending", reviewer_user_id: null, decision_note: null, created_at_ms, updated_at_ms });
              return { success: true };
            }
            if (sql.startsWith("UPDATE payment_requests SET status='approved'")) {
              const [reviewer_user_id, decision_note, updated_at_ms, id] = args;
              const row = db.paymentRequests.get(id);
              const changes = row && row.status === "pending" ? 1 : 0;
              if (changes) Object.assign(row, { status: "approved", reviewer_user_id, decision_note, updated_at_ms });
              return { success: true, meta: { changes } };
            }
            if (sql.startsWith("UPDATE payment_requests SET status='rejected'")) {
              const [reviewer_user_id, decision_note, updated_at_ms, id] = args;
              const row = db.paymentRequests.get(id);
              const changes = row && row.status === "pending" ? 1 : 0;
              if (changes) Object.assign(row, { status: "rejected", reviewer_user_id, decision_note, updated_at_ms });
              return { success: true, meta: { changes } };
            }
            if (sql.startsWith("INSERT OR IGNORE INTO app_subscriptions(user_id,plan,status,trial_used,updated_at_ms) SELECT")) {
              const [updated_at_ms, requestId] = args;
              const payment = db.paymentRequests.get(requestId);
              if (payment?.status === "approved" && !db.subscriptions.has(payment.user_id)) db.subscriptions.set(payment.user_id, { plan: "premium", status: "active", trial_started_at_ms: null, trial_ends_at_ms: null, trial_used: 1, updated_at_ms });
              return { success: true };
            }
            if (sql.startsWith("UPDATE app_subscriptions SET plan='premium',status='active'")) {
              const [updated_at_ms, requestId] = args;
              const payment = db.paymentRequests.get(requestId);
              const row = payment?.status === "approved" ? db.subscriptions.get(payment.user_id) : null;
              if (row) Object.assign(row, { plan: "premium", status: "active", trial_used: 1, updated_at_ms });
              return { success: true };
            }
            if (sql.startsWith("INSERT INTO app_data")) {
              const [id, user_id, data_json] = args;
              db.data.set(user_id, { id, data_json, updated_at: new Date().toISOString() });
              return { success: true };
            }
            throw new Error("Unexpected SQL run: " + sql);
          },
          async all() {
            if (sql.startsWith("SELECT id,plan,billing_period")) return { results: [...db.paymentRequests.values()].filter(row => row.user_id === args[0]).sort((a,b) => b.created_at_ms-a.created_at_ms).slice(0,30).map(row => ({...row})) };
            if (sql.startsWith("SELECT id,user_id,plan,billing_period")) return { results: [...db.paymentRequests.values()].sort((a,b) => a.created_at_ms-b.created_at_ms).slice(0,100).map(row => ({...row})) };
            throw new Error("Unexpected SQL all: " + sql);
          },
          async first() {
            if (sql.startsWith("SELECT 1 AS ok")) return { ok: 1 };
            if (sql.startsWith("SELECT COUNT(*) AS n FROM app_users WHERE rowid <=")) {
              const rank = [...db.users.keys()].indexOf(args[0]);
              return { n: rank < 0 ? 0 : rank + 1 };
            }
            if (sql.startsWith("SELECT COUNT(*) AS n FROM app_users")) return { n: db.users.size };
            if (sql.startsWith("SELECT id FROM app_users WHERE lower(username)=?")) {
              return [...db.users.values()].find(user => user.username.toLowerCase() === String(args[0]).toLowerCase()) || null;
            }
            if (sql.startsWith("SELECT id,username,password_hash")) {
              return [...db.users.values()].find(user => user.username.toLowerCase() === String(args[0]).toLowerCase()) || null;
            }
            if (sql.startsWith("SELECT user_id FROM sessions")) {
              return db.sessions.get(args[0]) || null;
            }
            if (sql.startsWith("SELECT plan,status,trial_started_at_ms")) {
              const row = db.subscriptions.get(args[0]);
              return row ? { ...row } : null;
            }
            if (sql.startsWith("SELECT user_id,billing_period,amount_lkr,status FROM payment_requests")) {
              const row = db.paymentRequests.get(args[0]);
              return row ? { user_id: row.user_id, billing_period: row.billing_period, amount_lkr: row.amount_lkr, status: row.status } : null;
            }
            if (sql.startsWith("SELECT status FROM payment_requests")) {
              const row = db.paymentRequests.get(args[0]);
              return row ? { status: row.status } : null;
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
    statement.all = async () => statement.bind().all();
    return statement;
  }
}

async function send(db, path, method = "GET", body = undefined, token = undefined, extraEnv = {}) {
  const headers = new Headers();
  if (body !== undefined) headers.set("Content-Type", "application/json");
  if (token) headers.set("Authorization", "Bearer " + token);
  const request = new Request("https://staging.test" + path, {
    method, headers, body: body === undefined ? undefined : JSON.stringify(body)
  });
  const response = await worker.fetch(request, { DB: db, ...extraEnv });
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

test("account usernames are case-insensitive at registration and login", async () => {
  const db = new FakeD1();
  const created = await send(db, "/register", "POST", {
    username: "BizFlowOwner", password: "correct-horse-battery"
  });
  assert.equal(created.status, 200);
  assert.equal(created.body.username, "bizflowowner");

  const duplicate = await send(db, "/register", "POST", {
    username: "BIZFLOWOWNER", password: "another-correct-password"
  });
  assert.equal(duplicate.status, 409);

  const login = await send(db, "/login", "POST", {
    username: "BIZFLOWOWNER", password: "correct-horse-battery"
  });
  assert.equal(login.status, 200);
  assert.ok(login.body.token);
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


test("payment requests are authenticated, priced by the server, and remain pending", async () => {
  const db = new FakeD1();
  const account = await send(db, "/register", "POST", { username: "buyeruser", password: "correct-horse-battery" });
  assert.equal(account.status, 200);
  const unauthenticated = await send(db, "/payments/request", "POST", { plan: "monthly" });
  assert.equal(unauthenticated.status, 401);
  const request = await send(db, "/payments/request", "POST", {
    plan: "monthly", payerName: "Test Payer", transferReference: "BANK-REF-1001", paymentDate: "2026-12-29"
  }, account.body.token);
  assert.equal(request.status, 201);
  assert.equal(request.body.request.amountLkr, 499);
  assert.equal(request.body.request.status, "pending");
  const annual = await send(db, "/payments/request", "POST", {
    plan: "annual", payerName: "Test Payer", transferReference: "BANK-REF-1002", paymentDate: "2026-12-29"
  }, account.body.token);
  assert.equal(annual.body.request.amountLkr, 10000);
  const subscription = await send(db, "/subscription", "GET", undefined, account.body.token);
  assert.equal(subscription.body.subscription.plan, "free");
  const duplicate = await send(db, "/payments/request", "POST", {
    plan: "annual", payerName: "Test Payer", transferReference: "BANK-REF-1001", paymentDate: "2026-12-29"
  }, account.body.token);
  assert.equal(duplicate.status, 409);
  const own = await send(db, "/payments/requests", "GET", undefined, account.body.token);
  assert.equal(own.body.requests.length, 2);
});

test("annual payment requests use the server-defined annual price", async () => {
  const db = new FakeD1();
  const account = await send(db, "/register", "POST", { username: "annualuser", password: "correct-horse-battery" });
  const request = await send(db, "/payments/request", "POST", {
    plan: "annual", payerName: "Annual Payer", transferReference: "BANK-REF-2001", paymentDate: "2026-12-29"
  }, account.body.token);
  assert.equal(request.status, 201);
  assert.equal(request.body.request.amountLkr, 10000);
});

test("only configured admins can review payments; approval activates Premium", async () => {
  const db = new FakeD1();
  const admin = await send(db, "/setup", "POST", { username: "adminuser", password: "correct-horse-battery" });
  const adminId = db.sessions.get(admin.body.token).user_id;
  const customer = await send(db, "/register", "POST", { username: "customer1", password: "correct-horse-battery" });
  const payment = await send(db, "/payments/request", "POST", {
    plan: "monthly", payerName: "Customer One", transferReference: "BANK-REF-3001", paymentDate: "2026-12-29"
  }, customer.body.token);
  const denied = await send(db, "/admin/payments", "GET", undefined, customer.body.token, { BIZFLOW_ADMIN_USER_IDS: adminId });
  assert.equal(denied.status, 403);
  const deniedApproval = await send(db, "/admin/payments/" + payment.body.request.id + "/approve", "POST", {}, customer.body.token, { BIZFLOW_ADMIN_USER_IDS: adminId });
  assert.equal(deniedApproval.status, 403);
  const queue = await send(db, "/admin/payments", "GET", undefined, admin.body.token, { BIZFLOW_ADMIN_USER_IDS: adminId });
  assert.equal(queue.status, 200);
  assert.equal(queue.body.requests.length, 1);
  const approved = await send(db, "/admin/payments/" + payment.body.request.id + "/approve", "POST", { note: "Bank credit verified" }, admin.body.token, { BIZFLOW_ADMIN_USER_IDS: adminId });
  assert.equal(approved.status, 200);
  const subscription = await send(db, "/subscription", "GET", undefined, customer.body.token);
  assert.equal(subscription.body.subscription.plan, "premium");
  assert.equal(subscription.body.subscription.status, "active");
  const repeated = await send(db, "/admin/payments/" + payment.body.request.id + "/approve", "POST", {}, admin.body.token, { BIZFLOW_ADMIN_USER_IDS: adminId });
  assert.equal(repeated.status, 409);
});

test("rejecting a payment request does not activate Premium", async () => {
  const db = new FakeD1();
  const admin = await send(db, "/setup", "POST", { username: "adminuser", password: "correct-horse-battery" });
  const adminId = db.sessions.get(admin.body.token).user_id;
  const customer = await send(db, "/register", "POST", { username: "customer2", password: "correct-horse-battery" });
  const payment = await send(db, "/payments/request", "POST", {
    plan: "monthly", payerName: "Customer Two", transferReference: "BANK-REF-4001", paymentDate: "2026-12-29"
  }, customer.body.token);
  const rejected = await send(db, "/admin/payments/" + payment.body.request.id + "/reject", "POST", { note: "Not found in bank statement" }, admin.body.token, { BIZFLOW_ADMIN_USER_IDS: adminId });
  assert.equal(rejected.status, 200);
  const subscription = await send(db, "/subscription", "GET", undefined, customer.body.token);
  assert.equal(subscription.body.subscription.plan, "free");
});


test("only the first 100 registered accounts receive the early monthly rate", async () => {
  const db = new FakeD1();
  for (let i = 0; i < 99; i++) {
    const id = "seed-user-" + i;
    db.users.set(id, { id, username: "seed" + i, password_hash: "unused" });
  }
  const hundredth = await send(db, "/register", "POST", { username: "customer100", password: "correct-horse-battery" });
  const hundredthPayment = await send(db, "/payments/request", "POST", {
    plan: "monthly", payerName: "Customer 100", transferReference: "BANK-100", paymentDate: "2026-12-30"
  }, hundredth.body.token);
  assert.equal(hundredthPayment.body.request.amountLkr, 499);

  const hundredFirst = await send(db, "/register", "POST", { username: "customer101", password: "correct-horse-battery" });
  const regularPayment = await send(db, "/payments/request", "POST", {
    plan: "monthly", payerName: "Customer 101", transferReference: "BANK-101", paymentDate: "2026-12-30"
  }, hundredFirst.body.token);
  assert.equal(regularPayment.body.request.amountLkr, 999);
});
