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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.local.FinancialPositionItemEntity
import com.example.data.local.FinancialPositionType
import com.example.data.local.InvoiceWithDetails
import com.example.documents.ReportPdfSection
import com.example.documents.ShareHelper
import com.example.util.Formatters
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal fun calculateReceivablesAsOf(
    invoices: List<InvoiceWithDetails>,
    asOfMillis: Long
): Double = invoices.asSequence()
    .filter { it.invoice.invoiceDateMillis <= asOfMillis }
    .sumOf { details ->
        val paidByDate = details.invoice.advancePayment + details.payments
            .asSequence()
            .filter { it.paymentDateMillis <= asOfMillis }
            .sumOf { it.amount }
        maxOf(0.0, details.invoice.netTotal - paidByDate)
    }

private enum class FinancialStatement { PROFIT_LOSS, CASH_FLOW, BALANCE_SHEET }
private enum class FinancialPeriod { MONTHLY, YEARLY }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinancialStatementsScreen(
    profile: BusinessProfileEntity,
    invoices: List<InvoiceWithDetails>,
    attendance: List<AttendanceEntity>,
    financeTransactions: List<FinanceTransactionEntity>,
    financialPositionItems: List<FinancialPositionItemEntity>,
    onSavePositionItem: (FinancialPositionItemEntity) -> Unit,
    onDeletePositionItem: (Long) -> Unit,
    onExportPdf: (ReportPdfSection, BusinessProfileEntity, (File) -> Unit) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var statement by remember { mutableStateOf(FinancialStatement.PROFIT_LOSS) }
    var period by remember { mutableStateOf(FinancialPeriod.MONTHLY) }
    var selectedDate by remember { mutableStateOf(LocalDate.now().withDayOfMonth(1)) }
    var showPositionDialog by remember { mutableStateOf(false) }
    var editingPosition by remember { mutableStateOf<FinancialPositionItemEntity?>(null) }
    var positionType by remember { mutableStateOf(FinancialPositionType.CASH) }
    var positionName by remember { mutableStateOf("") }
    var positionAmount by remember { mutableStateOf("") }
    var positionNotes by remember { mutableStateOf("") }

    val startDate = if (period == FinancialPeriod.MONTHLY) selectedDate.withDayOfMonth(1) else selectedDate.withDayOfYear(1)
    val endDate = if (period == FinancialPeriod.MONTHLY) selectedDate.withDayOfMonth(selectedDate.lengthOfMonth()) else selectedDate.withDayOfYear(selectedDate.lengthOfYear())
    val startMillis = startDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val endMillis = endDate.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1
    val rangeLabel = if (period == FinancialPeriod.MONTHLY) selectedDate.format(DateTimeFormatter.ofPattern("MMMM yyyy")) else selectedDate.year.toString()

    val transactions = financeTransactions.filter { it.transactionDateMillis in startMillis..endMillis }
    val income = transactions.filter { it.type == FinanceType.INCOME }.sumOf { it.amount }
    val expenses = transactions.filter { it.type == FinanceType.EXPENSE }.sumOf { it.amount }
    val netMovement = income - expenses
    val incomeByCategory = transactions
        .filter { it.type == FinanceType.INCOME }
        .groupBy { it.category.ifBlank { "Uncategorized" } }
        .mapValues { (_, entries) -> entries.sumOf { it.amount } }
        .toList()
        .sortedByDescending { it.second }
    val expensesByCategory = transactions
        .filter { it.type == FinanceType.EXPENSE }
        .groupBy { it.category.ifBlank { "Uncategorized" } }
        .mapValues { (_, entries) -> entries.sumOf { it.amount } }
        .toList()
        .sortedByDescending { it.second }
    val positionsAsOf = financialPositionItems.filter { it.asOfDateMillis <= endMillis }
    val cashEntries = positionsAsOf.filter { it.type == FinancialPositionType.CASH || it.type == FinancialPositionType.BANK }
    val firstCashDate = cashEntries.minOfOrNull { it.asOfDateMillis }
    val trackingStartDate = firstCashDate ?: financeTransactions.minOfOrNull { it.transactionDateMillis }
    val openingCashBase = cashEntries.sumOf { it.amount }
    val movementSinceOpening = if (trackingStartDate == null) 0.0 else
        financeTransactions.filter { it.transactionDateMillis in trackingStartDate..endMillis }
            .sumOf { if (it.type == FinanceType.INCOME) it.amount else -it.amount }
    val cashBalance = openingCashBase + movementSinceOpening
    val retainedEarnings = movementSinceOpening
    val otherAssets = positionsAsOf.filter { it.type == FinancialPositionType.ASSET }.sumOf { it.amount }
    val liabilities = positionsAsOf.filter { it.type == FinancialPositionType.LIABILITY }.sumOf { it.amount }
    val ownerCapital = positionsAsOf.filter { it.type == FinancialPositionType.EQUITY }.sumOf { it.amount }
    // Reconstruct the balance at the report date; do not use today's remainingBalance
    // for a historical statement because payments may have been received later.
    val receivables = calculateReceivablesAsOf(invoices, endMillis)
    val totalAssets = cashBalance + otherAssets + receivables
    val totalEquityAndLiabilities = liabilities + ownerCapital + retainedEarnings
    val difference = totalAssets - totalEquityAndLiabilities

    val openingCash = if (trackingStartDate == null) 0.0 else {
        val movementBetween = financeTransactions.filter {
            if (trackingStartDate < startMillis) it.transactionDateMillis in trackingStartDate until startMillis
            else it.transactionDateMillis in startMillis until trackingStartDate
        }.sumOf { if (it.type == FinanceType.INCOME) it.amount else -it.amount }
        if (trackingStartDate < startMillis) openingCashBase + movementBetween
        else openingCashBase - movementBetween
    }
    val closingCash = openingCash + netMovement

    val title = when (statement) {
        FinancialStatement.PROFIT_LOSS -> "Profit & Loss Statement"
        FinancialStatement.CASH_FLOW -> "Cash Flow Statement"
        FinancialStatement.BALANCE_SHEET -> "Balance Sheet"
    }
    val periodText = "$rangeLabel (" + period.name.lowercase() + ")"
    val metrics = when (statement) {
        FinancialStatement.PROFIT_LOSS -> listOf(
            "Recorded income" to Formatters.formatCurrency(income, profile.currencyCode),
            "Recorded expenses" to Formatters.formatCurrency(expenses, profile.currencyCode),
            "Net profit / (loss)" to Formatters.formatCurrency(netMovement, profile.currencyCode)
        )
        FinancialStatement.CASH_FLOW -> listOf(
            "Opening cash / bank" to Formatters.formatCurrency(openingCash, profile.currencyCode),
            "Cash received" to Formatters.formatCurrency(income, profile.currencyCode),
            "Cash paid" to Formatters.formatCurrency(expenses, profile.currencyCode),
            "Closing cash / bank (estimated)" to Formatters.formatCurrency(closingCash, profile.currencyCode)
        )
        FinancialStatement.BALANCE_SHEET -> listOf(
            "Cash and bank" to Formatters.formatCurrency(cashBalance, profile.currencyCode),
            "Other assets" to Formatters.formatCurrency(otherAssets, profile.currencyCode),
            "Customer receivables (as of report date)" to Formatters.formatCurrency(receivables, profile.currencyCode),
            "Total assets" to Formatters.formatCurrency(totalAssets, profile.currencyCode),
            "Liabilities entered" to Formatters.formatCurrency(liabilities, profile.currencyCode),
            "Owner's capital entered" to Formatters.formatCurrency(ownerCapital, profile.currencyCode),
            "Recorded retained earnings" to Formatters.formatCurrency(retainedEarnings, profile.currencyCode),
            "Assets less liabilities and equity" to Formatters.formatCurrency(difference, profile.currencyCode)
        )
    }
    val profitLossRows = buildList {
        add(listOf("INCOME BY CATEGORY", ""))
        incomeByCategory.forEach { (category, amount) ->
            add(listOf(category, Formatters.formatCurrency(amount, profile.currencyCode)))
        }
        if (incomeByCategory.isEmpty()) add(listOf("No income recorded", Formatters.formatCurrency(0.0, profile.currencyCode)))
        add(listOf("TOTAL INCOME", Formatters.formatCurrency(income, profile.currencyCode)))
        add(listOf("EXPENSES BY CATEGORY", ""))
        expensesByCategory.forEach { (category, amount) ->
            add(listOf(category, Formatters.formatCurrency(amount, profile.currencyCode)))
        }
        if (expensesByCategory.isEmpty()) add(listOf("No expenses recorded", Formatters.formatCurrency(0.0, profile.currencyCode)))
        add(listOf("TOTAL EXPENSES", Formatters.formatCurrency(expenses, profile.currencyCode)))
        add(listOf("NET PROFIT / (LOSS)", Formatters.formatCurrency(netMovement, profile.currencyCode)))
    }
    val report = ReportPdfSection(
        title = title,
        dateRangeLabel = periodText,
        summaryMetrics = metrics,
        columnHeaders = listOf("Item", "Amount"),
        columnWeights = listOf(2f, 1f),
        rows = if (statement == FinancialStatement.PROFIT_LOSS) profitLossRows else metrics.map { listOf(it.first, it.second) }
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
            if (statement == FinancialStatement.BALANCE_SHEET) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Balance Sheet Entries",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Enter the business assets, cash and bank balances, loans or other liabilities, and owner's capital here. These entries will be included in the Balance Sheet totals.",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Button(
                                onClick = {
                                    editingPosition = null
                                    positionType = FinancialPositionType.ASSET
                                    positionName = ""
                                    positionAmount = ""
                                    positionNotes = ""
                                    showPositionDialog = true
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.height(4.dp))
                                Text("Add Asset / Bank / Loan / Capital")
                            }
                        }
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
                                HorizontalDivider()
                                Text("Income by category", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                if (incomeByCategory.isEmpty()) {
                                    Text("No income recorded for this period.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    incomeByCategory.forEach { (category, amount) ->
                                        MetricLine(category, amount, profile.currencyCode)
                                    }
                                }
                                HorizontalDivider()
                                Text("Expenses by category", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                if (expensesByCategory.isEmpty()) {
                                    Text("No expenses recorded for this period.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    expensesByCategory.forEach { (category, amount) ->
                                        MetricLine(category, amount, profile.currencyCode)
                                    }
                                }
                                Text("Based on recorded income and expense transactions. This is a management report, not a tax or audited statement.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            FinancialStatement.CASH_FLOW -> {
                                MetricLine("Opening cash / bank", openingCash, profile.currencyCode)
                                MetricLine("Cash In", income, profile.currencyCode)
                                MetricLine("Cash Out", expenses, profile.currencyCode)
                                MetricLine("Closing cash / bank (estimated)", closingCash, profile.currencyCode, true)
                                Text("Enter opening cash and bank balances below. The closing balance is estimated from those balances and recorded transactions.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            FinancialStatement.BALANCE_SHEET -> {
                                MetricLine("Cash and bank", cashBalance, profile.currencyCode)
                                MetricLine("Other assets", otherAssets, profile.currencyCode)
                                MetricLine("Customer receivables (currently open)", receivables, profile.currencyCode)
                                MetricLine("TOTAL ASSETS", totalAssets, profile.currencyCode, true)
                                HorizontalDivider()
                                MetricLine("Liabilities entered", liabilities, profile.currencyCode)
                                MetricLine("Owner's capital entered", ownerCapital, profile.currencyCode)
                                MetricLine("Recorded retained earnings", retainedEarnings, profile.currencyCode)
                                MetricLine("Assets less liabilities and equity", difference, profile.currencyCode, true)
                                Text("This is a management estimate, not an audited statement. Receivables use current open invoice balances; enter loans, unpaid bills, equipment and capital below. Check the difference to reconcile missing entries.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            if (statement == FinancialStatement.BALANCE_SHEET || statement == FinancialStatement.CASH_FLOW) {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Opening balances and position records", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        IconButton(onClick = {
                            editingPosition = null
                            positionType = FinancialPositionType.CASH
                            positionName = ""
                            positionAmount = ""
                            positionNotes = ""
                            showPositionDialog = true
                        }) { Icon(Icons.Default.Add, contentDescription = "Add record") }
                    }
                    Text("Add each cash/bank account opening balance, asset, liability or owner's capital. Edit an existing record instead of adding a duplicate.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    positionsAsOf.forEach { item ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, fontWeight = FontWeight.Medium)
                                Text(positionTypeLabel(item.type), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(Formatters.formatCurrency(item.amount, profile.currencyCode), style = MaterialTheme.typography.bodyMedium)
                            }
                            IconButton(onClick = {
                                editingPosition = item
                                positionType = item.type
                                positionName = item.name
                                positionAmount = item.amount.toString()
                                positionNotes = item.notes
                                showPositionDialog = true
                            }) { Icon(Icons.Default.Edit, contentDescription = "Edit") }
                            IconButton(onClick = { onDeletePositionItem(item.id) }) { Icon(Icons.Default.Delete, contentDescription = "Delete") }
                        }
                        HorizontalDivider()
                    }
                    if (positionsAsOf.isEmpty()) {
                        Text("No opening balances or position records entered yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                Text("Recorded transactions: " + transactions.size, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = {
                    onExportPdf(report, profile) { file -> ShareHelper.sharePdf(context, file, "$title PDF") }
                }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                    Spacer(Modifier.height(4.dp))
                    Text("Export PDF")
                }
            }
        }
    }

    if (showPositionDialog) {
        AlertDialog(
            onDismissRequest = { showPositionDialog = false },
            title = { Text(if (editingPosition == null) "Add balance sheet record" else "Edit balance sheet record") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Category", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(positionType == FinancialPositionType.CASH, { positionType = FinancialPositionType.CASH }, label = { Text("Cash / Bank") })
                        FilterChip(positionType == FinancialPositionType.ASSET, { positionType = FinancialPositionType.ASSET }, label = { Text("Asset") })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(positionType == FinancialPositionType.LIABILITY, { positionType = FinancialPositionType.LIABILITY }, label = { Text("Liability") })
                        FilterChip(positionType == FinancialPositionType.EQUITY, { positionType = FinancialPositionType.EQUITY }, label = { Text("Owner Capital") })
                    }
                    OutlinedTextField(
                        value = positionName,
                        onValueChange = { positionName = it },
                        label = { Text("Name / Description") },
                        placeholder = {
                            Text(
                                when (positionType) {
                                    FinancialPositionType.CASH -> "e.g. Cash in Hand"
                                    FinancialPositionType.BANK -> "e.g. Commercial Bank Account"
                                    FinancialPositionType.ASSET -> "e.g. Vehicle, Tools, Machinery, Stock"
                                    FinancialPositionType.LIABILITY -> "e.g. Bank Loan, Supplier Balance"
                                    FinancialPositionType.EQUITY -> "e.g. Opening Capital, Owner Investment"
                                    else -> "Enter a name"
                                }
                            )
                        },
                        singleLine = true
                    )
                    OutlinedTextField(value = positionAmount, onValueChange = { positionAmount = it }, label = { Text("Amount (" + profile.currencyCode + ")") }, singleLine = true)
                    OutlinedTextField(value = positionNotes, onValueChange = { positionNotes = it }, label = { Text("Notes (optional)") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val amount = positionAmount.toDoubleOrNull()
                    if (positionName.isNotBlank() && amount != null && amount > 0.0) {
                        onSavePositionItem(
                            FinancialPositionItemEntity(
                                id = editingPosition?.id ?: 0L,
                                type = positionType,
                                name = positionName.trim(),
                                amount = amount,
                                asOfDateMillis = editingPosition?.asOfDateMillis ?: System.currentTimeMillis(),
                                notes = positionNotes.trim()
                            )
                        )
                        showPositionDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showPositionDialog = false }) { Text("Cancel") } }
        )
    }
}

private fun positionTypeLabel(type: String): String = when (type) {
    FinancialPositionType.CASH -> "Cash Opening Balance"
    FinancialPositionType.BANK -> "Bank Opening Balance"
    FinancialPositionType.ASSET -> "Asset"
    FinancialPositionType.LIABILITY -> "Liability"
    FinancialPositionType.EQUITY -> "Owner's Capital"
    else -> type
}

@Composable
private fun MetricLine(label: String, amount: Double, currency: String, emphasize: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, modifier = Modifier.weight(1f), style = if (emphasize) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium, fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Normal)
        Text(Formatters.formatCurrency(amount, currency), style = if (emphasize) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium, fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Normal)
    }
}
