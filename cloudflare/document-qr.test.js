import test from "node:test";
import assert from "node:assert/strict";
import worker, {
  issueDocumentVerification,
  revokeDocumentVerification,
  validateDocumentQrPayload,
  verifyDocumentVerification
} from "./staging-worker.js";

const validDocument = {
  businessId: "12",
  documentType: "INVOICE",
  documentId: "1001",
  documentNumber: "INV-1001",
  issueDate: "2026-12-31",
  totalAmount: 125000,
  currencyCode: "LKR",
  documentStatus: "ISSUED"
};
const backupFor = (document = {}) => ({
  appIdentifier: "BizFlowERPBackup",
  businessProfiles: [{ id: 12, businessName: "Test Business", currencyCode: "LKR" }],
  invoices: [{
    id: 1001, businessId: 12, invoiceNumber: "INV-1001",
    invoiceDateMillis: Date.parse("2026-12-30T18:30:00.000Z"),
    subtotal: 125000, discount: 0, paymentStatus: "UNPAID", ...document
  }],
  quotations: [{
    id: 2001, businessId: 12, quotationNumber: "QUO-2001",
    quotationDateMillis: Date.parse("2026-12-30T18:30:00.000Z"),
    grandTotal: 99000
  }],
  purchaseOrders: [{
    id: 3001, businessId: 12, orderNumber: "PO-3001",
    orderDateMillis: Date.parse("2026-12-30T18:30:00.000Z"),
    totalAmount: 75000, currencyCode: "LKR", status: "APPROVED"
  }]
});

class QrFakeD1 {
  constructor() {
    this.records = new Map();
    this.rateLimits = new Map();
    this.accounts = new Map([["owner-1", JSON.stringify({ androidAppBackup: backupFor() })]]);
  }
  async batch(statements) {
    const results = [];
    for (const statement of statements) results.push(await statement.run());
    return results;
  }
  prepare(sql) {
    const db = this;
    return {
      async first() {
        if (sql.startsWith("SELECT 1 AS ok")) return { ok: 1 };
        throw new Error("Unexpected unbound QR SQL first: " + sql);
      },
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
              const [token_hash, owner_user_id, business_id, business_name, document_type, document_id,
                document_number, issue_date, total_amount, currency_code, document_status,
                expires_at_ms, created_at_ms] = args;
              db.records.set(token_hash, {
                token_hash, owner_user_id, business_id, business_name, document_type, document_id,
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
            if (sql.startsWith("SELECT 1 AS ok")) return { ok: 1 };
            if (sql.startsWith("SELECT user_id FROM sessions")) {
              return args[0] === "session-token" ? { user_id: "owner-1" } : null;
            }
            if (sql.startsWith("SELECT data_json FROM app_data")) {
              const data_json = db.accounts.get(args[0]);
              return data_json ? { data_json } : null;
            }
            if (sql.startsWith("SELECT request_count FROM document_qr_rate_limits")) {
              const [ip_hash, window_start_ms] = args;
              return { request_count: db.rateLimits.get(ip_hash + ":" + window_start_ms) || 0 };
            }
            if (sql.startsWith("SELECT business_id,business_name,document_type")) {
              return [...db.records.values()].find(row => row.token_hash === args[0]) || null;
            }
            throw new Error("Unexpected QR SQL first: " + sql);
          }
        };
      }
    };
  }
}

test("document QR input rejects drafts, invalid currencies, malformed dates and negative totals", () => {
  assert.ok(validateDocumentQrPayload(validDocument));
  assert.equal(validateDocumentQrPayload({ ...validDocument, documentStatus: "DRAFT" }), null);
  assert.equal(validateDocumentQrPayload({ ...validDocument, currencyCode: "EUR" }), null);
  assert.equal(validateDocumentQrPayload({ ...validDocument, issueDate: "2026-02-31" }), null);
  assert.equal(validateDocumentQrPayload({ ...validDocument, totalAmount: -1 }), null);
});

