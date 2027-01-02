# BizFlow ERP Production Service — Verified Status

Last evidence review: 2027-01-02. This is an evidence-based status record; it is not an instruction to deploy or migrate Production immediately.

## Isolated Production resources

- Worker: `bizflow-erp-production-api`
- HTTPS endpoint: `https://bizflow-erp-production-api.gayan86000.workers.dev`
- D1 database: `bizflow-erp-production`
- D1 database ID: `09f5e7c2-d058-4fb1-bcb6-9417bf95c203`
- Worker binding: `DB` → the BizFlow Production D1 database.
- Worker environment: Production.
- The Worker is separate from Alawala Aluminium resources and BizFlow Staging.
- The Production D1 schema contains the owner-only tracker tables and 14 seeded project-task records. These are project metadata, not customer/business records.

## Android endpoint configuration

The BizFlow product flavor in `app/build.gradle.kts` currently sets `DEFAULT_BACKEND_URL` to the BizFlow Production Worker URL above. The Alawala flavor continues to use its separate Alawala API URL.

This confirms the endpoint configured for newly built BizFlow APKs from this branch. It does not independently prove which endpoint an already-installed APK on a phone is currently using; verify the app's saved API setting and account environment before making that claim.

## Production data and identity isolation

The Production Worker is bound to the separate BizFlow Production D1 database. The read-only audit found two temporary `prod-ci-*` accounts, two sessions and two saved synthetic smoke-test backups left by cancelled/failed CI runs. These are CI artifacts, not customer accounts; neither is linked to the Owner Admin email. The D1 cleanup write was blocked by the safety gate, so the two test accounts remain pending cleanup. A new always-run cleanup step is now in the workflow to prevent future leftovers. No customer/business records were modified during the audit.

Alawala Aluminium business identity, its legacy database and its API remain separate. Do not copy Alawala customer, invoice, business-profile or backup records into BizFlow.

## Current Production blockers

1. **Subscription schema mismatch:** the deployed Production Worker supports monthly, two-month, three-month and annual Premium billing, but the Production D1 `payment_requests` constraint still permits only monthly and annual. The Production `app_subscriptions` table is missing `premium_until_ms`. This breaks two-/three-month payment inserts and the Owner Admin payment approval/expiry path. The deployed `/subscription` endpoint also does not yet enforce paid expiry; the fix is committed on the development branch and awaits CI before any deployment.
2. **Owner account not linked:** the Production account currently has no email and no verified email timestamp. Owner Admin access is limited to the verified `gayan86000@gmail.com` account and is not yet provisioned.
3. **Email delivery blocked for customer recipients:** Production currently uses `BizFlow ERP <onboarding@resend.dev>`. Resend states this test sender can deliver only to the Resend account owner's email address, not arbitrary customers. A verified sender domain or another email provider/sender integration is required. The user's cost constraint means a no-domain alternative must be evaluated before enabling customer email. No successful customer OTP/recovery/backup delivery is verified.
4. **Cross-edition backup isolation:** the deployed Production Worker still accepts a legacy Alawala backup identifier in cloud-backup extraction. The development branch now rejects all backup payloads unless `appIdentifier` is `BizFlowERPBackup`, with Staging and Production tests; this protection is not deployed yet.
5. **Android device endpoint not independently confirmed:** the branch build default points to Production, but the installed device's saved endpoint must be checked separately.

## Prepared schema repair

The Production-only SQL repair is:

`cloudflare/production-migrations/0001_repair_subscription_billing_schema.sql`

It safely rebuilds the legacy payment table with all four billing periods, preserves existing payment rows, and adds `premium_until_ms`. A matching SQLite migration test validates the legacy schema and preservation of existing values.

The repair has **not** been applied to Production. Before applying it:
- finish the branch CI tests;
- create and verify a Production D1 backup;
- apply only to the BizFlow Production database;
- read back the schema and row counts;
- verify payment request creation and owner approval/expiry against a controlled test account.

Do not apply this Production-only repair to Staging; Staging already has the correct four-period and expiry schema. Do not run the older `0010_premium_billing_periods.sql` against the current Production schema because its copy statement expects a legacy column that Production does not have.

## Account lifecycle and data safety

The deployed Worker source includes:
- password recovery using a one-time six-digit code;
- account deletion requiring the current password;
- deletion of the account's cloud data, sessions, backups, subscription, payment, recovery and QR-verification records;
- preservation of local offline Android data after cloud account deletion.

The code paths are present, but recovery-email receipt and full user-facing account-deletion smoke tests still need end-to-end verification.

## Rollout safety

- Do not deploy Worker changes or apply the Production schema repair until the migration test and backup checks pass.
- Do not merge this branch to `main`.
- Do not publish a GitHub release.
- Google Play publication/readiness work is not part of this project.
- Production rollout remains gated on schema repair, verified Owner Admin access, live email receipt, tenant-isolation tests, backup/restore tests, and full Android regression evidence.
