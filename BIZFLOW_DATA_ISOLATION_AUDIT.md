# BizFlow Data Isolation Audit

**Branch:** `feature/multi-business-system`  
**Audit refreshed:** 2026-12-31  
**Source revision reviewed:** `bddee6ccc160dd8165d17e0b36f65d25597cc798`  
**Status:** Source-level review only. This is not a substitute for database isolation tests or real-device verification.

## Executive finding

The previous version of this document was stale and incorrectly described several operational tables as having no tenant key. The current Room entities show a `businessId` column on all persisted business-owned entities listed below, including stock, projects, purchases, attendance, payroll-related employee data, assets and child rows.

The principal remaining risk is not the absence of tenant columns; it is the coexistence of scoped customer-facing repository methods with unscoped all-record DAO reads retained for whole-dataset backup export, plus broad delete-all methods used by full restore. Per-record unscoped delete and detail APIs identified in the reviewed DAO set have been removed or replaced with business-scoped methods. Parent-child references still rely on numeric IDs, so restore validation and repository ownership checks remain essential. The Room foreign keys generally reference parent IDs, not composite (businessId, parentId) keys, so repository-level ownership checks and transactional tests remain essential.

## Current persisted entity inventory

| Entity / table | Tenant key | Notes |
|---|---|---|
| BusinessProfileEntity / business_profile | Profile primary key | Global business directory; Alawala profile ID 1 must remain |
| CustomerEntity / customers | businessId | Scoped customer repository paths exist |
| InvoiceEntity / invoices | businessId | Scoped list/detail paths exist |
| InvoiceItemEntity / invoice_items | businessId | Also references invoiceId; validate same-business parent |
| InvoicePaymentEntity / invoice_payments | businessId | Also references invoiceId; validate same-business parent |
| QuotationEntity / quotations | businessId | Scoped list/detail paths exist |
| QuotationItemEntity / quotation_items | businessId | Also references quotationId; validate same-business parent |
| EmployeeEntity / employees | businessId | Scoped repository list/detail/update/delete paths exist |
| AttendanceEntity / attendance | businessId | Also references employeeId; validate same-business employee |
| FinanceTransactionEntity / finance_transactions | businessId | Linked invoice/payment/attendance references need same-business validation |
| FinancialPositionItemEntity / financial_position_items | businessId | Scoped read path exists |
| SupplierEntity / suppliers | businessId | Scoped operations repository paths exist |
| InventoryItemEntity / inventory_items | businessId | Barcode lookup is business-scoped |
| ProjectEntity / projects | businessId | Customer link must be same-business |
| ProjectCostEntity / project_costs | businessId | Project and optional inventory item must be same-business |
| PurchaseEntity / purchases | businessId | Supplier link must be same-business |
| PurchaseItemEntity / purchase_items | businessId | Purchase and optional stock item must be same-business |
| InventoryMovementEntity / inventory_movements | businessId | Stock item, project and purchase links must be same-business |
| BusinessReminderEntity / business_reminders | businessId | Optional project/customer links must be same-business |
| AssetEntity / business_assets | businessId | Scoped asset read/update/delete paths exist |

The two `*WithDetails` data classes are Room relation projections, not independent tables.

## Repository paths observed

- Customer list/detail/save/update/delete use the active business ID.
- Invoice list/detail/save and payment lookups use the active business ID. Invoice deletion first verifies the invoice belongs to the active business; the DAO deletion was additionally hardened to require both invoice ID and business ID.
- Quotation list/detail/save use the active business ID. Quotation deletion first verifies ownership; the DAO deletion was additionally hardened to require both quotation ID and business ID.
- Employee and attendance repository paths use business-scoped DAO methods and stamp active business IDs on writes.
- Inventory, suppliers, projects, project costs, purchases, movements, reminders and assets have business-scoped repository list/detail/mutation paths. Parent references are checked in several save paths; the full matrix still requires systematic tests.
- Finance exposes scoped transaction reads and linked-record operations. The reviewed per-record delete APIs were changed to require both record ID and active business ID.

## DAO/API risks remaining

- Unscoped all-record reads remain on DAO interfaces for the whole-dataset backup exporter. These return all businesses by design and must not be called from customer-facing screens, reports or active-business exports.
- Per-record unscoped deletes/detail APIs removed in the audited DAO cleanup; all remaining per-record deletes in the reviewed DAO set require both record ID and business ID.
- Source-level method-reference scan was performed for BusinessRepository and BackupManager after DAO cleanup; this is not a complete proof of every screen/worker call site.
- Broad `deleteAll*` operations remain for backup restore/reset workflows. Their call sites must be restricted to a validated full-restore transaction and must never be reachable from ordinary active-business actions.
- Room relations and foreign keys use numeric parent IDs; tests must reject cross-business child-parent links even when IDs exist.
- Document numbers, asset codes, SKUs/barcodes and other unique values need business-scoped uniqueness guarantees and race-safe insertion behavior.
- Every report, dashboard, global search, export, cloud sync, notification and deep-link lookup must be checked for active-business scoping.

