package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.FinanceTransactionEntity
import com.example.data.local.FinanceType
import com.example.ui.components.AppDatePickerField
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.ErrorRedBg
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenBg
import com.example.ui.theme.TealSecondary
import com.example.util.Formatters
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun FinanceScreen(
    transactions: List<FinanceTransactionEntity>,
    currencyCode: String,
    onSaveTransaction: (FinanceTransactionEntity) -> Unit,
    onDeleteTransaction: (FinanceTransactionEntity) -> Unit,
    onOpenReports: () -> Unit,
    onOpenAccounts: () -> Unit,
    modifier: Modifier = Modifier
) {
    val today = remember { LocalDate.now() }
    var selectedYear by remember { mutableStateOf(today.year) }
    var selectedMonth by remember { mutableStateOf(today.monthValue) }
    var filterType by remember { mutableStateOf<String?>(null) }
    var dialogInitialType by remember { mutableStateOf(FinanceType.EXPENSE) }
    var editingTx by remember { mutableStateOf<FinanceTransactionEntity?>(null) }
    var showFormDialog by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<FinanceTransactionEntity?>(null) }

    val monthTransactions = remember(transactions, selectedYear, selectedMonth, filterType) {
        transactions.filter {
            it.year == selectedYear &&
                it.month == selectedMonth &&
                (filterType == null || it.type == filterType)
        }
    }

    val monthlyIncome = remember(transactions, selectedYear, selectedMonth) {
        Formatters.roundCurrency(
            transactions.filter { it.year == selectedYear && it.month == selectedMonth && it.type == FinanceType.INCOME }
                .sumOf { it.amount }
        )
    }
    val monthlyExpense = remember(transactions, selectedYear, selectedMonth) {
        Formatters.roundCurrency(
            transactions.filter { it.year == selectedYear && it.month == selectedMonth && it.type == FinanceType.EXPENSE }
                .sumOf { it.amount }
        )
    }
    val netBalance = Formatters.roundCurrency(monthlyIncome - monthlyExpense)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Finance", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Income, Expenses & Cashflow", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedButton(
                    onClick = onOpenReports,
                    modifier = Modifier.testTag("finance_open_reports_btn")
                ) {
                    Icon(Icons.Default.Assessment, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reports")
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onOpenAccounts,
                modifier = Modifier.fillMaxWidth().testTag("finance_open_accounts_btn")
            ) {
                Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Cash, Bank & Assets")
            }
        }

        // Month selector & summary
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
                            selectedYear = prev.year
                            selectedMonth = prev.monthValue
                        }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous Month")
                        }
                        Text(
                            Formatters.formatMonthYear(selectedYear, selectedMonth),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = {
                            val next = YearMonth.of(selectedYear, selectedMonth).plusMonths(1)
                            selectedYear = next.year
                            selectedMonth = next.monthValue
                        }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next Month")
                        }
                    }

                    HorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Income", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                Formatters.formatCurrency(monthlyIncome, currencyCode),
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                                fontWeight = FontWeight.Bold,
                                color = SuccessGreen
                            )
                        }
                        Column {
                            Text("Expenses", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                Formatters.formatCurrency(monthlyExpense, currencyCode),
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                                fontWeight = FontWeight.Bold,
                                color = ErrorRed
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Net", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                Formatters.formatCurrency(netBalance, currencyCode),
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                                fontWeight = FontWeight.Bold,
                                color = if (netBalance >= 0.0) TealSecondary else ErrorRed
                            )
                        }
                    }
                }
            }
        }

        // Record Income / Expense buttons
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        editingTx = null
                        dialogInitialType = FinanceType.INCOME
                        showFormDialog = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TealSecondary),
                    modifier = Modifier.weight(1f).testTag("record_income_btn")
                ) {
                    Icon(Icons.Default.TrendingUp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Income")
                }
                Button(
                    onClick = {
                        editingTx = null
                        dialogInitialType = FinanceType.EXPENSE
                        showFormDialog = true
                    },
                    modifier = Modifier.weight(1f).testTag("record_expense_btn")
                ) {
                    Icon(Icons.Default.TrendingDown, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Expense")
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = filterType == null, onClick = { filterType = null }, label = { Text("All") })
                FilterChip(selected = filterType == FinanceType.INCOME, onClick = { filterType = FinanceType.INCOME }, label = { Text("Income") })
                FilterChip(selected = filterType == FinanceType.EXPENSE, onClick = { filterType = FinanceType.EXPENSE }, label = { Text("Expenses") })
            }
        }

        item { SectionHeader(title = "Transactions (${monthTransactions.size})") }

        if (monthTransactions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.AccountBalanceWallet,
                    title = "No Transactions This Month",
                    subtitle = "Record business income or material/workshop expenses, or link them automatically from invoices and payroll.",
                    actionLabel = "Add Expense",
                    onAction = {
                        editingTx = null
                        dialogInitialType = FinanceType.EXPENSE
                        showFormDialog = true
                    }
                )
            }
        } else {
            items(monthTransactions, key = { it.id }) { tx ->
                val isIncome = tx.type == FinanceType.INCOME
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = if (isIncome) SuccessGreenBg else ErrorRedBg,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        tx.category,
                                        color = if (isIncome) SuccessGreen else ErrorRed,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                if (tx.isAutoLinked) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            "Auto-Linked",
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                "${if (isIncome) "+" else "-"} ${Formatters.formatCurrency(tx.amount, currencyCode)}",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                fontWeight = FontWeight.Bold,
                                color = if (isIncome) SuccessGreen else ErrorRed
                            )
                        }
                        Text(tx.description, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${Formatters.formatDate(tx.transactionDateMillis)} • ${tx.paymentMethod}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!tx.isAutoLinked) {
                                Row {
                                    IconButton(onClick = {
                                        editingTx = tx
                                        dialogInitialType = tx.type
                                        showFormDialog = true
                                    }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit Transaction")
                                    }
                                    IconButton(onClick = { deleteCandidate = tx }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete Transaction", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showFormDialog) {
        FinanceTransactionDialog(
            initial = editingTx,
            defaultType = dialogInitialType,
            onDismiss = { showFormDialog = false },
            onSave = { tx ->
                onSaveTransaction(tx)
                showFormDialog = false
            }
        )
    }

    deleteCandidate?.let { candidate ->
        ConfirmDeleteDialog(
            title = "Delete Transaction?",
            message = "Delete '${candidate.description}' (${Formatters.formatCurrency(candidate.amount, currencyCode)})?",
            onConfirm = {
                onDeleteTransaction(candidate)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null }
        )
    }
}

@Composable
private fun FinanceTransactionDialog(
    initial: FinanceTransactionEntity?,
    defaultType: String,
    onDismiss: () -> Unit,
    onSave: (FinanceTransactionEntity) -> Unit
) {
    var type by remember(initial, defaultType) { mutableStateOf(initial?.type ?: defaultType) }
    var category by remember(initial, defaultType) {
        mutableStateOf(
            initial?.category ?: if (defaultType == FinanceType.INCOME) "Project Income" else "Materials & Aluminium"
        )
    }
    var dateMillis by remember(initial) { mutableStateOf(initial?.transactionDateMillis ?: Formatters.todayEpochMillis()) }
    var amountText by remember(initial) { mutableStateOf(initial?.amount?.toString() ?: "") }
    var description by remember(initial) { mutableStateOf(initial?.description ?: "") }
    var paymentMethod by remember(initial) { mutableStateOf(initial?.paymentMethod ?: "Cash") }
    var notes by remember(initial) { mutableStateOf(initial?.notes ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val expenseCategories = listOf("Materials & Aluminium", "Glass & Hardware", "Transport", "Tools & Workshop", "Utilities & Rent", "General Expense")
    val incomeCategories = listOf("Project Income", "Scrap Sales", "Consultation", "Other Income")
    val categoryOptions = if (type == FinanceType.INCOME) incomeCategories else expenseCategories
    val matchingCategories = remember(category, categoryOptions) {
        if (category.trim().length >= 3) categoryOptions.filter { it.contains(category.trim(), ignoreCase = true) }
        else emptyList()
    }
    var showCategorySuggestions by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Record Transaction" else "Edit Transaction", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = type == FinanceType.INCOME,
                            onClick = {
                                type = FinanceType.INCOME
                                category = incomeCategories.first()
                            },
                            label = { Text("Income") }
                        )
                        FilterChip(
                            selected = type == FinanceType.EXPENSE,
                            onClick = {
                                type = FinanceType.EXPENSE
                                category = expenseCategories.first()
                            },
                            label = { Text("Expense") }
                        )
                    }
                }
                item {
                    Column {
                        OutlinedTextField(
                            value = category,
                            onValueChange = {
                                category = it
                                showCategorySuggestions = it.trim().length >= 3
                            },
                            label = { Text("Category") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        DropdownMenu(
                            expanded = showCategorySuggestions && matchingCategories.isNotEmpty(),
                            onDismissRequest = { showCategorySuggestions = false },
                            modifier = Modifier.fillMaxWidth(0.88f)
                        ) {
                            matchingCategories.forEach { suggestion ->
                                DropdownMenuItem(
                                    text = { Text(suggestion) },
                                    onClick = {
                                        category = suggestion
                                        showCategorySuggestions = false
                                    }
                                )
                            }
                        }
                        if (category.trim().length in 1..2) {
                            Text("Type 3 or more letters to see matching categories.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                item {
                    AppDatePickerField(
                        label = "Date",
                        dateMillis = dateMillis,
                        onDateSelected = { dateMillis = it }
                    )
                }
                item {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = {
                            amountText = it
                            errorMsg = null
                        },
                        label = { Text("Amount (LKR) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("finance_amount_input")
                    )
                }
                item {
                    OutlinedTextField(
                        value = description,
                        onValueChange = {
                            description = it
                            errorMsg = null
                        },
                        label = { Text("Description *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("finance_desc_input")
                    )
                }
                item {
                    OutlinedTextField(
                        value = paymentMethod,
                        onValueChange = { paymentMethod = it },
                        label = { Text("Payment Method (Cash / Bank)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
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
                    val amt = Formatters.parsePositiveDouble(amountText)
                    when {
                        amt == null -> errorMsg = "Enter a positive amount."
                        description.isBlank() -> errorMsg = "Description is required."
                        else -> {
                            onSave(
                                (initial ?: FinanceTransactionEntity(
                                    type = type,
                                    category = category,
                                    transactionDateMillis = dateMillis,
                                    year = 0,
                                    month = 0,
                                    amount = amt,
                                    description = description.trim()
                                )).copy(
                                    type = type,
                                    category = category.trim().ifBlank { "General" },
                                    transactionDateMillis = dateMillis,
                                    amount = amt,
                                    description = description.trim(),
                                    paymentMethod = paymentMethod.trim().ifBlank { "Cash" },
                                    notes = notes.trim()
                                )
                            )
                        }
                    }
                },
                modifier = Modifier.testTag("save_finance_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
