# BizFlow ERP — Free and Premium subscription foundation

## Product rules

- **Free (forever):** one business; up to 20 invoices per calendar year and 20 quotations per calendar year, counted separately; customers, basic finance, dashboard and PDF reports; manual backup; no WhatsApp Share.
- **Premium trial:** one 7-day all-feature trial per cloud account. The user starts it explicitly; no card is requested and no automatic payment occurs at expiry.
- **Premium:** multi-business, inventory, purchases, project costing, employee/payroll, asset management, JPG/CSV advanced report exports, automated cloud backup, team roles and advanced analytics. Existing Free PDF report access remains available.
- **Supported app languages:** Sinhala, English and Tamil only.
- **Supported currencies:** USD, LKR and INR only. Indian currency formatting must support Indian digit grouping (for example, 12,34,567.89).
- The trial belongs to the cloud account (not an individual business) and runs for seven exact 24-hour periods using server UTC time. When it ends, effective access returns to Free. Never delete, overwrite, or silently hide any existing Premium-created records. If an account already has multiple businesses, preserve every business and all its data; keep existing records available for viewing and export, and restrict only creating additional businesses or using new Premium-only tools.
- **Final Premium list prices:** monthly LKR 1,000; two months LKR 2,000; three months LKR 3,000; annual LKR 10,000.
- The first-100-customer LKR 499 promotion is withdrawn and must not appear in app UI, APIs, payment records, or marketing copy.
- These prices are final owner decisions. Do not change them unless the owner explicitly provides a new instruction.
- **Payment method:** bank transfer with owner/admin approval. Do not enable PayHere, automatic charges, or automatic renewals.
- Prices are product decisions and may be displayed in the app, but checkout/payment processing must remain manual until a secure payment workflow is implemented and tested.

## Security and data protection

- Trial start and expiry are based on Cloudflare server time, not the Android device clock.
- The mobile app must treat Premium as unavailable unless the API returns `serverVerified: true`.
- The authenticated API derives `userId` from the existing bearer session. Never accept a user ID supplied in the request body.
- The D1 migration is additive and preserves `app_users`, `app_data`, `sessions`, and all business data.
- Apply the migration to a staging D1 database first. Do not run it against Production as part of this branch work.
- Do not deploy the Worker or activate billing until staging tests, backup/restore checks, privacy/terms, prices and payment-provider selection are complete.

## Isolated staging environment

- Staging Worker: `https://bizflow-erp-staging-api.gayan86000.workers.dev`
- Staging D1 database: `bizflow-erp-staging`
- The staging Worker has its own empty D1 database. It is not bound to the existing Alawala production database.
- To test from the Android development build, set the Cloud API URL in Settings to the staging Worker URL and save it. The app then shows **Create Staging Test Account**; use a new test username and a password of at least 12 characters.
- Account registration is enabled only when the Android app is connected to one of the exact official BizFlow staging or production API hostnames. Each environment uses its own database; use staging for test accounts and production for live accounts.
- The staging Worker is a separate deployment and does not change the existing `alawala-aluminium-api` Worker.

## API contract

After the existing Worker validates its bearer token:

- `GET /subscription` — returns the authoritative subscription snapshot and server timestamp.
- `POST /register` — creates an account in the selected BizFlow environment and starts a cloud session. Username must be 4–32 safe characters and password at least 12 characters.
- `POST /trial/start` — atomically starts the unused 7-day trial. Repeated requests do not extend the end date. Returns HTTP 409 if the trial was already used.
- A Free account keeps its Free features after trial expiry. An expired trial is not restarted.

The implementation module is `subscription-api.js`; the additive D1 migration is `migrations/0002_subscriptions.sql`. The Worker integration point is documented at the top of that module.


## Owner Admin Panel and verified email access

