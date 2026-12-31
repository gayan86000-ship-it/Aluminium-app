# BizFlow ERP — Full Application Audit & Completion Checklist

**Audit date:** 2026-12-31  
**Audited branch:** `feature/multi-business-system`  
**Initial audit head:** `bfc8680ec36d9ba4a69b38e423633eadfc0caef3`  
**Latest source review:** `d7de7ccb0007bf14f13263f3be83b99c04a2488c`  
**Scope:** Android application, local database, business workflows, cloud services, subscription rules, exports, security, localization, backups and Google Play readiness.

## Audit status and safety
- [x] Reviewed repository tree, product/roadmap documents, Android manifest and Gradle configuration.
- [x] Reviewed Room entities, DAOs, repositories, backup/restore, sync gateway, entitlement rules, navigation and key screen implementations.
- [x] Reviewed available unit/instrumentation test inventory and GitHub Actions state.
- [ ] Complete interactive testing on real Android phones/tablets and end-to-end workflows.
- [x] Earlier exact-head GitHub Actions validation and APK build passed on `09e11c6cf3eaa74b3b2f16afd6f526248eda7ea2` (2026-12-31); validation run `52897205564` and APK run `52897205547` both completed successfully.
- [x] Exact-head validation run `52920629935` and APK run `52920630362` both passed for `2037b2ffc61d93d83952230d524a7d97b27eb2a1` (2026-12-31). APK artifact `18311910992` (`BizFlow-APK`) was created; this is a CI artifact, not a Play release.
- [x] Refresh `BIZFLOW_DATA_ISOLATION_AUDIT.md` against the current schema and scoped DAO cleanup; broader runtime isolation proof remains open.
- [ ] Verify every checklist item with code, tests and runtime evidence before marking complete.

**Updated evidence (2026-12-31):** Room schema version 11; existing application ID and database name retained. Most business-owned entities carry `businessId`; unscoped all-record reads remain for whole-dataset backup and restore, while every caller still needs an explicit tenant-boundary audit. Camera permission is optional hardware, CameraX and ML Kit are enabled, and the scanner supports runtime permission, rationale, torch where available, one-result debounce and manual fallback; physical-device verification remains open. Stock opening balances and movement ledger are implemented, and barcode lookup is integrated into Invoice/Quotation item entry. Purchase Order, Goods Receipt and Supplier Return screens and repository workflows have been added, including status transitions, partial receiving and stock updates; exact-head CI and dedicated integration tests for these flows remain open. Bank ledger v1 is now implemented additively: business-scoped bank accounts, masked account numbers, manual credit/debit entries, manually entered statement rows, one-to-one exact amount/direction matching, reconciliation snapshots, and backup/restore validation. Grouped matches, audited adjustments, Finance/invoice/supplier payment integration, incremental/conflict-aware bank sync, file-level duplicate-import registry, richer CSV preview and physical-device verification remain open. CSV parser and column-mapping UI are now implemented; exact-head CI verification is pending. Full Android backup JSON currently carries the bank collections to the existing cloud backup namespace; this is not incremental bank-ledger sync. Warehouses and labels remain incomplete. In-app legal text exists, but public privacy policy, account deletion and Play compliance remain open.

## P0 — Data safety, tenant isolation and release blockers
- [ ] Inventory every entity/table and classify business-owned, child-owned, account-owned and global data.
- [ ] Audit every DAO query, insert, update and delete; remove or strictly isolate unscoped methods from customer-facing paths.
- [ ] Enforce active-business ownership for detail screens, search, dropdowns, document numbering, payment links, attendance, payroll, assets, stock, purchases, projects, reminders, reports, exports, backups and sync.
- [ ] Validate parent-child ownership in transactions (invoice↔items/payments, quotation↔items, employee↔attendance, project↔costs, purchase↔items, stock item↔movements).
- [ ] Prevent cross-business ID references and duplicate business-scoped document numbers/barcodes.
- [ ] Add tests proving Business A cannot read, update, delete, attach, export, back up or restore Business B records.
- [ ] Test fresh install and every supported Room migration path, including v7→v8 barcode migration, with realistic existing Alawala records.
- [ ] Verify migration preserves package ID `com.aistudio.alawalaaluminium.mzkqrw.migrated`, database `alawala_aluminium.db`, Alawala business ID 1 and all historical records.
- [ ] Make backup export scope explicit (active business vs all businesses); ensure metadata, relationships and logos are correct for each business.
- [ ] Validate backup JSON fully before restore; reject malformed, duplicate, foreign-tenant and broken parent-child references without partially overwriting data.
- [ ] Test legacy backup compatibility, multi-business round-trip counts, interrupted restore recovery and large backup files.
- [ ] Audit cloud API authentication, authorization, session expiry/revocation, rate limiting, replay protection and tenant scoping on every endpoint.
- [ ] Test sync conflict resolution, concurrent edits, offline queues, retries, idempotency and no cross-tenant overwrite.
- [ ] Protect credentials and tokens using Android secure storage; review PIN hashing, lockout, reset and biometric/device security options.
- [ ] Run dependency, secret, network-security, exported-component, file-provider and permission audits.

