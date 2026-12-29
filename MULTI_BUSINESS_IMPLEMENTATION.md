# Multi-Business Implementation Scope

Status: partial implementation only. The current installed app is not yet safe to use as a fully isolated multi-business platform.

## Product scope

BizFlow is being expanded into a universal business-management app. The first tenant-isolation milestone covers:
- Business profiles and business switching
- Customers and suppliers
- Invoices, quotations, line items and payments
- Finance transactions and financial-position records
- Reports, exports, backup and restore

The next operations milestone must also isolate:
- Employees, attendance and payroll
- Inventory items and stock movements
- Purchases and purchase items
- Projects and project costs
- Business reminders
- Assets and any new business-owned records added later

These modules are not excluded from the BizFlow product. They are staged after the core tenant-isolation foundation so that they can be migrated and tested safely.

## Data isolation rules

1. Every business has a stable immutable business ID. Business name is editable and must never be used as a data key.
2. Existing Alawala Aluminium profile and all existing customer, invoice, quotation, supplier, finance and financial-position rows remain assigned to legacy business ID 1.
3. Every read, insert, update, delete, aggregate, report, search, export, backup, restore and background-sync operation must be scoped to an authorised business ID.
4. Child records must only be reachable through a parent belonging to the same business. This includes invoice items/payments, quotation items, purchase items, project costs, inventory movements and employee attendance.
5. Invoice, quotation and other document numbers must be unique within the relevant business and configured financial/calendar year. Allocation must be transactional.
6. A backup must include all business profiles and every supported business-owned record with business IDs and relationships preserved. Restore must validate the complete payload before changing the database.
7. Database migrations must be additive and non-destructive. No destructive fallback is allowed for tenant ownership migrations.
8. Business switching must refresh all affected screens and prevent stale data from the previously active business being displayed.
9. The backend, when introduced, must independently authorise every business request. A client-supplied business ID is not proof of access.

## Required implementation sequence

1. Inventory every entity, DAO, repository, screen, report and backup path that reads or writes business data.
2. Add a multi-business profile registry and active-business preference.
3. Add ownership columns to every business-owned table and migrate existing records to business ID 1. Preserve primary keys and relationships.
4. Scope DAO queries and repository operations by business ID, including all child records and finance/report totals.
5. Add business create/edit/switch UI, including name, business type, logo, contact details, currency and configurable settings.
6. Add business-specific document numbering and configurable categories/units.
7. Upgrade backup format to export/import every business and its records; retain compatibility with existing backup formats.
8. Add migration, tenant-isolation, numbering, backup/restore and regression tests.
9. Complete secure accounts, cloud tenant authorisation, sync, plan entitlements and payments in later release phases.

## Release gate

Do not merge to the production branch or publish/install a public APK until:
- migration from every supported existing database version is tested against real-format legacy data;
- all business-owned tables and child relationships are tenant-scoped;
- tests prove that switching businesses never mixes, exposes or deletes records;
- backup and restore round-trip every supported record type;
- Android build and regression tests pass; and
- the owner confirms that a separate in-app data backup is safely stored.

The repository backup branch created on 2026-12-27 remains the rollback point.
