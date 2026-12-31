package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.BusinessReminderEntity
import com.example.data.local.InventoryItemEntity
import com.example.data.local.InventoryMovementEntity
import com.example.data.local.InventoryMovementType
import com.example.data.local.ProjectCostEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.PurchaseEntity
import com.example.data.local.PurchaseItemEntity
import com.example.data.local.SupplierEntity
import com.example.util.Formatters
import java.time.LocalDate

private enum class OperationsSection(val label: String) {
    STOCK("Stock"), STOCK_LEDGER("Stock Ledger"), PROJECTS("Projects"), SUPPLIERS("Suppliers"),
    PURCHASES("Purchases"), JOB_COSTS("Job Costs"), REMINDERS("Reminders")
}

@Composable
fun BusinessOperationsScreen(
    inventory: List<InventoryItemEntity>,
    projects: List<ProjectEntity>,
    suppliers: List<SupplierEntity>,
    purchases: List<PurchaseEntity>,
    inventoryMovements: List<InventoryMovementEntity> = emptyList(),
    costs: List<ProjectCostEntity>,
    reminders: List<BusinessReminderEntity>,
    currencyCode: String,
    onSaveInventory: (InventoryItemEntity) -> Unit,
    onDeleteInventory: (Long) -> Unit,
    onRecordMovement: (InventoryMovementEntity, ProjectCostEntity?) -> Unit,
    onSaveProject: (ProjectEntity) -> Unit,
    onDeleteProject: (Long) -> Unit,
    onSaveSupplier: (SupplierEntity) -> Unit,
    onDeleteSupplier: (Long) -> Unit,
    onSavePurchase: (PurchaseEntity, List<PurchaseItemEntity>) -> Unit,
    onRecordSupplierPayment: (Long, Double) -> Unit,
    onSaveCost: (ProjectCostEntity) -> Unit,
    onDeleteCost: (Long) -> Unit,
    onSaveReminder: (BusinessReminderEntity) -> Unit,
    onDeleteReminder: (Long) -> Unit,
    onOpenAssets: () -> Unit,
    readOnly: Boolean = false,
    onBack: () -> Unit
) {
    var section by remember { mutableStateOf(OperationsSection.STOCK) }
    var dialog by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var sku by remember { mutableStateOf("") }
    var barcode by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("pcs") }
    var quantity by remember { mutableStateOf("") }
    var reorder by remember { mutableStateOf("0") }
    var costPrice by remember { mutableStateOf("") }
    var salePrice by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var customerName by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var quotedAmount by remember { mutableStateOf("") }
    var projectStatus by remember { mutableStateOf("PENDING") }
    var dueDate by remember { mutableStateOf(LocalDate.now().plusDays(7).toString()) }
    var description by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var supplierId by remember { mutableStateOf<Long?>(null) }
    var inventoryId by remember { mutableStateOf<Long?>(null) }
    var projectId by remember { mutableStateOf<Long?>(null) }
    var selectedReminder by remember { mutableStateOf<BusinessReminderEntity?>(null) }
    var selectedPurchaseForPayment by remember { mutableStateOf<PurchaseEntity?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }
    var showBarcodeScanner by remember { mutableStateOf(false) }
    var barcodeScanPurpose by remember { mutableStateOf("CREATE") }
    var scannedBarcodeLookup by remember { mutableStateOf<String?>(null) }

    fun resetForm(type: String) {
        dialog = type
        name = ""; sku = ""; barcode = ""; category = ""; unit = "pcs"; quantity = ""
        reorder = "0"; costPrice = ""; salePrice = ""; phone = ""; address = ""
        customerName = ""; location = ""; quotedAmount = ""; projectStatus = "PENDING"
        dueDate = LocalDate.now().plusDays(7).toString()
        description = ""; amount = ""; supplierId = null; inventoryId = null
        projectId = projects.firstOrNull()?.id; selectedReminder = null; formError = null
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("Business Management", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Stock • Projects • Purchases • Reminders", style = MaterialTheme.typography.bodySmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = onOpenAssets) { Text("Asset Register") }
                TextButton(onClick = onBack) { Text("Back") }
            }
        }
        if (readOnly) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Text(
                    "Premium feature — existing business records remain available to view. Start or renew Premium to add, edit or delete inventory, projects, purchases and job costs.",
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(OperationsSection.entries) { tab ->
                FilterChip(selected = section == tab, onClick = { section = tab }, label = { Text(tab.label) })
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(when (section) {
                OperationsSection.STOCK -> "Inventory items"
                OperationsSection.STOCK_LEDGER -> "Stock movement history"
                OperationsSection.PROJECTS -> "Customer projects"
                OperationsSection.SUPPLIERS -> "Suppliers"
                OperationsSection.PURCHASES -> "Purchase history"
                OperationsSection.JOB_COSTS -> "Project costs and profit"
                OperationsSection.REMINDERS -> "Work calendar and reminders"
            }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (section == OperationsSection.STOCK) {
                    OutlinedButton(onClick = {
                        barcodeScanPurpose = "LOOKUP"
                        showBarcodeScanner = true
                    }) { Text("Scan to find") }
                }
                if (section != OperationsSection.STOCK_LEDGER) {
                    Button(onClick = {
                        barcodeScanPurpose = "CREATE"
                        resetForm(when(section) {
                            OperationsSection.STOCK -> "stock"
                            OperationsSection.STOCK_LEDGER -> "stock"
                            OperationsSection.PROJECTS -> "project"
                            OperationsSection.SUPPLIERS -> "supplier"
                            OperationsSection.PURCHASES -> "purchase"
                            OperationsSection.JOB_COSTS -> "cost"
                            OperationsSection.REMINDERS -> "reminder"
                        })
                    }, enabled = !readOnly) { Text("Add") }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (section) {
                OperationsSection.STOCK -> {
                    val visibleInventory = scannedBarcodeLookup?.let { code ->
                        inventory.filter { it.barcode.equals(code, ignoreCase = true) || it.sku.equals(code, ignoreCase = true) }
                    } ?: inventory
                    if (!scannedBarcodeLookup.isNullOrBlank()) {
                        item {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Scanned code: $scannedBarcodeLookup")
                                TextButton(onClick = { scannedBarcodeLookup = null }) { Text("Clear scan") }
                            }
                        }
                    }
                    if (visibleInventory.isEmpty()) item {
                        EmptyOperationsCard(
                            if (scannedBarcodeLookup.isNullOrBlank()) "No stock items yet. Add aluminium, glass, accessories and other materials."
                            else "No stock item matches this barcode or SKU. You can add it as a new item."
                        )
                    }
                    items(visibleInventory, key = { it.id }) { item ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(item.name, fontWeight = FontWeight.Bold)
                                Text("SKU: " + item.sku.ifBlank { "Not set" } + " • " + item.category)
                                Text("In stock: " + item.quantityOnHand + " " + item.unit + " • Reorder at: " + item.reorderLevel)
                                Text("Cost: " + item.averageCost + " " + currencyCode + " • Sale: " + item.salePrice + " " + currencyCode)
                                if (item.quantityOnHand <= item.reorderLevel) Text("LOW STOCK — Reorder needed", color = MaterialTheme.colorScheme.error)
                                if (!readOnly) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(onClick = { inventoryId = item.id; resetForm("stockout"); inventoryId = item.id }) { Text("Record Used") }
                                        TextButton(onClick = { inventoryId = item.id; resetForm("stockadjust"); inventoryId = item.id }) { Text("Adjust Stock") }
                                        TextButton(onClick = { onDeleteInventory(item.id) }) { Text("Delete") }
                                    }
                                }
                            }
                        }
                    }
                }
                OperationsSection.STOCK_LEDGER -> {
                    if (inventoryMovements.isEmpty()) {
                        item { EmptyOperationsCard("Stock movements will appear here when opening stock, purchases, usage or adjustments are recorded.") }
                    }
                    items(inventoryMovements, key = { it.id }) { movement ->
                        val stockItem = inventory.firstOrNull { it.id == movement.inventoryItemId }
                        val movementLabel = when (movement.movementType) {
                            InventoryMovementType.OPENING -> "Opening balance"
                            InventoryMovementType.PURCHASE -> "Purchase received"
                            InventoryMovementType.USED -> "Material used"
                            InventoryMovementType.ADJUSTMENT -> "Stock adjustment"
                            else -> movement.movementType
                        }
                        Card {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(stockItem?.name ?: "Stock item #${movement.inventoryItemId}", fontWeight = FontWeight.Bold)
                                Text(movementLabel + " • " + java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", java.util.Locale.getDefault()).format(java.util.Date(movement.movementDateMillis)))
                                Text(
                                    (if (movement.quantityChange > 0.0) "+" else "") + movement.quantityChange + " " + (stockItem?.unit ?: "") +
                                        " • " + Formatters.formatCurrency(movement.unitCost, currencyCode) + " / unit",
                                    color = if (movement.quantityChange < 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (movement.notes.isNotBlank()) Text(movement.notes, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                OperationsSection.PROJECTS -> {
                    if (projects.isEmpty()) item { EmptyOperationsCard("Create a project for each customer job.") }
                    items(projects, key = { it.id }) { p ->
                        val profitability = calculateProjectProfitability(p.quotedAmount, costs.filter { it.projectId == p.id })
                        val spent = profitability.totalCosts
                        val estimatedProfit = profitability.estimatedProfit
                        val estimatedMargin = profitability.marginPercent
                        Card {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(p.name, fontWeight = FontWeight.Bold)
                                Text(p.customerName + " • " + p.location)
                                Text("Status: " + p.status + " • Due: " + (p.dueDateMillis?.let { java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault()).format(java.util.Date(it)) } ?: "Not set"))
                                Text("Quoted: " + Formatters.formatCurrency(p.quotedAmount, currencyCode) + " • Recorded costs: " + Formatters.formatCurrency(spent, currencyCode))
                                Text(
                                    "Estimated profit: " + Formatters.formatCurrency(estimatedProfit, currencyCode) +
                                        (estimatedMargin?.let { " • Margin: " + String.format(java.util.Locale.getDefault(), "%.1f%%", it) } ?: " • Margin: —"),
                                    color = if (estimatedProfit >= 0.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (!readOnly) Row { TextButton(onClick = { onSaveProject(p.copy(status = when (p.status) { "PENDING" -> "STARTED"; "STARTED" -> "IN_PROGRESS"; "IN_PROGRESS" -> "COMPLETED"; else -> "PENDING" })) }) { Text("Next Status") }; TextButton(onClick = { projectId = p.id; resetForm("cost"); projectId = p.id }) { Text("Add Cost") }; TextButton(onClick = { onDeleteProject(p.id) }) { Text("Delete") } }
                            }
                        }
                    }
                }
                OperationsSection.SUPPLIERS -> {
                    if (suppliers.isEmpty()) item { EmptyOperationsCard("Save supplier contact details here.") }
                    items(suppliers, key = { it.id }) { s ->
                        val supplierPurchases = purchases.filter { purchase -> purchase.supplierId == s.id || (purchase.supplierId == null && purchase.supplierName.equals(s.name, ignoreCase = true)) }.sortedByDescending { it.purchaseDateMillis }
                        val totalPurchased = supplierPurchases.sumOf { it.totalAmount }
                        val totalPaid = supplierPurchases.sumOf { it.paidAmount }
                        val outstanding = (totalPurchased - totalPaid).coerceAtLeast(0.0)
                        Card {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(s.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                if (s.phone.isNotBlank()) Text(s.phone)
                                if (s.address.isNotBlank()) Text(s.address)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Purchased", style = MaterialTheme.typography.labelSmall)
                                        Text(Formatters.formatCurrency(totalPurchased, currencyCode), fontWeight = FontWeight.SemiBold)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Paid", style = MaterialTheme.typography.labelSmall)
                                        Text(Formatters.formatCurrency(totalPaid, currencyCode), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                    }
                                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                        Text("Credit Due", style = MaterialTheme.typography.labelSmall)
                                        Text(Formatters.formatCurrency(outstanding, currencyCode), color = if (outstanding > 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    }
                                }
                                if (supplierPurchases.isNotEmpty()) {
                                    HorizontalDivider()
                                    Text("Purchase history (${supplierPurchases.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                    supplierPurchases.forEach { purchase ->
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(purchase.referenceNumber.ifBlank { "Purchase #${purchase.id}" }, style = MaterialTheme.typography.bodyMedium)
                                                Text(java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault()).format(java.util.Date(purchase.purchaseDateMillis)), style = MaterialTheme.typography.bodySmall)
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(Formatters.formatCurrency(purchase.totalAmount, currencyCode), fontWeight = FontWeight.SemiBold)
                                                Text("Due: " + Formatters.formatCurrency((purchase.totalAmount - purchase.paidAmount).coerceAtLeast(0.0), currencyCode), style = MaterialTheme.typography.bodySmall, color = if (purchase.totalAmount > purchase.paidAmount) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                        val due = (purchase.totalAmount - purchase.paidAmount).coerceAtLeast(0.0)
                                        if (!readOnly && due > 0.0) {
                                            TextButton(onClick = { selectedPurchaseForPayment = purchase; resetForm("supplierpayment"); amount = "" }) { Text("Record Payment") }
                                        }
                                    }
                                }
                                if (!readOnly) TextButton(onClick = { onDeleteSupplier(s.id) }) { Text("Delete") }
                            }
                        }
                    }
                }
                OperationsSection.PURCHASES -> {
                    if (purchases.isEmpty()) item { EmptyOperationsCard("Record material purchases. Linked stock quantities increase automatically.") }
                    items(purchases, key = { it.id }) { p ->
                        Card { Column(Modifier.padding(12.dp)) { Text(p.referenceNumber.ifBlank { "Purchase #" + p.id }, fontWeight = FontWeight.Bold); Text(p.supplierName + " • " + p.totalAmount + " " + currencyCode); Text("Paid: " + p.paidAmount + " • " + p.paymentStatus); Text(p.notes) } }
                    }
                }
                OperationsSection.JOB_COSTS -> {
                    if (costs.isEmpty()) item { EmptyOperationsCard("Add material, labour, transport and other costs to each project.") }
                    items(costs, key = { it.id }) { c ->
                        val projectName = projects.firstOrNull { it.id == c.projectId }?.name ?: "Project"
                        Card { Column(Modifier.padding(12.dp)) { Text(projectName, fontWeight = FontWeight.Bold); Text(c.category + " • " + c.description); Text(c.amount.toString() + " " + currencyCode); if (!readOnly) TextButton(onClick = { onDeleteCost(c.id) }) { Text("Delete") } } }
                    }
                }
                OperationsSection.REMINDERS -> {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Text(
                                "Future reminders can notify this phone at the scheduled time. Allow BizFlow notifications when Android asks. Delivery may be delayed by battery-saving settings.",
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (reminders.isEmpty()) item { EmptyOperationsCard("Add follow-ups, site visits, payment due dates and job deadlines.") }
                    items(reminders, key = { it.id }) { r ->
                        Card { Column(Modifier.padding(12.dp)) {
                            Text(r.title, fontWeight = FontWeight.Bold)
                            Text(java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", java.util.Locale.getDefault()).format(java.util.Date(r.dueAtMillis)))
                            Text(r.description)
                            if (!readOnly) Row { TextButton(onClick = { onSaveReminder(r.copy(isCompleted = !r.isCompleted)) }) { Text(if (r.isCompleted) "Mark Pending" else "Mark Done") }; TextButton(onClick = { onDeleteReminder(r.id) }) { Text("Delete") } }
                        } }
                    }
                }
            }
        }
    }

    if (showBarcodeScanner) {
        BarcodeScannerDialog(
            onBarcodeDetected = { value ->
                if (barcodeScanPurpose == "CREATE") barcode = value else scannedBarcodeLookup = value
                showBarcodeScanner = false
            },
            onDismiss = { showBarcodeScanner = false }
        )
    }

    if (dialog.isNotBlank() && !readOnly) {
        AlertDialog(
            onDismissRequest = { dialog = "" },
            title = { Text(when(dialog) {
                "stock" -> "Add Stock Item"; "stockout" -> "Record Material Used"; "stockadjust" -> "Adjust Stock"
                "project" -> "New Project"; "supplier" -> "New Supplier"
                "purchase" -> "Record Purchase"; "supplierpayment" -> "Record Supplier Payment"; "cost" -> "Add Project Cost"
                else -> "Add Reminder"
            }) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (dialog) {
                        "stock" -> {
                            OpsField(name, { name = it }, "Item name")
                            OpsField(sku, { sku = it }, "SKU / code")
                            OpsField(barcode, { barcode = it }, "Barcode")
                            OutlinedButton(onClick = { barcodeScanPurpose = "CREATE"; showBarcodeScanner = true }) { Text("Scan barcode with camera") }
                            OpsField(category, { category = it }, "Category (Aluminium, Glass, Hardware...)")
                            OpsField(unit, { unit = it }, "Unit (pcs, ft, m², kg)")
                            OpsField(quantity, { quantity = it }, "Opening quantity", true)
                            OpsField(reorder, { reorder = it }, "Reorder level", true)
                            OpsField(costPrice, { costPrice = it }, "Average cost", true)
                            OpsField(salePrice, { salePrice = it }, "Selling price", true)
                        }
                        "stockout" -> {
                            Text("Available: " + (inventory.firstOrNull { it.id == inventoryId }?.quantityOnHand ?: 0.0))
                            OpsField(quantity, { quantity = it }, "Quantity used", true)
                            OpsField(description, { description = it }, "Project / reason")
                            Text("Link to project (optional)")
                            var stockProjectMenu by remember { mutableStateOf(false) }
                            OutlinedButton(onClick = { stockProjectMenu = true }) { Text(projects.firstOrNull { it.id == projectId }?.name ?: "No project selected") }
                            DropdownMenu(expanded = stockProjectMenu, onDismissRequest = { stockProjectMenu = false }) {
                                DropdownMenuItem(text = { Text("No project") }, onClick = { projectId = null; stockProjectMenu = false })
                                projects.forEach { p -> DropdownMenuItem(text = { Text(p.name) }, onClick = { projectId = p.id; stockProjectMenu = false }) }
                            }
                        }
                        "stockadjust" -> {
                            val selectedItem = inventory.firstOrNull { it.id == inventoryId }
                            Text("Item: " + (selectedItem?.name ?: "Not selected"))
                            Text("Current balance: " + (selectedItem?.quantityOnHand ?: 0.0) + " " + (selectedItem?.unit ?: ""))
                            OpsField(quantity, { quantity = it }, "Quantity change (+ or -)", true)
                            OpsField(description, { description = it }, "Adjustment reason")
                        }
                        "project" -> {
                            OpsField(name, { name = it }, "Project name")
                            OpsField(customerName, { customerName = it }, "Customer name")
                            OpsField(phone, { phone = it }, "Customer phone")
                            OpsField(location, { location = it }, "Site location")
                            OpsField(quotedAmount, { quotedAmount = it }, "Quoted amount", true)
                            OpsField(dueDate, { dueDate = it }, "Due date (YYYY-MM-DD)")
                            Text("Status: " + projectStatus)
                            var statusMenu by remember { mutableStateOf(false) }
                            OutlinedButton(onClick = { statusMenu = true }) { Text("Choose project status") }
                            DropdownMenu(expanded = statusMenu, onDismissRequest = { statusMenu = false }) {
                                listOf("PENDING", "STARTED", "IN_PROGRESS", "COMPLETED").forEach { status ->
                                    DropdownMenuItem(text = { Text(status.replace("_", " ")) }, onClick = { projectStatus = status; statusMenu = false })
                                }
                            }
                        }
                        "supplier" -> {
                            OpsField(name, { name = it }, "Supplier / company name")
                            OpsField(phone, { phone = it }, "Phone / WhatsApp")
                            OpsField(address, { address = it }, "Address")
                            OpsField(description, { description = it }, "Email / notes")
                        }
                        "purchase" -> {
                            OpsField(name, { name = it }, "Purchase reference")
                            OpsField(description, { description = it }, "Description")
                            OpsField(quantity, { quantity = it }, "Quantity", true)
                            OpsField(costPrice, { costPrice = it }, "Unit cost", true)
                            OpsField(amount, { amount = it }, "Amount paid", true)
                            Text("Supplier")
                            var supplierMenu by remember { mutableStateOf(false) }
                            OutlinedButton(onClick = { supplierMenu = true }) { Text(suppliers.firstOrNull { it.id == supplierId }?.name ?: "Choose supplier") }
                            DropdownMenu(expanded = supplierMenu, onDismissRequest = { supplierMenu = false }) {
                                suppliers.forEach { s -> DropdownMenuItem(text = { Text(s.name) }, onClick = { supplierId = s.id; supplierMenu = false }) }
                            }
                            Text("Stock item (optional)")
                            var stockMenu by remember { mutableStateOf(false) }
                            OutlinedButton(onClick = { stockMenu = true }) { Text(inventory.firstOrNull { it.id == inventoryId }?.name ?: "Choose stock item") }
                            DropdownMenu(expanded = stockMenu, onDismissRequest = { stockMenu = false }) {
                                inventory.forEach { item -> DropdownMenuItem(text = { Text(item.name) }, onClick = { inventoryId = item.id; stockMenu = false }) }
                            }
                        }
                        "supplierpayment" -> {
                            val purchase = selectedPurchaseForPayment ?: error("Select a purchase first.")
                            Text("Purchase: " + purchase.referenceNumber.ifBlank { "Purchase #" + purchase.id })
                            Text("Outstanding: " + Formatters.formatCurrency((purchase.totalAmount - purchase.paidAmount).coerceAtLeast(0.0), currencyCode))
                            OpsField(amount, { amount = it }, "Payment amount", true)
                        }
                        "cost" -> {
                            Text("Project")
                            var projectMenu by remember { mutableStateOf(false) }
                            OutlinedButton(onClick = { projectMenu = true }) { Text(projects.firstOrNull { it.id == projectId }?.name ?: "Choose project") }
                            DropdownMenu(expanded = projectMenu, onDismissRequest = { projectMenu = false }) {
                                projects.forEach { p -> DropdownMenuItem(text = { Text(p.name) }, onClick = { projectId = p.id; projectMenu = false }) }
                            }
                            OpsField(category, { category = it }, "Cost category (Material, Labour, Transport...)")
                            OpsField(description, { description = it }, "Description")
                            OpsField(amount, { amount = it }, "Cost amount", true)
                        }
                        "reminder" -> {
                            OpsField(name, { name = it }, "Reminder title")
                            OpsField(description, { description = it }, "Details")
                            OpsField(dueDate, { dueDate = it }, "Due date (YYYY-MM-DD)")
                        }
                    }
                    formError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                Button(onClick = {
                    try {
                        when (dialog) {
                            "stock" -> {
                                require(name.isNotBlank()) { "Enter item name." }
                                onSaveInventory(InventoryItemEntity(sku = sku, barcode = barcode.trim(), name = name, category = category.ifBlank { "General" }, unit = unit.ifBlank { "pcs" }, quantityOnHand = quantity.toDoubleOrNull() ?: 0.0, reorderLevel = reorder.toDoubleOrNull() ?: 0.0, averageCost = costPrice.toDoubleOrNull() ?: 0.0, salePrice = salePrice.toDoubleOrNull() ?: 0.0))
                            }
                            "stockout" -> {
                                val qty = quantity.toDoubleOrNull() ?: error("Enter a valid quantity.")
                                require(qty > 0.0) { "Quantity must be greater than zero." }
                                val item = inventory.firstOrNull { it.id == inventoryId } ?: error("Select a stock item.")
                                val linkedCost = projectId?.takeIf { item.averageCost > 0.0 }?.let { pid ->
                                    ProjectCostEntity(projectId = pid, category = "Material", description = item.name + " used" + if (description.isBlank()) "" else " — " + description, amount = qty * item.averageCost, quantity = qty, unit = item.unit, inventoryItemId = item.id)
                                }
                                onRecordMovement(InventoryMovementEntity(inventoryItemId = item.id, movementType = InventoryMovementType.USED, quantityChange = -qty, projectId = projectId, notes = description), linkedCost)
                            }
                            "stockadjust" -> {
                                val delta = quantity.toDoubleOrNull() ?: error("Enter a valid signed quantity change.")
                                require(delta.isFinite() && delta != 0.0) { "Adjustment quantity must be non-zero." }
                                require(description.isNotBlank()) { "Enter an adjustment reason." }
                                val item = inventory.firstOrNull { it.id == inventoryId } ?: error("Select a stock item.")
                                onRecordMovement(InventoryMovementEntity(
                                    inventoryItemId = item.id,
                                    movementType = InventoryMovementType.ADJUSTMENT,
                                    quantityChange = delta,
                                    unitCost = item.averageCost,
                                    notes = description.trim()
                                ), null)
                            }
                            "project" -> {
                                require(name.isNotBlank()) { "Enter project name." }
                                val due = runCatching { LocalDate.parse(dueDate).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() }.getOrNull()
                                onSaveProject(ProjectEntity(name = name, customerName = customerName, location = location, quotedAmount = quotedAmount.toDoubleOrNull() ?: 0.0, dueDateMillis = due, status = projectStatus, notes = if (phone.isBlank()) "" else "Customer phone: " + phone))
                            }
                            "supplier" -> {
                                require(name.isNotBlank()) { "Enter supplier name." }
                                onSaveSupplier(SupplierEntity(name = name, phone = phone, address = address, notes = description))
                            }
                            "purchase" -> {
                                val qty = quantity.toDoubleOrNull() ?: error("Enter quantity.")
                                val unitCost = costPrice.toDoubleOrNull() ?: error("Enter unit cost.")
                                require(qty > 0.0 && unitCost >= 0.0) { "Enter valid quantity and cost." }
                                val itemName = inventory.firstOrNull { it.id == inventoryId }?.name ?: description.ifBlank { "Materials" }
                                val total = qty * unitCost
                                onSavePurchase(PurchaseEntity(supplierId = supplierId, supplierName = suppliers.firstOrNull { it.id == supplierId }?.name.orEmpty(), referenceNumber = name, subtotal = total, totalAmount = total, paidAmount = amount.toDoubleOrNull() ?: 0.0, paymentStatus = if ((amount.toDoubleOrNull() ?: 0.0) >= total) "PAID" else if ((amount.toDoubleOrNull() ?: 0.0) > 0.0) "PARTIALLY_PAID" else "UNPAID", notes = description), listOf(PurchaseItemEntity(purchaseId = 0L, inventoryItemId = inventoryId, description = itemName, quantity = qty, unitCost = unitCost, lineTotal = total)))
                            }
                            "supplierpayment" -> {
                                val purchase = selectedPurchaseForPayment ?: error("Select a purchase first.")
                                val payment = amount.toDoubleOrNull() ?: error("Enter a valid payment amount.")
                                require(payment > 0.0) { "Payment must be greater than zero." }
                                require(payment <= purchase.totalAmount - purchase.paidAmount + 0.01) { "Payment exceeds the outstanding balance." }
                                onRecordSupplierPayment(purchase.id, payment)
                                selectedPurchaseForPayment = null
                            }
                            "cost" -> {
                                val pid = projectId ?: error("Choose a project.")
                                require(description.isNotBlank()) { "Enter a description." }
                                val value = amount.toDoubleOrNull() ?: error("Enter a valid amount.")
                                require(value >= 0.0) { "Amount cannot be negative." }
                                onSaveCost(ProjectCostEntity(projectId = pid, category = category.ifBlank { "Other" }, description = description, amount = value))
                            }
                            "reminder" -> {
                                require(name.isNotBlank()) { "Enter reminder title." }
                                val due = LocalDate.parse(dueDate).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                                onSaveReminder(BusinessReminderEntity(title = name, description = description, dueAtMillis = due))
                            }
                        }
                        dialog = ""
                    } catch (e: Exception) { formError = e.message ?: "Please check the details." }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun OpsField(value: String, onValueChange: (String) -> Unit, label: String, numeric: Boolean = false) {
    OutlinedTextField(value = value, onValueChange = onValueChange, label = { Text(label) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
}

@Composable
private fun EmptyOperationsCard(message: String) {
    Card { Text(message, modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
}