## P1 — Core sales and document workflows
- [ ] Invoice create/edit/duplicate/delete/preview/history and automatic numbering are correct per business and financial year.
- [ ] Quotation create/edit/duplicate/delete/convert-to-invoice/history and automatic numbering are correct per business.
- [ ] Validate required fields, dates, quantities, prices, decimals, discounts, tax, rounding and negative/zero values.
- [ ] Keep the requested compact line-item order: Item | area | qty | unit | price | line total; verify on narrow phones and larger screens.
- [ ] Customer selection, new-customer creation, customer balances and document history stay business-scoped.
- [ ] Invoice payment receipts support partial payments, multiple payments, edits/reversals and accurate remaining balances.
- [ ] Add credit notes, refunds, void/cancel flows and audit trail where required; do not silently delete issued financial records.
- [ ] Add a proper receipt/payment voucher and supplier payment voucher workflow.
- [ ] Add QR codes to Invoice, Quotation and Purchase Order print/PDF/JPG; use privacy-safe opaque signed tokens and in-app verification.
- [ ] Ensure QR stays stable across reprints, does not disclose private customer/financial details and handles offline verification.
- [ ] Add business-specific document design for Invoice, Quotation and Reports: templates, colors, font scale, spacing, preview, save/reset.
- [ ] Verify chosen designs render consistently in PDF and JPG, with readable contrast and page breaks.
- [ ] Test long names, Sinhala/Tamil text, many line items, multi-page documents, signatures, logos and bank details.
- [ ] Verify WhatsApp/share sheet behavior, attachment permissions, filenames and message preview; never auto-send.
- [ ] Confirm Free/Premium sharing and export restrictions are enforced in both UI and underlying action paths.

## P1 — Customers, suppliers, finance and banking
- [ ] Customer ledger: invoices, receipts, credits, opening balance, outstanding amount and customer statement.
- [ ] Supplier ledger: purchases, supplier payments, returns, credits, opening balance and supplier statement.
- [ ] Cash account: opening balance, cash receipts/payments, transfers and closing balance reconciliation.
- [x] Implement proper bank-account records (bank, account name, masked account number, branch, currency, opening balance/date, status) with additive Room v10→v11 migration.
- [x] Add a tenant-scoped bank ledger with manual credit/debit entries linked to a specific active-business bank account.
- [x] Add manual statement-row entry and one-to-one matching by account, direction and amount; reject duplicate row keys and double matches.
- [x] Add reconciliation snapshots with book-balance calculation, difference display, zero-difference close rule and open-record update path.
- [x] Include bank accounts, transactions, statement rows and reconciliation snapshots in backup/restore validation and round-trip regression tests (pending exact-head CI confirmation).
- [ ] Link existing invoice receipts, supplier payments and other Finance transactions to specific bank accounts.
- [x] Add CSV statement parser, UTF-8 document picker, delimiter/quoted-field handling, editable column mapping, amount/date validation and duplicate-row prevention before database insertion.
- [ ] Add a statement-file registry and file-level hash to identify duplicate imports with clear import history; add richer data-row preview/editing.
- [ ] Add grouped matching and audited adjustment/reversal workflows.
- [ ] Verify reconciliation workflows on real Android devices and test statement edge cases, precision and concurrent posting.
- [ ] Validate income/expense categories, suggestions, custom categories, recurring entries and attachments.
- [ ] Ensure finance transaction edits/deletes correctly update linked balances and reports.
- [ ] Test P&L, balance sheet, cash flow, receivables, payables, tax and opening-balance calculations against known examples.
- [ ] Verify exactly USD, LKR and INR support, including Indian digit grouping (12,34,567.89), decimal precision and currency symbols.
- [ ] Verify exchange-rate handling is explicit if multi-currency transactions are allowed; never silently mix currencies in totals.

