/**
 * Authenticated subscription endpoints for the Alawala/BizFlow Cloudflare Worker.
 *
 * Integration point: call after the existing bearer-session lookup succeeds:
 *   const subscriptionResponse = await handleSubscriptionRequest({
 *     request, env, userId: session.user_id, path
 *   });
 *   if (subscriptionResponse) return subscriptionResponse;
 *
 * Apply migrations/0002_subscriptions.sql to a STAGING D1 database first.
 * This module does not deploy itself and must not be wired to Production until verified.
 */
const TRIAL_DAYS = 7;
const TRIAL_MS = TRIAL_DAYS * 24 * 60 * 60 * 1000;

function json(body, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store"
    }
  });
}

async function ensureSubscriptionRow(db, userId, now) {
  await db.prepare(
    "INSERT OR IGNORE INTO app_subscriptions (user_id, plan, status, trial_used, updated_at_ms) VALUES (?, 'free', 'free', 0, ?)"
  ).bind(userId, now).run();
}

function toSnapshot(row, now) {
  const trialActive = row.status === "trial" &&
    row.plan === "premium" &&
    Number.isFinite(row.trial_ends_at_ms) &&
    now < Number(row.trial_ends_at_ms);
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

export async function handleSubscriptionRequest({ request, env, userId, path }) {
  if (!env?.DB || !userId) return json({ error: "Subscription service unavailable." }, 503);
  const method = request.method;
  if (path !== "/subscription" && path !== "/trial/start") return null;
  if (path === "/subscription" && method !== "GET") {
    return json({ error: "Method not allowed." }, 405);
  }
  if (path === "/trial/start" && method !== "POST") {
    return json({ error: "Method not allowed." }, 405);
  }

  const now = Date.now();
  try {
    await ensureSubscriptionRow(env.DB, userId, now);

    if (path === "/trial/start") {
      const trialEndsAt = now + TRIAL_MS;
      // Conditional update makes trial activation one-time even with repeated requests.
      await env.DB.prepare(
        "UPDATE app_subscriptions SET plan='premium', status='trial', trial_started_at_ms=?, trial_ends_at_ms=?, trial_used=1, updated_at_ms=? WHERE user_id=? AND trial_used=0 AND status='free'"
      ).bind(now, trialEndsAt, now, userId).run();
    }

    const row = await env.DB.prepare(
      "SELECT plan, status, trial_started_at_ms, trial_ends_at_ms, trial_used FROM app_subscriptions WHERE user_id=?"
    ).bind(userId).first();

    if (!row) return json({ error: "Subscription record not found." }, 404);
    const snapshot = toSnapshot(row, now);

    if (path === "/trial/start" && snapshot.status !== "trial") {
      if (snapshot.status === "active") return json({ ok: true, subscription: snapshot });
      return json({
        ok: false,
        error: "The Premium trial has already been used or is no longer available.",
        subscription: snapshot
      }, 409);
    }

    return json({ ok: true, subscription: snapshot });
  } catch (error) {
    return json({ error: "Could not read subscription status.", detail: String(error?.message || error) }, 500);
  }
}

export const subscriptionTrialDurationMillis = TRIAL_MS;
