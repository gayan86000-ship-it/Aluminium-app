const CORS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "POST,OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type,Authorization",
  "Content-Type": "application/json; charset=utf-8",
  "Cache-Control": "no-store"
};
const OWNER_EMAILS = new Set(["gayan86000@gmail.com", "gayan75000@gmail.com"]);
const response = (body, status = 200) => new Response(JSON.stringify(body), { status, headers: CORS });
const sha256 = async value => {
  const bytes = new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value)));
  return Array.from(bytes, b => b.toString(16).padStart(2, "0")).join("");
};
const textResult = value => ({ content: [{ type: "text", text: JSON.stringify(value) }] });
const toolError = message => ({ isError: true, content: [{ type: "text", text: message }] });

async function authenticate(request, env) {
  const token = (request.headers.get("Authorization") || "").replace(/^Bearer\s+/i, "");
  if (!token || !token.startsWith("bft_")) return null;
  const row = await env.DB.prepare(
    "SELECT owner_email FROM tracker_api_tokens WHERE token_hash=? AND revoked_at_ms IS NULL"
  ).bind(await sha256(token)).first();
  return row && OWNER_EMAILS.has(String(row.owner_email || "").trim().toLowerCase()) ? row : null;
}

const tools = [
  { name: "list_tasks", description: "List BizFlow development tasks and their current shared status. Read-only.",
    inputSchema: { type: "object", properties: { status: { type: "string", enum: ["pending","in_progress","blocked","verification","completed"] } }, additionalProperties: false } },
  { name: "get_task", description: "Read one BizFlow development task and its audit history. Read-only.",
    inputSchema: { type: "object", properties: { task_id: { type: "string" } }, required: ["task_id"], additionalProperties: false } },
  { name: "start_task", description: "Move a task to in_progress and append an audit event.",
    inputSchema: { type: "object", properties: { task_id: { type: "string" }, note: { type: "string" } }, required: ["task_id"], additionalProperties: false } },
  { name: "add_task_note", description: "Append an implementation note to a task without changing its status.",
    inputSchema: { type: "object", properties: { task_id: { type: "string" }, note: { type: "string" } }, required: ["task_id","note"], additionalProperties: false } },
  { name: "update_task_status", description: "Owner-authorized manual status update. A note is required. Completion cannot be set manually; it requires trusted CI verification.",
    inputSchema: { type: "object", properties: { task_id: { type: "string" }, status: { type: "string", enum: ["pending","in_progress","blocked","verification"] }, note: { type: "string" } }, required: ["task_id","status","note"], additionalProperties: false } },
  { name: "submit_verification", description: "Record claimed verification metadata for later independent CI validation. This tool never marks a task completed.",
    inputSchema: { type: "object", properties: { task_id: { type: "string" }, conclusion: { type: "string", enum: ["success","failure","cancelled","skipped"] }, commit_sha: { type: "string" }, run_url: { type: "string" }, test_summary: { type: "string" } }, required: ["task_id","conclusion","commit_sha"], additionalProperties: false } }
];