## P1 — Stock, purchasing and barcode/QR
- [ ] Finish barcode field migration, uniqueness and backup/sync coverage for each business.
- [ ] Add offline barcode generation, camera scanning, permission rationale, torch, scan debounce and manual fallback.
- [ ] Support keyboard-wedge USB/Bluetooth scanners and common EAN/UPC/Code 128/Code 39 formats.
- [ ] Add barcode label preview, print/share, SKU, item name and price.
- [ ] Scan to find/select items in Stock, Invoice, Quotation and Purchase Order without cross-business lookup.
- [ ] Implement stock ledger for opening balances, receipts, sales/issues, usage, returns, adjustments and transfers.
- [ ] Calculate on-hand from movements; prevent negative stock unless a documented per-business policy allows it.
- [ ] Add optional warehouses/locations, transfer validation and per-location balances.
- [ ] Add reorder levels, low/out-of-stock alerts, stock valuation, average-cost method and movement history.
- [ ] Add configurable units and safe conversions (pcs, length, area, weight, packs).
- [ ] Add optional batch/serial/expiry tracking where relevant.
- [ ] Implement Purchase Order lifecycle: draft, approved, sent, partially received, received, cancelled.
- [ ] Support partial receiving, rejected/damaged quantities, goods-received notes and supplier returns.
- [ ] Ensure PO receipt creates stock and payable entries exactly once; preserve existing purchase history without double counting.
- [ ] Add stock and purchasing reports with date/item/category/supplier/location filters.

## P1 — Operations, payroll and assets
- [ ] Projects/jobs: customer links, status, milestones, budgets, material usage and job costing.
- [ ] Link stock usage to project/job costs exactly once and prevent negative inventory.
- [ ] Employee records, attendance, overtime, advances, payments and payroll calculations are business-scoped.
- [ ] Validate attendance duplicate prevention, date/time-zone behavior and payroll period boundaries.
- [ ] Confirm country-specific payroll/tax rules are configurable and not presented as legal calculations without validation.
- [ ] Asset register: ownership, purchase date/cost, location, condition, depreciation method, disposals and audit history.
- [ ] Reminders: due date/time, snooze, done, overdue state, notification permission, reboot rescheduling and duplicate alarm handling.
- [ ] Ensure operational modules remain discoverable in the More/Modules area without overcrowding the primary navigation.

## P1 — Reports, dashboard and exports
- [ ] Dashboard totals are calculated from real active-business data only and reconcile with source ledgers.
- [ ] Verify date ranges, month/year boundaries, financial year, timezone, filters and empty states.
- [ ] Add separate report calculations for sales, purchases, profit/loss, cash flow, receivables, payables, stock, projects, payroll, assets and tax.
- [ ] Validate every report against independently calculated sample datasets.
- [ ] PDF export handles all rows and page breaks; JPG export clearly indicates any row limit; CSV exports all rows with correct escaping and UTF-8.
- [ ] Enforce Free PDF-only reports; Premium JPG/CSV only when server-verified entitlement allows.
- [ ] Verify report branding, currency, business logo and design settings are isolated per business.
- [ ] Add loading, empty, error, retry and large-data performance handling.

## P1 — Settings, onboarding, localization and usability
- [ ] First-run onboarding: business name/type, currency, language and optional profile fields with skip paths.
- [ ] Business switcher shows the active business clearly and refreshes every screen/state safely after switching.
- [ ] Verify exactly three supported app languages: Sinhala, English and Tamil; remove unsupported language choices.
- [ ] Complete translations for every screen, dialog, validation message, notification, PDF/JPG and legal page; no mixed-language leftovers.
- [ ] Verify Sinhala/Tamil font shaping, line wrapping, date and number formatting.
- [ ] Consistent SAP Fiori-inspired design across all screens, phone/tablet layouts, bottom navigation, back behavior and keyboard handling.
- [ ] Add global search where useful, contextual help, first-use guidance and clear error messages.
- [ ] Add accessibility checks: screen reader labels, touch target sizes, contrast, font scaling and keyboard navigation.
- [ ] Verify app PIN lock, auto-lock timeout, lock screen privacy and safe PIN change/reset.

