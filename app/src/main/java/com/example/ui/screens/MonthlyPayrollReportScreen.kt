package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AttendanceEntity
import com.example.data.local.EmployeeEntity
import com.example.data.repository.MonthlyPayrollSummary
import com.example.ui.components.AttendanceStatusBadge
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.TealSecondary
import com.example.ui.viewmodel.EmployeePayrollRow
import com.example.util.Formatters
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthlyPayrollReportScreen(
    selectedYear: Int,
    selectedMonth: Int,
    selectedEmployeeId: Long?,
    employees: List<EmployeeEntity>,
    entries: List<AttendanceEntity>,
    summary: MonthlyPayrollSummary,
    employeeBreakdown: List<EmployeePayrollRow>,
    currencyCode: String,
    onMonthYearChange: (Int, Int) -> Unit,
    onEmployeeFilterChange: (Long?) -> Unit,
    onEditAttendance: (Long) -> Unit,
    onDeleteAttendance: (Long) -> Unit,
    onBack: () -> Unit
) {
    var showEmployeeMenu by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<AttendanceEntity?>(null) }
    val selectedEmployeeName = employees.find { it.id == selectedEmployeeId }?.name ?: "All Employees"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Monthly Payroll Report") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Month / Year & Employee Selector
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = {
                                val prev = YearMonth.of(selectedYear, selectedMonth).minusMonths(1)
                                onMonthYearChange(prev.year, prev.monthValue)
                            }) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous Month")
                            }
                            Text(
                                text = Formatters.formatMonthYear(selectedYear, selectedMonth),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = {
                                val next = YearMonth.of(selectedYear, selectedMonth).plusMonths(1)
                                onMonthYearChange(next.year, next.monthValue)
                            }) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next Month")
                            }
                        }

                        Box {
                            OutlinedButton(
                                onClick = { showEmployeeMenu = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Employee: $selectedEmployeeName", modifier = Modifier.weight(1f))
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
                            }
                            DropdownMenu(
                                expanded = showEmployeeMenu,
                                onDismissRequest = { showEmployeeMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("All Employees") },
                                    onClick = {
                                        onEmployeeFilterChange(null)
                                        showEmployeeMenu = false
                                    }
                                )
                                employees.forEach { emp ->
                                    DropdownMenuItem(
                                        text = { Text(emp.name) },
                                        onClick = {
                                            onEmployeeFilterChange(emp.id)
                                            showEmployeeMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Monthly Summary Card
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Month Totals — $selectedEmployeeName",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        HorizontalDivider()
                        SummaryRow("Total Working Days (Full)", summary.totalWorkingDays.toString())
                        SummaryRow("Total Half Days", summary.totalHalfDays.toString())
                        SummaryRow("Total Daily Wages", Formatters.formatCurrency(summary.totalDailyWages, currencyCode))
                        SummaryRow("Total OT Amount", Formatters.formatCurrency(summary.totalOtAmount, currencyCode))
                        SummaryRow("Gross Monthly Earnings", Formatters.formatCurrency(summary.totalGrossEarnings, currencyCode), bold = true)
                        SummaryRow("Total Advances", Formatters.formatCurrency(summary.totalAdvances, currencyCode))
                        SummaryRow("Total Payments", Formatters.formatCurrency(summary.totalPayments, currencyCode))
                        HorizontalDivider()
                        SummaryRow(
                            "Final Remaining Balance",
                            Formatters.formatCurrency(summary.finalRemainingBalance, currencyCode),
                            bold = true
                        )
                    }
                }
            }

            // Employee-wise Summary when viewing All Employees
            if (selectedEmployeeId == null && employeeBreakdown.isNotEmpty()) {
                item { SectionHeader(title = "Employee-Wise Summary") }
                items(employeeBreakdown, key = { "sum_${it.employee.id}" }) { row ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEmployeeFilterChange(row.employee.id) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(row.employee.name, fontWeight = FontWeight.Bold)
                                Text(
                                    "Bal: ${Formatters.formatCurrency(row.summary.finalRemainingBalance, currencyCode)}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                                    fontWeight = FontWeight.Bold,
                                    color = TealSecondary
                                )
                            }
                            Text(
                                "Full: ${row.summary.totalWorkingDays}d • Half: ${row.summary.totalHalfDays}d • OT: ${Formatters.formatCurrency(row.summary.totalOtAmount, currencyCode)} • Adv: ${Formatters.formatCurrency(row.summary.totalAdvances, currencyCode)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item { SectionHeader(title = "Daily Records (${entries.size})") }

            if (entries.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.CalendarMonth,
                        title = "No Payroll Records for ${Formatters.formatMonthYear(selectedYear, selectedMonth)}",
                        subtitle = "Previous months remain saved safely. Use the arrows above to browse other months."
                    )
                }
            } else {
                items(entries, key = { it.id }) { att ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        "${Formatters.formatDate(att.workDateMillis)} • ${att.employeeNameSnapshot}",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                }
                                AttendanceStatusBadge(status = att.status)
                            }
                            Text(
                                "Daily Wage: ${Formatters.formatCurrency(att.dailyWage, currencyCode)} (Earned: ${Formatters.formatCurrency(att.earnedWage, currencyCode)}) • OT: ${Formatters.formatCurrency(att.otAmount, currencyCode)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "Advance: ${Formatters.formatCurrency(att.advanceAmount, currencyCode)} • Paid: ${Formatters.formatCurrency(att.paymentAmount, currencyCode)} • Balance: ${Formatters.formatCurrency(att.remainingBalance, currencyCode)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                IconButton(onClick = { onEditAttendance(att.id) }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit Record")
                                }
                                IconButton(onClick = { deleteCandidate = att }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete Record", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    deleteCandidate?.let { candidate ->
        ConfirmDeleteDialog(
            title = "Delete Payroll Record?",
            message = "Delete ${candidate.employeeNameSnapshot}'s entry on ${Formatters.formatDate(candidate.workDateMillis)}? Monthly totals will be recalculated automatically.",
            onConfirm = {
                onDeleteAttendance(candidate.id)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null }
        )
    }
}
