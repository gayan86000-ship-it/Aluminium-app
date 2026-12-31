package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AlawalaDatabase
import com.example.data.local.FinancialPositionItemEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.QuotationEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TenantScopedDocumentDeleteTest {
    private lateinit var db: AlawalaDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AlawalaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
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
