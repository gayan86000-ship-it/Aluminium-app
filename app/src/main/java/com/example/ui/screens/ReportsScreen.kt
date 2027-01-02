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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AttendanceEntity
import com.example.data.local.AttendanceStatus
import com.example.data.local.BusinessProfileEntity
import com.example.data.local.FinanceTransactionEntity
import com.example.data.local.FinanceType
import com.example.data.local.InvoiceWithDetails
import com.example.data.local.PaymentStatus
import com.example.data.local.QuotationWithDetails
import com.example.documents.ReportPdfSection
import com.example.documents.ShareHelper
import com.example.ui.components.BizFlowChartPoint
import com.example.ui.components.BizFlowChartStyle
import com.example.ui.components.BizFlowReportChart
import com.example.ui.components.AppDatePickerField
import com.example.ui.components.EmptyStateCard
import com.example.util.Formatters
import java.io.File
import java.time.LocalDate

enum class ReportType(val title: String) {
    DAILY_INCOME("Daily Income"),
    MONTHLY_INCOME("Monthly Income"),
    MONTHLY_EXPENSES("Monthly Expenses"),
    PROFIT_LOSS("Profit & Loss"),
    OUTSTANDING_PAYMENTS("Outstanding Customer Payments"),
    INVOICE_REPORTS("Invoice Reports"),
    QUOTATION_REPORTS("Quotation Reports"),
    EMPLOYEE_PAYROLL("Employee Payroll"),
    ATTENDANCE_REPORTS("Attendance Reports"),
    ADVANCE_REPORTS("Advance Reports")
}

/** Totals for the selected finance period; only recorded income and expenses are included. */
internal data class ProfitLossSummary(
    val totalIncome: Double,
    val totalExpenses: Double,
    val netProfit: Double
)

internal data class ReportExportAccess(
    val pdf: Boolean,
    val jpg: Boolean,
    val csv: Boolean
)

/** Free accounts may export PDF; advanced image and spreadsheet exports require Premium. */
internal fun reportExportAccess(canExportAdvanced: Boolean) = ReportExportAccess(
    pdf = true,
    jpg = canExportAdvanced,
    csv = canExportAdvanced
)

