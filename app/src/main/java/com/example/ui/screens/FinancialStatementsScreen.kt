package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AttendanceEntity
import com.example.data.local.BusinessProfileEntity
import com.example.data.local.FinanceTransactionEntity
import com.example.data.local.FinanceType
import com.example.data.local.InvoiceWithDetails
import com.example.documents.ReportPdfSection
import com.example.documents.ShareHelper
import com.example.util.Formatters
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private enum class FinancialStatement { PROFIT_LOSS, CASH_FLOW, BALANCE_SHEET }
private enum class FinancialPeriod { MONTHLY, YEARLY }

@Composable
fun FinancialStatementsScreen(
    profile: BusinessProfileEntity,
    invoices: List<InvoiceWithDetails>,
    attendance: List<AttendanceEntity>,
    financeTransactions: List<FinanceTransactionEntity>,
    onExportPdf: (ReportPdfSection, BusinessProfileEntity, (File) -> Unit) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var statement by remember { mutableStateOf(FinancialStatement.PROFIT_LOSS) }
    var period by remember { mutableStateOf(FinancialPeriod.MONTHLY) }
    var selectedDate by remember { mutableStateOf(LocalDate.now().withDayOfMonth(1)) }

    val startDate = if (period == FinancialPeriod.MONTHLY) selectedDate.withDayOfMonth(1) else selectedDate.withDayOfYear(1)
    val endDate = if (period == FinancialPeriod.MONTHLY) selectedDate.withDayOfMonth(selectedDate.lengthOfMonth()) else selectedDate.withDayOfYear(selectedDate.lengthOfYear())
    val startMillis = startDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val endMillis = endDate.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1
    val rangeLabel = if (period == FinancialPeriod.MONTHLY) selectedDate.format(DateTimeFormatter.ofPattern("MMMM yyyy")) else selectedDate.year.toString()

    val transactions = financeTransactions.filter { it.transactionDateMillis in startMillis..endMillis }
    val income = transactions.filter { it.type == FinanceType.INCOME }.sumOf { it.amount }
    val expenses = transactions.filter { it.type == FinanceType.EXPENSE }.sumOf { it.amount }
    val netMovement = income - expenses
    val receivables = invoices.filter { it.invoice.remainingBalance > 0.01 }.sumOf { it.invoice.remainingBalance }
    val payrollDue = attendance.filter { it.workDateMillis in startMillis..endMillis }.sumOf { it.remainingBalance.coerceAtLeast(0.0) }

    val title = when (statement) {
        FinancialStatement.PROFIT_LOSS -> "Profit & Loss Statement"
        FinancialStatement.CASH_FLOW -> "Cash Flow Statement"
        FinancialStatement.BALANCE_SHEET -> "Balance Sheet"
    }
    val periodText = rangeLabel + " (" + period.name.lowercase() + ")"
    val metrics = when (statement) {
        FinancialStatement.PROFIT_LOSS -> listOf(
            "Recorded income" to Formatters.formatCurrency(income, profile.currencyCode),
            "Recorded expenses" to Formatters.formatCurrency(expenses, profile.currencyCode),
            "Net profit / (loss)" to Formatters.formatCurrency(netMovement, profile.currencyCode)
        )
        FinancialStatement.CASH_FLOW -> listOf(
            "Cash received (recorded)" to Formatters.formatCurrency(income, profile.currencyCode),
            "Cash paid (recorded)" to Formatters.formatCurrency(expenses, profile.currencyCode),
            "Net cash movement" to Formatters.formatCurrency(netMovement, profile.currencyCode)
        )
        FinancialStatement.BALANCE_SHEET -> listOf(
            "Accounts receivable" to Formatters.formatCurrency(receivables, profile.currencyCode),
            "Payroll payable (selected period)" to Formatters.formatCurrency(payrollDue, profile.currencyCode),
            "Other assets / liabilities" to "Not entered yet"
        )
    }
    val report = ReportPdfSection(
        title = title,
        dateRangeLabel = periodText,
        summaryMetrics = metrics,
        columnHeaders = listOf("Item", "Amount"),
        columnWeights = listOf(2f, 1f),
        rows = metrics
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Financial Statements") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Statement", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(statement == FinancialStatement.PROFIT_LOSS, { statement = FinancialStatement.PROFIT_LOSS }, label = { Text("Profit & Loss") })
                    FilterChip(statement == FinancialStatement.CASH_FLOW, { statement = FinancialStatement.CASH_FLOW }, label = { Text("Cash Flow") })
                }
                FilterChip(statement == FinancialStatement.BALANCE_SHEET, { statement = FinancialStatement.BALANCE_SHEET }, label = { Text("Balance Sheet") })
            }
            item {
                Text("Report period", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(period == FinancialPeriod.MONTHLY, { period = FinancialPeriod.MONTHLY }, label = { Text("Monthly") })
                    FilterChip(period == FinancialPeriod.YEARLY, { period = FinancialPeriod.YEARLY }, label = { Text("Yearly") })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    IconButton(onClick = { selectedDate = if (period == FinancialPeriod.MONTHLY) selectedDate.minusMonths(1) else selectedDate.minusYears(1) }) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "Previous period")
                    }
                    Text(rangeLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { selectedDate = if (period == FinancialPeriod.MONTHLY) selectedDate.plusMonths(1) else selectedDate.plusYears(1) }) {
                        Icon(Icons.Default.ChevronRight, contentDescription = "Next period")
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(periodText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        HorizontalDivider()
                        when (statement) {
                            FinancialStatement.PROFIT_LOSS -> {
                                MetricLine("Income", income, profile.currencyCode)
                                MetricLine("Expenses", expenses, profile.currencyCode)
                                MetricLine("Net Profit / (Loss)", netMovement, profile.currencyCode, true)
                                Text("Based on income and expense transactions recorded in the app. Not a tax or audited statement.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            FinancialStatement.CASH_FLOW -> {
                                MetricLine("Cash In", income, profile.currencyCode)
                                MetricLine("Cash Out", expenses, profile.currencyCode)
                                MetricLine("Net Cash Movement", netMovement, profile.currencyCode, true)
                                Text("This is the movement for the selected period, not the closing bank balance.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            FinancialStatement.BALANCE_SHEET -> {
                                MetricLine("Customer balances receivable (open invoices)", receivables, profile.currencyCode)
                                MetricLine("Payroll payable (selected period)", payrollDue, profile.currencyCode)
                                HorizontalDivider()
                                Text("Partial position only. A complete Balance Sheet also needs opening cash/bank balances, equipment and other assets, loans and other liabilities, and owner's capital. These are not yet recorded in the app.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            item {
                Text("Recorded transactions: " + transactions.size, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = {
                    onExportPdf(report, profile) { file -> ShareHelper.sharePdf(context, file, "$title PDF") }
                }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                    Spacer(Modifier.padding(4.dp))
                    Text("Export PDF")
                }
            }
        }
    }
}

@Composable
private fun MetricLine(label: String, amount: Double, currency: String, emphasize: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, modifier = Modifier.weight(1f), style = if (emphasize) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium, fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Normal)
        Text(Formatters.formatCurrency(amount, currency), style = if (emphasize) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium, fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Normal)
    }
}
