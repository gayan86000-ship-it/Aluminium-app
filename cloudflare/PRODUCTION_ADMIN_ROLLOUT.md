# BizFlow ERP Production — Owner Admin and Billing Status

Last evidence review: 2027-01-02. This document describes the deployed BizFlow Production Worker and its current D1 schema, not a proposed rollout.

## Deployed service

- Worker: `bizflow-erp-production-api`
- URL: `https://bizflow-erp-production-api.gayan86000.workers.dev`
- D1: `bizflow-erp-production`
- The Worker is bound to the isolated BizFlow Production D1 database through `DB`.
- The deployed Worker source includes verified-owner endpoints for account overview, users, businesses, audit history, Premium code regeneration, Premium activation/deactivation, trial reset, payment review and the shared development tracker.
- The production D1 contains the owner-tracker tables and 14 seeded task records. All 14 were pending at the time of the read-only audit; no tracker events or MCP tokens were present.

## Owner authorization

Only `gayan86000@gmail.com` is the BizFlow Owner Admin email. The Worker checks the authenticated session's database account email and `email_verified_at_ms`; client-side roles and usernames are not trusted.

**Current blocker:** the latest read-only Production D1 audit found two temporary `prod-ci-*` accounts, two sessions and two synthetic backup records, but zero accounts with an email address and zero verified Owner Admin accounts. These are CI test artifacts, not a real owner account. Do not link either test account to the Owner email. The Owner Admin must register a real BizFlow account using the designated email and complete email OTP verification before Owner Admin access can succeed. The two test accounts remain pending explicit cleanup approval; no Production rows were deleted. Do not bypass email verification or change account identity directly in SQL.

## Production schema blocker

The deployed Production Worker contains the four-period payment route and uses `app_subscriptions.premium_until_ms` in the admin/payment SQL, but its current `/subscription` snapshot does not yet read or enforce paid expiry. A branch-only fix now adds server-time expiry enforcement and is awaiting CI; it has not been deployed. The current Production D1 schema is older:

- `payment_requests.billing_period` allows only `monthly` and `annual`; two-month and three-month inserts will fail the database CHECK constraint.
- `app_subscriptions` does not yet contain `premium_until_ms`; the Owner Admin users query and payment-approval expiry update will fail against this schema.
- Existing Production `payment_requests` rows: 0 at audit time. Existing subscription rows: 0. No customer payment records were rewritten during this review.

The Staging D1 schema already contains all four billing periods, `review_decision_id`, and `premium_until_ms`.

## Prepared repair — not applied

A Production-only migration has been added at:

`cloudflare/production-migrations/0001_repair_subscription_billing_schema.sql`

It rebuilds the legacy payment table while preserving existing payment IDs, amounts, transfer references, review state and timestamps, and adds the missing subscription expiry column. Its matching SQLite migration test verifies data preservation and all four final billing periods.

- Apply this migration only to `bizflow-erp-production`, after creating and verifying a D1 backup.
- Do not apply it to Staging; Staging already has the target schema.
- Do not run the older `0010_premium_billing_periods.sql` against the current Production schema: it assumes a `review_decision_id` column that the legacy Production table does not have.
- The repair has not been applied to Production. No Production database write or Worker deployment was performed as part of this audit.

## Endpoints present in the deployed Worker

- `GET /admin/overview`, `GET /admin/users`, `GET /admin/businesses`, `GET /admin/audit`
- `POST /admin/users/{id}/premium-code/regenerate`
- `POST /admin/users/{id}/premium/activate` or `/deactivate`
- `POST /admin/users/{id}/trial/reset`
- `GET /admin/payments`, `POST /admin/payments/{id}/approve` or `/reject`
- Owner-only tracker task, summary, evidence and MCP-token endpoints

## Cross-edition backup isolation

The deployed Production Worker still has a legacy fallback that can accept an `AlawalaAluminiumBackup` identifier when reading saved cloud backups for business listing, QR verification and email backup. That is not acceptable for the separate BizFlow and Alawala apps.

The development branch now requires `BizFlowERPBackup` for both wrapped and direct backup payloads in the Staging and Production BizFlow Workers. Tests now verify that Alawala backup payloads are rejected. This fix is branch-only and has not been deployed. Until the fix is deployed after CI and regression checks, do not treat Production cross-edition backup isolation as complete.

## Email status

The Production Worker has `RESEND_API_KEY` configured and `BIZFLOW_EMAIL_FROM` set to `BizFlow ERP <onboarding@resend.dev>`. Resend documents that this shared sender can deliver only to the Resend account owner's email address; it is not suitable for arbitrary customer email addresses. A verified sending domain or a different provider/sender integration is required for customer OTP, recovery and backup emails. No successful end-to-end OTP or backup-email receipt was verified in this audit. Do not mark email delivery complete until a controlled message is received at the intended mailbox.

## Safe next steps

1. Finish CI and run the Production migration test.
2. Create and verify a Production D1 backup.
3. Apply the tested Production-only schema repair and read back the resulting schema and preserved row counts.
4. Link the existing BizFlow cloud account to `gayan86000@gmail.com`, complete OTP verification, and test owner-only access.
5. Test a controlled two-month and three-month payment request and a full owner approval/expiry cycle.
6. Verify account recovery and email backup by receiving the actual messages and restoring a test backup.
7. Only after every required test passes, proceed with the separately authorized Production rollout. Do not merge to `main` or publish a GitHub release as part of this workflow.
