# Finance ↔ Bank Ledger Integration — Implementation Plan

**Target branch:** `feature/multi-business-system`  
**Status:** design/acceptance criteria; implementation not yet claimed  
**Date:** 2026-12-31

## Goal

Link existing invoice receipts, supplier payments and ordinary Finance transactions to a selected business-owned bank account without changing historical records, double-posting amounts, or mixing tenants/currencies.

## Required source mapping

- Invoice receipt: source type `INVOICE_RECEIPT`, source record/payment ID, invoice ID, bank account ID.
- Supplier payment: source type `SUPPLIER_PAYMENT`, source record/payment ID, supplier/purchase reference, bank account ID.
- General finance transaction: source type `FINANCE_TRANSACTION`, finance transaction ID, bank account ID.
- Cash transactions remain cash-only. Do not create bank ledger entries for cash or unspecified payment methods.
- Historical records remain unchanged unless the user explicitly performs a reviewed migration; never infer a bank account from free-form text.

## Posting rules

1. Use the active business ID from the authenticated/current business context for every lookup and write.
2. Verify that the selected bank account belongs to that business, is active, and uses the transaction currency.
3. Use a single database transaction to save the source payment and its bank-ledger posting.
4. Enforce idempotency with a unique business-scoped source-type/source-ID key. Retrying a save must not create a second bank posting.
5. Use direction consistently: incoming invoice receipt = CREDIT; supplier payment/expense = DEBIT. Validate positive finite decimal-safe amounts.
6. Editing a posted source payment must update its linked bank entry transactionally; deleting/voiding a posted payment must create an auditable reversal, not silently erase ledger history.
7. If a payment is split across multiple accounts, represent explicit allocation rows whose sum equals the source payment; do not silently split or round.
8. Do not allow account currency mismatch without an explicit exchange-rate/conversion record.
9. Bank account opening balances are not finance income or expense and must not be reposted as ordinary transactions.

## UI requirements

- Add an optional “Paid to / Received in” bank account selector only when payment method is Bank.
- Show bank name and masked account number only; never show or persist a full account number in payment UI.
- Keep Cash, Bank and other payment methods distinct.
- For split payments, show allocations and validate the allocation total before save.
- Display the linked bank transaction in invoice receipt, supplier payment and finance transaction details.
- Provide clear states for unlinked historical bank payments; do not auto-link them.

## Tenant, integrity and recovery tests

- Business A cannot select or post to Business B bank accounts.
- A source payment and its bank posting commit or roll back together.
- Duplicate submit/retry produces exactly one ledger entry.
- Invoice partial receipts and multiple receipts update the correct invoice balance and bank balance.
- Supplier partial payments and reversals preserve supplier balances and bank balances.
- Finance expense edits/reversals preserve reports and bank balances.
- Cash and non-bank methods never create bank ledger entries.
- Currency mismatch is rejected unless conversion data is present.
- Backup/restore preserves source links and rejects broken/cross-tenant references.
- Sync retry/conflict does not duplicate postings; tombstones/reversals are deterministic.
- Reconciliation cannot close while linked bank transactions are duplicated or invalid.

## Implementation sequence

1. Inspect existing invoice payment, supplier payment, Finance transaction entities/DAOs/repositories and current bank ledger source model.
2. Add nullable bank-account/source linkage using additive Room migration; preserve all existing rows.
3. Add repository-level atomic posting service and unique idempotency constraint.
4. Integrate invoice receipts, supplier payments, and general Finance transactions one workflow at a time.
5. Add edit/reversal and optional allocation support.
6. Extend backup/restore and cloud sync payload/merge validation for linkage fields.
7. Add Sinhala, English and Tamil labels and validation messages.
8. Run migration, tenant-isolation, repository integration, backup/restore and exact-head CI tests.
9. Complete physical-device tests before declaring the workflow ready.

## Explicit non-goals

- No automatic bank login, scraping or credential storage.
- No automatic account inference from historical payment-method text.
- No silent currency conversion.
- No production Cloudflare deployment, release, merge or Play Store publication without separate authorization.

## Completion evidence required

Mark this work complete only after source implementation, additive migration, automated regression tests, exact-head validation and APK workflows all pass, and the Android workflow is exercised on a physical device.
