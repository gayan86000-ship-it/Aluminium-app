# BizFlow ERP — Bank Reconciliation and Document QR Security Design

**Status:** design baseline only; implementation remains open  
**Branch:** `feature/multi-business-system`  
**Date:** 2026-12-31

## A. Proper bank accounts and reconciliation

### Current limitation

The current app has business-profile bank display fields and generic `FinancialPositionItemEntity(type=BANK)` opening-balance entries. Finance transactions currently use a free-form payment method. These are not a multi-account bank ledger and cannot reliably reconcile two accounts at the same bank. Do not describe the current UI as bank reconciliation.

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
10. Backup/restore, sync, reports and business switching include account ownership and reconciliation state.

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
- Sign tokens server-side using a managed secret, rotate keys with key IDs, verify signature and expiry server-side. Never embed signing secrets in the Android APK.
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

## Non-goals

- No bank data scraping or automatic bank login.
- No storage of bank credentials.
- No direct payment gateway or automatic subscription billing.
- No claim of implemented bank reconciliation or QR verification until code, tests and live endpoint evidence exist.
