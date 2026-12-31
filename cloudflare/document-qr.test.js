import test from "node:test";
import assert from "node:assert/strict";
import {
  issueDocumentVerification,
  revokeDocumentVerification,
  validateDocumentQrPayload,
  verifyDocumentVerification
} from "./staging-worker.js";

class QrFakeD1 {
  constructor() {
    this.records = new Map();
    this.rateLimits = new Map();
  }
  async batch(statements) {
    const results = [];
    for (const statement of statements) results.push(await statement.run());
    return results;
  }
  prepare(sql) {
    const db = this;
    return {
      bind(...args) {
        return {
          async run() {
            if (sql.startsWith("UPDATE document_qr_verifications SET revoked_at_ms=?")) {
              const [revokedAt, owner, business, type, documentId] = args;
              let changes = 0;
              for (const row of db.records.values()) {
                if (row.owner_user_id === owner && row.business_id === business &&
                    row.document_type === type && row.document_id === documentId &&
                    row.revoked_at_ms == null) {
                  row.revoked_at_ms = revokedAt;
                  changes++;
                }
              }
              return { meta: { changes } };
            }
            if (sql.startsWith("INSERT INTO document_qr_verifications")) {
              const [token_hash, owner_user_id, business_id, document_type, document_id,
                document_number, issue_date, total_amount, currency_code, document_status,
                expires_at_ms, created_at_ms] = args;
              db.records.set(token_hash, {
                token_hash, owner_user_id, business_id, document_type, document_id,
                document_number, issue_date, total_amount, currency_code, document_status,
                expires_at_ms, revoked_at_ms: null, created_at_ms
              });
              return { meta: { changes: 1 } };
            }
            if (sql.startsWith("INSERT INTO document_qr_rate_limits")) {
              const [ip_hash, window_start_ms] = args;
              const key = ip_hash + ":" + window_start_ms;
              db.rateLimits.set(key, (db.rateLimits.get(key) || 0) + 1);
              return { meta: { changes: 1 } };
            }
            throw new Error("Unexpected QR SQL run: " + sql);
          },
          async first() {
            if (sql.startsWith("SELECT request_count FROM document_qr_rate_limits")) {
              const [ip_hash, window_start_ms] = args;
              return { request_count: db.rateLimits.get(ip_hash + ":" + window_start_ms) || 0 };
            }
            if (sql.startsWith("SELECT business_id,document_type")) {
              return [...db.records.values()].find(row => row.token_hash === args[0]) || null;
            }
            throw new Error("Unexpected QR SQL first: " + sql);
          }
        };
      }
    };
  }
}

const validDocument = {
  businessId: "12",
  documentType: "INVOICE",
  documentId: "inv-1001",
  documentNumber: "INV-1001",
  issueDate: "2026-12-31",
  totalAmount: 125000,
  currencyCode: "LKR",
  documentStatus: "ISSUED"
};

test("document QR input rejects drafts, invalid currencies, and malformed dates", () => {
  assert.ok(validateDocumentQrPayload(validDocument));
  assert.equal(validateDocumentQrPayload({ ...validDocument, documentStatus: "DRAFT" }), null);
  assert.equal(validateDocumentQrPayload({ ...validDocument, currencyCode: "EUR" }), null);
  assert.equal(validateDocumentQrPayload({ ...validDocument, issueDate: "2026-02-31" }), null);
  assert.equal(validateDocumentQrPayload({ ...validDocument, totalAmount: -1 }), null);
});

test("issue returns a high-entropy opaque URL and public verification exposes only minimal fields", async () => {
  const DB = new QrFakeD1();
  const issued = await issueDocumentVerification({ DB }, "owner-1", validDocument, "https://staging.example", 1000);
  assert.equal(issued.status, 201);
  const url = new URL(issued.body.verificationUrl);
  assert.equal(url.origin, "https://staging.example");
  const token = url.pathname.split("/").pop();
  assert.match(token, /^[a-f0-9]{64}$/);
  assert.equal(DB.records.size, 1);
  assert.equal([...DB.records.keys()][0], [...DB.records.values()][0].token_hash);
  assert.notEqual([...DB.records.keys()][0], token);
  const verified = await verifyDocumentVerification({ DB }, token, "192.0.2.1", 2000);
  assert.equal(verified.status, 200);
  assert.equal(verified.body.verified, true);
  assert.deepEqual(verified.body.document, {
    businessId: "12",
    documentType: "INVOICE",
    documentNumber: "INV-1001",
    issueDate: "2026-12-31",
    totalAmount: 125000,
    currencyCode: "LKR",
    documentStatus: "ISSUED"
  });
  assert.equal(JSON.stringify(verified.body).includes("owner_user_id"), false);
  assert.equal(JSON.stringify(verified.body).includes("token_hash"), false);
});

test("reissuing a document revokes its previous token", async () => {
  const DB = new QrFakeD1();
  const first = await issueDocumentVerification({ DB }, "owner-1", validDocument, "https://staging.example", 1000);
  const second = await issueDocumentVerification({ DB }, "owner-1", validDocument, "https://staging.example", 2000);
  const firstToken = new URL(first.body.verificationUrl).pathname.split("/").pop();
  const secondToken = new URL(second.body.verificationUrl).pathname.split("/").pop();
  assert.equal((await verifyDocumentVerification({ DB }, firstToken, "192.0.2.1", 3000)).status, 404);
  assert.equal((await verifyDocumentVerification({ DB }, secondToken, "192.0.2.1", 3000)).status, 200);
});

test("revocation is scoped to the authenticated owner and document", async () => {
  const DB = new QrFakeD1();
  const issued = await issueDocumentVerification({ DB }, "owner-1", validDocument, "https://staging.example", 1000);
  const wrongOwner = await revokeDocumentVerification({ DB }, "owner-2", validDocument, 2000);
  assert.equal(wrongOwner.body.revoked, false);
  const token = new URL(issued.body.verificationUrl).pathname.split("/").pop();
  assert.equal((await verifyDocumentVerification({ DB }, token, "192.0.2.1", 3000)).status, 200);
  const revoked = await revokeDocumentVerification({ DB }, "owner-1", validDocument, 4000);
  assert.equal(revoked.body.revoked, true);
  assert.equal((await verifyDocumentVerification({ DB }, token, "192.0.2.1", 5000)).status, 404);
});

test("expired tokens are rejected and verification requests are rate limited", async () => {
  const DB = new QrFakeD1();
  const issued = await issueDocumentVerification({ DB }, "owner-1", validDocument, "https://staging.example", 1000);
  const token = new URL(issued.body.verificationUrl).pathname.split("/").pop();
  assert.equal((await verifyDocumentVerification({ DB }, token, "192.0.2.2", issued.body.expiresAtMillis)).status, 404);
  let result;
  for (let i = 0; i < 31; i++) result = await verifyDocumentVerification({ DB }, token, "192.0.2.3", 60000);
  assert.equal(result.status, 429);
});
