const TRIAL_MS = 7 * 24 * 60 * 60 * 1000;
const OWNER_EMAILS = new Set(["gayan86000@gmail.com"]);
const normalizeEmail = value => String(value || "").trim().toLowerCase();
const randomPremiumCode = () => "BFP-" + Array.from(crypto.getRandomValues(new Uint8Array(8)))
  .map(value => value.toString(16).padStart(2, "0")).join("").toUpperCase();
async function sha256Hex(value) {
  return hex(new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value))));
}
async function ownerAdmin(session, env) {
  const row = await env.DB.prepare(
    "SELECT email,email_verified_at_ms FROM app_users WHERE id=?"
  ).bind(session.user_id).first();
  const email = normalizeEmail(row?.email);
  return !!row?.email_verified_at_ms && OWNER_EMAILS.has(email);
}
async function createPremiumCode(db) {
  for (let attempt = 0; attempt < 5; attempt++) {
    const code = randomPremiumCode();
    const existing = await db.prepare("SELECT id FROM app_users WHERE premium_code=?").bind(code).first();
    if (!existing) return code;
  }
  throw new Error("Could not allocate a unique Premium activation code.");
}
const CORS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET,POST,PUT,OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type,Authorization",
  "Content-Type": "application/json; charset=utf-8",
  "Cache-Control": "no-store"
};
const json = (body, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: CORS });

function base64Utf8(value) {
  const bytes = new TextEncoder().encode(value);
  let binary = "";
  for (let offset = 0; offset < bytes.length; offset += 0x8000) {
    binary += String.fromCharCode(...bytes.subarray(offset, Math.min(offset + 0x8000, bytes.length)));
  }
  return btoa(binary);
}

function extractAndroidBackupJson(cloudDataJson) {
  try {
    const cloudData = JSON.parse(cloudDataJson);
    const backup = cloudData?.androidAppBackup ||
      (cloudData?.appIdentifier === "BizFlowERPBackup" ? cloudData : null);
    return backup && typeof backup === "object" &&
      backup.appIdentifier === "BizFlowERPBackup" ? JSON.stringify(backup) : null;
  } catch {
    return null;
  }
}

async function sendResendEmail(env, message) {
  if (!env.BIZFLOW_EMAIL_FROM) {
    throw new Error("Email service sender is not configured. Set BIZFLOW_EMAIL_FROM to a verified sender address.");
  }
  if (env.RESEND_API_KEY) {
    const response = await fetch("https://api.resend.com/emails", {
      method: "POST",
      headers: {
        "Authorization": "Bearer " + env.RESEND_API_KEY,
        "Content-Type": "application/json"
      },
      body: JSON.stringify({ from: env.BIZFLOW_EMAIL_FROM, ...message })
    });
    if (!response.ok) {
      const detail = await response.text().catch(() => "");
      throw new Error("Email provider rejected the message (HTTP " + response.status + "). " + detail.slice(0, 300));
    }
    return response.json().catch(() => ({}));
  }
  if (env.EMAIL?.send) {
    const result = await env.EMAIL.send({
      to: message.to.length === 1 ? message.to[0] : message.to,
      from: env.BIZFLOW_EMAIL_FROM,
      subject: message.subject,
      text: message.text,
      attachments: (message.attachments || []).map(attachment => ({
        filename: attachment.filename,
        content: attachment.content,
        type: "application/json",
        disposition: "attachment"
      }))
    });
    return { id: result?.messageId || null };
  }
  throw new Error("Email service is not configured. Set RESEND_API_KEY or add the Cloudflare EMAIL binding.");
}

async function sendAccountBackup(env, account, now = Date.now(), enforceCooldown = false) {
  const email = normalizeEmail(account.email);
  if (!email || !account.email_verified_at_ms) {
    return { sent: false, reason: "verified_email_required" };
  }
  if (!account.data_json) return { sent: false, reason: "backup_not_found" };
  const backupJson = extractAndroidBackupJson(account.data_json);
  if (!backupJson) return { sent: false, reason: "backup_not_found" };
  const lastSent = Number(account.last_email_backup_at_ms || 0);
  if (enforceCooldown && lastSent > 0 && now - lastSent < 15 * 60 * 1000) {
    return { sent: false, reason: "cooldown" };
  }
  const date = new Date(now).toISOString().slice(0, 10);
  const backupName = "BizFlow_ERP_Backup_" + date + ".json";
  await sendResendEmail(env, {
    to: [email],
    subject: "BizFlow ERP cloud backup - " + date,
    text: "Your BizFlow ERP cloud backup is attached. Keep this file in a safe place. To restore it, use the app's Backup & Restore screen. This email was sent to your verified account address.",
    attachments: [{ filename: backupName, content: base64Utf8(backupJson) }]
  });
  await env.DB.prepare("UPDATE app_users SET last_email_backup_at_ms=? WHERE id=?")
    .bind(now, account.id).run();
  return { sent: true };
}

async function sendDailyEmailBackups(env) {
  if (!env.DB || !env.RESEND_API_KEY || !env.BIZFLOW_EMAIL_FROM) {
    throw new Error("Daily email backup requires DB, RESEND_API_KEY, and BIZFLOW_EMAIL_FROM.");
  }
  const rows = await env.DB.prepare(
    "SELECT u.id,u.email,u.email_verified_at_ms,u.last_email_backup_at_ms,d.data_json FROM app_users u JOIN app_data d ON d.user_id=u.id WHERE u.email_verified_at_ms IS NOT NULL AND u.email IS NOT NULL AND u.email<>''"
  ).bind().all();
  let sent = 0, skipped = 0, failed = 0;
  for (const account of (rows.results || [])) {
    try {
      const result = await sendAccountBackup(env, account, Date.now(), false);
      if (result.sent) sent++; else skipped++;
    } catch {
      failed++;
    }
  }
  return { sent, skipped, failed };
}

async function subscriptionRow(db, userId, now) {
  await db.prepare(
    "INSERT OR IGNORE INTO app_subscriptions (user_id,plan,status,trial_used,updated_at_ms) VALUES (?,'free','free',0,?)"
  ).bind(userId, now).run();
  return db.prepare(
    "SELECT plan,status,trial_started_at_ms,trial_ends_at_ms,trial_used,premium_until_ms FROM app_subscriptions WHERE user_id=?"
  ).bind(userId).first();
}

