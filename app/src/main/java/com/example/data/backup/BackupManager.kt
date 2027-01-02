package com.example.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.example.BuildConfig
import com.example.data.local.AlawalaDatabase
import com.example.data.local.PreferencesManager
import com.example.data.local.AttendanceEntity
import com.example.data.local.BusinessProfileEntity
import com.example.data.local.AssetEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.EmployeeEntity
import com.example.data.local.FinanceTransactionEntity
import com.example.data.local.FinancialPositionItemEntity
import com.example.data.local.BankAccountEntity
import com.example.data.local.BankLedgerTransactionEntity
import com.example.data.local.BankStatementLineEntity
import com.example.data.local.BankReconciliationEntity
import com.example.data.local.SupplierEntity
import com.example.data.local.InventoryItemEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectCostEntity
import com.example.data.local.PurchaseEntity
import com.example.data.local.PurchaseItemEntity
import com.example.data.local.InventoryMovementEntity
import com.example.data.local.BusinessReminderEntity
import com.example.data.local.PurchaseOrderEntity
import com.example.data.local.PurchaseOrderItemEntity
import com.example.data.local.GoodsReceiptEntity
import com.example.data.local.GoodsReceiptItemEntity
import com.example.data.local.SupplierReturnEntity
import com.example.data.local.SupplierReturnItemEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceItemEntity
import com.example.data.local.InvoicePaymentEntity
import com.example.data.local.QuotationEntity
import com.example.data.local.QuotationItemEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BackupVerificationResult(
    val isValid: Boolean,
    val exportedAtMillis: Long = 0L,
    val businessName: String = "",
    val customerCount: Int = 0,
    val invoiceCount: Int = 0,
    val quotationCount: Int = 0,
    val employeeCount: Int = 0,
    val attendanceCount: Int = 0,
    val financeCount: Int = 0,
    val inventoryCount: Int = 0,
    val projectCount: Int = 0,
    val supplierCount: Int = 0,
    val reminderCount: Int = 0,
    val errorMessage: String? = null
)

