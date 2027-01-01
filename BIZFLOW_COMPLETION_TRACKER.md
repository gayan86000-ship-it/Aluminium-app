# BizFlow ERP — Completion Tracker

> Working branch: `feature/bizflow-nextgen-foundation`  
> Safety: do not merge to `main` or publish an APK/Play release without separate explicit approval. Cloudflare Worker deployments require explicit user authorization; the BizFlow Staging and Production API Workers have now been deployed under prior authorization. Preserve Alawala Aluminium business ID 1, `alawala_aluminium.db`, and all existing customer/business/document data.

## Status definitions
- [x] Implemented and verified by repository evidence / tests / CI.
- [~] Partially implemented; remaining work is listed.
- [ ] Not yet completed or not yet verified.
- [!] Blocked by an external setup, credential, or approval.

A feature is not marked complete merely because code exists. Build, relevant tests, and integration behaviour must be checked. When a change is pushed, GitHub Actions results should be used to update the verification status. Manual status changes must retain a note and date.

## Completed / verified foundations
- [x] BizFlow app branding and base logo.
- [x] SAP Fiori-inspired base palette and initial grouped navigation.
- [x] Language selection restricted to the approved Sinhala, English and Tamil options; full UI translations remain incomplete.
- [x] Currency selection control in business profile; global calculation/report propagation remains incomplete.
- [x] Core account registration/login/session foundations.
- [x] Multi-business foundation and separation work on the feature branch; full isolation audit and regression verification remain required.
- [x] Subscription API foundations and bank-transfer payment workflow foundations.
- [x] Owner Admin allowlist is restricted to the single canonical email `gayan86000@gmail.com` in BizFlow Staging, Production, and Tracker MCP source.
- [x] Owner Admin email OTP and Premium reference-code generation implementation.
- [x] Owner Admin APIs and Android settings UI foundations.
- [x] Owner Admin-related Android build and validation workflows passed for commit 60475043853791de307d67f32c3160e1531920cb.

## Partially implemented — finish and verify
- [~] Full SAP-style responsive screens and consistent navigation across phone/tablet/desktop.
- [~] Dashboard cards, charts, visual hierarchy, and business-specific summaries.
- [~] Multi-language translations across every screen and report.
- [~] Currency formatting and calculations across invoices, quotations, finance, and reports.
- [~] Invoice and quotation workflows, numbering, compact item rows, PDF/JPG output.
- [~] Customer/supplier ledgers, receipts, payments, and balances.
- [~] Finance, expenses, profit/loss, cash flow, and financial statements.
- [~] Reports, year filters, separate report calculations, and export permissions.
- [~] Backup/restore and email/cloud backup reliability.
- [~] Reminder and notification workflows.
- [~] Subscription screens, trial expiry, plan enforcement, and payment approval integration.
- [~] Owner Admin Panel end-to-end operation after staging setup.

## Pending implementation / verification
- [ ] Complete all invoice and quotation screens and validation.
- [ ] Complete customer and supplier account history and statements.
- [ ] Complete finance and expense workflows and financial reports.
- [ ] Complete all SAP-style screen layouts, mobile responsive behaviour, and navigation states.
- [ ] Complete dashboard charts using real business-scoped data (never demo or mixed-tenant data).
- [x] Add Android Owner-only Development Tracker UI with shared tasks, progress summary, start/resume, note-required verification handoff, one-time MCP token copy, endpoint copy, and token revocation (CI validation pending).
- [x] Additive shared task/status D1 schema and stable task catalogue applied to the isolated Staging and Production D1 databases; owner-verified Tracker MCP Worker deployed. Signed GitHub Actions evidence ingestion and complete app-to-tracker sync remain pending.
- [x] Add a separate authenticated Tracker MCP server with scoped hashed/revocable token support; the Worker is deployed to Cloudflare Production and bound to the Production D1 database. ChatGPT custom-connector availability remains account-plan dependent.
- [ ] Add signed server-side GitHub Actions status sync; MCP-submitted evidence is not trusted and cannot complete a task.
- [!] Connect ChatGPT custom MCP only after confirming an eligible account/workspace. Current OpenAI Help Center lists Business and Enterprise/Edu; this ChatGPT account is on Free and cannot connect this custom server directly.
- [ ] Add automatic tracker refresh on opening and manual refresh, plus an App-to-ChatGPT task-specific handoff.
- [ ] Complete language translation coverage and currency propagation.
- [ ] Complete data isolation tests for every list, detail, search, export, report, backup, and sync operation.
- [ ] Complete backup/restore, migration, and existing-data preservation tests.
- [ ] Complete end-to-end and regression testing on Android devices.
- [ ] Final release candidate build and APK install/upgrade validation.

