package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.AttendanceEntity
import com.example.data.local.BusinessProfileEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.EmployeeEntity
import com.example.data.local.FinanceTransactionEntity
import com.example.data.local.FinancialPositionItemEntity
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

    val allFinanceTransactions: StateFlow<List<FinanceTransactionEntity>> =
        repository.allFinanceTransactions
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allInvoices: StateFlow<List<InvoiceWithDetails>> = repository.allInvoices
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allQuotations: StateFlow<List<QuotationWithDetails>> = repository.allQuotations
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
                container.pdfGenerator.generateReportPdf(report, profile)
            }.onSuccess { file ->
                onReady(file)
            }.onFailure {
                _message.value = "Failed to export report PDF: ${it.message}"
            }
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
