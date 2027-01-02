package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AlawalaDatabase
import com.example.data.local.BankAccountEntity
import com.example.data.local.BankLedgerTransactionEntity
import com.example.data.local.BankReconciliationEntity
import com.example.data.local.BankStatementLineEntity
import com.example.data.local.BusinessProfileEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.PreferencesManager
import com.example.data.repository.BusinessManagementRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BusinessManagementRepositoryDeleteTest {
    private lateinit var database: AlawalaDatabase
    private lateinit var preferences: PreferencesManager
    private lateinit var repository: BusinessManagementRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AlawalaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        preferences = PreferencesManager(context)
        repository = BusinessManagementRepository(database, preferences)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun deleteBusinessRemovesOnlyItsTenantRowsAndRestoresPrimarySelection() = runBlocking {
        database.businessProfileDao().upsertProfile(
            BusinessProfileEntity(id = 1, businessName = "Alawala Aluminium")
        )
        database.businessProfileDao().upsertProfile(
            BusinessProfileEntity(id = 2, businessName = "Business Two")
        )
        database.businessProfileDao().upsertProfile(
            BusinessProfileEntity(id = 3, businessName = "Business Three")
        )
        preferences.setActiveBusinessId(2)

        val customerOne = database.customerDao().insertCustomer(
            CustomerEntity(businessId = 1, name = "Primary customer")
        )
        val customerTwo = database.customerDao().insertCustomer(
            CustomerEntity(businessId = 2, name = "Deleted business customer")
        )
        val customerThree = database.customerDao().insertCustomer(
            CustomerEntity(businessId = 3, name = "Retained business customer")
        )
        database.invoiceDao().insertInvoice(
            InvoiceEntity(
                businessId = 1,
                invoiceNumber = "INV-1",
                invoiceDateMillis = 1L,
                customerId = customerOne,
                customerName = "Primary customer"
            )
        )
        database.invoiceDao().insertInvoice(
            InvoiceEntity(
                businessId = 2,
                invoiceNumber = "INV-2",
                invoiceDateMillis = 2L,
                customerId = customerTwo,
                customerName = "Deleted business customer"
            )
        )
        database.invoiceDao().insertInvoice(
            InvoiceEntity(
                businessId = 3,
                invoiceNumber = "INV-3",
                invoiceDateMillis = 3L,
                customerId = customerThree,
                customerName = "Retained business customer"
            )
        )

        val deletedAccountId = database.bankLedgerDao().insertAccount(
            BankAccountEntity(
                businessId = 2,
                bankName = "Delete Bank",
                accountName = "Business Two Account"
            )
        )
        val retainedAccountId = database.bankLedgerDao().insertAccount(
            BankAccountEntity(
                businessId = 3,
                bankName = "Keep Bank",
                accountName = "Business Three Account"
            )
        )
        database.bankLedgerDao().insertTransaction(
            BankLedgerTransactionEntity(
                businessId = 2,
                bankAccountId = deletedAccountId,
                transactionDateMillis = 10L,
                direction = "CREDIT",
                amount = 100.0,
                description = "Business Two transaction"
            )
        )
        database.bankLedgerDao().insertStatementLines(
            listOf(
                BankStatementLineEntity(
                    businessId = 2,
                    bankAccountId = deletedAccountId,
                    transactionDateMillis = 11L,
                    description = "Business Two statement",
                    externalLineKey = "B2-LINE-1"
                )
            )
        )
        database.bankLedgerDao().insertReconciliation(
            BankReconciliationEntity(
                businessId = 2,
                bankAccountId = deletedAccountId,
                statementEndMillis = 12L,
                statementClosingBalance = 100.0,
                bookBalance = 100.0,
                difference = 0.0
            )
        )

        repository.deleteBusiness(2)

        assertNotNull(database.businessProfileDao().getProfileById(1))
        assertNull(database.businessProfileDao().getProfileById(2))
        assertNotNull(database.businessProfileDao().getProfileById(3))
        assertEquals(1, preferences.preferencesFlow.first().activeBusinessId)

        assertEquals(1, database.customerDao().getCustomersForBusiness(1).size)
        assertTrue(database.customerDao().getCustomersForBusiness(2).isEmpty())
        assertEquals(1, database.customerDao().getCustomersForBusiness(3).size)
        assertEquals(1, database.invoiceDao().getInvoicesForBusiness(1).size)
        assertTrue(database.invoiceDao().getInvoicesForBusiness(2).isEmpty())
        assertEquals(1, database.invoiceDao().getInvoicesForBusiness(3).size)

        assertTrue(database.bankLedgerDao().getAccounts(2).isEmpty())
        assertEquals(1, database.bankLedgerDao().getAccounts(3).size)
        assertTrue(database.bankLedgerDao().getTransactions(2).isEmpty())
        assertTrue(database.bankLedgerDao().getStatementLines(2, deletedAccountId).isEmpty())
        assertTrue(database.bankLedgerDao().getReconciliations(2).isEmpty())
        assertEquals(retainedAccountId, database.bankLedgerDao().getAccounts(3).single().id)
    }

    @Test
    fun primaryAlawalaBusinessCannotBeDeleted() = runBlocking {
        database.businessProfileDao().upsertProfile(
            BusinessProfileEntity(id = 1, businessName = "Alawala Aluminium")
        )

        val result = runCatching { repository.deleteBusiness(1) }

        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
        assertNotNull(database.businessProfileDao().getProfileById(1))
    }
}
