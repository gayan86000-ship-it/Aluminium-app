# Separate Android Application Architecture Baseline

**Scope:** Keep Alawala Aluminium and BizFlow ERP as two independent Android applications.
**BizFlow target branch:** `feature/multi-business-system`
**Status:** architecture boundary and verification baseline; not a claim that both repositories currently contain complete source projects.

## Non-negotiable separation

- Do not merge the repositories, source trees, databases, app identities, signing keys, release tracks, or business data.
- Alawala Aluminium remains the single-business app for Alawala Aluminium.
- BizFlow ERP remains the separate multi-business ERP application.
- Do not copy Alawala customer, invoice, payroll, finance, or business records into BizFlow (or vice versa).
- Do not point either app at the other app's Room database or reuse its database name.
- Keep each app's applicationId, namespace, package structure, versioning, signing configuration, and backup/restore format independently managed.
- Any future interoperability must use an explicitly designed, authenticated export/import or API contract, never shared local storage.

## Shared engineering standards

Both applications should independently use:

- Kotlin for application source.
- Jetpack Compose and Material 3 for UI.
- Room for structured local persistence.
- Kotlin Coroutines and Flow for asynchronous data access.
- ViewModel + Repository boundaries.
- Offline-first behavior: local writes succeed without network; sync is an additional capability and must not be required for core workflows.
- Additive, tested Room migrations; never discard existing business data during schema changes.
- Automated unit and repository/database tests, plus physical-device verification for file sharing, PDF/JPG generation, camera/barcode and backup/restore features.

A shared technology standard does not mean shared source code, shared database, or shared business data.

## Repository audit evidence (2026-12-31)

### BizFlow ERP

Repository: `gayan86000-ship-it/Aluminium-app`
Working branch: `feature/multi-business-system`

The branch's `app/build.gradle.kts` includes Compose, Material 3, Navigation Compose, Room runtime/KTX/compiler, Coroutines, ViewModel and AndroidX lifecycle dependencies. It sets minSdk 26 and targetSdk 36. The Android manifest declares the app entry activity and FileProvider.

Existing protected BizFlow identity/data constraints remain in force: preserve its established applicationId, Room database name and all existing business records. Work only on `feature/multi-business-system`; do not change main, merge, deploy, or publish a release without separate authorization.

### Alawala Aluminium

Repository: `gayan86000-ship-it/alawala-aluminium-android`
Default branch: `main`

Gemini AI Studio reported that a complete Kotlin/Compose/Material 3 + Room application had been built and its unit tests/build passed. That report is not independent verification.

The currently committed `alawala-android-project.zip` was inspected at archive metadata level through its GitHub contents response. It is a small archive containing a limited Gradle scaffold and a Java `MainActivity.java`, not a complete Kotlin + Compose + Room project. The repository root also contains a workflow that attempts to unzip this archive and build it. Therefore the repository artifact currently available here does not substantiate the AI Studio completion claim and cannot yet be treated as the canonical complete project.

Do not replace the Alawala repository contents or alter its main branch based on assumptions. Obtain/export the complete current Android Studio project ZIP from the actual AI Studio project, then inspect its Gradle files, manifest, Kotlin sources, Room entities/DAOs/database/migrations, tests, and build output before proposing source changes.

## Verification checklist

- [ ] Confirm the complete Alawala AI Studio project export is available and matches the app currently shown in the emulator.
- [ ] Verify Alawala uses Kotlin, Compose, Material 3, Room, Coroutines/Flow and offline-first repositories from actual source, not only the AI Studio summary.
- [x] Verify BizFlow's Gradle configuration includes Compose, Material 3, Room, Coroutines and Navigation Compose.
- [ ] Verify both apps have distinct application IDs, Room database names, signing configurations and backup formats.
- [ ] Verify each app builds independently from its own repository.
- [ ] Run each app's unit/database/migration tests independently.
- [ ] Test each APK on an Android device; do not treat a CI artifact or emulator compile as physical-device validation.
- [ ] Confirm no shared database, tenant data, business records, release pipeline or accidental cross-app dependency exists.

## Acceptance rule

Do not mark this baseline complete until both source repositories have been inspected and independently built/tested. This document records the intended architecture and the current evidence gap; it does not claim the Alawala project has been repaired or that either app has passed a new build in this session.


## BizFlow native Android implementation verification (2026-12-31)

The BizFlow branch source was inspected after this baseline was first committed:

- `app/build.gradle.kts` applies the Android application, Kotlin Compose and KSP plugins. Dependencies include Jetpack Compose UI, Material 3, Navigation Compose, Room runtime/KTX/compiler, lifecycle ViewModel/runtime, and Kotlin Coroutines Android/Core.
- Android configuration uses minSdk 26 and targetSdk 36. Preserve the existing applicationId and signing setup; do not change app identity as a casual cleanup.
- `AlawalaDatabase` is a Room database with schema version 11 and additive migration registrations from 1→2 through 10→11. The existing database filename is `alawala_aluminium.db`; it must be preserved to protect installed BizFlow users' data.
- The application container constructs the Room database and repositories locally. ViewModels expose database-backed Flow/StateFlow streams. The cloud gateway is separate from local business data operations; a network outage must not be treated as permission to discard local records.
- Existing tenant-aware repositories and tests cover multiple-business separation for key sales, people/finance, stock and purchasing workflows. Full DAO/call-site tenant audit remains open.
- Current schema declaration has `exportSchema = false`; formal migration schema export and upgrade testing on realistic legacy database files remain required.

### Exact-head CI evidence

For commit `8f60816a09a85644b0c8bc2beb63997643c45c06` on `feature/multi-business-system`, GitHub Actions completed successfully:

- Multi-business validation run `52928350336`: Cloudflare syntax/API tests, Android debug APK build and `:app:testDebugUnitTest` all passed.
- BizFlow APK run `52928350415`: APK build and unit tests passed; artifact upload succeeded. The production-release step was skipped on the feature branch.
- These are CI build/unit-test results, not a physical-device acceptance test, production-signed public release, Play Store publication, or proof that every workflow has been end-to-end tested.

### Remaining engineering work

- [ ] Export Room schemas and add migration tests using representative pre-existing databases; verify every supported upgrade path without data loss.
- [ ] Complete a DAO-by-DAO and repository-call-site tenant-isolation audit, including reports, exports, backup/restore and sync.
- [ ] Confirm all core workflows remain fully usable with airplane mode enabled; test failed sync, retry and conflict recovery without losing local writes.
- [ ] Clarify that current cloud backup JSON namespacing is backup transfer, not incremental real-time synchronization.
- [ ] Complete exact-head CI after each subsequent source change and test the APK on a real Android device.
- [ ] Keep Alawala Aluminium and BizFlow ERP independently installable, independently backed up and independently released; never merge their data stores.
