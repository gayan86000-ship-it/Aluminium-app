package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.ReminderNotificationScheduler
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
import com.example.data.local.InventoryItemEntity
import com.example.data.local.SupplierEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectCostEntity
import com.example.data.local.PurchaseEntity
import com.example.data.local.PurchaseItemEntity
import com.example.data.local.PurchaseOrderEntity
import com.example.data.local.PurchaseOrderItemEntity
import com.example.data.local.GoodsReceiptEntity
import com.example.data.local.GoodsReceiptItemEntity
import com.example.data.local.SupplierReturnEntity
import com.example.data.local.SupplierReturnItemEntity
import com.example.data.local.InventoryMovementEntity
import com.example.data.local.BusinessReminderEntity
import com.example.data.local.InvoiceWithDetails
import com.example.data.local.QuotationWithDetails
import com.example.data.repository.MonthlyPayrollSummary
import com.example.documents.ReportPdfSection
import com.example.util.Formatters
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate

data class EmployeePayrollRow(
    val employee: EmployeeEntity,
    val entries: List<AttendanceEntity>,
    val summary: MonthlyPayrollSummary
)

class PeopleFinanceViewModel(private val container: AppContainer) : ViewModel() {
    private val repository = container.repository

    val allCustomers: StateFlow<List<CustomerEntity>> = repository.allCustomers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allEmployees: StateFlow<List<EmployeeEntity>> = repository.allEmployees
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allAttendance: StateFlow<List<AttendanceEntity>> = repository.allAttendance
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allFinancialPositionItems: StateFlow<List<FinancialPositionItemEntity>> =
        repository.allFinancialPositionItems.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allBankAccounts: StateFlow<List<BankAccountEntity>> =
        repository.allBankAccounts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allBankTransactions: StateFlow<List<BankLedgerTransactionEntity>> =
        repository.allBankTransactions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allBankStatementLines: StateFlow<List<BankStatementLineEntity>> =
        repository.allBankStatementLines.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allBankReconciliations: StateFlow<List<com.example.data.local.BankReconciliationEntity>> =
        repository.allBankReconciliations.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allFinanceTransactions: StateFlow<List<FinanceTransactionEntity>> =
        repository.allFinanceTransactions
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allInvoices: StateFlow<List<InvoiceWithDetails>> = repository.allInvoices
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allQuotations: StateFlow<List<QuotationWithDetails>> = repository.allQuotations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())


    val allInventoryItems: StateFlow<List<InventoryItemEntity>> = repository.allInventoryItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allSuppliers: StateFlow<List<SupplierEntity>> = repository.allSuppliers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allProjects: StateFlow<List<ProjectEntity>> = repository.allProjects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allProjectCosts: StateFlow<List<ProjectCostEntity>> = repository.allProjectCosts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allPurchases: StateFlow<List<PurchaseEntity>> = repository.allPurchases
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allInventoryMovements: StateFlow<List<InventoryMovementEntity>> = repository.allInventoryMovements
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allPurchaseOrders: StateFlow<List<PurchaseOrderEntity>> = repository.allPurchaseOrders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allGoodsReceipts: StateFlow<List<GoodsReceiptEntity>> = repository.allGoodsReceipts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allSupplierReturns: StateFlow<List<SupplierReturnEntity>> = repository.allSupplierReturns
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allPurchaseOrderItems: StateFlow<List<PurchaseOrderItemEntity>> = repository.allPurchaseOrderItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allGoodsReceiptItems: StateFlow<List<GoodsReceiptItemEntity>> = repository.allGoodsReceiptItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allSupplierReturnItems: StateFlow<List<SupplierReturnItemEntity>> = repository.allSupplierReturnItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allBusinessReminders: StateFlow<List<BusinessReminderEntity>> = repository.allBusinessReminders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allAssets: StateFlow<List<AssetEntity>> = repository.allAssets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedYear = MutableStateFlow(LocalDate.now().year)
    val selectedYear: StateFlow<Int> = _selectedYear.asStateFlow()

    private val _selectedMonth = MutableStateFlow(LocalDate.now().monthValue)
    val selectedMonth: StateFlow<Int> = _selectedMonth.asStateFlow()

    private val _selectedEmployeeId = MutableStateFlow<Long?>(null)
    val selectedEmployeeId: StateFlow<Long?> = _selectedEmployeeId.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val monthlyAttendance: StateFlow<List<AttendanceEntity>> =
        combine(_selectedYear, _selectedMonth) { y, m -> y to m }
            .flatMapLatest { (y, m) -> repository.observeAttendanceByMonth(y, m) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredMonthlyAttendance: StateFlow<List<AttendanceEntity>> =
        combine(monthlyAttendance, _selectedEmployeeId) { list, empId ->
            if (empId == null) list else list.filter { it.employeeId == empId }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val monthlyPayrollSummary: StateFlow<MonthlyPayrollSummary> =
        combine(filteredMonthlyAttendance) { arr ->
            MonthlyPayrollSummary.fromEntries(arr[0])
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MonthlyPayrollSummary())

    val employeeMonthlyBreakdown: StateFlow<List<EmployeePayrollRow>> =
        combine(allEmployees, monthlyAttendance) { employees, entries ->
            val grouped = entries.groupBy { it.employeeId }
            employees.mapNotNull { emp ->
                val empEntries = grouped[emp.id].orEmpty()
                if (empEntries.isEmpty() && !emp.isActive) null
                else EmployeePayrollRow(
                    employee = emp,
                    entries = empEntries,
                    summary = MonthlyPayrollSummary.fromEntries(empEntries)
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun observeCustomer(id: Long): Flow<CustomerEntity?> = repository.observeCustomer(id)
    fun observeCustomerInvoices(id: Long): Flow<List<InvoiceWithDetails>> =
        repository.observeCustomerInvoices(id)
    fun observeCustomerQuotations(id: Long): Flow<List<QuotationWithDetails>> =
        repository.observeCustomerQuotations(id)

    fun observeEmployee(id: Long): Flow<EmployeeEntity?> = repository.observeEmployee(id)
    fun observeEmployeeAttendance(id: Long): Flow<List<AttendanceEntity>> =
        repository.observeEmployeeAttendance(id)


    // --- Business operations ---
    fun saveInventoryItem(item: InventoryItemEntity) {
        viewModelScope.launch {
            runCatching { repository.saveInventoryItem(item) }
                .onSuccess { _message.value = "Stock item saved." }
                .onFailure { _message.value = "Could not save stock item: " + it.message }
        }
    }
    fun deleteInventoryItem(id: Long) {
        viewModelScope.launch { runCatching { repository.deleteInventoryItem(id) }.onSuccess { _message.value = "Stock item deleted." }.onFailure { _message.value = "Could not delete stock item." } }
    }
    fun saveSupplier(item: SupplierEntity) {
        viewModelScope.launch { runCatching { repository.saveSupplier(item) }.onSuccess { _message.value = "Supplier saved." }.onFailure { _message.value = "Could not save supplier." } }
    }
    fun deleteSupplier(id: Long) {
        viewModelScope.launch { repository.deleteSupplier(id); _message.value = "Supplier deleted." }
    }
    fun saveProject(item: ProjectEntity) {
        viewModelScope.launch { runCatching { repository.saveProject(item) }.onSuccess { _message.value = "Project saved." }.onFailure { _message.value = "Could not save project." } }
    }
    fun deleteProject(id: Long) {
        viewModelScope.launch { repository.deleteProject(id); _message.value = "Project and its cost entries deleted." }
    }
    fun saveProjectCost(item: ProjectCostEntity) {
        viewModelScope.launch { runCatching { repository.saveProjectCost(item) }.onSuccess { _message.value = "Project cost saved." }.onFailure { _message.value = "Could not save project cost." } }
    }
    fun deleteProjectCost(id: Long) {
        viewModelScope.launch { repository.deleteProjectCost(id); _message.value = "Project cost deleted." }
    }
    fun savePurchase(purchase: PurchaseEntity, items: List<PurchaseItemEntity>) {
        viewModelScope.launch {
            repository.savePurchase(purchase, items)
                .onSuccess { _message.value = "Purchase saved and linked stock quantities updated." }
                .onFailure { _message.value = "Purchase failed: " + it.message }
        }
    }
    fun savePurchaseOrder(order: PurchaseOrderEntity, items: List<PurchaseOrderItemEntity>) {
        viewModelScope.launch {
            repository.savePurchaseOrder(order, items)
                .onSuccess { _message.value = "Purchase order saved as draft." }
                .onFailure { _message.value = "Purchase order failed: " + it.message }
        }
    }
    fun transitionPurchaseOrder(id: Long, status: String) {
        viewModelScope.launch {
            repository.transitionPurchaseOrder(id, status)
                .onSuccess { _message.value = "Purchase order status updated." }
                .onFailure { _message.value = it.message ?: "Purchase order status update failed." }
        }
    }
    fun postGoodsReceipt(receipt: GoodsReceiptEntity, items: List<GoodsReceiptItemEntity>) {
        viewModelScope.launch {
            repository.postGoodsReceipt(receipt, items)
                .onSuccess { _message.value = "Goods receipt posted and accepted stock quantities updated." }
                .onFailure { _message.value = "Goods receipt failed: " + it.message }
        }
    }
    fun postSupplierReturn(record: SupplierReturnEntity, items: List<SupplierReturnItemEntity>) {
        viewModelScope.launch {
            repository.postSupplierReturn(record, items)
                .onSuccess { _message.value = "Supplier return posted and stock quantities reduced." }
                .onFailure { _message.value = "Supplier return failed: " + it.message }
        }
    }
    fun recordSupplierPayment(purchaseId: Long, amount: Double) {
        viewModelScope.launch {
            repository.recordSupplierPayment(purchaseId, amount)
                .onSuccess { _message.value = "Supplier payment recorded." }
                .onFailure { _message.value = it.message ?: "Supplier payment failed." }
        }
    }
    fun recordInventoryMovement(item: InventoryMovementEntity, linkedCost: ProjectCostEntity? = null) {
        viewModelScope.launch {
            repository.recordInventoryMovement(item, linkedCost)
                .onSuccess {
                    _message.value = if (linkedCost == null) "Stock movement recorded." else "Material usage and project cost recorded."
                }
                .onFailure { _message.value = it.message ?: "Stock movement failed." }
        }
    }
    fun saveAsset(item: AssetEntity) {
        viewModelScope.launch {
            runCatching { repository.saveAsset(item) }
                .onSuccess { _message.value = "Asset saved." }
                .onFailure { _message.value = "Could not save asset: " + it.message }
        }
    }
    fun deleteAsset(id: Long) {
        viewModelScope.launch {
            runCatching { repository.deleteAsset(id) }
                .onSuccess { _message.value = "Asset deleted." }
                .onFailure { _message.value = "Could not delete asset." }
        }
    }

    fun saveBusinessReminder(item: BusinessReminderEntity) {
        viewModelScope.launch {
            runCatching {
                val savedId = repository.saveBusinessReminder(item)
                ReminderNotificationScheduler.schedule(container.applicationContext, item.copy(id = savedId))
            }.onSuccess {
                _message.value = if (item.isCompleted || item.dueAtMillis <= System.currentTimeMillis()) {
                    "Reminder saved. No future notification is scheduled for a completed or past-due reminder."
                } else {
                    "Reminder saved. A notification is scheduled for its due time."
                }
            }.onFailure {
                _message.value = "Could not save reminder: " + (it.message ?: "Please try again.")
            }
        }
    }
    fun deleteBusinessReminder(id: Long) {
        viewModelScope.launch {
            repository.deleteBusinessReminder(id)
            ReminderNotificationScheduler.cancel(container.applicationContext, id)
            _message.value = "Reminder deleted."
        }
    }

    // --- Customers ---
    fun saveCustomer(customer: CustomerEntity, onDone: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = repository.saveCustomer(customer)
            _message.value = "Customer ${customer.name} saved."
            onDone(id)
        }
    }

    fun deleteCustomer(customerId: Long, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteCustomer(customerId)
            _message.value = "Customer deleted."
            onDone()
        }
    }

    // --- Employees ---
    fun saveEmployee(employee: EmployeeEntity, onDone: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = repository.saveEmployee(employee)
            _message.value = "Employee ${employee.name} saved."
            onDone(id)
        }
    }

    fun deleteEmployee(employeeId: Long, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteEmployee(employeeId)
            _message.value = "Employee deleted."
            onDone()
        }
    }

    // --- Attendance & Payroll ---
    fun setPayrollMonthYear(year: Int, month: Int) {
        _selectedYear.value = year
        _selectedMonth.value = month
    }

    fun setPayrollEmployeeFilter(employeeId: Long?) {
        _selectedEmployeeId.value = employeeId
    }

    suspend fun getAttendanceById(id: Long): AttendanceEntity? = repository.getAttendanceById(id)

    suspend fun findExistingAttendance(employeeId: Long, workDateMillis: Long): AttendanceEntity? =
        repository.getAttendanceByEmployeeAndDate(employeeId, Formatters.toIsoDate(workDateMillis))

    fun saveAttendance(
        id: Long = 0L,
        employee: EmployeeEntity,
        workDateMillis: Long,
        dailyWage: Double,
        status: String,
        otAmount: Double,
        advanceAmount: Double,
        paymentAmount: Double,
        notes: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveAttendance(
                id = id,
                employee = employee,
                workDateMillis = workDateMillis,
                dailyWageInput = dailyWage,
                status = status,
                otAmount = otAmount,
                advanceAmount = advanceAmount,
                paymentAmount = paymentAmount,
                notes = notes
            ).onSuccess {
                _message.value = if (id == 0L) "Attendance saved for ${employee.name}." else "Attendance updated."
                onSuccess()
            }.onFailure {
                _message.value = it.message ?: "Unable to save attendance."
            }
        }
    }

    fun recordQuickAdvance(
        employee: EmployeeEntity,
        workDateMillis: Long,
        amount: Double,
        notes: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.recordQuickAdvance(employee, workDateMillis, amount, notes)
                .onSuccess {
                    _message.value = "Advance of ${Formatters.formatCurrency(amount)} recorded for ${employee.name}."
                    onSuccess()
                }
                .onFailure {
                    _message.value = it.message ?: "Failed to record advance."
                }
        }
    }

    fun deleteAttendance(attendanceId: Long) {
        viewModelScope.launch {
            repository.deleteAttendance(attendanceId)
            _message.value = "Attendance record deleted."
        }
    }

    // --- Finance ---
    fun saveFinanceTransaction(tx: FinanceTransactionEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveFinanceTransaction(tx)
                .onSuccess {
                    _message.value = "${if (tx.type == "INCOME") "Income" else "Expense"} saved."
                    onDone()
                }
                .onFailure {
                    _message.value = it.message ?: "Unable to save transaction."
                }
        }
    }

    fun deleteFinanceTransaction(tx: FinanceTransactionEntity) {
        viewModelScope.launch {
            repository.deleteFinanceTransaction(tx)
            _message.value = "Transaction deleted."
        }
    }

    fun saveBankAccount(item: BankAccountEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveBankAccount(item).onSuccess {
                _message.value = "Bank account saved."
                onDone()
            }.onFailure { _message.value = it.message ?: "Unable to save bank account." }
        }
    }

    fun recordBankTransaction(item: BankLedgerTransactionEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.recordBankTransaction(item).onSuccess {
                _message.value = "Bank transaction recorded."
                onDone()
            }.onFailure { _message.value = it.message ?: "Unable to record bank transaction." }
        }
    }

    fun importBankStatementLines(accountId: Long, lines: List<BankStatementLineEntity>, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.importBankStatementLines(accountId, lines).onSuccess {
                _message.value = "$it statement rows imported."
                onDone()
            }.onFailure { _message.value = it.message ?: "Statement import failed." }
        }
    }

    fun matchBankStatementLine(lineId: Long, transactionId: Long, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.matchBankStatementLine(lineId, transactionId).onSuccess {
                _message.value = "Statement row matched."
                onDone()
            }.onFailure { _message.value = it.message ?: "Statement matching failed." }
        }
    }

    fun unmatchBankStatementLine(lineId: Long, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.unmatchBankStatementLine(lineId).onSuccess {
                _message.value = "Manual bank match undone. No Finance entry was changed."
                onDone()
            }.onFailure { _message.value = it.message ?: "Unable to undo bank match." }
        }
    }

    fun reconcileBankAccount(accountId: Long, statementEndMillis: Long, closingBalance: Double, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.createBankReconciliation(accountId, statementEndMillis, closingBalance).onSuccess {
                _message.value = "Reconciliation saved. A non-zero difference remains open for review."
                onDone()
            }.onFailure { _message.value = it.message ?: "Reconciliation failed." }
        }
    }

    fun saveFinancialPositionItem(item: FinancialPositionItemEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveFinancialPositionItem(item).onSuccess {
                _message.value = "Balance sheet record saved."
                onDone()
            }.onFailure { _message.value = it.message ?: "Unable to save balance sheet record." }
        }
    }

    fun deleteFinancialPositionItem(id: Long) {
        viewModelScope.launch { repository.deleteFinancialPositionItem(id); _message.value = "Balance sheet record deleted." }
    }

    // --- Reports PDF Export ---
    fun exportReportPdf(
        report: ReportPdfSection,
        profile: BusinessProfileEntity,
        onReady: (File) -> Unit
    ) {
        viewModelScope.launch {
            runCatching {
                val design = container.preferencesManager.preferencesFlow.first().reportDesign
                container.pdfGenerator.generateReportPdf(report, profile, design)
            }.onSuccess { file ->
                onReady(file)
            }.onFailure {
                _message.value = "Failed to export report PDF: ${it.message}"
            }
        }
    }

    fun exportReportJpg(
        report: ReportPdfSection,
        profile: BusinessProfileEntity,
        onReady: (File) -> Unit
    ) {
        viewModelScope.launch {
            runCatching {
                val design = container.preferencesManager.preferencesFlow.first().reportDesign
                container.reportExportGenerator.generateReportJpg(report, profile, design)
            }
                .onSuccess(onReady)
                .onFailure { _message.value = "Failed to export report JPG: ${it.message}" }
        }
    }

    fun exportReportCsv(report: ReportPdfSection, onReady: (File) -> Unit) {
        viewModelScope.launch {
            runCatching { container.reportExportGenerator.generateReportCsv(report) }
                .onSuccess(onReady)
                .onFailure { _message.value = "Failed to export report CSV: ${it.message}" }
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            PeopleFinanceViewModel(container) as T
    }
}
