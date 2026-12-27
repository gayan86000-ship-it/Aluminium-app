# Multi-Business Implementation Scope

Status: implementation in progress on `feature/complete-business-isolation`; do not install until all modules and migration tests pass.

## User-approved scope
Each business must have isolated:
- Invoices and quotations
- Customers and suppliers
- Employees and employee details
- Attendance and OT
- Payroll, advances and employee payments
- Finance and expenses
- Inventory and stock movements
- Purchasing and suppliers
- Projects and project costs
- Reports, assets and backups

## Data isolation rules
1. Every business has a stable immutable business ID. Business name is editable and must never be used as a data key.
2. Existing Alawala Aluminium profile and all existing customer, invoice, quotation, supplier, finance and financial-position rows remain assigned to the legacy business ID (1).
3. Every read, update, delete, aggregate, report and export must be scoped to the active business ID.
4. Invoice and quotation numbers must be unique within a business and calendar year. Number allocation must be transactional to avoid duplicates.
5. A backup must include all business profiles and the scoped records for every business, with the business ID preserved. Restore must validate the complete payload before changing the database.
6. Database migration must be additive and non-destructive. No destructive fallback is allowed for the migration that introduces business separation.
7. Business switching must refresh all affected screens and prevent stale data from the previously active business being displayed.

## Required implementation sequence
1. Add a multi-business profile registry and active-business preference.
2. Add business ownership columns to every business-owned table and migrate all existing rows to business ID 1.
3. Scope DAO queries and repository operations by business ID, including customer-linked document views, employee/payroll records, inventory, purchases, projects, finance and report totals.
4. Add business create/edit/switch UI, including business name, logo, phone, WhatsApp and email.
5. Update invoice/quotation number allocation to use a transactional per-business/per-year counter.
6. Upgrade backup format to export/import every business and only its own records; retain compatibility with existing backup format.
7. Add migration, isolation, numbering, backup/restore and regression tests; run Android build and tests.

## Release gate
Do not merge to the production branch or publish/install an APK until:
- the Room migration from the existing v3 database is tested against a copy of real-format legacy data;
- tests prove that switching businesses never mixes or deletes records;
- backup and restore round-trip all in-scope records;
- the Android build and test suite pass; and
- the user confirms the separate in-app data backup is safely stored.

The repository backup branch created on 2026-12-27 remains the rollback point.
