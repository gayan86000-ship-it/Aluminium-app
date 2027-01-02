import test from "node:test";
import assert from "node:assert/strict";
import worker from "./bizflow-production-worker.js";

const OWNER_ID = "00000000-0000-0000-0000-000000000001";
const CUSTOMER_ID = "00000000-0000-0000-0000-000000000002";

class AdminD1 {
  constructor() {
    this.users = new Map([
      [OWNER_ID, { id: OWNER_ID, username: "owner", email: "gayan86000@gmail.com", email_verified_at_ms: 100 }],
      [CUSTOMER_ID, { id: CUSTOMER_ID, username: "customer", email: "customer@example.com", email_verified_at_ms: null }]
    ]);
    this.sessions = new Map([
      ["owner-token", { user_id: OWNER_ID }],
      ["customer-token", { user_id: CUSTOMER_ID }]
    ]);
    this.subscriptions = new Map([
      [CUSTOMER_ID, { user_id: CUSTOMER_ID, plan: "premium", status: "expired", trial_used: 1, trial_started_at_ms: 100, trial_ends_at_ms: 200, updated_at_ms: 200 }]
    ]);
    this.audit = [];
    this.payments = new Map();
    this.cloudData = new Map();
    this.accountData = JSON.stringify({
      androidAppBackup: {
        appIdentifier: "BizFlowERPBackup",
        businessProfiles: [
          { id: 1, businessName: "Northwind Works", phone: "+94112223344", email: "northwind@example.com", currencyCode: "LKR" },
          { id: 2, businessName: "Northwind India", phone: "+919900001111", email: "india@example.com", currencyCode: "INR" }
        ],
        customers: [{ name: "PRIVATE CUSTOMER DATA MUST NOT LEAK" }]
      }
    });
  }
  prepare(sql) {
    const db = this;
    let args = [];
    const statement = {
      bind(...values) { args = values; return statement; },
      async first() {
        if (sql.startsWith("SELECT user_id FROM sessions")) return db.sessions.get(args[0]) || null;
        if (sql.startsWith("SELECT data_json,updated_at FROM app_data")) return db.cloudData.get(args[0]) || null;
        if (sql.startsWith("SELECT id,username,password_hash FROM app_users WHERE lower(username)=lower(?) OR lower(email)=lower(?)")) {
          return [...db.users.values()].find(user => user.username.toLowerCase() === String(args[0]).toLowerCase() || String(user.email || "").toLowerCase() === String(args[1]).toLowerCase()) || null;
        }
        if (sql.startsWith("SELECT email,email_verified_at_ms FROM app_users")) return db.users.get(args[0]) || null;
        if (sql.startsWith("SELECT id,premium_code FROM app_users WHERE id=?")) return db.users.get(args[0]) || null;
        if (sql.startsWith("SELECT id FROM app_users WHERE id=?")) return db.users.get(args[0]) || null;
        if (sql.startsWith("SELECT id FROM app_users WHERE premium_code=?")) return [...db.users.values()].find(user => user.premium_code === args[0]) || null;
        if (sql.startsWith("SELECT plan,status,trial_started_at_ms,trial_ends_at_ms,trial_used,premium_until_ms FROM app_subscriptions")) return db.subscriptions.get(args[0]) || null;
        throw new Error("Unexpected first SQL: " + sql);
      },
      async all() {
        if (sql.startsWith("SELECT u.id AS owner_user_id,u.username AS owner_username,d.data_json")) {
          return { results: [...db.users.values()].map(user => ({ owner_user_id: user.id, owner_username: user.username, data_json: user.id === CUSTOMER_ID ? db.accountData : null })) };
        }
        if (sql.startsWith("SELECT a.id,a.action,a.target_user_id")) return { results: db.audit.slice().reverse() };
        throw new Error("Unexpected all SQL: " + sql);
      },
      async run() {
        if (sql.startsWith("INSERT INTO app_data")) {
          const [id, userId, dataJson] = args;
          db.cloudData.set(userId, { id, data_json: dataJson, updated_at: new Date().toISOString() });
          return { success: true, meta: { changes: 1 } };
        }
        if (sql.startsWith("INSERT INTO payment_requests")) {
          const [id, userId, billingPeriod, amountLkr, payerName, transferReference, paymentDate, createdAt, updatedAt] = args;
          if ([...db.payments.values()].some(row => row.user_id === userId && row.transfer_reference === transferReference)) {
            throw new Error("UNIQUE constraint failed");
          }
          db.payments.set(id, { id, user_id: userId, billing_period: billingPeriod, amount_lkr: amountLkr, payer_name: payerName, transfer_reference: transferReference, payment_date: paymentDate, status: "pending", created_at_ms: createdAt, updated_at_ms: updatedAt });
          return { success: true, meta: { changes: 1 } };
        }
        if (sql.startsWith("INSERT INTO sessions")) {
          const [token, userId] = args;
          db.sessions.set(token, { user_id: userId });
          return { success: true, meta: { changes: 1 } };
        }
        if (sql.startsWith("INSERT OR IGNORE INTO app_subscriptions")) {
          const [userId, updatedAt] = args;
          if (!db.subscriptions.has(userId)) db.subscriptions.set(userId, { user_id: userId, plan: "free", status: "free", trial_used: 0, trial_started_at_ms: null, trial_ends_at_ms: null, updated_at_ms: updatedAt });
          return { success: true, meta: { changes: 1 } };
        }
        if (sql.startsWith("UPDATE app_subscriptions SET plan='free',status='free',trial_used=0")) {
          const [updatedAt, userId] = args;
          const row = db.subscriptions.get(userId);
          if (row) Object.assign(row, { plan: "free", status: "free", trial_used: 0, trial_started_at_ms: null, trial_ends_at_ms: null, updated_at_ms: updatedAt });
          return { success: true, meta: { changes: row ? 1 : 0 } };
        }
        if (sql.startsWith("UPDATE app_users SET premium_code=?")) {
          const [code, userId] = args;
          const row = db.users.get(userId);
          if (row) row.premium_code = code;
          return { success: true, meta: { changes: row ? 1 : 0 } };
        }
        if (sql.startsWith("INSERT INTO admin_action_audit")) {
          const [id, actor, action, targetUser, targetPayment, details, created] = args;
          db.audit.push({ id, actor_user_id: actor, action, target_user_id: targetUser, target_payment_id: targetPayment, details_json: details, created_at_ms: created });
          return { success: true, meta: { changes: 1 } };
        }
        throw new Error("Unexpected run SQL: " + sql);
      }
    };
    return statement;
  }
  async batch(statements) {
    const results = [];
    for (const statement of statements) results.push(await statement.run());
    return results;
  }
}