## P1 — Backup, account, support and subscriptions
- [ ] Verify manual backup/restore and email backup end-to-end, including attachment/file size, network failure and duplicate backup handling.
- [ ] Verify Google Drive authorization, token expiry/revocation and backup file replacement/recovery.
- [ ] Add backup version migration, checksum/integrity validation, encryption-at-rest policy and clear restore confirmation.
- [ ] Complete account registration, email verification, login, logout, password recovery, session revocation and account deletion.
- [ ] Add account data export and deletion workflow, including cloud data deletion and lawful retention explanation.
- [ ] Verify 7-day all-feature trial uses trusted server time and expires to Free without deleting data.
- [ ] Verify Free limit is 20 invoices/year and 20 quotations/year separately; reset on Jan 1; no WhatsApp share; PDF reports only.
- [ ] Verify Premium prices everywhere: LKR 999/month, first 100 eligible customers LKR 499/month, LKR 10,000/year. Resolve stale conflicting product documentation before launch.
- [ ] Confirm Premium activation only from server-verified owner-approved payment; test pending/approved/rejected/refund/expiry paths.
- [ ] Keep bank-transfer/manual approval as current approved payment model; do not enable a gateway or automatic recurring billing without a separate decision.
- [ ] Add Help & Support, FAQ, issue reporting and owner-approved support contact without exposing private data.
- [ ] Add privacy-conscious diagnostics only after consent, redaction, retention and access controls are defined.

## P0 — Google Play and legal release readiness
- [ ] Publish a public HTTPS Privacy Policy page and make it accessible from Play listing and app.
- [ ] Finalize legal operator identity, address, contact and support channels.
- [ ] Complete Data Safety form from actual SDK/network/data flows; audit every Android permission.
- [ ] Review `REQUEST_INSTALL_PACKAGES` permission necessity and Play policy eligibility; remove if not required.
- [ ] Add camera permission only with a clear scanner feature and runtime consent; explain use and avoid unrelated media access.
- [ ] Implement and test in-app and external account deletion before public account creation.
- [ ] Confirm Play Billing policy for paid digital features and subscription/payment approach before publishing.
- [ ] Complete target audience, content rating, ads declaration, app access/reviewer instructions and store listing.
- [ ] Verify target API, AAB, stable signing, upgrade compatibility, app links/deep links and release build minification/security.
- [ ] Complete internal/closed testing and account-specific Play Console requirements; verify exact tester/device/package constraints.
- [ ] Run Play pre-launch report, crash/ANR review, accessibility and privacy checks.
- [ ] Do not publish or deploy until separately authorized and every release gate is evidenced.

## P2 — Engineering quality and operational readiness
- [ ] Add Room schema export and automated migration tests for all supported versions.
- [ ] Add repository/DAO integration tests for tenant isolation and transactional consistency.
- [ ] Add UI tests for invoice, quotation, customer, finance, stock, PO, reports and backup flows.
- [ ] Add property-based tests for money rounding, quantity conversions, stock ledger and document numbering.
- [ ] Add performance tests for large histories, search, reports, backup and sync.
- [ ] Add crash monitoring, structured redacted logs, correlation IDs and safe user-facing error reporting.
- [ ] Verify offline operation and reconnect recovery for every supported workflow.
- [ ] Verify Android OS versions, low-memory devices, tablet layouts and accessibility settings.
- [ ] Verify CI validation and APK build on the exact final commit; keep artifacts and test reports.
- [ ] Keep roadmap, completion tracker, data-isolation audit, pricing docs and legal checklist consistent with actual owner decisions.

## Audit findings requiring immediate follow-up
1. **Tenant safety:** `businessId` is present on business-owned entities, but `Daos.kt` still contains unscoped whole-table reads and bulk deletes. Some are needed for whole-dataset backup/restore; each caller must be proven to be backup/restore-only, and active-business exports and UI paths must remain scoped. Parent-child ownership and all insert/update paths still need integration coverage.
2. **Barcode readiness:** CAMERA is declared with optional camera hardware; CameraX and ML Kit dependencies are active. Scanner UI, torch/debounce/manual fallback and scan-to-stock/Invoice/Quotation selection exist. Physical-device verification remains open.
3. **Purchasing:** Purchase Order, Goods Receipt and Supplier Return screens/repository workflows now support repeatable multi-line entry/receiving/returns, PO subtotal/discount/tax/total preview, finite-value validation, partial receipts, accepted/rejected quantity caps and cumulative return caps. Regression tests cover multi-line persistence, partial receiving, stock average cost, cross-business references and return limits. Exact-head CI must pass; Android UI instrumentation and physical-device workflow checks remain open. Warehouse transfers, purchase/payable posting verification, duplicate-posting resilience and full backup/restore round-trip evidence remain open.
4. **Inventory:** stock opening-balance movements, signed adjustments and ledger exist; warehouse transfers, location balances, labels and invoice-finalization stock posting remain open.
5. **Banking:** current bank opening-balance UI still stores generic financial-position items; it is not a real multi-account ledger or bank reconciliation system.
6. **Documents:** barcode selection is integrated into Invoice/Quotation item entry, but secure QR verification for Invoice, Quotation and Purchase Order remains unimplemented. User-controlled document/report design still needs end-to-end verification.
7. **Legal/Play:** in-app Terms/Privacy text exists, but public Privacy Policy, account deletion, Data Safety, permissions and payment-policy review remain open.
8. **Documentation/verification:** reconcile stale pricing/language docs to owner-approved settings. The latest head has a test compile fix committed; exact-head validation and APK workflows are still running.

