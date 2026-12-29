# BizFlow — Product and Migration Roadmap

Status: brand rename started; public multi-user and subscription features are not yet implemented.

## Product identity
- Public product name: BizFlow.
- Previous product/business identity: Alawala Aluminium.
- The existing Android application ID and Room database name must remain unchanged during the brand-only update so installed users retain their existing app data and can receive compatible updates.
- The original Alawala Aluminium business profile and all its records remain the legacy tenant/business. Do not rename that profile automatically: it is customer/business data, not the app brand.

## Product direction
BizFlow is intended to serve individuals and businesses, not only aluminium contractors. It will offer:
- Free plan: core personal/business tools with configurable usage limits.
- Premium plan: advanced tools and higher limits.
- Business plan: team and multi-business workflows for companies.

Exact plan entitlements, limits, prices, billing intervals, and payment provider are pending product and payment-provider validation. Do not hard-code assumed prices or mark features as premium until entitlements are implemented and tested.

## Required platform foundations
1. Account registration, sign-in, recovery, and secure session management.
2. Tenant/business ownership and authorization on every server request.
3. Data isolation for reads, writes, search, exports, reports, backups, and background sync.
4. Subscription entitlement checks enforced by the backend, not only by hiding UI.
5. Payment integration with a provider that supports Sri Lankan merchant onboarding and subscription/payment verification.
6. User data export, backup, restore, account deletion, privacy notice, and support process.
7. A migration path for existing offline Alawala users that preserves their local database and associates their existing records only with the legacy business ID 1.

## Existing application safety rules
- Keep `applicationId = com.aistudio.alawalaaluminium.mzkqrw.migrated` unchanged unless a separately planned migration proves upgrade continuity.
- Keep Room database name `alawala_aluminium.db` unchanged.
- Do not rename internal Kotlin packages, Room entities, database tables, or legacy business profile fields as part of the brand-only update.
- Existing Alawala business profile details and customer, invoice, quotation, supplier, finance, and backup records must remain intact.
- Multi-business isolation is still a design checkpoint. Do not treat the current partial businessId columns/repository as a completed multi-tenant implementation.
- Do not release an APK until database migration, business-isolation, backup/restore, build, and regression tests pass.

## Delivery sequence
1. Brand-only update (display name, project metadata, visual identity) with no database or application ID change.
2. Complete and test multi-business data isolation and business switching.
3. Add secure account/authentication and cloud tenant model.
4. Add Free/Premium/Business entitlements and plan management.
5. Validate a Sri Lanka-supported payment provider and implement verified payment lifecycle.
6. Add admin tools, operational monitoring, privacy/support pages, and production release checks.

## Current implementation status
- Android launcher label updated to BizFlow on branch `feature/multi-business-system`.
- Gradle root project name and `metadata.json` updated to BizFlow.
- Android application ID, Room database name, Kotlin package names, and existing business profile defaults intentionally unchanged.
- No account registration, cloud multi-tenant service, subscription enforcement, payment integration, or production APK has been delivered by this brand-only change.

## Universal-business product specification

The broader product target, including business-type templates, configurable modules, operations, reporting, tenant-isolation principles and phased public launch, is defined in [BIZFLOW_UNIVERSAL_PRODUCT_SPEC.md](BIZFLOW_UNIVERSAL_PRODUCT_SPEC.md).

The app must be suitable for different business models without creating separate app versions for each industry. Business templates are editable starting configurations. This is a target architecture; it does not mean all modules or public multi-user services are already available.
