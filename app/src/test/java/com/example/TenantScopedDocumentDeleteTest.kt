package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.BackupManager
import com.example.data.local.AlawalaDatabase
import com.example.data.local.BusinessProfileEntity
import com.example.data.local.InvoiceItemEntity
import com.example.data.local.FinancialPositionItemEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.QuotationEntity
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TenantScopedDocumentDeleteTest {
    private lateinit var db: AlawalaDatabase
    private lateinit var backupManager: BackupManager

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AlawalaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        backupManager = BackupManager(context, db, com.example.data.local.PreferencesManager(context))
    }

    @After
    fun tearDown() {
        db.close()
    }



    @Test
    fun invalidCrossBusinessBackupDoesNotDeleteExistingDatabaseRows() = runBlocking {
        db.businessProfileDao().upsertProfile(BusinessProfileEntity(id = 1, businessName = "Original Alawala"))
        val customerId = db.customerDao().insertCustomer(
            com.example.data.local.CustomerEntity(businessId = 1, name = "Existing customer")
        )
        val invoiceId = db.invoiceDao().insertInvoice(
            InvoiceEntity(
                businessId = 1,
                invoiceNumber = "INV-ORIGINAL-1",
                invoiceDateMillis = 1L,
                customerId = customerId,
                customerName = "Existing customer"
            )
        )

        val backup = JSONObject(backupManager.createBackupJsonString())
        backup.getJSONArray("businessProfiles").put(
            JSONObject().put("id", 2).put("businessName", "Other business")
        )
        backup.getJSONArray("invoiceItems").put(
            JSONObject()
                .put("id", 9001L)
                .put("businessId", 2)
                .put("invoiceId", invoiceId)
                .put("description", "Foreign business item")
                .put("quantity", 1.0)
                .put("unit", "pcs")
                .put("unitPrice", 10.0)
                .put("lineTotal", 10.0)
        )

        val restoreResult = backupManager.restoreFromBackupJson(backup.toString())

        assertTrue("Cross-business backup must be rejected", restoreResult.isFailure)
        assertEquals("Original Alawala", db.businessProfileDao().getProfileById(1)?.businessName)
        assertEquals(1, db.invoiceDao().getInvoicesForBusiness(1).size)
        assertTrue(db.invoiceDao().getInvoicesForBusiness(2).isEmpty())
    }

    @Test
    fun restoreValidationRejectsInvoiceItemAttachedAcrossBusinesses() {
        val profiles = listOf(
            BusinessProfileEntity(id = 1, businessName = "Business A"),
            BusinessProfileEntity(id = 2, businessName = "Business B")
        )
        val invoice = InvoiceEntity(
            id = 100,
            businessId = 1,
            invoiceNumber = "INV-A-1",
            invoiceDateMillis = 1L,
            customerName = "Customer A"
        )
        val foreignItem = InvoiceItemEntity(
            id = 200,
            businessId = 2,
            invoiceId = 100,
            description = "Foreign child row"
        )

        assertThrows(IllegalArgumentException::class.java) {
            backupManager.validateRestoreTenantIntegrity(
                profiles = profiles,
                customers = emptyList(),
                invoices = listOf(invoice),
                invoiceItems = listOf(foreignItem),
                invoicePayments = emptyList(),
                quotations = emptyList(),
                quotationItems = emptyList(),
                employees = emptyList(),
                attendance = emptyList(),
                finance = emptyList(),
                financialPositionItems = emptyList(),
                suppliers = emptyList(),
                inventory = emptyList(),
                projects = emptyList(),
                projectCosts = emptyList(),
                purchases = emptyList(),
                purchaseItems = emptyList(),
                movements = emptyList(),
                reminders = emptyList(),
                assets = emptyList(),
                purchaseOrders = emptyList(),
                purchaseOrderItems = emptyList(),
                goodsReceipts = emptyList(),
                goodsReceiptItems = emptyList(),
                supplierReturns = emptyList(),
                supplierReturnItems = emptyList()
            )
        }
    }

    @Test
    fun restoreValidationRejectsMissingOriginalBusinessProfile() {
        assertThrows(IllegalArgumentException::class.java) {
            backupManager.validateRestoreTenantIntegrity(
                profiles = listOf(BusinessProfileEntity(id = 2, businessName = "Business B")),
                customers = emptyList(),
                invoices = emptyList(),
                invoiceItems = emptyList(),
                invoicePayments = emptyList(),
                quotations = emptyList(),
                quotationItems = emptyList(),
                employees = emptyList(),
                attendance = emptyList(),
                finance = emptyList(),
                financialPositionItems = emptyList(),
                suppliers = emptyList(),
                inventory = emptyList(),
                projects = emptyList(),
                projectCosts = emptyList(),
                purchases = emptyList(),
                purchaseItems = emptyList(),
                movements = emptyList(),
                reminders = emptyList(),
                assets = emptyList(),
                purchaseOrders = emptyList(),
                purchaseOrderItems = emptyList(),
                goodsReceipts = emptyList(),
                goodsReceiptItems = emptyList(),
                supplierReturns = emptyList(),
                supplierReturnItems = emptyList()
            )
        }
    }

    @Test
    fun invoiceDeleteCannotDeleteAnotherBusinessDocument() = runBlocking {
        val foreignId = db.invoiceDao().insertInvoice(
            InvoiceEntity(
                businessId = 2,
                invoiceNumber = "INV-2026-0001",
                invoiceDateMillis = 1L,
                customerName = "Business B"
            )
        )

        db.invoiceDao().deleteInvoiceForBusiness(foreignId, businessId = 1)

        assertNotNull(db.invoiceDao().getInvoiceForBusiness(foreignId, businessId = 2))
        assertNull(db.invoiceDao().getInvoiceForBusiness(foreignId, businessId = 1))
    }


    @Test
    fun financialPositionDeleteCannotDeleteAnotherBusinessRecord() = runBlocking {
        val foreignId = db.financialPositionDao().insert(
            FinancialPositionItemEntity(
                businessId = 2,
                type = "CASH",
                name = "Business B opening balance",
                amount = 1250.0
            )
        )

        db.financialPositionDao().deleteForBusiness(foreignId, businessId = 1)

        assertNotNull(db.financialPositionDao().getItemForBusiness(foreignId, businessId = 2))
        assertNull(db.financialPositionDao().getItemForBusiness(foreignId, businessId = 1))
    }

    @Test
    fun quotationDeleteCannotDeleteAnotherBusinessDocument() = runBlocking {
        val foreignId = db.quotationDao().insertQuotation(
            QuotationEntity(
                businessId = 2,
                quotationNumber = "QUO-2026-0001",
                quotationDateMillis = 1L,
                customerName = "Business B"
            )
        )

        db.quotationDao().deleteQuotationForBusiness(foreignId, businessId = 1)

        assertNotNull(db.quotationDao().getQuotationForBusiness(foreignId, businessId = 2))
        assertNull(db.quotationDao().getQuotationForBusiness(foreignId, businessId = 1))
    }
}
