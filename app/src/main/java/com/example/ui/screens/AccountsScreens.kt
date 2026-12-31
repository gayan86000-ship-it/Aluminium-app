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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TextButton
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
import com.example.data.local.FinancialPositionItemEntity
import com.example.data.local.FinancialPositionType
import com.example.util.Formatters
import com.example.ui.localization.localizedUiText

private data class AccountCategoryOption(val id: String, val title: String, val description: String)

private val accountCategoryOptions = listOf(
    AccountCategoryOption(FinancialPositionType.CASH, "Cash Opening Balance", "Set and update the opening cash balance"),
    AccountCategoryOption(FinancialPositionType.BANK, "Legacy Bank Balance Entries", "Historical generic bank balance records. Use Bank Account Ledger for new accounts and transactions."),
    AccountCategoryOption(FinancialPositionType.ASSET, "Assets", "Vehicles, tools, machinery and stock"),
    AccountCategoryOption(FinancialPositionType.LIABILITY, "Loans & Liabilities", "Bank loans and other amounts payable"),
    AccountCategoryOption(FinancialPositionType.EQUITY, "Owner Capital", "Owner investment and opening capital")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsMenuScreen(onOpenCategory: (String) -> Unit, onOpenBankLedger: () -> Unit, onBack: () -> Unit) {
    Scaffold(topBar = {
        TopAppBar(title = { Text(localizedUiText("Cash & Assets")) }, navigationIcon = {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
        })
    }) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { Text(localizedUiText("Manage business money, assets, loans and capital. Entries are included in financial position reports."), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item {
                Card(onClick = onOpenBankLedger, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Icon(Icons.Default.AccountBalance, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(localizedUiText("Bank Account Ledger & Reconciliation"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(localizedUiText("Separate accounts, deposits, withdrawals and statement balance checks"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
            }
            items(accountCategoryOptions) { option ->
                Card(onClick = { onOpenCategory(option.id) }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Icon(imageVector = when (option.id) {
                            FinancialPositionType.CASH -> Icons.Default.MonetizationOn
                            FinancialPositionType.BANK -> Icons.Default.AccountBalance
                            FinancialPositionType.ASSET -> Icons.Default.Business
                            FinancialPositionType.LIABILITY -> Icons.Default.TrendingDown
                            else -> Icons.Default.AccountBalanceWallet
                        }, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(localizedUiText(option.title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(localizedUiText(option.description), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinancialPositionCategoryScreen(category: String, items: List<FinancialPositionItemEntity>, currencyCode: String, onSave: (FinancialPositionItemEntity) -> Unit, onDelete: (Long) -> Unit, onBack: () -> Unit) {
    val option = accountCategoryOptions.firstOrNull { it.id == category } ?: accountCategoryOptions.first()
    val records = items.filter { it.type == option.id }
    var editing by remember { mutableStateOf<FinancialPositionItemEntity?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    Scaffold(topBar = {
        TopAppBar(title = { Text(option.title) }, navigationIcon = {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
        }, actions = {
            if (option.id != FinancialPositionType.BANK) IconButton(onClick = { editing = null; name = ""; amount = ""; notes = ""; showDialog = true }) { Icon(Icons.Default.Add, contentDescription = "Add") }
        })
    }) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text(option.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(localizedUiText("Total: ") + Formatters.formatCurrency(records.sumOf { it.amount }, currencyCode), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                if (option.id != FinancialPositionType.BANK) Button(onClick = { editing = null; name = ""; amount = ""; notes = ""; showDialog = true }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Icon(Icons.Default.Add, contentDescription = null); Spacer(Modifier.height(2.dp)); Text(if (option.id == FinancialPositionType.CASH) "Update Cash Opening Balance" else "Add " + option.title + " Entry")
                }
            }
            if (records.isEmpty()) item { Text(localizedUiText("No records added yet."), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(records, key = { it.id }) { record ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(record.name, fontWeight = FontWeight.SemiBold)
                            if (record.notes.isNotBlank()) Text(record.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(Formatters.formatCurrency(record.amount, currencyCode), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        if (option.id != FinancialPositionType.BANK) IconButton(onClick = { editing = record; name = record.name; amount = record.amount.toString(); notes = record.notes; showDialog = true }) { Icon(Icons.Default.Edit, contentDescription = "Edit") }
                        IconButton(onClick = { onDelete(record.id) }) { Icon(Icons.Default.Delete, contentDescription = "Delete") }
                    }
                }
            }
        }
    }
    if (showDialog) AlertDialog(
        onDismissRequest = { showDialog = false },
        title = { Text(if (option.id == FinancialPositionType.CASH) "Cash Opening Balance" else if (option.id == FinancialPositionType.BANK) (if (editing == null) "Add Bank Account" else "Update Bank Account") else (if (editing == null) "Add " else "Edit ") + option.title) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(if (option.id == FinancialPositionType.BANK) "Bank Name / Account Name" else if (option.id == FinancialPositionType.CASH) "Cash Account Name" else "Name / Description") }, singleLine = true)
            OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text(localizedUiText("Opening Balance")) }, singleLine = true)
            OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(localizedUiText("Notes (optional)")) })
        } },
        confirmButton = { TextButton(enabled = name.isNotBlank() && (amount.toDoubleOrNull() ?: -1.0) >= 0.0, onClick = {
            val old = editing
            onSave(FinancialPositionItemEntity(id = old?.id ?: 0, type = option.id, name = name.trim(), amount = amount.toDoubleOrNull() ?: 0.0, asOfDateMillis = old?.asOfDateMillis ?: System.currentTimeMillis(), notes = notes.trim(), updatedAt = System.currentTimeMillis()))
            showDialog = false
        }) { Text(localizedUiText("Save")) } },
        dismissButton = { TextButton(onClick = { showDialog = false }) { Text(localizedUiText("Cancel")) } }
    )
}