test("Owner Admin can log in using the linked email address", async () => {
  db = new AdminD1();
  const salt = crypto.getRandomValues(new Uint8Array(16));
  const key = await crypto.subtle.importKey("raw", new TextEncoder().encode("correct-horse-battery"), "PBKDF2", false, ["deriveBits"]);
  const bits = await crypto.subtle.deriveBits({ name: "PBKDF2", salt, iterations: 100000, hash: "SHA-256" }, key, 256);
  const hex = bytes => Array.from(bytes).map(value => value.toString(16).padStart(2, "0")).join("");
  db.users.get(OWNER_ID).password_hash = hex(salt) + ":" + hex(new Uint8Array(bits));
  const response = await call("/login", { method: "POST", token: undefined, body: { username: "gayan86000@gmail.com", password: "correct-horse-battery" } });
  assert.equal(response.status, 200);
  const payload = await response.json();
  assert.equal(payload.username, "owner");
  assert.ok(payload.token);
});

let db;
async function call(path, { method = "GET", token = "owner-token", body } = {}) {
  const request = new Request("https://bizflow.example" + path, {
    method,
    headers: { Authorization: "Bearer " + token, "Content-Type": "application/json" },
    body: body === undefined ? undefined : JSON.stringify(body)
  });
  return worker.fetch(request, { DB: db });
}


test("BizFlow production cloud sync rejects Alawala backups before saving", async () => {
  db = new AdminD1();
  const rejected = await call("/data", {
    method: "PUT",
    token: "customer-token",
    body: { data: { androidAppBackup: { appIdentifier: "AlawalaAluminiumBackup", businessProfiles: [] } } }
  });
  assert.equal(rejected.status, 400);
  assert.equal(db.cloudData.has(CUSTOMER_ID), false);

  const accepted = await call("/data", {
    method: "PUT",
    token: "customer-token",
    body: { data: { androidAppBackup: { appIdentifier: "BizFlowERPBackup", businessProfiles: [] } } }
  });
  assert.equal(accepted.status, 200);
  assert.equal(JSON.parse(db.cloudData.get(CUSTOMER_ID).data_json).androidAppBackup.appIdentifier, "BizFlowERPBackup");

  const directRejected = await call("/data", {
    method: "PUT",
    token: "customer-token",
    body: { data: { appIdentifier: "AlawalaAluminiumBackup", businessProfiles: [] } }
  });
  assert.equal(directRejected.status, 400);
});

test("BizFlow production payment requests use all final approved prices", async () => {
  db = new AdminD1();
  const monthly = await call("/payments/request", {
    method: "POST",
    token: "customer-token",
    body: {
      plan: "monthly",
      amountLkr: 1,
      payerName: "Production Test",
      transferReference: "PROD-MONTH-1000",
      paymentDate: "2027-01-01"
    }
  });
  assert.equal(monthly.status, 201);
  const monthlyBody = await monthly.json();
  assert.equal(monthlyBody.request.amountLkr, 1000);

  const annual = await call("/payments/request", {
    method: "POST",
    token: "customer-token",
    body: {
      plan: "annual",
      payerName: "Production Test",
      transferReference: "PROD-ANNUAL-10000",
      paymentDate: "2027-01-01"
    }
  });
  assert.equal(annual.status, 201);
  const annualBody = await annual.json();
  assert.equal(annualBody.request.amountLkr, 10000);

  for (const [plan, amountLkr] of [["two_months", 2000], ["three_months", 3000]]) {
    const response = await call("/payments/request", {
      method: "POST", token: "customer-token",
      body: { plan, payerName: "Production Test", transferReference: "PROD-" + plan, paymentDate: "2027-01-01" }
    });
    assert.equal(response.status, 201);
    const payload = await response.json();
    assert.equal(payload.request.amountLkr, amountLkr);
    assert.equal(payload.request.billingPeriod, plan);
  }
});

