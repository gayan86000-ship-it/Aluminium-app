package com.example.data.repository

import com.example.BuildConfig

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.example.data.local.AlawalaDatabase
import com.example.data.local.PreferencesManager
import com.example.data.local.AttendanceEntity
import com.example.data.local.AttendanceStatus
import com.example.data.local.BusinessProfileEntity
import com.example.data.local.AssetEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.EmployeeEntity
import com.example.data.local.FinanceTransactionEntity
import com.example.data.local.BankAccountEntity
import com.example.data.local.BankLedgerTransactionEntity
import com.example.data.local.BankLedgerDirection
import com.example.data.local.BankStatementLineEntity
import com.example.data.local.BankReconciliationEntity
import com.example.data.local.FinancialPositionItemEntity
import com.example.data.local.InventoryItemEntity
import com.example.data.local.SupplierEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectCostEntity
import com.example.data.local.PurchaseEntity
import com.example.data.local.PurchaseItemEntity
import com.example.data.local.InventoryMovementEntity
import com.example.data.local.InventoryMovementType
import com.example.data.local.PurchaseOrderEntity
import com.example.data.local.PurchaseOrderItemEntity
import com.example.data.local.PurchaseOrderStatus
import com.example.data.local.GoodsReceiptEntity
import com.example.data.local.GoodsReceiptItemEntity
import com.example.data.local.GoodsReceiptStatus
import com.example.data.local.SupplierReturnEntity
import com.example.data.local.SupplierReturnItemEntity
import com.example.data.local.SupplierReturnStatus
import com.example.data.local.BusinessReminderEntity
import com.example.data.local.FinanceType
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceItemEntity
import com.example.data.local.InvoicePaymentEntity
import com.example.data.local.InvoiceWithDetails
import com.example.data.local.PaymentStatus
import com.example.data.local.QuotationEntity
import com.example.data.local.QuotationItemEntity
import com.example.data.local.QuotationWithDetails
import com.example.data.local.SyncStatus
import com.example.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import java.util.Calendar
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

internal const val FREE_ANNUAL_DOCUMENT_LIMIT = 20

internal fun isFreeAnnualDocumentLimitReached(createdCount: Int): Boolean =
    createdCount >= FREE_ANNUAL_DOCUMENT_LIMIT

internal fun calendarYearBounds(nowMillis: Long): Pair<Long, Long> {
    val start = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.MONTH, Calendar.JANUARY)
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val end = (start.clone() as Calendar).apply { add(Calendar.YEAR, 1) }
    return start.timeInMillis to end.timeInMillis
}