## Completion rule
A checkbox may be marked complete only when implementation exists, relevant automated tests pass, the workflow succeeds on the exact commit, and required runtime/integration checks are evidenced. A build alone does not prove business correctness. Preserve all existing data and never merge, deploy or publish without separate authorization.


## 2026-12-31 progress — P0 tenant and restore checks

- [x] Added invoice, quotation and financial-position deletion regression tests proving an active business cannot delete another business's row.
- [x] Added restore validator regression tests rejecting a cross-business invoice-item parent link and a backup missing original Alawala profile ID 1.
- [x] Removed the audited unused unscoped per-record DAO lookup/delete surface; the financial-position delete now requires record ID plus business ID.
- [x] Updated the data-isolation audit to distinguish whole-dataset backup reads from customer-facing scoped reads.
- [ ] Await exact-head CI for the regression test commit; no pass is claimed until both validation and APK workflows complete.
- [ ] Continue migration tests, restore round-trip tests, full repository/screen/worker caller audit and real-device verification.

Important: backup export remains all-business by design. The app must communicate that scope and must not reuse those all-record DAO reads for an active-business-only export. Restore validation executes before the database transaction and the transaction replaces the full dataset atomically; end-to-end recovery tests are still required.


## 2026-12-31 — Barcode scanner and restore regression milestone

- [x] Added CameraX + ML Kit barcode scanning UI with runtime permission flow, rationale, torch where available, one-result debounce, cleanup and manual fallback.
- [x] Integrated scan-to-create and scan-to-find flows in stock management; retained manual barcode entry and SKU lookup.
- [x] Added Sinhala and Tamil scanner strings; camera is declared optional so devices without camera can still use manual entry.
- [x] Added regression tests for cross-business invoice, quotation and financial-position deletion.
- [x] Added restore validation tests for foreign-business invoice-item parent links and missing original Alawala business profile ID 1; added integration test verifying invalid restore leaves existing records unchanged.
- [x] GitHub Actions exact-head validation and APK build succeeded for `0dec38cfb61c18081664b612f2a1b13d81b68365`; both workflows ran unit tests successfully. Validation run `52892358933`; APK run `52892358925`.
- [ ] Verify live camera scanning on physical Android devices (permission denial, torch, focus, supported barcode types, lifecycle/background and repeated scans).
- [ ] Continue stock ledger, warehouse/location, label print/share, scanner integration into sales documents, PO lifecycle/partial receiving/GRN, secure QR, proper bank accounts and reconciliation.

**Important:** A successful CI build and unit tests do not prove physical camera operation or complete inventory/banking workflows. No Production deployment, main-branch change, merge or release was performed.


## 2026-12-31 — Bank reconciliation and document QR security design

- [x] Added `docs/BANK_RECONCILIATION_AND_DOCUMENT_QR_DESIGN.md` defining real bank accounts, bank ledger, statement imports, duplicate detection, suggested matching, audited reconciliation close, tenant isolation and test requirements.
- [x] Defined secure QR architecture for Invoice/Quotation/PO: opaque high-entropy document token, server-side signing, revocation, rate limits, minimal public verification fields and no private customer/financial data in QR payloads.
- [ ] These are design artifacts only. Bank account ledger/reconciliation and live QR verification endpoint are not implemented.
- [ ] APK workflow run `52894300004` initially failed at unit-test dependency fetch with Maven Central HTTP 429 (Robolectric artifact); failed-job retry was requested. Validation run `52894299944` passed. Do not treat APK workflow as successful until retry/new head finishes.


## 2026-12-31 — Exact-head CI confirmation and banking scope audit