## External blockers
- [x] Applied migrations 0004-0006 to isolated `bizflow-erp-staging` D1 (the database had zero user accounts, app-data rows, or sessions before migration).
- [!] Configure `RESEND_API_KEY` and `BIZFLOW_EMAIL_FROM` as Cloudflare Worker secrets/vars; use a verified sender. Never paste secrets into chat or commit them.
- [x] Deployed `bizflow-erp-staging-api` to the Staging D1 database and `bizflow-erp-production-api` plus `bizflow-tracker-mcp` to the Production D1 database. Original D1 and secret bindings were preserved; post-deployment smoke tests remain pending.
- [!] Configure `RESEND_API_KEY` and `BIZFLOW_EMAIL_FROM` in the staging API Worker; owner email OTP is unavailable until this is done.
- [!] Register and verify one of the two owner accounts, then mint a one-time MCP token through the app.
- [x] Cloudflare BizFlow Production API deployment was explicitly authorized and performed. APK release, main-branch merge, and Play Store submission remain separately gated.

## Subscription rules supplied by the owner
- 7-day trial with all features.
- Free plan: 20 invoices per calendar year and 20 quotations per calendar year, counted separately.
- Free reports: PDF only; no JPG export and no WhatsApp Share.
- Reset annual document limits on January 1; never delete existing documents or business data.
- **Final Premium prices (owner instruction 2027-01-02):** LKR 1,000 monthly; LKR 2,000 for two months; LKR 3,000 for three months; LKR 10,000 annually. First-100 LKR 499 promotion withdrawn. Do not change without a new explicit owner instruction.
- Bank transfer followed by manual Admin approval; no PayHere or automatic charge.

## Automation and manual update rules
1. The tracker must distinguish implementation from verification. A successful build alone does not prove feature completion.
2. GitHub Actions can automatically update build/test verification after a push. Feature status should only move to completed when the relevant checks pass and required integration evidence exists.
3. Manual changes require an owner/admin action and should record who changed it, when, and a short note.
4. Tracker data must be owner-only and must not be visible to ordinary BizFlow customer accounts.
5. Keep this file as the source checklist until the in-app tracker is implemented. Update it with each verified milestone; do not claim it is automatically synced yet.

## Dual Tracker integration plan

- [ ] Integration architecture documented in `docs/DUAL_TRACKER_INTEGRATION.md`.
- [ ] Shared task API, D1 migration, Android Tracker UI, ChatGPT bridge, and GitHub verification sync remain pending until implemented and tested.
- [ ] Do not describe App/ChatGPT synchronization as active until the bridge is deployed, connected, and a full round-trip test succeeds.


## 2026-12-31 — Full application audit checklist

