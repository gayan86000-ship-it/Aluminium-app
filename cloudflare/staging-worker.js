const TRIAL_MS = 7 * 24 * 60 * 60 * 1000;
const CORS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET,POST,PUT,OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type,Authorization",
  "Content-Type": "application/json; charset=utf-8",
  "Cache-Control": "no-store"
};
const json = (body, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: CORS });

async function subscriptionRow(db, userId, now) {
  await db.prepare(
    "INSERT OR IGNORE INTO app_subscriptions (user_id,plan,status,trial_used,updated_at_ms) VALUES (?,'free','free',0,?)"
  ).bind(userId, now).run();
  return db.prepare(
    "SELECT plan,status,trial_started_at_ms,trial_ends_at_ms,trial_used FROM app_subscriptions WHERE user_id=?"
  ).bind(userId).first();
}

function snapshot(row, now) {
  const trialActive = row.status === "trial" && row.plan === "premium" &&
    Number.isFinite(Number(row.trial_ends_at_ms)) && now < Number(row.trial_ends_at_ms);
  const paidActive = row.status === "active" && row.plan === "premium";
  const expired = row.status === "trial" && !trialActive;
  return {
    plan: trialActive || paidActive ? "premium" : "free",
    status: expired ? "expired" : row.status,
    trialStartedAtMillis: row.trial_started_at_ms == null ? null : Number(row.trial_started_at_ms),
    trialEndsAtMillis: row.trial_ends_at_ms == null ? null : Number(row.trial_ends_at_ms),
    trialAvailable: Number(row.trial_used) === 0,
    serverTimeMillis: now,
    serverVerified: true
  };
}

async function authenticate(request, env) {
  const token = (request.headers.get("Authorization") || "").replace(/^Bearer\s+/i, "");
  if (!token) return null;
  return env.DB.prepare(
    "SELECT user_id FROM sessions WHERE token=? AND expires_at>datetime('now')"
  ).bind(token).first();
}

function hex(bytes) {
  return Array.from(bytes).map(value => value.toString(16).padStart(2, "0")).join("");
}
function fromHex(value) {
  return new Uint8Array(value.match(/.{2}/g).map(pair => parseInt(pair, 16)));
}
async function passwordHash(password, salt) {
  const key = await crypto.subtle.importKey("raw", new TextEncoder().encode(password), "PBKDF2", false, ["deriveBits"]);
  const bits = await crypto.subtle.deriveBits({ name: "PBKDF2", salt, iterations: 100000, hash: "SHA-256" }, key, 256);
  return hex(new Uint8Array(bits));
}

