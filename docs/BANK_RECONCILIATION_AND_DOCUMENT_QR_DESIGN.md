# BizFlow ERP — Bank Reconciliation and Document QR Security Design

**Status:** partial Android implementation on `feature/multi-business-system`; Finance integration, incremental bank sync and full reconciliation controls remain open  
**Branch:** `feature/multi-business-system`  
**Date:** 2026-12-31

## A. Proper bank accounts and reconciliation

### Current limitation

The current app has business-profile bank display fields and generic `FinancialPositionItemEntity(type=BANK)` opening-balance entries. Finance transactions currently use a free-form payment method. These are not a multi-account bank ledger and cannot reliably reconcile two accounts at the same bank. Do not describe the current UI as bank reconciliation.

### Implemented on the feature branch (not yet production-released)

- Additive Room v10→v11 migration creates business-scoped bank accounts, bank ledger transactions, statement rows and reconciliation snapshots; existing Alawala data and database identity are retained.
- Bank account creation stores bank/account name, branch, currency, opening balance/date and a masked account number. Full numeric account numbers are masked to their last four digits before storage.
- Manual credit/debit entries are tied to a specific active-business bank account; tenant, active-account, positive amount and opening-date checks are applied.
- Manual statement rows can be entered and matched one-to-one to ledger entries by same account, direction and exact amount tolerance. Duplicate statement row keys and double-matching are rejected.
- Reconciliation computes book balance from opening balance and ledger entries, compares the entered statement closing balance, requires all manually entered statement rows to be matched, and closes only at a zero difference. Non-zero differences remain open for review; open snapshots can be updated, closed snapshots cannot be overwritten.
- Bank accounts, ledger entries, statement rows and reconciliation snapshots are included in backup/restore with tenant and parent-reference validation.
- The Android cloud backup upload serializes the full BackupManager JSON under the existing `androidAppBackup` namespace, so these bank collections travel with a full backup upload; this is backup-based transfer, not incremental/real-time bank-ledger sync or conflict-aware merge.
- A new Accounts → Bank Account Ledger & Reconciliation screen exposes these workflows.

**CSV import now implemented on the feature branch:** a UTF-8 CSV parser handles comma/semicolon/tab delimiters, quoted fields, common date formats, debit/credit validation, SHA-256 row keys and duplicate-row rejection. The Bank Ledger screen opens a CSV document picker and provides editable column-index mapping with header preview; parsed rows are submitted together to the existing tenant-scoped import transaction. Import is limited to CSV/text formats up to 10 MB. A separate statement-file registry/hash, richer data-row preview/editing, bank-specific format presets and locale-specific number-format selection remain open. Manual statement-row entry is still supported. Grouped matching, audited adjustments, reversal/correction flows, reconciliation period locking, transaction edit/delete and linkage from existing invoice/supplier finance payments to bank accounts remain open. Do not claim the whole finance ledger is account-linked yet. Exact-head GitHub validation and APK workflows passed for commit `2037b2ffc61d93d83952230d524a7d97b27eb2a1` (validation run `52920629935`; APK run `52920630362`). Real-device validation remains open.

### Proposed additive entities

- `bank_accounts`: id, businessId, bankName, accountName, maskedAccountNumber (full account number encrypted at rest if truly required), branch, currencyCode, openingBalance, openingBalanceDateMillis, isActive, createdAt, updatedAt.
- `bank_transactions`: id, businessId, bankAccountId, transactionDateMillis, valueDateMillis, direction, amount, reference, description, sourceType, sourceId, status, createdAt.
- `bank_statement_imports`: id, businessId, bankAccountId, importedAt, statementStartMillis, statementEndMillis, fileHash, importStatus.
- `bank_statement_lines`: id, businessId, importId, bankAccountId, transactionDateMillis, valueDateMillis, description, reference, debit, credit, externalLineKey, matchStatus, matchedBankTransactionId.
- `bank_reconciliations`: id, businessId, bankAccountId, statementEndMillis, statementClosingBalance, calculatedBookBalance, difference, status, completedAt, createdAt.
- `bank_reconciliation_matches`: id, businessId, reconciliationId, statementLineId, bankTransactionId, matchedAt, matchedBy.

