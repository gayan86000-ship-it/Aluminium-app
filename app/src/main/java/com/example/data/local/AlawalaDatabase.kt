package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        BusinessProfileEntity::class,
        CustomerEntity::class,
        InvoiceEntity::class,
        InvoiceItemEntity::class,
        InvoicePaymentEntity::class,
        QuotationEntity::class,
        QuotationItemEntity::class,
        EmployeeEntity::class,
        AttendanceEntity::class,
        FinanceTransactionEntity::class,
        FinancialPositionItemEntity::class,
        SupplierEntity::class,
        InventoryItemEntity::class,
        ProjectEntity::class,
        ProjectCostEntity::class,
        PurchaseEntity::class,
        PurchaseItemEntity::class,
        InventoryMovementEntity::class,
        BusinessReminderEntity::class,
        AssetEntity::class,
        PurchaseOrderEntity::class,
        PurchaseOrderItemEntity::class,
        GoodsReceiptEntity::class,
        GoodsReceiptItemEntity::class,
        SupplierReturnEntity::class,
        SupplierReturnItemEntity::class,
        BankAccountEntity::class,
        BankLedgerTransactionEntity::class,
        BankStatementLineEntity::class,
        BankReconciliationEntity::class
    ],
    version = 11,
    exportSchema = false
)
abstract class AlawalaDatabase : RoomDatabase() {
    abstract fun businessProfileDao(): BusinessProfileDao
    abstract fun customerDao(): CustomerDao
    abstract fun invoiceDao(): InvoiceDao
    abstract fun quotationDao(): QuotationDao
    abstract fun employeeDao(): EmployeeDao
    abstract fun attendanceDao(): AttendanceDao
    abstract fun financeDao(): FinanceDao
    abstract fun financialPositionDao(): FinancialPositionDao
    abstract fun businessOperationsDao(): BusinessOperationsDao
    abstract fun bankLedgerDao(): BankLedgerDao

    companion object {
        const val DATABASE_NAME = "alawala_aluminium.db"

        private val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS financial_position_items (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, type TEXT NOT NULL, name TEXT NOT NULL, amount REAL NOT NULL, asOfDateMillis INTEGER NOT NULL, notes TEXT NOT NULL, updatedAt INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_financial_position_items_type_asOfDateMillis ON financial_position_items(type, asOfDateMillis)")
            }
        }


        private val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS suppliers (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, phone TEXT NOT NULL, whatsapp TEXT NOT NULL, address TEXT NOT NULL, email TEXT NOT NULL, notes TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS inventory_items (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, sku TEXT NOT NULL, name TEXT NOT NULL, category TEXT NOT NULL, unit TEXT NOT NULL, quantityOnHand REAL NOT NULL, reorderLevel REAL NOT NULL, averageCost REAL NOT NULL, salePrice REAL NOT NULL, notes TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_inventory_items_sku ON inventory_items(sku)")
                db.execSQL("CREATE TABLE IF NOT EXISTS projects (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, projectCode TEXT NOT NULL, name TEXT NOT NULL, customerId INTEGER, customerName TEXT NOT NULL, location TEXT NOT NULL, startDateMillis INTEGER NOT NULL, dueDateMillis INTEGER, completedDateMillis INTEGER, status TEXT NOT NULL, quotedAmount REAL NOT NULL, notes TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_projects_customerId ON projects(customerId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_projects_status ON projects(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_projects_dueDateMillis ON projects(dueDateMillis)")
                db.execSQL("CREATE TABLE IF NOT EXISTS project_costs (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, projectId INTEGER NOT NULL, category TEXT NOT NULL, description TEXT NOT NULL, amount REAL NOT NULL, quantity REAL NOT NULL, unit TEXT NOT NULL, costDateMillis INTEGER NOT NULL, inventoryItemId INTEGER, notes TEXT NOT NULL, createdAt INTEGER NOT NULL, FOREIGN KEY(projectId) REFERENCES projects(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_project_costs_projectId ON project_costs(projectId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_project_costs_costDateMillis ON project_costs(costDateMillis)")
                db.execSQL("CREATE TABLE IF NOT EXISTS purchases (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, supplierId INTEGER, supplierName TEXT NOT NULL, referenceNumber TEXT NOT NULL, purchaseDateMillis INTEGER NOT NULL, subtotal REAL NOT NULL, discount REAL NOT NULL, totalAmount REAL NOT NULL, paidAmount REAL NOT NULL, paymentStatus TEXT NOT NULL, notes TEXT NOT NULL, createdAt INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_purchases_supplierId ON purchases(supplierId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_purchases_purchaseDateMillis ON purchases(purchaseDateMillis)")
                db.execSQL("CREATE TABLE IF NOT EXISTS purchase_items (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, purchaseId INTEGER NOT NULL, inventoryItemId INTEGER, description TEXT NOT NULL, quantity REAL NOT NULL, unitCost REAL NOT NULL, lineTotal REAL NOT NULL, FOREIGN KEY(purchaseId) REFERENCES purchases(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_purchase_items_purchaseId ON purchase_items(purchaseId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_purchase_items_inventoryItemId ON purchase_items(inventoryItemId)")
                db.execSQL("CREATE TABLE IF NOT EXISTS inventory_movements (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, inventoryItemId INTEGER NOT NULL, movementType TEXT NOT NULL, quantityChange REAL NOT NULL, unitCost REAL NOT NULL, movementDateMillis INTEGER NOT NULL, projectId INTEGER, purchaseId INTEGER, notes TEXT NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_inventory_movements_inventoryItemId ON inventory_movements(inventoryItemId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_inventory_movements_projectId ON inventory_movements(projectId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_inventory_movements_purchaseId ON inventory_movements(purchaseId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_inventory_movements_movementDateMillis ON inventory_movements(movementDateMillis)")
                db.execSQL("CREATE TABLE IF NOT EXISTS business_reminders (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, description TEXT NOT NULL, reminderType TEXT NOT NULL, dueAtMillis INTEGER NOT NULL, relatedProjectId INTEGER, relatedCustomerId INTEGER, isCompleted INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_business_reminders_dueAtMillis ON business_reminders(dueAtMillis)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_business_reminders_isCompleted ON business_reminders(isCompleted)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_business_reminders_relatedProjectId ON business_reminders(relatedProjectId)")
            }
        }


