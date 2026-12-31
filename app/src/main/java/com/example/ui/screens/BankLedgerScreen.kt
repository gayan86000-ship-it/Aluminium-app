package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.BankAccountEntity
import com.example.data.local.BankLedgerDirection
import com.example.data.local.BankLedgerTransactionEntity
import com.example.data.local.BankStatementLineEntity
import com.example.data.local.BankReconciliationEntity
import com.example.data.imports.BankStatementCsvColumnMapping
import com.example.data.imports.BankStatementCsvParser
import com.example.ui.localization.localizedUiText
import com.example.util.Formatters
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BankLedgerScreen(
    accounts: List<BankAccountEntity>,
    transactions: List<BankLedgerTransactionEntity>,
    statementLines: List<BankStatementLineEntity>,
    reconciliations: List<BankReconciliationEntity>,
    onSaveAccount: (BankAccountEntity) -> Unit,
    onRecordTransaction: (BankLedgerTransactionEntity) -> Unit,
    onAddStatementLine: (Long, BankStatementLineEntity) -> Unit,
    onImportStatementLines: (Long, List<BankStatementLineEntity>) -> Unit,
    onMatchStatementLine: (Long, Long) -> Unit,
    onUnmatchStatementLine: (Long) -> Unit,
    onReconcile: (Long, Long, Double) -> Unit,
    onBack: () -> Unit
) {
    var showAccountDialog by remember { mutableStateOf(false) }
    var showTransactionDialog by remember { mutableStateOf<BankAccountEntity?>(null) }
    var showReconcileDialog by remember { mutableStateOf<BankAccountEntity?>(null) }
    var showStatementDialog by remember { mutableStateOf<BankAccountEntity?>(null) }
    var bankName by remember { mutableStateOf("") }
    var accountName by remember { mutableStateOf("") }
    var maskedNumber by remember { mutableStateOf("") }
    var branch by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("LKR") }
    var openingBalance by remember { mutableStateOf("0") }
    var transactionAmount by remember { mutableStateOf("") }
    var transactionDescription by remember { mutableStateOf("") }
    var transactionReference by remember { mutableStateOf("") }
    var direction by remember { mutableStateOf(BankLedgerDirection.CREDIT) }
    var closingBalance by remember { mutableStateOf("") }
    var statementAmount by remember { mutableStateOf("") }
    var statementDescription by remember { mutableStateOf("") }
    var statementReference by remember { mutableStateOf("") }
    var statementDirection by remember { mutableStateOf(BankLedgerDirection.CREDIT) }
    var csvAccount by remember { mutableStateOf<BankAccountEntity?>(null) }
    var csvContent by remember { mutableStateOf("") }
    var csvHeaders by remember { mutableStateOf(emptyList<String>()) }
    var csvDateColumn by remember { mutableStateOf("0") }
    var csvDescriptionColumn by remember { mutableStateOf("1") }
    var csvReferenceColumn by remember { mutableStateOf("2") }
    var csvDebitColumn by remember { mutableStateOf("3") }
    var csvCreditColumn by remember { mutableStateOf("4") }
    var csvError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val csvPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                    val output = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= 10 * 1024 * 1024) { "CSV file must be 10 MB or smaller." }
                        output.write(buffer, 0, count)
                    }
                    output.toByteArray()
                } ?: error("Could not open the selected CSV file.")
                val content = bytes.toString(Charsets.UTF_8)
                val header = BankStatementCsvParser.parseRecords(content.removePrefix("\uFEFF")).firstOrNull().orEmpty()
                require(header.isNotEmpty()) { "The selected CSV file has no header row." }
                csvContent = content
                csvHeaders = header
                fun guess(fallback: Int, vararg words: String): String {
                    val index = header.indexOfFirst { value -> words.any { value.lowercase().contains(it) } }
                    return (if (index >= 0) index else fallback).toString()
                }
                csvDateColumn = guess(0, "date")
                csvDescriptionColumn = guess(1, "description", "narration", "details", "particular")
                csvReferenceColumn = guess(2, "reference", "ref", "cheque", "transaction id")
                csvDebitColumn = guess(3, "debit", "withdrawal", "paid out", "money out")
                csvCreditColumn = guess(4, "credit", "deposit", "paid in", "money in")
                csvError = null
            }.onFailure { csvError = it.message ?: "Could not read CSV file." }
        }
    }

    Scaffold(topBar = {
        TopAppBar(title = { Text(localizedUiText("Bank Account Ledger")) }, navigationIcon = {
            TextButton(onClick = onBack) { Text(localizedUiText("Back")) }
        }, actions = {
            TextButton(onClick = {
                bankName = ""; accountName = ""; maskedNumber = ""; branch = ""; currency = "LKR"; openingBalance = "0"
                showAccountDialog = true
            }) { Text(localizedUiText("Add Account")) }
        })
    }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(localizedUiText("Bank and Finance records stay separate. No bank transaction is automatically posted to Finance. Import or enter records, then manually match statement rows and confirm reconciliation yourself."), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(localizedUiText("Separate account balances and transaction histories for each bank account. Only masked account numbers should be stored here."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (accounts.isEmpty()) {
                item { Text(localizedUiText("No bank accounts yet. Add an account to start its ledger."), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            items(accounts, key = { it.id }) { account ->
                val rows = transactions.filter { it.bankAccountId == account.id }
                val balance = account.openingBalance + rows.sumOf {
                    if (it.direction == BankLedgerDirection.CREDIT) it.amount else -it.amount
                }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(account.bankName + " — " + account.accountName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(listOf(account.maskedAccountNumber, account.branch, account.currencyCode).filter { it.isNotBlank() }.joinToString(" • "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(localizedUiText("Opening: ") + Formatters.formatCurrency(account.openingBalance, account.currencyCode), style = MaterialTheme.typography.bodySmall)
                        Text(localizedUiText("Current ledger balance: ") + Formatters.formatCurrency(balance, account.currencyCode), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { transactionAmount = ""; transactionDescription = ""; transactionReference = ""; direction = BankLedgerDirection.CREDIT; showTransactionDialog = account }, modifier = Modifier.weight(1f)) { Text(localizedUiText("Add Entry")) }
                            TextButton(onClick = { closingBalance = balance.toString(); showReconcileDialog = account }, modifier = Modifier.weight(1f)) { Text(localizedUiText("Reconcile")) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { statementAmount = ""; statementDescription = ""; statementReference = ""; statementDirection = BankLedgerDirection.CREDIT; showStatementDialog = account }) { Text(localizedUiText("Add Statement Row")) }
                            TextButton(onClick = {
                                csvAccount = account
                                csvError = null
                                csvPicker.launch(arrayOf("text/csv", "text/comma-separated-values", "application/vnd.ms-excel", "text/plain"))
                            }) { Text(localizedUiText("Import CSV")) }
                        }
                        val accountReconciliations = reconciliations.filter { it.bankAccountId == account.id }
                        accountReconciliations.take(3).forEach { reconciliation ->
                            Text(
                                "Reconciliation " + reconciliation.status + " • Difference: " +
                                    Formatters.formatCurrency(reconciliation.difference, account.currencyCode),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (reconciliation.status == "CLOSED") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                        }
                        val accountStatementRows = statementLines.filter { it.bankAccountId == account.id }
                        accountStatementRows.forEach { line ->
                            val matched = line.matchedBankTransactionId != null
                            val amount = if (line.credit > 0.0) line.credit else line.debit
                            val expectedDirection = if (line.credit > 0.0) BankLedgerDirection.CREDIT else BankLedgerDirection.DEBIT
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    (if (line.credit > 0.0) localizedUiText("Credit ") else localizedUiText("Debit ")) + Formatters.formatCurrency(amount, account.currencyCode) + " • " + line.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (matched) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                )
                                if (!matched) {
                                    transactions.filter { it.bankAccountId == account.id && it.direction == expectedDirection && kotlin.math.abs(it.amount - amount) < 0.005 }.forEach { candidate ->
                                        TextButton(onClick = { onMatchStatementLine(line.id, candidate.id) }) {
                                            Text(localizedUiText("Match with: ") + candidate.description + " (" + Formatters.formatCurrency(candidate.amount, account.currencyCode) + ")")
                                        }
                                    }
                                } else {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(localizedUiText("Matched"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        TextButton(onClick = { onUnmatchStatementLine(line.id) }) {
                                            Text(localizedUiText("Undo match"))
                                        }
                                    }
                                }
                            }
                        }
                        if (rows.isNotEmpty()) {
                            Text(localizedUiText("Recent transactions"), fontWeight = FontWeight.SemiBold)
                            rows.take(5).forEach { row ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f)) {
                                        Text(row.description, style = MaterialTheme.typography.bodyMedium)
                                        if (row.reference.isNotBlank()) Text(row.reference, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(
                                        (if (row.direction == BankLedgerDirection.CREDIT) "+" else "−") + Formatters.formatCurrency(row.amount, account.currencyCode),
                                        color = if (row.direction == BankLedgerDirection.CREDIT) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAccountDialog) AlertDialog(
        onDismissRequest = { showAccountDialog = false },
        title = { Text(localizedUiText("Add Bank Account")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(bankName, { bankName = it }, label = { Text(localizedUiText("Bank name")) }, singleLine = true)
                OutlinedTextField(accountName, { accountName = it }, label = { Text(localizedUiText("Account name")) }, singleLine = true)
                OutlinedTextField(maskedNumber, { maskedNumber = it }, label = { Text(localizedUiText("Masked account number (optional)")) }, singleLine = true)
                OutlinedTextField(branch, { branch = it }, label = { Text(localizedUiText("Branch (optional)")) }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("LKR", "USD", "INR").forEach { code ->
                        FilterChip(selected = currency == code, onClick = { currency = code }, label = { Text(code) })
                    }
                }
                OutlinedTextField(openingBalance, { openingBalance = it }, label = { Text(localizedUiText("Opening balance")) }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(enabled = bankName.isNotBlank() && accountName.isNotBlank() && (openingBalance.toDoubleOrNull()?.isFinite() == true),
                onClick = {
                    onSaveAccount(BankAccountEntity(bankName = bankName, accountName = accountName, maskedAccountNumber = maskedNumber, branch = branch, currencyCode = currency, openingBalance = openingBalance.toDouble()))
                    showAccountDialog = false
                }) { Text(localizedUiText("Save")) }
        },
        dismissButton = { TextButton(onClick = { showAccountDialog = false }) { Text(localizedUiText("Cancel")) } }
    )

    csvAccount?.let { account ->
        AlertDialog(
            onDismissRequest = { csvAccount = null; csvContent = ""; csvError = null },
            title = { Text(localizedUiText("Map Bank Statement CSV Columns")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(localizedUiText("Column indexes start at 0. Check the header row below and map the date, description, debit and credit columns. Import is validated before any rows are saved."), style = MaterialTheme.typography.bodySmall)
                    Text(csvHeaders.mapIndexed { index, value -> "$index: $value" }.joinToString("  •  "), style = MaterialTheme.typography.labelSmall)
                    OutlinedTextField(csvDateColumn, { csvDateColumn = it }, label = { Text(localizedUiText("Date column index")) }, singleLine = true)
                    OutlinedTextField(csvDescriptionColumn, { csvDescriptionColumn = it }, label = { Text(localizedUiText("Description column index")) }, singleLine = true)
                    OutlinedTextField(csvReferenceColumn, { csvReferenceColumn = it }, label = { Text(localizedUiText("Reference column index (optional)")) }, singleLine = true)
                    OutlinedTextField(csvDebitColumn, { csvDebitColumn = it }, label = { Text(localizedUiText("Debit column index")) }, singleLine = true)
                    OutlinedTextField(csvCreditColumn, { csvCreditColumn = it }, label = { Text(localizedUiText("Credit column index")) }, singleLine = true)
                    csvError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                TextButton(enabled = listOf(csvDateColumn, csvDescriptionColumn, csvDebitColumn, csvCreditColumn).all { it.toIntOrNull() != null },
                    onClick = {
                        runCatching {
                            val mapping = BankStatementCsvColumnMapping(
                                date = csvDateColumn.toInt(),
                                description = csvDescriptionColumn.toInt(),
                                reference = csvReferenceColumn.toIntOrNull()?.takeIf { it >= 0 },
                                debit = csvDebitColumn.toInt(),
                                credit = csvCreditColumn.toInt(),
                                hasHeader = true
                            )
                            val parsed = BankStatementCsvParser.parse(csvContent, account.businessId, account.id, mapping)
                            onImportStatementLines(account.id, parsed.lines)
                            csvAccount = null
                            csvContent = ""
                            csvError = null
                        }.onFailure { csvError = it.message ?: "CSV validation failed." }
                    }) { Text(localizedUiText("Validate and Import")) }
            },
            dismissButton = { TextButton(onClick = { csvAccount = null; csvContent = ""; csvError = null }) { Text(localizedUiText("Cancel")) } }
        )
    }

    showTransactionDialog?.let { account ->
        AlertDialog(
            onDismissRequest = { showTransactionDialog = null },
            title = { Text(localizedUiText("Bank Transaction — ") + account.accountName) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = direction == BankLedgerDirection.CREDIT, onClick = { direction = BankLedgerDirection.CREDIT }, label = { Text(localizedUiText("Money In")) })
                        FilterChip(selected = direction == BankLedgerDirection.DEBIT, onClick = { direction = BankLedgerDirection.DEBIT }, label = { Text(localizedUiText("Money Out")) })
                    }
                    OutlinedTextField(transactionAmount, { transactionAmount = it }, label = { Text(localizedUiText("Amount")) }, singleLine = true)
                    OutlinedTextField(transactionDescription, { transactionDescription = it }, label = { Text(localizedUiText("Description")) }, singleLine = true)
                    OutlinedTextField(transactionReference, { transactionReference = it }, label = { Text(localizedUiText("Reference (optional)")) }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(enabled = (transactionAmount.toDoubleOrNull()?.let { it.isFinite() && it > 0.0 } == true) && transactionDescription.isNotBlank(),
                    onClick = {
                        onRecordTransaction(BankLedgerTransactionEntity(
                            bankAccountId = account.id, transactionDateMillis = System.currentTimeMillis(),
                            direction = direction, amount = transactionAmount.toDouble(), reference = transactionReference,
                            description = transactionDescription
                        ))
                        showTransactionDialog = null
                    }) { Text(localizedUiText("Save")) }
            },
            dismissButton = { TextButton(onClick = { showTransactionDialog = null }) { Text(localizedUiText("Cancel")) } }
        )
    }

    showStatementDialog?.let { account ->
        AlertDialog(
            onDismissRequest = { showStatementDialog = null },
            title = { Text(localizedUiText("Add Bank Statement Row")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(localizedUiText("Enter one row from the bank statement. Match it to a ledger transaction before reconciliation."), style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = statementDirection == BankLedgerDirection.CREDIT, onClick = { statementDirection = BankLedgerDirection.CREDIT }, label = { Text(localizedUiText("Credit")) })
                        FilterChip(selected = statementDirection == BankLedgerDirection.DEBIT, onClick = { statementDirection = BankLedgerDirection.DEBIT }, label = { Text(localizedUiText("Debit")) })
                    }
                    OutlinedTextField(statementAmount, { statementAmount = it }, label = { Text(localizedUiText("Amount")) }, singleLine = true)
                    OutlinedTextField(statementDescription, { statementDescription = it }, label = { Text(localizedUiText("Description")) }, singleLine = true)
                    OutlinedTextField(statementReference, { statementReference = it }, label = { Text(localizedUiText("Reference (optional)")) }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(enabled = statementDescription.isNotBlank() && (statementAmount.toDoubleOrNull()?.let { it.isFinite() && it > 0.0 } == true), onClick = {
                    val value = statementAmount.toDouble()
                    onAddStatementLine(account.id, BankStatementLineEntity(
                        bankAccountId = account.id,
                        transactionDateMillis = System.currentTimeMillis(),
                        description = statementDescription,
                        reference = statementReference,
                        debit = if (statementDirection == BankLedgerDirection.DEBIT) value else 0.0,
                        credit = if (statementDirection == BankLedgerDirection.CREDIT) value else 0.0,
                        externalLineKey = UUID.randomUUID().toString()
                    ))
                    showStatementDialog = null
                }) { Text(localizedUiText("Add Row")) }
            },
            dismissButton = { TextButton(onClick = { showStatementDialog = null }) { Text(localizedUiText("Cancel")) } }
        )
    }

    showReconcileDialog?.let { account ->
        AlertDialog(
            onDismissRequest = { showReconcileDialog = null },
            title = { Text(localizedUiText("Reconcile — ") + account.accountName) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(localizedUiText("Enter the closing balance shown on the bank statement. The app compares it with the account's recorded opening balance and ledger transactions."), style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(closingBalance, { closingBalance = it }, label = { Text(localizedUiText("Statement closing balance")) }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(enabled = closingBalance.toDoubleOrNull()?.isFinite() == true, onClick = {
                    val end = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1
                    onReconcile(account.id, end, closingBalance.toDouble())
                    showReconcileDialog = null
                }) { Text(localizedUiText("Calculate")) }
            },
            dismissButton = { TextButton(onClick = { showReconcileDialog = null }) { Text(localizedUiText("Cancel")) } }
        )
    }
}
