package com.example

import com.example.BuildConfig

import android.content.Context
import androidx.room.Room
import com.example.data.backup.BackupManager
import com.example.data.local.AlawalaDatabase
import com.example.data.local.BusinessProfileEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.PreferencesManager
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.json.JSONObject
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import kotlinx.coroutines.runBlocking

@RunWith(RobolectricTestRunner::class)
class BackupRestoreTenantIntegrityTest {
    private lateinit var context: Context
    private lateinit var database: AlawalaDatabase
    private lateinit var backupManager: BackupManager

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        database = Room.inMemoryDatabaseBuilder(context, AlawalaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        backupManager = BackupManager(context, database, PreferencesManager(context))
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun emptyDatabaseBackupSerializesAndPassesVerification() = runBlocking {
        val json = backupManager.createBackupJsonString()
        assertTrue(backupManager.verifyBackupJson(json).isValid)
    }

    @Test
    fun backupCacheFilenameMatchesInstalledAppEdition() = runBlocking {
        val file = backupManager.exportBackupToCacheFile()
        val prefix = if (BuildConfig.BIZFLOW_EDITION) "BizFlow_ERP_Backup_" else "Alawala_Aluminium_Backup_"
        assertTrue(file.name.startsWith(prefix))
        assertTrue(file.name.endsWith(".json"))
    }


    @Test
    fun defaultBusinessIdentityMatchesTheInstalledAppEdition() = runBlocking {
        val profile = BusinessProfileEntity()
        val expectedName = if (BuildConfig.BIZFLOW_EDITION) "My Business" else "Alawala Aluminium"
        val expectedIdentifier = if (BuildConfig.BIZFLOW_EDITION) "BizFlowERPBackup" else "AlawalaAluminiumBackup"
        assertTrue(profile.businessName == expectedName)
        val json = JSONObject(backupManager.createBackupJsonString())
        assertTrue(json.getString("appIdentifier") == expectedIdentifier)
        if (BuildConfig.BIZFLOW_EDITION) {
            assertTrue(profile.phone.isBlank() && profile.email.isBlank())
        } else {
            assertTrue(profile.phone == "0776558451" && profile.email == "gayan75000@gmail.com")
        }
    }

    @Test
    fun bizFlowBackupUsesItsOwnIdentifierAndNeutralDefaultProfile() = runBlocking {
        val bizFlowManager = BackupManager(
            context, database, PreferencesManager(context),
            appIdentifier = "BizFlowERPBackup",
            defaultBusinessProfile = BusinessProfileEntity(
                businessName = "My Business", phone = "", whatsapp = "", email = "",
                registrationNumber = "", address = "", services = "", currencyCode = "LKR"
            )
        )
        val json = JSONObject(bizFlowManager.createBackupJsonString())
        assertTrue(json.getString("appIdentifier") == "BizFlowERPBackup")
        assertTrue(json.getJSONObject("businessProfile").getString("businessName") == "My Business")
        val alawalaManager = BackupManager(
            context, database, PreferencesManager(context),
            appIdentifier = "AlawalaAluminiumBackup",
            defaultBusinessProfile = BusinessProfileEntity(
                businessName = "Alawala Aluminium", phone = "0776558451",
                whatsapp = "0776558451", email = "gayan75000@gmail.com",
                registrationNumber = "W/ATH/9663", currencyCode = "LKR"
            )
        )
        assertTrue(!bizFlowManager.verifyBackupJson(
            alawalaManager.createBackupJsonString()
        ).isValid)
    }

    @Test
    fun alawalaBackupKeepsItsLegacyIdentifierAndProfileDefaults() = runBlocking {
        val alawalaManager = BackupManager(
            context, database, PreferencesManager(context),
            appIdentifier = "AlawalaAluminiumBackup",
            defaultBusinessProfile = BusinessProfileEntity(
                businessName = "Alawala Aluminium", phone = "0776558451",
                whatsapp = "0776558451", email = "gayan75000@gmail.com",
                registrationNumber = "W/ATH/9663", currencyCode = "LKR"
            )
        )
        val json = JSONObject(alawalaManager.createBackupJsonString())
        assertTrue(json.getString("appIdentifier") == "AlawalaAluminiumBackup")
        assertTrue(json.getJSONObject("businessProfile").getString("businessName") == "Alawala Aluminium")

        val bizFlowManager = BackupManager(
            context, database, PreferencesManager(context),
            appIdentifier = "BizFlowERPBackup",
            defaultBusinessProfile = BusinessProfileEntity(
                businessName = "My Business", phone = "", whatsapp = "", email = "",
                registrationNumber = "", address = "", services = "", currencyCode = "LKR"
            )
        )
        assertTrue(!alawalaManager.verifyBackupJson(
            bizFlowManager.createBackupJsonString()
        ).isValid)
    }

    @Test
    fun validMultiBusinessBackupKeepsOriginalBusinessAndAllowsMatchingParents() {
        val profiles = listOf(
            BusinessProfileEntity(id = 1, businessName = "Alawala Aluminium"),
            BusinessProfileEntity(id = 2, businessName = "Northwind India", currencyCode = "INR")
        )
        val customer = CustomerEntity(id = 20, businessId = 2, name = "Northwind Customer")
        val invoice = InvoiceEntity(
            id = 30,
            businessId = 2,
            invoiceNumber = "INV-2-001",
            invoiceDateMillis = 1_800_000_000_000L,
            customerId = customer.id,
            customerName = customer.name
        )

        validate(profiles, listOf(customer), listOf(invoice))
    }

    @Test
    fun rejectsInvoiceLinkedToCustomerFromAnotherBusiness() {
        val profiles = listOf(
            BusinessProfileEntity(id = 1, businessName = "Alawala Aluminium"),
            BusinessProfileEntity(id = 2, businessName = "Northwind India", currencyCode = "INR")
        )
        val customer = CustomerEntity(id = 20, businessId = 2, name = "Northwind Customer")
        val invoice = InvoiceEntity(
            id = 30,
            businessId = 1,
            invoiceNumber = "INV-1-001",
            invoiceDateMillis = 1_800_000_000_000L,
            customerId = customer.id,
            customerName = customer.name
        )

        assertThrows(IllegalArgumentException::class.java) {
            validate(profiles, listOf(customer), listOf(invoice))
        }
    }

    @Test
    fun rejectsBackupWithoutOriginalAlawalaBusinessIdOne() {
        assertThrows(IllegalArgumentException::class.java) {
            validate(
                profiles = listOf(BusinessProfileEntity(id = 2, businessName = "Northwind India")),
                customers = emptyList(),
                invoices = emptyList()
            )
        }
    }

    private fun validate(
        profiles: List<BusinessProfileEntity>,
        customers: List<CustomerEntity>,
        invoices: List<InvoiceEntity>
    ) {
        backupManager.validateRestoreTenantIntegrity(
            profiles = profiles,
            customers = customers,
            invoices = invoices,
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
            purchaseOrders = emptyList(),
            purchaseOrderItems = emptyList(),
            goodsReceipts = emptyList(),
            goodsReceiptItems = emptyList(),
            supplierReturns = emptyList(),
            supplierReturnItems = emptyList(),
            movements = emptyList(),
            reminders = emptyList(),
            assets = emptyList()
        )
    }
}
