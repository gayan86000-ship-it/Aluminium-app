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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.AssetEntity
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssetRegisterScreen(
    assets: List<AssetEntity>,
    currencyCode: String,
    onSave: (AssetEntity) -> Unit,
    onDelete: (Long) -> Unit,
    readOnly: Boolean = false,
    onBack: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<AssetEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    val filtered = assets.filter {
        search.isBlank() || listOf(it.assetCode, it.name, it.category, it.location)
            .any { value -> value.contains(search, ignoreCase = true) }
    }
    val totalPurchase = assets.sumOf { it.purchasePrice * it.quantity }
    val totalCurrent = assets.sumOf { it.currentValue * it.quantity }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Asset Management") },
            navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
            actions = {
                if (!readOnly) {
                    FilledTonalButton(onClick = { editing = null; showEditor = true }) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Add Asset")
                    }
                }
            }
        )
    }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (readOnly) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Text(
                            "Premium feature — existing asset records remain available to view. Start or renew Premium to add, edit or delete assets.",
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            item {
                Text("FIXED ASSETS", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text("Asset register and valuation overview", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Track furniture, tools, machinery and other business property.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    SummaryCard("Asset Items", assets.sumOf { it.quantity }.toString(), Modifier.weight(1f))
                    SummaryCard("Purchase Value", Formatters.formatCurrency(totalPurchase, currencyCode), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    SummaryCard("Current Value", Formatters.formatCurrency(totalCurrent, currencyCode), Modifier.weight(1f))
                    SummaryCard("Categories", assets.map { it.category }.distinct().size.toString(), Modifier.weight(1f))
                }
            }
            item {
                OutlinedTextField(
                    value = search, onValueChange = { search = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Search assets") },
                    singleLine = true
                )
            }
            if (filtered.isEmpty()) {
                item {
                    Card {
                        Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Inventory2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("No assets found", fontWeight = FontWeight.Bold)
                            Text("Add chairs, desks, tools, machines and other business assets.")
                            if (!readOnly) Button(onClick = { editing = null; showEditor = true }) { Text("Add first asset") }
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { asset ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.weight(1f)) {
                                    Text(asset.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(asset.assetCode.ifBlank { "No asset code" } + " • " + asset.category, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                }
                                if (!readOnly) {
                                    Row {
                                        IconButton(onClick = { editing = asset; showEditor = true }) { Icon(Icons.Default.Edit, contentDescription = "Edit asset") }
                                        IconButton(onClick = { onDelete(asset.id) }) { Icon(Icons.Default.Delete, contentDescription = "Delete asset") }
                                    }
                                }
                            }
                            Divider()
                            Text("Location: " + asset.location.ifBlank { "Not specified" } + " • Qty: " + asset.quantity)
                            Text("Condition: " + asset.condition.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() })
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.weight(1f)) {
                                    Text("Purchase price", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(Formatters.formatCurrency(asset.purchasePrice, currencyCode), fontWeight = FontWeight.SemiBold)
                                }
                                Column(Modifier.weight(1f)) {
                                    Text("Current value", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(Formatters.formatCurrency(asset.currentValue, currencyCode), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            if (asset.notes.isNotBlank()) Text(asset.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (showEditor && !readOnly) {
        AssetEditorDialog(
            initial = editing,
            currencyCode = currencyCode,
            onDismiss = { showEditor = false; editing = null },
            onSave = { item -> onSave(item); showEditor = false; editing = null }
        )
    }
}

@Composable
private fun SummaryCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AssetEditorDialog(
    initial: AssetEntity?,
    currencyCode: String,
    onDismiss: () -> Unit,
    onSave: (AssetEntity) -> Unit
) {
    var code by remember(initial) { mutableStateOf(initial?.assetCode.orEmpty()) }
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var category by remember(initial) { mutableStateOf(initial?.category ?: "Furniture") }
    var location by remember(initial) { mutableStateOf(initial?.location.orEmpty()) }
    var quantity by remember(initial) { mutableStateOf((initial?.quantity ?: 1).toString()) }
    var condition by remember(initial) { mutableStateOf(initial?.condition ?: "GOOD") }
    var purchasePrice by remember(initial) { mutableStateOf(initial?.purchasePrice?.toString().orEmpty()) }
    var currentValue by remember(initial) { mutableStateOf(initial?.currentValue?.toString().orEmpty()) }
    var notes by remember(initial) { mutableStateOf(initial?.notes.orEmpty()) }
    var error by remember(initial) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Create Asset Record" else "Edit Asset Record") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(480.dp)) {
                item { OutlinedTextField(code, { code = it }, label = { Text("Asset Code") }, modifier = Modifier.fillMaxWidth(), singleLine = true) }
                item { OutlinedTextField(name, { name = it }, label = { Text("Asset Name *") }, modifier = Modifier.fillMaxWidth(), singleLine = true) }
                item { OutlinedTextField(category, { category = it }, label = { Text("Category") }, modifier = Modifier.fillMaxWidth(), singleLine = true) }
                item { OutlinedTextField(location, { location = it }, label = { Text("Location / Department") }, modifier = Modifier.fillMaxWidth(), singleLine = true) }
                item { OutlinedTextField(quantity, { quantity = it }, label = { Text("Quantity") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true) }
                item { OutlinedTextField(condition, { condition = it.uppercase() }, label = { Text("Condition (GOOD / FAIR / REPAIR / DISPOSED)") }, modifier = Modifier.fillMaxWidth(), singleLine = true) }
                item { OutlinedTextField(purchasePrice, { purchasePrice = it }, label = { Text("Purchase Price ($currencyCode)") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true) }
                item { OutlinedTextField(currentValue, { currentValue = it }, label = { Text("Current Value ($currencyCode)") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true) }
                item { OutlinedTextField(notes, { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth(), minLines = 2) }
                if (error != null) item { Text(error!!, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button(onClick = {
                val qty = quantity.toIntOrNull()
                val purchase = purchasePrice.toDoubleOrNull() ?: 0.0
                val current = currentValue.toDoubleOrNull() ?: purchase
                when {
                    name.isBlank() -> error = "Asset name is required."
                    qty == null || qty <= 0 -> error = "Enter a valid quantity."
                    purchase < 0.0 || current < 0.0 -> error = "Asset values cannot be negative."
                    else -> onSave(
                        AssetEntity(
                            id = initial?.id ?: 0L,
                            businessId = initial?.businessId ?: 1,
                            assetCode = code.trim(),
                            name = name.trim(),
                            category = category.trim().ifBlank { "General" },
                            location = location.trim(),
                            quantity = qty,
                            condition = condition.trim().ifBlank { "GOOD" },
                            acquisitionDateMillis = initial?.acquisitionDateMillis ?: System.currentTimeMillis(),
                            purchasePrice = purchase,
                            currentValue = current,
                            notes = notes.trim(),
                            createdAt = initial?.createdAt ?: System.currentTimeMillis(),
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
            }) { Text("Save Asset") }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