internal fun calculateProfitLossSummary(
    transactions: List<FinanceTransactionEntity>,
    startMillis: Long,
    endMillis: Long
): ProfitLossSummary {
    val periodTransactions = transactions.filter { it.transactionDateMillis in startMillis..endMillis }
    val income = Formatters.roundCurrency(
        periodTransactions.filter { it.type == FinanceType.INCOME }.sumOf { it.amount }
    )
    val expenses = Formatters.roundCurrency(
        periodTransactions.filter { it.type == FinanceType.EXPENSE }.sumOf { it.amount }
    )
    return ProfitLossSummary(
        totalIncome = income,
        totalExpenses = expenses,
        netProfit = Formatters.roundCurrency(income - expenses)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    profile: BusinessProfileEntity,
    invoices: List<InvoiceWithDetails>,
    quotations: List<QuotationWithDetails>,
    attendance: List<AttendanceEntity>,
    financeTransactions: List<FinanceTransactionEntity>,
    onExportPdf: (ReportPdfSection, BusinessProfileEntity, (File) -> Unit) -> Unit,
    onExportJpg: (ReportPdfSection, BusinessProfileEntity, (File) -> Unit) -> Unit,
    onExportCsv: (ReportPdfSection, (File) -> Unit) -> Unit,
    onOpenFinancialStatements: () -> Unit,
    canExportAdvanced: Boolean = false,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val exportAccess = reportExportAccess(canExportAdvanced)
    val cur = profile.currencyCode
    val today = remember { LocalDate.now() }
    var selectedType by remember { mutableStateOf(ReportType.MONTHLY_INCOME) }
    var startDateMillis by remember { mutableStateOf(Formatters.localDateToEpochMillis(today.withDayOfMonth(1))) }
    var endDateMillis by remember { mutableStateOf(Formatters.localDateToEpochMillis(today)) }

    val reportSection = remember(
        selectedType,
        startDateMillis,
        endDateMillis,
        invoices,
        quotations,
        attendance,
        financeTransactions,
        cur
    ) {
        buildReportSection(
            type = selectedType,
            startMillis = minOf(startDateMillis, endDateMillis),
            endMillis = maxOf(startDateMillis, endDateMillis) + 86_399_999L,
            dateRangeText = "${Formatters.formatDate(minOf(startDateMillis, endDateMillis))} to ${Formatters.formatDate(maxOf(startDateMillis, endDateMillis))}",
            currency = cur,
            invoices = invoices,
            quotations = quotations,
            attendance = attendance,
            finance = financeTransactions
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.primary,
                    navigationIconContentColor = MaterialTheme.colorScheme.primary,
                    actionIconContentColor = MaterialTheme.colorScheme.primary
                ),
                title = { Text("Business Reports") },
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
            item {
                Button(
                    onClick = onOpenFinancialStatements,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Financial Statements • Balance Sheet • Cash Flow")
                }
            }

            if (!canExportAdvanced) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Text(
                            "Free accounts can export PDF reports. Premium unlocks JPG and CSV downloads.",
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item {
                Text("Select Report Type", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ReportType.entries) { rt ->
                        FilterChip(
                            selected = selectedType == rt,
                            onClick = { selectedType = rt },
                            label = { Text(rt.title) }
                        )
                    }
                }
            }

            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Date Range", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        AppDatePickerField(
                            label = "From",
                            dateMillis = startDateMillis,
                            onDateSelected = { startDateMillis = it }
                        )
                        AppDatePickerField(
                            label = "To",
                            dateMillis = endDateMillis,
                            onDateSelected = { endDateMillis = it }
                        )
                    }
                }
            }

            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(reportSection.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Period: ${reportSection.dateRangeLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        HorizontalDivider()
                        reportSection.summaryMetrics.forEach { (k, v) ->
                            SummaryRow(k, v, bold = true)
                        }
                    }
                }
            }

            item {
                val periodStart = minOf(startDateMillis, endDateMillis)
                val periodEnd = maxOf(startDateMillis, endDateMillis) + 86_399_999L
                val chartSpec = when (selectedType) {
                    ReportType.DAILY_INCOME, ReportType.MONTHLY_INCOME -> {
                        val points = financeTransactions
                            .filter { it.type == FinanceType.INCOME && it.transactionDateMillis in periodStart..periodEnd }
                            .groupBy { Formatters.formatDate(it.transactionDateMillis) }
                            .entries.sortedBy { (_, dayTransactions) -> dayTransactions.minOf { it.transactionDateMillis } }
                            .takeLast(7)
                            .map { (label, entries) -> BizFlowChartPoint(label, entries.sumOf { it.amount }) }
                        Triple("Income Trend", points, BizFlowChartStyle.LINE)
                    }
                    ReportType.MONTHLY_EXPENSES -> {
                        val points = financeTransactions
                            .filter { it.type == FinanceType.EXPENSE && it.transactionDateMillis in periodStart..periodEnd }
                            .groupBy { it.category.ifBlank { "Uncategorised" } }
                            .entries.sortedByDescending { it.value.sumOf { tx -> tx.amount } }
                            .take(7)
                            .map { (label, entries) -> BizFlowChartPoint(label, entries.sumOf { it.amount }) }
                        Triple("Expenses by Category", points, BizFlowChartStyle.DONUT)
                    }
                    ReportType.PROFIT_LOSS -> {
                        val summary = calculateProfitLossSummary(financeTransactions, periodStart, periodEnd)
                        Triple(
                            "Profit & Loss Overview",
                            listOf(
                                BizFlowChartPoint("Income", summary.totalIncome),
                                BizFlowChartPoint("Expenses", summary.totalExpenses),
                                BizFlowChartPoint("Net", summary.netProfit)
                            ),
                            BizFlowChartStyle.WATERFALL
                        )
                    }
                    ReportType.OUTSTANDING_PAYMENTS -> {
                        val points = invoices.filter { it.invoice.remainingBalance > 0.01 }
                            .sortedByDescending { it.invoice.remainingBalance }
                            .take(7)
                            .map { BizFlowChartPoint(it.invoice.customerName.ifBlank { it.invoice.invoiceNumber }, it.invoice.remainingBalance) }
                        Triple("Outstanding by Customer", points, BizFlowChartStyle.BAR)
                    }
                    ReportType.ATTENDANCE_REPORTS -> {
                        val period = attendance.filter { it.workDateMillis in periodStart..periodEnd }
                        Triple(
                            "Attendance Breakdown",
                            listOf(
                                BizFlowChartPoint("Full day", period.count { it.status == AttendanceStatus.FULL_DAY }.toDouble()),
                                BizFlowChartPoint("Half day", period.count { it.status == AttendanceStatus.HALF_DAY }.toDouble()),
                                BizFlowChartPoint("Absent", period.count { it.status == AttendanceStatus.ABSENT }.toDouble())
                            ),
                            BizFlowChartStyle.PIE
                        )
                    }
                    ReportType.EMPLOYEE_PAYROLL -> {
                        val period = attendance.filter { it.workDateMillis in periodStart..periodEnd }
                        Triple(
                            "Payroll Summary",
                            listOf(
                                BizFlowChartPoint("Gross earned", period.sumOf { it.grossEarnings }),
                                BizFlowChartPoint("Advances", period.sumOf { it.advanceAmount }),
                                BizFlowChartPoint("Balance due", period.sumOf { it.remainingBalance })
                            ),
                            BizFlowChartStyle.COLUMN
                        )
                    }
                    ReportType.INVOICE_REPORTS -> {
                        val period = invoices.filter { it.invoice.invoiceDateMillis in periodStart..periodEnd }
                        Triple(
                            "Invoice Value & Outstanding",
                            listOf(
                                BizFlowChartPoint("Invoice value", period.sumOf { it.invoice.netTotal }),
                                BizFlowChartPoint("Outstanding", period.sumOf { it.invoice.remainingBalance })
                            ),
                            BizFlowChartStyle.COLUMN
                        )
                    }
                    ReportType.QUOTATION_REPORTS -> {
                        val period = quotations.filter { it.quotation.quotationDateMillis in periodStart..periodEnd }
                        Triple(
                            "Quotation Values",
                            period.sortedByDescending { it.quotation.grandTotal }.take(7)
                                .map { BizFlowChartPoint(it.quotation.quotationNumber, it.quotation.grandTotal) },
                            BizFlowChartStyle.BAR
                        )
                    }
                    ReportType.ADVANCE_REPORTS -> {
                        val period = attendance.filter { it.workDateMillis in periodStart..periodEnd && it.advanceAmount > 0.0 }
                        Triple(
                            "Employee Advances",
                            period.groupBy { it.employeeNameSnapshot }
                                .entries.sortedByDescending { it.value.sumOf { row -> row.advanceAmount } }
                                .take(7)
                                .map { (name, rows) -> BizFlowChartPoint(name, rows.sumOf { it.advanceAmount }) },
                            BizFlowChartStyle.BAR
                        )
                    }
                }
                BizFlowReportChart(title = chartSpec.first, points = chartSpec.second, style = chartSpec.third)
            }

            item {
                Button(
                    onClick = {
                        onExportPdf(reportSection, profile) { file ->
                            ShareHelper.sharePdf(context, file, "${reportSection.title} PDF")
                        }
                    },
                    enabled = exportAccess.pdf,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("export_report_pdf_btn")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Export Report as PDF")
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                    onClick = {
                        onExportJpg(reportSection, profile) { file ->
                            ShareHelper.shareImageJpgToWhatsApp(context, file, "${reportSection.title} JPG")
                        }
                    },
                    enabled = exportAccess.jpg,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("export_report_jpg_btn")
                ) {
                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("JPG")
                }
                Button(
                    onClick = {
                        onExportCsv(reportSection) { file ->
                            ShareHelper.shareCsv(context, file, "${reportSection.title} CSV")
                        }
                    },
                    enabled = exportAccess.csv,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("export_report_csv_btn")
                ) {
                    Icon(Icons.Default.TableView, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("CSV")
                    }
                }
            }

            if (reportSection.rows.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Assessment,
                        title = "No Records in Date Range",
                        subtitle = "Adjust the date range above to include matching records."
                    )
                }
            } else {
                items(reportSection.rows) { row ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            row.forEachIndexed { idx, value ->
                                val header = reportSection.columnHeaders.getOrElse(idx) { "" }
                                Text(
                                    text = "$header: $value",
                                    style = if (idx == 0) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
                                    fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildReportSection(
    type: ReportType,
    startMillis: Long,
    endMillis: Long,
    dateRangeText: String,
    currency: String,
    invoices: List<InvoiceWithDetails>,
    quotations: List<QuotationWithDetails>,
    attendance: List<AttendanceEntity>,
    finance: List<FinanceTransactionEntity>
): ReportPdfSection {
    return when (type) {
        ReportType.DAILY_INCOME -> {
            val incomes = finance.filter {
                it.type == FinanceType.INCOME && it.transactionDateMillis in startMillis..endMillis
            }
            val grouped = incomes.groupBy { Formatters.formatDate(it.transactionDateMillis) }
            val rows = grouped.entries
                .sortedBy { (_, dayTransactions) -> dayTransactions.minOf { it.transactionDateMillis } }
                .map { (date, list) ->
                listOf(date, list.size.toString(), Formatters.formatCurrency(list.sumOf { it.amount }, currency))
            }
            ReportPdfSection(
                title = "Daily Income Report",
                dateRangeLabel = dateRangeText,
                summaryMetrics = listOf(
                    "Total Income" to Formatters.formatCurrency(incomes.sumOf { it.amount }, currency),
                    "Days Active" to grouped.size.toString(),
                    "Entries" to incomes.size.toString()
                ),
                columnHeaders = listOf("Date", "Entries", "Total Income"),
                columnWeights = listOf(1.2f, 0.8f, 1.4f),
                rows = rows
            )
        }

        ReportType.MONTHLY_INCOME -> {
            val incomes = finance.filter {
                it.type == FinanceType.INCOME && it.transactionDateMillis in startMillis..endMillis
            }
            ReportPdfSection(
                title = "Monthly Income Report",
                dateRangeLabel = dateRangeText,
                summaryMetrics = listOf(
                    "Total Income" to Formatters.formatCurrency(incomes.sumOf { it.amount }, currency),
                    "Transactions" to incomes.size.toString()
                ),
                columnHeaders = listOf("Date", "Category", "Description", "Amount"),
                columnWeights = listOf(0.9f, 1.0f, 1.8f, 1.1f),
                rows = incomes.map {
                    listOf(
                        Formatters.formatDate(it.transactionDateMillis),
                        it.category,
                        it.description,
                        Formatters.formatCurrency(it.amount, currency)
                    )
                }
            )
        }

        ReportType.MONTHLY_EXPENSES -> {
            val expenses = finance.filter {
                it.type == FinanceType.EXPENSE && it.transactionDateMillis in startMillis..endMillis
            }
            ReportPdfSection(
                title = "Monthly Expenses Report",
                dateRangeLabel = dateRangeText,
                summaryMetrics = listOf(
                    "Total Expenses" to Formatters.formatCurrency(expenses.sumOf { it.amount }, currency),
                    "Transactions" to expenses.size.toString()
                ),
                columnHeaders = listOf("Date", "Category", "Description", "Amount"),
                columnWeights = listOf(0.9f, 1.0f, 1.8f, 1.1f),
                rows = expenses.map {
                    listOf(
                        Formatters.formatDate(it.transactionDateMillis),
                        it.category,
                        it.description,
                        Formatters.formatCurrency(it.amount, currency)
                    )
                }
            )
        }

        ReportType.PROFIT_LOSS -> {
            val periodTransactions = finance.filter {
                it.transactionDateMillis in startMillis..endMillis &&
                    it.type in setOf(FinanceType.INCOME, FinanceType.EXPENSE)
            }
            val summary = calculateProfitLossSummary(finance, startMillis, endMillis)
            val rows = periodTransactions
                .groupBy { it.type to it.category }
                .entries
                .sortedWith(compareBy({ it.key.first }, { it.key.second.lowercase() }))
                .map { (key, entries) ->
                    listOf(
                        if (key.first == FinanceType.INCOME) "Income" else "Expense",
                        key.second,
                        entries.size.toString(),
                        Formatters.formatCurrency(entries.sumOf { it.amount }, currency)
                    )
                }
            ReportPdfSection(
                title = "Profit & Loss Statement",
                dateRangeLabel = dateRangeText,
                summaryMetrics = listOf(
                    "Total Income" to Formatters.formatCurrency(summary.totalIncome, currency),
                    "Total Expenses" to Formatters.formatCurrency(summary.totalExpenses, currency),
                    "Net Profit / (Loss)" to Formatters.formatCurrency(summary.netProfit, currency)
                ),
                columnHeaders = listOf("Type", "Category", "Transactions", "Amount"),
                columnWeights = listOf(0.8f, 1.3f, 0.9f, 1.1f),
                rows = rows
            )
        }

        ReportType.OUTSTANDING_PAYMENTS -> {
            val pending = invoices.filter { it.invoice.remainingBalance > 0.01 }
            ReportPdfSection(
                title = "Outstanding Customer Payments",
                dateRangeLabel = "All Open Balances",
                summaryMetrics = listOf(
                    "Total Outstanding" to Formatters.formatCurrency(pending.sumOf { it.invoice.remainingBalance }, currency),
                    "Open Invoices" to pending.size.toString()
                ),
                columnHeaders = listOf("Invoice #", "Customer", "Date", "Net Total", "Balance Due"),
                columnWeights = listOf(0.8f, 1.3f, 0.9f, 1.0f, 1.0f),
                rows = pending.map {
                    val i = it.invoice
                    listOf(
                        i.invoiceNumber,
                        i.customerName,
                        Formatters.formatDate(i.invoiceDateMillis),
                        Formatters.formatCurrency(i.netTotal, currency),
                        Formatters.formatCurrency(i.remainingBalance, currency)
                    )
                }
            )
        }

        ReportType.INVOICE_REPORTS -> {
            val filtered = invoices.filter { it.invoice.invoiceDateMillis in startMillis..endMillis }
            ReportPdfSection(
                title = "Invoice Summary Report",
                dateRangeLabel = dateRangeText,
                summaryMetrics = listOf(
                    "Invoices" to filtered.size.toString(),
                    "Total Value" to Formatters.formatCurrency(filtered.sumOf { it.invoice.netTotal }, currency),
                    "Balance Due" to Formatters.formatCurrency(filtered.sumOf { it.invoice.remainingBalance }, currency)
                ),
                columnHeaders = listOf("Invoice #", "Customer", "Date", "Status", "Total"),
                columnWeights = listOf(0.8f, 1.3f, 0.9f, 0.9f, 1.1f),
                rows = filtered.map {
                    val i = it.invoice
                    listOf(
                        i.invoiceNumber,
                        i.customerName,
                        Formatters.formatDate(i.invoiceDateMillis),
                        PaymentStatus.label(i.paymentStatus),
                        Formatters.formatCurrency(i.netTotal, currency)
                    )
                }
            )
        }

        ReportType.QUOTATION_REPORTS -> {
            val filtered = quotations.filter { it.quotation.quotationDateMillis in startMillis..endMillis }
            ReportPdfSection(
                title = "Quotation Summary Report",
                dateRangeLabel = dateRangeText,
                summaryMetrics = listOf(
                    "Quotations" to filtered.size.toString(),
                    "Total Value" to Formatters.formatCurrency(filtered.sumOf { it.quotation.grandTotal }, currency)
                ),
                columnHeaders = listOf("Quote #", "Customer", "Date", "Validity", "Grand Total"),
                columnWeights = listOf(0.8f, 1.4f, 0.9f, 0.8f, 1.1f),
                rows = filtered.map {
                    val q = it.quotation
                    listOf(
                        q.quotationNumber,
                        q.customerName,
                        Formatters.formatDate(q.quotationDateMillis),
                        q.validityPeriod,
                        Formatters.formatCurrency(q.grandTotal, currency)
                    )
                }
            )
        }

        ReportType.EMPLOYEE_PAYROLL -> {
            val filtered = attendance.filter { it.workDateMillis in startMillis..endMillis }
            ReportPdfSection(
                title = "Employee Payroll Report",
                dateRangeLabel = dateRangeText,
                summaryMetrics = listOf(
                    "Gross Earned" to Formatters.formatCurrency(filtered.sumOf { it.grossEarnings }, currency),
                    "Advances" to Formatters.formatCurrency(filtered.sumOf { it.advanceAmount }, currency),
                    "Balance Due" to Formatters.formatCurrency(filtered.sumOf { it.remainingBalance }, currency)
                ),
                columnHeaders = listOf("Date", "Employee", "Earned", "OT", "Balance"),
                columnWeights = listOf(0.9f, 1.3f, 1.0f, 0.9f, 1.0f),
                rows = filtered.map {
                    listOf(
                        Formatters.formatDate(it.workDateMillis),
                        it.employeeNameSnapshot,
                        Formatters.formatCurrency(it.earnedWage, currency),
                        Formatters.formatCurrency(it.otAmount, currency),
                        Formatters.formatCurrency(it.remainingBalance, currency)
                    )
                }
            )
        }

        ReportType.ATTENDANCE_REPORTS -> {
            val filtered = attendance.filter { it.workDateMillis in startMillis..endMillis }
            ReportPdfSection(
                title = "Attendance Report",
                dateRangeLabel = dateRangeText,
                summaryMetrics = listOf(
                    "Full Days" to filtered.count { it.status == AttendanceStatus.FULL_DAY }.toString(),
                    "Half Days" to filtered.count { it.status == AttendanceStatus.HALF_DAY }.toString(),
                    "Absent" to filtered.count { it.status == AttendanceStatus.ABSENT }.toString()
                ),
                columnHeaders = listOf("Date", "Employee", "Status", "OT Amount", "Notes"),
                columnWeights = listOf(0.9f, 1.3f, 0.9f, 1.0f, 1.0f),
                rows = filtered.map {
                    listOf(
                        Formatters.formatDate(it.workDateMillis),
                        it.employeeNameSnapshot,
                        AttendanceStatus.label(it.status),
                        Formatters.formatCurrency(it.otAmount, currency),
                        it.notes.ifBlank { "-" }
                    )
                }
            )
        }

        ReportType.ADVANCE_REPORTS -> {
            val filtered = attendance.filter {
                it.workDateMillis in startMillis..endMillis && it.advanceAmount > 0.0
            }
            ReportPdfSection(
                title = "Employee Advance Report",
                dateRangeLabel = dateRangeText,
                summaryMetrics = listOf(
                    "Total Advances" to Formatters.formatCurrency(filtered.sumOf { it.advanceAmount }, currency),
                    "Entries" to filtered.size.toString()
                ),
                columnHeaders = listOf("Date", "Employee", "Advance Amount", "Notes"),
                columnWeights = listOf(0.9f, 1.4f, 1.2f, 1.4f),
                rows = filtered.map {
                    listOf(
                        Formatters.formatDate(it.workDateMillis),
                        it.employeeNameSnapshot,
                        Formatters.formatCurrency(it.advanceAmount, currency),
                        it.notes.ifBlank { "-" }
                    )
                }
            )
        }
    }
}