- Only this exact, verified email address can access owner administration: `gayan86000@gmail.com`.
- Owner access is checked by the Worker against the authenticated session's database user record and its verified email timestamp. A username, client-side flag, or legacy `BIZFLOW_ADMIN_USER_IDS` value is not sufficient.
- Customers cannot query the admin users list, Premium codes, account controls, or payment queue. These endpoints return HTTP 403 unless the server confirms the verified BizFlow Owner Admin email.
- Every newly registered cloud account receives a unique `BFP-<16 hex characters>` Premium reference code. It is returned only by the owner-only admin users endpoint. It is not a login credential or a customer-facing password.
- The verified owner can review bank-transfer requests, approve/reject payments, and activate/deactivate Premium for a selected account from Settings → Owner Admin.
- An owner must connect their cloud account, request a verification email, enter the six-digit code, and then check Owner Admin access.

### Staging setup still required

1. Apply `migrations/0004_owner_admin_email_verification.sql` to the isolated `bizflow-erp-staging` D1 database only. It adds nullable columns and indexes; it does not delete or rewrite existing account, session, or business data.
2. Configure Worker secrets/vars `RESEND_API_KEY` and `BIZFLOW_EMAIL_FROM` for the staging Worker. The sender must be verified with Resend. Never commit the API key to Git.
3. Deploy the Worker only after explicit approval. Until the migration and email sender configuration are applied to staging, email verification and admin access cannot operate against the live staging API.
4. Verify the Owner Admin email by logging in with its own cloud account and completing the email OTP flow. The email must match exactly one of the the allowlisted Owner Admin email.
5. Run the staging Worker tests and Android build before considering any Production rollout. No Production database or Worker is changed by this branch.

### New owner/admin endpoints

- `POST /account/email/request` — sends a six-digit, 10-minute verification code to the signed-in account's email address.
- `POST /account/email/verify` — verifies the code for the signed-in account.
- `GET /admin/overview` — owner-only account/payment/Premium counts.
- `GET /admin/users` — owner-only customer list and Premium reference codes.
- `GET /admin/payments` — owner-only bank transfer queue.
- `POST /admin/payments/{id}/approve` or `/reject` — owner-only payment review.
- `POST /admin/users/{id}/premium/activate` or `/deactivate` — owner-only manual Premium control.

## Android feature gating status

- Free users can still open and read existing employee/payroll history, inventory, projects, purchases, job costs, reminders and asset records.
- Free users cannot create or edit additional businesses, change payroll records, record attendance/advances, mutate inventory/projects/purchases/job costs/reminders/assets, or export advanced PDF/JPG/CSV reports.
- Existing records are not deleted when the trial ends. Business switching and read access to previously created businesses remain available.
- The Android client advances the last verified server time using the device's monotonic elapsed clock, so changing the wall-clock date does not extend an active trial. A fresh app session requires a fresh server verification.
- Until the existing `alawala-aluminium-api` is explicitly migrated, the Android app keeps legacy feature access on that exact API URL. The new Free/Premium restrictions activate there only after it returns a verified subscription snapshot. The separate staging API applies the new restrictions immediately. This prevents the branch build from unexpectedly locking existing Alawala users before the production backend migration is approved.
- These Android UI/ViewModel checks are a first client-side enforcement layer. Before enabling paid subscriptions for public customers, every cloud-side write/sync endpoint must also validate the account entitlement; local-only data cannot be protected against a modified client APK by UI checks alone.

## Feature access matrix

| Feature | Free | Premium |
|---|---:|---:|
| One business | Yes | Yes |
| Customers, invoices, quotations | Yes | Yes |
| Basic finance and dashboard | Yes | Yes |
| Basic reports and manual backup | Yes | Yes |
| Multiple businesses | — | Yes |
| Inventory and purchases | — | Yes |
| Project costing | — | Yes |
| Employee and payroll tools | — | Yes |
| Asset management | — | Yes |
| Advanced JPG/PDF/CSV reports | — | Yes |
| Automated cloud backup | — | Yes |
| Team roles and advanced analytics | — | Yes |