test("issue accepts only exact documents stored in the authenticated user's BizFlow cloud backup", async () => {
  const DB = new QrFakeD1();
  const issued = await issueDocumentVerification({ DB }, "owner-1", validDocument, "https://staging.example", 1000);
  assert.equal(issued.status, 201);
  const forged = await issueDocumentVerification({ DB }, "owner-2", validDocument, "https://staging.example", 1000);
  assert.equal(forged.status, 409);
  const tampered = await issueDocumentVerification({ DB }, "owner-1", { ...validDocument, totalAmount: 1 }, "https://staging.example", 1000);
  assert.equal(tampered.status, 409);
  const wrongBusiness = await issueDocumentVerification({ DB }, "owner-1", { ...validDocument, businessId: "99" }, "https://staging.example", 1000);
  assert.equal(wrongBusiness.status, 404);
});

test("BizFlow document QR rejects Alawala Aluminium backup payloads", async () => {
  const DB = new QrFakeD1();
  const alawalaBackup = backupFor();
  alawalaBackup.appIdentifier = "AlawalaAluminiumBackup";
  DB.accounts.set("owner-1", JSON.stringify({ androidAppBackup: alawalaBackup }));
  const result = await issueDocumentVerification({ DB }, "owner-1", validDocument, "https://staging.example", 1000);
  assert.equal(result.status, 409);
  assert.equal(DB.records.size, 0);
});

test("quotation and purchase order verification values are derived from the saved records", async () => {
  const DB = new QrFakeD1();
  const quotation = await issueDocumentVerification({ DB }, "owner-1", {
    businessId: "12", documentType: "QUOTATION", documentId: "2001",
    documentNumber: "QUO-2001", issueDate: "2026-12-31",
    totalAmount: 99000, currencyCode: "LKR", documentStatus: "ISSUED"
  }, "https://staging.example", 1000);
  assert.equal(quotation.status, 201);
  const purchaseOrder = await issueDocumentVerification({ DB }, "owner-1", {
    businessId: "12", documentType: "PURCHASE_ORDER", documentId: "3001",
    documentNumber: "PO-3001", issueDate: "2026-12-31",
    totalAmount: 75000, currencyCode: "LKR", documentStatus: "APPROVED"
  }, "https://staging.example", 1000);
  assert.equal(purchaseOrder.status, 201);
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
    businessName: "Test Business",
    documentType: "INVOICE",
    documentNumber: "INV-1001",
    issueDate: "2026-12-31",
    totalAmount: 125000,
    currencyCode: "LKR",
    documentStatus: "ISSUED"
  });
  assert.equal(JSON.stringify(verified.body).includes("owner_user_id"), false);
  assert.equal(JSON.stringify(verified.body).includes("token_hash"), false);
  assert.equal(JSON.stringify(verified.body).includes("customerName"), false);
  assert.equal(verified.body.verificationScope, "REGISTERED_CLOUD_RECORD");
  assert.match(verified.body.verificationNote, /does not independently certify payment settlement/);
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


test("Worker HTTP routes expose public verification and protect QR issuance", async () => {
  const DB = new QrFakeD1();
  const health = await worker.fetch(new Request("https://staging.example/health"), { DB });
  assert.equal(health.status, 200);
  const unauthenticated = await worker.fetch(new Request("https://staging.example/documents/verification", {
    method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(validDocument)
  }), { DB });
  assert.equal(unauthenticated.status, 401);
  const issued = await worker.fetch(new Request("https://staging.example/documents/verification", {
    method: "POST",
    headers: { "Content-Type": "application/json", "Authorization": "Bearer session-token" },
    body: JSON.stringify(validDocument)
  }), { DB });
  assert.equal(issued.status, 201);
  const payload = await issued.json();
  const token = new URL(payload.verificationUrl).pathname.split("/").pop();
  const verified = await worker.fetch(new Request("https://staging.example/verify/" + token), { DB });
  assert.equal(verified.status, 200);
  assert.equal((await verified.json()).verified, true);
});
