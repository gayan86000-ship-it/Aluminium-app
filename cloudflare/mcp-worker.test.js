import test from "node:test";
import assert from "node:assert/strict";
import { createHash, webcrypto } from "node:crypto";
import worker from "./mcp-worker.js";

globalThis.crypto ??= webcrypto;

const token = "bft_test_tracker_token";
const tokenHash = createHash("sha256").update(token).digest("hex");

class FakeD1 {
  constructor(ownerEmail = "gayan75000@gmail.com", revoked = false) {
    this.ownerEmail = ownerEmail;
    this.revoked = revoked;
    this.tasks = [{ id: "invoice-quotation", title: "Invoices & Quotations", description: "Test task", category: "Sales", status: "pending", updated_at_ms: 1 }];
  }
  prepare(sql) {
    const db = this;
    return {
      async all() {
        if (sql.includes("FROM tracker_tasks")) return { results: db.tasks };
        return { results: [] };
      },
      bind(...args) {
        return {
          async first() {
            if (sql.includes("FROM tracker_api_tokens")) {
              return args[0] === tokenHash && !db.revoked ? { owner_email: db.ownerEmail } : null;
            }
            if (sql.includes("FROM tracker_tasks WHERE id=?")) return db.tasks.find(task => task.id === args[0]) || null;
            return null;
          },
          async all() {
            if (sql.includes("FROM tracker_tasks")) return { results: db.tasks };
            return { results: [] };
          },
          async run() { return { success: true, meta: { changes: 1 } }; }
        };
      }
    };
  }
  async batch() { return [{ success: true }, { success: true }]; }
}

const makeRequest = (body, auth = `Bearer ${token}`) => new Request("https://example.test/mcp", {
  method: "POST",
  headers: { "content-type": "application/json", authorization: auth },
  body: JSON.stringify(body)
});

test("MCP rejects missing or revoked bearer credentials", async () => {
  const db = new FakeD1();
  const missing = await worker.fetch(makeRequest({ jsonrpc: "2.0", id: 1, method: "initialize" }, ""), { DB: db });
  assert.equal(missing.status, 401);
  db.revoked = true;
  const revoked = await worker.fetch(makeRequest({ jsonrpc: "2.0", id: 2, method: "initialize" }), { DB: db });
  assert.equal(revoked.status, 401);
});

test("MCP rejects tokens issued to non-owner email addresses", async () => {
  const db = new FakeD1("not-an-owner@example.com");
  const response = await worker.fetch(makeRequest({ jsonrpc: "2.0", id: 1, method: "initialize" }), { DB: db });
  assert.equal(response.status, 401);
});

test("verified owner token can initialize and list shared tasks", async () => {
  const db = new FakeD1();
  const initialized = await worker.fetch(makeRequest({ jsonrpc: "2.0", id: 1, method: "initialize" }), { DB: db });
  assert.equal(initialized.status, 200);
  const initBody = await initialized.json();
  assert.equal(initBody.result.serverInfo.name, "bizflow-tracker");

  const listed = await worker.fetch(makeRequest({ jsonrpc: "2.0", id: 2, method: "tools/call", params: { name: "list_tasks", arguments: {} } }), { DB: db });
  assert.equal(listed.status, 200);
  const listBody = await listed.json();
  assert.match(listBody.result.content[0].text, /invoice-quotation/);
});

test("MCP tool schema does not expose manual completion", async () => {
  const response = await worker.fetch(makeRequest({ jsonrpc: "2.0", id: 1, method: "tools/list" }), { DB: new FakeD1() });
  const body = await response.json();
  const statusTool = body.result.tools.find(tool => tool.name === "update_task_status");
  assert.deepEqual(statusTool.inputSchema.properties.status.enum, ["pending", "in_progress", "blocked", "verification"]);
});