        private val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // All existing records remain attached to the original Alawala Aluminium profile (ID 1).
                db.execSQL("ALTER TABLE customers ADD COLUMN businessId INTEGER NOT NULL DEFAULT 1")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_customers_businessId ON customers(businessId)")
                db.execSQL("ALTER TABLE invoices ADD COLUMN businessId INTEGER NOT NULL DEFAULT 1")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_invoices_businessId ON invoices(businessId)")
                db.execSQL("ALTER TABLE quotations ADD COLUMN businessId INTEGER NOT NULL DEFAULT 1")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_quotations_businessId ON quotations(businessId)")
                db.execSQL("ALTER TABLE suppliers ADD COLUMN businessId INTEGER NOT NULL DEFAULT 1")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_suppliers_businessId ON suppliers(businessId)")
                db.execSQL("ALTER TABLE finance_transactions ADD COLUMN businessId INTEGER NOT NULL DEFAULT 1")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_finance_transactions_businessId ON finance_transactions(businessId)")
                db.execSQL("ALTER TABLE financial_position_items ADD COLUMN businessId INTEGER NOT NULL DEFAULT 1")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_financial_position_items_businessId ON financial_position_items(businessId)")
            }
        }


        /**
         * Add tenant ownership to every operational table.
         * Legacy rows remain with Alawala business ID 1; child rows inherit
         * their existing parent's business ID wherever that relationship exists.
         */
        private val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val tables = listOf(
                    "invoice_items", "invoice_payments", "quotation_items",
                    "employees", "attendance", "inventory_items", "projects",
                    "project_costs", "purchases", "purchase_items",
                    "inventory_movements", "business_reminders"
                )
                tables.forEach { table ->
                    db.execSQL("ALTER TABLE $table ADD COLUMN businessId INTEGER NOT NULL DEFAULT 1")
                    db.execSQL("CREATE INDEX IF NOT EXISTS index_${table}_businessId ON $table(businessId)")
                }

                db.execSQL("UPDATE invoice_items SET businessId = COALESCE((SELECT businessId FROM invoices WHERE invoices.id = invoice_items.invoiceId), 1)")
                db.execSQL("UPDATE invoice_payments SET businessId = COALESCE((SELECT businessId FROM invoices WHERE invoices.id = invoice_payments.invoiceId), 1)")
                db.execSQL("UPDATE quotation_items SET businessId = COALESCE((SELECT businessId FROM quotations WHERE quotations.id = quotation_items.quotationId), 1)")
                db.execSQL("UPDATE attendance SET businessId = COALESCE((SELECT businessId FROM employees WHERE employees.id = attendance.employeeId), 1)")
                db.execSQL("UPDATE project_costs SET businessId = COALESCE((SELECT businessId FROM projects WHERE projects.id = project_costs.projectId), 1)")
                db.execSQL("UPDATE purchase_items SET businessId = COALESCE((SELECT businessId FROM purchases WHERE purchases.id = purchase_items.purchaseId), 1)")
                db.execSQL("UPDATE inventory_movements SET businessId = COALESCE((SELECT businessId FROM inventory_items WHERE inventory_items.id = inventory_movements.inventoryItemId), 1)")
            }
        }


        /** Adds the asset register without touching existing Alawala records. */
        private val MIGRATION_5_6 = object : androidx.room.migration.Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS business_assets (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, businessId INTEGER NOT NULL DEFAULT 1, assetCode TEXT NOT NULL, name TEXT NOT NULL, category TEXT NOT NULL, location TEXT NOT NULL, quantity INTEGER NOT NULL, condition TEXT NOT NULL, acquisitionDateMillis INTEGER NOT NULL, purchasePrice REAL NOT NULL, currentValue REAL NOT NULL, notes TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_business_assets_businessId ON business_assets(businessId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_business_assets_assetCode ON business_assets(assetCode)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_business_assets_category ON business_assets(category)")
            }
        }

        /** Adds measurement units to document line items; existing rows keep a blank unit. */
        private val MIGRATION_6_7 = object : androidx.room.migration.Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE invoice_items ADD COLUMN unit TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE quotation_items ADD COLUMN unit TEXT NOT NULL DEFAULT ''")
            }
        }

        /** Adds business-scoped barcode storage; existing stock rows keep a blank barcode. */
        private val MIGRATION_7_8 = object : androidx.room.migration.Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE inventory_items ADD COLUMN barcode TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_inventory_items_businessId_barcode ON inventory_items(businessId, barcode)")
            }
        }

        /**
         * Seeds an auditable carry-forward balance for existing stock records.
         * This is the balance at upgrade time, not a reconstruction of historical movements.
         */
        private val MIGRATION_8_9 = object : androidx.room.migration.Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    INSERT INTO inventory_movements (
                        businessId, inventoryItemId, movementType, quantityChange,
                        unitCost, movementDateMillis, projectId, purchaseId, notes
                    )
                    SELECT
                        businessId,
                        id,
                        CASE WHEN quantityOnHand - COALESCE(
                            (SELECT SUM(m.quantityChange)
                             FROM inventory_movements AS m
                             WHERE m.inventoryItemId = inventory_items.id
                               AND m.businessId = inventory_items.businessId), 0.0
                        ) >= 0 THEN 'OPENING' ELSE 'ADJUSTMENT' END,
                        quantityOnHand - COALESCE(
                            (SELECT SUM(m.quantityChange)
                             FROM inventory_movements AS m
                             WHERE m.inventoryItemId = inventory_items.id
                               AND m.businessId = inventory_items.businessId), 0.0
                        ),
                        averageCost,
                        strftime('%s','now') * 1000,
                        NULL,
                        NULL,
                        CASE WHEN quantityOnHand - COALESCE(
                            (SELECT SUM(m.quantityChange)
                             FROM inventory_movements AS m
                             WHERE m.inventoryItemId = inventory_items.id
                               AND m.businessId = inventory_items.businessId), 0.0
                        ) >= 0
                        THEN 'Opening balance carried forward during database upgrade to v9'
                        ELSE 'Reconciliation adjustment during database upgrade to v9' END
                    FROM inventory_items
                    WHERE ABS(quantityOnHand - COALESCE(
                        (SELECT SUM(m.quantityChange)
                         FROM inventory_movements AS m
                         WHERE m.inventoryItemId = inventory_items.id
                           AND m.businessId = inventory_items.businessId), 0.0
                    )) > 0.0000001
                    """.trimIndent()
                )
            }
        }

        /** Adds a separate, auditable purchase-order and receiving workflow without altering legacy purchases. */
        /** Adds tenant-scoped bank accounts, ledger entries, statement lines and reconciliation snapshots. */
        private val MIGRATION_10_11 = object : androidx.room.migration.Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS bank_accounts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, businessId INTEGER NOT NULL, bankName TEXT NOT NULL, accountName TEXT NOT NULL, maskedAccountNumber TEXT NOT NULL, branch TEXT NOT NULL, currencyCode TEXT NOT NULL, openingBalance REAL NOT NULL, openingBalanceDateMillis INTEGER NOT NULL, isActive INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bank_accounts_businessId ON bank_accounts(businessId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bank_accounts_businessId_bankName_accountName ON bank_accounts(businessId, bankName, accountName)")
                db.execSQL("CREATE TABLE IF NOT EXISTS bank_ledger_transactions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, businessId INTEGER NOT NULL, bankAccountId INTEGER NOT NULL, transactionDateMillis INTEGER NOT NULL, direction TEXT NOT NULL, amount REAL NOT NULL, reference TEXT NOT NULL, description TEXT NOT NULL, sourceType TEXT NOT NULL, sourceId INTEGER, createdAt INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bank_ledger_transactions_businessId ON bank_ledger_transactions(businessId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bank_ledger_transactions_bankAccountId ON bank_ledger_transactions(bankAccountId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bank_ledger_transactions_businessId_bankAccountId_transactionDateMillis ON bank_ledger_transactions(businessId, bankAccountId, transactionDateMillis)")
                db.execSQL("CREATE TABLE IF NOT EXISTS bank_statement_lines (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, businessId INTEGER NOT NULL, bankAccountId INTEGER NOT NULL, transactionDateMillis INTEGER NOT NULL, description TEXT NOT NULL, reference TEXT NOT NULL, debit REAL NOT NULL, credit REAL NOT NULL, externalLineKey TEXT NOT NULL, matchedBankTransactionId INTEGER, createdAt INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bank_statement_lines_businessId ON bank_statement_lines(businessId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bank_statement_lines_bankAccountId ON bank_statement_lines(bankAccountId)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_bank_statement_lines_businessId_bankAccountId_externalLineKey ON bank_statement_lines(businessId, bankAccountId, externalLineKey)")
                db.execSQL("CREATE TABLE IF NOT EXISTS bank_reconciliations (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, businessId INTEGER NOT NULL, bankAccountId INTEGER NOT NULL, statementEndMillis INTEGER NOT NULL, statementClosingBalance REAL NOT NULL, bookBalance REAL NOT NULL, difference REAL NOT NULL, status TEXT NOT NULL, completedAtMillis INTEGER, createdAtMillis INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bank_reconciliations_businessId ON bank_reconciliations(businessId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bank_reconciliations_bankAccountId ON bank_reconciliations(bankAccountId)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_bank_reconciliations_businessId_bankAccountId_statementEndMillis ON bank_reconciliations(businessId, bankAccountId, statementEndMillis)")
            }
        }

        private val MIGRATION_9_10 = object : androidx.room.migration.Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS purchase_orders (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, businessId INTEGER NOT NULL DEFAULT 1, orderNumber TEXT NOT NULL, supplierId INTEGER, supplierName TEXT NOT NULL, supplierPhone TEXT NOT NULL, orderDateMillis INTEGER NOT NULL, expectedDateMillis INTEGER, status TEXT NOT NULL, currencyCode TEXT NOT NULL, subtotal REAL NOT NULL, discount REAL NOT NULL, tax REAL NOT NULL, totalAmount REAL NOT NULL, notes TEXT NOT NULL, approvedAtMillis INTEGER, sentAtMillis INTEGER, createdAtMillis INTEGER NOT NULL, updatedAtMillis INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_purchase_orders_businessId ON purchase_orders(businessId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_purchase_orders_supplierId ON purchase_orders(supplierId)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_purchase_orders_businessId_orderNumber ON purchase_orders(businessId, orderNumber)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_purchase_orders_status ON purchase_orders(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_purchase_orders_orderDateMillis ON purchase_orders(orderDateMillis)")

                db.execSQL("CREATE TABLE IF NOT EXISTS purchase_order_items (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, businessId INTEGER NOT NULL DEFAULT 1, purchaseOrderId INTEGER NOT NULL, inventoryItemId INTEGER, description TEXT NOT NULL, unit TEXT NOT NULL, quantity REAL NOT NULL, unitCost REAL NOT NULL, lineTotal REAL NOT NULL, FOREIGN KEY(purchaseOrderId) REFERENCES purchase_orders(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_purchase_order_items_businessId ON purchase_order_items(businessId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_purchase_order_items_purchaseOrderId ON purchase_order_items(purchaseOrderId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_purchase_order_items_inventoryItemId ON purchase_order_items(inventoryItemId)")

                db.execSQL("CREATE TABLE IF NOT EXISTS goods_receipts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, businessId INTEGER NOT NULL DEFAULT 1, receiptNumber TEXT NOT NULL, purchaseOrderId INTEGER NOT NULL, supplierId INTEGER, receivedAtMillis INTEGER NOT NULL, status TEXT NOT NULL, notes TEXT NOT NULL, createdAtMillis INTEGER NOT NULL, postedAtMillis INTEGER, FOREIGN KEY(purchaseOrderId) REFERENCES purchase_orders(id) ON UPDATE NO ACTION ON DELETE RESTRICT)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_goods_receipts_businessId ON goods_receipts(businessId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_goods_receipts_purchaseOrderId ON goods_receipts(purchaseOrderId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_goods_receipts_supplierId ON goods_receipts(supplierId)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_goods_receipts_businessId_receiptNumber ON goods_receipts(businessId, receiptNumber)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_goods_receipts_receivedAtMillis ON goods_receipts(receivedAtMillis)")

                db.execSQL("CREATE TABLE IF NOT EXISTS goods_receipt_items (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, businessId INTEGER NOT NULL DEFAULT 1, goodsReceiptId INTEGER NOT NULL, purchaseOrderItemId INTEGER NOT NULL, inventoryItemId INTEGER, acceptedQuantity REAL NOT NULL, rejectedQuantity REAL NOT NULL, unitCost REAL NOT NULL, rejectionReason TEXT NOT NULL, FOREIGN KEY(goodsReceiptId) REFERENCES goods_receipts(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_goods_receipt_items_businessId ON goods_receipt_items(businessId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_goods_receipt_items_goodsReceiptId ON goods_receipt_items(goodsReceiptId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_goods_receipt_items_purchaseOrderItemId ON goods_receipt_items(purchaseOrderItemId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_goods_receipt_items_inventoryItemId ON goods_receipt_items(inventoryItemId)")

                db.execSQL("CREATE TABLE IF NOT EXISTS supplier_returns (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, businessId INTEGER NOT NULL DEFAULT 1, returnNumber TEXT NOT NULL, supplierId INTEGER, supplierName TEXT NOT NULL, purchaseOrderId INTEGER, goodsReceiptId INTEGER, returnDateMillis INTEGER NOT NULL, status TEXT NOT NULL, totalAmount REAL NOT NULL, reason TEXT NOT NULL, notes TEXT NOT NULL, createdAtMillis INTEGER NOT NULL, postedAtMillis INTEGER)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_supplier_returns_businessId ON supplier_returns(businessId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_supplier_returns_supplierId ON supplier_returns(supplierId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_supplier_returns_purchaseOrderId ON supplier_returns(purchaseOrderId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_supplier_returns_goodsReceiptId ON supplier_returns(goodsReceiptId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_supplier_returns_returnDateMillis ON supplier_returns(returnDateMillis)")

                db.execSQL("CREATE TABLE IF NOT EXISTS supplier_return_items (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, businessId INTEGER NOT NULL DEFAULT 1, supplierReturnId INTEGER NOT NULL, inventoryItemId INTEGER, description TEXT NOT NULL, unit TEXT NOT NULL, quantity REAL NOT NULL, unitCost REAL NOT NULL, lineTotal REAL NOT NULL, FOREIGN KEY(supplierReturnId) REFERENCES supplier_returns(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_supplier_return_items_businessId ON supplier_return_items(businessId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_supplier_return_items_supplierReturnId ON supplier_return_items(supplierReturnId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_supplier_return_items_inventoryItemId ON supplier_return_items(inventoryItemId)")
            }
        }

        fun create(context: Context): AlawalaDatabase {
            lateinit var instance: AlawalaDatabase
            instance = Room.databaseBuilder(
                context.applicationContext,
                AlawalaDatabase::class.java,
                DATABASE_NAME
            )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            instance.businessProfileDao().upsertProfile(BusinessProfileEntity())
                        }
                    }
                })
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11)
                .build()
            return instance
        }
    }
}