- [x] Confirmed latest branch head `09e11c6cf3eaa74b3b2f16afd6f526248eda7ea2` has successful validation run `52897205564` and APK build run `52897205547`; both jobs concluded `success`.
- [x] Confirmed earlier APK run `52894300004` ultimately completed successfully on retry; the transient Maven Central HTTP 429 did not persist.
- [x] Re-reviewed current Accounts screen, Room schema and manifest: current “Add Bank Account” still writes a generic `FinancialPositionItemEntity` record with only name, amount, notes and date; it is not a real bank account ledger and must not be represented as one.
- [x] Confirmed Room schema remains version 8; a real bank-account model must be introduced through a new additive migration with business-scoped account IDs, currency, account metadata, opening balance and transaction/reconciliation relationships. No schema migration was attempted in this review.
- [ ] Audit all uses of `REQUEST_INSTALL_PACKAGES` and justify/remove it before Play submission if not essential; review CAMERA and notification permission flows and Data Safety declarations.
- [ ] Continue implementation only after entity/DAO/repository/viewmodel/backup/sync and tenant-boundary impacts are mapped; no placeholder reconciliation or fake bank matching.


## 2026-12-31 — Google Play permission minimisation

- [x] Removed `android.permission.REQUEST_INSTALL_PACKAGES` from `AndroidManifest.xml` after source-tree review found no in-app APK installation workflow using it. This avoids requesting a restricted/high-scrutiny permission without a demonstrated core need.
- [x] Retained CAMERA as required by the barcode scanner and POST_NOTIFICATIONS for reminder notifications; runtime permission flows and actual device behaviour still require physical-device testing.
- [ ] Verify exact-head validation and APK build after the manifest change; review merged manifest/dependency permissions before Play submission.


## 2026-12-31 — Stock barcode scanning in sales documents

- [x] Added a **Scan Stock** action to Invoice and Quotation item entry.
- [x] Scanned barcode or SKU is matched against the active business inventory stream only (`observeInventoryForBusiness(activeBusinessId)`).
- [x] On match, the selected line receives the stock item's name, unit and sale price; quantity remains editable and is not auto-increased.
- [x] If no stock item matches, show localized guidance in Sinhala/Tamil/English and leave the line editable for manual entry.
- [x] Existing manual Add Item workflow remains available; scanner dialog retains manual fallback and camera permission handling.
- [ ] Verify exact-head APK/validation CI, then exercise matching, unmatched, permission-denied, torch and manual fallback on physical Android devices.
- [ ] Add stock reservation/availability checks and explicit stock posting rules to invoice finalization; this scanner integration only selects an item and does not itself change stock quantities.

- [x] Scanner lifecycle cleanup now reads the latest CameraX provider state when the dialog is disposed, preventing stale-state cleanup from missing `unbindAll()`.


## 2026-12-31 — Stock opening balances and movement ledger

- [x] Added a Stock Ledger view using the active-business-scoped inventory movement stream.
- [x] New stock item opening quantities now create an OPENING movement in the same Room transaction as the stock item insert.
- [x] Editing a stock quantity records a signed ADJUSTMENT movement in the same transaction; negative stock remains rejected by existing movement validation.
- [x] Added Room migration 8→9 to reconcile each existing on-hand balance against already-recorded movement totals, adding only the residual as an upgrade-time OPENING or ADJUSTMENT entry. This avoids double-counting existing purchase/usage movements and does not claim to reconstruct missing history.
- [x] Added Sinhala/Tamil labels for the ledger and movement types; backup/restore already serializes inventory movements and remains schema-compatible.
- [ ] Exact-head APK/validation CI and upgrade testing on a copy of a real v8 database are pending.
- [ ] Purchase Orders, Goods Receipts/partial receiving, warehouse transfers, batch/serial/expiry and invoice stock posting remain open.

- [x] Added manual signed stock adjustment action with a mandatory reason; positive/negative changes are posted through the existing transactional movement service, which rejects resulting negative stock. Sinhala/Tamil labels added.


## 2026-12-31 — Purchase workflow and restore-test compile correction

- [x] Added Purchase Order, Goods Receipt and Supplier Return UI/repository workflows in the feature branch; source includes tenant-scoped lookups, quantity validation, PO status transitions, partial receipt handling and stock updates.
- [x] Identified exact-head unit-test compilation failure: two restore validator test calls did not supply the six new purchase/receipt/return collections added to the validator signature.
- [x] Added all six empty collections to both affected test calls in commit `5e038f7b90f4da593a168cf6693e7f751b202166`.
- [ ] Exact-head validation run `52910509165` and APK run `52910509224` must both succeed before recording CI completion.
- [ ] Add dedicated PO/GRN/supplier-return tests for status transition rules, partial receiving, over-receipt rejection, duplicate posting, cross-business references, stock average-cost updates, supplier return quantity caps and backup round-trip.


## 2026-12-31 — Receiving quantity control