function snapshot(row, now) {
  const trialActive = row.status === "trial" && row.plan === "premium" &&
    Number.isFinite(Number(row.trial_ends_at_ms)) && now < Number(row.trial_ends_at_ms);
  const paidUntil = row.premium_until_ms == null ? null : Number(row.premium_until_ms);
  const paidActive = row.status === "active" && row.plan === "premium" &&
    (paidUntil == null || (Number.isFinite(paidUntil) && now < paidUntil));
  const paidExpired = row.status === "active" && row.plan === "premium" &&
    paidUntil != null && (!Number.isFinite(paidUntil) || now >= paidUntil);
  const expired = (row.status === "trial" && !trialActive) || paidExpired;
  return {
    plan: trialActive || paidActive ? "premium" : "free",
    status: expired ? "expired" : row.status,
    trialStartedAtMillis: row.trial_started_at_ms == null ? null : Number(row.trial_started_at_ms),
    trialEndsAtMillis: row.trial_ends_at_ms == null ? null : Number(row.trial_ends_at_ms),
    premiumUntilMillis: paidUntil,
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
  if (typeof value !== "string" || value.length % 2 !== 0 || !/^[0-9a-f]+$/i.test(value)) {
    throw new Error("Invalid password hash encoding.");
  }
  return new Uint8Array(value.match(/.{2}/g).map(pair => parseInt(pair, 16)));
}
function constantTimeHexEqual(left, right) {
  let a;
  let b;
  try {
    a = fromHex(left);
    b = fromHex(right);
  } catch {
    return false;
  }
  if (a.length !== b.length) return false;
  let difference = 0;
  for (let i = 0; i < a.length; i++) difference |= a[i] ^ b[i];
  return difference === 0;
}
async function passwordHash(password, salt) {
  const key = await crypto.subtle.importKey("raw", new TextEncoder().encode(password), "PBKDF2", false, ["deriveBits"]);
  const bits = await crypto.subtle.deriveBits({ name: "PBKDF2", salt, iterations: 100000, hash: "SHA-256" }, key, 256);
  return hex(new Uint8Array(bits));
}

const DOCUMENT_QR_TTL_MS = 2 * 365 * 24 * 60 * 60 * 1000;
const DOCUMENT_QR_RATE_LIMIT = 30;

export function validateDocumentQrPayload(body) {
  const value = body && typeof body === "object" ? body : {};
  const businessId = String(value.businessId ?? "").trim();
  const documentType = String(value.documentType ?? "").trim().toUpperCase();
  const documentId = String(value.documentId ?? "").trim();
  const documentNumber = String(value.documentNumber ?? "").trim();
  const issueDate = String(value.issueDate ?? "").trim();
  const currencyCode = String(value.currencyCode ?? "").trim().toUpperCase();
  const documentStatus = String(value.documentStatus ?? "").trim().toUpperCase();
  const totalAmount = Number(value.totalAmount);
  const date = /^\d{4}-\d{2}-\d{2}$/.test(issueDate) ? new Date(issueDate + "T00:00:00Z") : null;
  if (!businessId || businessId.length > 80 ||
      !["INVOICE", "QUOTATION", "PURCHASE_ORDER"].includes(documentType) ||
      !documentId || documentId.length > 128 ||
      !documentNumber || documentNumber.length > 80 ||
      !date || Number.isNaN(date.getTime()) || date.toISOString().slice(0, 10) !== issueDate ||
      !Number.isFinite(totalAmount) || totalAmount < 0 || totalAmount > 999999999999 ||
      !["LKR", "USD", "INR"].includes(currencyCode) ||
      !["ISSUED", "PAID", "PARTIALLY_PAID", "APPROVED", "COMPLETED"].includes(documentStatus)) {
    return null;
  }
  return { businessId, documentType, documentId, documentNumber, issueDate, totalAmount, currencyCode, documentStatus };
}

export async function resolveCanonicalDocument(env, userId, body) {
  const businessId = String(body?.businessId ?? "").trim();
  const documentType = String(body?.documentType ?? "").trim().toUpperCase();
  const documentId = String(body?.documentId ?? "").trim();
  if (!businessId || !documentId ||
      !["INVOICE", "QUOTATION", "PURCHASE_ORDER"].includes(documentType)) {
    return { status: 400, error: "Document reference is invalid." };
  }
  const row = await env.DB.prepare("SELECT data_json FROM app_data WHERE user_id=?")
    .bind(userId).first();
  if (!row?.data_json) return { status: 409, error: "Sync this document to the BizFlow cloud account before creating its verification QR." };
  let cloudData;
  try { cloudData = JSON.parse(row.data_json); } catch {
    return { status: 409, error: "The saved BizFlow document data could not be read." };
  }
  const backup = cloudData?.androidAppBackup ||
    (cloudData?.appIdentifier === "BizFlowERPBackup" ? cloudData : null);
  if (!backup || typeof backup !== "object" || backup.appIdentifier !== "BizFlowERPBackup") {
    return { status: 409, error: "No supported BizFlow Android document backup is available in this cloud account." };
  }
  const collections = {
    INVOICE: "invoices",
    QUOTATION: "quotations",
    PURCHASE_ORDER: "purchaseOrders"
  };
  const document = (Array.isArray(backup[collections[documentType]]) ? backup[collections[documentType]] : [])
    .find(item => String(item?.id) === documentId && String(item?.businessId) === businessId);
  if (!document) return { status: 404, error: "This document does not exist in the signed-in account and selected business." };
  const profiles = Array.isArray(backup.businessProfiles) ? backup.businessProfiles : [];
  const profile = profiles.find(item => String(item?.id) === businessId) || backup.businessProfile || {};
  const millis = Number(documentType === "INVOICE" ? document.invoiceDateMillis :
    documentType === "QUOTATION" ? document.quotationDateMillis : document.orderDateMillis);
  if (!Number.isFinite(millis) || millis <= 0) return { status: 409, error: "The saved document date is invalid." };
  // BizFlow stores calendar dates as local start-of-day epoch values for Sri Lanka/India (UTC+05:30).
  const issueDate = new Date(millis + 330 * 60 * 1000).toISOString().slice(0, 10);
  let totalAmount;
  let documentStatus;
  if (documentType === "INVOICE") {
    totalAmount = Number(document.subtotal) - Number(document.discount || 0);
    const status = String(document.paymentStatus || "").toUpperCase();
    documentStatus = status === "PAID" ? "PAID" :
      ["PARTIAL", "PARTIALLY_PAID", "PARTIALLY PAID"].includes(status) ? "PARTIALLY_PAID" : "ISSUED";
  } else if (documentType === "QUOTATION") {
    totalAmount = Number(document.grandTotal);
    documentStatus = "ISSUED";
  } else {
    totalAmount = Number(document.totalAmount);
    const status = String(document.status || "").toUpperCase();
    if (["APPROVED", "SENT", "PARTIALLY_RECEIVED", "PARTIALLY RECEIVED"].includes(status)) {
      documentStatus = "APPROVED";
    } else if (["COMPLETED", "RECEIVED", "CLOSED"].includes(status)) {
      documentStatus = "COMPLETED";
    } else {
      return { status: 409, error: "Only approved or completed purchase orders can receive a public verification QR." };
    }
  }
  const documentNumber = String((documentType === "INVOICE" ? document.invoiceNumber :
    documentType === "QUOTATION" ? document.quotationNumber : document.orderNumber) || "").trim();
  const currencyCode = String(document.currencyCode || profile.currencyCode || "LKR").toUpperCase();
  const canonical = validateDocumentQrPayload({
    businessId, documentType, documentId, documentNumber, issueDate,
    totalAmount: Math.round(totalAmount * 100) / 100, currencyCode, documentStatus
  });
  if (!canonical) return { status: 409, error: "The saved document is incomplete or not in a verifiable state." };
  const supplied = validateDocumentQrPayload(body);
  if (!supplied || supplied.businessId !== canonical.businessId ||
      supplied.documentType !== canonical.documentType || supplied.documentId !== canonical.documentId ||
      supplied.documentNumber !== canonical.documentNumber || supplied.issueDate !== canonical.issueDate ||
      Math.round(supplied.totalAmount * 100) !== Math.round(canonical.totalAmount * 100) ||
      supplied.currencyCode !== canonical.currencyCode || supplied.documentStatus !== canonical.documentStatus) {
    return { status: 409, error: "The supplied QR details do not match the saved BizFlow document. Refresh the document and try again." };
  }
  const businessName = String(profile.businessName || profile.name || "").trim();
  if (!businessName || businessName.length > 120) return { status: 409, error: "The saved business profile is missing a valid business name." };
  return { status: 200, document: { ...canonical, businessName } };
}

export async function issueDocumentVerification(env, userId, body, requestUrl, now = Date.now()) {
  const resolved = await resolveCanonicalDocument(env, userId, body);
  if (!resolved.document) return { status: resolved.status, body: { ok: false, error: resolved.error } };
  const document = resolved.document;
  const token = hex(crypto.getRandomValues(new Uint8Array(32)));
  const tokenHash = await sha256Hex(token);
  const expiresAtMillis = now + DOCUMENT_QR_TTL_MS;
  await env.DB.batch([
    env.DB.prepare("UPDATE document_qr_verifications SET revoked_at_ms=? WHERE owner_user_id=? AND business_id=? AND document_type=? AND document_id=? AND revoked_at_ms IS NULL")
      .bind(now, userId, document.businessId, document.documentType, document.documentId),
    env.DB.prepare("INSERT INTO document_qr_verifications(token_hash,owner_user_id,business_id,business_name,document_type,document_id,document_number,issue_date,total_amount,currency_code,document_status,expires_at_ms,revoked_at_ms,created_at_ms) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,NULL,?)")
      .bind(tokenHash, userId, document.businessId, document.businessName, document.documentType, document.documentId, document.documentNumber, document.issueDate, document.totalAmount, document.currencyCode, document.documentStatus, expiresAtMillis, now)
  ]);
  return {
    status: 201,
    body: { ok: true, verificationUrl: new URL("/verify/" + token, requestUrl).toString(), expiresAtMillis }
  };
}

export async function revokeDocumentVerification(env, userId, body, now = Date.now()) {
  const businessId = String(body?.businessId ?? "").trim();
  const documentType = String(body?.documentType ?? "").trim().toUpperCase();
  const documentId = String(body?.documentId ?? "").trim();
  if (!businessId || businessId.length > 80 ||
      !["INVOICE", "QUOTATION", "PURCHASE_ORDER"].includes(documentType) ||
      !documentId || documentId.length > 128) {
    return { status: 400, body: { ok: false, error: "Document reference is invalid." } };
  }
  const result = await env.DB.prepare(
    "UPDATE document_qr_verifications SET revoked_at_ms=? WHERE owner_user_id=? AND business_id=? AND document_type=? AND document_id=? AND revoked_at_ms IS NULL"
  ).bind(now, userId, businessId, documentType, documentId).run();
  return { status: 200, body: { ok: true, revoked: Number(result?.meta?.changes || 0) > 0 } };
}

export async function verifyDocumentVerification(env, token, clientIp, now = Date.now()) {
  if (!/^[a-f0-9]{64}$/i.test(token)) return { status: 404, body: { ok: false, verified: false, error: "Verification record not found." } };
  const minute = Math.floor(now / 60000) * 60000;
  const ipHash = await sha256Hex(String(clientIp || "unknown").slice(0, 128));
  await env.DB.prepare(
    "INSERT INTO document_qr_rate_limits(ip_hash,window_start_ms,request_count) VALUES(?,?,1) ON CONFLICT(ip_hash,window_start_ms) DO UPDATE SET request_count=request_count+1"
  ).bind(ipHash, minute).run();
  const rate = await env.DB.prepare(
    "SELECT request_count FROM document_qr_rate_limits WHERE ip_hash=? AND window_start_ms=?"
  ).bind(ipHash, minute).first();
  if (Number(rate?.request_count || 0) > DOCUMENT_QR_RATE_LIMIT) {
    return { status: 429, body: { ok: false, verified: false, error: "Too many verification requests. Try again shortly." } };
  }
  const tokenHash = await sha256Hex(token.toLowerCase());
  const row = await env.DB.prepare(
    "SELECT business_id,business_name,document_type,document_number,issue_date,total_amount,currency_code,document_status,expires_at_ms,revoked_at_ms FROM document_qr_verifications WHERE token_hash=?"
  ).bind(tokenHash).first();
  if (!row || row.revoked_at_ms != null || Number(row.expires_at_ms) <= now) {
    return { status: 404, body: { ok: false, verified: false, error: "Verification record not found or no longer valid." } };
  }
  return {
    status: 200,
    body: {
      ok: true,
      verified: true,
      document: {
        businessId: row.business_id,
        businessName: row.business_name,
        documentType: row.document_type,
        documentNumber: row.document_number,
        issueDate: row.issue_date,
        totalAmount: Number(row.total_amount),
        currencyCode: row.currency_code,
        documentStatus: row.document_status
      },
      verifiedAtMillis: now,
      expiresAtMillis: Number(row.expires_at_ms),
      verificationScope: "REGISTERED_CLOUD_RECORD",
      verificationNote: "These details match the BizFlow cloud record at QR registration time. This check does not independently certify payment settlement, delivery, or legal validity."
    }
  };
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
        return json({ ok: true, service: "BizFlow ERP production API" });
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
        await env.DB.prepare("INSERT INTO app_users(id,username,password_hash,premium_code) VALUES(?,?,?,?)")
          .bind(uid, username, hex(salt) + ":" + await passwordHash(password, salt), await createPremiumCode(env.DB)).run();
        const token = crypto.randomUUID() + crypto.randomUUID();
        await env.DB.prepare("INSERT INTO sessions(token,user_id,expires_at) VALUES(?,?,datetime('now','+30 days'))")
          .bind(token, uid).run();
        return json({ ok: true, token, username });
      }

      if (path === "/register" && request.method === "POST") {
        const body = await request.json();
        const requestedUsername = String(body.username || "").trim();
        const password = String(body.password || "");
        if (!/^[A-Za-z0-9_.-]{4,32}$/.test(requestedUsername) || password.length < 12) {
          return json({ ok: false, error: "Username must be 4-32 characters; password must be at least 12 characters." }, 400);
        }
        // Store new usernames in a canonical form so case variants cannot create
        // separate accounts (for example, BizFlowUser and bizflowuser).
        const username = requestedUsername.toLowerCase();
        const existing = await env.DB.prepare("SELECT id FROM app_users WHERE lower(username)=?")
          .bind(username).first();
        if (existing) return json({ ok: false, error: "That username is already registered." }, 409);
        const salt = crypto.getRandomValues(new Uint8Array(16));
        const uid = crypto.randomUUID();
        try {
          await env.DB.prepare("INSERT INTO app_users(id,username,password_hash,premium_code) VALUES(?,?,?,?)")
            .bind(uid, username, hex(salt) + ":" + await passwordHash(password, salt), await createPremiumCode(env.DB)).run();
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
        const user = await env.DB.prepare("SELECT id,username,password_hash FROM app_users WHERE lower(username)=lower(?) OR lower(email)=lower(?)")
          .bind(username, normalizeEmail(username)).first();
        if (!user) return json({ ok: false, error: "Invalid username or password." }, 401);
        const [saltHex, storedHash] = user.password_hash.split(":");
        const computed = await passwordHash(password, fromHex(saltHex));
        if (!constantTimeHexEqual(computed, storedHash)) return json({ ok: false, error: "Invalid username or password." }, 401);
        const token = crypto.randomUUID() + crypto.randomUUID();
        await env.DB.prepare("INSERT INTO sessions(token,user_id,expires_at) VALUES(?,?,datetime('now','+30 days'))")
          .bind(token, user.id).run();
        return json({ ok: true, token, username: user.username });
      }



      if (path === "/account/recovery/request" && request.method === "POST") {
        const body = await request.json().catch(() => ({}));
        const username = String(body.username || "").trim();
        if (!/^[A-Za-z0-9_.-]{4,32}$/.test(username)) {
          return json({ ok: false, error: "Enter your BizFlow username." }, 400);
        }
        const now = Date.now();
        const ipHash = await sha256Hex(request.headers.get("CF-Connecting-IP") || "unknown");
        await env.DB.prepare("DELETE FROM account_recovery_attempts WHERE attempted_at_ms<?")
          .bind(now - 60 * 60 * 1000).run();
        const throttle = await env.DB.prepare(
          "INSERT INTO account_recovery_attempts(ip_hash,attempted_at_ms) " +
          "SELECT ?,? WHERE (SELECT COUNT(*) FROM account_recovery_attempts WHERE ip_hash=? AND attempted_at_ms>=?) < 5"
        ).bind(ipHash, now, ipHash, now - 60 * 60 * 1000).run();
        if (Number(throttle.meta?.changes || 0) === 0) {
          return json({ ok: false, error: "Too many recovery requests. Please try again later." }, 429);
        }
        const account = await env.DB.prepare(
          "SELECT id,email,email_verified_at_ms FROM app_users WHERE lower(username)=lower(?)"
        ).bind(username).first();
        // Do not reveal whether a username exists or whether it has a verified email.
        if (!account?.id || !account.email || !account.email_verified_at_ms) {
          return json({ ok: true, message: "If this account has a verified email, a recovery code will be sent." });
        }
        const recoveryPepper = String(env.BIZFLOW_RECOVERY_PEPPER || env.RESEND_API_KEY || "");
        if (!env.BIZFLOW_EMAIL_FROM || (!env.RESEND_API_KEY && !env.EMAIL?.send) || !recoveryPepper) {
          return json({ ok: false, error: "Password recovery email security is not configured. Please contact BizFlow support." }, 503);
        }
        const code = String(crypto.getRandomValues(new Uint32Array(1))[0] % 1000000).padStart(6, "0");
        const expiresAt = now + 15 * 60 * 1000;
        await env.DB.prepare(
          "INSERT INTO account_recovery_codes(user_id,code_hash,expires_at_ms,attempts,created_at_ms) VALUES(?,?,?,0,?) " +
          "ON CONFLICT(user_id) DO UPDATE SET code_hash=excluded.code_hash,expires_at_ms=excluded.expires_at_ms,attempts=0,created_at_ms=excluded.created_at_ms"
        ).bind(account.id, await sha256Hex(recoveryPepper + ":" + code), expiresAt, now).run();
        try {
          await sendResendEmail(env, {
            to: [normalizeEmail(account.email)],
            subject: "BizFlow ERP password recovery",
            text: "Your BizFlow ERP password recovery code is " + code + ". It expires in 15 minutes. If you did not request this, ignore this email."
          });
        } catch {
          await env.DB.prepare("DELETE FROM account_recovery_codes WHERE user_id=?").bind(account.id).run();
          return json({ ok: false, error: "The recovery email could not be sent. Please try again later." }, 502);
        }
        return json({ ok: true, message: "A recovery code was sent to your verified email address." });
      }

      if (path === "/account/recovery/confirm" && request.method === "POST") {
        const body = await request.json().catch(() => ({}));
        const username = String(body.username || "").trim();
        const code = String(body.code || "").trim();
        const newPassword = String(body.newPassword || "");
        if (!/^[A-Za-z0-9_.-]{4,32}$/.test(username) || !/^\d{6}$/.test(code) || newPassword.length < 12) {
          return json({ ok: false, error: "Enter your username, six-digit code, and a password of at least 12 characters." }, 400);
        }
        const account = await env.DB.prepare(
          "SELECT u.id,u.username,u.email_verified_at_ms,r.code_hash,r.expires_at_ms,r.attempts " +
          "FROM app_users u JOIN account_recovery_codes r ON r.user_id=u.id WHERE lower(u.username)=lower(?)"
        ).bind(username).first();
        if (!account || !account.email_verified_at_ms) {
          return json({ ok: false, error: "The recovery code is invalid or expired." }, 400);
        }
        if (Number(account.attempts || 0) >= 5) {
          return json({ ok: false, error: "Too many incorrect codes. Request a new recovery code." }, 429);
        }
        if (Date.now() > Number(account.expires_at_ms || 0)) {
          await env.DB.prepare("DELETE FROM account_recovery_codes WHERE user_id=?").bind(account.id).run();
          return json({ ok: false, error: "The recovery code has expired. Request a new one." }, 410);
        }
        const recoveryPepper = String(env.BIZFLOW_RECOVERY_PEPPER || env.RESEND_API_KEY || "");
        if (!recoveryPepper) return json({ ok: false, error: "Password recovery security is not configured." }, 503);
        if (!constantTimeHexEqual(await sha256Hex(recoveryPepper + ":" + code), account.code_hash)) {
          await env.DB.prepare("UPDATE account_recovery_codes SET attempts=attempts+1 WHERE user_id=?").bind(account.id).run();
          return json({ ok: false, error: "The recovery code is invalid or expired." }, 400);
        }
        const salt = crypto.getRandomValues(new Uint8Array(16));
        const passwordHashValue = hex(salt) + ":" + await passwordHash(newPassword, salt);
        const token = crypto.randomUUID() + crypto.randomUUID();
        await env.DB.batch([
          env.DB.prepare("UPDATE app_users SET password_hash=? WHERE id=?").bind(passwordHashValue, account.id),
          env.DB.prepare("DELETE FROM account_recovery_codes WHERE user_id=?").bind(account.id),
          env.DB.prepare("DELETE FROM sessions WHERE user_id=?").bind(account.id),
          env.DB.prepare("INSERT INTO sessions(token,user_id,expires_at) VALUES(?,?,datetime('now','+30 days'))").bind(token, account.id)
        ]);
        return json({ ok: true, token, username: account.username, message: "Password updated. You are now signed in." });
      }

      const publicVerifyMatch = path.match(/^\/verify\/([a-f0-9]{64})$/i);
      if (publicVerifyMatch && request.method === "GET") {
        const result = await verifyDocumentVerification(
          env, publicVerifyMatch[1], request.headers.get("CF-Connecting-IP") || "unknown"
        );
        return json(result.body, result.status);
      }

      const session = await authenticate(request, env);

      if (!session) return json({ ok: false, error: "Login required." }, 401);


      if (path === "/account/delete" && request.method === "POST") {
        const body = await request.json().catch(() => ({}));
        const password = String(body.password || "");
        if (!password) return json({ ok: false, error: "Enter your current password to confirm account deletion." }, 400);
        const account = await env.DB.prepare(
          "SELECT id,password_hash FROM app_users WHERE id=?"
        ).bind(session.user_id).first();
        if (!account) return json({ ok: false, error: "Account not found." }, 404);
        const [saltHex, storedHash] = String(account.password_hash || "").split(":");
        let valid = false;
        try { valid = constantTimeHexEqual(await passwordHash(password, fromHex(saltHex)), storedHash); } catch {}
        if (!valid) return json({ ok: false, error: "The current password is incorrect." }, 401);

        const userId = session.user_id;
        await env.DB.batch([
          env.DB.prepare("DELETE FROM document_qr_verifications WHERE owner_user_id=?").bind(userId),
          env.DB.prepare("DELETE FROM payment_requests WHERE user_id=?").bind(userId),
          env.DB.prepare("DELETE FROM app_subscriptions WHERE user_id=?").bind(userId),
          env.DB.prepare("DELETE FROM app_data WHERE user_id=?").bind(userId),
          env.DB.prepare("DELETE FROM backup_log WHERE user_id=?").bind(userId),
          env.DB.prepare("DELETE FROM account_recovery_codes WHERE user_id=?").bind(userId),
          env.DB.prepare("DELETE FROM sessions WHERE user_id=?").bind(userId),
          env.DB.prepare("DELETE FROM app_users WHERE id=?").bind(userId)
        ]);
        return json({
          ok: true,
          accountDeleted: true,
          cloudDataDeleted: true,
          message: "The BizFlow cloud account, sessions, cloud backup, payment records and document verification records were deleted. Local offline data on this device was not changed."
        });
      }

      if (path === "/documents/verification" && request.method === "POST") {
        const body = await request.json().catch(() => ({}));
        const result = await issueDocumentVerification(env, session.user_id, body, request.url);
        return json(result.body, result.status);
      }

      if (path === "/documents/verification/revoke" && request.method === "POST") {
        const body = await request.json().catch(() => ({}));
        const result = await revokeDocumentVerification(env, session.user_id, body);
        return json(result.body, result.status);
      }

      if (path === "/account/email/request" && request.method === "POST") {
        const body = await request.json();
        const email = normalizeEmail(body.email);
        if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email) || email.length > 254) {
          return json({ ok: false, error: "Enter a valid email address." }, 400);
        }
        if (!env.RESEND_API_KEY || !env.BIZFLOW_EMAIL_FROM) {
          return json({ ok: false, error: "Email verification is not configured yet. Owner must configure RESEND_API_KEY and BIZFLOW_EMAIL_FROM." }, 503);
        }
        const existing = await env.DB.prepare("SELECT id FROM app_users WHERE lower(email)=? AND id<>?")
          .bind(email, session.user_id).first();
        if (existing) return json({ ok: false, error: "That email address is already linked to another account." }, 409);
        const otp = String(crypto.getRandomValues(new Uint32Array(1))[0] % 1000000).padStart(6, "0");
        const expires = Date.now() + 10 * 60 * 1000;
        await env.DB.prepare("UPDATE app_users SET email=?,email_verified_at_ms=NULL,email_verification_code_hash=?,email_verification_expires_at_ms=?,email_verification_attempts=0 WHERE id=?")
          .bind(email, await sha256Hex(otp), expires, session.user_id).run();
        try {
          await sendResendEmail(env, {
            to: [email],
            subject: "BizFlow ERP email verification code",
            text: "Your BizFlow ERP verification code is " + otp + ". It expires in 10 minutes. If you did not request this, ignore this email."
          });
        } catch {
          return json({ ok: false, error: "Verification email could not be sent. Check the email service configuration and try again." }, 502);
        }
        return json({ ok: true, message: "Verification code sent. It expires in 10 minutes." });
      }

      if (path === "/backup" && request.method === "POST") {
        const account = await env.DB.prepare(
          "SELECT u.id,u.email,u.email_verified_at_ms,u.last_email_backup_at_ms,d.data_json FROM app_users u LEFT JOIN app_data d ON d.user_id=u.id WHERE u.id=?"
        ).bind(session.user_id).first();
        if (!account?.email || !account.email_verified_at_ms) {
          return json({ ok: false, error: "Verify your account email before requesting an email backup." }, 403);
        }
        if (!account.data_json) return json({ ok: false, error: "No cloud backup is saved yet. Press Sync Now before emailing the cloud copy." }, 404);
        try {
          const result = await sendAccountBackup(env, account, Date.now(), true);
          if (!result.sent && result.reason === "cooldown") {
            return json({ ok: false, error: "An email backup was sent recently. Please wait 15 minutes before requesting another." }, 429);
          }
          if (!result.sent && result.reason === "backup_not_found") {
            return json({ ok: false, error: "The saved cloud copy does not contain a restorable Android backup. Press Sync Now and try again." }, 404);
          }
          return json({ ok: true, message: "Cloud backup email sent to your verified account address." });
        } catch {
          return json({ ok: false, error: "Cloud backup email could not be sent. Check the email service configuration and try again." }, 502);
        }
      }

      if (path === "/account/email/verify" && request.method === "POST") {
        const body = await request.json();
        const code = String(body.code || "").trim();
        if (!/^\d{6}$/.test(code)) return json({ ok: false, error: "Enter the six-digit verification code." }, 400);
        const user = await env.DB.prepare("SELECT email,email_verification_code_hash,email_verification_expires_at_ms,email_verification_attempts FROM app_users WHERE id=?")
          .bind(session.user_id).first();
        if (Number(user?.email_verification_attempts || 0) >= 5) return json({ ok: false, error: "Too many incorrect attempts. Request a new verification code." }, 429);
        if (!user?.email || !user.email_verification_code_hash || Number(user.email_verification_expires_at_ms || 0) < Date.now()) {
          return json({ ok: false, error: "Verification code is invalid or expired." }, 400);
        }
        if (!(await constantTimeHexEqual(await sha256Hex(code), user.email_verification_code_hash))) {
          await env.DB.prepare("UPDATE app_users SET email_verification_attempts=COALESCE(email_verification_attempts,0)+1 WHERE id=?").bind(session.user_id).run();
          return json({ ok: false, error: "Verification code is invalid or expired." }, 400);
        }
        await env.DB.prepare("UPDATE app_users SET email_verified_at_ms=?,email_verification_code_hash=NULL,email_verification_expires_at_ms=NULL,email_verification_attempts=0 WHERE id=?")
          .bind(Date.now(), session.user_id).run();
        return json({ ok: true, emailVerified: true });
      }

      if (path === "/admin/overview" && request.method === "GET") {
        if (!(await ownerAdmin(session, env))) return json({ ok: false, error: "Verified owner administrator access required." }, 403);
        const [users, payments, premium] = await Promise.all([
          env.DB.prepare("SELECT COUNT(*) AS n FROM app_users").first(),
          env.DB.prepare("SELECT COUNT(*) AS n FROM payment_requests WHERE status='pending'").first(),
          env.DB.prepare("SELECT COUNT(*) AS n FROM app_subscriptions WHERE plan='premium' AND status IN ('trial','active')").first()
        ]);
        return json({ ok: true, overview: { totalAccounts: Number(users?.n || 0), pendingPayments: Number(payments?.n || 0), activePremium: Number(premium?.n || 0) } });
      }

      if (path === "/admin/users" && request.method === "GET") {
        if (!(await ownerAdmin(session, env))) return json({ ok: false, error: "Verified owner administrator access required." }, 403);
        const rows = await env.DB.prepare(
          "SELECT u.id,u.username,u.email,u.email_verified_at_ms,u.premium_code,s.plan,s.status,s.trial_used,s.trial_started_at_ms,s.trial_ends_at_ms,s.premium_until_ms FROM app_users u LEFT JOIN app_subscriptions s ON s.user_id=u.id ORDER BY u.rowid ASC LIMIT 500"
        ).all();
        return json({ ok: true, users: rows.results || [] });
      }

      if (path === "/admin/businesses" && request.method === "GET") {
        if (!(await ownerAdmin(session, env))) return json({ ok: false, error: "Verified owner administrator access required." }, 403);
        const rows = await env.DB.prepare(
          "SELECT u.id AS owner_user_id,u.username AS owner_username,d.data_json FROM app_users u LEFT JOIN app_data d ON d.user_id=u.id ORDER BY u.rowid ASC LIMIT 500"
        ).all();
        const businesses = (rows.results || []).map(row => {
          let profiles = [];
          try {
            const backupJson = row.data_json ? extractAndroidBackupJson(row.data_json) : null;
            const backup = backupJson ? JSON.parse(backupJson) : {};
            if (Array.isArray(backup.businessProfiles)) profiles = backup.businessProfiles;
            else if (backup.businessProfile && typeof backup.businessProfile === "object") profiles = [backup.businessProfile];
          } catch { profiles = []; }
          return {
            owner_user_id: row.owner_user_id,
            owner_username: row.owner_username,
            businesses: profiles.map(profile => ({
              id: String(profile.id ?? profile.businessId ?? "1"),
              businessName: String(profile.businessName || "Unnamed business"),
              phone: String(profile.phone || ""),
              email: String(profile.email || ""),
              currencyCode: String(profile.currencyCode || "LKR")
            }))
          };
        });
        return json({ ok: true, businesses });
      }

      if (path === "/admin/audit" && request.method === "GET") {
        if (!(await ownerAdmin(session, env))) return json({ ok: false, error: "Verified owner administrator access required." }, 403);
        const rows = await env.DB.prepare(
          "SELECT a.id,a.action,a.target_user_id,a.target_payment_id,a.details_json,a.created_at_ms,u.username AS actor_username FROM admin_action_audit a LEFT JOIN app_users u ON u.id=a.actor_user_id ORDER BY a.created_at_ms DESC LIMIT 200"
        ).all();
        return json({ ok: true, events: rows.results || [] });
      }

      const premiumCodeMatch = path.match(/^\/admin\/users\/([0-9a-f-]+)\/premium-code\/regenerate$/i);
      if (premiumCodeMatch && request.method === "POST") {
        if (!(await ownerAdmin(session, env))) return json({ ok: false, error: "Verified owner administrator access required." }, 403);
        const targetUserId = premiumCodeMatch[1];
        const target = await env.DB.prepare("SELECT id,premium_code FROM app_users WHERE id=?").bind(targetUserId).first();
        if (!target) return json({ ok: false, error: "Customer account not found." }, 404);
        const code = await createPremiumCode(env.DB);
        const now = Date.now();
        await env.DB.batch([
          env.DB.prepare("UPDATE app_users SET premium_code=? WHERE id=?").bind(code, targetUserId),
          env.DB.prepare("INSERT INTO admin_action_audit(id,actor_user_id,action,target_user_id,target_payment_id,details_json,created_at_ms) VALUES(?,?,?,?,?,?,?)")
            .bind(crypto.randomUUID(), session.user_id, "premium_code_regenerated", targetUserId, null,
              JSON.stringify({previousCodeExists: !!target.premium_code}), now)
        ]);
        return json({ ok: true, premiumCode: code });
      }

      const premiumMatch = path.match(/^\/admin\/users\/([0-9a-f-]+)\/premium\/(activate|deactivate)$/i);
      if (premiumMatch && request.method === "POST") {
        if (!(await ownerAdmin(session, env))) return json({ ok: false, error: "Verified owner administrator access required." }, 403);
        const [, targetUserId, action] = premiumMatch;
        const target = await env.DB.prepare("SELECT id FROM app_users WHERE id=?").bind(targetUserId).first();
        if (!target) return json({ ok: false, error: "Customer account not found." }, 404);
        const now = Date.now();
        await subscriptionRow(env.DB, targetUserId, now);
        const nextStatus = action === "activate" ? "active" : "free";
        const update = action === "activate"
          ? env.DB.prepare("UPDATE app_subscriptions SET plan='premium',status='active',trial_used=1,premium_until_ms=NULL,updated_at_ms=? WHERE user_id=?").bind(now, targetUserId)
          : env.DB.prepare("UPDATE app_subscriptions SET plan='free',status='free',premium_until_ms=NULL,updated_at_ms=? WHERE user_id=?").bind(now, targetUserId);
        await env.DB.batch([
          update,
          env.DB.prepare("INSERT INTO admin_action_audit(id,actor_user_id,action,target_user_id,target_payment_id,details_json,created_at_ms) VALUES(?,?,?,?,?,?,?)")
            .bind(crypto.randomUUID(), session.user_id, action === "activate" ? "premium_activated" : "premium_deactivated", targetUserId, null, JSON.stringify({status:nextStatus}), now)
        ]);
        return json({ ok: true, status: nextStatus });
      }

      const trialResetMatch = path.match(/^\/admin\/users\/([0-9a-f-]+)\/trial\/reset$/i);
      if (trialResetMatch && request.method === "POST") {
        if (!(await ownerAdmin(session, env))) return json({ ok: false, error: "Verified owner administrator access required." }, 403);
        const targetUserId = trialResetMatch[1];
        const target = await env.DB.prepare("SELECT id FROM app_users WHERE id=?").bind(targetUserId).first();
        if (!target) return json({ ok: false, error: "Customer account not found." }, 404);
        const now = Date.now();
        await subscriptionRow(env.DB, targetUserId, now);
        await env.DB.batch([
          env.DB.prepare("UPDATE app_subscriptions SET plan='free',status='free',trial_used=0,trial_started_at_ms=NULL,trial_ends_at_ms=NULL,updated_at_ms=? WHERE user_id=?").bind(now, targetUserId),
          env.DB.prepare("INSERT INTO admin_action_audit(id,actor_user_id,action,target_user_id,target_payment_id,details_json,created_at_ms) VALUES(?,?,?,?,?,?,?)")
            .bind(crypto.randomUUID(), session.user_id, "trial_eligibility_reset", targetUserId, null, JSON.stringify({trialUsed:false}), now)
        ]);
        return json({ ok: true, status: "free", trialAvailable: true });
      }

      if (path === "/admin/payments" && request.method === "GET") {
        if (!(await ownerAdmin(session, env))) return json({ ok: false, error: "Verified owner administrator access required." }, 403);
        const rows = await env.DB.prepare(
          "SELECT id,user_id,plan,billing_period,amount_lkr,currency,payer_name,transfer_reference,payment_date,status,created_at_ms FROM payment_requests ORDER BY created_at_ms ASC LIMIT 500"
        ).all();
        return json({ ok: true, requests: rows.results || [] });
      }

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
          "SELECT plan,status,trial_started_at_ms,trial_ends_at_ms,trial_used,premium_until_ms FROM app_subscriptions WHERE user_id=?"
        ).bind(session.user_id).first();
        const current = snapshot(row, now);
        if (current.status !== "trial" && current.status !== "active") {
          return json({ ok: false, error: "The Premium trial has already been used or is no longer available.", subscription: current }, 409);
        }
        return json({ ok: true, subscription: current });
      }


      // Manual bank-transfer payment requests. Premium is activated only by an
      // authenticated owner/admin after independently confirming bank settlement.
      if (path === "/payments/request" && request.method === "POST") {
        const body = await request.json();
        const plan = String(body.plan || "");
        const billingPeriod = ["monthly", "two_months", "three_months", "annual"].includes(plan) ? plan : "";
        if (!billingPeriod) return json({ ok: false, error: "Choose monthly, 2-month, 3-month, or annual Premium billing." }, 400);
        const transferReference = String(body.transferReference || "").trim();
        const payerName = String(body.payerName || "").trim();
        const paymentDate = String(body.paymentDate || "").trim();
        if (transferReference.length < 4 || transferReference.length > 80 ||
            !/^[A-Za-z0-9 ._\/-]+$/.test(transferReference)) {
          return json({ ok: false, error: "Enter a valid bank transfer reference." }, 400);
        }
        if (payerName.length < 2 || payerName.length > 100 ||
            !/^\d{4}-\d{2}-\d{2}$/.test(paymentDate)) {
          return json({ ok: false, error: "Enter the payer name and payment date." }, 400);
        }
        // Final owner-approved list prices. No first-100-customer promotion applies.
        const amountLkr = ({ monthly: 1000, two_months: 2000, three_months: 3000, annual: 10000 })[billingPeriod];
        const id = crypto.randomUUID();
        try {
          await env.DB.prepare(
            "INSERT INTO payment_requests(id,user_id,plan,billing_period,amount_lkr,currency,payer_name,transfer_reference,payment_date,status,created_at_ms,updated_at_ms) VALUES(?,?,'premium',?,?, 'LKR',?,?,?,'pending',?,?)"
          ).bind(id, session.user_id, billingPeriod, amountLkr, payerName, transferReference, paymentDate, Date.now(), Date.now()).run();
        } catch {
          return json({ ok: false, error: "This transfer reference has already been submitted. Contact support if this is an error." }, 409);
        }
        return json({ ok: true, request: { id, status: "pending", amountLkr, currency: "LKR", billingPeriod } }, 201);
      }

      if (path === "/payments/requests" && request.method === "GET") {
        const rows = await env.DB.prepare(
          "SELECT id,plan,billing_period,amount_lkr,currency,payer_name,transfer_reference,payment_date,status,created_at_ms,updated_at_ms,decision_note FROM payment_requests WHERE user_id=? ORDER BY created_at_ms DESC LIMIT 30"
        ).bind(session.user_id).all();
        return json({ ok: true, requests: rows.results || [] });
      }

      if (path === "/admin/payments" && request.method === "GET") {
        if (!(await ownerAdmin(session, env))) return json({ ok: false, error: "Verified owner administrator access required." }, 403);
        const rows = await env.DB.prepare(
          "SELECT id,user_id,plan,billing_period,amount_lkr,currency,payer_name,transfer_reference,payment_date,status,created_at_ms FROM payment_requests ORDER BY created_at_ms ASC LIMIT 100"
        ).all();
        return json({ ok: true, requests: rows.results || [] });
      }

      const reviewMatch = path.match(/^\/admin\/payments\/([0-9a-f-]+)\/(approve|reject)$/i);
      if (reviewMatch && request.method === "POST") {
        if (!(await ownerAdmin(session, env))) return json({ ok: false, error: "Verified owner administrator access required." }, 403);
        const [, requestId, decision] = reviewMatch;
        const body = await request.json().catch(() => ({}));
        const note = String(body.note || "").trim().slice(0, 500);
        const now = Date.now();
        if (decision === "approve") {
          const payment = await env.DB.prepare(
            "SELECT user_id,billing_period,amount_lkr,status FROM payment_requests WHERE id=?"
          ).bind(requestId).first();
          if (!payment) return json({ ok: false, error: "Payment request not found." }, 404);
          if (payment.status !== "pending") return json({ ok: false, error: "This request has already been reviewed." }, 409);
          await env.DB.batch([
            env.DB.prepare("UPDATE payment_requests SET status='approved',reviewer_user_id=?,decision_note=?,updated_at_ms=? WHERE id=? AND status='pending'")
              .bind(session.user_id, note, now, requestId),
            env.DB.prepare("INSERT OR IGNORE INTO app_subscriptions(user_id,plan,status,trial_used,updated_at_ms) SELECT user_id,'premium','active',1,? FROM payment_requests WHERE id=? AND status='approved'")
              .bind(now, requestId),
            env.DB.prepare("UPDATE app_subscriptions SET plan='premium',status='active',trial_used=1,premium_until_ms=COALESCE(MAX(premium_until_ms,?),?)+CASE (SELECT billing_period FROM payment_requests WHERE id=? AND status='approved') WHEN 'annual' THEN 31536000000 WHEN 'three_months' THEN 7776000000 WHEN 'two_months' THEN 5184000000 ELSE 2592000000 END,updated_at_ms=? WHERE user_id=(SELECT user_id FROM payment_requests WHERE id=? AND status='approved')")
              .bind(now, now, requestId, now, requestId),
            env.DB.prepare("INSERT INTO admin_action_audit(id,actor_user_id,action,target_user_id,target_payment_id,details_json,created_at_ms) SELECT ?,?,'payment_approved',user_id,id,?,? FROM payment_requests WHERE id=? AND status='approved'")
              .bind(crypto.randomUUID(), session.user_id, JSON.stringify({billingPeriod:payment.billing_period,amountLkr:payment.amount_lkr}), now, requestId)
          ]);
          const reviewed = await env.DB.prepare("SELECT status FROM payment_requests WHERE id=?").bind(requestId).first();
          if (reviewed?.status !== "approved") return json({ ok: false, error: "Payment approval could not be completed." }, 409);
          return json({ ok: true, status: "approved" });
        }
        const result = await env.DB.batch([
          env.DB.prepare("UPDATE payment_requests SET status='rejected',reviewer_user_id=?,decision_note=?,updated_at_ms=? WHERE id=? AND status='pending'")
            .bind(session.user_id, note, now, requestId),
          env.DB.prepare("INSERT INTO admin_action_audit(id,actor_user_id,action,target_user_id,target_payment_id,details_json,created_at_ms) SELECT ?,?,'payment_rejected',user_id,id,?,? FROM payment_requests WHERE id=? AND status='rejected'")
            .bind(crypto.randomUUID(), session.user_id, JSON.stringify({note}), now, requestId)
        ]);
        if (!result[0]?.meta?.changes) return json({ ok: false, error: "Request not found or already reviewed." }, 409);
        return json({ ok: true, status: "rejected" });
      }



      if (path === "/owner/tracker/mcp-token" && request.method === "POST") {
        if (!(await ownerAdmin(session, env))) return json({ ok: false, error: "Verified owner administrator access required." }, 403);
        const owner = await env.DB.prepare("SELECT email FROM app_users WHERE id=?").bind(session.user_id).first();
        const email = normalizeEmail(owner?.email);
        const token = "bft_" + hex(crypto.getRandomValues(new Uint8Array(32)));
        const now = Date.now();
        await env.DB.prepare("UPDATE tracker_api_tokens SET revoked_at_ms=? WHERE owner_email=? AND revoked_at_ms IS NULL").bind(now, email).run();
        await env.DB.prepare("INSERT INTO tracker_api_tokens(id,owner_email,token_hash,created_at_ms,revoked_at_ms) VALUES(?,?,?,?,NULL)")
          .bind(crypto.randomUUID(), email, await sha256Hex(token), now).run();
        return json({ ok: true, token, warning: "Copy this token now. It is shown only once. Store it only in the ChatGPT connection's authentication settings." });
      }

      if (path === "/owner/tracker/mcp-token" && request.method === "DELETE") {
        if (!(await ownerAdmin(session, env))) return json({ ok: false, error: "Verified owner administrator access required." }, 403);
        const owner = await env.DB.prepare("SELECT email FROM app_users WHERE id=?").bind(session.user_id).first();
        await env.DB.prepare("UPDATE tracker_api_tokens SET revoked_at_ms=? WHERE owner_email=? AND revoked_at_ms IS NULL")
          .bind(Date.now(), normalizeEmail(owner?.email)).run();
        return json({ ok: true, revoked: true });
      }

      // Owner-only shared development tracker API. All mutations are audited.
      if (path === "/owner/tracker/summary" && request.method === "GET") {
        if (!(await ownerAdmin(session, env))) return json({ ok: false, error: "Verified owner administrator access required." }, 403);
        const rows = await env.DB.prepare("SELECT status,COUNT(*) AS total FROM tracker_tasks GROUP BY status").all();
        const counts = { pending: 0, in_progress: 0, blocked: 0, verification: 0, completed: 0 };
        for (const row of (rows.results || [])) if (Object.hasOwn(counts, row.status)) counts[row.status] = Number(row.total || 0);
        const total = Object.values(counts).reduce((sum, value) => sum + value, 0);
        return json({ ok: true, summary: { total, counts, completedPercent: total ? Math.round(counts.completed * 100 / total) : 0 } });
      }

      if (path === "/owner/tracker/tasks" && request.method === "GET") {
        if (!(await ownerAdmin(session, env))) return json({ ok: false, error: "Verified owner administrator access required." }, 403);
        const status = url.searchParams.get("status");
        const allowed = new Set(["pending", "in_progress", "blocked", "verification", "completed"]);
        const rows = status && allowed.has(status)
          ? await env.DB.prepare("SELECT id,title,description,category,status,updated_at_ms,verification_json FROM tracker_tasks WHERE status=? ORDER BY sort_order,id").bind(status).all()
          : await env.DB.prepare("SELECT id,title,description,category,status,updated_at_ms,verification_json FROM tracker_tasks ORDER BY sort_order,id").all();
        return json({ ok: true, tasks: rows.results || [] });
      }

      const trackerTaskMatch = path.match(/^\/owner\/tracker\/tasks\/([a-z0-9-]+)(?:\/(start|notes|status|verification))?$/i);
      if (trackerTaskMatch && request.method === "GET" && !trackerTaskMatch[2]) {
        if (!(await ownerAdmin(session, env))) return json({ ok: false, error: "Verified owner administrator access required." }, 403);
        const task = await env.DB.prepare("SELECT * FROM tracker_tasks WHERE id=?").bind(trackerTaskMatch[1]).first();
        if (!task) return json({ ok: false, error: "Task not found." }, 404);
        const events = await env.DB.prepare("SELECT id,actor_email,event_type,previous_status,new_status,note,evidence_json,created_at_ms FROM tracker_task_events WHERE task_id=? ORDER BY created_at_ms DESC LIMIT 100").bind(task.id).all();
        return json({ ok: true, task, events: events.results || [] });
      }

      if (trackerTaskMatch && request.method === "POST" && trackerTaskMatch[2]) {
        if (!(await ownerAdmin(session, env))) return json({ ok: false, error: "Verified owner administrator access required." }, 403);
        const taskId = trackerTaskMatch[1], action = trackerTaskMatch[2];
        const task = await env.DB.prepare("SELECT id,status FROM tracker_tasks WHERE id=?").bind(taskId).first();
        if (!task) return json({ ok: false, error: "Task not found." }, 404);
        const body = await request.json().catch(() => ({}));
        const note = String(body.note || "").trim().slice(0, 1000);
        const actor = normalizeEmail((await env.DB.prepare("SELECT email FROM app_users WHERE id=?").bind(session.user_id).first())?.email);
        const now = Date.now();
        let nextStatus = task.status, eventType = action, evidenceJson = null;

        if (action === "start") {
          if (task.status === "completed") return json({ ok: false, error: "Completed tasks cannot be restarted." }, 409);
          nextStatus = "in_progress";
        } else if (action === "notes") {
          if (!note) return json({ ok: false, error: "A note is required." }, 400);
        } else if (action === "status") {
          const requested = String(body.status || "");
          if (!["pending", "in_progress", "blocked", "verification"].includes(requested)) {
            return json({ ok: false, error: "Manual status must be pending, in_progress, blocked, or verification. Completion requires verified evidence." }, 400);
          }
          if (!note) return json({ ok: false, error: "A note is required for manual status changes." }, 400);
          nextStatus = requested;
        } else if (action === "verification") {
          const conclusion = String(body.conclusion || "");
          const commitSha = String(body.commitSha || "").trim();
          const runUrl = String(body.runUrl || "").trim();
          const testSummary = String(body.testSummary || "").trim().slice(0, 1000);
          if (!["success", "failure", "cancelled", "skipped"].includes(conclusion) || !/^[a-f0-9]{40}$/i.test(commitSha)) {
            return json({ ok: false, error: "Provide a valid workflow conclusion and 40-character commit SHA." }, 400);
          }
          if (task.status !== "verification") return json({ ok: false, error: "Move the task to verification before submitting evidence." }, 409);
          // Evidence submitted through this endpoint is recorded, not trusted as CI proof.
          // A later signed GitHub webhook is required to mark the task completed.
          nextStatus = conclusion === "success" ? "verification" : "blocked";
          evidenceJson = JSON.stringify({ conclusion, commitSha, runUrl: /^https:\/\//.test(runUrl) ? runUrl.slice(0, 500) : "", testSummary, verifiedAtMillis: now });
        }

        await env.DB.batch([
          env.DB.prepare("UPDATE tracker_tasks SET status=?,updated_at_ms=?,verification_json=CASE WHEN ? IS NULL THEN verification_json ELSE ? END WHERE id=?")
            .bind(nextStatus, now, evidenceJson, evidenceJson, taskId),
          env.DB.prepare("INSERT INTO tracker_task_events(id,task_id,actor_email,event_type,previous_status,new_status,note,evidence_json,created_at_ms) VALUES(?,?,?,?,?,?,?,?,?)")
            .bind(crypto.randomUUID(), taskId, actor, eventType, task.status, nextStatus, note || null, evidenceJson, now)
        ]);
        return json({ ok: true, taskId, status: nextStatus, updatedAtMillis: now });
      }

      if (path === "/data" && request.method === "GET") {
        const row = await env.DB.prepare("SELECT data_json,updated_at FROM app_data WHERE user_id=?")
          .bind(session.user_id).first();
        return json({ ok: true, data: row ? JSON.parse(row.data_json) : null, updatedAt: row?.updated_at || null });
      }

      if (path === "/data" && request.method === "PUT") {
        const body = await request.json();
        if (!body.data || typeof body.data !== "object" || Array.isArray(body.data)) return json({ ok: false, error: "Invalid data payload." }, 400);
        const hasBackupPayload = Object.prototype.hasOwnProperty.call(body.data, "androidAppBackup") ||
          Object.prototype.hasOwnProperty.call(body.data, "appIdentifier");
        if (hasBackupPayload && !extractAndroidBackupJson(JSON.stringify(body.data))) {
          return json({ ok: false, error: "This backup does not belong to the BizFlow app edition or is invalid." }, 400);
        }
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
  },

  async scheduled(controller, env, context) {
    context.waitUntil(sendDailyEmailBackups(env));
  }
};