export default {
  async fetch(request, env) {
    if (request.method === "OPTIONS") return new Response(null, { headers: CORS });
    if (!env.DB) return json({ ok: false, error: "Database binding DB is missing." }, 500);
    const url = new URL(request.url);
    const path = url.pathname;
    try {
      if (path === "/health" && request.method === "GET") {
        await env.DB.prepare("SELECT 1 AS ok").first();
        return json({ ok: true, service: "BizFlow ERP staging API" });
      }

      if (path === "/setup" && request.method === "POST") {
        const body = await request.json();
        const username = String(body.username || "").trim();
        const password = String(body.password || "");
        if (!/^[A-Za-z0-9_.-]{4,32}$/.test(username) || password.length < 12) {
          return json({ ok: false, error: "Username must be 4-32 characters; password must be at least 12 characters." }, 400);
        }
        const count = await env.DB.prepare("SELECT COUNT(*) AS n FROM app_users").first();
        if (Number(count?.n || 0) > 0) return json({ ok: false, error: "Setup already completed. Please login." }, 403);
        const salt = crypto.getRandomValues(new Uint8Array(16));
        const uid = crypto.randomUUID();
        await env.DB.prepare("INSERT INTO app_users(id,username,password_hash) VALUES(?,?,?)")
          .bind(uid, username, hex(salt) + ":" + await passwordHash(password, salt)).run();
        const token = crypto.randomUUID() + crypto.randomUUID();
        await env.DB.prepare("INSERT INTO sessions(token,user_id,expires_at) VALUES(?,?,datetime('now','+30 days'))")
          .bind(token, uid).run();
        return json({ ok: true, token, username });
      }

      if (path === "/register" && request.method === "POST") {
        const body = await request.json();
        const username = String(body.username || "").trim();
        const password = String(body.password || "");
        if (!/^[A-Za-z0-9_.-]{4,32}$/.test(username) || password.length < 12) {
          return json({ ok: false, error: "Username must be 4-32 characters; password must be at least 12 characters." }, 400);
        }
        const salt = crypto.getRandomValues(new Uint8Array(16));
        const uid = crypto.randomUUID();
        try {
          await env.DB.prepare("INSERT INTO app_users(id,username,password_hash) VALUES(?,?,?)")
            .bind(uid, username, hex(salt) + ":" + await passwordHash(password, salt)).run();
        } catch {
          return json({ ok: false, error: "That username is already registered." }, 409);
        }
        const token = crypto.randomUUID() + crypto.randomUUID();
        await env.DB.prepare("INSERT INTO sessions(token,user_id,expires_at) VALUES(?,?,datetime('now','+30 days'))")
          .bind(token, uid).run();
        return json({ ok: true, token, username });
      }

      if (path === "/login" && request.method === "POST") {
        const body = await request.json();
        const username = String(body.username || "").trim();
        const password = String(body.password || "");
        const user = await env.DB.prepare("SELECT id,username,password_hash FROM app_users WHERE username=?")
          .bind(username).first();
        if (!user) return json({ ok: false, error: "Invalid username or password." }, 401);
        const [saltHex, storedHash] = user.password_hash.split(":");
        const computed = await passwordHash(password, fromHex(saltHex));
        if (computed !== storedHash) return json({ ok: false, error: "Invalid username or password." }, 401);
        const token = crypto.randomUUID() + crypto.randomUUID();
        await env.DB.prepare("INSERT INTO sessions(token,user_id,expires_at) VALUES(?,?,datetime('now','+30 days'))")
          .bind(token, user.id).run();
        return json({ ok: true, token, username: user.username });
      }

      const session = await authenticate(request, env);
      if (!session) return json({ ok: false, error: "Login required." }, 401);

      if (path === "/subscription" && request.method === "GET") {
        const now = Date.now();
        const row = await subscriptionRow(env.DB, session.user_id, now);
        return json({ ok: true, subscription: snapshot(row, now) });
      }

      if (path === "/trial/start" && request.method === "POST") {
        const now = Date.now();
        await subscriptionRow(env.DB, session.user_id, now);
        await env.DB.prepare(
          "UPDATE app_subscriptions SET plan='premium',status='trial',trial_started_at_ms=?,trial_ends_at_ms=?,trial_used=1,updated_at_ms=? WHERE user_id=? AND trial_used=0 AND status='free'"
        ).bind(now, now + TRIAL_MS, now, session.user_id).run();
        const row = await env.DB.prepare(
          "SELECT plan,status,trial_started_at_ms,trial_ends_at_ms,trial_used FROM app_subscriptions WHERE user_id=?"
        ).bind(session.user_id).first();
        const current = snapshot(row, now);
        if (current.status !== "trial" && current.status !== "active") {
          return json({ ok: false, error: "The Premium trial has already been used or is no longer available.", subscription: current }, 409);
        }
        return json({ ok: true, subscription: current });
      }

      if (path === "/data" && request.method === "GET") {
        const row = await env.DB.prepare("SELECT data_json,updated_at FROM app_data WHERE user_id=?")
          .bind(session.user_id).first();
        return json({ ok: true, data: row ? JSON.parse(row.data_json) : null, updatedAt: row?.updated_at || null });
      }

      if (path === "/data" && request.method === "PUT") {
        const body = await request.json();
        if (!body.data || typeof body.data !== "object") return json({ ok: false, error: "Invalid data payload." }, 400);
        const raw = JSON.stringify(body.data);
        if (raw.length > 4500000) return json({ ok: false, error: "Data is too large." }, 413);
        await env.DB.prepare(
          "INSERT INTO app_data(id,user_id,data_json,updated_at) VALUES(?,?,?,CURRENT_TIMESTAMP) ON CONFLICT(id) DO UPDATE SET data_json=excluded.data_json,updated_at=CURRENT_TIMESTAMP"
        ).bind(session.user_id, session.user_id, raw).run();
        return json({ ok: true, savedAt: new Date().toISOString() });
      }

      if (path === "/logout" && request.method === "POST") {
        const token = (request.headers.get("Authorization") || "").replace(/^Bearer\s+/i, "");
        await env.DB.prepare("DELETE FROM sessions WHERE token=?").bind(token).run();
        return json({ ok: true });
      }
      return json({ ok: false, error: "Not found." }, 404);
    } catch (error) {
      return json({ ok: false, error: "Staging API error.", detail: String(error?.message || error) }, 500);
    }
  }
};
