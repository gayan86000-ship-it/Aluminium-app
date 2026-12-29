# BizFlow ERP — Free and Premium subscription foundation

## Product rules

- **Free (forever):** one business, customers, invoices, quotations, basic finance, basic dashboard/reports and manual backup.
- **Premium trial:** one 7-day trial per cloud account. The user starts it explicitly; no card is requested and no automatic payment occurs at expiry.
- **Premium:** multi-business, inventory, purchases, project costing, employee/payroll, asset management, advanced report exports, automated cloud backup, team roles and advanced analytics.
- The trial belongs to the cloud account (not an individual business) and runs for seven exact 24-hour periods using server UTC time. When it ends, effective access returns to Free. Never delete, overwrite, or silently hide any existing Premium-created records. If an account already has multiple businesses, preserve every business and all its data; keep existing records available for viewing and export, and restrict only creating additional businesses or using new Premium-only tools.
- Prices, billing provider and automatic renewals are intentionally not enabled in this phase.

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
- Staging account registration is enabled only for this staging hostname in the Android app. It does not change or create accounts on the production API.
- The staging Worker is a separate deployment and does not change the existing `alawala-aluminium-api` Worker.

## API contract

After the existing Worker validates its bearer token:

- `GET /subscription` — returns the authoritative subscription snapshot and server timestamp.
- `POST /register` — creates an isolated staging test account and starts a cloud session. Username must be 4–32 safe characters and password at least 12 characters.
- `POST /trial/start` — atomically starts the unused 7-day trial. Repeated requests do not extend the end date. Returns HTTP 409 if the trial was already used.
- A Free account keeps its Free features after trial expiry. An expired trial is not restarted.

The implementation module is `subscription-api.js`; the additive D1 migration is `migrations/0002_subscriptions.sql`. The Worker integration point is documented at the top of that module.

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
