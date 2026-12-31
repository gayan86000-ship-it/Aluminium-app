# BizFlow ERP production service

## Isolated production resources

- Worker: `bizflow-erp-production-api`
- HTTPS endpoint: https://bizflow-erp-production-api.gayan86000.workers.dev
- Worker deployment: `4b0f9639b0184406a1a1f42281b58ab6`
- D1 database: `bizflow-erp-production`
- D1 database ID: `09f5e7c2-d058-4fb1-bcb6-9417bf95c203`
- Primary placement: APAC; read replication: automatic.
- Worker binding: `DB` -> the production D1 database.
- Worker environment marker: `BIZFLOW_ENV=production`.
- Development tracker routes are explicitly disabled in the production Worker.

The production D1 schema was bootstrapped from the isolated BizFlow staging schema, excluding the development tracker tables and their indexes. No staging customer rows, Alawala records, payment rows, sessions or backups were copied. The production database contains the BizFlow account, session, app-data, subscription, payment, QR-verification, login-attempt and account-recovery table structures only.

## Account lifecycle

The Worker source includes:
- Password recovery by one-time six-digit code sent only to an already verified account email.
- 15-minute code expiry, five failed-code attempts, per-IP request throttling, one-time code use and session rotation after successful reset.
- Authenticated account deletion requiring the current password.
- Deletion of that account's sessions, cloud backup, email-backup log, subscription, payment requests, recovery code and document QR verification records.
- Local offline Android data is deliberately not erased by the cloud deletion endpoint.

Migration `0012_account_recovery_and_deletion.sql` creates the recovery-code and request-throttling tables. It is applied to staging and the same schema is present in production.

## Email sender configuration required

Before recovery and email backup can operate in production, configure these Worker settings using a verified sender domain:
- Secret: `RESEND_API_KEY` (or configure the Cloudflare Email binding).
- Secret: `BIZFLOW_RECOVERY_PEPPER` (a long random secret used to protect six-digit recovery codes at rest; if omitted, the Worker uses `RESEND_API_KEY` as the pepper).
- Variable: `BIZFLOW_EMAIL_FROM` (a verified sender, e.g. `BizFlow ERP <no-reply@your-verified-domain>`)

The API key is not stored in GitHub or this document. Until those values are configured, the account recovery endpoint deliberately returns a clear service-not-configured response rather than pretending that an email was sent.

## Rollout safety

- The BizFlow Android flavor is still configured for the isolated staging API. Do not switch its default endpoint to production until the production health, registration/login, cloud sync, account deletion and email recovery smoke tests pass.
- The production Worker and D1 are separate from all Alawala production resources and from BizFlow staging.
- No production customer data has been migrated.
- No GitHub main merge, public APK release or Play Store submission is performed by this provisioning record.
- Before public launch, complete the Privacy Policy/support URLs, verified email sender, app account-deletion UX test, password recovery live-email test, full tenant-isolation test matrix and Play policy review.
