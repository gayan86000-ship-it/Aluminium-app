import test from "node:test";
import assert from "node:assert/strict";
import { mock } from "node:test";
import worker from "./staging-worker.js";

class EmailTestD1 {
  constructor() {
    this.users = new Map();
    this.sessions = new Map([["test-token", { user_id: "user-1" }]]);
    this.data = new Map();
  }

  prepare(sql) {
    const db = this;
    return {
      bind(...args) {
        return {
          async first() {
            if (sql.startsWith("SELECT user_id FROM sessions")) return db.sessions.get(args[0]) || null;
            if (sql.includes("FROM app_users u LEFT JOIN app_data d")) {
              const user = db.users.get(args[0]);
              const data = db.data.get(args[0]);
              return user ? { ...user, data_json: data?.data_json || null } : null;
            }
            if (sql.startsWith("SELECT id FROM app_users WHERE lower(email)=?")) return null;
            if (sql.startsWith("SELECT email,email_verification_code_hash")) return db.users.get(args[0]) || null;
            return null;
          },
          async all() {
            if (sql.startsWith("SELECT u.id,u.email,u.email_verified_at_ms,u.last_email_backup_at_ms,d.data_json")) {
              return { results: [...db.users.values()].flatMap(user => {
                const data = db.data.get(user.id);
                return user.email && user.email_verified_at_ms && data
                  ? [{ ...user, data_json: data.data_json }] : [];
              }) };
            }
            return { results: [] };
          },
          async run() {
            if (sql.startsWith("UPDATE app_users SET last_email_backup_at_ms=?")) {
              const user = db.users.get(args[1]);
              if (user) user.last_email_backup_at_ms = args[0];
              return { success: true };
            }
            if (sql.startsWith("UPDATE app_users SET email=?,email_verified_at_ms=NULL")) {
              const [email, hash, expires, id] = args;
              Object.assign(db.users.get(id), {
                email, email_verified_at_ms: null, email_verification_code_hash: hash,
                email_verification_expires_at_ms: expires, email_verification_attempts: 0
              });
              return { success: true };
            }
            if (sql.startsWith("UPDATE app_users SET email_verified_at_ms=?")) {
              const [verifiedAt, id] = args;
              Object.assign(db.users.get(id), {
                email_verified_at_ms: verifiedAt, email_verification_code_hash: null,
                email_verification_expires_at_ms: null, email_verification_attempts: 0
              });
              return { success: true };
            }
            return { success: true };
          }
        };
      }
    };
  }
}

function setupDb({ verified = true, backup = true, lastSent = 0 } = {}) {
  const db = new EmailTestD1();
  db.users.set("user-1", {
    id: "user-1", email: verified ? "owner@example.com" : null,
    email_verified_at_ms: verified ? Date.now() : null,
    email_verification_code_hash: null, email_verification_expires_at_ms: null,
    email_verification_attempts: 0, last_email_backup_at_ms: lastSent
  });
  if (backup) db.data.set("user-1", { data_json: JSON.stringify({ androidAppBackup: { appIdentifier: "BizFlowERPBackup", records: [1, 2, 3] }, cloudMetadata: { source: "test" } }) });
  return db;
}

async function request(db, path, method = "POST", body = {}) {
  const response = await worker.fetch(new Request("https://staging.test" + path, {
    method,
    headers: { "Content-Type": "application/json", Authorization: "Bearer test-token" },
    body: method === "GET" ? undefined : JSON.stringify(body)
  }), db.env || { DB: db, RESEND_API_KEY: "test-key", BIZFLOW_EMAIL_FROM: "BizFlow Tests <test@example.com>" });
  return { status: response.status, body: await response.json() };
}

test("manual cloud backup emails a JSON attachment to the verified account email", async () => {
  const db = setupDb();
  let payload;
  const fetchMock = mock.method(globalThis, "fetch", async (_url, options) => {
    payload = JSON.parse(options.body);
    return new Response(JSON.stringify({ id: "email-1" }), { status: 200 });
  });
  try {
    const result = await request(db, "/backup");
    assert.equal(result.status, 200);
    assert.equal(result.body.ok, true);
    assert.deepEqual(payload.to, ["owner@example.com"]);
    assert.equal(payload.attachments[0].filename.startsWith("BizFlow_ERP_Backup_"), true);
    assert.deepEqual(JSON.parse(Buffer.from(payload.attachments[0].content, "base64").toString("utf8")), {
      appIdentifier: "BizFlowERPBackup", records: [1, 2, 3]
    });
    assert.ok(db.users.get("user-1").last_email_backup_at_ms > 0);
  } finally {
    mock.restoreAll();
  }
});