## Backup and restore observations

- Backup format version is 4.
- Export records `activeBusinessId`, all business profiles, and records from all businesses. The legacy singular `businessProfile` compatibility object is currently based on business ID 1.
- Export includes business IDs on business-owned records and includes stock barcode data.
- This all-business export scope must be clearly disclosed in the UI and verified by round-trip tests.
- Restore parses all rows and calls validateRestoreTenantIntegrity before entering the Room transaction. The validator checks duplicate IDs, known business IDs, the required original profile ID 1, parent-child ownership, and cross-business references across invoice/quotation/customer/employee/finance/project/stock/purchase/reminder relationships.
- Regression tests now cover foreign-business invoice, quotation and financial-position delete attempts, plus restore rejection of a cross-business invoice item and a backup missing original profile ID 1. These tests are on the latest commit awaiting CI.
- A failed or interrupted restore must not leave partially replaced data.
- Legacy backups without business IDs must continue to map records to Alawala business ID 1.
- Verify logo files, active business selection and counts for each business after restore.

## Required verification sequence

1. Add Room migration tests for every supported schema version, with realistic Alawala records and exact row-count assertions.
2. Continue repository/DAO tests proving Business A cannot read, update, delete, link, export or restore Business B records; currently added tests cover invoice, quotation and financial-position deletion plus two restore invariants.
3. Test all parent-child pairs: invoice/items/payments; quotation/items; employee/attendance; project/costs; stock/movements; purchase/items; and all optional foreign references.
4. Audit every unscoped DAO method and classify it as (a) removed, (b) replaced with scoped method, or (c) explicitly restricted to all-business backup/restore.
5. Test backup/restore for multi-business round trips, malformed JSON, duplicates, missing parents, foreign tenant links, legacy formats and interrupted operations.
6. Audit Cloudflare API authorization, session expiry/revocation, rate limiting, replay protection, idempotency and tenant scoping.
7. Run unit tests, Room schema validation, migration tests and GitHub Actions on the exact final commit; perform real-device tests before any release decision.

## Preservation constraints

- Keep `applicationId = com.aistudio.alawalaaluminium.mzkqrw.migrated`.
- Keep Room database name `alawala_aluminium.db`.
- Keep Alawala Aluminium business ID 1 and all historical data.
- Do not use destructive migrations or destructive fallback.
- Work only on `feature/multi-business-system`.
- Do not merge, deploy or publish without separate explicit authorization.

## Release gate

BizFlow must not be described as fully multi-business-safe until every business-owned data path, including DAO, repository, parent-child relations, reports, backup/restore and cloud sync, is tenant-scoped and automated tests prove isolation and migration preservation.


## Incremental verification — account lifecycle and final tenant checks (2026-12-31)

**Source revision:** `7f5de8d38eb8f87e3d5c830eecf5dac8e9e0dccf` (CI pending at time of update).

- [x] Reviewed current BusinessRepository scoped reads and mutations for customers, invoices, quotations, employees, attendance, finance, bank ledger, suppliers, inventory, projects, project costs, purchases, purchase orders, goods receipts, supplier returns, reminders and assets.
- [x] Confirmed remaining unscoped all-record DAO reads are required by whole-dataset backup/restore; customer-facing flows use business-scoped methods in the reviewed paths.
- [x] Added regression test that a business cannot attach another business's project to a project cost, supplier to a purchase, inventory item to a purchase, or inventory item to a stock movement.
- [x] Existing regression coverage includes business switching for customers/invoices/items; quotations/employees/attendance/finance; supplier/stock/project/cost/purchase visibility; foreign invoice customer/quotation links; foreign purchase-order/goods-receipt references; bank match undo and business scope; and restore integrity checks.
- [x] Added server account deletion with current-password recheck and explicit deletion of account-owned cloud rows.
- [x] Added one-time verified-email password recovery with hashed code, expiry, attempts and per-IP throttling.
- [ ] The full parent-child matrix is not yet proven for every entity and every mutation path. Remaining checks include reminder links, supplier return / goods receipt references, report and global-search call sites, cloud sync tenant scoping, backup round-trip counts and interrupted restore.
- [ ] Exact-head Android and Worker test workflows must pass before this audit can be marked validated.
- [ ] Real-device checks remain required for app switching, local data retention after cloud deletion, password reset flow, camera/QR and full restore.

**Conclusion:** Source review and targeted cross-business regression coverage have improved, but this is not a claim of complete tenant-isolation certification. Whole-dataset backup/restore intentionally remains a privileged all-business path and requires the remaining runtime checks.
