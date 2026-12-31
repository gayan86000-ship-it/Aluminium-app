# BizFlow ERP — Inventory & Purchase Order Implementation Design

**Status:** design baseline; not implemented  
**Branch:** `feature/multi-business-system`  
**Date:** 2026-12-31

## Why this is separate from the current purchase history

The current `PurchaseEntity` / `PurchaseItemEntity` represent completed purchase records with totals and payment status. They do not model an order that can be drafted, approved, sent, partially received, or cancelled. Reusing these tables as a Purchase Order would risk changing existing purchase history and double-posting stock/payables.

The current inventory item also stores `quantityOnHand` as a mutable total, and inventory movements currently have only PURCHASE, USED and ADJUSTMENT types. The next implementation must preserve historical records and make the movement ledger the auditable source of stock changes.

## Proposed additive data model

All new business-owned rows must include `businessId`, with indexes for tenant-scoped lookups.

- `purchase_orders`: businessId, orderNumber, supplierId, supplier snapshot fields, orderDate, expectedDate, status, currencyCode, subtotal, discount, tax, total, notes, approvedAt, sentAt, createdAt, updatedAt.
- `purchase_order_items`: businessId, purchaseOrderId, inventoryItemId (nullable for non-stock lines), description snapshot, orderedQty, unit, unitCost, receivedQty, rejectedQty, lineTotal, sortOrder.
- `goods_receipts`: businessId, receiptNumber, purchaseOrderId, supplierId, receivedAt, status, notes, createdAt.
- `goods_receipt_items`: businessId, goodsReceiptId, purchaseOrderItemId, inventoryItemId, acceptedQty, rejectedQty, unitCost, rejectionReason.
- `supplier_returns` and `supplier_return_items` (later milestone): businessId, sourceReceiptId, inventoryItemId, returnedQty, reason, status, createdAt.
- Extend stock movement taxonomy with RECEIPT, SALE, PROJECT_ISSUE, RETURN_IN, RETURN_OUT, TRANSFER_IN, TRANSFER_OUT and OPENING_BALANCE; retain compatibility with existing PURCHASE/USED/ADJUSTMENT values.
- Add warehouse/location tables and transfer headers/items in a later additive migration.

## Required invariants

1. Every parent and child lookup/mutation is scoped by the active business ID.
2. Supplier and inventory item references must belong to the same business as the order/receipt.
3. Ordered, accepted, rejected and returned quantities must be non-negative; accepted + rejected cannot exceed outstanding ordered quantity.
4. A receipt can be posted exactly once. Posting is transactional and creates stock movements and payable/purchase accounting entries atomically.
5. Editing or deleting a posted receipt is prohibited; use a controlled reversal/return workflow with audit history.
6. Partial receipts leave the PO in PARTIALLY_RECEIVED; full accepted/rejected resolution moves it to RECEIVED; cancellation is blocked once received quantities exist unless a remaining balance is explicitly cancelled.
7. Inventory on-hand must reconcile to opening balances plus posted movements. Do not silently mutate stock totals independently of the ledger.
8. Negative stock policy must be explicit per business and checked transactionally.
9. Existing `purchases`, `purchase_items`, inventory items and movement history must be preserved; do not auto-convert old purchase history into new POs without a verified migration strategy.
10. Backup/restore and cloud sync schemas must include every new table and relationship before feature exposure.

## UI workflow

Draft PO → add supplier and item rows → approve → mark sent → receive all or part → inspect accepted/rejected quantities → post GRN → update stock/payables once → view PO and receipt history. Include cancel/reopen rules and clear status labels.

## Tests required before marking complete

- Room migration from the currently shipped schema with real fixture data.
- Cross-business supplier/item/PO/receipt reference rejection.
- Partial receipt, full receipt, rejected/damaged quantities and cancellation state transitions.
- Double-tap/retry/idempotency test proving stock and payable entries are posted once.
- Rollback test when any posting operation fails.
- Ledger reconciliation tests for opening balance + receipts + issues + returns + adjustments.
- Backup/restore and sync round-trip with multiple businesses.
- UI tests for offline operation and small-screen forms.

## Sequencing

1. Complete DAO and parent-child tenant audit; keep current data safe.
2. Implement additive Room entities, DAOs, migration and restore validation.
3. Implement repository transactions and idempotent posting.
4. Implement PO/GRN UI and status transitions.
5. Add ledger reports and label/scanner integration.
6. Verify CI, migrations and physical-device workflows.

**Not included in this design:** QR verification tokens for invoice/quotation/PO. Those require a separate security design and authenticated verification endpoint; never encode customer financial details directly in a QR.