async function callTool(name, args, ownerEmail, db) {
  const id = String(args.task_id || "");
  if (name === "list_tasks") {
    const status = String(args.status || "");
    const rows = status
      ? await db.prepare("SELECT id,title,description,category,status,updated_at_ms,verification_json FROM tracker_tasks WHERE status=? ORDER BY sort_order,id").bind(status).all()
      : await db.prepare("SELECT id,title,description,category,status,updated_at_ms,verification_json FROM tracker_tasks ORDER BY sort_order,id").all();
    return textResult({ tasks: rows.results || [] });
  }
  if (name === "get_task") {
    const task = await db.prepare("SELECT * FROM tracker_tasks WHERE id=?").bind(id).first();
    if (!task) return toolError("Task not found.");
    const events = await db.prepare("SELECT event_type,previous_status,new_status,note,evidence_json,created_at_ms FROM tracker_task_events WHERE task_id=? ORDER BY created_at_ms DESC LIMIT 100").bind(id).all();
    return textResult({ task, events: events.results || [] });
  }
  const task = await db.prepare("SELECT id,status FROM tracker_tasks WHERE id=?").bind(id).first();
  if (!task) return toolError("Task not found.");
  const now = Date.now();
  const note = String(args.note || "").trim().slice(0, 1000);
  let nextStatus = task.status, eventType = name, evidenceJson = null;
  if (name === "start_task") {
    if (task.status === "completed") return toolError("Completed tasks cannot be restarted.");
    nextStatus = "in_progress";
  } else if (name === "add_task_note") {
    if (!note) return toolError("A non-empty note is required.");
  } else if (name === "update_task_status") {
    nextStatus = String(args.status || "");
    if (!["pending","in_progress","blocked","verification"].includes(nextStatus) || !note) return toolError("Use a permitted status and provide a note. Completion requires trusted CI evidence.");
  } else if (name === "submit_verification") {
    const conclusion = String(args.conclusion || "");
    const commitSha = String(args.commit_sha || "").trim();
    if (task.status !== "verification") return toolError("Move the task to verification before submitting evidence.");
    if (!["success","failure","cancelled","skipped"].includes(conclusion) || !/^[a-f0-9]{40}$/i.test(commitSha)) return toolError("Invalid conclusion or commit SHA.");
    nextStatus = conclusion === "success" ? "verification" : "blocked";
    evidenceJson = JSON.stringify({ conclusion, commitSha, runUrl: /^https:\/\//.test(String(args.run_url || "")) ? String(args.run_url).slice(0,500) : "", testSummary: String(args.test_summary || "").slice(0,1000), submittedAtMillis: now, independentlyValidated: false });
  } else {
    return toolError("Unknown tool.");
  }
  await db.batch([
    db.prepare("UPDATE tracker_tasks SET status=?,updated_at_ms=?,verification_json=CASE WHEN ? IS NULL THEN verification_json ELSE ? END WHERE id=?").bind(nextStatus, now, evidenceJson, evidenceJson, id),
    db.prepare("INSERT INTO tracker_task_events(id,task_id,actor_email,event_type,previous_status,new_status,note,evidence_json,created_at_ms) VALUES(?,?,?,?,?,?,?,?,?)").bind(crypto.randomUUID(), id, ownerEmail, eventType, task.status, nextStatus, note || null, evidenceJson, now)
  ]);
  return textResult({ task_id: id, status: nextStatus, updated_at_ms: now, note: "Saved to the shared BizFlow tracker." });
}

export default {
  async fetch(request, env) {
    if (request.method === "OPTIONS") return new Response(null, { headers: CORS });
    if (request.method !== "POST" || new URL(request.url).pathname !== "/mcp") return response({ error: "Not found." }, 404);
    if (!env.DB) return response({ error: "D1 binding DB is missing." }, 500);
    const owner = await authenticate(request, env);
    if (!owner) return response({ error: "Valid BizFlow tracker token required." }, 401);
    let rpc;
    try { rpc = await request.json(); } catch { return response({ jsonrpc: "2.0", id: null, error: { code: -32700, message: "Parse error" } }, 400); }
    const id = rpc.id ?? null;
    if (rpc.jsonrpc !== "2.0" || typeof rpc.method !== "string") return response({ jsonrpc: "2.0", id, error: { code: -32600, message: "Invalid Request" } }, 400);
    if (rpc.method === "notifications/initialized" || rpc.method === "notifications/cancelled") return new Response(null, { status: 202, headers: CORS });
    if (rpc.method === "initialize") return response({ jsonrpc: "2.0", id, result: { protocolVersion: "2025-03-26", capabilities: { tools: { listChanged: false } }, serverInfo: { name: "bizflow-tracker", version: "1.0.0" } } });
    if (rpc.method === "ping") return response({ jsonrpc: "2.0", id, result: {} });
    if (rpc.method === "tools/list") return response({ jsonrpc: "2.0", id, result: { tools } });
    if (rpc.method === "tools/call") {
      const name = String(rpc.params?.name || "");
      const tool = tools.find(item => item.name === name);
      if (!tool) return response({ jsonrpc: "2.0", id, error: { code: -32602, message: "Unknown tool" } }, 400);
      try {
        const result = await callTool(name, rpc.params?.arguments || {}, owner.owner_email, env.DB);
        return response({ jsonrpc: "2.0", id, result });
      } catch (error) {
        return response({ jsonrpc: "2.0", id, result: toolError("Tracker operation failed: " + String(error?.message || error)) });
      }
    }
    return response({ jsonrpc: "2.0", id, error: { code: -32601, message: "Method not found" } }, 400);
  }
};