test("Owner Admin business listing exposes only business profile fields", async () => {
  db = new AdminD1();
  const response = await call("/admin/businesses");
  assert.equal(response.status, 200);
  const payload = await response.json();
  assert.equal(payload.businesses.length, 2);
  const customer = payload.businesses.find(row => row.owner_user_id === CUSTOMER_ID);
  assert.equal(customer.businesses.length, 2);
  assert.equal(customer.businesses[0].businessName, "Northwind Works");
  assert.equal(customer.businesses[1].currencyCode, "INR");
  assert.equal(JSON.stringify(payload).includes("PRIVATE CUSTOMER DATA"), false);
});

test("BizFlow production admin listing ignores Alawala backup payloads", async () => {
  db = new AdminD1();
  const wrapper = JSON.parse(db.accountData);
  wrapper.androidAppBackup.appIdentifier = "AlawalaAluminiumBackup";
  db.accountData = JSON.stringify(wrapper);
  const response = await call("/admin/businesses");
  assert.equal(response.status, 200);
  const payload = await response.json();
  const customer = payload.businesses.find(row => row.owner_user_id === CUSTOMER_ID);
  assert.equal(customer.businesses.length, 0);
});

test("non-owner cannot read Owner Admin businesses or audit history", async () => {
  db = new AdminD1();
  assert.equal((await call("/admin/businesses", { token: "customer-token" })).status, 403);
  assert.equal((await call("/admin/audit", { token: "customer-token" })).status, 403);
});

test("Owner Admin can reset an expired account trial and the action is audited", async () => {
  db = new AdminD1();
  const response = await call("/admin/users/" + CUSTOMER_ID + "/trial/reset", { method: "POST", body: {} });
  assert.equal(response.status, 200);
  const payload = await response.json();
  assert.equal(payload.trialAvailable, true);
  const subscription = db.subscriptions.get(CUSTOMER_ID);
  assert.equal(subscription.trial_used, 0);
  assert.equal(subscription.status, "free");
  assert.equal(subscription.trial_started_at_ms, null);
  assert.equal(db.audit.length, 1);
  assert.equal(db.audit[0].action, "trial_eligibility_reset");
  const auditResponse = await call("/admin/audit");
  assert.equal((await auditResponse.json()).events.length, 1);
});

test("Owner Admin cannot reset trial for an unknown account", async () => {
  db = new AdminD1();
  const response = await call("/admin/users/00000000-0000-0000-0000-000000000099/trial/reset", { method: "POST", body: {} });
  assert.equal(response.status, 404);
});

test("Owner Admin can regenerate a customer's Premium code and the change is audited", async () => {
  db = new AdminD1();
  db.users.get(CUSTOMER_ID).premium_code = "BFP-OLD";
  const response = await call("/admin/users/" + CUSTOMER_ID + "/premium-code/regenerate", { method: "POST", body: {} });
  assert.equal(response.status, 200);
  const payload = await response.json();
  assert.match(payload.premiumCode, /^BFP-[A-F0-9]{16}$/);
  assert.equal(db.users.get(CUSTOMER_ID).premium_code, payload.premiumCode);
  assert.equal(db.audit.at(-1).action, "premium_code_regenerated");
});

test("Non-owner cannot regenerate Premium codes", async () => {
  db = new AdminD1();
  const response = await call("/admin/users/" + CUSTOMER_ID + "/premium-code/regenerate", { method: "POST", token: "customer-token", body: {} });
  assert.equal(response.status, 403);
});


test("BizFlow production subscription expires paid Premium using server time", async () => {
  db = new AdminD1();
  db.subscriptions.set(CUSTOMER_ID, {
    user_id: CUSTOMER_ID,
    plan: "premium",
    status: "active",
    trial_used: 1,
    trial_started_at_ms: null,
    trial_ends_at_ms: null,
    premium_until_ms: Date.now() - 1,
    updated_at_ms: Date.now()
  });
  const expired = await call("/subscription", { token: "customer-token" });
  assert.equal(expired.status, 200);
  const expiredBody = await expired.json();
  assert.equal(expiredBody.subscription.plan, "free");
  assert.equal(expiredBody.subscription.status, "expired");
  assert.equal(expiredBody.subscription.premiumUntilMillis, db.subscriptions.get(CUSTOMER_ID).premium_until_ms);

  db.subscriptions.get(CUSTOMER_ID).premium_until_ms = Date.now() + 60_000;
  const active = await call("/subscription", { token: "customer-token" });
  assert.equal(active.status, 200);
  const activeBody = await active.json();
  assert.equal(activeBody.subscription.plan, "premium");
  assert.equal(activeBody.subscription.status, "active");
});
