import test from "node:test";
import assert from "node:assert/strict";
import worker from "./staging-worker.js";

class PaymentD1 {
  constructor() {
    this.sessions = new Map([
      ["customer-token", { user_id: "customer-1" }],
      ["other-token", { user_id: "customer-2" }],
      ["admin-token", { user_id: "admin-1" }]
    ]);
    this.payments = new Map();
    this.subscriptions = new Map();
    this.audit = [];
    this.users = new Map([
      ["customer-1", { id: "customer-1", email: "customer@example.com", email_verified_at_ms: null }],
      ["customer-2", { id: "customer-2", email: "other@example.com", email_verified_at_ms: null }],
      ["admin-1", { id: "admin-1", email: "gayan86000@gmail.com", email_verified_at_ms: Date.now() }]
    ]);
  }

  prepare(sql) {
    const db = this;
    let args = [];
    const statement = {
      bind(...values) { args = values; return statement; },
      async first() {
        if (sql.startsWith("SELECT user_id FROM sessions")) return db.sessions.get(args[0]) || null;
        if (sql.startsWith("SELECT email,email_verified_at_ms FROM app_users WHERE id=?")) { const user = db.users.get(args[0]); return user ? { email: user.email, email_verified_at_ms: user.email_verified_at_ms } : null; }
        if (sql.startsWith("SELECT COUNT(*) AS n FROM app_users WHERE rowid <=")) {
          return { n: args[0] === "customer-1" ? 1 : args[0] === "customer-2" ? 2 : 3 };
        }
        if (sql.startsWith("SELECT user_id,billing_period,amount_lkr,status FROM payment_requests")) {
          const row = db.payments.get(args[0]);
          return row ? { user_id: row.user_id, billing_period: row.billing_period, amount_lkr: row.amount_lkr, status: row.status } : null;
        }
        if (sql.startsWith("SELECT status FROM payment_requests")) {
          const row = db.payments.get(args[0]);
          return row ? { status: row.status } : null;
        }
        throw new Error("Unexpected SQL first: " + sql);
      },
      async all() {
        if (sql.includes("FROM payment_requests WHERE user_id=?")) {
          return { results: [...db.payments.values()].filter(row => row.user_id === args[0]) };
        }
        if (sql.includes("FROM payment_requests ORDER BY")) return { results: [...db.payments.values()] };
        throw new Error("Unexpected SQL all: " + sql);
      },
      async run() {
        if (sql.startsWith("INSERT INTO payment_requests")) {
          const [id, user_id, billing_period, amount_lkr, payer_name, transfer_reference, payment_date, created_at_ms, updated_at_ms] = args;
          if ([...db.payments.values()].some(row => row.user_id === user_id && row.transfer_reference === transfer_reference)) {
            throw new Error("UNIQUE constraint failed");
          }
          db.payments.set(id, { id, user_id, plan: "premium", billing_period, amount_lkr, currency: "LKR", payer_name, transfer_reference, payment_date, status: "pending", created_at_ms, updated_at_ms });
          return { success: true, meta: { changes: 1 } };
        }
        if (sql.startsWith("UPDATE payment_requests SET status='approved'")) {
          const [reviewer_user_id, decision_note, updated_at_ms, id] = args;
          const row = db.payments.get(id);
          if (row?.status === "pending") Object.assign(row, { status: "approved", reviewer_user_id, decision_note, updated_at_ms });
          return { success: true, meta: { changes: row?.status === "approved" ? 1 : 0 } };
        }
        if (sql.startsWith("INSERT OR IGNORE INTO app_subscriptions")) {
          const [updated_at_ms, id] = args;
          const payment = db.payments.get(id);
          if (payment?.status === "approved" && !db.subscriptions.has(payment.user_id)) {
            db.subscriptions.set(payment.user_id, { plan: "premium", status: "active", trial_used: 1, updated_at_ms });
          }
          return { success: true };
        }
        if (sql.startsWith("UPDATE app_subscriptions")) {
          const [updated_at_ms, id] = args;
          const payment = db.payments.get(id);
          if (payment?.status === "approved") db.subscriptions.set(payment.user_id, { plan: "premium", status: "active", trial_used: 1, updated_at_ms });
          return { success: true };
        }
        if (sql.startsWith("INSERT INTO admin_action_audit")) {
          const paymentId = args[4];
          const payment = db.payments.get(paymentId);
          const action = sql.includes("'payment_approved'") ? "payment_approved" : "payment_rejected";
          if (payment && payment.status === (action === "payment_approved" ? "approved" : "rejected")) {
            db.audit.push({ id: args[0], actor_user_id: args[1], action, target_user_id: payment.user_id, target_payment_id: paymentId, details_json: args[2], created_at_ms: args[3] });
          }
          return { success: true };
        }
        if (sql.startsWith("UPDATE payment_requests SET status='rejected'")) {
          const [reviewer_user_id, decision_note, updated_at_ms, id] = args;
          const row = db.payments.get(id);
          if (row?.status !== "pending") return { success: true, meta: { changes: 0 } };
          Object.assign(row, { status: "rejected", reviewer_user_id, decision_note, updated_at_ms });
          return { success: true, meta: { changes: 1 } };
        }
        throw new Error("Unexpected SQL run: " + sql);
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

async function send(db, path, method = "GET", body, token, adminIds = "") {
  const headers = new Headers();
  if (body !== undefined) headers.set("Content-Type", "application/json");
  if (token) headers.set("Authorization", "Bearer " + token);
  const request = new Request("https://staging.test" + path, {
    method, headers, body: body === undefined ? undefined : JSON.stringify(body)
  });
  const response = await worker.fetch(request, { DB: db, BIZFLOW_ADMIN_USER_IDS: adminIds });
  return { status: response.status, body: await response.json() };
}

test("payment request requires authentication and validates billing period", async () => {
  const db = new PaymentD1();
  assert.equal((await send(db, "/payments/request", "POST", { plan: "monthly" })).status, 401);
  assert.equal((await send(db, "/payments/request", "POST", { plan: "weekly" }, "customer-token")).status, 400);
});

test("all Premium bank-transfer periods use final server-defined prices", async () => {
  const db = new PaymentD1();
  const monthly = await send(db, "/payments/request", "POST", {
    plan: "monthly", payerName: "Test Customer", transferReference: "BANK-1234", paymentDate: "2026-12-29"
  }, "customer-token");
  assert.equal(monthly.status, 201);
  assert.equal(monthly.body.request.amountLkr, 1000);
  assert.equal(monthly.body.request.status, "pending");

  const annual = await send(db, "/payments/request", "POST", {
    plan: "annual", payerName: "Test Customer", transferReference: "BANK-5678", paymentDate: "2026-12-29"
  }, "customer-token");
  assert.equal(annual.status, 201);
  assert.equal(annual.body.request.amountLkr, 10000);

  const twoMonths = await send(db, "/payments/request", "POST", {
    plan: "two_months", payerName: "Test Customer", transferReference: "BANK-2M", paymentDate: "2026-12-29"
  }, "customer-token");
  assert.equal(twoMonths.status, 201);
  assert.equal(twoMonths.body.request.amountLkr, 2000);
  assert.equal(twoMonths.body.request.billingPeriod, "two_months");

  const threeMonths = await send(db, "/payments/request", "POST", {
    plan: "three_months", payerName: "Test Customer", transferReference: "BANK-3M", paymentDate: "2026-12-29"
  }, "customer-token");
  assert.equal(threeMonths.status, 201);
  assert.equal(threeMonths.body.request.amountLkr, 3000);
  assert.equal(threeMonths.body.request.billingPeriod, "three_months");

  const duplicate = await send(db, "/payments/request", "POST", {
    plan: "monthly", payerName: "Test Customer", transferReference: "BANK-1234", paymentDate: "2026-12-29"
  }, "customer-token");
  assert.equal(duplicate.status, 409);
});

test("only verified owner email can review; approval activates Premium server-side", async () => {
  const db = new PaymentD1();
  const submitted = await send(db, "/payments/request", "POST", {
    plan: "monthly", payerName: "Test Customer", transferReference: "BANK-9999", paymentDate: "2026-12-29"
  }, "customer-token");
  const id = submitted.body.request.id;

  assert.equal((await send(db, "/admin/payments", "GET", undefined, "customer-token", "admin-1")).status, 403);
  assert.equal((await send(db, "/admin/payments/" + id + "/approve", "POST", {}, "customer-token", "admin-1")).status, 403);
  assert.equal(db.subscriptions.has("customer-1"), false);

  const queue = await send(db, "/admin/payments", "GET", undefined, "admin-token", "admin-1");
  assert.equal(queue.status, 200);
  assert.equal(queue.body.requests.length, 1);

  const approved = await send(db, "/admin/payments/" + id + "/approve", "POST", { note: "Bank settlement checked" }, "admin-token", "admin-1");
  assert.equal(approved.status, 200);
  assert.deepEqual(db.subscriptions.get("customer-1").status, "active");
  assert.equal((await send(db, "/admin/payments/" + id + "/approve", "POST", {}, "admin-token", "admin-1")).status, 409);
});

test("rejection does not activate Premium and customers see only their own requests", async () => {
  const db = new PaymentD1();
  const submitted = await send(db, "/payments/request", "POST", {
    plan: "annual", payerName: "Test Customer", transferReference: "BANK-ABCD", paymentDate: "2026-12-29"
  }, "customer-token");
  const id = submitted.body.request.id;
  const rejected = await send(db, "/admin/payments/" + id + "/reject", "POST", { note: "No matching bank credit" }, "admin-token", "admin-1");
  assert.equal(rejected.status, 200);
  assert.equal(db.subscriptions.has("customer-1"), false);
  const own = await send(db, "/payments/requests", "GET", undefined, "customer-token");
  assert.equal(own.body.requests.length, 1);
  const other = await send(db, "/payments/requests", "GET", undefined, "other-token");
  assert.equal(other.body.requests.length, 0);
});
