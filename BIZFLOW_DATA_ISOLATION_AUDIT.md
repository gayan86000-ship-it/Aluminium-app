# BizFlow Data Isolation Audit

**Branch:** `feature/multi-business-system`  
**Audit refreshed:** 2026-12-31  
**Source revision before scoped-delete hardening:** `824c0d07df27847feca35049c2007b9c8384a76c`  
**Status:** Source-level review only. This is not a substitute for database isolation tests or real-device verification.

## Executive finding

The previous version of this document was stale and incorrectly described several operational tables as having no tenant key. The current Room entities show a `businessId` column on all persisted business-owned entities listed below, including stock, projects, purchases, attendance, payroll-related employee data, assets and child rows.

The principal remaining risk is not the absence of tenant columns; it is the coexistence of tenant-scoped DAO methods with legacy unscoped methods, plus the need to prove that every caller, relation, backup/restore and sync path uses the correct boundary. The Room foreign keys generally reference parent IDs, not composite (businessId, parentId) keys, so repository-level ownership checks and transactional tests remain essential.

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
- Finance exposes scoped transaction reads and linked-record operations, but old unscoped DAO variants remain present and require caller-by-caller review.

## DAO/API risks remaining

- DAO interfaces still expose unscoped list/detail/delete APIs for customers, invoices, quotations, employees, attendance, finance, financial positions and business operations.
- Some unscoped all-record methods are used by the full backup exporter, which currently exports all businesses. This is an intentional all-business backup shape, not proof that customer-facing screens are scoped.
- Broad `deleteAll*` operations remain for backup restore/reset workflows. Their call sites must be restricted to a validated full-restore transaction and must never be reachable from ordinary active-business actions.
- Room relations and foreign keys use numeric parent IDs; tests must reject cross-business child-parent links even when IDs exist.
- Document numbers, asset codes, SKUs/barcodes and other unique values need business-scoped uniqueness guarantees and race-safe insertion behavior.
- Every report, dashboard, global search, export, cloud sync, notification and deep-link lookup must be checked for active-business scoping.

## Backup and restore observations

- Backup format version is 4.
- Export records `activeBusinessId`, all business profiles, and records from all businesses. The legacy singular `businessProfile` compatibility object is currently based on business ID 1.
- Export includes business IDs on business-owned records and includes stock barcode data.
- This all-business export scope must be clearly disclosed in the UI and verified by round-trip tests.
- Restore validation must check duplicate IDs, valid business profiles, every parent-child relationship, and all cross-business references before committing.
- A failed or interrupted restore must not leave partially replaced data.
- Legacy backups without business IDs must continue to map records to Alawala business ID 1.
- Verify logo files, active business selection and counts for each business after restore.

## Required verification sequence

1. Add Room migration tests for every supported schema version, with realistic Alawala records and exact row-count assertions.
2. Add repository/DAO tests proving Business A cannot read, update, delete, link, export or restore Business B records.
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
