package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.BackupManager
import com.example.data.local.AlawalaDatabase
import com.example.data.local.AttendanceStatus
import com.example.data.local.AssetEntity
import com.example.data.local.BusinessProfileEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.EmployeeEntity
import com.example.data.local.FinanceType
import com.example.data.local.FinanceTransactionEntity
import com.example.data.local.BankAccountEntity
import com.example.data.local.BankLedgerDirection
import com.example.data.local.BankLedgerTransactionEntity
import com.example.data.local.BankStatementLineEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceWithDetails
import com.example.data.local.InvoiceItemEntity
import com.example.data.local.PaymentStatus
import com.example.data.local.PreferencesManager
import com.example.data.local.QuotationEntity
import com.example.data.local.QuotationItemEntity
import com.example.data.repository.BusinessRepository
import com.example.data.repository.BusinessManagementRepository
import com.example.data.repository.MonthlyPayrollSummary
import com.example.documents.DocumentImageGenerator
import com.example.documents.ShareHelper
import com.example.util.Formatters
import com.example.ui.screens.calculateReceivablesAsOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AlawalaBusinessLogicTest {

    private lateinit var context: Context
    private lateinit var db: AlawalaDatabase
    private lateinit var repository: BusinessRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AlawalaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val preferences = PreferencesManager(context)
        repository = BusinessRepository(context, db, preferences)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `bank ledger isolates businesses and reconciles matched statement rows`() = runBlocking {
        repository.ensureBusinessProfileSeeded()
        val preferences = PreferencesManager(context)
        db.businessProfileDao().upsertProfile(BusinessProfileEntity(id = 2, businessName = "Second Business"))
        preferences.setActiveBusinessId(1)

        val accountId = repository.saveBankAccount(
            BankAccountEntity(
                bankName = "Example Bank",
                accountName = "Business Current",
                maskedAccountNumber = "12345678901234",
                branch = "Colombo",
                currencyCode = "LKR",
                openingBalance = 10000.0,
                openingBalanceDateMillis = 0L
            )
        ).getOrThrow()
        assertEquals("****1234", db.bankLedgerDao().getAccount(accountId, 1)?.maskedAccountNumber)

        val creditId = repository.recordBankTransaction(
            BankLedgerTransactionEntity(
                bankAccountId = accountId,
                transactionDateMillis = 1000L,
                direction = BankLedgerDirection.CREDIT,
                amount = 2000.0,
                reference = "DEP-001",
                description = "Customer deposit"
            )
        ).getOrThrow()
        val debitId = repository.recordBankTransaction(
            BankLedgerTransactionEntity(
                bankAccountId = accountId,
                transactionDateMillis = 2000L,
                direction = BankLedgerDirection.DEBIT,
                amount = 500.0,
                reference = "FEE-001",
                description = "Bank charge"
            )
        ).getOrThrow()

        repository.importBankStatementLines(
            accountId,
            listOf(
                BankStatementLineEntity(
                    bankAccountId = accountId, transactionDateMillis = 1000L,
                    description = "Customer deposit", credit = 2000.0, externalLineKey = "ROW-1"
                ),
                BankStatementLineEntity(
                    bankAccountId = accountId, transactionDateMillis = 2000L,
                    description = "Bank charge", debit = 500.0, externalLineKey = "ROW-2"
                )
            )
        ).getOrThrow()
        val statementRows = db.bankLedgerDao().getStatementLines(1, accountId)
        repository.matchBankStatementLine(statementRows[0].id, creditId).getOrThrow()
        repository.matchBankStatementLine(statementRows[1].id, debitId).getOrThrow()

        val reconciliationId = repository.createBankReconciliation(accountId, 3000L, 11500.0).getOrThrow()
        val reconciliation = db.bankLedgerDao().getReconciliations(1).single { it.id == reconciliationId }
        assertEquals("CLOSED", reconciliation.status)
        assertEquals(11500.0, reconciliation.bookBalance, 0.001)
        assertEquals(0.0, reconciliation.difference, 0.001)

        preferences.setActiveBusinessId(2)
        assertTrue(repository.allBankAccounts.first().isEmpty())
        val crossBusinessTransaction = repository.recordBankTransaction(
            BankLedgerTransactionEntity(
                bankAccountId = accountId, transactionDateMillis = 4000L,
                direction = BankLedgerDirection.CREDIT, amount = 100.0, description = "Foreign account attempt"
            )
        )
        assertTrue("A different business cannot post to another tenant's bank account", crossBusinessTransaction.isFailure)

        preferences.setActiveBusinessId(1)
        assertEquals(listOf("Business Current"), repository.allBankAccounts.first().map { it.accountName })
        assertEquals(2, repository.allBankTransactions.first().size)

        val backup = BackupManager(context, db, preferences).createBackupJsonString()
        assertTrue(backup.contains("\"bankAccounts\""))
        assertTrue(backup.contains("\"bankLedgerTransactions\""))
        assertTrue(backup.contains("\"bankStatementLines\""))
        assertTrue(backup.contains("\"bankReconciliations\""))
        val manager = BackupManager(context, db, preferences)
        assertTrue(manager.verifyBackupJson(backup).isValid)
        manager.restoreFromBackupJson(backup).getOrThrow()
        assertEquals(1, db.bankLedgerDao().getAccounts(1).size)
        assertEquals(2, db.bankLedgerDao().getTransactions(1).size)
        assertEquals(2, db.bankLedgerDao().getStatementLines(1, accountId).count { it.matchedBankTransactionId != null })
        assertEquals("CLOSED", db.bankLedgerDao().getReconciliations(1).single().status)
    }

    @Test
    fun `bank reconciliation keeps non zero differences open and permits correction before close`() = runBlocking {
        repository.ensureBusinessProfileSeeded()
        val accountId = repository.saveBankAccount(
            BankAccountEntity(
                bankName = "Test Bank",
                accountName = "Savings",
                currencyCode = "LKR",
                openingBalance = 500.0,
                openingBalanceDateMillis = 0L
            )
        ).getOrThrow()
        repository.recordBankTransaction(
            BankLedgerTransactionEntity(
                bankAccountId = accountId,
                transactionDateMillis = 1000L,
                direction = BankLedgerDirection.CREDIT,
                amount = 200.0,
                description = "Deposit"
            )
        ).getOrThrow()

        val firstId = repository.createBankReconciliation(accountId, 2000L, 701.0).getOrThrow()
        val open = db.bankLedgerDao().getReconciliations(1).single()
        assertEquals(firstId, open.id)
        assertEquals("OPEN", open.status)
        assertEquals(1.0, open.difference, 0.001)

        val updatedId = repository.createBankReconciliation(accountId, 2000L, 700.0).getOrThrow()
        assertEquals(firstId, updatedId)
        val closed = db.bankLedgerDao().getReconciliations(1).single()
        assertEquals("CLOSED", closed.status)
        assertEquals(0.0, closed.difference, 0.001)
        assertTrue("A closed reconciliation cannot be overwritten", repository.createBankReconciliation(accountId, 2000L, 700.0).isFailure)
    }

    @Test
    fun `business profile defaults and currency date formatting`() = runBlocking {
        repository.ensureBusinessProfileSeeded()
        val profile = repository.businessProfile.first()
        if (BuildConfig.BIZFLOW_EDITION) {
            assertEquals("My Business", profile.businessName)
            assertTrue(profile.phone.isBlank())
            assertTrue(profile.email.isBlank())
            assertTrue(profile.registrationNumber.isBlank())
        } else {
            assertEquals("Alawala Aluminium", profile.businessName)
            assertEquals("0776558451", profile.phone)
            assertEquals("gayan75000@gmail.com", profile.email)
            assertEquals("W/ATH/9663", profile.registrationNumber)
        }
        assertEquals("", profile.bankName)
        assertEquals("", profile.accountNumber)

        assertEquals("LKR 125,000.00", Formatters.formatCurrency(125000.0, "LKR"))
        val d = LocalDate.of(2026, 11, 30)
        assertEquals("30/11/2026", Formatters.formatLocalDate(d))
    }

    @Test
    fun `asset register saves purchase and current values with business isolation`() = runBlocking {
        repository.ensureBusinessProfileSeeded()
        val preferences = PreferencesManager(context)
        db.businessProfileDao().upsertProfile(
            BusinessProfileEntity(id = 2, businessName = "Second Business")
        )

        preferences.setActiveBusinessId(1)
        val chairId = repository.saveAsset(
            AssetEntity(
                assetCode = "AST-0001",
                name = "Office Chair",
                category = "Furniture",
                location = "Main Office",
                quantity = 4,
                purchasePrice = 12500.0,
                currentValue = 9000.0
            )
        )
        assertEquals(1, repository.allAssets.first().size)
        assertEquals(50000.0, repository.allAssets.first().sumOf { it.purchasePrice * it.quantity }, 0.01)
        val duplicateCodeAttempt = runCatching {
            repository.saveAsset(AssetEntity(assetCode = "ast-0001", name = "Duplicate Chair", quantity = 1, purchasePrice = 1000.0, currentValue = 900.0))
        }
        assertTrue("Asset codes must be unique within one business, ignoring case", duplicateCodeAttempt.isFailure)

        preferences.setActiveBusinessId(2)
        assertTrue(repository.allAssets.first().isEmpty())
        val deskId = repository.saveAsset(
            AssetEntity(
                assetCode = "AST-0001",
                name = "Reception Desk",
                category = "Furniture",
                quantity = 1,
                purchasePrice = 85000.0,
                currentValue = 70000.0
            )
        )
        assertEquals(listOf("Reception Desk"), repository.allAssets.first().map { it.name })

        preferences.setActiveBusinessId(1)
        assertEquals(listOf("Office Chair"), repository.allAssets.first().map { it.name })
        assertEquals(chairId, repository.allAssets.first().single().id)
        // Deleting another business's asset while business 1 is active must not remove it.
        repository.deleteAsset(deskId)
        preferences.setActiveBusinessId(2)
        assertEquals(listOf("Reception Desk"), repository.allAssets.first().map { it.name })
        repository.deleteAsset(deskId)
        assertTrue(repository.allAssets.first().isEmpty())
    }

    @Test
    fun `stock supplier project and purchase records reject invalid financial quantities`() = runBlocking {
        val invalidStock = runCatching {
            repository.saveInventoryItem(
                com.example.data.local.InventoryItemEntity(
                    name = "Aluminium Sheet",
                    quantityOnHand = -1.0,
                    averageCost = 1200.0
                )
            )
        }
        assertTrue("Negative stock must be rejected", invalidStock.isFailure)

        val invalidMovement = repository.recordInventoryMovement(
            com.example.data.local.InventoryMovementEntity(
                inventoryItemId = 999L,
                movementType = com.example.data.local.InventoryMovementType.USED,
                quantityChange = 0.0
            )
        )
        assertTrue("Zero stock movements must be rejected", invalidMovement.isFailure)

        val invalidSupplier = runCatching {
            repository.saveSupplier(com.example.data.local.SupplierEntity(name = "   "))
        }
        assertTrue("Supplier name must be required", invalidSupplier.isFailure)

        val projectId = repository.saveProject(
            com.example.data.local.ProjectEntity(name = "Test project")
        )
        val invalidCost = runCatching {
            repository.saveProjectCost(
                com.example.data.local.ProjectCostEntity(
                    projectId = projectId,
                    description = "Invalid labour cost",
                    amount = -100.0
                )
            )
        }
        assertTrue("Negative project costs must be rejected", invalidCost.isFailure)

        val invalidPurchase = repository.savePurchase(
            com.example.data.local.PurchaseEntity(
                supplierName = "Test supplier",
                totalAmount = 1000.0,
                paidAmount = 1200.0
            ),
            listOf(
                com.example.data.local.PurchaseItemEntity(
                    purchaseId = 0,
                    description = "Aluminium profile",
                    quantity = 1.0,
                    unitCost = 1000.0,
                    lineTotal = 1000.0
                )
            )
        )
        assertTrue("Purchase payment cannot exceed the purchase total", invalidPurchase.isFailure)

        val inconsistentPurchase = repository.savePurchase(
            com.example.data.local.PurchaseEntity(
                supplierName = "Test supplier",
                subtotal = 1000.0,
                discount = 100.0,
                totalAmount = 950.0,
                paidAmount = 0.0
            ),
            listOf(
                com.example.data.local.PurchaseItemEntity(
                    purchaseId = 0,
                    description = "Aluminium profile",
                    quantity = 1.0,
                    unitCost = 1000.0,
                    lineTotal = 1000.0
                )
            )
        )
        assertTrue("Purchase subtotal and discount must reconcile with item lines and total", inconsistentPurchase.isFailure)

        val mismatchedLineTotal = repository.savePurchase(
            com.example.data.local.PurchaseEntity(
                supplierName = "Test supplier",
                subtotal = 1000.0,
                totalAmount = 1000.0
            ),
            listOf(
                com.example.data.local.PurchaseItemEntity(
                    purchaseId = 0,
                    description = "Aluminium profile",
                    quantity = 2.0,
                    unitCost = 500.0,
                    lineTotal = 900.0
                )
            )
        )
        assertTrue("Each purchase line total must equal quantity multiplied by unit cost", mismatchedLineTotal.isFailure)
        assertTrue(repository.allInventoryItems.first().isEmpty())
        assertTrue(repository.allPurchases.first().isEmpty())
    }

    @Test
    fun `purchase orders persist multiple item lines and aggregate totals`() = runBlocking {
        val activeBusinessId = PreferencesManager(context).preferencesFlow.first().activeBusinessId
        val firstStockId = repository.saveInventoryItem(
            com.example.data.local.InventoryItemEntity(name = "Aluminium Profile", quantityOnHand = 0.0)
        )
        val secondStockId = repository.saveInventoryItem(
            com.example.data.local.InventoryItemEntity(name = "Glass Panel", quantityOnHand = 0.0)
        )
        val orderId = repository.savePurchaseOrder(
            com.example.data.local.PurchaseOrderEntity(
                orderNumber = "PO-TEST-MULTI",
                subtotal = 150.0,
                totalAmount = 155.0,
                tax = 5.0
            ),
            listOf(
                com.example.data.local.PurchaseOrderItemEntity(
                    purchaseOrderId = 0,
                    inventoryItemId = firstStockId,
                    description = "Aluminium Profile",
                    unit = "length",
                    quantity = 2.0,
                    unitCost = 25.0,
                    lineTotal = 50.0
                ),
                com.example.data.local.PurchaseOrderItemEntity(
                    purchaseOrderId = 0,
                    inventoryItemId = secondStockId,
                    description = "Glass Panel",
                    unit = "sqft",
                    quantity = 1.0,
                    unitCost = 100.0,
                    lineTotal = 100.0
                )
            )
        ).getOrThrow()

        val savedOrder = db.businessOperationsDao().getPurchaseOrderForBusiness(orderId, activeBusinessId)
        val savedLines = db.businessOperationsDao().getItemsForPurchaseOrderBusiness(orderId, activeBusinessId)
        assertEquals(155.0, savedOrder?.totalAmount ?: 0.0, 0.000001)
        assertEquals(2, savedLines.size)
        assertEquals(setOf(firstStockId, secondStockId), savedLines.mapNotNull { it.inventoryItemId }.toSet())
        assertEquals(150.0, savedLines.sumOf { it.lineTotal }, 0.000001)
    }

    @Test
    fun `goods receipt posts multiple purchase order lines together`() = runBlocking {
        val activeBusinessId = PreferencesManager(context).preferencesFlow.first().activeBusinessId
        val profileId = repository.saveInventoryItem(
            com.example.data.local.InventoryItemEntity(name = "Profile", quantityOnHand = 0.0)
        )
        val glassId = repository.saveInventoryItem(
            com.example.data.local.InventoryItemEntity(name = "Glass", quantityOnHand = 0.0)
        )
        val orderId = repository.savePurchaseOrder(
            com.example.data.local.PurchaseOrderEntity(orderNumber = "PO-TEST-GRN-MULTI", subtotal = 500.0, totalAmount = 500.0),
            listOf(
                com.example.data.local.PurchaseOrderItemEntity(purchaseOrderId = 0, inventoryItemId = profileId, description = "Profile", unit = "pcs", quantity = 3.0, unitCost = 100.0, lineTotal = 300.0),
                com.example.data.local.PurchaseOrderItemEntity(purchaseOrderId = 0, inventoryItemId = glassId, description = "Glass", unit = "sqft", quantity = 2.0, unitCost = 100.0, lineTotal = 200.0)
            )
        ).getOrThrow()
        repository.transitionPurchaseOrder(orderId, com.example.data.local.PurchaseOrderStatus.APPROVED).getOrThrow()
        repository.transitionPurchaseOrder(orderId, com.example.data.local.PurchaseOrderStatus.SENT).getOrThrow()
        val orderLines = db.businessOperationsDao().getItemsForPurchaseOrderBusiness(orderId, activeBusinessId).associateBy { it.description }

        repository.postGoodsReceipt(
            com.example.data.local.GoodsReceiptEntity(receiptNumber = "GRN-TEST-MULTI", purchaseOrderId = orderId),
            listOf(
                com.example.data.local.GoodsReceiptItemEntity(goodsReceiptId = 0, purchaseOrderItemId = orderLines.getValue("Profile").id, inventoryItemId = profileId, acceptedQuantity = 2.0, rejectedQuantity = 1.0, unitCost = 100.0),
                com.example.data.local.GoodsReceiptItemEntity(goodsReceiptId = 0, purchaseOrderItemId = orderLines.getValue("Glass").id, inventoryItemId = glassId, acceptedQuantity = 1.0, rejectedQuantity = 0.0, unitCost = 100.0)
            )
        ).getOrThrow()

        assertEquals(2, db.businessOperationsDao().getGoodsReceiptItemsForBusiness(activeBusinessId).size)
        assertEquals(2.0, repository.allInventoryItems.first().single { it.id == profileId }.quantityOnHand, 0.000001)
        assertEquals(1.0, repository.allInventoryItems.first().single { it.id == glassId }.quantityOnHand, 0.000001)
        assertEquals(
            com.example.data.local.PurchaseOrderStatus.PARTIALLY_RECEIVED,
            db.businessOperationsDao().getPurchaseOrderForBusiness(orderId, activeBusinessId)?.status
        )
    }

    @Test
    fun `supplier return posts multiple accepted receipt lines together`() = runBlocking {
        val activeBusinessId = PreferencesManager(context).preferencesFlow.first().activeBusinessId
        val profileId = repository.saveInventoryItem(
            com.example.data.local.InventoryItemEntity(name = "Profile", quantityOnHand = 0.0)
        )
        val glassId = repository.saveInventoryItem(
            com.example.data.local.InventoryItemEntity(name = "Glass", quantityOnHand = 0.0)
        )
        val orderId = repository.savePurchaseOrder(
            com.example.data.local.PurchaseOrderEntity(orderNumber = "PO-TEST-RETURN-MULTI", subtotal = 500.0, totalAmount = 500.0),
            listOf(
                com.example.data.local.PurchaseOrderItemEntity(purchaseOrderId = 0, inventoryItemId = profileId, description = "Profile", unit = "pcs", quantity = 3.0, unitCost = 100.0, lineTotal = 300.0),
                com.example.data.local.PurchaseOrderItemEntity(purchaseOrderId = 0, inventoryItemId = glassId, description = "Glass", unit = "sqft", quantity = 2.0, unitCost = 100.0, lineTotal = 200.0)
            )
        ).getOrThrow()
        repository.transitionPurchaseOrder(orderId, com.example.data.local.PurchaseOrderStatus.APPROVED).getOrThrow()
        repository.transitionPurchaseOrder(orderId, com.example.data.local.PurchaseOrderStatus.SENT).getOrThrow()
        val orderLines = db.businessOperationsDao().getItemsForPurchaseOrderBusiness(orderId, activeBusinessId).associateBy { it.description }
        val receiptId = repository.postGoodsReceipt(
            com.example.data.local.GoodsReceiptEntity(receiptNumber = "GRN-TEST-RETURN-MULTI", purchaseOrderId = orderId),
            listOf(
                com.example.data.local.GoodsReceiptItemEntity(goodsReceiptId = 0, purchaseOrderItemId = orderLines.getValue("Profile").id, inventoryItemId = profileId, acceptedQuantity = 3.0, rejectedQuantity = 0.0, unitCost = 100.0),
                com.example.data.local.GoodsReceiptItemEntity(goodsReceiptId = 0, purchaseOrderItemId = orderLines.getValue("Glass").id, inventoryItemId = glassId, acceptedQuantity = 2.0, rejectedQuantity = 0.0, unitCost = 100.0)
            )
        ).getOrThrow()

        val returnId = repository.postSupplierReturn(
            com.example.data.local.SupplierReturnEntity(
                returnNumber = "SR-TEST-MULTI",
                purchaseOrderId = orderId,
                goodsReceiptId = receiptId,
                totalAmount = 150.0,
                reason = "Damaged items"
            ),
            listOf(
                com.example.data.local.SupplierReturnItemEntity(supplierReturnId = 0, inventoryItemId = profileId, description = "Profile", unit = "pcs", quantity = 1.0, unitCost = 100.0, lineTotal = 100.0),
                com.example.data.local.SupplierReturnItemEntity(supplierReturnId = 0, inventoryItemId = glassId, description = "Glass", unit = "sqft", quantity = 0.5, unitCost = 100.0, lineTotal = 50.0)
            )
        ).getOrThrow()

        assertEquals(2, db.businessOperationsDao().getItemsForSupplierReturnBusiness(returnId, activeBusinessId).size)
        assertEquals(2.0, repository.allInventoryItems.first().single { it.id == profileId }.quantityOnHand, 0.000001)
        assertEquals(1.5, repository.allInventoryItems.first().single { it.id == glassId }.quantityOnHand, 0.000001)
    }

    @Test
    fun `supplier returns cannot exceed accepted receipt quantity across multiple returns`() = runBlocking {
        val activeBusinessId = PreferencesManager(context).preferencesFlow.first().activeBusinessId
        val stockId = repository.saveInventoryItem(
            com.example.data.local.InventoryItemEntity(name = "Return cap stock", quantityOnHand = 0.0)
        )
        val orderId = repository.savePurchaseOrder(
            com.example.data.local.PurchaseOrderEntity(orderNumber = "PO-RETURN-CAP", totalAmount = 200.0),
            listOf(
                com.example.data.local.PurchaseOrderItemEntity(
                    purchaseOrderId = 0, inventoryItemId = stockId, description = "Return cap stock",
                    unit = "pcs", quantity = 2.0, unitCost = 100.0, lineTotal = 200.0
                )
            )
        ).getOrThrow()
        repository.transitionPurchaseOrder(orderId, com.example.data.local.PurchaseOrderStatus.APPROVED).getOrThrow()
        repository.transitionPurchaseOrder(orderId, com.example.data.local.PurchaseOrderStatus.SENT).getOrThrow()
        val orderLineId = db.businessOperationsDao()
            .getItemsForPurchaseOrderBusiness(orderId, activeBusinessId).single().id
        val receiptId = repository.postGoodsReceipt(
            com.example.data.local.GoodsReceiptEntity(receiptNumber = "GRN-RETURN-CAP", purchaseOrderId = orderId),
            listOf(
                com.example.data.local.GoodsReceiptItemEntity(
                    goodsReceiptId = 0, purchaseOrderItemId = orderLineId, inventoryItemId = stockId,
                    acceptedQuantity = 2.0, rejectedQuantity = 0.0, unitCost = 100.0
                )
            )
        ).getOrThrow()

        repository.postSupplierReturn(
            com.example.data.local.SupplierReturnEntity(
                returnNumber = "SR-RETURN-CAP-1", purchaseOrderId = orderId, goodsReceiptId = receiptId,
                totalAmount = 150.0, reason = "First return"
            ),
            listOf(
                com.example.data.local.SupplierReturnItemEntity(
                    supplierReturnId = 0, inventoryItemId = stockId, description = "Return cap stock",
                    unit = "pcs", quantity = 1.5, unitCost = 100.0, lineTotal = 150.0
                )
            )
        ).getOrThrow()

        val secondReturn = repository.postSupplierReturn(
            com.example.data.local.SupplierReturnEntity(
                returnNumber = "SR-RETURN-CAP-2", purchaseOrderId = orderId, goodsReceiptId = receiptId,
                totalAmount = 60.0, reason = "Excess second return"
            ),
            listOf(
                com.example.data.local.SupplierReturnItemEntity(
                    supplierReturnId = 0, inventoryItemId = stockId, description = "Return cap stock",
                    unit = "pcs", quantity = 0.6, unitCost = 100.0, lineTotal = 60.0
                )
            )
        )
        assertTrue("Cumulative returns cannot exceed accepted GRN quantity", secondReturn.isFailure)
        assertEquals(0.5, repository.allInventoryItems.first().single { it.id == stockId }.quantityOnHand, 0.000001)
        assertEquals(1, db.businessOperationsDao().getSupplierReturnsForBusiness(activeBusinessId).size)
    }

    @Test
    fun `partial goods receipts update stock average cost and purchase order status`() = runBlocking {
        val activeBusinessId = PreferencesManager(context).preferencesFlow.first().activeBusinessId
        val stockId = repository.saveInventoryItem(
            com.example.data.local.InventoryItemEntity(
                name = "Test Aluminium Profile",
                quantityOnHand = 2.0,
                averageCost = 100.0
            )
        )
        val orderId = repository.savePurchaseOrder(
            com.example.data.local.PurchaseOrderEntity(
                orderNumber = "PO-TEST-PARTIAL",
                totalAmount = 1000.0
            ),
            listOf(
                com.example.data.local.PurchaseOrderItemEntity(
                    purchaseOrderId = 0,
                    inventoryItemId = stockId,
                    description = "Test Aluminium Profile",
                    unit = "pcs",
                    quantity = 5.0,
                    unitCost = 200.0,
                    lineTotal = 1000.0
                )
            )
        ).getOrThrow()
        repository.transitionPurchaseOrder(orderId, com.example.data.local.PurchaseOrderStatus.APPROVED).getOrThrow()
        repository.transitionPurchaseOrder(orderId, com.example.data.local.PurchaseOrderStatus.SENT).getOrThrow()
        val orderLineId = db.businessOperationsDao().getItemsForPurchaseOrderBusiness(orderId, activeBusinessId).single().id

        repository.postGoodsReceipt(
            com.example.data.local.GoodsReceiptEntity(
                receiptNumber = "GRN-TEST-PARTIAL-1",
                purchaseOrderId = orderId
            ),
            listOf(
                com.example.data.local.GoodsReceiptItemEntity(
                    goodsReceiptId = 0,
                    purchaseOrderItemId = orderLineId,
                    inventoryItemId = stockId,
                    acceptedQuantity = 3.0,
                    rejectedQuantity = 1.0,
                    unitCost = 200.0
                )
            )
        ).getOrThrow()

        var stock = repository.allInventoryItems.first().single()
        assertEquals(5.0, stock.quantityOnHand, 0.000001)
        assertEquals(160.0, stock.averageCost, 0.000001)
        assertEquals(
            com.example.data.local.PurchaseOrderStatus.PARTIALLY_RECEIVED,
            db.businessOperationsDao().getPurchaseOrderForBusiness(orderId, activeBusinessId)?.status
        )

        repository.postGoodsReceipt(
            com.example.data.local.GoodsReceiptEntity(
                receiptNumber = "GRN-TEST-PARTIAL-2",
                purchaseOrderId = orderId
            ),
            listOf(
                com.example.data.local.GoodsReceiptItemEntity(
                    goodsReceiptId = 0,
                    purchaseOrderItemId = orderLineId,
                    inventoryItemId = stockId,
                    acceptedQuantity = 2.0,
                    rejectedQuantity = 0.0,
                    unitCost = 200.0
                )
            )
        ).getOrThrow()

        stock = repository.allInventoryItems.first().single()
        assertEquals(7.0, stock.quantityOnHand, 0.000001)
        assertEquals(171.4285714286, stock.averageCost, 0.000001)
        assertEquals(
            com.example.data.local.PurchaseOrderStatus.RECEIVED,
            db.businessOperationsDao().getPurchaseOrderForBusiness(orderId, activeBusinessId)?.status
        )
        assertEquals(2, db.businessOperationsDao().getGoodsReceiptsForBusiness(activeBusinessId).size)
        assertEquals(3, db.businessOperationsDao().getInventoryMovementsForBusiness(activeBusinessId).size)
    }

    @Test
    fun `goods receipt rejects accepted plus rejected quantity above remaining purchase order`() = runBlocking {
        val activeBusinessId = PreferencesManager(context).preferencesFlow.first().activeBusinessId
        val stockId = repository.saveInventoryItem(
            com.example.data.local.InventoryItemEntity(
                name = "Aluminium Profile",
                quantityOnHand = 0.0,
                averageCost = 100.0
            )
        )
        val orderId = repository.savePurchaseOrder(
            com.example.data.local.PurchaseOrderEntity(
                orderNumber = "PO-TEST-OVER-RECEIPT",
                totalAmount = 500.0
            ),
            listOf(
                com.example.data.local.PurchaseOrderItemEntity(
                    purchaseOrderId = 0,
                    inventoryItemId = stockId,
                    description = "Aluminium Profile",
                    unit = "pcs",
                    quantity = 5.0,
                    unitCost = 100.0,
                    lineTotal = 500.0
                )
            )
        ).getOrThrow()
        repository.transitionPurchaseOrder(orderId, com.example.data.local.PurchaseOrderStatus.APPROVED).getOrThrow()
        repository.transitionPurchaseOrder(orderId, com.example.data.local.PurchaseOrderStatus.SENT).getOrThrow()

        val rejected = repository.postGoodsReceipt(
            com.example.data.local.GoodsReceiptEntity(
                receiptNumber = "GRN-TEST-OVER-RECEIPT",
                purchaseOrderId = orderId
            ),
            listOf(
                com.example.data.local.GoodsReceiptItemEntity(
                    goodsReceiptId = 0,
                    purchaseOrderItemId = db.businessOperationsDao()
                        .getItemsForPurchaseOrderBusiness(orderId, activeBusinessId).single().id,
                    inventoryItemId = stockId,
                    acceptedQuantity = 1.0,
                    rejectedQuantity = 5.0,
                    unitCost = 100.0
                )
            )
        )

        assertTrue("Accepted plus rejected quantity cannot exceed the outstanding PO quantity", rejected.isFailure)
        assertEquals(0.0, repository.allInventoryItems.first().single().quantityOnHand, 0.000001)
        assertTrue(db.businessOperationsDao().getGoodsReceiptsForBusiness(activeBusinessId).isEmpty())
        assertTrue(db.businessOperationsDao().getInventoryMovementsForBusiness(activeBusinessId).isEmpty())
    }

    @Test
    fun `historical receivables exclude payments received after report date`() {
        val reportDate = Formatters.localDateToEpochMillis(LocalDate.of(2026, 6, 30))
        val invoiceDate = Formatters.localDateToEpochMillis(LocalDate.of(2026, 6, 1))
        val laterPaymentDate = Formatters.localDateToEpochMillis(LocalDate.of(2026, 7, 5))
        val invoice = InvoiceEntity(
            invoiceNumber = "INV-2026-0099",
            invoiceDateMillis = invoiceDate,
            customerName = "Historical Balance Client",
            subtotal = 100000.0,
            advancePayment = 10000.0,
            remainingBalance = 40000.0
        )
        val details = InvoiceWithDetails(
            invoice = invoice,
            items = emptyList(),
            payments = listOf(
                com.example.data.local.InvoicePaymentEntity(
                    invoiceId = 99L,
                    paymentDateMillis = reportDate - 1,
                    amount = 20000.0
                ),
                com.example.data.local.InvoicePaymentEntity(
                    invoiceId = 99L,
                    paymentDateMillis = laterPaymentDate,
                    amount = 30000.0
                )
            )
        )
        assertEquals(70000.0, calculateReceivablesAsOf(listOf(details), reportDate), 0.01)
    }

    @Test
    fun `invoice and quotation numbers are generated per business and year`() = runBlocking {
        val preferences = PreferencesManager(context)
        preferences.setActiveBusinessId(1)
        repository.ensureBusinessProfileSeeded()
        val date = Formatters.localDateToEpochMillis(LocalDate.of(2026, 12, 29))

        val firstInvoiceId = repository.saveInvoice(
            InvoiceEntity(invoiceNumber = "", invoiceDateMillis = date, customerName = "Numbering Client"),
            emptyList()
        )
        val secondInvoiceId = repository.saveInvoice(
            InvoiceEntity(invoiceNumber = "", invoiceDateMillis = date, customerName = "Numbering Client"),
            emptyList()
        )
        assertEquals("INV-2026-0001", repository.getInvoice(firstInvoiceId)!!.invoice.invoiceNumber)
        assertEquals("INV-2026-0002", repository.getInvoice(secondInvoiceId)!!.invoice.invoiceNumber)

        val firstQuoteId = repository.saveQuotation(
            QuotationEntity(quotationNumber = "", quotationDateMillis = date, customerName = "Numbering Client"),
            emptyList()
        )
        val secondQuoteId = repository.saveQuotation(
            QuotationEntity(quotationNumber = "", quotationDateMillis = date, customerName = "Numbering Client"),
            emptyList()
        )
        assertEquals("QTN-2026-0001", repository.getQuotation(firstQuoteId)!!.quotation.quotationNumber)
        assertEquals("QTN-2026-0002", repository.getQuotation(secondQuoteId)!!.quotation.quotationNumber)
    }

    @Test
    fun `invoice manual numbering calculations payments and finance sync without duplicates`() = runBlocking {
        val customerId = repository.saveCustomer(
            CustomerEntity(
                name = "Nimal Perera",
                phone = "0771234567",
                whatsapp = "0771234567",
                address = "Kandy Road, Kadawatha"
            )
        )
        val dateMillis = Formatters.localDateToEpochMillis(LocalDate.of(2026, 11, 15))
        val invoiceId = repository.saveInvoice(
            invoice = InvoiceEntity(
                invoiceNumber = "INV-MANUAL-099",
                invoiceDateMillis = dateMillis,
                customerId = customerId,
                customerName = "Nimal Perera",
                customerContact = "0771234567",
                projectName = "Kitchen & Living",
                projectLocation = "Kadawatha",
                discount = 5000.0,
                advancePayment = 20000.0
            ),
            items = listOf(
                InvoiceItemEntity(
                    invoiceId = 0,
                    locationLabel = "Ground Floor Kitchen",
                    description = "Aluminium Pantry Cupboard",
                    quantity = 2.0,
                    unitPrice = 45000.0
                ),
                InvoiceItemEntity(
                    invoiceId = 0,
                    locationLabel = "Living Room",
                    description = "Gypsum Ceiling",
                    quantity = 1.0,
                    unitPrice = 35000.0
                )
            )
        )

        var saved = repository.getInvoice(invoiceId)!!
        assertEquals("INV-MANUAL-099", saved.invoice.invoiceNumber)
        assertEquals(125000.0, saved.invoice.subtotal, 0.01)
        assertEquals(120000.0, saved.invoice.netTotal, 0.01)
        assertEquals(100000.0, saved.invoice.remainingBalance, 0.01)
        assertEquals(PaymentStatus.PARTIALLY_PAID, saved.invoice.paymentStatus)

        // Update invoice advance (should update linked finance record, not create duplicate)
        repository.saveInvoice(
            invoice = saved.invoice.copy(advancePayment = 30000.0),
            items = saved.items
        )
        val financeAfterAdvanceEdit = repository.allFinanceTransactions.first()
        assertEquals(1, financeAfterAdvanceEdit.size)
        assertEquals(30000.0, financeAfterAdvanceEdit.first().amount, 0.01)

        // Record remaining payment -> PAID
        repository.recordInvoicePayment(invoiceId, 90000.0, dateMillis, "Bank Transfer", "Final settlement")
            .getOrThrow()
        saved = repository.getInvoice(invoiceId)!!
        assertEquals(0.0, saved.invoice.remainingBalance, 0.01)
        assertEquals(PaymentStatus.PAID, saved.invoice.paymentStatus)

        val financeAfterFullPay = repository.allFinanceTransactions.first()
        assertEquals(2, financeAfterFullPay.size)
        assertEquals(120000.0, financeAfterFullPay.filter { it.type == FinanceType.INCOME }.sumOf { it.amount }, 0.01)

        // A fully settled invoice must reject any additional receipt without creating a
        // duplicate payment or inflating the linked finance income.
        val overpayment = repository.recordInvoicePayment(
            invoiceId, 1.0, dateMillis, "Cash", "Should be rejected"
        )
        assertTrue(overpayment.isFailure)
        val afterRejectedOverpayment = repository.getInvoice(invoiceId)!!
        assertEquals(0.0, afterRejectedOverpayment.invoice.remainingBalance, 0.01)
        assertEquals(1, afterRejectedOverpayment.payments.size)
        assertEquals(
            120000.0,
            repository.allFinanceTransactions.first()
                .filter { it.type == FinanceType.INCOME }.sumOf { it.amount },
            0.01
        )
    }

    @Test
    fun `quotation creation pdf and jpg generation with FileProvider URI`() = runBlocking {
        repository.ensureBusinessProfileSeeded()
        val profile = repository.businessProfile.first()
        val dateMillis = Formatters.localDateToEpochMillis(LocalDate.of(2026, 11, 20))
        val quoteId = repository.saveQuotation(
            quotation = QuotationEntity(
                quotationNumber = "QTN-778",
                quotationDateMillis = dateMillis,
                customerName = "Saman Silva",
                customerContact = "0719876543",
                projectName = "Office Partition & Ceiling",
                projectLocation = "Colombo 05",
                discount = 2500.0
            ),
            items = listOf(
                QuotationItemEntity(
                    quotationId = 0,
                    locationLabel = "1st Floor Hall",
                    description = "Tempered Glass Partition & Aluminium Door",
                    quantity = 3.0,
                    unitPrice = 25000.0
                )
            )
        )

        val quote = repository.getQuotation(quoteId)!!
        assertEquals("QTN-778", quote.quotation.quotationNumber)
        assertEquals(72500.0, quote.quotation.grandTotal, 0.01)

        val jpgGen = DocumentImageGenerator(context)
        val jpgFile = jpgGen.generateQuotationJpg(quote, profile)
        assertTrue(jpgFile.exists() && jpgFile.length() > 1000)
        val jpgBytes = jpgFile.inputStream().use { it.readNBytes(2) }
        assertEquals(0xFF, jpgBytes[0].toInt() and 0xFF)
        assertEquals(0xD8, jpgBytes[1].toInt() and 0xFF)

        val uri = ShareHelper.uriForFile(context, jpgFile)
        assertTrue(uri.toString().startsWith("content://"))
        val summaryText = ShareHelper.buildQuotationTextSummary(quote, profile)
        assertTrue(summaryText.contains("QTN-778"))
        assertTrue(summaryText.contains(profile.businessName))

        // Verify Invoice JPG generation as well
        val invId = repository.saveInvoice(
            invoice = InvoiceEntity(
                invoiceNumber = "INV-800",
                invoiceDateMillis = dateMillis,
                customerName = "Saman Silva",
                advancePayment = 10000.0
            ),
            items = listOf(
                InvoiceItemEntity(
                    invoiceId = 0,
                    locationLabel = "Lobby",
                    description = "Aluminium Sliding Door",
                    quantity = 1.0,
                    unitPrice = 65000.0
                )
            )
        )
        val inv = repository.getInvoice(invId)!!
        val invJpg = jpgGen.generateInvoiceJpg(inv, profile)
        assertTrue(invJpg.exists() && invJpg.length() > 1000)
        val invUri = ShareHelper.uriForFile(context, invJpg)
        assertTrue(invUri.toString().startsWith("content://"))
    }

    @Test
    fun `attendance monetary OT duplicate prevention and monthly payroll isolation`() = runBlocking {
        val empId = repository.saveEmployee(
            EmployeeEntity(
                name = "Kamal Fernando",
                phone = "0761112233",
                jobPosition = "Senior Fabricator",
                dailyWage = 4000.0
            )
        )
        val emp = repository.observeEmployee(empId).first()!!

        val octDay1 = Formatters.localDateToEpochMillis(LocalDate.of(2026, 10, 12))
        val novDay1 = Formatters.localDateToEpochMillis(LocalDate.of(2026, 11, 5))
        val novDay2 = Formatters.localDateToEpochMillis(LocalDate.of(2026, 11, 6))

        // October entry
        repository.saveAttendance(
            employee = emp,
            workDateMillis = octDay1,
            dailyWageInput = 4000.0,
            status = AttendanceStatus.FULL_DAY,
            otAmount = 1000.0,
            advanceAmount = 500.0,
            paymentAmount = 0.0,
            notes = "Oct work"
        ).getOrThrow()

        // November entry 1 (Full day + 1500 monetary OT - 2000 advance)
        val nov1Id = repository.saveAttendance(
            employee = emp,
            workDateMillis = novDay1,
            dailyWageInput = 4000.0,
            status = AttendanceStatus.FULL_DAY,
            otAmount = 1500.0,
            advanceAmount = 2000.0,
            paymentAmount = 0.0,
            notes = "Overtime install"
        ).getOrThrow()

        // Duplicate entry for same employee + same date must fail
        val duplicateAttempt = repository.saveAttendance(
            employee = emp,
            workDateMillis = novDay1,
            dailyWageInput = 4000.0,
            status = AttendanceStatus.FULL_DAY,
            otAmount = 0.0,
            advanceAmount = 0.0,
            paymentAmount = 0.0,
            notes = "Duplicate"
        )
        assertTrue(duplicateAttempt.isFailure)

        // November entry 2 (Half day = 2000 + 500 OT = 2500)
        repository.saveAttendance(
            employee = emp,
            workDateMillis = novDay2,
            dailyWageInput = 4000.0,
            status = AttendanceStatus.HALF_DAY,
            otAmount = 500.0,
            advanceAmount = 0.0,
            paymentAmount = 1000.0,
            notes = "Half day"
        ).getOrThrow()

        // Check November isolation and calculations
        val novEntries = repository.observeEmployeeMonthlyAttendance(empId, 2026, 11).first()
        val novSummary = MonthlyPayrollSummary.fromEntries(novEntries)
        assertEquals(1, novSummary.totalWorkingDays)
        assertEquals(1, novSummary.totalHalfDays)
        assertEquals(6000.0, novSummary.totalDailyWages, 0.01)
        assertEquals(2000.0, novSummary.totalOtAmount, 0.01)
        assertEquals(2000.0, novSummary.totalAdvances, 0.01)
        assertEquals(1000.0, novSummary.totalPayments, 0.01)
        assertEquals(5000.0, novSummary.finalRemainingBalance, 0.01)

        // October remains preserved separately
        val octEntries = repository.observeEmployeeMonthlyAttendance(empId, 2026, 10).first()
        assertEquals(1, octEntries.size)
        assertEquals(4500.0, MonthlyPayrollSummary.fromEntries(octEntries).finalRemainingBalance, 0.01)

        // Editing Nov1 recalculates November summary without duplicating finance expense
        repository.saveAttendance(
            id = nov1Id,
            employee = emp,
            workDateMillis = novDay1,
            dailyWageInput = 4000.0,
            status = AttendanceStatus.FULL_DAY,
            otAmount = 2500.0,
            advanceAmount = 1000.0,
            paymentAmount = 0.0,
            notes = "Updated OT"
        ).getOrThrow()

        val updatedNovSummary = MonthlyPayrollSummary.fromEntries(
            repository.observeEmployeeMonthlyAttendance(empId, 2026, 11).first()
        )
        assertEquals(3000.0, updatedNovSummary.totalOtAmount, 0.01)
        assertEquals(1000.0, updatedNovSummary.totalAdvances, 0.01)
        assertEquals(7000.0, updatedNovSummary.finalRemainingBalance, 0.01)

        // Check linked finance records: 3 attendance entries with payments/advances -> 3 expense records total
        val financeExpenses = repository.allFinanceTransactions.first().filter { it.type == FinanceType.EXPENSE }
        assertEquals(3, financeExpenses.size)
    }

    @Test
    fun `switching businesses isolates customers invoices and invoice items`() = runBlocking {
        val preferences = PreferencesManager(context)
        preferences.setActiveBusinessId(1)
        repository.ensureBusinessProfileSeeded()

        val legacyCustomerId = repository.saveCustomer(
            CustomerEntity(name = "Legacy Alawala Customer")
        )
        val management = BusinessManagementRepository(db, preferences)
        val secondBusiness = management.createBusiness(
            businessName = "Demo Retail Store",
            phone = "0710000000"
        )
        management.switchBusiness(secondBusiness.id)

        val retailCustomerId = repository.saveCustomer(
            CustomerEntity(name = "Retail Store Customer")
        )
        val retailInvoiceId = repository.saveInvoice(
            invoice = InvoiceEntity(
                invoiceNumber = "",
                invoiceDateMillis = Formatters.localDateToEpochMillis(LocalDate.of(2026, 12, 1)),
                customerId = retailCustomerId,
                customerName = "Retail Store Customer"
            ),
            items = listOf(
                InvoiceItemEntity(
                    invoiceId = 0,
                    description = "Retail item",
                    quantity = 2.0,
                    unitPrice = 1500.0
                )
            )
        )

        assertEquals(listOf("Retail Store Customer"), repository.allCustomers.first().map { it.name })
        assertTrue(repository.observeCustomer(legacyCustomerId).first() == null)
        assertEquals(1, repository.allInvoices.first().size)
        assertEquals(retailInvoiceId, repository.allInvoices.first().single().invoice.id)
        assertEquals(secondBusiness.id, repository.allInvoices.first().single().invoice.businessId)
        assertEquals(secondBusiness.id, repository.allInvoices.first().single().items.single().businessId)

        management.switchBusiness(1)
        assertEquals(listOf("Legacy Alawala Customer"), repository.allCustomers.first().map { it.name })
        assertTrue(repository.allInvoices.first().isEmpty())
        assertNotNull(repository.observeCustomer(legacyCustomerId).first())

        management.switchBusiness(secondBusiness.id)
        assertEquals(listOf("Retail Store Customer"), repository.allCustomers.first().map { it.name })
        assertEquals(1, repository.allInvoices.first().size)
    }

    @Test
    fun `purchase orders and goods receipts reject cross-business inventory and order references`() = runBlocking {
        val preferences = PreferencesManager(context)
        preferences.setActiveBusinessId(1)
        repository.ensureBusinessProfileSeeded()
        val alawalaStockId = repository.saveInventoryItem(
            com.example.data.local.InventoryItemEntity(name = "Alawala Stock", quantityOnHand = 0.0)
        )
        val management = BusinessManagementRepository(db, preferences)
        val secondBusiness = management.createBusiness(businessName = "Purchasing Isolation Test")
        management.switchBusiness(secondBusiness.id)
        val secondStockId = repository.saveInventoryItem(
            com.example.data.local.InventoryItemEntity(name = "Second Business Stock", quantityOnHand = 0.0)
        )
        val secondOrderId = repository.savePurchaseOrder(
            com.example.data.local.PurchaseOrderEntity(orderNumber = "PO-SECOND-BIZ", totalAmount = 200.0),
            listOf(
                com.example.data.local.PurchaseOrderItemEntity(
                    purchaseOrderId = 0, inventoryItemId = secondStockId, description = "Second Business Stock",
                    unit = "pcs", quantity = 2.0, unitCost = 100.0, lineTotal = 200.0
                )
            )
        ).getOrThrow()
        repository.transitionPurchaseOrder(secondOrderId, com.example.data.local.PurchaseOrderStatus.APPROVED).getOrThrow()
        repository.transitionPurchaseOrder(secondOrderId, com.example.data.local.PurchaseOrderStatus.SENT).getOrThrow()

        management.switchBusiness(1)
        val foreignStockOrder = repository.savePurchaseOrder(
            com.example.data.local.PurchaseOrderEntity(orderNumber = "PO-FOREIGN-STOCK", totalAmount = 200.0),
            listOf(
                com.example.data.local.PurchaseOrderItemEntity(
                    purchaseOrderId = 0, inventoryItemId = secondStockId, description = "Foreign stock",
                    unit = "pcs", quantity = 2.0, unitCost = 100.0, lineTotal = 200.0
                )
            )
        )
        assertTrue("A PO cannot reference another business inventory item", foreignStockOrder.isFailure)

        val foreignOrderReceipt = repository.postGoodsReceipt(
            com.example.data.local.GoodsReceiptEntity(receiptNumber = "GRN-FOREIGN-PO", purchaseOrderId = secondOrderId),
            listOf(
                com.example.data.local.GoodsReceiptItemEntity(
                    goodsReceiptId = 0, purchaseOrderItemId = 1, inventoryItemId = secondStockId,
                    acceptedQuantity = 1.0, rejectedQuantity = 0.0, unitCost = 100.0
                )
            )
        )
        assertTrue("A GRN cannot post against another business purchase order", foreignOrderReceipt.isFailure)
        assertTrue(db.businessOperationsDao().getGoodsReceiptsForBusiness(1).isEmpty())
        assertEquals(0.0, repository.allInventoryItems.first().single { it.id == alawalaStockId }.quantityOnHand, 0.000001)
        management.switchBusiness(secondBusiness.id)
        assertEquals(0.0, repository.allInventoryItems.first().single { it.id == secondStockId }.quantityOnHand, 0.000001)
    }

    @Test
    fun `backup verification and restore preserves all records`() = runBlocking {
        // Robolectric tests share the application DataStore; reset the active tenant explicitly.
        PreferencesManager(context).setActiveBusinessId(1)
        repository.ensureBusinessProfileSeeded()
        repository.saveBusinessProfile(
            BusinessProfileEntity(
                businessName = "Alawala Aluminium",
                bankName = "Commercial Bank",
                accountNumber = "8001234567"
            )
        )
        repository.saveCustomer(CustomerEntity(name = "Backup Client", phone = "0770001111"))
        repository.saveAsset(AssetEntity(assetCode = "AST-BK-01", name = "Backup Office Chair", category = "Furniture", quantity = 2, purchasePrice = 15000.0, currentValue = 12000.0))

        val backupManager = BackupManager(context, db, PreferencesManager(context))
        val json = backupManager.createBackupJsonString()
        val verification = backupManager.verifyBackupJson(json)
        assertTrue(verification.isValid)
        assertEquals(1, verification.customerCount)
        assertTrue(json.contains("\"businessAssets\""))

        // Corrupt JSON should fail verification
        assertFalse(backupManager.verifyBackupJson("{bad json").isValid)

        // Wipe and restore
        db.customerDao().deleteAll()
        db.businessOperationsDao().deleteAllAssets()
        assertEquals(0, repository.allCustomers.first().size)
        assertTrue(repository.allAssets.first().isEmpty())

        val restoreRes = backupManager.restoreFromBackupJson(json).getOrThrow()
        assertTrue(restoreRes.isValid)
        assertEquals(1, repository.allCustomers.first().size)
        assertEquals("Backup Client", repository.allCustomers.first().first().name)
        assertEquals("Commercial Bank", repository.businessProfile.first().bankName)
        val restoredAsset = repository.allAssets.first().single()
        assertEquals("Backup Office Chair", restoredAsset.name)
        assertEquals(1, restoredAsset.businessId)
        assertEquals("AST-BK-01", restoredAsset.assetCode)
        assertEquals("Furniture", restoredAsset.category)
        assertEquals(2, restoredAsset.quantity)
        assertEquals(15000.0, restoredAsset.purchasePrice, 0.01)
        assertEquals(12000.0, restoredAsset.currentValue, 0.01)
        assertEquals(30000.0, restoredAsset.purchasePrice * restoredAsset.quantity, 0.01)
        assertEquals(24000.0, restoredAsset.currentValue * restoredAsset.quantity, 0.01)
    }

    @Test
    fun `legacy backup without operations arrays restores to Alawala and clears newer assets`() = runBlocking {
        val preferences = PreferencesManager(context)
        preferences.setActiveBusinessId(1)
        repository.ensureBusinessProfileSeeded()
        repository.saveCustomer(CustomerEntity(name = "Legacy Backup Customer"))
        repository.saveAsset(
            AssetEntity(
                assetCode = "AST-CURRENT",
                name = "Newer Asset",
                quantity = 1,
                purchasePrice = 25000.0,
                currentValue = 20000.0
            )
        )

        val backupManager = BackupManager(context, db, preferences)
        val legacyRoot = org.json.JSONObject(backupManager.createBackupJsonString())
        legacyRoot.remove("businessProfiles")
        legacyRoot.remove("activeBusinessId")
        legacyRoot.remove("businessAssets")
        legacyRoot.remove("inventoryItems")
        legacyRoot.remove("projects")
        legacyRoot.remove("suppliers")
        legacyRoot.remove("purchases")
        legacyRoot.remove("businessReminders")
        legacyRoot.remove("projectCosts")
        legacyRoot.remove("purchaseItems")
        legacyRoot.remove("inventoryMovements")
        legacyRoot.getJSONArray("customers").getJSONObject(0).remove("businessId")

        val restored = backupManager.restoreFromBackupJson(legacyRoot.toString()).getOrThrow()
        assertTrue(restored.isValid)
        assertEquals(1, repository.allCustomers.first().size)
        assertEquals("Legacy Backup Customer", repository.allCustomers.first().single().name)
        assertEquals(1, repository.allCustomers.first().single().businessId)
        assertTrue("Assets absent from a legacy backup must not remain after restore", repository.allAssets.first().isEmpty())
        assertEquals(1, preferences.preferencesFlow.first().activeBusinessId)
    }

    @Test
    fun `switching businesses isolates quotations employees attendance and finance`() = runBlocking {
        val preferences = PreferencesManager(context)
        preferences.setActiveBusinessId(1)
        repository.ensureBusinessProfileSeeded()
        val management = BusinessManagementRepository(db, preferences)
        val secondBusiness = management.createBusiness(
            businessName = "Demo Services",
            phone = "0711112222"
        )

        management.switchBusiness(secondBusiness.id)
        val quoteId = repository.saveQuotation(
            quotation = QuotationEntity(
                quotationNumber = "",
                quotationDateMillis = Formatters.localDateToEpochMillis(LocalDate.of(2026, 12, 2)),
                customerName = "Services Customer"
            ),
            items = listOf(
                QuotationItemEntity(
                    quotationId = 0,
                    description = "Installation service",
                    quantity = 1.0,
                    unitPrice = 25000.0
                )
            )
        )
        val employeeId = repository.saveEmployee(
            EmployeeEntity(name = "Services Technician", dailyWage = 3500.0)
        )
        val workDate = Formatters.localDateToEpochMillis(LocalDate.of(2026, 12, 3))
        repository.saveAttendance(
            employee = repository.observeEmployee(employeeId).first()!!,
            workDateMillis = workDate,
            dailyWageInput = 3500.0,
            status = AttendanceStatus.FULL_DAY,
            otAmount = 500.0,
            advanceAmount = 500.0,
            paymentAmount = 0.0,
            notes = "Tenant isolation check"
        ).getOrThrow()
        repository.saveFinanceTransaction(
            FinanceTransactionEntity(
                type = FinanceType.INCOME,
                category = "Service Revenue",
                transactionDateMillis = workDate,
                year = 2026,
                month = 12,
                amount = 25000.0,
                description = "Demo Services income"
            )
        ).getOrThrow()

        assertEquals(quoteId, repository.allQuotations.first().single().quotation.id)
        assertEquals(secondBusiness.id, repository.allQuotations.first().single().quotation.businessId)
        assertEquals(listOf("Services Technician"), repository.allEmployees.first().map { it.name })
        assertEquals(secondBusiness.id, repository.allEmployees.first().single().businessId)
        assertEquals(1, repository.allAttendance.first().size)
        assertEquals(secondBusiness.id, repository.allAttendance.first().single().businessId)
        assertEquals(2, repository.allFinanceTransactions.first().size)
        assertTrue(repository.allFinanceTransactions.first().all { it.businessId == secondBusiness.id })

        management.switchBusiness(1)
        assertTrue(repository.allQuotations.first().isEmpty())
        assertTrue(repository.allEmployees.first().isEmpty())
        assertTrue(repository.allAttendance.first().isEmpty())
        assertTrue(repository.allFinanceTransactions.first().isEmpty())

        management.switchBusiness(secondBusiness.id)
        assertEquals(1, repository.allQuotations.first().size)
        assertEquals(1, repository.allEmployees.first().size)
        assertEquals(1, repository.allAttendance.first().size)
        // Attendance creates one payroll expense and the explicit service income adds another record.
        assertEquals(2, repository.allFinanceTransactions.first().size)
    }


    @Test
    fun `business operations isolate suppliers stock projects costs and purchases`() = runBlocking {
        repository.ensureBusinessProfileSeeded()
        val preferences = PreferencesManager(context)
        db.businessProfileDao().upsertProfile(
            BusinessProfileEntity(id = 2, businessName = "Second Business")
        )

        preferences.setActiveBusinessId(1)
        val legacySupplierId = repository.saveSupplier(
            com.example.data.local.SupplierEntity(name = "Alawala Supplier")
        )
        val legacyStockId = repository.saveInventoryItem(
            com.example.data.local.InventoryItemEntity(name = "Aluminium Profile", quantityOnHand = 10.0)
        )
        val legacyProjectId = repository.saveProject(
            com.example.data.local.ProjectEntity(name = "Alawala Pantry", quotedAmount = 1500.0)
        )
        repository.saveProjectCost(
            com.example.data.local.ProjectCostEntity(
                projectId = legacyProjectId,
                description = "Installation labour",
                amount = 200.0
            )
        )
        repository.savePurchase(
            com.example.data.local.PurchaseEntity(
                supplierId = legacySupplierId,
                supplierName = "Alawala Supplier",
                referenceNumber = "PUR-AL-001",
                totalAmount = 500.0,
                subtotal = 500.0,
                paidAmount = 100.0,
                paymentStatus = "PARTIALLY_PAID"
            ),
            listOf(
                com.example.data.local.PurchaseItemEntity(
                    purchaseId = 0L,
                    inventoryItemId = legacyStockId,
                    description = "Aluminium Profile",
                    quantity = 5.0,
                    unitCost = 100.0,
                    lineTotal = 500.0
                )
            )
        ).getOrThrow()
        assertEquals(15.0, repository.allInventoryItems.first().single().quantityOnHand, 0.01)

        preferences.setActiveBusinessId(2)
        val secondSupplierId = repository.saveSupplier(
            com.example.data.local.SupplierEntity(name = "Second Business Supplier")
        )
        val secondStockId = repository.saveInventoryItem(
            com.example.data.local.InventoryItemEntity(name = "Second Business Stock", quantityOnHand = 3.0)
        )
        val secondProjectId = repository.saveProject(
            com.example.data.local.ProjectEntity(name = "Second Business Project", quotedAmount = 900.0)
        )
        repository.saveProjectCost(
            com.example.data.local.ProjectCostEntity(
                projectId = secondProjectId,
                description = "Second business labour",
                amount = 100.0
            )
        )
        repository.savePurchase(
            com.example.data.local.PurchaseEntity(
                supplierId = secondSupplierId,
                supplierName = "Second Business Supplier",
                referenceNumber = "PUR-SECOND-001",
                totalAmount = 120.0,
                subtotal = 120.0,
                paidAmount = 120.0,
                paymentStatus = "PAID"
            ),
            listOf(
                com.example.data.local.PurchaseItemEntity(
                    purchaseId = 0L,
                    inventoryItemId = secondStockId,
                    description = "Second Business Stock",
                    quantity = 2.0,
                    unitCost = 60.0,
                    lineTotal = 120.0
                )
            )
        ).getOrThrow()

        assertEquals(listOf("Second Business Supplier"), repository.allSuppliers.first().map { it.name })
        assertEquals(listOf("Second Business Stock"), repository.allInventoryItems.first().map { it.name })
        assertEquals(listOf("Second Business Project"), repository.allProjects.first().map { it.name })
        assertEquals(1, repository.allProjectCosts.first().size)
        assertEquals("PUR-SECOND-001", repository.allPurchases.first().single().referenceNumber)

        // Switching back must reveal the original Alawala records, without mixing tenant data.
        preferences.setActiveBusinessId(1)
        assertEquals(listOf("Alawala Supplier"), repository.allSuppliers.first().map { it.name })
        assertEquals(listOf("Aluminium Profile"), repository.allInventoryItems.first().map { it.name })
        assertEquals(listOf("Alawala Pantry"), repository.allProjects.first().map { it.name })
        assertEquals(1, repository.allProjectCosts.first().size)
        assertEquals("PUR-AL-001", repository.allPurchases.first().single().referenceNumber)
        assertEquals(15.0, repository.allInventoryItems.first().single().quantityOnHand, 0.01)

        // An ID from another business cannot be deleted while Alawala is active.
        repository.deleteSupplier(secondSupplierId)
        preferences.setActiveBusinessId(2)
        assertEquals(listOf("Second Business Supplier"), repository.allSuppliers.first().map { it.name })
        assertEquals(5.0, repository.allInventoryItems.first().single().quantityOnHand, 0.01)
    }


    @Test
    fun `invoice cannot reference another businesses customer or source quotation`() = runBlocking {
        repository.ensureBusinessProfileSeeded()
        val preferences = PreferencesManager(context)
        val management = BusinessManagementRepository(db, preferences)
        val secondBusiness = management.createBusiness(
            businessName = "Second Business",
            phone = "0712345678"
        )

        management.switchBusiness(secondBusiness.id)
        val foreignCustomerId = repository.saveCustomer(
            CustomerEntity(name = "Second Business Customer")
        )
        val foreignQuotationId = repository.saveQuotation(
            quotation = QuotationEntity(
                quotationNumber = "",
                quotationDateMillis = System.currentTimeMillis(),
                customerName = "Second Business Customer"
            ),
            items = listOf(
                QuotationItemEntity(
                    quotationId = 0,
                    description = "Foreign service",
                    quantity = 1.0,
                    unitPrice = 1000.0
                )
            )
        )

        management.switchBusiness(1)
        val foreignCustomerInvoice = runCatching { repository.saveInvoice(
            invoice = InvoiceEntity(
                invoiceNumber = "",
                invoiceDateMillis = System.currentTimeMillis(),
                customerId = foreignCustomerId,
                customerName = "Second Business Customer"
            ),
            items = listOf(
                InvoiceItemEntity(
                    invoiceId = 0,
                    description = "Unauthorized customer link",
                    quantity = 1.0,
                    unitPrice = 1000.0
                )
            )
        ) }
        assertTrue("Invoice must reject a customer owned by another business", foreignCustomerInvoice.isFailure)
        assertTrue(repository.allInvoices.first().isEmpty())

        val foreignQuotationInvoice = runCatching { repository.saveInvoice(
            invoice = InvoiceEntity(
                invoiceNumber = "",
                invoiceDateMillis = System.currentTimeMillis(),
                sourceQuotationId = foreignQuotationId,
                customerName = "Foreign quotation"
            ),
            items = listOf(
                InvoiceItemEntity(
                    invoiceId = 0,
                    description = "Unauthorized quotation conversion",
                    quantity = 1.0,
                    unitPrice = 1000.0
                )
            )
        ) }
        assertTrue("Invoice must reject a source quotation owned by another business", foreignQuotationInvoice.isFailure)
        assertTrue(repository.allInvoices.first().isEmpty())

        management.switchBusiness(secondBusiness.id)
        assertEquals(1, repository.allQuotations.first().size)
        assertEquals("Second Business Customer", repository.allCustomers.first().single().name)
    }
 
    @Test
    fun crossBusinessProjectCostsPurchasesAndStockMovementsAreRejected() = runBlocking {
        repository.ensureBusinessProfileSeeded()
        val preferences = PreferencesManager(context)
        val management = BusinessManagementRepository(db, preferences)
        val secondBusiness = management.createBusiness(
            businessName = "Foreign Operations Business",
            phone = "0711111111"
        )

        management.switchBusiness(secondBusiness.id)
        val foreignSupplierId = repository.saveSupplier(
            com.example.data.local.SupplierEntity(name = "Foreign Supplier")
        )
        val foreignStockId = repository.saveInventoryItem(
            com.example.data.local.InventoryItemEntity(name = "Foreign Stock", quantityOnHand = 8.0)
        )
        val foreignProjectId = repository.saveProject(
            com.example.data.local.ProjectEntity(name = "Foreign Project")
        )

        management.switchBusiness(1)
        val localSupplierId = repository.saveSupplier(
            com.example.data.local.SupplierEntity(name = "Local Supplier")
        )

        val foreignProjectCost = runCatching {
            repository.saveProjectCost(
                com.example.data.local.ProjectCostEntity(
                    projectId = foreignProjectId,
                    description = "Must not cross business boundary",
                    amount = 100.0
                )
            )
        }
        assertTrue("Project cost must reject a project owned by another business", foreignProjectCost.isFailure)

        val foreignSupplierPurchase = repository.savePurchase(
            com.example.data.local.PurchaseEntity(
                supplierId = foreignSupplierId,
                supplierName = "Foreign Supplier",
                referenceNumber = "FOREIGN-SUPPLIER-PURCHASE",
                subtotal = 100.0,
                totalAmount = 100.0
            ),
            listOf(
                com.example.data.local.PurchaseItemEntity(
                    purchaseId = 0L,
                    description = "Local item",
                    quantity = 1.0,
                    unitCost = 100.0,
                    lineTotal = 100.0
                )
            )
        )
        assertTrue("Purchase must reject a supplier owned by another business", foreignSupplierPurchase.isFailure)

        val foreignStockPurchase = repository.savePurchase(
            com.example.data.local.PurchaseEntity(
                supplierId = localSupplierId,
                supplierName = "Local Supplier",
                referenceNumber = "FOREIGN-STOCK-PURCHASE",
                subtotal = 100.0,
                totalAmount = 100.0
            ),
            listOf(
                com.example.data.local.PurchaseItemEntity(
                    purchaseId = 0L,
                    inventoryItemId = foreignStockId,
                    description = "Foreign stock",
                    quantity = 1.0,
                    unitCost = 100.0,
                    lineTotal = 100.0
                )
            )
        )
        assertTrue("Purchase must reject inventory owned by another business", foreignStockPurchase.isFailure)

        val foreignStockMovement = repository.recordInventoryMovement(
            com.example.data.local.InventoryMovementEntity(
                inventoryItemId = foreignStockId,
                movementType = com.example.data.local.InventoryMovementType.USED,
                quantityChange = -1.0,
                unitCost = 100.0
            )
        )
        assertTrue("Stock movement must reject inventory owned by another business", foreignStockMovement.isFailure)

        assertTrue(repository.allProjectCosts.first().isEmpty())
        assertTrue(repository.allPurchases.first().isEmpty())
        assertTrue(repository.allInventoryMovements.first().isEmpty())

        management.switchBusiness(secondBusiness.id)
        assertEquals(listOf("Foreign Supplier"), repository.allSuppliers.first().map { it.name })
        assertEquals(listOf("Foreign Stock"), repository.allInventoryItems.first().map { it.name })
        assertEquals(listOf("Foreign Project"), repository.allProjects.first().map { it.name })
        assertEquals(8.0, repository.allInventoryItems.first().single().quantityOnHand, 0.01)
    }

    @Test
    fun `manual bank statement match can be undone and remains business scoped`() = runBlocking {
        repository.ensureBusinessProfileSeeded()
        val preferences = PreferencesManager(context)
        val management = BusinessManagementRepository(db, preferences)
        val secondBusiness = management.createBusiness(
            businessName = "Bank Test Business",
            phone = "0711112222"
        )
        // createBusiness activates the new tenant; create the original account under business 1.
        management.switchBusiness(1)

        val accountId = repository.saveBankAccount(
            BankAccountEntity(
                bankName = "Test Bank",
                accountName = "Current",
                maskedAccountNumber = "****1234",
                currencyCode = "LKR",
                openingBalance = 0.0,
                openingBalanceDateMillis = 0L
            )
        ).getOrThrow()
        val transactionId = repository.recordBankTransaction(
            BankLedgerTransactionEntity(
                bankAccountId = accountId,
                transactionDateMillis = 1000L,
                direction = BankLedgerDirection.CREDIT,
                amount = 1250.0,
                reference = "MANUAL-01",
                description = "Manual deposit"
            )
        ).getOrThrow()
        val lineId = repository.importBankStatementLines(
            accountId,
            listOf(
                BankStatementLineEntity(
                    bankAccountId = accountId,
                    transactionDateMillis = 1000L,
                    description = "Manual deposit",
                    reference = "MANUAL-01",
                    credit = 1250.0,
                    externalLineKey = "MANUAL-01"
                )
            )
        ).getOrThrow().let { db.bankLedgerDao().getStatementLines(1, accountId).single().id }

        repository.matchBankStatementLine(lineId, transactionId).getOrThrow()
        assertEquals(transactionId, db.bankLedgerDao().getStatementLine(lineId, 1)?.matchedBankTransactionId)

        repository.unmatchBankStatementLine(lineId).getOrThrow()
        assertEquals(null, db.bankLedgerDao().getStatementLine(lineId, 1)?.matchedBankTransactionId)

        management.switchBusiness(secondBusiness.id)
        assertTrue("A different business cannot undo the first business match", repository.unmatchBankStatementLine(lineId).isFailure)
        management.switchBusiness(1)
        assertEquals(1, db.bankLedgerDao().getStatementLines(1, accountId).size)
    }

}
