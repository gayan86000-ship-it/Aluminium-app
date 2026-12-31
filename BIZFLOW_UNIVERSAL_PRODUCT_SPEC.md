# BizFlow — Universal Business Product Specification


## Approved regional settings

- The app supports exactly three interface languages: Sinhala, English and Tamil. Do not expose additional language choices unless the owner changes this decision.
- The app supports exactly three currencies: USD, LKR and INR. Do not expose additional currency choices unless the owner changes this decision.
- Format amounts using the selected business currency and locale; Indian currency values must support Indian digit grouping (12,34,567.89).
- Do not silently aggregate different currencies. Any exchange-rate conversion must be explicit and traceable.

Status: product foundation and implementation specification. This document does not claim that the listed features are already implemented.

## Product goal

BizFlow is a configurable business-management platform for sole traders, small businesses, growing companies, and multi-branch organisations. It must not assume that every customer is an aluminium contractor, retailer, or service provider.

The application should let a new customer configure their business identity and enable only the modules they need. A business type is a setup template, not a hard-coded restriction: users can customise categories, labels, units, document fields, and workflows.

## Supported business profiles

Initial setup should support these starter templates:
- Retail and wholesale
- Construction, contracting, and project work
- Professional and home services
- Manufacturing and workshops
- Food, hospitality, and small shops
- Freelancers and sole traders
- Other / custom business

Each template can suggest sensible defaults, but must not prevent users from editing them or using common modules.

## Product modules

### Core foundation
- Business profile, logo, contact details, currency, financial year, tax preferences, and document branding
- Customers, suppliers, and contacts
- Products and services catalogue with configurable units
- Quotations, invoices, receipts, credit notes, and payment tracking
- Income, expenses, cash and bank accounts
- Dashboard, search, notifications, and audit history

### Operations
- Inventory, stock adjustments, locations, and reorder alerts
- Purchasing and supplier bills
- Projects, jobs, work orders, and job costing
- Employee records, attendance, and payroll (country-specific rules must be configurable)
- Assets and equipment register; asset value is optional
- Recurring transactions and reminders

### Reporting and controls
- Sales, purchases, profit/loss, cash flow, receivables, payables, stock, project and tax reports
- Date, branch, category, customer, supplier and user filters
- PDF/JPG/CSV export where appropriate
- Backup, restore, and portable data export
- Role-based access and activity history for team plans

## Plans and entitlements

Free, Premium, and Business are intended plan tiers. Do not hard-code prices or grant/restrict features based only on the client UI. Entitlements must be defined centrally and enforced by the backend. Usage limits, payment provider, billing period, taxes, cancellation, grace periods, and refunds require explicit product and payment-provider decisions before launch.

## Architecture principles

1. **Tenant isolation:** every business-owned record must carry a stable business ID. Every DAO, repository, API, background job, search, report, export, and backup operation must scope to an authorised business.
2. **No cross-tenant relationships:** a document cannot reference a customer, supplier, product, project, employee, or payment belonging to another business.
3. **Configurable workflows:** business templates seed settings; they do not create separate app forks.
4. **Extensible catalogues:** categories, units, document numbering, tax labels, and financial years must be configurable per business.
5. **Locale-aware finance:** currency and number/date formatting must use business settings. Tax calculations must be jurisdiction-configurable and must not assume one country's rules for all users.
6. **Offline-first safety:** local records remain usable offline; sync must resolve conflicts safely and never overwrite another tenant's data.
7. **Security:** authentication, authorisation, encrypted transport, secure token storage, account recovery, audit trails, and server-side entitlement checks are required before public multi-user launch.
8. **Data portability:** backup and restore must validate a complete payload before modifying data, support versioning, and preserve business IDs and relationships.
9. **Backward compatibility:** preserve the current Alawala application ID, Room database name, and legacy Alawala business records. Existing records remain under business ID 1 unless the owner explicitly migrates them.
10. **Release discipline:** no production release until migration, tenant-isolation, backup/restore, regression, security, and upgrade tests pass.

## Delivery phases

### Phase 1 — Safe foundation
- Keep the existing Alawala installation and data intact.
- Complete an inventory of every entity, DAO, repository, report, backup and screen that reads or writes business data.
- Add ownership to all business-owned tables through additive Room migrations.
- Add tests proving old records migrate to business 1 and that tenant boundaries hold.

### Phase 2 — Universal setup and configuration
- First-run business setup with business type templates.
- Business profile editor and business switcher.
- Configurable categories, units, currency, financial year, document branding and numbering.
- Enable/disable optional modules without deleting their data.

### Phase 3 — Complete operations
- Finish business-scoped inventory, purchasing, projects, employees, attendance, payroll, assets and reminders.
- Link stock, purchasing, project costing and finance with validated tenant-safe relationships.

### Phase 4 — Accounts and cloud services
- Secure registration, login, password recovery and session management.
- Tenant-aware backend APIs, encrypted sync and conflict handling.
- Cross-device backup and restore, account deletion and data export.

### Phase 5 — Plans and commercial launch
- Server-enforced Free, Premium and Business entitlements.
- Validate a payment provider that supports Sri Lankan merchant onboarding and the intended target markets.
- Billing lifecycle, receipts, cancellation, refunds and support process.
- Admin monitoring, privacy policy, terms and production release checklist.

## Current limitations

The existing application is an offline Android app originally built for Alawala Aluminium. The current multi-business implementation is partial: only some tables and workflows have business ownership. Account registration, complete tenant isolation, cloud multi-user access, subscription enforcement, and payment processing are not yet delivered. This specification is a target, not a statement of completed functionality.
