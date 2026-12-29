# BizFlow Data Isolation Audit

**Branch:** `feature/multi-business-system`  
**Audited revision:** `bae10d66bbd9a69c5febba7f52f7de4c662478c5`  
**Status:** Audit only. No schema or production data has been changed by this audit.

## Executive finding

The current app has a business profile selector and partial tenant scoping, but it is **not yet safe for multiple independent businesses**. Several operational tables have no `businessId`; several DAO methods read or delete across all businesses; and backup export currently reads all records while selecting the legacy profile as the single profile summary. A database migration alone would not fix these issues.

## Data model inventory

| Table / entity | Current business ownership | Finding |
|---|---|---|
| business_profile | Primary key `id` | Business directory; legacy Alawala profile remains ID 1 |
| customers | `businessId` | Column and index exist; some unscoped DAO methods remain |
| invoices | `businessId` | Column and index exist; child rows and some DAO methods are not scoped |
| invoice_items | Via `invoiceId` only | No business ownership column; must validate parent invoice ownership |
| invoice_payments | Via `invoiceId` only | No business ownership column; must validate parent invoice ownership |
| quotations | `businessId` | Column and index exist; child rows and some DAO methods are not scoped |
| quotation_items | Via `quotationId` only | No business ownership column; must validate parent quotation ownership |
| employees | None | Cross-business leakage risk |
| attendance | Via `employeeId` only | No business ownership column; parent employee ownership must be enforced |
| finance_transactions | `businessId` | Column exists; linked invoice/payment/attendance lookups also need tenant validation |
| financial_position_items | `businessId` | Column exists; all mutation/read paths must remain scoped |
| suppliers | `businessId` | Column exists; operations DAO still has unscoped list/mutation paths |
| inventory_items | None | Cross-business leakage risk |
| projects | None | Cross-business leakage risk |
| project_costs | Via `projectId` only | No business ownership column; validate project and inventory item ownership |
| purchases | None | Cross-business leakage risk |
| purchase_items | Via `purchaseId` only | No business ownership column; validate purchase and inventory item ownership |
| inventory_movements | None | Cross-business leakage risk; validate item/project/purchase ownership |
| business_reminders | None | Cross-business leakage risk; validate related project/customer ownership |

## DAO risks found

- Customer DAO exposes unscoped `observeAllCustomers`, `getAllCustomers`, `deleteCustomerById`, and `deleteAll`.
- Invoice DAO exposes unscoped all-record queries and deletion methods. Child item/payment reads and deletes use only invoice IDs, not the active business.
- Quotation DAO exposes unscoped all-record queries and deletion methods. Child item reads/deletes use only quotation IDs.
- Employee and attendance DAOs currently expose unscoped lists, lookups, and deletes.
- Finance DAO contains both scoped and unscoped methods. Linked transaction lookups by invoice/payment/attendance IDs need business ownership checks.
- Business operations DAO currently exposes unscoped inventory, project, cost, purchase, movement, and reminder operations, including broad delete-all methods.

## Repository risks found

- Customer, invoice, quotation, finance, and financial-position paths have some active-business-aware code.
- Employee and attendance repository paths still use unscoped DAO operations.
- Inventory, project, project-cost, purchase, movement, and reminder paths mostly call unscoped operations DAO methods.
- Several operation save paths do not consistently stamp the active business ID; many of those entities do not yet have a business ID field.
- Updating a child row must first confirm its parent belongs to the active business. Checking only the child ID is insufficient.
- Invoice/quotation number generation must be transaction-safe and unique within the owning business.

## Backup and restore risks found

- Backup export currently reads records using unscoped DAO methods.
- The backup's legacy `businessProfile` summary selects profile ID 1 even when another business is active.
- Child rows are exported separately from parent rows; ownership consistency must be verified.
- Restore must validate every parent-child relationship and preserve business IDs before committing.
- The existing backup format must remain backward-compatible; old backups without business IDs must restore into legacy business ID 1.
- Backup creation and restore must be tested for multiple businesses, including round-trip counts and zero cross-business leakage.

## Safe implementation sequence

1. Add migration tests from every supported database version (1 through 4) using realistic legacy records and verify that every old Alawala row stays with business ID 1.
2. Add `businessId` to every business-owned entity using additive schema changes only. For child tables, decide on direct ownership columns and composite parent/tenant constraints consistently; do not rely on ID-only joins.
3. Update every DAO query, insert, update, and delete to require the authorised business ID. Remove or tightly isolate unscoped methods so app features cannot call them accidentally.
4. Update repositories so the active business ID is read at operation time, assigned on inserts, and checked on updates/deletes. Enforce parent-child ownership in transactions.
5. Update reports, dashboard aggregates, search, exports, backup, restore, and sync to use the same tenant boundary.
6. Add tests proving that business A cannot read, update, delete, attach, export, or restore business B's data.
7. Run Android unit tests, Room schema validation, migration tests, and the GitHub Actions APK build before merging or releasing.

## Preservation constraints

- Keep `applicationId = com.aistudio.alawalaaluminium.mzkqrw.migrated`.
- Keep Room database name `alawala_aluminium.db`.
- Keep existing Alawala Aluminium business profile and legacy records attached to business ID 1.
- Do not rename internal application/database classes as a branding-only change.
- Do not add destructive migrations or destructive fallback.
- Do not publish a release from this feature branch.

## Release gate

BizFlow must not be described or released as fully multi-business-safe until all business-owned tables and all DAO/repository/report/backup/restore/sync paths are tenant-scoped and automated tests demonstrate isolation and migration preservation.