- [x] Tightened Goods Receipt validation so accepted plus rejected quantity cannot exceed the outstanding quantity on the Purchase Order (`5c42e87e24a950e7c7b944753dbd41f1b451abdf`).
- [x] Added a Robolectric repository regression test proving an over-received/rejected Goods Receipt is rejected and creates neither stock movement nor stock balance change (`bd928779cc8c53e622febb2aba10775788f89c7c`).
- [ ] Exact-head validation run `52914189038` and APK run `52914189056` must succeed before marking this test/build step complete.


## 2026-12-31 — Multi-line purchasing UI gap found

- [x] Reviewed `BusinessOperationsScreen.kt` after adding receiving validation. Confirmed PO creation currently submits a one-element item list; Goods Receipt selects `firstOrNull` PO line and submits a one-element receipt list; Supplier Return submits one line. Repository methods accept multiple lines, but current UI does not expose multi-line editing/receiving.
- [ ] Replace single-line PO editor with add/remove item rows (stock barcode lookup per line, description, unit, quantity, unit cost, line total), with totals recomputed from all rows.
- [ ] Replace first-line Goods Receipt editor with per-PO-line accepted/rejected quantities and unit costs, show already received/remaining quantities per line, and submit all entered lines together.
- [ ] Replace single-line Supplier Return editor with multi-line return rows, each linked to eligible accepted GRN items and capped by prior returns and current stock.
- [ ] Add integration tests for multi-line PO, partial receipt across multiple lines, rejected quantities, return of multiple items, and duplicate/tenant-safe posting.

- [x] Added a partial Goods Receipt integration regression test: accepted quantities update stock and weighted average cost, rejected quantities do not increase stock, and PO status advances from PARTIALLY_RECEIVED to RECEIVED after the remaining accepted quantity is posted (`0fddf1046b489eb12ad0c7669b9ad81db121a7e3`).
- [ ] Exact-head CI for this new test must pass before marking the receiving tests complete.


### 2026-12-31 — Multi-line Purchase Order UI
- [x] Purchase Order creation now supports adding/removing multiple item rows in one order.
- [x] Each row captures description, unit, quantity, unit cost, optional stock-item link and calculated line total.
- [x] Order subtotal and final total are calculated across all rows before saving.
- [x] Goods Receipt UI now displays all remaining Purchase Order lines and supports accepted/rejected quantities and unit cost per line.
- [x] Supplier Return UI now lists eligible accepted items from the selected posted Goods Receipt, subtracts prior returns, and supports multiple return lines.
- [x] Added a repository regression test for posting a supplier return with multiple item lines and checking stock reductions.
- [x] Added a repository regression test for multi-line Goods Receipt posting and stock/status updates.
- [x] Added a repository regression test for multi-line Supplier Return posting and stock reductions.
- [x] Added Sinhala and Tamil translations for the new multi-line purchasing controls and labels.
- [ ] Validate all three multi-line purchasing forms through CI and targeted Android UI testing.
- [x] Add repository regression coverage confirming multi-line Purchase Orders persist all item rows and aggregate totals.
- [ ] Add UI/integration coverage for per-line partial receiving, rejected quantities and multi-line supplier returns.
- Source commit: `09eba563a559bef8faca4372471e1b554747c9ea` (CI pending at time of entry).


### 2026-12-31 — Purchasing regression test tenant setup correction
- [x] Corrected newly added purchasing tests to use the test fixture's active business ID rather than hard-coded tenant ID `1`.
- [ ] Re-run exact-head validation and APK build after this correction.
- Source commit: `52d2d60d168a0c45cab703318d6c71c352c8d954`.


### 2026-12-31 — Purchasing tenant-isolation regression coverage
- [x] Added a test proving a Purchase Order cannot reference another business's inventory item.
- [x] Added a test proving a Goods Receipt cannot be posted against another business's Purchase Order and cannot mutate either business's stock.
- [ ] Await exact-head CI validation and APK build for commit `df9ce0ce7cf072831a7734548e540c33400c97e0`.

- [x] Added regression coverage proving cumulative supplier returns cannot exceed accepted goods-receipt quantity across separate return transactions.
- [ ] Await exact-head validation and APK workflows for the cumulative supplier-return guard test.

- [x] Removed obsolete single-line Purchase Order/GRN/Supplier Return draft state and the duplicate PO-level stock selector; each PO row now owns its optional stock link.
- [ ] Validate the simplified purchasing forms with exact-head CI and Android UI tests.

