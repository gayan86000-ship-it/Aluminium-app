# BizFlow ERP — Inventory & Purchase Order Implementation Design

**Status:** partially implemented in source; CI and device verification pending  
**Branch:** `feature/multi-business-system`  
**Date:** 2026-12-31

## Why this is separate from the current purchase history

The current `PurchaseEntity` / `PurchaseItemEntity` remain completed purchase records with totals and payment status. They are not reused as purchase orders. The new workflow uses additive tables so existing purchase history and Alawala business data are preserved.

## Implemented source foundations (not yet CI-verified at this revision)

- Room schema v10 adds `purchase_orders`, `purchase_order_items`, `goods_receipts`, `goods_receipt_items`, `supplier_returns`, and `supplier_return_items`; migration 9→10 creates the tables and indexes without rewriting old purchase rows.
- Every new record has `businessId`; DAO reads and mutations used by the workflow are tenant-scoped. Full-table reads are limited to full-backup export.
- Draft purchase orders support supplier snapshot, item snapshot, unit, quantity, unit cost, discount, tax, currency and generated PO number.
- Draft PO edits are blocked after a posted receipt. Status transitions support DRAFT → APPROVED → SENT, partial/full receipt states and cancellation before receipt.
- Goods receipt posting runs in a Room transaction, validates PO/supplier/item tenant relationships and remaining accepted quantity, updates stock and average cost for linked inventory items, and writes PURCHASE movements. A posted GRN is immutable through the current UI/service.
- Supplier return posting runs transactionally, requires an inventory item and sufficient on-hand quantity, decreases stock and writes a SUPPLIER_RETURN movement. When linked to a GRN, it checks the accepted quantity remaining for return.
- Backup JSON format v5 includes the new records. Restore parsing, atomic restore insertion, ID/business/parent relationship validation and legacy backup compatibility were extended.
- Business Operations has Purchase Orders, Goods Receipts and Supplier Returns sections. Current first UI iteration creates one stock/non-stock line per PO and receives one line per GRN; multi-line editor improvements remain open.
- Sinhala/Tamil labels for the new purchasing sections and key actions were added.

## Known limitations / remaining work

- Exact-head GitHub Actions build and validation for the latest revision are still pending; do not treat the feature as verified until both pass.
- No real Room 9→10 migration fixture test or physical-device workflow test has been completed.
- The current receipt workflow posts a GRN directly; a separate editable GRN draft screen and explicit duplicate-tap/idempotency UI guard are still needed.
- Rejected quantities are recorded separately and do not reduce outstanding accepted quantity; supplier replacement deliveries can be received later. This policy needs UI explanation and tests.
- Supplier returns reduce stock, but supplier credit notes, payables, and finance-ledger postings are not automatically created. No accounting impact is claimed.
- PO/GRN/return forms currently support a single item line; multi-line entry and document preview/export are outstanding.
- Warehouse/location/transfer, reorder notifications, stock valuation reports, batch/serial/expiry and invoice stock posting are not yet implemented.
- QR verification remains separate: do not encode customer or financial details in QR. Secure QR requires opaque tokens and a live verification endpoint.

## Required invariants and tests before completion

1. All parent and child lookups/mutations use the active business ID.
2. Supplier, inventory, PO, GRN and return references must belong to the same business.
3. Ordered and accepted quantities are finite and non-negative; accepted quantity cannot exceed the outstanding ordered quantity. Rejected quantities are tracked but do not fulfil the order.
4. Posting a GRN must be atomic: receipt header/items, stock quantity, weighted average cost and movement rows either all commit or all roll back.
5. A posted GRN cannot be edited/deleted; corrections require a separately audited reversal workflow.
6. Full accepted quantity moves the PO to RECEIVED; some accepted quantity moves it to PARTIALLY_RECEIVED; rejected-only receipts leave the PO status unchanged.
7. Supplier returns cannot exceed available stock or accepted quantity remaining on the linked GRN.
8. Inventory on-hand must reconcile to opening balances plus posted movements.
9. Existing purchases, purchase items, Alawala business ID 1, database name and user data remain preserved.
10. Backup/restore round-trips every new table and rejects cross-business or missing parent references before deleting current data.

## Remaining sequence

1. Pass latest exact-head validation and APK build; fix every compile/test issue.
2. Add Room migration fixtures, tenant-isolation, partial/full receipt, rejected quantity, supplier return, rollback and backup/restore tests.
3. Expand PO and GRN forms to multi-line entry and add editable GRN drafts with safe post-once handling.
4. Add supplier credit/payable accounting only after explicit ledger rules and tests are designed.
5. Add warehouse/transfer, reorder alerts, valuation reports and invoice stock posting.
6. Verify scanner on physical Android devices and add secure QR only after the verification service exists.

**Not included in this implementation:** QR verification tokens for invoice/quotation/PO. Those require a separate security design and authenticated verification endpoint.