All account and child references must be tenant-scoped. Account currency must match the transaction currency unless an explicit exchange conversion record exists. Store money in the existing currency precision convention and use exact decimal-safe arithmetic where practical; do not use fuzzy floating-point equality for reconciliation.

### Workflow and controls

1. Create bank account and opening balance (separate from generic balance-sheet assets).
2. Link bank receipts/payments to a specific account, not only a string payment method.
3. Import CSV statement with preview, column mapping and duplicate-file/line detection. Do not claim universal PDF parsing.
4. Suggest matches by amount/date/reference, but require user confirmation for ambiguous matches.
5. Support one-to-one and explicitly supported grouped matches; never silently mark unmatched entries reconciled.
6. Reconciliation summary shows opening balance, book transactions, statement balance, outstanding deposits/payments and difference.
7. Close reconciliation only when difference is zero or an authorized adjustment is explicitly recorded with audit reason.
8. Posted reconciliation is immutable; corrections use reversal/new reconciliation.
9. Keep cash transactions separate from bank accounts.
10. Backup/restore includes account ownership and reconciliation state. Cloud transfer currently carries the full backup payload; incremental sync, conflict handling and merge validation for bank records are not implemented.

### Tests

- Cross-business account/transaction/statement line references rejected.
- Duplicate statement imports and duplicate line hashes detected.
- Matching and unmatching preserve balances.
- Grouped matches calculate correctly.
- Unmatched items remain visible.
- Closing with non-zero difference is blocked unless an explicit audited adjustment is created.
- Restore rollback and multi-business backup round-trip.
- Currency mismatch and precision edge cases.

## B. Invoice / Quotation / Purchase Order QR codes

### Security requirements

- Do not put customer personal details, addresses, line items, balances, or payment secrets directly into QR payloads.
- QR should contain a versioned opaque verification URL/token only, e.g. a random high-entropy token or signed compact payload referencing a server-side document record.
- Verification endpoint must return only minimal public verification fields: business display name, document type/number, issue date, total/currency and current validity/status, subject to owner-approved disclosure.
- Tokens must be unguessable, revocable, rate-limited and scoped to one document; avoid sequential database IDs as bearer tokens.
- For online verification, a cryptographically random 256-bit opaque bearer token is sufficient when only its SHA-256 hash is stored server-side and each token is scoped, revocable, expiring and rate-limited. A signing secret is not needed for this database-backed design; never embed any server secret in the Android APK.
- If offline QR verification is desired, it needs a separately reviewed public-key signature design and explicit privacy policy; do not improvise.
- QR creation must not imply that a document is legally verified unless the server verification endpoint is live and returns an authenticated result.
- Existing PDFs/JPGs must continue to work when QR is unavailable; show a clear "verification unavailable" state rather than a fake code.

### Rollout sequence

1. Audit current Cloudflare Worker auth, database schema, domain/HTTPS and public endpoint exposure.
2. Define minimal public verification schema and privacy notice.
3. Implement token creation, server-side signing, revocation and verification rate limits.
4. Add QR to Invoice and Quotation templates, then Purchase Order after PO lifecycle exists.
5. Test forged, expired, revoked, cross-business and copied-token cases.
6. Only then enable QR in production document exports.

### Server-side implementation status

<badge>Staging deployed and live smoke-tested</badge>