- [x] Purchase Order editor now previews subtotal, discount, tax and aggregate total across all item rows; amount inputs and calculated line totals reject non-finite values.
- [x] Purchase Order total summary uses localized labels for Sinhala, English and Tamil.
- [ ] Verify multi-line purchasing UI on narrow phone/tablet layouts and run exact-head CI.


## 2026-12-31 — Android QR integration, onboarding and release audit follow-up

**Implementation added on `feature/multi-business-system`; exact-head CI is pending.**

- [x] Add QR code generation dependency and bitmap encoder for secure HTTPS verification URLs.
- [x] Add Invoice PDF and JPG QR output. PDF uses a separate verification page; JPG reserves a QR area without covering the document footer.
- [x] Add Quotation PDF and JPG QR output.
- [x] Add Purchase Order PDF and JPG generation, with QR issuance and PDF/JPG share actions in the Purchase Orders list.
- [x] Add an in-app QR verification screen with CameraX/ML Kit scanning, manual URL entry, verified/unverified results and the server's legal/settlement limitation notice.
- [x] Refresh QR registration after document edits by including the document revision in the encrypted local QR cache key. Server reissue revokes the previous token.
- [x] Upload the latest full backup before first issuance; cache verification URLs encrypted with Android Keystore. Existing PDF/JPG exports continue without QR when offline or not connected.
- [x] Exclude the device-bound encrypted cloud session/QR preference file from Android Auto Backup and device transfer.
- [x] Add a generic BizFlow cloud registration UI and production Worker source endpoint with case-insensitive username validation, PBKDF2 password hashing, IP-based registration throttling, Free subscription creation and session creation. Production registration endpoint tests were added.
- [x] Gate in-app self-registration to the isolated staging API until the production Worker rollout is separately authorized. Existing users can still log in; local offline app use does not require a cloud account.
- [x] Change fresh-install profile seeding to neutral "My Business" values so a new BizFlow install does not inherit Alawala Aluminium's private business name/contact details. Existing database profiles and Business ID 1 are not rewritten.
- [ ] Production registration endpoint has not been deployed; the production Worker still exposes legacy first-account setup rather than open self-registration. Enable public signup only after production rollout, rate-limit review, account deletion and recovery paths are complete.
- [ ] Run exact-head Android APK build and unit tests; run production-worker registration tests and staging QR end-to-end tests on the final commit.
- [ ] Test real user-owned staging Invoice/Quotation/Purchase Order records and scan generated print/PDF/JPG QR codes using physical Android devices.
- [ ] Complete full audit of tenant-scoped DAO callers, backup/restore and sync conflict paths; existing audit findings above remain open unless separately verified.
- [ ] Publish a public HTTPS Privacy Policy and implement/test in-app plus external account deletion before public self-registration or Play release.
- [ ] Resolve app identity for separate Alawala Aluminium and BizFlow ERP distribution: current package ID remains `com.aistudio.alawalaaluminium.mzkqrw.migrated`. Do not rename it in place because that would break the existing install/update identity; a separate BizFlow package/application project needs an approved package ID and migration plan.
- [ ] Physical-device, accessibility, Play Data Safety, Play Billing, account deletion, password recovery and public support/privacy URL checks remain release blockers.

**Account/onboarding decision:** cloud registration is not required to open and use the offline-first local app. A cloud account is required for cloud backup/sync and server-side QR issuance. Production self-registration is intentionally not enabled until the production API rollout is approved. Existing Alawala user data is preserved; new installations start with a neutral profile.


## Exact-head CI confirmation — 2026-12-31

- [x] Validation run [52947637873](https://github.com/gayan86000-ship-it/Aluminium-app/actions/runs/52947637873) passed on `88a86b319b879ef6817d2f682037ab780fc12749`.
- [x] APK build run [52947637874](https://github.com/gayan86000-ship-it/Aluminium-app/actions/runs/52947637874) passed on the same exact commit; artifact `BizFlow-APK` ID `18323520290` is available until 2027-01-14.
- [x] Current Gradle configuration proves separate application identities: Alawala `com.aistudio.alawalaaluminium.mzkqrw.migrated`; BizFlow `com.bizflow.erp`. Earlier audit notes saying BizFlow still uses the legacy Alawala application ID are stale and superseded by this verified flavor configuration.
- [ ] Exact-device install/upgrade, cloud account registration/login/session restore, offline-only first launch and side-by-side installation checks remain outstanding.
- [ ] CI success does not close production account lifecycle, legal/privacy, Play compliance, comprehensive tenant-isolation, accounting integration or physical-device release gates.
