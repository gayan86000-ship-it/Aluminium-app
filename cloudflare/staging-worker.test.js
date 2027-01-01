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
    this.audit = [];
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
              const [id, username, password_hash, premium_code] = args;
              if ([...db.users.values()].some(user => user.username === username)) throw new Error("UNIQUE constraint failed");
              db.users.set(id, { id, username, password_hash, premium_code, email: null, email_verified_at_ms: null });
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
                  trial_ends_at_ms: null, trial_used: 0, premium_until_ms: null, updated_at_ms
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
              const [updated_at_ms, secondArg, approvalUpdatedAt, requestId] = args.length === 4 ? args : [args[0], args[1], args[0], args[1]];
              if (sql.includes("premium_until_ms=NULL") && sql.includes("WHERE user_id=?")) {
                const row = db.subscriptions.get(secondArg);
                if (row) Object.assign(row, { plan: "premium", status: "active", trial_used: 1, premium_until_ms: null, updated_at_ms });
              } else if (sql.includes("premium_until_ms")) {
                const payment = db.paymentRequests.get(requestId);
                const row = payment?.status === "approved" ? db.subscriptions.get(payment.user_id) : null;
                const duration = payment?.billing_period === "annual" ? 365 * 86400000 :
                  payment?.billing_period === "three_months" ? 90 * 86400000 :
                  payment?.billing_period === "two_months" ? 60 * 86400000 : 30 * 86400000;
                if (row) Object.assign(row, { plan: "premium", status: "active", trial_used: 1, premium_until_ms: updated_at_ms + duration, updated_at_ms: approvalUpdatedAt });
              } else if (sql.includes("WHERE user_id=?")) {
                const row = db.subscriptions.get(secondArg);
                if (row) Object.assign(row, { plan: "premium", status: "active", trial_used: 1, updated_at_ms });
              } else {
                const payment = db.paymentRequests.get(secondArg);
                const row = payment?.status === "approved" ? db.subscriptions.get(payment.user_id) : null;
                if (row) Object.assign(row, { plan: "premium", status: "active", trial_used: 1, updated_at_ms });
              }
              return { success: true };
            }
            if (sql.startsWith("UPDATE app_users SET email=?,email_verified_at_ms=NULL,email_verification_code_hash=?,email_verification_expires_at_ms=? WHERE id=?")) {
              const [email, email_verification_code_hash, email_verification_expires_at_ms, id] = args;
              Object.assign(db.users.get(id), { email, email_verified_at_ms: null, email_verification_code_hash, email_verification_expires_at_ms });
              return { success: true };
            }
            if (sql.startsWith("UPDATE app_users SET email_verified_at_ms=?")) {
              const [email_verified_at_ms, id] = args;
              Object.assign(db.users.get(id), { email_verified_at_ms, email_verification_code_hash: null, email_verification_expires_at_ms: null });
              return { success: true };
            }
            if (sql.startsWith("UPDATE app_subscriptions SET plan='premium',status='active',trial_used=1,premium_until_ms=NULL,updated_at_ms=? WHERE user_id=?")) {
              const [updated_at_ms, user_id] = args;
              const row = db.subscriptions.get(user_id);
              if (row) Object.assign(row, { plan: "premium", status: "active", trial_used: 1, premium_until_ms: null, updated_at_ms });
              return { success: true };
            }
            if (sql.startsWith("UPDATE app_subscriptions SET plan='free',status='free',premium_until_ms=NULL,updated_at_ms=? WHERE user_id=?")) {
              const [updated_at_ms, user_id] = args;
              const row = db.subscriptions.get(user_id);
              if (row) Object.assign(row, { plan: "free", status: "free", premium_until_ms: null, updated_at_ms });
              return { success: true };
            }
            if (sql.startsWith("UPDATE app_subscriptions SET plan='free',status='free',trial_used=0")) {
              const [updated_at_ms, user_id] = args;
              const row = db.subscriptions.get(user_id);
              if (row) Object.assign(row, { plan: "free", status: "free", trial_used: 0, trial_started_at_ms: null, trial_ends_at_ms: null, updated_at_ms });
              return { success: true, meta: { changes: row ? 1 : 0 } };
            }
            if (sql.startsWith("INSERT INTO admin_action_audit")) {
              if (sql.includes(" SELECT ?,?")) {
                const paymentId = args[4];
                const payment = db.paymentRequests.get(paymentId);
                if (payment && (sql.includes("'payment_approved'") ? payment.status === "approved" : payment.status === "rejected")) {
                  db.audit.push({ id: args[0], actor_user_id: args[1], action: sql.includes("'payment_approved'") ? "payment_approved" : "payment_rejected", target_user_id: payment.user_id, target_payment_id: paymentId, details_json: args[2], created_at_ms: args[3] });
                }
              } else {
                const [id, actor_user_id, action, target_user_id, target_payment_id, details_json, created_at_ms] = args;
                db.audit.push({ id, actor_user_id, action, target_user_id, target_payment_id, details_json, created_at_ms });
              }
              return { success: true, meta: { changes: 1 } };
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
            if (sql.startsWith("SELECT u.id,u.username,u.email")) return { results: [...db.users.values()].map(user => ({ ...user, plan: db.subscriptions.get(user.id)?.plan || "free", status: db.subscriptions.get(user.id)?.status || "free", trial_used: db.subscriptions.get(user.id)?.trial_used || 0, trial_started_at_ms: db.subscriptions.get(user.id)?.trial_started_at_ms, trial_ends_at_ms: db.subscriptions.get(user.id)?.trial_ends_at_ms, premium_until_ms: db.subscriptions.get(user.id)?.premium_until_ms })) };
            if (sql.startsWith("SELECT u.id AS owner_user_id,u.username AS owner_username,d.data_json")) return { results: [...db.users.values()].map(user => ({ owner_user_id: user.id, owner_username: user.username, data_json: db.data.get(user.id)?.data_json || null })) };
            if (sql.startsWith("SELECT a.id,a.action,a.target_user_id")) return { results: db.audit.slice().reverse() };
            if (sql.startsWith("SELECT id,plan,billing_period")) return { results: [...db.paymentRequests.values()].filter(row => row.user_id === args[0]).sort((a,b) => b.created_at_ms-a.created_at_ms).slice(0,30).map(row => ({...row})) };
            if (sql.startsWith("SELECT id,user_id,plan,billing_period")) return { results: [...db.paymentRequests.values()].sort((a,b) => a.created_at_ms-b.created_at_ms).slice(0,100).map(row => ({...row})) };
            throw new Error("Unexpected SQL all: " + sql);
          },
          async first() {
            if (sql.startsWith("SELECT 1 AS ok")) return { ok: 1 };
            if (sql.startsWith("SELECT id FROM app_users WHERE premium_code=?")) return [...db.users.values()].find(user => user.premium_code === args[0]) || null;
            if (sql.startsWith("SELECT id FROM app_users WHERE id=?")) return db.users.get(args[0]) || null;
            if (sql.startsWith("SELECT email,email_verified_at_ms FROM app_users WHERE id=?")) {
              const user = db.users.get(args[0]);
              return user ? { email: user.email, email_verified_at_ms: user.email_verified_at_ms } : null;
            }
            if (sql.startsWith("SELECT COUNT(*) AS n FROM payment_requests WHERE status='pending'")) return { n: [...db.paymentRequests.values()].filter(row => row.status === "pending").length };
            if (sql.startsWith("SELECT COUNT(*) AS n FROM app_subscriptions WHERE plan='premium'")) return { n: [...db.subscriptions.values()].filter(row => row.plan === "premium" && ["trial", "active"].includes(row.status)).length };
            if (sql.startsWith("SELECT id FROM app_users WHERE lower(email)=? AND id<>?")) return [...db.users.values()].find(user => user.email?.toLowerCase() === String(args[0]).toLowerCase() && user.id !== args[1]) || null;
            if (sql.startsWith("SELECT email,email_verification_code_hash,email_verification_expires_at_ms FROM app_users WHERE id=?")) {
              const user = db.users.get(args[0]);
              return user ? { email: user.email, email_verification_code_hash: user.email_verification_code_hash, email_verification_expires_at_ms: user.email_verification_expires_at_ms } : null;
            }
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

test("six-character passwords are accepted for registration and login", async () => {
  const db = new FakeD1();
  const created = await send(db, "/register", "POST", { username: "sixcharuser", password: "abc123" });
  assert.equal(created.status, 200);
  assert.ok(created.body.token);
  const login = await send(db, "/login", "POST", { username: "sixcharuser", password: "abc123" });
  assert.equal(login.status, 200);
  const tooShort = await send(db, "/register", "POST", { username: "shortuser", password: "abc12" });
  assert.equal(tooShort.status, 400);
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
  assert.equal(request.body.request.amountLkr, 1000);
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

test("two-month and three-month plans use the fixed server prices", async () => {
  const db = new FakeD1();
  const account = await send(db, "/register", "POST", { username: "multimonthuser", password: "correct-horse-battery" });
  const twoMonths = await send(db, "/payments/request", "POST", {
    plan: "two_months", payerName: "Two Month Payer", transferReference: "BANK-REF-2M", paymentDate: "2026-12-30"
  }, account.body.token);
  const threeMonths = await send(db, "/payments/request", "POST", {
    plan: "three_months", payerName: "Three Month Payer", transferReference: "BANK-REF-3M", paymentDate: "2026-12-30"
  }, account.body.token);
  assert.equal(twoMonths.status, 201);
  assert.equal(twoMonths.body.request.amountLkr, 2000);
  assert.equal(threeMonths.status, 201);
  assert.equal(threeMonths.body.request.amountLkr, 3000);
});

test("only configured admins can review payments; approval activates Premium", async () => {
  const db = new FakeD1();
  const admin = await send(db, "/setup", "POST", { username: "adminuser", password: "correct-horse-battery" });
  const adminId = db.sessions.get(admin.body.token).user_id;
  Object.assign(db.users.get(adminId), { email: "gayan75000@gmail.com", email_verified_at_ms: Date.now() });
  const customer = await send(db, "/register", "POST", { username: "customer1", password: "correct-horse-battery" });
  const payment = await send(db, "/payments/request", "POST", {
    plan: "monthly", payerName: "Customer One", transferReference: "BANK-REF-3001", paymentDate: "2026-12-29"
  }, customer.body.token);
  const denied = await send(db, "/admin/payments", "GET", undefined, customer.body.token);
  assert.equal(denied.status, 403);
  const deniedApproval = await send(db, "/admin/payments/" + payment.body.request.id + "/approve", "POST", {}, customer.body.token);
  assert.equal(deniedApproval.status, 403);
  const queue = await send(db, "/admin/payments", "GET", undefined, admin.body.token);
  assert.equal(queue.status, 200);
  assert.equal(queue.body.requests.length, 1);
  const approvedAt = Date.now();
  const approved = await send(db, "/admin/payments/" + payment.body.request.id + "/approve", "POST", { note: "Bank credit verified" }, admin.body.token);
  assert.equal(approved.status, 200);
  const storedSubscription = db.subscriptions.get(db.sessions.get(customer.body.token).user_id);
  assert.ok(storedSubscription.premium_until_ms >= approvedAt + 30 * 86400000);
  assert.ok(storedSubscription.premium_until_ms <= Date.now() + 30 * 86400000);
  const subscription = await send(db, "/subscription", "GET", undefined, customer.body.token);
  assert.equal(subscription.body.subscription.plan, "premium");
  assert.equal(subscription.body.subscription.status, "active");
  const repeated = await send(db, "/admin/payments/" + payment.body.request.id + "/approve", "POST", {}, admin.body.token);
  assert.equal(repeated.status, 409);
});

test("approved 2-month and 3-month plans receive matching Premium expiry dates", async () => {
  for (const [plan, days, suffix] of [["two_months", 60, "2M"], ["three_months", 90, "3M"]]) {
    const db = new FakeD1();
    const admin = await send(db, "/setup", "POST", { username: "admin" + suffix, password: "correct-horse-battery" });
    const adminId = db.sessions.get(admin.body.token).user_id;
    Object.assign(db.users.get(adminId), { email: "gayan75000@gmail.com", email_verified_at_ms: Date.now() });
    const customer = await send(db, "/register", "POST", { username: "customer" + suffix, password: "correct-horse-battery" });
    const payment = await send(db, "/payments/request", "POST", {
      plan, payerName: "Customer", transferReference: "REF-" + suffix, paymentDate: "2026-12-30"
    }, customer.body.token);
    assert.equal(payment.status, 201);
    const approvedAt = Date.now();
    const approved = await send(db, "/admin/payments/" + payment.body.request.id + "/approve", "POST", {}, admin.body.token);
    assert.equal(approved.status, 200);
    const subscription = db.subscriptions.get(db.sessions.get(customer.body.token).user_id);
    assert.ok(subscription.premium_until_ms >= approvedAt + days * 86400000);
    assert.ok(subscription.premium_until_ms <= Date.now() + days * 86400000);
  }
});

test("rejecting a payment request does not activate Premium", async () => {
  const db = new FakeD1();
  const admin = await send(db, "/setup", "POST", { username: "adminuser", password: "correct-horse-battery" });
  const adminId = db.sessions.get(admin.body.token).user_id;
  Object.assign(db.users.get(adminId), { email: "gayan75000@gmail.com", email_verified_at_ms: Date.now() });
  const customer = await send(db, "/register", "POST", { username: "customer2", password: "correct-horse-battery" });
  const payment = await send(db, "/payments/request", "POST", {
    plan: "monthly", payerName: "Customer Two", transferReference: "BANK-REF-4001", paymentDate: "2026-12-29"
  }, customer.body.token);
  const rejected = await send(db, "/admin/payments/" + payment.body.request.id + "/reject", "POST", { note: "Not found in bank statement" }, admin.body.token);
  assert.equal(rejected.status, 200);
  const subscription = await send(db, "/subscription", "GET", undefined, customer.body.token);
  assert.equal(subscription.body.subscription.plan, "free");
});


test("all registered accounts receive the same fixed monthly price", async () => {
  const db = new FakeD1();
  for (let i = 0; i < 99; i++) {
    const id = "seed-user-" + i;
    db.users.set(id, { id, username: "seed" + i, password_hash: "unused" });
  }
  const hundredth = await send(db, "/register", "POST", { username: "customer100", password: "correct-horse-battery" });
  const hundredthPayment = await send(db, "/payments/request", "POST", {
    plan: "monthly", payerName: "Customer 100", transferReference: "BANK-100", paymentDate: "2026-12-30"
  }, hundredth.body.token);
  assert.equal(hundredthPayment.body.request.amountLkr, 1000);

  const hundredFirst = await send(db, "/register", "POST", { username: "customer101", password: "correct-horse-battery" });
  const regularPayment = await send(db, "/payments/request", "POST", {
    plan: "monthly", payerName: "Customer 101", transferReference: "BANK-101", paymentDate: "2026-12-30"
  }, hundredFirst.body.token);
  assert.equal(regularPayment.body.request.amountLkr, 1000);
});


test("new accounts receive unique Premium codes and only verified owner emails can open admin panel", async () => {
  const db = new FakeD1();
  const owner = await send(db, "/register", "POST", { username: "owneradmin", password: "correct-horse-battery" });
  const ownerId = db.sessions.get(owner.body.token).user_id;
  const customer = await send(db, "/register", "POST", { username: "newcustomer", password: "correct-horse-battery" });
  const ownerCode = db.users.get(ownerId).premium_code;
  const customerCode = db.users.get(db.sessions.get(customer.body.token).user_id).premium_code;
  assert.match(ownerCode, /^BFP-[A-F0-9]{16}$/);
  assert.match(customerCode, /^BFP-[A-F0-9]{16}$/);
  assert.notEqual(ownerCode, customerCode);

  const unverified = await send(db, "/admin/users", "GET", undefined, owner.body.token);
  assert.equal(unverified.status, 403);
  Object.assign(db.users.get(ownerId), { email: "gayan75000@gmail.com", email_verified_at_ms: Date.now() });
  const admin = await send(db, "/admin/users", "GET", undefined, owner.body.token);
  assert.equal(admin.status, 200);
  assert.equal(admin.body.users.length, 2);
  assert.ok(admin.body.users.every(user => user.premium_code));
  const otherEmail = await send(db, "/register", "POST", { username: "notowner", password: "correct-horse-battery" });
  const otherId = db.sessions.get(otherEmail.body.token).user_id;
  Object.assign(db.users.get(otherId), { email: "someone@example.com", email_verified_at_ms: Date.now() });
  const denied = await send(db, "/admin/overview", "GET", undefined, otherEmail.body.token);
  assert.equal(denied.status, 403);
});


test("the retired secondary owner email cannot request or use Owner Admin access", async () => {
  const db = new FakeD1();
  const account = await send(db, "/register", "POST", { username: "retiredowner", password: "correct-horse-battery" });
  const userId = db.sessions.get(account.body.token).user_id;
  Object.assign(db.users.get(userId), { email: "gayan86000@gmail.com", email_verified_at_ms: Date.now() });

  const panel = await send(db, "/admin/users", "GET", undefined, account.body.token);
  assert.equal(panel.status, 403);
  const verification = await send(db, "/account/email/request", "POST", { email: "gayan86000@gmail.com" }, account.body.token);
  assert.equal(verification.status, 403);
});

test("verified owners can activate and deactivate a customer's Premium plan", async () => {
  const db = new FakeD1();
  const owner = await send(db, "/setup", "POST", { username: "ownercontrol", password: "correct-horse-battery" });
  const ownerId = db.sessions.get(owner.body.token).user_id;
  Object.assign(db.users.get(ownerId), { email: "gayan75000@gmail.com", email_verified_at_ms: Date.now() });
  const customer = await send(db, "/register", "POST", { username: "managedcustomer", password: "correct-horse-battery" });
  const customerId = db.sessions.get(customer.body.token).user_id;

  const activate = await send(db, "/admin/users/" + customerId + "/premium/activate", "POST", {}, owner.body.token);
  assert.equal(activate.status, 200);
  const active = await send(db, "/subscription", "GET", undefined, customer.body.token);
  assert.equal(active.body.subscription.plan, "premium");
  assert.equal(active.body.subscription.status, "active");

  const deactivate = await send(db, "/admin/users/" + customerId + "/premium/deactivate", "POST", {}, owner.body.token);
  assert.equal(deactivate.status, 200);
  const free = await send(db, "/subscription", "GET", undefined, customer.body.token);
  assert.equal(free.body.subscription.plan, "free");
  assert.equal(free.body.subscription.status, "free");
});

test("Owner Admin can view business profiles without customer records", async () => {
  const db = new FakeD1();
  const ownerId = "00000000-0000-0000-0000-000000000001";
  const customerId = "00000000-0000-0000-0000-000000000002";
  db.users.set(ownerId, { id: ownerId, username: "owner", email: "gayan75000@gmail.com", email_verified_at_ms: Date.now() });
  db.users.set(customerId, { id: customerId, username: "customer", email: "customer@example.com", email_verified_at_ms: null });
  db.sessions.set("owner-token", { user_id: ownerId });
  db.sessions.set("customer-token", { user_id: customerId });
  db.data.set(customerId, { data_json: JSON.stringify({ androidAppBackup: {
    businessProfiles: [{ id: 1, businessName: "BizFlow Test Business", currencyCode: "LKR" }],
    customers: [{ name: "PRIVATE CUSTOMER MUST NOT LEAK" }]
  } }) });
  const result = await send(db, "/admin/businesses", "GET", undefined, "owner-token");
  assert.equal(result.status, 200);
  assert.equal(result.body.businesses.length, 2);
  const row = result.body.businesses.find(item => item.owner_user_id === customerId);
  assert.equal(row.businesses[0].businessName, "BizFlow Test Business");
  assert.equal(JSON.stringify(result.body).includes("PRIVATE CUSTOMER"), false);
  const denied = await send(db, "/admin/businesses", "GET", undefined, "customer-token");
  assert.equal(denied.status, 403);
});

test("Owner Admin can reset an expired trial and the action appears in audit history", async () => {
  const db = new FakeD1();
  const ownerId = "00000000-0000-0000-0000-000000000001";
  const customerId = "00000000-0000-0000-0000-000000000002";
  db.users.set(ownerId, { id: ownerId, username: "owner", email: "gayan75000@gmail.com", email_verified_at_ms: Date.now() });
  db.users.set(customerId, { id: customerId, username: "customer", email: "customer@example.com", email_verified_at_ms: null });
  db.sessions.set("owner-token", { user_id: ownerId });
  db.sessions.set("customer-token", { user_id: customerId });
  db.subscriptions.set(customerId, { plan: "free", status: "expired", trial_used: 1, trial_started_at_ms: 100, trial_ends_at_ms: 200, premium_until_ms: null, updated_at_ms: 200 });
  const result = await send(db, "/admin/users/" + customerId + "/trial/reset", "POST", {}, "owner-token");
  assert.equal(result.status, 200);
  assert.equal(result.body.trialAvailable, true);
  assert.equal(db.subscriptions.get(customerId).trial_used, 0);
  assert.equal(db.audit[0].action, "trial_eligibility_reset");
  const audit = await send(db, "/admin/audit", "GET", undefined, "owner-token");
  assert.equal(audit.status, 200);
  assert.equal(audit.body.events.length, 1);
  const denied = await send(db, "/admin/audit", "GET", undefined, "customer-token");
  assert.equal(denied.status, 403);
});