test("manual cloud backup rejects unverified email and missing cloud copy", async () => {
  const unverified = await request(setupDb({ verified: false }), "/backup");
  assert.equal(unverified.status, 403);
  const missing = await request(setupDb({ backup: false }), "/backup");
  assert.equal(missing.status, 404);
});

test("BizFlow email backup rejects an Alawala Aluminium backup payload", async () => {
  const db = setupDb();
  db.data.set("user-1", { data_json: JSON.stringify({
    androidAppBackup: { appIdentifier: "AlawalaAluminiumBackup", records: [1, 2, 3] }
  }) });
  const result = await request(db, "/backup");
  assert.equal(result.status, 404);
  assert.equal(result.body.ok, false);
});

test("manual cloud backup applies a 15-minute resend cooldown", async () => {
  const db = setupDb({ lastSent: Date.now() - 60_000 });
  const result = await request(db, "/backup");
  assert.equal(result.status, 429);
});

test("daily scheduler emails every verified account with a saved cloud copy", async () => {
  const db = setupDb();
  db.users.set("user-2", {
    id: "user-2", email: "second@example.com", email_verified_at_ms: Date.now(),
    last_email_backup_at_ms: 0
  });
  db.data.set("user-2", { data_json: JSON.stringify({ androidAppBackup: { appIdentifier: "BizFlowERPBackup", records: ["second"] } }) });
  db.users.set("user-3", {
    id: "user-3", email: "unverified@example.com", email_verified_at_ms: null,
    last_email_backup_at_ms: 0
  });
  let count = 0;
  const fetchMock = mock.method(globalThis, "fetch", async () => {
    count++;
    return new Response(JSON.stringify({ id: "scheduled-" + count }), { status: 200 });
  });
  try {
    let scheduledPromise;
    await worker.scheduled({ cron: "30 18 * * *" }, {
      DB: db, RESEND_API_KEY: "test-key", BIZFLOW_EMAIL_FROM: "BizFlow Tests <test@example.com>"
    }, { waitUntil: promise => { scheduledPromise = promise; } });
    await scheduledPromise;
    assert.equal(count, 2);
    assert.ok(db.users.get("user-1").last_email_backup_at_ms > 0);
    assert.ok(db.users.get("user-2").last_email_backup_at_ms > 0);
    assert.equal(db.users.get("user-3").last_email_backup_at_ms, 0);
  } finally {
    mock.restoreAll();
  }
});

test("email verification sends a code and rejects malformed addresses", async () => {
  const db = setupDb({ verified: false, backup: false });
  let sentPayload;
  const fetchMock = mock.method(globalThis, "fetch", async (_url, options) => {
    sentPayload = JSON.parse(options.body);
    return new Response(JSON.stringify({ id: "verify-1" }), { status: 200 });
  });
  try {
    const invalid = await request(db, "/account/email/request", "POST", { email: "not-an-email" });
    assert.equal(invalid.status, 400);
    const valid = await request(db, "/account/email/request", "POST", { email: "owner@example.com" });
    assert.equal(valid.status, 200);
    assert.deepEqual(sentPayload.to, ["owner@example.com"]);
    assert.match(sentPayload.text, /six|verification code|BizFlow ERP/i);
    assert.ok(db.users.get("user-1").email_verification_code_hash);
    const code = sentPayload.text.match(/[0-9]{6}/)?.[0];
    assert.ok(code);
    const verified = await request(db, "/account/email/verify", "POST", { code });
    assert.equal(verified.status, 200);
    assert.equal(verified.body.emailVerified, true);
    assert.ok(db.users.get("user-1").email_verified_at_ms);
  } finally {
    mock.restoreAll();
  }
});

test("manual cloud backup supports the native Cloudflare Email binding", async () => {
  const db = setupDb();
  let message;
  db.env = {
    DB: db,
    BIZFLOW_EMAIL_FROM: "BizFlow Tests <test@example.com>",
    EMAIL: {
      async send(value) {
        message = value;
        return { messageId: "cloudflare-email-1" };
      }
    }
  };
  const result = await request(db, "/backup");
  assert.equal(result.status, 200);
  assert.equal(message.to, "owner@example.com");
  assert.equal(message.attachments[0].type, "application/json");
  assert.equal(message.attachments[0].disposition, "attachment");
});