- Added authenticated `POST /documents/verification` for Invoice, Quotation and Purchase Order QR registration, plus public `GET /verify/{token}` and authenticated `POST /documents/verification/revoke`.
- QR issuance loads the signed-in account's `app_data` cloud backup and checks the requested document ID and Business ID against the saved `androidAppBackup`. It derives the document number, date, total, currency and status from that record and rejects mismatches, unknown documents, cross-account references and unapproved purchase orders.
- The token is 256-bit random. Only its SHA-256 hash is stored in D1; the raw token is returned once as a verification URL. Reissuing a token revokes the previous token for that document. Tokens expire after two years.
- Public results expose only business name, document type/number, issue date, total, currency and status. They do not expose owner IDs, token hashes, customer details, line items, addresses or payment notes. The result explicitly says it matches the BizFlow cloud record at QR registration time and does not independently certify payment settlement, delivery or legal validity.
- Added a 30-request-per-IP-hash-per-minute public verification limit; the raw client IP is not stored in the rate-limit table.
- Added D1 migrations `0010_document_qr_verification.sql` and `0011_document_qr_business_name.sql`. Both have been applied to the isolated `bizflow-erp-staging` D1 database.
- Deployed to the BizFlow staging Worker `bizflow-erp-staging-api` at `bizflow-erp-staging-api.gayan86000.workers.dev`. Active deployment ID: `447757b7-cce9-4ee7-9cac-18f24aa43761`. The content-only Worker update preserved its existing DB and email-service bindings.
- Automated tests cover input validation, cloud-record ownership, cross-business rejection, tampered amounts, Invoice/Quotation/Purchase Order registration, opaque token storage, minimal disclosure, reissue revocation, owner-scoped revocation, expiry, rate limiting and HTTP route authentication.
- GitHub validation run `52937076442`: Worker syntax checks, QR/security unit tests and live staging end-to-end tests passed. The workflow registered a temporary test account, synced synthetic invoice/quotation/purchase-order records, issued and verified each QR, checked the business name/date/amount and privacy disclosure, revoked each token and confirmed revoked tokens no longer verify. The temporary account, cloud backup and all three QR rows were deleted after the run; a D1 count check confirmed zero remaining test users, backups or QR records. Android/Gradle validation in that run was still running when this note was updated.
- Important scope: the server verifies that submitted document details match the account's synced BizFlow cloud backup. Since the Android client controls what it uploads, this is not a cryptographic proof that the original paper/PDF was never altered before sync.

### Remaining work before customer-facing QR release

- [x] Add Android `CloudflareSyncGateway` operations for authenticated Invoice, Quotation and Purchase Order QR issuance/revocation, plus public token verification without sending an account bearer token. The client validates HTTPS verification links and restricts public verification to the configured API host.
- [x] Integrate Invoice and Quotation PDF/JPG exports with QR rendering on a dedicated verification page/section.
- [x] Add Purchase Order PDF/JPG export and expose share actions in the Purchase Orders list; QR issuance uses the PO's business and document revision.
- [x] Add an in-app QR scanner and verification screen using the existing CameraX/ML Kit scanner, plus manual verification-link entry and explicit verified/unverified result states.
- [x] Upload a fresh full backup before first QR issuance; cache the returned URL encrypted with Android Keystore. Cache identity includes the document revision so edited documents receive a new QR and the server revokes the prior token.
- [x] Preserve ordinary PDF/JPG export when the account is not connected or the verification API is unavailable; in that case no fake QR is printed and a clear message is shown.
- [x] Exclude the Android Keystore-encrypted cloud session/QR preference file from Android Auto Backup and device transfer.
- [ ] Exact-head Android build/unit-test validation and staging end-to-end tests for all three document types after Android integration.
- [ ] Repeat with a real user-owned staging account and real synced documents; scan printed/exported QR codes on physical Android devices.
- [ ] Production Worker and Production D1 QR endpoints/migrations have not been deployed. Production rollout requires separate authorization and review.
- [ ] Physical Android-device testing and Play compliance review remain open.

## Non-goals

- No bank data scraping or automatic bank login.
- No storage of bank credentials.
- No direct payment gateway or automatic subscription billing.
- No claim of implemented bank reconciliation or QR verification until code, tests and live endpoint evidence exist.
