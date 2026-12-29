package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.AttendanceEntity
import com.example.data.local.AttendanceStatus
import com.example.data.local.EmployeeEntity
import com.example.ui.components.AppDatePickerField
import com.example.ui.components.AttendanceStatusBadge
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenBg
import com.example.ui.theme.TealSecondary
import com.example.ui.theme.WarningAmber
import com.example.util.Formatters

@Composable
fun PayrollHubScreen(
    employees: List<EmployeeEntity>,
    recentAttendance: List<AttendanceEntity>,
    currencyCode: String,
    openAddEmployeeImmediately: Boolean = false,
    onConsumeOpenAddEmployee: () -> Unit = {},
    onSaveEmployee: (EmployeeEntity) -> Unit,
    onOpenEmployeeDetail: (Long) -> Unit,
    onOpenDailyAttendance: (Long?) -> Unit,
    onOpenMonthlyReport: () -> Unit,
    onOpenQuickAdvance: () -> Unit,
    readOnly: Boolean = false,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var editingEmployee by remember { mutableStateOf<EmployeeEntity?>(null) }
    var showEmployeeDialog by remember(openAddEmployeeImmediately, readOnly) {
        if (openAddEmployeeImmediately && !readOnly) {
            onConsumeOpenAddEmployee()
            mutableStateOf(true)
        } else {
            mutableStateOf(false)
        }
    }

    val filteredEmployees = remember(employees, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) employees
        else employees.filter {
            it.name.lowercase().contains(q) ||
                it.jobPosition.lowercase().contains(q) ||
                it.phone.lowercase().contains(q)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            if (!readOnly) {
                FloatingActionButton(
                    onClick = {
                        editingEmployee = null
                        showEmployeeDialog = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("add_employee_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Employee")
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (readOnly) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Text(
                            "Premium feature — employee and payroll records remain available to view. Start or renew Premium to add or edit staff and record attendance or advances.",
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            item {
                Text(
                    text = "Staff & Payroll",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${employees.count { it.isActive }} active employees • ${employees.size} total",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Payroll Action Buttons
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onOpenDailyAttendance(null) },
                            enabled = !readOnly,
                            modifier = Modifier.weight(1f).testTag("open_daily_attendance_btn")
                        ) {
                            Icon(Icons.Default.EventAvailable, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Daily Attendance")
                        }
                        OutlinedButton(
                            onClick = onOpenMonthlyReport,
                            modifier = Modifier.weight(1f).testTag("open_monthly_payroll_btn")
                        ) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Monthly Report")
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenQuickAdvance,
                        enabled = !readOnly,
                        modifier = Modifier.fillMaxWidth().testTag("payroll_record_advance_btn")
                    ) {
                        Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Record Employee Advance")
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                    placeholder = { Text("Search employees by name or position") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item { SectionHeader(title = "Employees (${filteredEmployees.size})") }

            if (filteredEmployees.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Badge,
                        title = if (employees.isEmpty()) "No Employees Yet" else "No Matching Employees",
                        subtitle = "Add your technicians and staff to record daily attendance, OT amounts, advances, and monthly payroll.",
                        actionLabel = if (employees.isEmpty() && !readOnly) "Add Employee" else null,
                        onAction = if (employees.isEmpty() && !readOnly) {
                            {
                                editingEmployee = null
                                showEmployeeDialog = true
                            }
                        } else null
                    )
                }
            } else {
                items(filteredEmployees, key = { it.id }) { emp ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenEmployeeDetail(emp.id) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(emp.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Surface(
                                        color = if (emp.isActive) SuccessGreenBg else MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = if (emp.isActive) "Active" else "Inactive",
                                            color = if (emp.isActive) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    "${emp.jobPosition} • ${emp.employmentType}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "Daily Wage: ${Formatters.formatCurrency(emp.dailyWage, currencyCode)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                    color = TealSecondary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            if (!readOnly) {
                                IconButton(
                                    onClick = {
                                        editingEmployee = emp
                                        showEmployeeDialog = true
                                    }
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit Employee")
                                }
                            }
                        }
                    }
                }
            }

            if (recentAttendance.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Recent Attendance Entries",
                        actionLabel = "Monthly Report",
                        onAction = onOpenMonthlyReport
                    )
                }
                items(recentAttendance.take(8), key = { "att_${it.id}" }) { att ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenDailyAttendance(att.id) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(att.employeeNameSnapshot, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${Formatters.formatDate(att.workDateMillis)} • OT: ${Formatters.formatCurrency(att.otAmount, currencyCode)} • Adv: ${Formatters.formatCurrency(att.advanceAmount, currencyCode)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                AttendanceStatusBadge(status = att.status)
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    "Bal: ${Formatters.formatCurrency(att.remainingBalance, currencyCode)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEmployeeDialog && !readOnly) {
        EmployeeFormDialog(
            initial = editingEmployee,
            onDismiss = { showEmployeeDialog = false },
            onSave = { emp ->
                onSaveEmployee(emp)
                showEmployeeDialog = false
            }
        )
    }
}

@Composable
fun EmployeeFormDialog(
    initial: EmployeeEntity?,
    onDismiss: () -> Unit,
    onSave: (EmployeeEntity) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var phone by remember(initial) { mutableStateOf(initial?.phone ?: "") }
    var address by remember(initial) { mutableStateOf(initial?.address ?: "") }
    var jobPosition by remember(initial) { mutableStateOf(initial?.jobPosition ?: "Technician") }
    var employmentType by remember(initial) { mutableStateOf(initial?.employmentType ?: "Daily Wage") }
    var dailyWageText by remember(initial) { mutableStateOf(initial?.dailyWage?.toString() ?: "") }
    var monthlySalaryText by remember(initial) { mutableStateOf(initial?.monthlySalary?.toString() ?: "0") }
    var joiningDateMillis by remember(initial) { mutableStateOf(initial?.joiningDateMillis ?: Formatters.todayEpochMillis()) }
    var isActive by remember(initial) { mutableStateOf(initial?.isActive ?: true) }
    var notes by remember(initial) { mutableStateOf(initial?.notes ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Employee" else "Edit Employee", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            errorMsg = null
                        },
                        label = { Text("Employee Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("employee_name_input")
                    )
                }
                item {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone Number") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Address") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = jobPosition,
                        onValueChange = { jobPosition = it },
                        label = { Text("Job Position") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = employmentType == "Daily Wage",
                            onClick = { employmentType = "Daily Wage" },
                            label = { Text("Daily Wage") }
                        )
                        FilterChip(
                            selected = employmentType == "Monthly Salary",
                            onClick = { employmentType = "Monthly Salary" },
                            label = { Text("Monthly Salary") }
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = dailyWageText,
                        onValueChange = {
                            dailyWageText = it
                            errorMsg = null
                        },
                        label = { Text("Daily Wage (LKR)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("employee_daily_wage_input")
                    )
                }
                if (employmentType == "Monthly Salary") {
                    item {
                        OutlinedTextField(
                            value = monthlySalaryText,
                            onValueChange = { monthlySalaryText = it },
                            label = { Text("Monthly Salary (LKR)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                item {
                    AppDatePickerField(
                        label = "Joining Date",
                        dateMillis = joiningDateMillis,
                        onDateSelected = { joiningDateMillis = it }
                    )
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Active Employee", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = isActive, onCheckedChange = { isActive = it })
                    }
                }
                item {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                errorMsg?.let {
                    item {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val daily = Formatters.parseNonNegativeDouble(dailyWageText)
                    val monthly = Formatters.parseNonNegativeDouble(monthlySalaryText)
                    when {
                        name.isBlank() -> errorMsg = "Employee name is required."
                        daily == null -> errorMsg = "Enter a valid non-negative daily wage."
                        monthly == null -> errorMsg = "Enter a valid non-negative monthly salary."
                        else -> {
                            onSave(
                                (initial ?: EmployeeEntity(name = name.trim())).copy(
                                    name = name.trim(),
                                    phone = phone.trim(),
                                    address = address.trim(),
                                    jobPosition = jobPosition.trim().ifBlank { "Technician" },
                                    employmentType = employmentType,
                                    dailyWage = daily,
                                    monthlySalary = monthly,
                                    joiningDateMillis = joiningDateMillis,
                                    isActive = isActive,
                                    notes = notes.trim()
                                )
                            )
                        }
                    }
                },
                modifier = Modifier.testTag("save_employee_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmployeeDetailScreen(
    employee: EmployeeEntity?,
    attendanceHistory: List<AttendanceEntity>,
    currencyCode: String,
    onBack: () -> Unit,
    onSaveEmployee: (EmployeeEntity) -> Unit,
    onDeleteEmployee: (Long) -> Unit,
    onEditAttendance: (Long) -> Unit,
    onRecordAttendance: () -> Unit,
    readOnly: Boolean = false
) {
    var showEdit by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(employee?.name ?: "Employee Details") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (employee != null && !readOnly) {
                        IconButton(onClick = { showEdit = true }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Employee")
                        }
                        IconButton(onClick = { showDelete = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Employee", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (employee == null) {
            EmptyStateCard(
                icon = Icons.Default.Badge,
                title = "Employee Not Found",
                subtitle = "This employee profile may have been deleted.",
                modifier = Modifier.padding(innerPadding).padding(16.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(employee.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("${employee.jobPosition} • ${employee.employmentType} • ${if (employee.isActive) "Active" else "Inactive"}")
                            if (employee.phone.isNotBlank()) SummaryRow("Phone", employee.phone)
                            if (employee.address.isNotBlank()) SummaryRow("Address", employee.address)
                            SummaryRow("Daily Wage", Formatters.formatCurrency(employee.dailyWage, currencyCode), bold = true)
                            if (employee.monthlySalary > 0.0) {
                                SummaryRow("Monthly Salary", Formatters.formatCurrency(employee.monthlySalary, currencyCode))
                            }
                            SummaryRow("Joined", Formatters.formatDate(employee.joiningDateMillis))
                            if (employee.notes.isNotBlank()) {
                                Text("Notes: ${employee.notes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                if (!readOnly) item {
                    Button(onClick = onRecordAttendance, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.EventAvailable, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Record Daily Attendance")
                    }
                }

                item { SectionHeader(title = "Attendance & Payroll History (${attendanceHistory.size})") }
                items(attendanceHistory, key = { it.id }) { att ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { onEditAttendance(att.id) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(Formatters.formatDate(att.workDateMillis), fontWeight = FontWeight.Bold)
                                AttendanceStatusBadge(status = att.status)
                            }
                            Text(
                                "Earned: ${Formatters.formatCurrency(att.earnedWage, currencyCode)} + OT: ${Formatters.formatCurrency(att.otAmount, currencyCode)} = Gross: ${Formatters.formatCurrency(att.grossEarnings, currencyCode)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "Advance: ${Formatters.formatCurrency(att.advanceAmount, currencyCode)} | Paid: ${Formatters.formatCurrency(att.paymentAmount, currencyCode)} | Balance: ${Formatters.formatCurrency(att.remainingBalance, currencyCode)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                fontWeight = FontWeight.SemiBold,
                                color = TealSecondary
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEdit && employee != null && !readOnly) {
        EmployeeFormDialog(
            initial = employee,
            onDismiss = { showEdit = false },
            onSave = {
                onSaveEmployee(it)
                showEdit = false
            }
        )
    }

    if (showDelete && employee != null && !readOnly) {
        ConfirmDeleteDialog(
            title = "Delete Employee?",
            message = "Delete ${employee.name} and their attendance history?",
            onConfirm = {
                showDelete = false
                onDeleteEmployee(employee.id)
            },
            onDismiss = { showDelete = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyAttendanceScreen(
    editAttendanceId: Long? = null,
    employees: List<EmployeeEntity>,
    currencyCode: String,
    loadAttendanceById: suspend (Long) -> AttendanceEntity?,
    findExistingByDate: suspend (Long, Long) -> AttendanceEntity?,
    onSaveAttendance: (
        id: Long,
        employee: EmployeeEntity,
        workDateMillis: Long,
        dailyWage: Double,
        status: String,
        otAmount: Double,
        advanceAmount: Double,
        paymentAmount: Double,
        notes: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onBack: () -> Unit
) {
    var activeRecordId by remember { mutableStateOf(editAttendanceId?.takeIf { it > 0L } ?: 0L) }
    var selectedEmployee by remember(employees) { mutableStateOf(employees.firstOrNull { it.isActive } ?: employees.firstOrNull()) }
    var workDateMillis by remember { mutableStateOf(Formatters.todayEpochMillis()) }
    var dailyWageText by remember { mutableStateOf(selectedEmployee?.dailyWage?.toString() ?: "0") }
    var status by remember { mutableStateOf(AttendanceStatus.FULL_DAY) }
    var otAmountText by remember { mutableStateOf("0") }
    var advanceAmountText by remember { mutableStateOf("0") }
    var paymentAmountText by remember { mutableStateOf("0") }
    var notes by remember { mutableStateOf("") }
    var duplicateEntry by remember { mutableStateOf<AttendanceEntity?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showEmployeeMenu by remember { mutableStateOf(false) }

    LaunchedEffect(editAttendanceId, employees) {
        if (editAttendanceId != null && editAttendanceId > 0L) {
            loadAttendanceById(editAttendanceId)?.let { att ->
                activeRecordId = att.id
                selectedEmployee = employees.find { it.id == att.employeeId }
                workDateMillis = att.workDateMillis
                dailyWageText = att.dailyWage.toString()
                status = att.status
                otAmountText = att.otAmount.toString()
                advanceAmountText = att.advanceAmount.toString()
                paymentAmountText = att.paymentAmount.toString()
                notes = att.notes
            }
        }
    }

    LaunchedEffect(selectedEmployee?.id, workDateMillis, activeRecordId) {
        val emp = selectedEmployee
        if (emp != null && activeRecordId == 0L) {
            duplicateEntry = findExistingByDate(emp.id, workDateMillis)
        } else {
            duplicateEntry = null
        }
    }

    val dailyWageVal = Formatters.parseNonNegativeDouble(dailyWageText) ?: 0.0
    val earnedWageVal = when (status) {
        AttendanceStatus.FULL_DAY -> dailyWageVal
        AttendanceStatus.HALF_DAY -> Formatters.roundCurrency(dailyWageVal * 0.5)
        else -> 0.0
    }
    val otVal = Formatters.parseNonNegativeDouble(otAmountText) ?: 0.0
    val advVal = Formatters.parseNonNegativeDouble(advanceAmountText) ?: 0.0
    val payVal = Formatters.parseNonNegativeDouble(paymentAmountText) ?: 0.0
    val grossEarnings = Formatters.roundCurrency(earnedWageVal + otVal)
    val remainingBalance = Formatters.roundCurrency(grossEarnings - advVal - payVal)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (activeRecordId > 0L) "Edit Attendance Entry" else "Daily Attendance") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (employees.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Default.Badge,
                title = "No Employees Available",
                subtitle = "Add an employee first before marking daily attendance.",
                modifier = Modifier.padding(innerPadding).padding(16.dp)
            )
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AppDatePickerField(
                            label = "Attendance Date",
                            dateMillis = workDateMillis,
                            onDateSelected = {
                                workDateMillis = it
                                validationError = null
                            }
                        )

                        Box {
                            OutlinedButton(
                                onClick = { showEmployeeMenu = true },
                                enabled = activeRecordId == 0L,
                                modifier = Modifier.fillMaxWidth().testTag("attendance_employee_selector")
                            ) {
                                Text(
                                    text = selectedEmployee?.let { "${it.name} (${it.jobPosition})" } ?: "Select Employee",
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
                            }
                            DropdownMenu(
                                expanded = showEmployeeMenu,
                                onDismissRequest = { showEmployeeMenu = false }
                            ) {
                                employees.forEach { emp ->
                                    DropdownMenuItem(
                                        text = { Text("${emp.name} (${Formatters.formatCurrency(emp.dailyWage, currencyCode)})") },
                                        onClick = {
                                            selectedEmployee = emp
                                            dailyWageText = emp.dailyWage.toString()
                                            showEmployeeMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        duplicateEntry?.let { existing ->
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        "Attendance already recorded for ${existing.employeeNameSnapshot} on ${Formatters.formatDate(existing.workDateMillis)}. Duplicate entries are blocked.",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    OutlinedButton(onClick = {
                                        activeRecordId = existing.id
                                        dailyWageText = existing.dailyWage.toString()
                                        status = existing.status
                                        otAmountText = existing.otAmount.toString()
                                        advanceAmountText = existing.advanceAmount.toString()
                                        paymentAmountText = existing.paymentAmount.toString()
                                        notes = existing.notes
                                        duplicateEntry = null
                                    }) {
                                        Text("Load Existing Entry to Edit")
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = dailyWageText,
                            onValueChange = { dailyWageText = it },
                            label = { Text("Daily Wage (LKR)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("attendance_daily_wage_input")
                        )

                        Text("Attendance Status", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                AttendanceStatus.FULL_DAY to "Full Day",
                                AttendanceStatus.HALF_DAY to "Half Day",
                                AttendanceStatus.ABSENT to "Absent"
                            ).forEach { (code, label) ->
                                FilterChip(
                                    selected = status == code,
                                    onClick = { status = code },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }
            }

            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("OT, Advances & Payments (Monetary Amounts)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = otAmountText,
                            onValueChange = {
                                otAmountText = it
                                validationError = null
                            },
                            label = { Text("OT Amount (LKR - Monetary Amount, NOT Hours)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("attendance_ot_amount_input")
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = advanceAmountText,
                                onValueChange = {
                                    advanceAmountText = it
                                    validationError = null
                                },
                                label = { Text("Advance (LKR)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("attendance_advance_input")
                            )
                            OutlinedTextField(
                                value = paymentAmountText,
                                onValueChange = {
                                    paymentAmountText = it
                                    validationError = null
                                },
                                label = { Text("Payment (LKR)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Notes") },
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Daily Earnings Calculation", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        SummaryRow("Earned Wage (${AttendanceStatus.label(status)})", Formatters.formatCurrency(earnedWageVal, currencyCode))
                        SummaryRow("OT Amount", Formatters.formatCurrency(otVal, currencyCode))
                        SummaryRow("Daily Gross Earnings", Formatters.formatCurrency(grossEarnings, currencyCode), bold = true)
                        HorizontalDivider()
                        SummaryRow("Less Advance", "- ${Formatters.formatCurrency(advVal, currencyCode)}")
                        SummaryRow("Less Payment", "- ${Formatters.formatCurrency(payVal, currencyCode)}")
                        SummaryRow("Remaining Balance", Formatters.formatCurrency(remainingBalance, currencyCode), bold = true)
                    }
                }
            }

            validationError?.let { err ->
                item {
                    Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }

            item {
                Button(
                    onClick = {
                        val emp = selectedEmployee
                        val wage = Formatters.parseNonNegativeDouble(dailyWageText)
                        val ot = Formatters.parseNonNegativeDouble(otAmountText)
                        val adv = Formatters.parseNonNegativeDouble(advanceAmountText)
                        val pay = Formatters.parseNonNegativeDouble(paymentAmountText)
                        when {
                            emp == null -> validationError = "Please select an employee."
                            duplicateEntry != null && activeRecordId == 0L -> validationError = "Attendance already exists for this date. Tap 'Load Existing Entry to Edit'."
                            wage == null || ot == null || adv == null || pay == null -> validationError = "Monetary fields cannot be negative or invalid."
                            else -> onSaveAttendance(activeRecordId, emp, workDateMillis, wage, status, ot, adv, pay, notes, onBack)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_attendance_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (activeRecordId > 0L) "Update Attendance" else "Save Attendance")
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