- [x] Repository and app-wide source audit continued on `feature/bizflow-nextgen-foundation` through commit `c2ee88c184b849a62e2c99f61bcc66170c2916d3`: reviewed Android auth/registration policy, owner allowlists, subscription pricing, backup/restore tenant checks, Cloudflare Workers, tests and current CI.
- [x] Added detailed phased audit checklist in `BIZFLOW_FULL_APP_AUDIT_CHECKLIST.md` and tracking issue [#9](https://github.com/gayan86000-ship-it/Aluminium-app/issues/9).
- [x] Refresh stale `BIZFLOW_DATA_ISOLATION_AUDIT.md` against current Room entities and repository usage; the refreshed report distinguishes scoped app paths from legacy unscoped DAO APIs reserved/used by backup and restore. Full caller-by-caller isolation tests remain open.
- [ ] Complete runtime end-to-end tests on real devices; repository review alone is not runtime verification.
- [ ] Resolve all P0 data-safety, tenant-isolation, migration, backup/restore, cloud authorization and Google Play blockers.
- [ ] Complete P1 workflows: sales documents, customer/supplier ledgers, finance/banking, inventory/purchasing/barcodes/QR, operations/payroll/assets, reports, settings/localization and subscriptions.
- [x] Final Premium pricing decision recorded consistently: LKR 1,000/month, LKR 2,000/2 months, LKR 3,000/3 months, LKR 10,000/year; first-100 LKR 499 promotion removed. Android and Worker pricing tests updated; CI verification pending.

Audit evidence: current Room schema version 8; existing package/database identifiers remain intact. Most current business-owned entities have `businessId`, but unscoped DAO methods and broad deletes still exist and require caller-by-caller review. Manifest currently lacks CAMERA permission; CameraX dependencies are listed but commented out in app dependencies. Stock barcode data entry is only an initial milestone; camera scanning/labels are pending. Purchases are not a separate PO lifecycle. Bank account UI is not a true multi-account ledger/reconciliation. In-app legal content exists, but public privacy policy/account deletion/Play compliance remain open. CI was still in progress at audit time; no success claimed.

Safety: source changes remain on `feature/bizflow-nextgen-foundation`; no `main` change, merge, APK release or Play Store submission was performed. Cloudflare Worker deployments were separately authorized and completed.


## 2026-12-31 — P0 tenant-delete hardening

- [x] Added business-scoped invoice deletion DAO method requiring both invoice ID and active business ID.
- [x] Added business-scoped quotation deletion DAO method requiring both quotation ID and active business ID.
- [x] Updated repository delete workflows to call the scoped methods after verifying active-business ownership.
- [x] Refreshed `BIZFLOW_DATA_ISOLATION_AUDIT.md`: corrected stale entity inventory (all persisted business-owned entities currently include `businessId`) and documented remaining unscoped DAO/backup/restore risks.
- [ ] Await GitHub Actions validation and APK build on the exact current branch head; no CI result is recorded for the new changes until those runs complete.
- [ ] Continue the broader P0 audit: classify every unscoped DAO API/caller, enforce all parent-child ownership invariants, and add cross-business integration tests.
- [ ] Continue backup/restore malformed-input, multi-business round-trip and interrupted-restore tests.

Current source revision: `c2ee88c184b849a62e2c99f61bcc66170c2916d3` on `feature/bizflow-nextgen-foundation`. No `main` merge or APK/Play release has occurred.


## 2026-12-31 — P0 DAO and restore validation regression coverage

- [x] Removed unused unscoped per-record lookup/delete methods from the audited customer, invoice, quotation, employee, attendance, finance and business-operations DAO surface.
- [x] Replaced financial-position per-record deletion with a query requiring both record ID and business ID.
- [x] Added tests for invoice, quotation and financial-position cross-business delete isolation.
- [x] Exposed the restore integrity validator at module-internal visibility for focused tests (not a public app API).
- [x] Added restore validator tests rejecting a child invoice item assigned to another business and rejecting a backup without the original Alawala business profile ID 1.
- [ ] GitHub Actions validation and APK build for bddee6ccc160dd8165d17e0b36f65d25597cc798 are running; wait for both exact-head results before claiming these tests pass.
- [ ] Continue broader read/update/search/export/sync isolation tests and real-device restore round trips.

Current source-level caveat: unscoped all-record DAO reads remain necessary for the all-business backup export; bulk delete-all methods remain for validated full restore. They must stay inaccessible from ordinary active-business workflows. No merge, Production deployment or release.


## 2026-12-31 — Barcode scanner and restore regression CI milestone

- [x] CameraX + ML Kit scanner UI implemented with permission rationale, torch support, scan debounce, cleanup and manual fallback.
- [x] Stock screen supports scanning to create an item and scanning to find an existing item by barcode/SKU; manual entry remains available.
- [x] Sinhala and Tamil scanner labels added; camera hardware is optional.
- [x] Added cross-business deletion regression tests for invoices, quotations and financial positions.
- [x] Added restore validation/integration regression tests for cross-business child references and preservation of existing Alawala data when restore validation fails.
- [x] Exact-head validation run `52892358933` and APK run `52892358925` passed on `0dec38cfb61c18081664b612f2a1b13d81b68365`; unit tests passed. APK artifact upload succeeded; release publication step was skipped.
- [ ] Physical Android camera scanning test remains outstanding.
- [ ] Inventory ledger, warehouses, barcode label printing/sharing, Invoice/Quotation/PO scanner integration, PO lifecycle/partial receiving, signed QR verification, proper bank-account ledger and bank reconciliation remain open.

No main-branch changes, merge, Production deployment or release was performed.


## 2026-12-31 — Bank reconciliation and document QR security design

- [x] Added a design baseline for real multi-account bank ledger, statement import, duplicate detection, bank matching and auditable reconciliation close.
- [x] Added secure document QR design for Invoice/Quotation/PO using opaque tokens, server-side signing/revocation/rate limits and minimal public verification fields.
- [ ] Bank account/reconciliation implementation and live QR verification endpoint remain incomplete; design documentation is not implementation evidence.
- [ ] Validation passed on the preceding documentation commit; APK build compiled but unit tests hit Maven Central HTTP 429 fetching Robolectric artifact. Failed-job retry requested; exact latest-head CI still pending.


## 2026-12-31 — CI confirmation and banking audit follow-up

- [x] Latest exact-head validation run `52897205564` and APK build run `52897205547` both passed on commit `09e11c6cf3eaa74b3b2f16afd6f526248eda7ea2`.
- [x] Earlier transient Maven Central HTTP 429 test dependency failure was cleared by the successful retry; do not retain it as a current blocker.
- [~] Bank Accounts UI is currently a generic financial-position record, not a multi-account ledger. Proper bank accounts, account-linked transactions, statement import, reconciliation matching and auditable close remain unimplemented.
- [ ] Audit manifest permission use (`REQUEST_INSTALL_PACKAGES`, CAMERA, notifications) and align actual app behaviour with Google Play declarations before submission.
- [ ] Continue additive, business-scoped Room schema and backup/restore/sync design before bank ledger implementation; preserve schema history and all existing Alawala data.

No merge, main-branch changes, Production deployment or release.


## 2026-12-31 — Android permission minimisation

- [x] Removed unused `REQUEST_INSTALL_PACKAGES` from the app manifest after reviewing the source tree; no app-side package installation flow was found.
- [x] CAMERA remains for the barcode scanner and POST_NOTIFICATIONS remains for reminders; their runtime and Play Data Safety implications still need device/release review.
- [ ] Exact-head CI and merged-manifest review are pending for the permission change.


## 2026-12-31 — Invoice/Quotation barcode integration

- [x] Invoice and Quotation editors now expose Scan Stock for line items.
- [x] Lookup uses active-business-scoped inventory; matching barcode/SKU fills item description, unit and sale price.
- [x] No match leaves manual item entry available and displays localized guidance.
- [ ] CI for latest source revision and physical-device camera workflow tests pending.
- [ ] This is item selection only; it does not deduct stock or create stock movements. Sales posting/stock ledger rules remain separate work.


## 2026-12-31 — Stock ledger milestone

- [x] Added active-business Stock Ledger screen.
- [x] New opening balances and quantity edits create auditable inventory movements transactionally.
- [x] Room schema version advanced from 8 to 9 with a carry-forward migration for existing positive stock balances.
- [x] Sinhala/Tamil translations added.
- [ ] CI and upgrade verification pending; physical device validation pending.
- [ ] Purchase Order lifecycle and Goods Receiving are still not implemented.


## 2026-12-31 — Secure document QR Android integration

- [x] Add authenticated QR issuance/revocation and public verification client operations.
- [x] Add Invoice/Quotation PDF and JPG QR rendering.
- [x] Add Purchase Order PDF/JPG export and QR share actions.
- [x] Add in-app camera scanning and public QR verification screen with manual URL fallback.
- [x] Upload fresh backup before first QR issuance; store the returned verification URL encrypted with Android Keystore and refresh on document revision.
- [x] Keep offline PDF/JPG export working without QR when cloud services are unavailable.
- [x] Exclude device-bound cloud session/QR secrets from Android backup/device transfer.
- [ ] Exact-head Android build and unit tests; staging E2E and physical device scans for Invoice, Quotation and Purchase Order.
- [ ] Real user-owned staging documents and QR print/scan workflow.

## 2026-12-31 — Account registration and fresh-install safety

- [x] Add cloud account sign-up UI with username/password/confirmation validation.
- [x] Add production Worker registration endpoint source with PBKDF2 password hash, canonical usernames, IP-based throttling, Free subscription and session creation; registration tests added.
- [x] Android registration is enabled only for the exact official BizFlow Staging and Production API hosts; Production Worker registration endpoint is deployed.
- [x] Keep local offline use available without a cloud account; cloud sync/backup and server QR require a cloud account.
- [x] Fresh installs now seed a neutral "My Business" profile instead of Alawala Aluminium contact details; existing profiles and Alawala Business ID 1 remain unchanged.
- [ ] Verify live Production registration, account recovery/deletion and email verification end-to-end; the Worker registration endpoint is deployed, but sender delivery is not yet confirmed.
- [ ] Public Privacy Policy URL, account deletion, password recovery, public signup review and Google Play Data Safety/Billing compliance remain open.

## 2026-12-31 — Full-app audit release blockers

- [ ] Confirm separate BizFlow ERP package/application identity. Current application ID remains the legacy Alawala package; do not change it in place because existing install/update identity must be preserved.
- [ ] Complete remaining tenant isolation, backup/restore, sync conflict, physical-device, accessibility and report calculation audits recorded in BIZFLOW_FULL_APP_AUDIT_CHECKLIST.md.
- [ ] Do not merge to `main`, publish an APK/GitHub release or submit to Play until exact-head CI, real-device tests, privacy/legal gates and separate release authorization pass. Further Production deployments still require explicit authorization.


## 2026-12-31 — Dual-flavor exact-head CI verification

- [x] Exact-head validation workflow run [52947637873](https://github.com/gayan86000-ship-it/Aluminium-app/actions/runs/52947637873) completed successfully on commit `88a86b319b879ef6817d2f682037ab780fc12749`.
- [x] Exact-head Android build workflow run [52947637874](https://github.com/gayan86000-ship-it/Aluminium-app/actions/runs/52947637874) completed successfully on the same commit.
- [x] Validation job completed Cloudflare Worker syntax checks, subscription API tests, deployed staging QR end-to-end tests, Android debug APK build, and unit tests successfully.
- [x] Build job completed Android APK build, unit tests, and artifact upload successfully; release publication was skipped.
- [x] Confirmed downloadable CI artifact `BizFlow-APK`, artifact ID `18323520290`, from build run 52947637874. This is a CI artifact, not a Play Store release.
- [x] Confirmed Gradle product flavors preserve Alawala package `com.aistudio.alawalaaluminium.mzkqrw.migrated` and give BizFlow its own package `com.bizflow.erp`.
- [ ] Live Android installation, account registration/login/session restore, offline continuation, side-by-side app installation and existing Alawala upgrade/data-preservation tests remain outstanding.
- [ ] Production BizFlow Worker/D1 are deployed. Remaining release blockers include live email verification, privacy policy, account deletion/recovery smoke tests, full tenant-isolation audit, finance posting integration, physical-device tests and Google Play compliance.
- [x] No merge to `main`, GitHub/APK release publication or Play Store submission was performed. Cloudflare Worker deployment was separately authorized and completed.


## 2026-12-31 — Manual Finance/Bank workflow and reversible statement matching

- [x] Confirmed bank ledger entries and Finance transactions remain separate; no bank transaction is automatically posted to Finance.
- [x] Bank statement rows continue to require explicit user matching before reconciliation can close.
- [x] Added tenant-scoped undo for a manual bank-statement-to-bank-ledger match; undo only clears the selected statement row's match and does not change either ledger entry.
- [x] Added UI guidance that Finance/Bank records are separate and reconciliation is user-controlled.
- [x] Added Sinhala and Tamil translations for the manual matching guidance and Undo match action.
- [x] Added regression coverage for undoing a manual match and preventing another business from undoing it.
- [ ] Exact-head Android build and validation are running for commit `fe06646bed0c4c7d181aa6bf5bb47b5465c7945b`.
- [ ] This implements reversible manual matching in the bank ledger. A separate explicit Finance-transaction-to-bank-transaction matching register is not yet implemented; no automatic Finance posting is enabled.


## 2026-12-31 — Account lifecycle and production provisioning

- [x] Server-side password recovery and cloud account deletion endpoints added.
- [x] Android password recovery gate and Settings deletion confirmation wired to the BizFlow-only ViewModel path.
- [x] Production Worker and D1 provisioned separately from staging and Alawala; production database is empty and has no migrated customer data.
- [ ] Production email sender and live HTTP smoke tests are pending.
- [ ] Full tenant isolation matrix and real-device tests remain release blockers.
- [ ] Current source revision: `c2ee88c184b849a62e2c99f61bcc66170c2916d3`; exact-head Android Gradle build/unit tests and post-deployment E2E smoke checks pending.