class BackupManager(
    private val context: Context,
    private val db: AlawalaDatabase,
    private val preferences: PreferencesManager,
    private val appIdentifier: String = if (BuildConfig.BIZFLOW_EDITION) "BizFlowERPBackup" else "AlawalaAluminiumBackup",
    private val defaultBusinessProfile: BusinessProfileEntity = if (BuildConfig.BIZFLOW_EDITION) {
        BusinessProfileEntity(
            businessName = "My Business", phone = "", whatsapp = "", email = "",
            registrationNumber = "", address = "", services = "", currencyCode = "LKR"
        )
    } else BusinessProfileEntity()
) {
    companion object {
        private const val FORMAT_VERSION = 6
    }

    suspend fun createBackupJsonString(): String = withContext(Dispatchers.IO) {
        val profiles = db.businessProfileDao().getAllProfiles().ifEmpty { listOf(defaultBusinessProfile) }
        val profile = profiles.firstOrNull { it.id == 1 } ?: profiles.first()
        val customers = db.customerDao().getAllCustomers()
        val invoices = db.invoiceDao().getAllInvoices()
        val invoiceItems = db.invoiceDao().getAllInvoiceItems()
        val invoicePayments = db.invoiceDao().getAllInvoicePayments()
        val quotations = db.quotationDao().getAllQuotations()
        val quotationItems = db.quotationDao().getAllQuotationItems()
        val employees = db.employeeDao().getAllEmployees()
        val attendance = db.attendanceDao().getAllAttendance()
        val finance = db.financeDao().getAllTransactions()
        val bankDao = db.bankLedgerDao()
        val bankAccounts = bankDao.getAllAccountsForBackup()
        val bankTransactions = bankDao.getAllTransactionsForBackup()
        val bankStatementLines = bankDao.getAllStatementLinesForBackup()
        val bankReconciliations = bankDao.getAllReconciliationsForBackup()
        val ops = db.businessOperationsDao()
        val inventory = ops.getInventory()
        val suppliers = ops.getSuppliers()
        val projects = ops.getProjects()
        val projectCosts = ops.getProjectCosts()
        val purchases = ops.getPurchases()
        val purchaseItems = ops.getPurchaseItems()
        val purchaseOrders = ops.getPurchaseOrdersForBusinessAll()
        val purchaseOrderItems = ops.getPurchaseOrderItemsAll()
        val goodsReceipts = ops.getGoodsReceiptsAll()
        val goodsReceiptItems = ops.getGoodsReceiptItemsAll()
        val supplierReturns = ops.getSupplierReturnsAll()
        val supplierReturnItems = ops.getSupplierReturnItemsAll()
        val inventoryMovements = ops.getInventoryMovements()
        val reminders = ops.getReminders()
        val assets = ops.getAssets()

        val root = JSONObject().apply {
            put("appIdentifier", appIdentifier)
            put("formatVersion", FORMAT_VERSION)
            put("exportedAt", System.currentTimeMillis())
            put("activeBusinessId", preferences.preferencesFlow.first().activeBusinessId)

            put("businessProfiles", JSONArray().apply {
                profiles.forEach { b -> put(JSONObject().apply {
                    put("id", b.id); put("businessName", b.businessName); put("phone", b.phone)
                    put("whatsapp", b.whatsapp); put("email", b.email); put("registrationNumber", b.registrationNumber)
                    put("address", b.address); put("services", b.services); put("currencyCode", b.currencyCode)
                    put("bankName", b.bankName); put("accountName", b.accountName); put("accountNumber", b.accountNumber)
                    put("bankBranch", b.bankBranch); put("logoPath", b.logoPath); put("updatedAt", b.updatedAt)
                }) }
            })
            put("businessProfile", JSONObject().apply {
                put("businessName", profile.businessName)
                put("phone", profile.phone)
                put("whatsapp", profile.whatsapp)
                put("email", profile.email)
                put("registrationNumber", profile.registrationNumber)
                put("address", profile.address)
                put("services", profile.services)
                put("currencyCode", profile.currencyCode)
                put("bankName", profile.bankName)
                put("accountName", profile.accountName)
                put("accountNumber", profile.accountNumber)
                put("bankBranch", profile.bankBranch)
                put("updatedAt", profile.updatedAt)
            })

            put("customers", JSONArray().apply {
                customers.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("businessId", c.businessId)
                        put("name", c.name)
                        put("phone", c.phone)
                        put("whatsapp", c.whatsapp)
                        put("address", c.address)
                        put("notes", c.notes)
                        put("createdAt", c.createdAt)
                        put("updatedAt", c.updatedAt)
                    })
                }
            })

            put("invoices", JSONArray().apply {
                invoices.forEach { i ->
                    put(JSONObject().apply {
                        put("id", i.id)
                        put("businessId", i.businessId)
                        put("invoiceNumber", i.invoiceNumber)
                        put("invoiceDateMillis", i.invoiceDateMillis)
                        put("customerId", i.customerId ?: JSONObject.NULL)
                        put("customerName", i.customerName)
                        put("customerContact", i.customerContact)
                        put("customerAddress", i.customerAddress)
                        put("projectName", i.projectName)
                        put("projectLocation", i.projectLocation)
                        put("description", i.description)
                        put("subtotal", i.subtotal)
                        put("discount", i.discount)
                        put("advancePayment", i.advancePayment)
                        put("previousPayments", i.previousPayments)
                        put("remainingBalance", i.remainingBalance)
                        put("paymentStatus", i.paymentStatus)
                        put("notes", i.notes)
                        put("customerSignature", i.customerSignature)
                        put("businessSignature", i.businessSignature)
                        put("sourceQuotationId", i.sourceQuotationId ?: JSONObject.NULL)
                        put("createdAt", i.createdAt)
                        put("updatedAt", i.updatedAt)
                    })
                }
            })

            put("invoiceItems", JSONArray().apply {
                invoiceItems.forEach { item ->
                    put(JSONObject().apply {
                        put("id", item.id)
                        put("businessId", item.businessId)
                        put("invoiceId", item.invoiceId)
                        put("locationLabel", item.locationLabel)
                        put("description", item.description)
                        put("quantity", item.quantity)
                        put("unit", item.unit)
                        put("unitPrice", item.unitPrice)
                        put("lineTotal", item.lineTotal)
                        put("sortOrder", item.sortOrder)
                    })
                }
            })

            put("invoicePayments", JSONArray().apply {
                invoicePayments.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("businessId", p.businessId)
                        put("invoiceId", p.invoiceId)
                        put("paymentDateMillis", p.paymentDateMillis)
                        put("amount", p.amount)
                        put("paymentMethod", p.paymentMethod)
                        put("notes", p.notes)
                        put("createdAt", p.createdAt)
                    })
                }
            })

            put("quotations", JSONArray().apply {
                quotations.forEach { q ->
                    put(JSONObject().apply {
                        put("id", q.id)
                        put("businessId", q.businessId)
                        put("quotationNumber", q.quotationNumber)
                        put("quotationDateMillis", q.quotationDateMillis)
                        put("customerId", q.customerId ?: JSONObject.NULL)
                        put("customerName", q.customerName)
                        put("customerContact", q.customerContact)
                        put("customerAddress", q.customerAddress)
                        put("projectName", q.projectName)
                        put("projectLocation", q.projectLocation)
                        put("description", q.description)
                        put("subtotal", q.subtotal)
                        put("discount", q.discount)
                        put("grandTotal", q.grandTotal)
                        put("validityPeriod", q.validityPeriod)
                        put("termsAndConditions", q.termsAndConditions)
                        put("notes", q.notes)
                        put("signature", q.signature)
                        put("convertedInvoiceId", q.convertedInvoiceId ?: JSONObject.NULL)
                        put("createdAt", q.createdAt)
                        put("updatedAt", q.updatedAt)
                    })
                }
            })

            put("quotationItems", JSONArray().apply {
                quotationItems.forEach { item ->
                    put(JSONObject().apply {
                        put("id", item.id)
                        put("businessId", item.businessId)
                        put("quotationId", item.quotationId)
                        put("locationLabel", item.locationLabel)
                        put("description", item.description)
                        put("quantity", item.quantity)
                        put("unit", item.unit)
                        put("unitPrice", item.unitPrice)
                        put("lineTotal", item.lineTotal)
                        put("sortOrder", item.sortOrder)
                    })
                }
            })

            put("employees", JSONArray().apply {
                employees.forEach { e ->
                    put(JSONObject().apply {
                        put("id", e.id)
                        put("businessId", e.businessId)
                        put("name", e.name)
                        put("phone", e.phone)
                        put("address", e.address)
                        put("jobPosition", e.jobPosition)
                        put("employmentType", e.employmentType)
                        put("dailyWage", e.dailyWage)
                        put("monthlySalary", e.monthlySalary)
                        put("joiningDateMillis", e.joiningDateMillis)
                        put("isActive", e.isActive)
                        put("notes", e.notes)
                        put("createdAt", e.createdAt)
                        put("updatedAt", e.updatedAt)
                    })
                }
            })

            put("attendance", JSONArray().apply {
                attendance.forEach { a ->
                    put(JSONObject().apply {
                        put("id", a.id)
                        put("businessId", a.businessId)
                        put("employeeId", a.employeeId)
                        put("employeeNameSnapshot", a.employeeNameSnapshot)
                        put("workDateIso", a.workDateIso)
                        put("workDateMillis", a.workDateMillis)
                        put("year", a.year)
                        put("month", a.month)
                        put("dailyWage", a.dailyWage)
                        put("status", a.status)
                        put("earnedWage", a.earnedWage)
                        put("otAmount", a.otAmount)
                        put("grossEarnings", a.grossEarnings)
                        put("advanceAmount", a.advanceAmount)
                        put("paymentAmount", a.paymentAmount)
                        put("remainingBalance", a.remainingBalance)
                        put("notes", a.notes)
                        put("createdAt", a.createdAt)
                        put("updatedAt", a.updatedAt)
                    })
                }
            })

            put("financialPositionItems", JSONArray().apply {
                db.financialPositionDao().getAll().forEach { item ->
                    put(JSONObject().apply {
                        put("id", item.id)
                        put("businessId", item.businessId)
                        put("type", item.type)
                        put("name", item.name)
                        put("amount", item.amount)
                        put("asOfDateMillis", item.asOfDateMillis)
                        put("notes", item.notes)
                        put("updatedAt", item.updatedAt)
                    })
                }
            })

            put("financeTransactions", JSONArray().apply {
                finance.forEach { f ->
                    put(JSONObject().apply {
                        put("id", f.id)
                        put("businessId", f.businessId)
                        put("type", f.type)
                        put("category", f.category)
                        put("transactionDateMillis", f.transactionDateMillis)
                        put("year", f.year)
                        put("month", f.month)
                        put("amount", f.amount)
                        put("description", f.description)
                        put("paymentMethod", f.paymentMethod)
                        put("notes", f.notes)
                        put("linkedInvoiceId", f.linkedInvoiceId ?: JSONObject.NULL)
                        put("linkedInvoicePaymentId", f.linkedInvoicePaymentId ?: JSONObject.NULL)
                        put("linkedAttendanceId", f.linkedAttendanceId ?: JSONObject.NULL)
                        put("isAutoLinked", f.isAutoLinked)
                        put("createdAt", f.createdAt)
                        put("updatedAt", f.updatedAt)
                    })
                }
            })

            put("bankAccounts", JSONArray().apply { bankAccounts.forEach { a -> put(JSONObject().apply {
                put("id", a.id); put("businessId", a.businessId); put("bankName", a.bankName); put("accountName", a.accountName)
                put("maskedAccountNumber", a.maskedAccountNumber); put("branch", a.branch); put("currencyCode", a.currencyCode)
                put("openingBalance", a.openingBalance); put("openingBalanceDateMillis", a.openingBalanceDateMillis)
                put("isActive", a.isActive); put("createdAt", a.createdAt); put("updatedAt", a.updatedAt)
            }) } })
            put("bankLedgerTransactions", JSONArray().apply { bankTransactions.forEach { t -> put(JSONObject().apply {
                put("id", t.id); put("businessId", t.businessId); put("bankAccountId", t.bankAccountId)
                put("transactionDateMillis", t.transactionDateMillis); put("direction", t.direction); put("amount", t.amount)
                put("reference", t.reference); put("description", t.description); put("sourceType", t.sourceType)
                put("sourceId", t.sourceId ?: JSONObject.NULL); put("createdAt", t.createdAt)
            }) } })
            put("bankStatementLines", JSONArray().apply { bankStatementLines.forEach { l -> put(JSONObject().apply {
                put("id", l.id); put("businessId", l.businessId); put("bankAccountId", l.bankAccountId)
                put("transactionDateMillis", l.transactionDateMillis); put("description", l.description); put("reference", l.reference)
                put("debit", l.debit); put("credit", l.credit); put("externalLineKey", l.externalLineKey)
                put("matchedBankTransactionId", l.matchedBankTransactionId ?: JSONObject.NULL); put("createdAt", l.createdAt)
            }) } })
            put("bankReconciliations", JSONArray().apply { bankReconciliations.forEach { r -> put(JSONObject().apply {
                put("id", r.id); put("businessId", r.businessId); put("bankAccountId", r.bankAccountId)
                put("statementEndMillis", r.statementEndMillis); put("statementClosingBalance", r.statementClosingBalance)
                put("bookBalance", r.bookBalance); put("difference", r.difference); put("status", r.status)
                put("completedAtMillis", r.completedAtMillis ?: JSONObject.NULL); put("createdAtMillis", r.createdAtMillis)
            }) } })

            put("suppliers", JSONArray().apply {
                suppliers.forEach { x -> put(JSONObject().apply {
                    put("id", x.id); put("businessId", x.businessId); put("name", x.name); put("phone", x.phone); put("whatsapp", x.whatsapp)
                    put("address", x.address); put("email", x.email); put("notes", x.notes)
                    put("createdAt", x.createdAt); put("updatedAt", x.updatedAt)
                }) }
            })
            put("inventoryItems", JSONArray().apply {
                inventory.forEach { x -> put(JSONObject().apply {
                    put("id", x.id); put("businessId", x.businessId); put("sku", x.sku); put("barcode", x.barcode); put("name", x.name); put("category", x.category)
                    put("unit", x.unit); put("quantityOnHand", x.quantityOnHand); put("reorderLevel", x.reorderLevel)
                    put("averageCost", x.averageCost); put("salePrice", x.salePrice); put("notes", x.notes)
                    put("createdAt", x.createdAt); put("updatedAt", x.updatedAt)
                }) }
            })
            put("projects", JSONArray().apply {
                projects.forEach { x -> put(JSONObject().apply {
                    put("id", x.id); put("businessId", x.businessId); put("projectCode", x.projectCode); put("name", x.name)
                    put("customerId", x.customerId ?: JSONObject.NULL); put("customerName", x.customerName)
                    put("location", x.location); put("startDateMillis", x.startDateMillis)
                    put("dueDateMillis", x.dueDateMillis ?: JSONObject.NULL)
                    put("completedDateMillis", x.completedDateMillis ?: JSONObject.NULL)
                    put("status", x.status); put("quotedAmount", x.quotedAmount); put("notes", x.notes)
                    put("createdAt", x.createdAt); put("updatedAt", x.updatedAt)
                }) }
            })
            put("projectCosts", JSONArray().apply {
                projectCosts.forEach { x -> put(JSONObject().apply {
                    put("id", x.id); put("businessId", x.businessId); put("projectId", x.projectId); put("category", x.category)
                    put("description", x.description); put("amount", x.amount); put("quantity", x.quantity)
                    put("unit", x.unit); put("costDateMillis", x.costDateMillis)
                    put("inventoryItemId", x.inventoryItemId ?: JSONObject.NULL); put("notes", x.notes); put("createdAt", x.createdAt)
                }) }
            })
            put("purchases", JSONArray().apply {
                purchases.forEach { x -> put(JSONObject().apply {
                    put("id", x.id); put("businessId", x.businessId); put("supplierId", x.supplierId ?: JSONObject.NULL); put("supplierName", x.supplierName)
                    put("referenceNumber", x.referenceNumber); put("purchaseDateMillis", x.purchaseDateMillis)
                    put("subtotal", x.subtotal); put("discount", x.discount); put("totalAmount", x.totalAmount)
                    put("paidAmount", x.paidAmount); put("paymentStatus", x.paymentStatus); put("notes", x.notes); put("createdAt", x.createdAt)
                }) }
            })
            put("purchaseItems", JSONArray().apply {
                purchaseItems.forEach { x -> put(JSONObject().apply {
                    put("id", x.id); put("businessId", x.businessId); put("purchaseId", x.purchaseId); put("inventoryItemId", x.inventoryItemId ?: JSONObject.NULL)
                    put("description", x.description); put("quantity", x.quantity); put("unitCost", x.unitCost); put("lineTotal", x.lineTotal)
                }) }
            })
            put("purchaseOrders", JSONArray().apply {
                purchaseOrders.forEach { x -> put(JSONObject().apply {
                    put("id", x.id); put("businessId", x.businessId); put("orderNumber", x.orderNumber)
                    put("supplierId", x.supplierId ?: JSONObject.NULL); put("supplierName", x.supplierName); put("supplierPhone", x.supplierPhone)
                    put("orderDateMillis", x.orderDateMillis); put("expectedDateMillis", x.expectedDateMillis ?: JSONObject.NULL)
                    put("status", x.status); put("currencyCode", x.currencyCode); put("subtotal", x.subtotal)
                    put("discount", x.discount); put("tax", x.tax); put("totalAmount", x.totalAmount); put("notes", x.notes)
                    put("approvedAtMillis", x.approvedAtMillis ?: JSONObject.NULL); put("sentAtMillis", x.sentAtMillis ?: JSONObject.NULL)
                    put("createdAtMillis", x.createdAtMillis); put("updatedAtMillis", x.updatedAtMillis)
                }) }
            })
            put("purchaseOrderItems", JSONArray().apply {
                purchaseOrderItems.forEach { x -> put(JSONObject().apply {
                    put("id", x.id); put("businessId", x.businessId); put("purchaseOrderId", x.purchaseOrderId)
                    put("inventoryItemId", x.inventoryItemId ?: JSONObject.NULL); put("description", x.description)
                    put("unit", x.unit); put("quantity", x.quantity); put("unitCost", x.unitCost); put("lineTotal", x.lineTotal)
                }) }
            })
            put("goodsReceipts", JSONArray().apply {
                goodsReceipts.forEach { x -> put(JSONObject().apply {
                    put("id", x.id); put("businessId", x.businessId); put("receiptNumber", x.receiptNumber)
                    put("purchaseOrderId", x.purchaseOrderId); put("supplierId", x.supplierId ?: JSONObject.NULL)
                    put("receivedAtMillis", x.receivedAtMillis); put("status", x.status); put("notes", x.notes)
                    put("createdAtMillis", x.createdAtMillis); put("postedAtMillis", x.postedAtMillis ?: JSONObject.NULL)
                }) }
            })
            put("goodsReceiptItems", JSONArray().apply {
                goodsReceiptItems.forEach { x -> put(JSONObject().apply {
                    put("id", x.id); put("businessId", x.businessId); put("goodsReceiptId", x.goodsReceiptId)
                    put("purchaseOrderItemId", x.purchaseOrderItemId); put("inventoryItemId", x.inventoryItemId ?: JSONObject.NULL)
                    put("acceptedQuantity", x.acceptedQuantity); put("rejectedQuantity", x.rejectedQuantity)
                    put("unitCost", x.unitCost); put("rejectionReason", x.rejectionReason)
                }) }
            })
            put("supplierReturns", JSONArray().apply {
                supplierReturns.forEach { x -> put(JSONObject().apply {
                    put("id", x.id); put("businessId", x.businessId); put("returnNumber", x.returnNumber)
                    put("supplierId", x.supplierId ?: JSONObject.NULL); put("supplierName", x.supplierName)
                    put("purchaseOrderId", x.purchaseOrderId ?: JSONObject.NULL); put("goodsReceiptId", x.goodsReceiptId ?: JSONObject.NULL)
                    put("returnDateMillis", x.returnDateMillis); put("status", x.status); put("totalAmount", x.totalAmount)
                    put("reason", x.reason); put("notes", x.notes); put("createdAtMillis", x.createdAtMillis)
                    put("postedAtMillis", x.postedAtMillis ?: JSONObject.NULL)
                }) }
            })
            put("supplierReturnItems", JSONArray().apply {
                supplierReturnItems.forEach { x -> put(JSONObject().apply {
                    put("id", x.id); put("businessId", x.businessId); put("supplierReturnId", x.supplierReturnId)
                    put("inventoryItemId", x.inventoryItemId ?: JSONObject.NULL); put("description", x.description)
                    put("unit", x.unit); put("quantity", x.quantity); put("unitCost", x.unitCost); put("lineTotal", x.lineTotal)
                }) }
            })
            put("inventoryMovements", JSONArray().apply {
                inventoryMovements.forEach { x -> put(JSONObject().apply {
                    put("id", x.id); put("businessId", x.businessId); put("inventoryItemId", x.inventoryItemId); put("movementType", x.movementType)
                    put("quantityChange", x.quantityChange); put("unitCost", x.unitCost); put("movementDateMillis", x.movementDateMillis)
                    put("projectId", x.projectId ?: JSONObject.NULL); put("purchaseId", x.purchaseId ?: JSONObject.NULL); put("notes", x.notes)
                }) }
            })
            put("businessReminders", JSONArray().apply {
                reminders.forEach { x -> put(JSONObject().apply {
                    put("id", x.id); put("businessId", x.businessId); put("title", x.title); put("description", x.description); put("reminderType", x.reminderType)
                    put("dueAtMillis", x.dueAtMillis); put("relatedProjectId", x.relatedProjectId ?: JSONObject.NULL)
                    put("relatedCustomerId", x.relatedCustomerId ?: JSONObject.NULL); put("isCompleted", x.isCompleted)
                    put("createdAt", x.createdAt); put("updatedAt", x.updatedAt)
                }) }
            })
            put("businessAssets", JSONArray().apply {
                assets.forEach { x -> put(JSONObject().apply {
                    put("id", x.id); put("businessId", x.businessId); put("assetCode", x.assetCode)
                    put("name", x.name); put("category", x.category); put("location", x.location)
                    put("quantity", x.quantity); put("condition", x.condition)
                    put("acquisitionDateMillis", x.acquisitionDateMillis)
                    put("purchasePrice", x.purchasePrice); put("currentValue", x.currentValue)
                    put("notes", x.notes); put("createdAt", x.createdAt); put("updatedAt", x.updatedAt)
                }) }
            })
        }
        root.toString(2)
    }

    suspend fun exportBackupToCacheFile(): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "backups").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val prefix = if (BuildConfig.BIZFLOW_EDITION) "BizFlow_ERP_Backup" else "Alawala_Aluminium_Backup"
        val file = File(dir, "${prefix}_$stamp.json")
        file.writeText(createBackupJsonString(), Charsets.UTF_8)
        file
    }

    suspend fun exportBackupToUri(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val json = createBackupJsonString()
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
            } ?: error("Unable to write to selected location")
        }
    }

    suspend fun readAndVerifyBackup(uri: Uri): Pair<String?, BackupVerificationResult> =
        withContext(Dispatchers.IO) {
            try {
                val content = context.contentResolver.openInputStream(uri)?.use {
                    it.bufferedReader(Charsets.UTF_8).readText()
                } ?: return@withContext null to BackupVerificationResult(
                    isValid = false,
                    errorMessage = "Could not open backup file."
                )
                content to verifyBackupJson(content)
            } catch (e: Exception) {
                null to BackupVerificationResult(
                    isValid = false,
                    errorMessage = "Failed to read backup file: ${e.message}"
                )
            }
        }

    fun verifyBackupJson(jsonString: String): BackupVerificationResult {
        return try {
            val root = JSONObject(jsonString)
            if (root.optString("appIdentifier") != appIdentifier) {
                return BackupVerificationResult(
                    isValid = false,
                    errorMessage = "Invalid backup format: this file does not belong to this app edition."
                )
            }
            val version = root.optInt("formatVersion", -1)
            if (version < 1 || version > FORMAT_VERSION) {
                return BackupVerificationResult(
                    isValid = false,
                    errorMessage = "Unsupported backup version ($version)."
                )
            }
            val profileObj = root.getJSONObject("businessProfile")
            BackupVerificationResult(
                isValid = true,
                exportedAtMillis = root.optLong("exportedAt", 0L),
                businessName = profileObj.optString("businessName", defaultBusinessProfile.businessName),
                customerCount = root.getJSONArray("customers").length(),
                invoiceCount = root.getJSONArray("invoices").length(),
                quotationCount = root.getJSONArray("quotations").length(),
                employeeCount = root.getJSONArray("employees").length(),
                attendanceCount = root.getJSONArray("attendance").length(),
                financeCount = root.getJSONArray("financeTransactions").length(),
                inventoryCount = root.optJSONArray("inventoryItems")?.length() ?: 0,
                projectCount = root.optJSONArray("projects")?.length() ?: 0,
                supplierCount = root.optJSONArray("suppliers")?.length() ?: 0,
                reminderCount = root.optJSONArray("businessReminders")?.length() ?: 0
            )
        } catch (e: Exception) {
            BackupVerificationResult(
                isValid = false,
                errorMessage = "Backup file is corrupted or incomplete."
            )
        }
    }

    suspend fun restoreFromBackupJson(jsonString: String): Result<BackupVerificationResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val verification = verifyBackupJson(jsonString)
                require(verification.isValid) { verification.errorMessage ?: "Invalid backup" }

                val root = JSONObject(jsonString)
                val existingLogo = db.businessProfileDao().getProfile()?.logoPath
                val p = root.getJSONObject("businessProfile")
                val profile = BusinessProfileEntity(
                    id = 1,
                    businessName = p.optString("businessName", defaultBusinessProfile.businessName),
                    phone = p.optString("phone", defaultBusinessProfile.phone),
                    whatsapp = p.optString("whatsapp", defaultBusinessProfile.whatsapp),
                    email = p.optString("email", defaultBusinessProfile.email),
                    registrationNumber = p.optString("registrationNumber", defaultBusinessProfile.registrationNumber),
                    address = p.optString("address", ""),
                    services = p.optString("services", ""),
                    currencyCode = p.optString("currencyCode", "LKR"),
                    bankName = p.optString("bankName", ""),
                    accountName = p.optString("accountName", ""),
                    accountNumber = p.optString("accountNumber", ""),
                    bankBranch = p.optString("bankBranch", ""),
                    logoPath = existingLogo,
                    updatedAt = p.optLong("updatedAt", System.currentTimeMillis())
                )
                val profiles = if (root.has("businessProfiles")) {
                    parseArray(root.getJSONArray("businessProfiles")) { b ->
                        val businessId = b.optInt("id", 1)
                        BusinessProfileEntity(
                            id = businessId,
                            businessName = b.optString("businessName", "Business"),
                            phone = b.optString("phone"), whatsapp = b.optString("whatsapp"),
                            email = b.optString("email"), registrationNumber = b.optString("registrationNumber"),
                            address = b.optString("address"), services = b.optString("services"),
                            currencyCode = b.optString("currencyCode", "LKR"),
                            bankName = b.optString("bankName"), accountName = b.optString("accountName"),
                            accountNumber = b.optString("accountNumber"), bankBranch = b.optString("bankBranch"),
                            logoPath = if (businessId == 1) existingLogo else null,
                            updatedAt = b.optLong("updatedAt", System.currentTimeMillis())
                        )
                    }
                } else listOf(profile)

                val customers = parseArray(root.getJSONArray("customers")) { o ->
                    CustomerEntity(
                        id = o.getLong("id"),
                        businessId = o.optInt("businessId", 1),
                        name = o.getString("name"),
                        phone = o.optString("phone"),
                        whatsapp = o.optString("whatsapp"),
                        address = o.optString("address"),
                        notes = o.optString("notes"),
                        createdAt = o.optLong("createdAt"),
                        updatedAt = o.optLong("updatedAt")
                    )
                }

                val invoices = parseArray(root.getJSONArray("invoices")) { o ->
                    InvoiceEntity(
                        id = o.getLong("id"),
                        businessId = o.optInt("businessId", 1),
                        invoiceNumber = o.getString("invoiceNumber"),
                        invoiceDateMillis = o.getLong("invoiceDateMillis"),
                        customerId = if (o.isNull("customerId")) null else o.getLong("customerId"),
                        customerName = o.getString("customerName"),
                        customerContact = o.optString("customerContact"),
                        customerAddress = o.optString("customerAddress"),
                        projectName = o.optString("projectName"),
                        projectLocation = o.optString("projectLocation"),
                        description = o.optString("description"),
                        subtotal = o.optDouble("subtotal", 0.0),
                        discount = o.optDouble("discount", 0.0),
                        advancePayment = o.optDouble("advancePayment", 0.0),
                        previousPayments = o.optDouble("previousPayments", 0.0),
                        remainingBalance = o.optDouble("remainingBalance", 0.0),
                        paymentStatus = o.optString("paymentStatus"),
                        notes = o.optString("notes"),
                        customerSignature = o.optString("customerSignature"),
                        businessSignature = o.optString("businessSignature"),
                        sourceQuotationId = if (o.isNull("sourceQuotationId")) null else o.getLong("sourceQuotationId"),
                        createdAt = o.optLong("createdAt"),
                        updatedAt = o.optLong("updatedAt")
                    )
                }

                val invoiceItems = parseArray(root.getJSONArray("invoiceItems")) { o ->
                    InvoiceItemEntity(
                        id = o.getLong("id"),
                        businessId = o.optInt("businessId", 1),
                        invoiceId = o.getLong("invoiceId"),
                        locationLabel = o.optString("locationLabel"),
                        description = o.getString("description"),
                        quantity = o.optDouble("quantity", 1.0),
                        unit = o.optString("unit", ""),
                        unitPrice = o.optDouble("unitPrice", 0.0),
                        lineTotal = o.optDouble("lineTotal", 0.0),
                        sortOrder = o.optInt("sortOrder", 0)
                    )
                }

                val invoicePayments = parseArray(root.getJSONArray("invoicePayments")) { o ->
                    InvoicePaymentEntity(
                        id = o.getLong("id"),
                        businessId = o.optInt("businessId", 1),
                        invoiceId = o.getLong("invoiceId"),
                        paymentDateMillis = o.getLong("paymentDateMillis"),
                        amount = o.optDouble("amount", 0.0),
                        paymentMethod = o.optString("paymentMethod", "Cash"),
                        notes = o.optString("notes"),
                        createdAt = o.optLong("createdAt")
                    )
                }

                val quotations = parseArray(root.getJSONArray("quotations")) { o ->
                    QuotationEntity(
                        id = o.getLong("id"),
                        businessId = o.optInt("businessId", 1),
                        quotationNumber = o.getString("quotationNumber"),
                        quotationDateMillis = o.getLong("quotationDateMillis"),
                        customerId = if (o.isNull("customerId")) null else o.getLong("customerId"),
                        customerName = o.getString("customerName"),
                        customerContact = o.optString("customerContact"),
                        customerAddress = o.optString("customerAddress"),
                        projectName = o.optString("projectName"),
                        projectLocation = o.optString("projectLocation"),
                        description = o.optString("description"),
                        subtotal = o.optDouble("subtotal", 0.0),
                        discount = o.optDouble("discount", 0.0),
                        grandTotal = o.optDouble("grandTotal", 0.0),
                        validityPeriod = o.optString("validityPeriod"),
                        termsAndConditions = o.optString("termsAndConditions"),
                        notes = o.optString("notes"),
                        signature = o.optString("signature"),
                        convertedInvoiceId = if (o.isNull("convertedInvoiceId")) null else o.getLong("convertedInvoiceId"),
                        createdAt = o.optLong("createdAt"),
                        updatedAt = o.optLong("updatedAt")
                    )
                }

                val quotationItems = parseArray(root.getJSONArray("quotationItems")) { o ->
                    QuotationItemEntity(
                        id = o.getLong("id"),
                        businessId = o.optInt("businessId", 1),
                        quotationId = o.getLong("quotationId"),
                        locationLabel = o.optString("locationLabel"),
                        description = o.getString("description"),
                        quantity = o.optDouble("quantity", 1.0),
                        unit = o.optString("unit", ""),
                        unitPrice = o.optDouble("unitPrice", 0.0),
                        lineTotal = o.optDouble("lineTotal", 0.0),
                        sortOrder = o.optInt("sortOrder", 0)
                    )
                }

                val employees = parseArray(root.getJSONArray("employees")) { o ->
                    EmployeeEntity(
                        id = o.getLong("id"),
                        businessId = o.optInt("businessId", 1),
                        name = o.getString("name"),
                        phone = o.optString("phone"),
                        address = o.optString("address"),
                        jobPosition = o.optString("jobPosition"),
                        employmentType = o.optString("employmentType"),
                        dailyWage = o.optDouble("dailyWage", 0.0),
                        monthlySalary = o.optDouble("monthlySalary", 0.0),
                        joiningDateMillis = o.optLong("joiningDateMillis"),
                        isActive = o.optBoolean("isActive", true),
                        notes = o.optString("notes"),
                        createdAt = o.optLong("createdAt"),
                        updatedAt = o.optLong("updatedAt")
                    )
                }

                val attendance = parseArray(root.getJSONArray("attendance")) { o ->
                    AttendanceEntity(
                        id = o.getLong("id"),
                        businessId = o.optInt("businessId", 1),
                        employeeId = o.getLong("employeeId"),
                        employeeNameSnapshot = o.getString("employeeNameSnapshot"),
                        workDateIso = o.getString("workDateIso"),
                        workDateMillis = o.getLong("workDateMillis"),
                        year = o.getInt("year"),
                        month = o.getInt("month"),
                        dailyWage = o.optDouble("dailyWage", 0.0),
                        status = o.optString("status"),
                        earnedWage = o.optDouble("earnedWage", 0.0),
                        otAmount = o.optDouble("otAmount", 0.0),
                        grossEarnings = o.optDouble("grossEarnings", 0.0),
                        advanceAmount = o.optDouble("advanceAmount", 0.0),
                        paymentAmount = o.optDouble("paymentAmount", 0.0),
                        remainingBalance = o.optDouble("remainingBalance", 0.0),
                        notes = o.optString("notes"),
                        createdAt = o.optLong("createdAt"),
                        updatedAt = o.optLong("updatedAt")
                    )
                }

                val financialPositionItems = parseArray(root.optJSONArray("financialPositionItems") ?: JSONArray()) { o ->
                    FinancialPositionItemEntity(
                        id = o.optLong("id", 0L),
                        businessId = o.optInt("businessId", 1),
                        type = o.getString("type"),
                        name = o.getString("name"),
                        amount = o.optDouble("amount", 0.0),
                        asOfDateMillis = o.optLong("asOfDateMillis", System.currentTimeMillis()),
                        notes = o.optString("notes"),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                }

                val finance = parseArray(root.getJSONArray("financeTransactions")) { o ->
                    FinanceTransactionEntity(
                        id = o.getLong("id"),
                        businessId = o.optInt("businessId", 1),
                        type = o.getString("type"),
                        category = o.getString("category"),
                        transactionDateMillis = o.getLong("transactionDateMillis"),
                        year = o.getInt("year"),
                        month = o.getInt("month"),
                        amount = o.optDouble("amount", 0.0),
                        description = o.getString("description"),
                        paymentMethod = o.optString("paymentMethod", "Cash"),
                        notes = o.optString("notes"),
                        linkedInvoiceId = if (o.isNull("linkedInvoiceId")) null else o.getLong("linkedInvoiceId"),
                        linkedInvoicePaymentId = if (o.isNull("linkedInvoicePaymentId")) null else o.getLong("linkedInvoicePaymentId"),
                        linkedAttendanceId = if (o.isNull("linkedAttendanceId")) null else o.getLong("linkedAttendanceId"),
                        isAutoLinked = o.optBoolean("isAutoLinked", false),
                        createdAt = o.optLong("createdAt"),
                        updatedAt = o.optLong("updatedAt")
                    )
                }

                val bankAccounts = parseArray(root.optJSONArray("bankAccounts") ?: JSONArray()) { o ->
                    BankAccountEntity(id=o.optLong("id"), businessId=o.optInt("businessId", 1), bankName=o.optString("bankName"),
                        accountName=o.optString("accountName"), maskedAccountNumber=o.optString("maskedAccountNumber"), branch=o.optString("branch"),
                        currencyCode=o.optString("currencyCode", "LKR"), openingBalance=o.optDouble("openingBalance", 0.0),
                        openingBalanceDateMillis=o.optLong("openingBalanceDateMillis"), isActive=o.optBoolean("isActive", true),
                        createdAt=o.optLong("createdAt"), updatedAt=o.optLong("updatedAt"))
                }
                val bankTransactions = parseArray(root.optJSONArray("bankLedgerTransactions") ?: JSONArray()) { o ->
                    BankLedgerTransactionEntity(id=o.optLong("id"), businessId=o.optInt("businessId", 1), bankAccountId=o.optLong("bankAccountId"),
                        transactionDateMillis=o.optLong("transactionDateMillis"), direction=o.optString("direction"), amount=o.optDouble("amount", 0.0),
                        reference=o.optString("reference"), description=o.optString("description"), sourceType=o.optString("sourceType", "MANUAL"),
                        sourceId=if(o.isNull("sourceId")) null else o.optLong("sourceId"), createdAt=o.optLong("createdAt"))
                }
                val bankStatementLines = parseArray(root.optJSONArray("bankStatementLines") ?: JSONArray()) { o ->
                    BankStatementLineEntity(id=o.optLong("id"), businessId=o.optInt("businessId", 1), bankAccountId=o.optLong("bankAccountId"),
                        transactionDateMillis=o.optLong("transactionDateMillis"), description=o.optString("description"), reference=o.optString("reference"),
                        debit=o.optDouble("debit", 0.0), credit=o.optDouble("credit", 0.0), externalLineKey=o.optString("externalLineKey"),
                        matchedBankTransactionId=if(o.isNull("matchedBankTransactionId")) null else o.optLong("matchedBankTransactionId"),
                        createdAt=o.optLong("createdAt"))
                }
                val bankReconciliations = parseArray(root.optJSONArray("bankReconciliations") ?: JSONArray()) { o ->
                    BankReconciliationEntity(id=o.optLong("id"), businessId=o.optInt("businessId", 1), bankAccountId=o.optLong("bankAccountId"),
                        statementEndMillis=o.optLong("statementEndMillis"), statementClosingBalance=o.optDouble("statementClosingBalance", 0.0),
                        bookBalance=o.optDouble("bookBalance", 0.0), difference=o.optDouble("difference", 0.0), status=o.optString("status", "OPEN"),
                        completedAtMillis=if(o.isNull("completedAtMillis")) null else o.optLong("completedAtMillis"),
                        createdAtMillis=o.optLong("createdAtMillis"))
                }


                val hasOperationsData = root.has("inventoryItems") || root.has("projects") || root.has("suppliers") || root.has("purchases") || root.has("businessReminders") || root.has("businessAssets") || root.has("purchaseOrders") || root.has("goodsReceipts") || root.has("supplierReturns")
                val suppliers = parseArray(root.optJSONArray("suppliers") ?: JSONArray()) { o ->
                    SupplierEntity(id=o.optLong("id"), businessId=o.optInt("businessId", 1), name=o.optString("name"), phone=o.optString("phone"), whatsapp=o.optString("whatsapp"), address=o.optString("address"), email=o.optString("email"), notes=o.optString("notes"), createdAt=o.optLong("createdAt"), updatedAt=o.optLong("updatedAt"))
                }
                val inventory = parseArray(root.optJSONArray("inventoryItems") ?: JSONArray()) { o ->
                    InventoryItemEntity(id=o.optLong("id"), businessId=o.optInt("businessId", 1), sku=o.optString("sku"), barcode=o.optString("barcode"), name=o.optString("name"), category=o.optString("category", "General"), unit=o.optString("unit", "pcs"), quantityOnHand=o.optDouble("quantityOnHand", 0.0), reorderLevel=o.optDouble("reorderLevel", 0.0), averageCost=o.optDouble("averageCost", 0.0), salePrice=o.optDouble("salePrice", 0.0), notes=o.optString("notes"), createdAt=o.optLong("createdAt"), updatedAt=o.optLong("updatedAt"))
                }
                val projects = parseArray(root.optJSONArray("projects") ?: JSONArray()) { o ->
                    ProjectEntity(id=o.optLong("id"), businessId=o.optInt("businessId", 1), projectCode=o.optString("projectCode"), name=o.optString("name"), customerId=if(o.isNull("customerId")) null else o.optLong("customerId"), customerName=o.optString("customerName"), location=o.optString("location"), startDateMillis=o.optLong("startDateMillis"), dueDateMillis=if(o.isNull("dueDateMillis")) null else o.optLong("dueDateMillis"), completedDateMillis=if(o.isNull("completedDateMillis")) null else o.optLong("completedDateMillis"), status=o.optString("status", "PENDING"), quotedAmount=o.optDouble("quotedAmount", 0.0), notes=o.optString("notes"), createdAt=o.optLong("createdAt"), updatedAt=o.optLong("updatedAt"))
                }
                val projectCosts = parseArray(root.optJSONArray("projectCosts") ?: JSONArray()) { o ->
                    ProjectCostEntity(id=o.optLong("id"), businessId=o.optInt("businessId", 1), projectId=o.optLong("projectId"), category=o.optString("category", "Other"), description=o.optString("description"), amount=o.optDouble("amount", 0.0), quantity=o.optDouble("quantity", 1.0), unit=o.optString("unit"), costDateMillis=o.optLong("costDateMillis"), inventoryItemId=if(o.isNull("inventoryItemId")) null else o.optLong("inventoryItemId"), notes=o.optString("notes"), createdAt=o.optLong("createdAt"))
                }
                val purchases = parseArray(root.optJSONArray("purchases") ?: JSONArray()) { o ->
                    PurchaseEntity(id=o.optLong("id"), businessId=o.optInt("businessId", 1), supplierId=if(o.isNull("supplierId")) null else o.optLong("supplierId"), supplierName=o.optString("supplierName"), referenceNumber=o.optString("referenceNumber"), purchaseDateMillis=o.optLong("purchaseDateMillis"), subtotal=o.optDouble("subtotal", 0.0), discount=o.optDouble("discount", 0.0), totalAmount=o.optDouble("totalAmount", 0.0), paidAmount=o.optDouble("paidAmount", 0.0), paymentStatus=o.optString("paymentStatus", "UNPAID"), notes=o.optString("notes"), createdAt=o.optLong("createdAt"))
                }
                val purchaseItems = parseArray(root.optJSONArray("purchaseItems") ?: JSONArray()) { o ->
                    PurchaseItemEntity(id=o.optLong("id"), businessId=o.optInt("businessId", 1), purchaseId=o.optLong("purchaseId"), inventoryItemId=if(o.isNull("inventoryItemId")) null else o.optLong("inventoryItemId"), description=o.optString("description"), quantity=o.optDouble("quantity", 1.0), unitCost=o.optDouble("unitCost", 0.0), lineTotal=o.optDouble("lineTotal", 0.0))
                }
                val purchaseOrders = parseArray(root.optJSONArray("purchaseOrders") ?: JSONArray()) { o ->
                    PurchaseOrderEntity(
                        id=o.optLong("id"), businessId=o.optInt("businessId", 1), orderNumber=o.optString("orderNumber"),
                        supplierId=if(o.isNull("supplierId")) null else o.optLong("supplierId"), supplierName=o.optString("supplierName"),
                        supplierPhone=o.optString("supplierPhone"), orderDateMillis=o.optLong("orderDateMillis"),
                        expectedDateMillis=if(o.isNull("expectedDateMillis")) null else o.optLong("expectedDateMillis"),
                        status=o.optString("status", "DRAFT"), currencyCode=o.optString("currencyCode", "LKR"),
                        subtotal=o.optDouble("subtotal", 0.0), discount=o.optDouble("discount", 0.0), tax=o.optDouble("tax", 0.0),
                        totalAmount=o.optDouble("totalAmount", 0.0), notes=o.optString("notes"),
                        approvedAtMillis=if(o.isNull("approvedAtMillis")) null else o.optLong("approvedAtMillis"),
                        sentAtMillis=if(o.isNull("sentAtMillis")) null else o.optLong("sentAtMillis"),
                        createdAtMillis=o.optLong("createdAtMillis"), updatedAtMillis=o.optLong("updatedAtMillis")
                    )
                }
                val purchaseOrderItems = parseArray(root.optJSONArray("purchaseOrderItems") ?: JSONArray()) { o ->
                    PurchaseOrderItemEntity(
                        id=o.optLong("id"), businessId=o.optInt("businessId", 1), purchaseOrderId=o.optLong("purchaseOrderId"),
                        inventoryItemId=if(o.isNull("inventoryItemId")) null else o.optLong("inventoryItemId"),
                        description=o.optString("description"), unit=o.optString("unit"),
                        quantity=o.optDouble("quantity", 0.0), unitCost=o.optDouble("unitCost", 0.0), lineTotal=o.optDouble("lineTotal", 0.0)
                    )
                }
                val goodsReceipts = parseArray(root.optJSONArray("goodsReceipts") ?: JSONArray()) { o ->
                    GoodsReceiptEntity(
                        id=o.optLong("id"), businessId=o.optInt("businessId", 1), receiptNumber=o.optString("receiptNumber"),
                        purchaseOrderId=o.optLong("purchaseOrderId"), supplierId=if(o.isNull("supplierId")) null else o.optLong("supplierId"),
                        receivedAtMillis=o.optLong("receivedAtMillis"), status=o.optString("status", "DRAFT"), notes=o.optString("notes"),
                        createdAtMillis=o.optLong("createdAtMillis"), postedAtMillis=if(o.isNull("postedAtMillis")) null else o.optLong("postedAtMillis")
                    )
                }
                val goodsReceiptItems = parseArray(root.optJSONArray("goodsReceiptItems") ?: JSONArray()) { o ->
                    GoodsReceiptItemEntity(
                        id=o.optLong("id"), businessId=o.optInt("businessId", 1), goodsReceiptId=o.optLong("goodsReceiptId"),
                        purchaseOrderItemId=o.optLong("purchaseOrderItemId"), inventoryItemId=if(o.isNull("inventoryItemId")) null else o.optLong("inventoryItemId"),
                        acceptedQuantity=o.optDouble("acceptedQuantity", 0.0), rejectedQuantity=o.optDouble("rejectedQuantity", 0.0),
                        unitCost=o.optDouble("unitCost", 0.0), rejectionReason=o.optString("rejectionReason")
                    )
                }
                val supplierReturns = parseArray(root.optJSONArray("supplierReturns") ?: JSONArray()) { o ->
                    SupplierReturnEntity(
                        id=o.optLong("id"), businessId=o.optInt("businessId", 1), returnNumber=o.optString("returnNumber"),
                        supplierId=if(o.isNull("supplierId")) null else o.optLong("supplierId"), supplierName=o.optString("supplierName"),
                        purchaseOrderId=if(o.isNull("purchaseOrderId")) null else o.optLong("purchaseOrderId"),
                        goodsReceiptId=if(o.isNull("goodsReceiptId")) null else o.optLong("goodsReceiptId"),
                        returnDateMillis=o.optLong("returnDateMillis"), status=o.optString("status", "DRAFT"),
                        totalAmount=o.optDouble("totalAmount", 0.0), reason=o.optString("reason"), notes=o.optString("notes"),
                        createdAtMillis=o.optLong("createdAtMillis"), postedAtMillis=if(o.isNull("postedAtMillis")) null else o.optLong("postedAtMillis")
                    )
                }
                val supplierReturnItems = parseArray(root.optJSONArray("supplierReturnItems") ?: JSONArray()) { o ->
                    SupplierReturnItemEntity(
                        id=o.optLong("id"), businessId=o.optInt("businessId", 1), supplierReturnId=o.optLong("supplierReturnId"),
                        inventoryItemId=if(o.isNull("inventoryItemId")) null else o.optLong("inventoryItemId"),
                        description=o.optString("description"), unit=o.optString("unit"),
                        quantity=o.optDouble("quantity", 0.0), unitCost=o.optDouble("unitCost", 0.0), lineTotal=o.optDouble("lineTotal", 0.0)
                    )
                }
                val movements = parseArray(root.optJSONArray("inventoryMovements") ?: JSONArray()) { o ->
                    InventoryMovementEntity(id=o.optLong("id"), businessId=o.optInt("businessId", 1), inventoryItemId=o.optLong("inventoryItemId"), movementType=o.optString("movementType"), quantityChange=o.optDouble("quantityChange", 0.0), unitCost=o.optDouble("unitCost", 0.0), movementDateMillis=o.optLong("movementDateMillis"), projectId=if(o.isNull("projectId")) null else o.optLong("projectId"), purchaseId=if(o.isNull("purchaseId")) null else o.optLong("purchaseId"), notes=o.optString("notes"))
                }
                val reminders = parseArray(root.optJSONArray("businessReminders") ?: JSONArray()) { o ->
                    BusinessReminderEntity(id=o.optLong("id"), businessId=o.optInt("businessId", 1), title=o.optString("title"), description=o.optString("description"), reminderType=o.optString("reminderType", "GENERAL"), dueAtMillis=o.optLong("dueAtMillis"), relatedProjectId=if(o.isNull("relatedProjectId")) null else o.optLong("relatedProjectId"), relatedCustomerId=if(o.isNull("relatedCustomerId")) null else o.optLong("relatedCustomerId"), isCompleted=o.optBoolean("isCompleted", false), createdAt=o.optLong("createdAt"), updatedAt=o.optLong("updatedAt"))
                }
                val assets = parseArray(root.optJSONArray("businessAssets") ?: JSONArray()) { o ->
                    AssetEntity(
                        id = o.optLong("id"),
                        businessId = o.optInt("businessId", 1),
                        assetCode = o.optString("assetCode"),
                        name = o.optString("name"),
                        category = o.optString("category", "Equipment"),
                        location = o.optString("location"),
                        quantity = o.optInt("quantity", 1),
                        condition = o.optString("condition", "GOOD"),
                        acquisitionDateMillis = o.optLong("acquisitionDateMillis"),
                        purchasePrice = o.optDouble("purchasePrice", 0.0),
                        currentValue = o.optDouble("currentValue", 0.0),
                        notes = o.optString("notes"),
                        createdAt = o.optLong("createdAt"),
                        updatedAt = o.optLong("updatedAt")
                    )
                }

                validateRestoreTenantIntegrity(
                    profiles = profiles,
                    customers = customers,
                    invoices = invoices,
                    invoiceItems = invoiceItems,
                    invoicePayments = invoicePayments,
                    quotations = quotations,
                    quotationItems = quotationItems,
                    employees = employees,
                    attendance = attendance,
                    finance = finance,
                    financialPositionItems = financialPositionItems,
                    suppliers = suppliers,
                    inventory = inventory,
                    projects = projects,
                    projectCosts = projectCosts,
                    purchases = purchases,
                    purchaseItems = purchaseItems,
                    purchaseOrders = purchaseOrders,
                    purchaseOrderItems = purchaseOrderItems,
                    goodsReceipts = goodsReceipts,
                    goodsReceiptItems = goodsReceiptItems,
                    supplierReturns = supplierReturns,
                    supplierReturnItems = supplierReturnItems,
                    movements = movements,
                    reminders = reminders,
                    assets = assets,
                    bankAccounts = bankAccounts,
                    bankTransactions = bankTransactions,
                    bankStatementLines = bankStatementLines,
                    bankReconciliations = bankReconciliations
                )

                db.withTransaction {
                    db.financeDao().deleteAll()
                    db.bankLedgerDao().deleteAllReconciliations()
                    db.bankLedgerDao().deleteAllStatementLines()
                    db.bankLedgerDao().deleteAllTransactions()
                    db.bankLedgerDao().deleteAllAccounts()
                    // A legacy backup may not contain the newer operations arrays.
                    // Clear current operations first so restoring an older backup cannot
                    // leave newer assets, stock, projects, or suppliers behind.
                    db.businessOperationsDao().deleteAllBusinessOperations()
                    db.businessOperationsDao().deleteAllAssets()
                    db.financialPositionDao().deleteAll()
                    db.attendanceDao().deleteAll()
                    db.employeeDao().deleteAll()
                    db.quotationDao().deleteAllQuotations()
                    db.invoiceDao().deleteAllInvoices()
                    db.customerDao().deleteAll()

                    db.businessProfileDao().deleteAllProfiles()
                    profiles.forEach { db.businessProfileDao().upsertProfile(it) }
                    customers.forEach { db.customerDao().insertCustomer(it) }
                    invoices.forEach { db.invoiceDao().insertInvoice(it) }
                    if (invoiceItems.isNotEmpty()) db.invoiceDao().insertItems(invoiceItems)
                    if (invoicePayments.isNotEmpty()) db.invoiceDao().insertPayments(invoicePayments)
                    quotations.forEach { db.quotationDao().insertQuotation(it) }
                    if (quotationItems.isNotEmpty()) db.quotationDao().insertItems(quotationItems)
                    employees.forEach { db.employeeDao().insertEmployee(it) }
                    attendance.forEach { db.attendanceDao().insertAttendance(it) }
                    finance.forEach { db.financeDao().insertTransaction(it) }
                    bankAccounts.forEach { db.bankLedgerDao().insertAccount(it) }
                    bankTransactions.forEach { db.bankLedgerDao().insertTransaction(it) }
                    bankStatementLines.forEach { db.bankLedgerDao().insertStatementLines(listOf(it)) }
                    bankReconciliations.forEach { db.bankLedgerDao().insertReconciliation(it) }
                    financialPositionItems.forEach { db.financialPositionDao().insert(it) }
                    if (hasOperationsData) {
                        suppliers.forEach { db.businessOperationsDao().insertSupplier(it) }
                        inventory.forEach { db.businessOperationsDao().insertInventoryItem(it) }
                        projects.forEach { db.businessOperationsDao().insertProject(it) }
                        projectCosts.forEach { db.businessOperationsDao().insertProjectCost(it) }
                        purchases.forEach { db.businessOperationsDao().insertPurchase(it) }
                        if (purchaseItems.isNotEmpty()) db.businessOperationsDao().insertPurchaseItems(purchaseItems)
                        purchaseOrders.forEach { db.businessOperationsDao().insertPurchaseOrder(it) }
                        if (purchaseOrderItems.isNotEmpty()) db.businessOperationsDao().insertPurchaseOrderItems(purchaseOrderItems)
                        goodsReceipts.forEach { db.businessOperationsDao().insertGoodsReceipt(it) }
                        if (goodsReceiptItems.isNotEmpty()) db.businessOperationsDao().insertGoodsReceiptItems(goodsReceiptItems)
                        supplierReturns.forEach { db.businessOperationsDao().insertSupplierReturn(it) }
                        if (supplierReturnItems.isNotEmpty()) db.businessOperationsDao().insertSupplierReturnItems(supplierReturnItems)
                        movements.forEach { db.businessOperationsDao().insertInventoryMovement(it) }
                        reminders.forEach { db.businessOperationsDao().insertReminder(it) }
                        assets.forEach { db.businessOperationsDao().insertAsset(it) }
                    }
                }
                val restoredActiveId = root.optInt("activeBusinessId", 1)
                val safeActiveId = restoredActiveId.takeIf { id -> profiles.any { it.id == id } } ?: 1
                preferences.setActiveBusinessId(safeActiveId)
                verification
            }
        }



    /**
     * Reject malformed or cross-business backups before the restore transaction
     * deletes any existing rows. Legacy records without businessId are parsed as
     * business 1 above, preserving the original Alawala backup format.
     */
    internal fun validateRestoreTenantIntegrity(
        profiles: List<BusinessProfileEntity>,
        customers: List<CustomerEntity>,
        invoices: List<InvoiceEntity>,
        invoiceItems: List<InvoiceItemEntity>,
        invoicePayments: List<InvoicePaymentEntity>,
        quotations: List<QuotationEntity>,
        quotationItems: List<QuotationItemEntity>,
        employees: List<EmployeeEntity>,
        attendance: List<AttendanceEntity>,
        finance: List<FinanceTransactionEntity>,
        financialPositionItems: List<FinancialPositionItemEntity>,
        suppliers: List<SupplierEntity>,
        inventory: List<InventoryItemEntity>,
        projects: List<ProjectEntity>,
        projectCosts: List<ProjectCostEntity>,
        purchases: List<PurchaseEntity>,
        purchaseItems: List<PurchaseItemEntity>,
        purchaseOrders: List<PurchaseOrderEntity>,
        purchaseOrderItems: List<PurchaseOrderItemEntity>,
        goodsReceipts: List<GoodsReceiptEntity>,
        goodsReceiptItems: List<GoodsReceiptItemEntity>,
        supplierReturns: List<SupplierReturnEntity>,
        supplierReturnItems: List<SupplierReturnItemEntity>,
        movements: List<InventoryMovementEntity>,
        reminders: List<BusinessReminderEntity>,
        assets: List<AssetEntity>,
        bankAccounts: List<BankAccountEntity> = emptyList(),
        bankTransactions: List<BankLedgerTransactionEntity> = emptyList(),
        bankStatementLines: List<BankStatementLineEntity> = emptyList(),
        bankReconciliations: List<BankReconciliationEntity> = emptyList()
    ) {
        require(profiles.isNotEmpty()) { "Backup must contain at least one business profile." }
        val profileIds = profiles.map { it.id }
        require(profileIds.all { it > 0 } && profileIds.distinct().size == profileIds.size) {
            "Backup contains invalid or duplicate business profile IDs."
        }
        require(profileIds.contains(1)) {
            "Backup is missing the primary business profile (ID 1)."
        }
        val validBusinessIds = profileIds.toSet()

        fun <T> requireUniqueIds(label: String, rows: List<T>, id: (T) -> Long) {
            val ids = rows.map(id)
            require(ids.all { it > 0 } && ids.distinct().size == ids.size) {
                "Backup contains invalid or duplicate $label IDs."
            }
        }
        fun <T> requireKnownBusinesses(label: String, rows: List<T>, businessId: (T) -> Int) {
            require(rows.all { businessId(it) in validBusinessIds }) {
                "Backup contains $label assigned to a business profile that does not exist."
            }
        }
        fun <T> requireParentBusiness(
            label: String,
            rows: List<T>,
            childBusinessId: (T) -> Int,
            parentBusinessId: (T) -> Int?
        ) {
            require(rows.all { row ->
                parentBusinessId(row)?.let { it == childBusinessId(row) } == true
            }) {
                "Backup contains $label whose parent is missing or belongs to another business."
            }
        }

        requireUniqueIds("customer", customers) { it.id }
        requireUniqueIds("invoice", invoices) { it.id }
        requireUniqueIds("invoice item", invoiceItems) { it.id }
        requireUniqueIds("invoice payment", invoicePayments) { it.id }
        requireUniqueIds("quotation", quotations) { it.id }
        requireUniqueIds("quotation item", quotationItems) { it.id }
        requireUniqueIds("employee", employees) { it.id }
        requireUniqueIds("attendance", attendance) { it.id }
        requireUniqueIds("finance transaction", finance) { it.id }
        requireUniqueIds("financial position item", financialPositionItems) { it.id }
        requireUniqueIds("supplier", suppliers) { it.id }
        requireUniqueIds("inventory item", inventory) { it.id }
        requireUniqueIds("project", projects) { it.id }
        requireUniqueIds("project cost", projectCosts) { it.id }
        requireUniqueIds("purchase", purchases) { it.id }
        requireUniqueIds("purchase item", purchaseItems) { it.id }
        requireUniqueIds("purchase order", purchaseOrders) { it.id }
        requireUniqueIds("purchase order item", purchaseOrderItems) { it.id }
        requireUniqueIds("goods receipt", goodsReceipts) { it.id }
        requireUniqueIds("goods receipt item", goodsReceiptItems) { it.id }
        requireUniqueIds("supplier return", supplierReturns) { it.id }
        requireUniqueIds("supplier return item", supplierReturnItems) { it.id }
        requireUniqueIds("inventory movement", movements) { it.id }
        requireUniqueIds("business reminder", reminders) { it.id }
        requireUniqueIds("business asset", assets) { it.id }
        requireUniqueIds("bank account", bankAccounts) { it.id }
        requireUniqueIds("bank ledger transaction", bankTransactions) { it.id }
        requireUniqueIds("bank statement line", bankStatementLines) { it.id }
        requireUniqueIds("bank reconciliation", bankReconciliations) { it.id }

        requireKnownBusinesses("customer", customers) { it.businessId }
        requireKnownBusinesses("invoice", invoices) { it.businessId }
        requireKnownBusinesses("invoice item", invoiceItems) { it.businessId }
        requireKnownBusinesses("invoice payment", invoicePayments) { it.businessId }
        requireKnownBusinesses("quotation", quotations) { it.businessId }
        requireKnownBusinesses("quotation item", quotationItems) { it.businessId }
        requireKnownBusinesses("employee", employees) { it.businessId }
        requireKnownBusinesses("attendance", attendance) { it.businessId }
        requireKnownBusinesses("finance transaction", finance) { it.businessId }
        requireKnownBusinesses("financial position item", financialPositionItems) { it.businessId }
        requireKnownBusinesses("supplier", suppliers) { it.businessId }
        requireKnownBusinesses("inventory item", inventory) { it.businessId }
        requireKnownBusinesses("project", projects) { it.businessId }
        requireKnownBusinesses("project cost", projectCosts) { it.businessId }
        requireKnownBusinesses("purchase", purchases) { it.businessId }
        requireKnownBusinesses("purchase item", purchaseItems) { it.businessId }
        requireKnownBusinesses("purchase order", purchaseOrders) { it.businessId }
        requireKnownBusinesses("purchase order item", purchaseOrderItems) { it.businessId }
        requireKnownBusinesses("goods receipt", goodsReceipts) { it.businessId }
        requireKnownBusinesses("goods receipt item", goodsReceiptItems) { it.businessId }
        requireKnownBusinesses("supplier return", supplierReturns) { it.businessId }
        requireKnownBusinesses("supplier return item", supplierReturnItems) { it.businessId }
        requireKnownBusinesses("inventory movement", movements) { it.businessId }
        requireKnownBusinesses("business reminder", reminders) { it.businessId }
        requireKnownBusinesses("business asset", assets) { it.businessId }
        requireKnownBusinesses("bank account", bankAccounts) { it.businessId }
        requireKnownBusinesses("bank ledger transaction", bankTransactions) { it.businessId }
        requireKnownBusinesses("bank statement line", bankStatementLines) { it.businessId }
        requireKnownBusinesses("bank reconciliation", bankReconciliations) { it.businessId }
        require(assets.all { it.name.isNotBlank() && it.quantity > 0 && it.purchasePrice >= 0.0 && it.currentValue >= 0.0 }) {
            "Backup contains an invalid asset record."
        }

        val bankAccountBusinesses = bankAccounts.associate { it.id to it.businessId }
        val bankTransactionBusinesses = bankTransactions.associate { it.id to it.businessId }
        val bankAccountOpeningDates = bankAccounts.associate { it.id to it.openingBalanceDateMillis }
        val bankTransactionAccounts = bankTransactions.associate { it.id to it.bankAccountId }
        val statementKeys = bankStatementLines.map { it.businessId.toString() + ":" + it.bankAccountId + ":" + it.externalLineKey }
        require(statementKeys.distinct().size == statementKeys.size) { "Backup contains duplicate bank statement row keys." }
        require(bankAccounts.all { it.bankName.isNotBlank() && it.accountName.isNotBlank() && it.currencyCode in setOf("LKR", "USD", "INR") && it.openingBalance.isFinite() }) {
            "Backup contains an invalid bank account."
        }
        require(bankTransactions.all { row ->
            bankAccountBusinesses[row.bankAccountId] == row.businessId &&
                row.transactionDateMillis >= (bankAccountOpeningDates[row.bankAccountId] ?: Long.MAX_VALUE) &&
                row.direction in setOf("CREDIT", "DEBIT") && row.amount.isFinite() && row.amount > 0.0 && row.description.isNotBlank()
        }) { "Backup contains an invalid or cross-business bank transaction." }
        require(bankStatementLines.all { row ->
            bankAccountBusinesses[row.bankAccountId] == row.businessId && row.externalLineKey.isNotBlank() && row.description.isNotBlank() &&
                row.debit.isFinite() && row.credit.isFinite() && row.debit >= 0.0 && row.credit >= 0.0 &&
                ((row.debit > 0.0) xor (row.credit > 0.0)) &&
                (row.matchedBankTransactionId?.let { bankTransactionBusinesses[it] == row.businessId && bankTransactionAccounts[it] == row.bankAccountId } ?: true)
        }) { "Backup contains an invalid or cross-business bank statement line." }
        require(bankReconciliations.all { row ->
            bankAccountBusinesses[row.bankAccountId] == row.businessId &&
                row.statementClosingBalance.isFinite() && row.bookBalance.isFinite() && row.difference.isFinite()
        }) { "Backup contains an invalid or cross-business bank reconciliation." }

        val customerBusinesses = customers.associate { it.id to it.businessId }
        val invoiceBusinesses = invoices.associate { it.id to it.businessId }
        val invoicePaymentBusinesses = invoicePayments.associate { it.id to it.businessId }
        val quotationBusinesses = quotations.associate { it.id to it.businessId }
        val employeeBusinesses = employees.associate { it.id to it.businessId }
        val attendanceBusinesses = attendance.associate { it.id to it.businessId }
        val supplierBusinesses = suppliers.associate { it.id to it.businessId }
        val inventoryBusinesses = inventory.associate { it.id to it.businessId }
        val projectBusinesses = projects.associate { it.id to it.businessId }
        val purchaseBusinesses = purchases.associate { it.id to it.businessId }
        val purchaseOrderBusinesses = purchaseOrders.associate { it.id to it.businessId }
        val purchaseOrderItemBusinesses = purchaseOrderItems.associate { it.id to it.businessId }
        val goodsReceiptBusinesses = goodsReceipts.associate { it.id to it.businessId }
        val supplierReturnBusinesses = supplierReturns.associate { it.id to it.businessId }

        require(invoices.all { invoice ->
            invoice.customerId?.let { customerBusinesses[it] == invoice.businessId } ?: true
        }) { "Backup contains an invoice linked to a customer from another business or a missing customer." }
        require(quotations.all { quotation ->
            quotation.customerId?.let { customerBusinesses[it] == quotation.businessId } ?: true
        }) { "Backup contains a quotation linked to a customer from another business or a missing customer." }
        requireParentBusiness("invoice item", invoiceItems, { it.businessId }) { invoiceBusinesses[it.invoiceId] }
        requireParentBusiness("invoice payment", invoicePayments, { it.businessId }) { invoiceBusinesses[it.invoiceId] }
        requireParentBusiness("quotation item", quotationItems, { it.businessId }) { quotationBusinesses[it.quotationId] }
        require(attendance.all { row -> employeeBusinesses[row.employeeId] == row.businessId }) {
            "Backup contains attendance linked to an employee from another business or a missing employee."
        }
        require(invoices.all { row ->
            row.sourceQuotationId?.let { quotationBusinesses[it] == row.businessId } ?: true
        }) { "Backup contains an invoice linked to a quotation from another business or a missing quotation." }
        require(quotations.all { row ->
            row.convertedInvoiceId?.let { invoiceBusinesses[it] == row.businessId } ?: true
        }) { "Backup contains a quotation linked to an invoice from another business or a missing invoice." }

        require(finance.all { row ->
            row.linkedInvoiceId?.let { invoiceBusinesses[it] == row.businessId } ?: true
        }) { "Backup contains a finance transaction linked to an invoice from another business or a missing invoice." }
        require(finance.all { row ->
            row.linkedInvoicePaymentId?.let { invoicePaymentBusinesses[it] == row.businessId } ?: true
        }) { "Backup contains a finance transaction linked to a payment from another business or a missing payment." }
        require(finance.all { row ->
            row.linkedAttendanceId?.let { attendanceBusinesses[it] == row.businessId } ?: true
        }) { "Backup contains a finance transaction linked to attendance from another business or missing attendance." }

        require(projects.all { row ->
            row.customerId?.let { customerBusinesses[it] == row.businessId } ?: true
        }) { "Backup contains a project linked to a customer from another business or a missing customer." }
        requireParentBusiness("project cost", projectCosts, { it.businessId }) { projectBusinesses[it.projectId] }
        require(projectCosts.all { row ->
            row.inventoryItemId?.let { inventoryBusinesses[it] == row.businessId } ?: true
        }) { "Backup contains a project cost linked to inventory from another business or missing inventory." }
        require(purchases.all { row ->
            row.supplierId?.let { supplierBusinesses[it] == row.businessId } ?: true
        }) { "Backup contains a purchase linked to a supplier from another business or a missing supplier." }
        requireParentBusiness("purchase item", purchaseItems, { it.businessId }) { purchaseBusinesses[it.purchaseId] }
        require(purchaseItems.all { row ->
            row.inventoryItemId?.let { inventoryBusinesses[it] == row.businessId } ?: true
        }) { "Backup contains a purchase item linked to inventory from another business or missing inventory." }
        require(purchaseOrders.all { row ->
            row.supplierId?.let { supplierBusinesses[it] == row.businessId } ?: true
        }) { "Backup contains a purchase order linked to a supplier from another business or a missing supplier." }
        requireParentBusiness("purchase order item", purchaseOrderItems, { it.businessId }) { purchaseOrderBusinesses[it.purchaseOrderId] }
        require(purchaseOrderItems.all { row ->
            row.inventoryItemId?.let { inventoryBusinesses[it] == row.businessId } ?: true
        }) { "Backup contains a purchase order item linked to inventory from another business or missing inventory." }
        require(goodsReceipts.all { row ->
            purchaseOrderBusinesses[row.purchaseOrderId] == row.businessId &&
                (row.supplierId?.let { supplierBusinesses[it] == row.businessId } ?: true)
        }) { "Backup contains a goods receipt linked to a purchase order or supplier from another business or missing data." }
        requireParentBusiness("goods receipt item", goodsReceiptItems, { it.businessId }) { goodsReceiptBusinesses[it.goodsReceiptId] }
        require(goodsReceiptItems.all { row ->
            purchaseOrderItemBusinesses[row.purchaseOrderItemId] == row.businessId &&
                (row.inventoryItemId?.let { inventoryBusinesses[it] == row.businessId } ?: true)
        }) { "Backup contains a goods receipt item linked to a purchase-order item or inventory from another business or missing data." }
        require(goodsReceiptItems.all { item ->
            val receipt = goodsReceipts.firstOrNull { it.id == item.goodsReceiptId && it.businessId == item.businessId }
            val orderItem = purchaseOrderItems.firstOrNull { it.id == item.purchaseOrderItemId && it.businessId == item.businessId }
            receipt != null && orderItem != null && receipt.purchaseOrderId == orderItem.purchaseOrderId
        }) { "Backup contains a goods receipt item that does not belong to its receipt's purchase order." }
        require(supplierReturns.all { row ->
            (row.supplierId?.let { supplierBusinesses[it] == row.businessId } ?: true) &&
                (row.purchaseOrderId?.let { purchaseOrderBusinesses[it] == row.businessId } ?: true) &&
                (row.goodsReceiptId?.let { goodsReceiptBusinesses[it] == row.businessId } ?: true)
        }) { "Backup contains a supplier return linked to another business or missing supplier/order/receipt." }
        requireParentBusiness("supplier return item", supplierReturnItems, { it.businessId }) { supplierReturnBusinesses[it.supplierReturnId] }
        require(supplierReturnItems.all { row ->
            row.inventoryItemId?.let { inventoryBusinesses[it] == row.businessId } ?: true
        }) { "Backup contains a supplier return item linked to inventory from another business or missing inventory." }
        require(supplierReturnItems.all { it.quantity.isFinite() && it.quantity > 0.0 && it.unitCost.isFinite() && it.unitCost >= 0.0 && it.lineTotal.isFinite() && it.lineTotal >= 0.0 }) {
            "Backup contains an invalid supplier return item."
        }
        require(purchaseOrders.all { it.orderNumber.isNotBlank() && it.totalAmount.isFinite() && it.totalAmount >= 0.0 }) {
            "Backup contains an invalid purchase order."
        }
        require(goodsReceipts.all { it.receiptNumber.isNotBlank() }) { "Backup contains an invalid goods receipt." }
        require(supplierReturns.all { it.returnNumber.isNotBlank() && it.totalAmount.isFinite() && it.totalAmount >= 0.0 }) {
            "Backup contains an invalid supplier return."
        }

        require(movements.all { row ->
            inventoryBusinesses[row.inventoryItemId] == row.businessId
        }) { "Backup contains an inventory movement linked to inventory from another business or missing inventory." }
        require(movements.all { row ->
            row.projectId?.let { projectBusinesses[it] == row.businessId } ?: true
        }) { "Backup contains an inventory movement linked to a project from another business or a missing project." }
        require(movements.all { row ->
            row.purchaseId?.let { purchaseBusinesses[it] == row.businessId } ?: true
        }) { "Backup contains an inventory movement linked to a purchase from another business or a missing purchase." }
        require(reminders.all { row ->
            row.relatedProjectId?.let { projectBusinesses[it] == row.businessId } ?: true
        }) { "Backup contains a reminder linked to a project from another business or a missing project." }
        require(reminders.all { row ->
            row.relatedCustomerId?.let { customerBusinesses[it] == row.businessId } ?: true
        }) { "Backup contains a reminder linked to a customer from another business or a missing customer." }
    }

    private fun <T> parseArray(arr: JSONArray, mapper: (JSONObject) -> T): List<T> {
        val list = ArrayList<T>(arr.length())
        for (i in 0 until arr.length()) {
            list.add(mapper(arr.getJSONObject(i)))
        }
        return list
    }
}