data class MonthlyPayrollSummary(
    val totalWorkingDays: Int = 0,
    val totalHalfDays: Int = 0,
    val totalAbsentDays: Int = 0,
    val totalDailyWages: Double = 0.0,
    val totalOtAmount: Double = 0.0,
    val totalGrossEarnings: Double = 0.0,
    val totalAdvances: Double = 0.0,
    val totalPayments: Double = 0.0,
    val finalRemainingBalance: Double = 0.0
) {
    companion object {
        fun fromEntries(entries: List<AttendanceEntity>): MonthlyPayrollSummary {
            return MonthlyPayrollSummary(
                totalWorkingDays = entries.count { it.status == AttendanceStatus.FULL_DAY },
                totalHalfDays = entries.count { it.status == AttendanceStatus.HALF_DAY },
                totalAbsentDays = entries.count { it.status == AttendanceStatus.ABSENT },
                totalDailyWages = Formatters.roundCurrency(entries.sumOf { it.earnedWage }),
                totalOtAmount = Formatters.roundCurrency(entries.sumOf { it.otAmount }),
                totalGrossEarnings = Formatters.roundCurrency(entries.sumOf { it.grossEarnings }),
                totalAdvances = Formatters.roundCurrency(entries.sumOf { it.advanceAmount }),
                totalPayments = Formatters.roundCurrency(entries.sumOf { it.paymentAmount }),
                finalRemainingBalance = Formatters.roundCurrency(entries.sumOf { it.remainingBalance })
            )
        }
    }
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class BusinessRepository(
    private val context: Context,
    private val db: AlawalaDatabase,
    private val preferences: PreferencesManager
) {
    private val profileDao = db.businessProfileDao()
    private val customerDao = db.customerDao()
    private val invoiceDao = db.invoiceDao()
    private val quotationDao = db.quotationDao()
    private val employeeDao = db.employeeDao()
    private val attendanceDao = db.attendanceDao()
    private val financeDao = db.financeDao()
    private val financialPositionDao = db.financialPositionDao()
    private val operationsDao = db.businessOperationsDao()
    private val defaultBusinessProfile = if (BuildConfig.BIZFLOW_EDITION) {
        BusinessProfileEntity(
            businessName = "My Business", phone = "", whatsapp = "", email = "",
            registrationNumber = "", address = "", services = "", currencyCode = "LKR"
        )
    } else BusinessProfileEntity()

    // --- Business Profile ---
    val businessProfile: Flow<BusinessProfileEntity> = combine(
        profileDao.observeAllProfiles(),
        preferences.preferencesFlow
    ) { profiles, settings ->
        profiles.firstOrNull { it.id == settings.activeBusinessId }
            ?: profiles.firstOrNull { it.id == 1 }
            ?: defaultBusinessProfile
    }

    suspend fun ensureBusinessProfileSeeded() {
        if (profileDao.getProfile() == null) {
            profileDao.upsertProfile(defaultBusinessProfile)
        }
    }

    suspend fun saveBusinessProfile(profile: BusinessProfileEntity) {
        val activeId = preferences.preferencesFlow.first().activeBusinessId
        require(profile.id == activeId) { "Only the active business profile can be edited" }
        require(profileDao.getProfileById(activeId) != null) { "Business profile not found" }
        profileDao.upsertProfile(profile.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun saveLogoFromUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val businessId = preferences.preferencesFlow.first().activeBusinessId
            val logoFile = File(context.filesDir, "business_logo_$businessId.png")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(logoFile).use { output ->
                    input.copyTo(output)
                }
            } ?: error("Unable to read selected image")
            val current = profileDao.getProfileById(businessId) ?: BusinessProfileEntity(id = businessId)
            profileDao.upsertProfile(
                current.copy(
                    logoPath = logoFile.absolutePath,
                    updatedAt = System.currentTimeMillis()
                )
            )
            logoFile.absolutePath
        }
    }

    suspend fun removeBusinessLogo() {
        withContext(Dispatchers.IO) {
            val businessId = preferences.preferencesFlow.first().activeBusinessId
            val current = profileDao.getProfileById(businessId) ?: BusinessProfileEntity(id = businessId)
            current.logoPath?.let { path ->
                runCatching { File(path).delete() }
            }
            profileDao.upsertProfile(
                current.copy(logoPath = null, updatedAt = System.currentTimeMillis())
            )
        }
    }

    // --- Customers ---
    val allCustomers: Flow<List<CustomerEntity>> = preferences.preferencesFlow.flatMapLatest { customerDao.observeCustomersForBusiness(it.activeBusinessId) }

    fun observeCustomer(id: Long): Flow<CustomerEntity?> = preferences.preferencesFlow.flatMapLatest { customerDao.observeCustomerByBusiness(id, it.activeBusinessId) }

    suspend fun saveCustomer(customer: CustomerEntity): Long {
        val now = System.currentTimeMillis()
        return if (customer.id == 0L) {
            customerDao.insertCustomer(
                customer.copy(
                    businessId = preferences.preferencesFlow.first().activeBusinessId,
                    createdAt = now,
                    updatedAt = now,
                    syncStatus = SyncStatus.LOCAL_PENDING
                )
            )
        } else {
            val activeId = preferences.preferencesFlow.first().activeBusinessId
            customerDao.getCustomerByBusiness(customer.id, activeId)
                ?: error("Customer not found for the active business")
            customerDao.updateCustomer(
                customer.copy(businessId = activeId, updatedAt = now, syncStatus = SyncStatus.LOCAL_PENDING)
            )
            customer.id
        }
    }

    suspend fun deleteCustomer(customerId: Long) {
        val activeId = preferences.preferencesFlow.first().activeBusinessId
        if (customerDao.getCustomerByBusiness(customerId, activeId) != null) {
            customerDao.deleteCustomerForBusiness(customerId, activeId)
        }
    }

    // --- Invoices ---
    val allInvoices: Flow<List<InvoiceWithDetails>> = preferences.preferencesFlow.flatMapLatest { invoiceDao.observeInvoicesForBusiness(it.activeBusinessId) }

    fun observeInvoice(id: Long): Flow<InvoiceWithDetails?> = preferences.preferencesFlow.flatMapLatest { invoiceDao.observeInvoiceForBusiness(id, it.activeBusinessId) }

    fun observeCustomerInvoices(customerId: Long): Flow<List<InvoiceWithDetails>> =
        preferences.preferencesFlow.flatMapLatest { invoiceDao.observeInvoicesForCustomerAndBusiness(customerId, it.activeBusinessId) }

    suspend fun getInvoice(id: Long): InvoiceWithDetails? = invoiceDao.getInvoiceForBusiness(id, preferences.preferencesFlow.first().activeBusinessId)

    suspend fun saveInvoice(
        invoice: InvoiceEntity,
        items: List<InvoiceItemEntity>,
        canCreateBeyondFreeLimit: Boolean = false
    ): Long {
        return db.withTransaction {
            val now = System.currentTimeMillis()
            val activeBusinessId = preferences.preferencesFlow.first().activeBusinessId
            if (invoice.id == 0L && !canCreateBeyondFreeLimit) {
                val (yearStart, nextYearStart) = calendarYearBounds(now)
                val createdCount = invoiceDao.countCreatedInvoicesForBusiness(activeBusinessId, yearStart, nextYearStart)
                require(!isFreeAnnualDocumentLimitReached(createdCount)) {
                    "Free Plan allows up to 20 invoices per calendar year. Upgrade to Premium to create more."
                }
            }
            if (invoice.id > 0L) {
                invoiceDao.getInvoiceForBusiness(invoice.id, activeBusinessId)
                    ?: error("Invoice not found for the active business")
            }
            invoice.customerId?.let { customerId ->
                require(customerDao.getCustomerByBusiness(customerId, activeBusinessId) != null) {
                    "Invoice customer does not belong to the active business"
                }
            }
            invoice.sourceQuotationId?.let { quotationId ->
                require(quotationDao.getQuotationForBusiness(quotationId, activeBusinessId) != null) {
                    "Source quotation does not belong to the active business"
                }
            }
            val normalizedItems = items.mapIndexed { idx, item ->
                val qty = maxOf(0.0, item.quantity)
                val price = maxOf(0.0, item.unitPrice)
                val lineTotal = Formatters.roundCurrency(qty * price)
                item.copy(
                    id = 0,
                    quantity = qty,
                    unitPrice = price,
                    lineTotal = lineTotal,
                    sortOrder = idx
                )
            }
            val subtotal = Formatters.roundCurrency(normalizedItems.sumOf { it.lineTotal })
            val discount = maxOf(0.0, Formatters.roundCurrency(invoice.discount))
            val advance = maxOf(0.0, Formatters.roundCurrency(invoice.advancePayment))
            val existingPayments = if (invoice.id > 0L) {
                Formatters.roundCurrency(invoiceDao.getPaymentsForInvoiceBusiness(invoice.id, activeBusinessId).sumOf { it.amount })
            } else {
                maxOf(0.0, Formatters.roundCurrency(invoice.previousPayments))
            }
            val netTotal = maxOf(0.0, Formatters.roundCurrency(subtotal - discount))
            val totalPaid = Formatters.roundCurrency(advance + existingPayments)
            val remaining = maxOf(0.0, Formatters.roundCurrency(netTotal - totalPaid))
            val status = calculatePaymentStatus(netTotal, totalPaid, remaining, normalizedItems.isNotEmpty())

            val assignedInvoiceNumber = if (invoice.id == 0L && invoice.invoiceNumber.isBlank()) {
                val year = Formatters.epochMillisToLocalDate(invoice.invoiceDateMillis).year
                val prefix = "INV-$year-"
                val highest = invoiceDao.getInvoicesForBusiness(activeBusinessId).filter { it.invoiceNumber.startsWith(prefix) }.mapNotNull {
                    Regex("(\\d+)$").find(it.invoiceNumber)?.groupValues?.get(1)?.toLongOrNull()
                }.maxOrNull() ?: 0L
                "INV-$year-${(highest + 1L).toString().padStart(4, '0')}"
            } else invoice.invoiceNumber

            val preparedInvoice = invoice.copy(
                businessId = activeBusinessId,
                invoiceNumber = assignedInvoiceNumber,
                subtotal = subtotal,
                discount = discount,
                advancePayment = advance,
                previousPayments = existingPayments,
                remainingBalance = remaining,
                paymentStatus = status,
                createdAt = if (invoice.id == 0L) now else invoice.createdAt,
                updatedAt = now,
                syncStatus = SyncStatus.LOCAL_PENDING
            )

            val savedId = if (invoice.id == 0L) {
                invoiceDao.insertInvoice(preparedInvoice)
            } else {
                invoiceDao.updateInvoice(preparedInvoice)
                invoiceDao.deleteItemsForInvoiceBusiness(invoice.id, activeBusinessId)
                invoice.id
            }

            invoiceDao.insertItems(normalizedItems.map { it.copy(invoiceId = savedId, businessId = activeBusinessId) })

            // Sync source quotation link if created from a quotation
            invoice.sourceQuotationId?.let { quoteId ->
                quotationDao.getQuotationForBusiness(quoteId, activeBusinessId)?.quotation?.let { q ->
                    if (q.convertedInvoiceId != savedId) {
                        quotationDao.updateQuotation(q.copy(convertedInvoiceId = savedId, updatedAt = now))
                    }
                }
            }

            // Sync advance payment to Finance without duplicates
            syncInvoiceAdvanceToFinance(savedId, preparedInvoice.copy(id = savedId))

            savedId
        }
    }

    private suspend fun syncInvoiceAdvanceToFinance(invoiceId: Long, invoice: InvoiceEntity) {
        val existingTx = financeDao.getLinkedInvoiceAdvanceTxForBusiness(invoiceId, invoice.businessId)
        val localDate = Formatters.epochMillisToLocalDate(invoice.invoiceDateMillis)
        if (invoice.advancePayment > 0.0) {
            val tx = FinanceTransactionEntity(
                id = existingTx?.id ?: 0L,
                businessId = invoice.businessId,
                type = FinanceType.INCOME,
                category = "Invoice Advance",
                transactionDateMillis = invoice.invoiceDateMillis,
                year = localDate.year,
                month = localDate.monthValue,
                amount = invoice.advancePayment,
                description = "Advance for Invoice #${invoice.invoiceNumber} (${invoice.customerName})",
                paymentMethod = "Cash / Bank",
                notes = invoice.projectName,
                linkedInvoiceId = invoiceId,
                linkedInvoicePaymentId = null,
                isAutoLinked = true,
                createdAt = existingTx?.createdAt ?: System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            if (existingTx == null) {
                financeDao.insertTransaction(tx)
            } else {
                financeDao.updateTransaction(tx)
            }
        } else if (existingTx != null) {
            financeDao.deleteTransactionForBusiness(existingTx.id, invoice.businessId)
        }
    }

    suspend fun recordInvoicePayment(
        invoiceId: Long,
        amount: Double,
        paymentDateMillis: Long,
        paymentMethod: String,
        notes: String
    ): Result<Unit> = runCatching {
        val paymentAmount = Formatters.roundCurrency(amount)
        require(paymentAmount > 0.0) { "Payment amount must be greater than zero" }
        db.withTransaction {
            val details = getInvoice(invoiceId)
                ?: error("Invoice not found")
            val outstanding = Formatters.roundCurrency(details.invoice.remainingBalance)
            require(paymentAmount <= outstanding) {
                "Payment amount cannot exceed the outstanding invoice balance"
            }
            val paymentId = invoiceDao.insertPayment(
                InvoicePaymentEntity(
                    businessId = details.invoice.businessId,
                    invoiceId = invoiceId,
                    paymentDateMillis = paymentDateMillis,
                    amount = paymentAmount,
                    paymentMethod = paymentMethod.ifBlank { "Cash" },
                    notes = notes.trim()
                )
            )
            recalculateInvoiceBalances(invoiceId)

            val localDate = Formatters.epochMillisToLocalDate(paymentDateMillis)
            financeDao.insertTransaction(
                FinanceTransactionEntity(
                    type = FinanceType.INCOME,
                    businessId = details.invoice.businessId,
                    category = "Invoice Payment",
                    transactionDateMillis = paymentDateMillis,
                    year = localDate.year,
                    month = localDate.monthValue,
                    amount = paymentAmount,
                    description = "Payment for Invoice #${details.invoice.invoiceNumber} (${details.invoice.customerName})",
                    paymentMethod = paymentMethod.ifBlank { "Cash" },
                    notes = notes.trim(),
                    linkedInvoiceId = invoiceId,
                    linkedInvoicePaymentId = paymentId,
                    isAutoLinked = true
                )
            )
        }
    }

    suspend fun deleteInvoicePayment(invoiceId: Long, paymentId: Long) {
        db.withTransaction {
            val activeId = preferences.preferencesFlow.first().activeBusinessId
            val details = invoiceDao.getInvoiceForBusiness(invoiceId, activeId)
                ?: error("Invoice not found for the active business")
            if (details.payments.any { it.id == paymentId }) {
                invoiceDao.deletePaymentForBusiness(paymentId, activeId)
                financeDao.deleteAutoLinkedPaymentForBusiness(paymentId, activeId)
                recalculateInvoiceBalances(invoiceId)
            }
        }
    }

    private suspend fun recalculateInvoiceBalances(invoiceId: Long) {
        val details = getInvoice(invoiceId) ?: return
        val inv = details.invoice
        val previousPayments = Formatters.roundCurrency(details.payments.sumOf { it.amount })
        val netTotal = maxOf(0.0, Formatters.roundCurrency(inv.subtotal - inv.discount))
        val totalPaid = Formatters.roundCurrency(inv.advancePayment + previousPayments)
        val remaining = maxOf(0.0, Formatters.roundCurrency(netTotal - totalPaid))
        val status = calculatePaymentStatus(netTotal, totalPaid, remaining, details.items.isNotEmpty())
        invoiceDao.updateInvoice(
            inv.copy(
                previousPayments = previousPayments,
                remainingBalance = remaining,
                paymentStatus = status,
                updatedAt = System.currentTimeMillis(),
                syncStatus = SyncStatus.LOCAL_PENDING
            )
        )
    }

    suspend fun deleteInvoice(invoiceId: Long) {
        db.withTransaction {
            val activeId = preferences.preferencesFlow.first().activeBusinessId
            if (invoiceDao.getInvoiceForBusiness(invoiceId, activeId) != null) {
                financeDao.deleteAutoLinkedInvoiceForBusiness(invoiceId, activeId)
                invoiceDao.deleteInvoiceForBusiness(invoiceId, activeId)
            }
        }
    }

    private fun calculatePaymentStatus(
        netTotal: Double,
        totalPaid: Double,
        remaining: Double,
        hasItems: Boolean
    ): String {
        if (!hasItems && netTotal <= 0.0 && totalPaid <= 0.0) return PaymentStatus.UNPAID
        if (remaining <= 0.01 && (netTotal > 0.0 || totalPaid > 0.0)) return PaymentStatus.PAID
        if (totalPaid > 0.0) return PaymentStatus.PARTIALLY_PAID
        return PaymentStatus.UNPAID
    }

    // --- Quotations ---
    val allQuotations: Flow<List<QuotationWithDetails>> = preferences.preferencesFlow.flatMapLatest { quotationDao.observeQuotationsForBusiness(it.activeBusinessId) }

    fun observeQuotation(id: Long): Flow<QuotationWithDetails?> =
        preferences.preferencesFlow.flatMapLatest { quotationDao.observeQuotationForBusiness(id, it.activeBusinessId) }

    fun observeCustomerQuotations(customerId: Long): Flow<List<QuotationWithDetails>> =
        preferences.preferencesFlow.flatMapLatest { quotationDao.observeQuotationsForCustomerAndBusiness(customerId, it.activeBusinessId) }

    suspend fun getQuotation(id: Long): QuotationWithDetails? =
        quotationDao.getQuotationForBusiness(id, preferences.preferencesFlow.first().activeBusinessId)

    suspend fun saveQuotation(
        quotation: QuotationEntity,
        items: List<QuotationItemEntity>,
        canCreateBeyondFreeLimit: Boolean = false
    ): Long {
        return db.withTransaction {
            val now = System.currentTimeMillis()
            val activeBusinessId = preferences.preferencesFlow.first().activeBusinessId
            if (quotation.id == 0L && !canCreateBeyondFreeLimit) {
                val (yearStart, nextYearStart) = calendarYearBounds(now)
                val createdCount = quotationDao.countCreatedQuotationsForBusiness(activeBusinessId, yearStart, nextYearStart)
                require(!isFreeAnnualDocumentLimitReached(createdCount)) {
                    "Free Plan allows up to 20 quotations per calendar year. Upgrade to Premium to create more."
                }
            }
            if (quotation.id > 0L) {
                quotationDao.getQuotationForBusiness(quotation.id, activeBusinessId)
                    ?: error("Quotation not found for the active business")
            }
            quotation.customerId?.let { customerId ->
                require(customerDao.getCustomerByBusiness(customerId, activeBusinessId) != null) {
                    "Quotation customer does not belong to the active business"
                }
            }
            val normalizedItems = items.mapIndexed { idx, item ->
                val qty = maxOf(0.0, item.quantity)
                val price = maxOf(0.0, item.unitPrice)
                val lineTotal = Formatters.roundCurrency(qty * price)
                item.copy(
                    id = 0,
                    quantity = qty,
                    unitPrice = price,
                    lineTotal = lineTotal,
                    sortOrder = idx
                )
            }
            val subtotal = Formatters.roundCurrency(normalizedItems.sumOf { it.lineTotal })
            val discount = maxOf(0.0, Formatters.roundCurrency(quotation.discount))
            val grandTotal = maxOf(0.0, Formatters.roundCurrency(subtotal - discount))

            val assignedQuotationNumber = if (quotation.id == 0L && quotation.quotationNumber.isBlank()) {
                val year = Formatters.epochMillisToLocalDate(quotation.quotationDateMillis).year
                val prefix = "QTN-$year-"
                val highest = quotationDao.getQuotationsForBusiness(activeBusinessId).filter { it.quotationNumber.startsWith(prefix) }.mapNotNull {
                    Regex("(\\d+)$").find(it.quotationNumber)?.groupValues?.get(1)?.toLongOrNull()
                }.maxOrNull() ?: 0L
                "QTN-$year-${(highest + 1L).toString().padStart(4, '0')}"
            } else quotation.quotationNumber

            val prepared = quotation.copy(
                businessId = activeBusinessId,
                quotationNumber = assignedQuotationNumber,
                subtotal = subtotal,
                discount = discount,
                grandTotal = grandTotal,
                createdAt = if (quotation.id == 0L) now else quotation.createdAt,
                updatedAt = now,
                syncStatus = SyncStatus.LOCAL_PENDING
            )

            val savedId = if (quotation.id == 0L) {
                quotationDao.insertQuotation(prepared)
            } else {
                quotationDao.updateQuotation(prepared)
                quotationDao.deleteItemsForQuotationBusiness(quotation.id, activeBusinessId)
                quotation.id
            }

            quotationDao.insertItems(normalizedItems.map { it.copy(quotationId = savedId, businessId = activeBusinessId) })
            savedId
        }
    }

    suspend fun deleteQuotation(quotationId: Long) {
        val activeId = preferences.preferencesFlow.first().activeBusinessId
        if (quotationDao.getQuotationForBusiness(quotationId, activeId) != null) {
            quotationDao.deleteQuotationForBusiness(quotationId, activeId)
        }
    }

    // --- Employees ---
    val allEmployees: Flow<List<EmployeeEntity>> = preferences.preferencesFlow.flatMapLatest { employeeDao.observeEmployeesForBusiness(it.activeBusinessId) }

    fun observeEmployee(id: Long): Flow<EmployeeEntity?> = preferences.preferencesFlow.flatMapLatest { employeeDao.observeEmployeeForBusiness(id, it.activeBusinessId) }

    suspend fun saveEmployee(employee: EmployeeEntity): Long {
        val now = System.currentTimeMillis()
        val activeId = preferences.preferencesFlow.first().activeBusinessId
        return if (employee.id == 0L) {
            employeeDao.insertEmployee(
                employee.copy(
                    businessId = activeId,
                    dailyWage = maxOf(0.0, Formatters.roundCurrency(employee.dailyWage)),
                    monthlySalary = maxOf(0.0, Formatters.roundCurrency(employee.monthlySalary)),
                    createdAt = now,
                    updatedAt = now,
                    syncStatus = SyncStatus.LOCAL_PENDING
                )
            )
        } else {
            employeeDao.getEmployeeForBusiness(employee.id, activeId) ?: error("Employee not found for the active business")
            employeeDao.updateEmployee(
                employee.copy(
                    businessId = activeId,
                    dailyWage = maxOf(0.0, Formatters.roundCurrency(employee.dailyWage)),
                    monthlySalary = maxOf(0.0, Formatters.roundCurrency(employee.monthlySalary)),
                    updatedAt = now,
                    syncStatus = SyncStatus.LOCAL_PENDING
                )
            )
            employee.id
        }
    }

    suspend fun deleteEmployee(employeeId: Long) {
        val activeId = preferences.preferencesFlow.first().activeBusinessId
        db.withTransaction {
            val entries = attendanceDao.getAttendanceForBusiness(activeId).filter { it.employeeId == employeeId }
            entries.forEach { financeDao.deleteAutoLinkedAttendanceForBusiness(it.id, activeId) }
            employeeDao.deleteEmployeeForBusiness(employeeId, activeId)
        }
    }

    // --- Attendance & Payroll ---
    val allAttendance: Flow<List<AttendanceEntity>> = preferences.preferencesFlow.flatMapLatest { attendanceDao.observeAttendanceForBusiness(it.activeBusinessId) }

    fun observeAttendanceByDate(workDateIso: String): Flow<List<AttendanceEntity>> =
        preferences.preferencesFlow.flatMapLatest { attendanceDao.observeAttendanceDateForBusiness(it.activeBusinessId, workDateIso) }

    fun observeAttendanceByMonth(year: Int, month: Int): Flow<List<AttendanceEntity>> =
        preferences.preferencesFlow.flatMapLatest { attendanceDao.observeAttendanceMonthForBusiness(it.activeBusinessId, year, month) }

    fun observeEmployeeMonthlyAttendance(
        employeeId: Long,
        year: Int,
        month: Int
    ): Flow<List<AttendanceEntity>> =
        preferences.preferencesFlow.flatMapLatest { attendanceDao.observeEmployeeMonthForBusiness(it.activeBusinessId, employeeId, year, month) }

    fun observeEmployeeAttendance(employeeId: Long): Flow<List<AttendanceEntity>> =
        preferences.preferencesFlow.flatMapLatest { attendanceDao.observeEmployeeAttendanceForBusiness(it.activeBusinessId, employeeId) }

    suspend fun getAttendanceById(id: Long): AttendanceEntity? = attendanceDao.getAttendanceForBusiness(id, preferences.preferencesFlow.first().activeBusinessId)

    suspend fun getAttendanceByEmployeeAndDate(employeeId: Long, workDateIso: String): AttendanceEntity? =
        attendanceDao.getAttendanceForEmployeeDate(preferences.preferencesFlow.first().activeBusinessId, employeeId, workDateIso)

    suspend fun saveAttendance(
        id: Long = 0L,
        employee: EmployeeEntity,
        workDateMillis: Long,
        dailyWageInput: Double,
        status: String,
        otAmount: Double,
        advanceAmount: Double,
        paymentAmount: Double,
        notes: String
    ): Result<Long> = runCatching {
        require(dailyWageInput >= 0.0) { "Daily wage cannot be negative" }
        require(otAmount >= 0.0) { "OT amount cannot be negative" }
        require(advanceAmount >= 0.0) { "Advance amount cannot be negative" }
        require(paymentAmount >= 0.0) { "Payment amount cannot be negative" }

        val localDate = Formatters.epochMillisToLocalDate(workDateMillis)
        val dateIso = Formatters.toIsoDate(workDateMillis)
        val activeId = preferences.preferencesFlow.first().activeBusinessId
        require(employeeDao.getEmployeeForBusiness(employee.id, activeId) != null) { "Employee not found for the active business" }
        val existingForDate = attendanceDao.getAttendanceForEmployeeDate(activeId, employee.id, dateIso)

        if (id == 0L && existingForDate != null) {
            error("Attendance for ${employee.name} on ${Formatters.formatLocalDate(localDate)} already exists. Edit the existing record instead.")
        }
        if (id > 0L && existingForDate != null && existingForDate.id != id) {
            error("Another attendance entry already exists for ${employee.name} on ${Formatters.formatLocalDate(localDate)}.")
        }

        val dailyWage = Formatters.roundCurrency(dailyWageInput)
        val earnedWage = when (status) {
            AttendanceStatus.FULL_DAY -> dailyWage
            AttendanceStatus.HALF_DAY -> Formatters.roundCurrency(dailyWage * 0.5)
            else -> 0.0
        }
        val safeOt = Formatters.roundCurrency(otAmount)
        val grossEarnings = Formatters.roundCurrency(earnedWage + safeOt)
        val safeAdvance = Formatters.roundCurrency(advanceAmount)
        val safePayment = Formatters.roundCurrency(paymentAmount)
        val remainingBalance = Formatters.roundCurrency(grossEarnings - safeAdvance - safePayment)
        val now = System.currentTimeMillis()

        db.withTransaction {
            val savedId = if (id == 0L) {
                attendanceDao.insertAttendance(
                    AttendanceEntity(
                        businessId = activeId,
                        employeeId = employee.id,
                        employeeNameSnapshot = employee.name,
                        workDateIso = dateIso,
                        workDateMillis = workDateMillis,
                        year = localDate.year,
                        month = localDate.monthValue,
                        dailyWage = dailyWage,
                        status = status,
                        earnedWage = earnedWage,
                        otAmount = safeOt,
                        grossEarnings = grossEarnings,
                        advanceAmount = safeAdvance,
                        paymentAmount = safePayment,
                        remainingBalance = remainingBalance,
                        notes = notes.trim(),
                        createdAt = now,
                        updatedAt = now
                    )
                )
            } else {
                val previous = attendanceDao.getAttendanceForBusiness(id, activeId) ?: error("Attendance record not found for the active business")
                attendanceDao.updateAttendance(
                    previous.copy(
                        employeeId = employee.id,
                        employeeNameSnapshot = employee.name,
                        workDateIso = dateIso,
                        workDateMillis = workDateMillis,
                        year = localDate.year,
                        month = localDate.monthValue,
                        dailyWage = dailyWage,
                        status = status,
                        earnedWage = earnedWage,
                        otAmount = safeOt,
                        grossEarnings = grossEarnings,
                        advanceAmount = safeAdvance,
                        paymentAmount = safePayment,
                        remainingBalance = remainingBalance,
                        notes = notes.trim(),
                        updatedAt = now,
                        syncStatus = SyncStatus.LOCAL_PENDING
                    )
                )
                id
            }

            syncAttendanceOutflowToFinance(
                attendanceId = savedId,
                employeeName = employee.name,
                workDateMillis = workDateMillis,
                year = localDate.year,
                month = localDate.monthValue,
                advanceAmount = safeAdvance,
                paymentAmount = safePayment,
                notes = notes.trim()
            )
            savedId
        }
    }

    suspend fun recordQuickAdvance(
        employee: EmployeeEntity,
        workDateMillis: Long,
        advanceToAdd: Double,
        notes: String
    ): Result<Long> = runCatching {
        require(advanceToAdd > 0.0) { "Advance amount must be greater than zero" }
        val dateIso = Formatters.toIsoDate(workDateMillis)
        val existing = attendanceDao.getAttendanceForEmployeeDate(preferences.preferencesFlow.first().activeBusinessId, employee.id, dateIso)
        if (existing != null) {
            val newAdvance = Formatters.roundCurrency(existing.advanceAmount + advanceToAdd)
            val combinedNotes = listOf(existing.notes, notes.trim())
                .filter { it.isNotBlank() }
                .joinToString(" | ")
            saveAttendance(
                id = existing.id,
                employee = employee,
                workDateMillis = workDateMillis,
                dailyWageInput = existing.dailyWage,
                status = existing.status,
                otAmount = existing.otAmount,
                advanceAmount = newAdvance,
                paymentAmount = existing.paymentAmount,
                notes = combinedNotes
            ).getOrThrow()
        } else {
            saveAttendance(
                id = 0L,
                employee = employee,
                workDateMillis = workDateMillis,
                dailyWageInput = employee.dailyWage,
                status = AttendanceStatus.FULL_DAY,
                otAmount = 0.0,
                advanceAmount = advanceToAdd,
                paymentAmount = 0.0,
                notes = notes.ifBlank { "Advance recorded" }
            ).getOrThrow()
        }
    }

    private suspend fun syncAttendanceOutflowToFinance(
        attendanceId: Long,
        employeeName: String,
        workDateMillis: Long,
        year: Int,
        month: Int,
        advanceAmount: Double,
        paymentAmount: Double,
        notes: String
    ) {
        val totalPaidOut = Formatters.roundCurrency(advanceAmount + paymentAmount)
        val activeId = preferences.preferencesFlow.first().activeBusinessId
        val existingTx = financeDao.getLinkedAttendanceTxForBusiness(attendanceId, activeId)
        if (totalPaidOut > 0.0) {
            val category = if (advanceAmount > 0.0 && paymentAmount == 0.0) {
                "Employee Advance"
            } else {
                "Payroll & Advances"
            }
            val desc = buildString {
                append("$employeeName (")
                val parts = mutableListOf<String>()
                if (advanceAmount > 0.0) parts += "Advance: ${Formatters.formatCurrency(advanceAmount)}"
                if (paymentAmount > 0.0) parts += "Wage Paid: ${Formatters.formatCurrency(paymentAmount)}"
                append(parts.joinToString(", "))
                append(")")
            }
            val tx = FinanceTransactionEntity(
                id = existingTx?.id ?: 0L,
                businessId = activeId,
                type = FinanceType.EXPENSE,
                category = category,
                transactionDateMillis = workDateMillis,
                year = year,
                month = month,
                amount = totalPaidOut,
                description = desc,
                paymentMethod = "Cash",
                notes = notes,
                linkedAttendanceId = attendanceId,
                isAutoLinked = true,
                createdAt = existingTx?.createdAt ?: System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            if (existingTx == null) {
                financeDao.insertTransaction(tx)
            } else {
                financeDao.updateTransaction(tx)
            }
        } else if (existingTx != null) {
            financeDao.deleteTransactionForBusiness(existingTx.id, activeId)
        }
    }

    suspend fun deleteAttendance(attendanceId: Long) {
        db.withTransaction {
            val activeId = preferences.preferencesFlow.first().activeBusinessId
            financeDao.deleteAutoLinkedAttendanceForBusiness(attendanceId, activeId)
            attendanceDao.deleteAttendanceForBusiness(attendanceId, activeId)
        }
    }

    // --- Balance sheet position records ---
    val allFinancialPositionItems: Flow<List<FinancialPositionItemEntity>> = preferences.preferencesFlow.flatMapLatest { financialPositionDao.observeForBusiness(it.activeBusinessId) }

    suspend fun saveFinancialPositionItem(item: FinancialPositionItemEntity): Result<Long> = runCatching {
        require(item.type in setOf("CASH", "ASSET", "LIABILITY", "EQUITY")) { "Invalid balance sheet category." }
        require(item.name.isNotBlank()) { "Enter a name or description." }
        require(item.amount > 0.0) { "Amount must be greater than zero." }
        val activeId = preferences.preferencesFlow.first().activeBusinessId
        val prepared = item.copy(businessId = activeId, name = item.name.trim(), amount = Formatters.roundCurrency(item.amount), notes = item.notes.trim(), updatedAt = System.currentTimeMillis())
        if (prepared.id == 0L) financialPositionDao.insert(prepared) else {
            financialPositionDao.getItemForBusiness(prepared.id, activeId)
                ?: error("Financial record not found for the active business")
            financialPositionDao.update(prepared)
            prepared.id
        }
    }

    suspend fun deleteFinancialPositionItem(id: Long) {
        val activeId = preferences.preferencesFlow.first().activeBusinessId
        if (financialPositionDao.getItemForBusiness(id, activeId) != null) financialPositionDao.deleteForBusiness(id, activeId)
    }

    // --- Finance (Income & Expenses) ---
    val allFinanceTransactions: Flow<List<FinanceTransactionEntity>> =
        preferences.preferencesFlow.flatMapLatest { financeDao.observeTransactionsForBusiness(it.activeBusinessId) }

    suspend fun saveFinanceTransaction(tx: FinanceTransactionEntity): Result<Long> = runCatching {
        require(tx.amount > 0.0) { "Amount must be greater than zero" }
        require(tx.description.isNotBlank()) { "Description is required" }
        val activeId = preferences.preferencesFlow.first().activeBusinessId
        if (tx.id > 0L) {
            financeDao.getTransactionForBusiness(tx.id, activeId)
                ?: error("Finance record not found for the active business")
        }
        tx.linkedInvoiceId?.let { linkedId ->
            invoiceDao.getInvoiceForBusiness(linkedId, activeId)
                ?: error("Linked invoice does not belong to the active business")
        }
        tx.linkedAttendanceId?.let { linkedId ->
            attendanceDao.getAttendanceForBusiness(linkedId, activeId)
                ?: error("Linked attendance does not belong to the active business")
        }
        tx.linkedInvoicePaymentId?.let { paymentId ->
            val linkedInvoiceId = tx.linkedInvoiceId ?: error("Invoice payment link requires an invoice")
            val linkedInvoice = invoiceDao.getInvoiceForBusiness(linkedInvoiceId, activeId)
                ?: error("Linked invoice does not belong to the active business")
            require(linkedInvoice.payments.any { it.id == paymentId }) {
                "Linked payment does not belong to the active business"
            }
        }
        val localDate = Formatters.epochMillisToLocalDate(tx.transactionDateMillis)
        val now = System.currentTimeMillis()
        val prepared = tx.copy(
            businessId = activeId,
            year = localDate.year,
            month = localDate.monthValue,
            amount = Formatters.roundCurrency(tx.amount),
            description = tx.description.trim(),
            category = tx.category.ifBlank { if (tx.type == FinanceType.INCOME) "Project Income" else "General Expense" },
            paymentMethod = tx.paymentMethod.ifBlank { "Cash" },
            notes = tx.notes.trim(),
            createdAt = if (tx.id == 0L) now else tx.createdAt,
            updatedAt = now,
            syncStatus = SyncStatus.LOCAL_PENDING
        )
        if (tx.id == 0L) {
            financeDao.insertTransaction(prepared)
        } else {
            financeDao.updateTransaction(prepared)
            tx.id
        }
    }

    suspend fun deleteFinanceTransaction(tx: FinanceTransactionEntity) {
        val activeId = preferences.preferencesFlow.first().activeBusinessId
        if (financeDao.getTransactionForBusiness(tx.id, activeId) != null) {
            financeDao.deleteTransactionForBusiness(tx.id, activeId)
        }
    }


    // --- Bank account ledger and statement reconciliation ---
    val allBankAccounts: Flow<List<BankAccountEntity>> =
        preferences.preferencesFlow.flatMapLatest { db.bankLedgerDao().observeAccounts(it.activeBusinessId) }

    val allBankTransactions: Flow<List<BankLedgerTransactionEntity>> =
        preferences.preferencesFlow.flatMapLatest { db.bankLedgerDao().observeAllTransactions(it.activeBusinessId) }

    val allBankStatementLines: Flow<List<BankStatementLineEntity>> =
        preferences.preferencesFlow.flatMapLatest { db.bankLedgerDao().observeAllStatementLines(it.activeBusinessId) }

    val allBankReconciliations: Flow<List<BankReconciliationEntity>> =
        preferences.preferencesFlow.flatMapLatest { db.bankLedgerDao().observeAllReconciliations(it.activeBusinessId) }

    suspend fun saveBankAccount(account: BankAccountEntity): Result<Long> = runCatching {
        require(account.bankName.isNotBlank() && account.accountName.isNotBlank()) { "Bank and account names are required." }
        require(account.currencyCode in setOf("LKR", "USD", "INR")) { "Unsupported bank account currency." }
        require(account.openingBalance.isFinite()) { "Opening balance must be a valid amount." }
        val activeId = preferences.preferencesFlow.first().activeBusinessId
        val now = System.currentTimeMillis()
        val dao = db.bankLedgerDao()
        val prepared = account.copy(
            businessId = activeId,
            bankName = account.bankName.trim(),
            accountName = account.accountName.trim(),
            maskedAccountNumber = account.maskedAccountNumber.trim().let { raw ->
                val digits = raw.filter { it.isDigit() }
                if (digits.length > 4) "****" + digits.takeLast(4) else raw
            },
            branch = account.branch.trim(),
            openingBalance = Formatters.roundCurrency(account.openingBalance),
            updatedAt = now
        )
        if (prepared.id == 0L) dao.insertAccount(prepared) else {
            dao.getAccount(prepared.id, activeId) ?: error("Bank account not found for the active business.")
            dao.updateAccount(prepared)
            prepared.id
        }
    }

    suspend fun recordBankTransaction(transaction: BankLedgerTransactionEntity): Result<Long> = runCatching {
        require(transaction.direction in setOf(BankLedgerDirection.CREDIT, BankLedgerDirection.DEBIT)) { "Invalid bank transaction direction." }
        require(transaction.amount.isFinite() && transaction.amount > 0.0) { "Bank transaction amount must be positive and valid." }
        require(transaction.description.isNotBlank()) { "Bank transaction description is required." }
        val activeId = preferences.preferencesFlow.first().activeBusinessId
        val dao = db.bankLedgerDao()
        val account = dao.getAccount(transaction.bankAccountId, activeId)
            ?: error("Bank account does not belong to the active business.")
        require(account.isActive) { "This bank account is inactive." }
        require(transaction.transactionDateMillis >= account.openingBalanceDateMillis) { "Transaction date cannot be earlier than the account opening balance date." }
        dao.insertTransaction(transaction.copy(
            businessId = activeId,
            amount = Formatters.roundCurrency(transaction.amount),
            reference = transaction.reference.trim(),
            description = transaction.description.trim()
        ))
    }

    suspend fun importBankStatementLines(accountId: Long, lines: List<BankStatementLineEntity>): Result<Int> = runCatching {
        require(lines.isNotEmpty()) { "The statement has no transaction rows." }
        val activeId = preferences.preferencesFlow.first().activeBusinessId
        val dao = db.bankLedgerDao()
        dao.getAccount(accountId, activeId) ?: error("Bank account not found for the active business.")
        val normalized = lines.map { line ->
            require(line.externalLineKey.isNotBlank() && line.description.isNotBlank()) { "Every statement row needs a description and unique row key." }
            require(line.debit.isFinite() && line.credit.isFinite() && line.debit >= 0.0 && line.credit >= 0.0) { "Statement amounts must be valid non-negative values." }
            require((line.debit > 0.0) xor (line.credit > 0.0)) { "Each statement row must contain either a debit or a credit, not both." }
            line.copy(id = 0, businessId = activeId, bankAccountId = accountId, externalLineKey = line.externalLineKey.trim())
        }
        require(normalized.map { it.externalLineKey }.distinct().size == normalized.size) { "Duplicate row keys found in this statement." }
        dao.insertStatementLines(normalized)
        normalized.size
    }

    suspend fun matchBankStatementLine(lineId: Long, transactionId: Long): Result<Unit> = runCatching {
        db.withTransaction {
            val activeId = preferences.preferencesFlow.first().activeBusinessId
        val dao = db.bankLedgerDao()
        val line = dao.getStatementLine(lineId, activeId)
            ?: error("Statement row not found for the active business.")
        require(line.matchedBankTransactionId == null) { "This statement row is already matched." }
        val tx = dao.getTransaction(transactionId, activeId, line.bankAccountId)
            ?: error("Bank transaction does not belong to the same business and account.")
        require(dao.getStatementLines(activeId, line.bankAccountId).none {
            it.id != line.id && it.matchedBankTransactionId == transactionId
        }) { "This ledger transaction is already matched to another statement row." }
        val statementAmount = if (line.credit > 0.0) line.credit else line.debit
        val expectedDirection = if (line.credit > 0.0) BankLedgerDirection.CREDIT else BankLedgerDirection.DEBIT
        require(tx.direction == expectedDirection && kotlin.math.abs(tx.amount - statementAmount) < 0.005) {
            "Statement row and ledger transaction amounts or directions do not match."
        }
            dao.updateStatementLine(line.copy(matchedBankTransactionId = transactionId))
        }
    }

    suspend fun unmatchBankStatementLine(lineId: Long): Result<Unit> = runCatching {
        db.withTransaction {
            val activeId = preferences.preferencesFlow.first().activeBusinessId
            val dao = db.bankLedgerDao()
            val line = dao.getStatementLine(lineId, activeId)
                ?: error("Statement row not found for the active business.")
            val transactionId = line.matchedBankTransactionId
                ?: error("This statement row is not currently matched.")
            require(dao.getTransaction(transactionId, activeId, line.bankAccountId) != null) {
                "The matched ledger transaction is no longer available."
            }
            val changed = dao.unmatchStatementLine(line.id, activeId, transactionId)
            require(changed == 1) { "The match changed before it could be undone. Refresh and try again." }
        }
    }

    suspend fun createBankReconciliation(accountId: Long, statementEndMillis: Long, statementClosingBalance: Double): Result<Long> = runCatching {
        db.withTransaction {
            require(statementClosingBalance.isFinite()) { "Statement closing balance must be valid." }
        val activeId = preferences.preferencesFlow.first().activeBusinessId
        val dao = db.bankLedgerDao()
        val account = dao.getAccount(accountId, activeId) ?: error("Bank account not found for the active business.")
        require(statementEndMillis >= account.openingBalanceDateMillis) { "Statement end date cannot be earlier than the account opening balance date." }
        val transactions = dao.getTransactionsUntil(activeId, accountId, statementEndMillis)
        val bookBalance = Formatters.roundCurrency(account.openingBalance + transactions.sumOf {
            if (it.direction == BankLedgerDirection.CREDIT) it.amount else -it.amount
        })
        val statementBalance = Formatters.roundCurrency(statementClosingBalance)
        val difference = Formatters.roundCurrency(statementBalance - bookBalance)
        val unmatched = dao.getStatementLines(activeId, accountId).filter {
            it.transactionDateMillis <= statementEndMillis && it.matchedBankTransactionId == null
        }
        require(unmatched.isEmpty()) { "Match or review every imported statement row before closing reconciliation." }
        val closed = kotlin.math.abs(difference) < 0.005
        val existing = dao.getReconciliation(activeId, account.id, statementEndMillis)
        if (existing != null) {
            require(existing.status != "CLOSED") { "This statement period has already been reconciled and closed." }
            dao.updateReconciliation(existing.copy(
                statementClosingBalance = statementBalance,
                bookBalance = bookBalance,
                difference = difference,
                status = if (closed) "CLOSED" else "OPEN",
                completedAtMillis = if (closed) System.currentTimeMillis() else null
            ))
            existing.id
        } else {
            dao.insertReconciliation(BankReconciliationEntity(
                businessId = activeId,
                bankAccountId = account.id,
                statementEndMillis = statementEndMillis,
                statementClosingBalance = statementBalance,
                bookBalance = bookBalance,
                difference = difference,
                status = if (closed) "CLOSED" else "OPEN",
                completedAtMillis = if (closed) System.currentTimeMillis() else null
            ))
            }
        }
    }

    // --- Inventory, projects, suppliers, purchases and reminders ---
    val allInventoryItems: Flow<List<InventoryItemEntity>> = preferences.preferencesFlow.flatMapLatest { operationsDao.observeInventoryForBusiness(it.activeBusinessId) }
    val allSuppliers: Flow<List<SupplierEntity>> = preferences.preferencesFlow.flatMapLatest { operationsDao.observeSuppliersForBusiness(it.activeBusinessId) }
    val allProjects: Flow<List<ProjectEntity>> = preferences.preferencesFlow.flatMapLatest { operationsDao.observeProjectsForBusiness(it.activeBusinessId) }
    val allProjectCosts: Flow<List<ProjectCostEntity>> = preferences.preferencesFlow.flatMapLatest { operationsDao.observeProjectCostsForBusiness(it.activeBusinessId) }
    val allPurchases: Flow<List<PurchaseEntity>> = preferences.preferencesFlow.flatMapLatest { operationsDao.observePurchasesForBusiness(it.activeBusinessId) }
    val allInventoryMovements: Flow<List<InventoryMovementEntity>> = preferences.preferencesFlow.flatMapLatest { operationsDao.observeInventoryMovementsForBusiness(it.activeBusinessId) }
    val allPurchaseOrders: Flow<List<PurchaseOrderEntity>> = preferences.preferencesFlow.flatMapLatest { operationsDao.observePurchaseOrdersForBusiness(it.activeBusinessId) }
    val allGoodsReceipts: Flow<List<GoodsReceiptEntity>> = preferences.preferencesFlow.flatMapLatest { operationsDao.observeGoodsReceiptsForBusiness(it.activeBusinessId) }
    val allSupplierReturns: Flow<List<SupplierReturnEntity>> = preferences.preferencesFlow.flatMapLatest { operationsDao.observeSupplierReturnsForBusiness(it.activeBusinessId) }
    val allPurchaseOrderItems: Flow<List<PurchaseOrderItemEntity>> = preferences.preferencesFlow.flatMapLatest { operationsDao.observePurchaseOrderItemsForBusiness(it.activeBusinessId) }
    val allGoodsReceiptItems: Flow<List<GoodsReceiptItemEntity>> = preferences.preferencesFlow.flatMapLatest { operationsDao.observeGoodsReceiptItemsForBusiness(it.activeBusinessId) }
    val allSupplierReturnItems: Flow<List<SupplierReturnItemEntity>> = preferences.preferencesFlow.flatMapLatest { operationsDao.observeSupplierReturnItemsForBusiness(it.activeBusinessId) }
    val allBusinessReminders: Flow<List<BusinessReminderEntity>> = preferences.preferencesFlow.flatMapLatest { operationsDao.observeRemindersForBusiness(it.activeBusinessId) }

    val allAssets: Flow<List<AssetEntity>> = preferences.preferencesFlow.flatMapLatest {
        operationsDao.observeAssetsForBusiness(it.activeBusinessId)
    }

    suspend fun savePurchaseOrder(order: PurchaseOrderEntity, items: List<PurchaseOrderItemEntity>): Result<Long> = runCatching {
        db.withTransaction {
            val activeId = preferences.preferencesFlow.first().activeBusinessId
            require(items.isNotEmpty()) { "A purchase order must contain at least one item." }
            require(order.discount.isFinite() && order.discount >= 0.0 && order.tax.isFinite() && order.tax >= 0.0) {
                "Discount and tax must be valid non-negative amounts."
            }
            require(items.all { it.description.isNotBlank() && it.quantity.isFinite() && it.quantity > 0.0 && it.unitCost.isFinite() && it.unitCost >= 0.0 && it.lineTotal.isFinite() && it.lineTotal >= 0.0 }) {
                "Purchase order items need descriptions, positive quantities and valid costs."
            }
            require(items.all { kotlin.math.abs(it.quantity * it.unitCost - it.lineTotal) <= 0.01 }) {
                "Each purchase order line total must equal quantity multiplied by unit cost."
            }
            val subtotal = items.sumOf { it.lineTotal }
            require(order.discount <= subtotal) { "Purchase order discount cannot exceed subtotal." }
            val total = subtotal - order.discount + order.tax
            require(total.isFinite() && kotlin.math.abs(total - order.totalAmount) <= 0.01) {
                "Purchase order total must equal subtotal minus discount plus tax."
            }
            order.supplierId?.let { supplierId ->
                require(operationsDao.getSupplierForBusiness(supplierId, activeId) != null) {
                    "Supplier not found for the active business."
                }
            }
            items.forEach { line ->
                line.inventoryItemId?.let { inventoryId ->
                    require(operationsDao.getInventoryItemForBusiness(inventoryId, activeId) != null) {
                        "Purchase order item inventory does not belong to the active business."
                    }
                }
            }
            val now = System.currentTimeMillis()
            val existing = if (order.id > 0L) operationsDao.getPurchaseOrderForBusiness(order.id, activeId) else null
            if (order.id > 0L) require(existing != null) { "Purchase order not found for the active business." }
            if (existing != null) {
                require(existing.status == PurchaseOrderStatus.DRAFT) { "Only draft purchase orders can be edited." }
                require(operationsDao.getGoodsReceiptsForBusiness(activeId).none { it.purchaseOrderId == existing.id && it.status == GoodsReceiptStatus.POSTED }) {
                    "A purchase order with posted receipts cannot be edited."
                }
            }
            val number = order.orderNumber.trim().ifBlank {
                existing?.orderNumber ?: run {
                    val year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
                    val prefix = "PO-$year-"
                    val next = operationsDao.getPurchaseOrdersForBusiness(activeId)
                        .mapNotNull { row -> row.orderNumber.removePrefix(prefix).takeIf { row.orderNumber.startsWith(prefix) }?.toIntOrNull() }
                        .maxOrNull()?.plus(1) ?: 1
                    prefix + next.toString().padStart(5, '0')
                }
            }
            val duplicate = operationsDao.findPurchaseOrderNumber(activeId, number)
            require(duplicate == null || duplicate.id == order.id) { "Purchase order number already exists in this business." }
            val normalized = order.copy(
                businessId = activeId, orderNumber = number, status = existing?.status ?: PurchaseOrderStatus.DRAFT,
                subtotal = subtotal, totalAmount = total, createdAtMillis = existing?.createdAtMillis ?: now, updatedAtMillis = now
            )
            val savedId = if (existing == null) {
                operationsDao.insertPurchaseOrder(normalized.copy(id = 0))
            } else {
                operationsDao.updatePurchaseOrder(normalized.copy(id = existing.id))
                operationsDao.deletePurchaseOrderItemsForBusiness(existing.id, activeId)
                existing.id
            }
            val normalizedItems = items.map { it.copy(id = 0, businessId = activeId, purchaseOrderId = savedId) }
            operationsDao.insertPurchaseOrderItems(normalizedItems)
            savedId
        }
    }

    suspend fun transitionPurchaseOrder(id: Long, nextStatus: String): Result<Unit> = runCatching {
        db.withTransaction {
            val activeId = preferences.preferencesFlow.first().activeBusinessId
            val order = operationsDao.getPurchaseOrderForBusiness(id, activeId)
                ?: error("Purchase order not found for the active business.")
            val receipts = operationsDao.getGoodsReceiptsForBusiness(activeId).filter {
                it.purchaseOrderId == id && it.status == GoodsReceiptStatus.POSTED
            }
            val allowed = when (order.status) {
                PurchaseOrderStatus.DRAFT -> setOf(PurchaseOrderStatus.APPROVED, PurchaseOrderStatus.CANCELLED)
                PurchaseOrderStatus.APPROVED -> setOf(PurchaseOrderStatus.SENT, PurchaseOrderStatus.CANCELLED)
                PurchaseOrderStatus.SENT -> if (receipts.isEmpty()) setOf(PurchaseOrderStatus.CANCELLED) else emptySet()
                else -> emptySet()
            }
            require(nextStatus in allowed) { "This purchase order status change is not allowed." }
            val now = System.currentTimeMillis()
            operationsDao.updatePurchaseOrder(order.copy(
                status = nextStatus,
                approvedAtMillis = if (nextStatus == PurchaseOrderStatus.APPROVED) now else order.approvedAtMillis,
                sentAtMillis = if (nextStatus == PurchaseOrderStatus.SENT) now else order.sentAtMillis,
                updatedAtMillis = now
            ))
        }
    }

    suspend fun postGoodsReceipt(receipt: GoodsReceiptEntity, items: List<GoodsReceiptItemEntity>): Result<Long> = runCatching {
        db.withTransaction {
            val activeId = preferences.preferencesFlow.first().activeBusinessId
            require(items.isNotEmpty()) { "A goods receipt must contain at least one item." }
            val order = operationsDao.getPurchaseOrderForBusiness(receipt.purchaseOrderId, activeId)
                ?: error("Purchase order not found for the active business.")
            require(order.status == PurchaseOrderStatus.SENT || order.status == PurchaseOrderStatus.APPROVED || order.status == PurchaseOrderStatus.PARTIALLY_RECEIVED) {
                "Only approved or sent purchase orders can receive goods."
            }
            receipt.supplierId?.let { supplierId ->
                require(operationsDao.getSupplierForBusiness(supplierId, activeId) != null && supplierId == order.supplierId) {
                    "Goods receipt supplier does not match the purchase order."
                }
            }
            val orderItems = operationsDao.getItemsForPurchaseOrderBusiness(order.id, activeId).associateBy { it.id }
            require(orderItems.isNotEmpty()) { "Purchase order has no item lines." }
            require(items.map { it.purchaseOrderItemId }.distinct().size == items.size) { "A purchase order item can appear only once in a goods receipt." }
            val existingReceipts = operationsDao.getGoodsReceiptsForBusiness(activeId)
                .filter { it.purchaseOrderId == order.id && it.status == GoodsReceiptStatus.POSTED }
            val existingReceiptIds = existingReceipts.map { it.id }.toSet()
            val alreadyAccepted = operationsDao.getGoodsReceiptItemsForBusiness(activeId)
                .filter { it.goodsReceiptId in existingReceiptIds }
                .groupBy { it.purchaseOrderItemId }
                .mapValues { (_, rows) -> rows.sumOf { it.acceptedQuantity } }
            val normalizedItems = items.map { line ->
                val orderLine = orderItems[line.purchaseOrderItemId]
                    ?: error("Goods receipt item does not belong to this purchase order.")
                require(line.acceptedQuantity.isFinite() && line.acceptedQuantity >= 0.0 &&
                    line.rejectedQuantity.isFinite() && line.rejectedQuantity >= 0.0 &&
                    line.unitCost.isFinite() && line.unitCost >= 0.0 &&
                    line.acceptedQuantity + line.rejectedQuantity > 0.0) {
                    "Received and rejected quantities and unit cost must be valid."
                }
                val remaining = (orderLine.quantity - (alreadyAccepted[orderLine.id] ?: 0.0)).coerceAtLeast(0.0)
                require(line.acceptedQuantity + line.rejectedQuantity <= remaining + 0.0000001) {
                    "Total received and rejected quantity exceeds the remaining quantity on the purchase order."
                }
                require(line.inventoryItemId == orderLine.inventoryItemId) {
                    "Goods receipt inventory item must match its purchase order line."
                }
                line.copy(id = 0, businessId = activeId, goodsReceiptId = 0)
            }
            val now = System.currentTimeMillis()
            val number = receipt.receiptNumber.trim().ifBlank {
                val year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
                val prefix = "GRN-$year-"
                val next = operationsDao.getGoodsReceiptsForBusiness(activeId)
                    .mapNotNull { row -> row.receiptNumber.removePrefix(prefix).takeIf { row.receiptNumber.startsWith(prefix) }?.toIntOrNull() }
                    .maxOrNull()?.plus(1) ?: 1
                prefix + next.toString().padStart(5, '0')
            }
            require(operationsDao.findGoodsReceiptNumber(activeId, number) == null) { "Goods receipt number already exists in this business." }
            val receiptId = operationsDao.insertGoodsReceipt(receipt.copy(
                id = 0, businessId = activeId, receiptNumber = number, status = GoodsReceiptStatus.POSTED,
                supplierId = receipt.supplierId ?: order.supplierId, postedAtMillis = now, createdAtMillis = now
            ))
            val savedItems = normalizedItems.map { it.copy(goodsReceiptId = receiptId) }
            operationsDao.insertGoodsReceiptItems(savedItems)
            savedItems.forEach { line ->
                val inventoryId = line.inventoryItemId ?: return@forEach
                if (line.acceptedQuantity <= 0.0) return@forEach
                val stock = operationsDao.getInventoryItemForBusiness(inventoryId, activeId)
                    ?: error("Goods receipt inventory item was not found.")
                val nextQty = stock.quantityOnHand + line.acceptedQuantity
                val nextCost = if (nextQty > 0.0) {
                    ((stock.quantityOnHand * stock.averageCost) + (line.acceptedQuantity * line.unitCost)) / nextQty
                } else line.unitCost
                operationsDao.updateInventoryItem(stock.copy(quantityOnHand = nextQty, averageCost = nextCost, updatedAt = now))
                operationsDao.insertInventoryMovement(InventoryMovementEntity(
                    businessId = activeId, inventoryItemId = inventoryId, movementType = InventoryMovementType.PURCHASE,
                    quantityChange = line.acceptedQuantity, unitCost = line.unitCost, movementDateMillis = now,
                    notes = "Goods receipt $number for purchase order ${order.orderNumber}"
                ))
            }
            val allReceiptItems = operationsDao.getGoodsReceiptItemsForBusiness(activeId)
                .filter { it.goodsReceiptId in (existingReceiptIds + receiptId) }
            val acceptedByLine = allReceiptItems.groupBy { it.purchaseOrderItemId }
                .mapValues { (_, rows) -> rows.sumOf { it.acceptedQuantity } }
            val allReceived = orderItems.values.all { line ->
                (acceptedByLine[line.id] ?: 0.0) + 0.0000001 >= line.quantity
            }
            val hasAcceptedGoods = acceptedByLine.values.any { it > 0.0 }
            val nextOrderStatus = when {
                allReceived -> PurchaseOrderStatus.RECEIVED
                hasAcceptedGoods -> PurchaseOrderStatus.PARTIALLY_RECEIVED
                else -> order.status
            }
            operationsDao.updatePurchaseOrder(order.copy(status = nextOrderStatus, updatedAtMillis = now))
            receiptId
        }
    }

    suspend fun postSupplierReturn(returnRecord: SupplierReturnEntity, items: List<SupplierReturnItemEntity>): Result<Long> = runCatching {
        db.withTransaction {
            val activeId = preferences.preferencesFlow.first().activeBusinessId
            require(items.isNotEmpty()) { "A supplier return must contain at least one item." }
            require(items.mapNotNull { it.inventoryItemId }.distinct().size == items.size) {
                "A stock item can appear only once in a supplier return."
            }
            require(items.all { it.description.isNotBlank() && it.quantity.isFinite() && it.quantity > 0.0 && it.unitCost.isFinite() && it.unitCost >= 0.0 && it.lineTotal.isFinite() && it.lineTotal >= 0.0 }) {
                "Supplier return items need descriptions, positive quantities and valid costs."
            }
            require(items.all { kotlin.math.abs(it.quantity * it.unitCost - it.lineTotal) <= 0.01 }) {
                "Each supplier return line total must equal quantity multiplied by unit cost."
            }
            val total = items.sumOf { it.lineTotal }
            require(total.isFinite() && kotlin.math.abs(total - returnRecord.totalAmount) <= 0.01) {
                "Supplier return total must match its item line totals."
            }
            returnRecord.supplierId?.let { supplierId ->
                require(operationsDao.getSupplierForBusiness(supplierId, activeId) != null) { "Supplier not found for the active business." }
            }
            returnRecord.purchaseOrderId?.let { orderId ->
                val linkedOrder = operationsDao.getPurchaseOrderForBusiness(orderId, activeId)
                    ?: error("Purchase order not found for the active business.")
                require(returnRecord.supplierId == null || linkedOrder.supplierId == null || returnRecord.supplierId == linkedOrder.supplierId) {
                    "Supplier return supplier does not match its purchase order."
                }
            }
            returnRecord.goodsReceiptId?.let { receiptId ->
                val receipt = operationsDao.getGoodsReceiptForBusiness(receiptId, activeId)
                    ?: error("Goods receipt not found for the active business.")
                require(receipt.status == GoodsReceiptStatus.POSTED) { "Only posted goods receipts can be returned." }
                require(returnRecord.purchaseOrderId == null || returnRecord.purchaseOrderId == receipt.purchaseOrderId) {
                    "Supplier return purchase order does not match its goods receipt."
                }
                require(returnRecord.supplierId == null || returnRecord.supplierId == receipt.supplierId) {
                    "Supplier return supplier does not match its goods receipt."
                }
                val receivedByInventory = operationsDao.getItemsForGoodsReceiptBusiness(receiptId, activeId)
                    .filter { it.inventoryItemId != null }
                    .groupBy { it.inventoryItemId!! }
                    .mapValues { (_, rows) -> rows.sumOf { it.acceptedQuantity } }
                val priorReturnIds = operationsDao.getSupplierReturnsForBusiness(activeId)
                    .filter { it.goodsReceiptId == receiptId && it.status == SupplierReturnStatus.POSTED }
                    .map { it.id }.toSet()
                val previouslyReturned = operationsDao.getSupplierReturnItemsForBusiness(activeId)
                    .filter { it.supplierReturnId in priorReturnIds && it.inventoryItemId != null }
                    .groupBy { it.inventoryItemId!! }
                    .mapValues { (_, rows) -> rows.sumOf { it.quantity } }
                items.forEach { line ->
                    val inventoryId = line.inventoryItemId ?: error("Supplier return requires an inventory item for each line.")
                    val availableToReturn = (receivedByInventory[inventoryId] ?: 0.0) - (previouslyReturned[inventoryId] ?: 0.0)
                    require(line.quantity <= availableToReturn + 0.0000001) {
                        "Supplier return quantity exceeds the accepted quantity on the selected goods receipt."
                    }
                }
            }
            val stockRows = items.map { line ->
                val inventoryId = line.inventoryItemId ?: error("Supplier return requires an inventory item for each line.")
                val stock = operationsDao.getInventoryItemForBusiness(inventoryId, activeId)
                    ?: error("Supplier return inventory item does not belong to the active business.")
                require(stock.quantityOnHand + 0.0000001 >= line.quantity) {
                    "Supplier return quantity exceeds available stock for ${stock.name}."
                }
                stock to line
            }
            val now = System.currentTimeMillis()
            val number = returnRecord.returnNumber.trim().ifBlank {
                val year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
                val prefix = "SR-$year-"
                val next = operationsDao.getSupplierReturnsForBusiness(activeId)
                    .mapNotNull { row -> row.returnNumber.removePrefix(prefix).takeIf { row.returnNumber.startsWith(prefix) }?.toIntOrNull() }
                    .maxOrNull()?.plus(1) ?: 1
                prefix + next.toString().padStart(5, '0')
            }
            require(operationsDao.findSupplierReturnNumber(activeId, number) == null) { "Supplier return number already exists in this business." }
            val returnId = operationsDao.insertSupplierReturn(returnRecord.copy(
                id = 0, businessId = activeId, returnNumber = number, status = SupplierReturnStatus.POSTED,
                totalAmount = total, postedAtMillis = now, createdAtMillis = now
            ))
            val savedItems = items.map { it.copy(id = 0, businessId = activeId, supplierReturnId = returnId) }
            operationsDao.insertSupplierReturnItems(savedItems)
            stockRows.forEach { (stock, line) ->
                operationsDao.updateInventoryItem(stock.copy(quantityOnHand = stock.quantityOnHand - line.quantity, updatedAt = now))
                operationsDao.insertInventoryMovement(InventoryMovementEntity(
                    businessId = activeId, inventoryItemId = stock.id, movementType = InventoryMovementType.SUPPLIER_RETURN,
                    quantityChange = -line.quantity, unitCost = line.unitCost, movementDateMillis = now,
                    notes = "Supplier return $number"
                ))
            }
            returnId
        }
    }

    suspend fun saveAsset(item: AssetEntity): Long {
        val activeId = preferences.preferencesFlow.first().activeBusinessId
        require(item.name.isNotBlank()) { "Asset name is required." }
        require(item.quantity > 0) { "Asset quantity must be greater than zero." }
        require(item.purchasePrice >= 0.0 && item.currentValue >= 0.0) { "Asset values cannot be negative." }
        val normalizedCode = item.assetCode.trim()
        if (normalizedCode.isNotEmpty()) {
            require(operationsDao.findAssetCodeConflict(normalizedCode, activeId, item.id) == null) {
                "Asset code already exists in the active business."
            }
        }
        return if (item.id == 0L) {
            operationsDao.insertAsset(item.copy(assetCode = normalizedCode, businessId = activeId, createdAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis()))
        } else {
            operationsDao.getAssetForBusiness(item.id, activeId)
                ?: error("Asset not found for the active business")
            operationsDao.updateAsset(item.copy(assetCode = normalizedCode, businessId = activeId, updatedAt = System.currentTimeMillis()))
            item.id
        }
    }

    suspend fun deleteAsset(id: Long) {
        val activeId = preferences.preferencesFlow.first().activeBusinessId
        operationsDao.deleteAssetForBusiness(id, activeId)
    }


    suspend fun saveInventoryItem(item: InventoryItemEntity): Long = db.withTransaction {
        val activeId = preferences.preferencesFlow.first().activeBusinessId
        require(item.name.isNotBlank()) { "Stock item name is required." }
        require(item.unit.isNotBlank()) { "Stock unit is required." }
        val normalizedBarcode = item.barcode.trim()
        if (normalizedBarcode.isNotBlank()) {
            val duplicate = operationsDao.getInventoryItemByBarcodeForBusiness(normalizedBarcode, activeId)
            require(duplicate == null || duplicate.id == item.id) { "This barcode is already assigned to another stock item in this business." }
        }
        require(item.quantityOnHand.isFinite() && item.quantityOnHand >= 0.0) { "Stock quantity must be a valid non-negative number." }
        require(item.reorderLevel.isFinite() && item.reorderLevel >= 0.0) { "Reorder level must be a valid non-negative number." }
        require(item.averageCost.isFinite() && item.salePrice.isFinite() && item.averageCost >= 0.0 && item.salePrice >= 0.0) { "Stock prices must be valid non-negative numbers." }
        val now = System.currentTimeMillis()
        if (item.id == 0L) {
            val id = operationsDao.insertInventoryItem(item.copy(
                businessId = activeId, barcode = normalizedBarcode, name = item.name.trim(),
                unit = item.unit.trim(), createdAt = now, updatedAt = now
            ))
            if (item.quantityOnHand > 0.0) {
                operationsDao.insertInventoryMovement(InventoryMovementEntity(
                    businessId = activeId, inventoryItemId = id,
                    movementType = InventoryMovementType.OPENING,
                    quantityChange = item.quantityOnHand, unitCost = item.averageCost,
                    movementDateMillis = now, notes = "Opening stock balance"
                ))
            }
            id
        } else {
            val existing = operationsDao.getInventoryItemForBusiness(item.id, activeId)
                ?: error("Inventory item not found for the active business")
            val delta = item.quantityOnHand - existing.quantityOnHand
            operationsDao.updateInventoryItem(item.copy(
                businessId = activeId, barcode = normalizedBarcode, name = item.name.trim(),
                unit = item.unit.trim(), updatedAt = now
            ))
            if (kotlin.math.abs(delta) > 0.0000001) {
                operationsDao.insertInventoryMovement(InventoryMovementEntity(
                    businessId = activeId, inventoryItemId = item.id,
                    movementType = InventoryMovementType.ADJUSTMENT,
                    quantityChange = delta, unitCost = item.averageCost,
                    movementDateMillis = now, notes = "Manual stock balance adjustment"
                ))
            }
            item.id
        }
    }

    suspend fun deleteInventoryItem(id: Long) {
        val activeId = preferences.preferencesFlow.first().activeBusinessId
        operationsDao.deleteInventoryItemForBusiness(id, activeId)
    }

    suspend fun saveSupplier(item: SupplierEntity): Long {
        val activeId = preferences.preferencesFlow.first().activeBusinessId
        require(item.name.isNotBlank()) { "Supplier name is required." }
        return if (item.id == 0L) operationsDao.insertSupplier(item.copy(businessId = activeId, name = item.name.trim()))
        else {
            operationsDao.getSupplierForBusiness(item.id, activeId)
                ?: error("Supplier not found for the active business")
            operationsDao.updateSupplier(item.copy(businessId = activeId, updatedAt = System.currentTimeMillis()))
            item.id
        }
    }

    suspend fun deleteSupplier(id: Long) {
        val activeId = preferences.preferencesFlow.first().activeBusinessId
        if (operationsDao.getSupplierForBusiness(id, activeId) != null) operationsDao.deleteSupplierForBusiness(id, activeId)
    }

    suspend fun saveProject(item: ProjectEntity): Long {
        val activeId = preferences.preferencesFlow.first().activeBusinessId
        require(item.name.isNotBlank()) { "Project name is required." }
        require(item.quotedAmount >= 0.0) { "Project quoted amount cannot be negative." }
        item.customerId?.let { customerId ->
            require(customerDao.getCustomerByBusiness(customerId, activeId) != null) {
                "Customer not found for the active business"
            }
        }
        return if (item.id == 0L) operationsDao.insertProject(item.copy(businessId = activeId))
        else {
            operationsDao.getProjectForBusiness(item.id, activeId)
                ?: error("Project not found for the active business")
            operationsDao.updateProject(item.copy(businessId = activeId, updatedAt = System.currentTimeMillis()))
            item.id
        }
    }

    suspend fun deleteProject(id: Long) {
        val activeId = preferences.preferencesFlow.first().activeBusinessId
        operationsDao.deleteProjectForBusiness(id, activeId)
    }

    suspend fun saveProjectCost(item: ProjectCostEntity): Long {
        val activeId = preferences.preferencesFlow.first().activeBusinessId
        require(item.description.isNotBlank()) { "Cost description is required." }
        require(item.amount.isFinite() && item.quantity.isFinite() && item.amount > 0.0 && item.quantity > 0.0) { "Project cost and quantity must be valid numbers greater than zero." }
        require(operationsDao.getProjectForBusiness(item.projectId, activeId) != null) {
            "Project not found for the active business"
        }
        item.inventoryItemId?.let { inventoryId ->
            require(operationsDao.getInventoryItemForBusiness(inventoryId, activeId) != null) {
                "Project cost inventory item does not belong to the active business"
            }
        }
        return if (item.id == 0L) operationsDao.insertProjectCost(item.copy(businessId = activeId))
        else {
            operationsDao.getProjectCostForBusiness(item.id, activeId)
                ?: error("Project cost not found for the active business")
            operationsDao.updateProjectCost(item.copy(businessId = activeId))
            item.id
        }
    }

    suspend fun deleteProjectCost(id: Long) {
        val activeId = preferences.preferencesFlow.first().activeBusinessId
        operationsDao.deleteProjectCostForBusiness(id, activeId)
    }

    suspend fun savePurchase(purchase: PurchaseEntity, items: List<PurchaseItemEntity>): Result<Long> =
        runCatching {
            db.withTransaction {
                val activeId = preferences.preferencesFlow.first().activeBusinessId
                require(listOf(purchase.totalAmount, purchase.subtotal, purchase.discount, purchase.paidAmount).all { it.isFinite() && it >= 0.0 }) {
                    "Purchase amounts must be valid non-negative numbers."
                }
                require(purchase.discount <= purchase.subtotal) { "Purchase discount cannot exceed subtotal." }
                require(purchase.paidAmount <= purchase.totalAmount) { "Paid amount must be between zero and the purchase total." }
                val itemSubtotal = items.sumOf { it.lineTotal }
                require(kotlin.math.abs(itemSubtotal - purchase.subtotal) <= 0.01) {
                    "Purchase subtotal must match the sum of its item line totals."
                }
                require(kotlin.math.abs((purchase.subtotal - purchase.discount) - purchase.totalAmount) <= 0.01) {
                    "Purchase total must equal subtotal minus discount."
                }
                require(items.all { it.description.isNotBlank() && it.quantity.isFinite() && it.unitCost.isFinite() && it.lineTotal.isFinite() && it.quantity > 0.0 && it.unitCost >= 0.0 && it.lineTotal >= 0.0 }) {
                    "Purchase items need a description, valid positive quantity and valid non-negative costs."
                }
                require(items.all { kotlin.math.abs((it.quantity * it.unitCost) - it.lineTotal) <= 0.01 }) {
                    "Each purchase line total must equal quantity multiplied by unit cost."
                }
                purchase.supplierId?.let { supplierId ->
                    require(operationsDao.getSupplierForBusiness(supplierId, activeId) != null) {
                        "Supplier not found for the active business"
                    }
                }
                items.forEach { line ->
                    line.inventoryItemId?.let { inventoryId ->
                        require(operationsDao.getInventoryItemForBusiness(inventoryId, activeId) != null) {
                            "Purchase item inventory does not belong to the active business"
                        }
                    }
                }
                val purchaseId = operationsDao.insertPurchase(purchase.copy(id = 0, businessId = activeId))
                val savedItems = items.map { it.copy(id = 0, purchaseId = purchaseId, businessId = activeId) }
                if (savedItems.isNotEmpty()) operationsDao.insertPurchaseItems(savedItems)
                savedItems.forEach { line ->
                    val inventoryId = line.inventoryItemId ?: return@forEach
                    val current = operationsDao.getInventoryItemForBusiness(inventoryId, activeId) ?: return@forEach
                    val nextQty = current.quantityOnHand + line.quantity
                    operationsDao.updateInventoryItem(
                        current.copy(
                            quantityOnHand = nextQty,
                            averageCost = if (nextQty > 0.0) ((current.quantityOnHand * current.averageCost) + (line.quantity * line.unitCost)) / nextQty else line.unitCost,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    operationsDao.insertInventoryMovement(
                        InventoryMovementEntity(
                            businessId = activeId,
                            inventoryItemId = inventoryId,
                            movementType = InventoryMovementType.PURCHASE,
                            quantityChange = line.quantity,
                            unitCost = line.unitCost,
                            purchaseId = purchaseId,
                            notes = "Purchase " + purchase.referenceNumber
                        )
                    )
                }
                purchaseId
            }
        }

    suspend fun recordSupplierPayment(purchaseId: Long, paymentAmount: Double): Result<Unit> = runCatching {
        db.withTransaction {
            val activeId = preferences.preferencesFlow.first().activeBusinessId
            require(paymentAmount.isFinite() && paymentAmount > 0.0) { "Payment amount must be greater than zero." }
            val purchase = operationsDao.getPurchaseForBusiness(purchaseId, activeId)
                ?: error("Purchase not found for the active business.")
            val nextPaid = Formatters.roundCurrency(purchase.paidAmount + paymentAmount)
            require(nextPaid <= purchase.totalAmount + 0.01) { "Payment cannot exceed the outstanding purchase balance." }
            val boundedPaid = nextPaid.coerceAtMost(purchase.totalAmount)
            val status = when {
                boundedPaid <= 0.0 -> "UNPAID"
                boundedPaid >= purchase.totalAmount -> "PAID"
                else -> "PARTIALLY_PAID"
            }
            operationsDao.updatePurchase(purchase.copy(paidAmount = boundedPaid, paymentStatus = status))
        }
    }

    suspend fun recordInventoryMovement(
        movement: InventoryMovementEntity,
        linkedCost: ProjectCostEntity? = null
    ): Result<Long> = runCatching {
        db.withTransaction {
            val activeId = preferences.preferencesFlow.first().activeBusinessId
            require(movement.movementType in setOf(InventoryMovementType.PURCHASE, InventoryMovementType.USED, InventoryMovementType.ADJUSTMENT)) {
                "Invalid stock movement type."
            }
            require(movement.quantityChange.isFinite() && movement.quantityChange != 0.0) { "Stock movement quantity must be a finite non-zero value." }
            require(movement.unitCost.isFinite() && movement.unitCost >= 0.0) { "Stock movement unit cost must be a valid non-negative value." }
            val item = operationsDao.getInventoryItemForBusiness(movement.inventoryItemId, activeId)
                ?: error("Inventory item not found for the active business.")
            movement.projectId?.let { projectId ->
                require(operationsDao.getProjectForBusiness(projectId, activeId) != null) {
                    "Movement project does not belong to the active business"
                }
            }
            movement.purchaseId?.let { purchaseId ->
                require(operationsDao.getPurchaseForBusiness(purchaseId, activeId) != null) {
                    "Movement purchase does not belong to the active business"
                }
            }
            linkedCost?.let { cost ->
                require(movement.movementType == InventoryMovementType.USED) { "Only material usage can create a linked project cost." }
                require(cost.projectId == movement.projectId && cost.projectId != null) { "Linked project cost must match the stock movement project." }
                require(cost.inventoryItemId == item.id) { "Linked project cost must reference the moved inventory item." }
                require(cost.description.isNotBlank() && cost.amount.isFinite() && cost.amount > 0.0 && cost.quantity.isFinite() && cost.quantity > 0.0) {
                    "Linked project cost must have a description and positive valid amount and quantity."
                }
                require(operationsDao.getProjectForBusiness(cost.projectId, activeId) != null) {
                    "Linked project does not belong to the active business."
                }
            }
            val nextQty = item.quantityOnHand + movement.quantityChange
            require(nextQty >= 0.0) { "Insufficient stock. Available: " + item.quantityOnHand + " " + item.unit }
            operationsDao.updateInventoryItem(item.copy(quantityOnHand = nextQty, updatedAt = System.currentTimeMillis()))
            val movementId = operationsDao.insertInventoryMovement(movement.copy(businessId = activeId))
            linkedCost?.let { operationsDao.insertProjectCost(it.copy(id = 0, businessId = activeId)) }
            movementId
        }
    }

    suspend fun saveBusinessReminder(item: BusinessReminderEntity): Long {
        val activeId = preferences.preferencesFlow.first().activeBusinessId
        item.relatedProjectId?.let { projectId ->
            require(operationsDao.getProjectForBusiness(projectId, activeId) != null) {
                "Reminder project does not belong to the active business"
            }
        }
        item.relatedCustomerId?.let { customerId ->
            require(customerDao.getCustomerByBusiness(customerId, activeId) != null) {
                "Reminder customer does not belong to the active business"
            }
        }
        return if (item.id == 0L) operationsDao.insertReminder(item.copy(businessId = activeId))
        else {
            operationsDao.getReminderForBusiness(item.id, activeId)
                ?: error("Reminder not found for the active business")
            operationsDao.updateReminder(item.copy(businessId = activeId, updatedAt = System.currentTimeMillis()))
            item.id
        }
    }

    suspend fun deleteBusinessReminder(id: Long) {
        val activeId = preferences.preferencesFlow.first().activeBusinessId
        operationsDao.deleteReminderForBusiness(id, activeId)
    }

}
