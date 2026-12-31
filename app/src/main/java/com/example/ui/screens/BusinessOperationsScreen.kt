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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import com.example.data.local.PurchaseOrderEntity
import com.example.data.local.PurchaseOrderItemEntity
import com.example.data.local.PurchaseOrderStatus
import com.example.data.local.GoodsReceiptEntity
import com.example.data.local.GoodsReceiptItemEntity
import com.example.data.local.GoodsReceiptStatus
import com.example.data.local.SupplierReturnEntity
import com.example.data.local.SupplierReturnItemEntity
import com.example.data.local.SupplierReturnStatus
import com.example.data.local.SupplierEntity
import com.example.util.Formatters
import com.example.documents.ShareHelper
import java.io.File
import com.example.ui.localization.localizedUiText
import java.time.LocalDate

private data class SupplierReturnDraftLine(
    val inventoryItemId: Long,
    val description: String,
    val unit: String,
    val availableQuantity: Double,
    val quantity: String = "0",
    val unitCost: String = "0"
)

private data class GoodsReceiptDraftLine(
    val purchaseOrderItemId: Long,
    val description: String,
    val unit: String,
    val remainingQuantity: Double,
    val acceptedQuantity: String = "0",
    val rejectedQuantity: String = "0",
    val unitCost: String = "0"
)

private data class PurchaseOrderDraftLine(
    val description: String = "",
    val unit: String = "pcs",
    val quantity: String = "1",
    val unitCost: String = "0",
    val inventoryId: Long? = null
)

private enum class OperationsSection(val label: String) {
    STOCK("Stock"), STOCK_LEDGER("Stock Ledger"), PROJECTS("Projects"), SUPPLIERS("Suppliers"),
    PURCHASES("Purchases"), PURCHASE_ORDERS("Purchase Orders"), GOODS_RECEIPTS("Goods Receipts"), SUPPLIER_RETURNS("Supplier Returns"), JOB_COSTS("Job Costs"), REMINDERS("Reminders")
}

@Composable
fun BusinessOperationsScreen(
    inventory: List<InventoryItemEntity>,
    projects: List<ProjectEntity>,
    suppliers: List<SupplierEntity>,
    purchases: List<PurchaseEntity>,
    inventoryMovements: List<InventoryMovementEntity> = emptyList(),
    purchaseOrders: List<PurchaseOrderEntity> = emptyList(),
    purchaseOrderItems: List<PurchaseOrderItemEntity> = emptyList(),
    goodsReceipts: List<GoodsReceiptEntity> = emptyList(),
    goodsReceiptItems: List<GoodsReceiptItemEntity> = emptyList(),
    supplierReturns: List<SupplierReturnEntity> = emptyList(),
    supplierReturnItems: List<SupplierReturnItemEntity> = emptyList(),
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
    onSavePurchaseOrder: (PurchaseOrderEntity, List<PurchaseOrderItemEntity>) -> Unit,
    onTransitionPurchaseOrder: (Long, String) -> Unit,
    onGeneratePurchaseOrderPdf: (PurchaseOrderEntity, List<PurchaseOrderItemEntity>, (File) -> Unit) -> Unit,
    onGeneratePurchaseOrderJpg: (PurchaseOrderEntity, List<PurchaseOrderItemEntity>, (File) -> Unit) -> Unit,
    onPostGoodsReceipt: (GoodsReceiptEntity, List<GoodsReceiptItemEntity>) -> Unit,
    onPostSupplierReturn: (SupplierReturnEntity, List<SupplierReturnItemEntity>) -> Unit,
    onRecordSupplierPayment: (Long, Double) -> Unit,
    onSaveCost: (ProjectCostEntity) -> Unit,
    onDeleteCost: (Long) -> Unit,
    onSaveReminder: (BusinessReminderEntity) -> Unit,
    onDeleteReminder: (Long) -> Unit,
    onOpenAssets: () -> Unit,
    readOnly: Boolean = false,
    onBack: () -> Unit
) {
    val context = LocalContext.current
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
    val poLines = remember { mutableStateListOf(PurchaseOrderDraftLine()) }
    var poDiscount by remember { mutableStateOf("0") }
    var poTax by remember { mutableStateOf("0") }
    var selectedPurchaseOrderForReceiving by remember { mutableStateOf<PurchaseOrderEntity?>(null) }
    val receiptLines = remember { mutableStateListOf<GoodsReceiptDraftLine>() }
    var selectedGoodsReceiptId by remember { mutableStateOf<Long?>(null) }
    val returnLines = remember { mutableStateListOf<SupplierReturnDraftLine>() }
    var returnReason by remember { mutableStateOf("") }

    fun resetForm(type: String) {
        dialog = type
        name = ""; sku = ""; barcode = ""; category = ""; unit = "pcs"; quantity = ""
        reorder = "0"; costPrice = ""; salePrice = ""; phone = ""; address = ""
        customerName = ""; location = ""; quotedAmount = ""; projectStatus = "PENDING"
        dueDate = LocalDate.now().plusDays(7).toString()
        description = ""; amount = ""; supplierId = null; inventoryId = null
        projectId = projects.firstOrNull()?.id; selectedReminder = null; formError = null
        poLines.clear(); poLines.add(PurchaseOrderDraftLine())
        poDiscount = "0"; poTax = "0"
        selectedPurchaseOrderForReceiving = null; receiptLines.clear()
        selectedGoodsReceiptId = null; returnLines.clear(); returnReason = ""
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
                FilterChip(selected = section == tab, onClick = { section = tab }, label = { Text(localizedUiText(tab.label)) })
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(when (section) {
                OperationsSection.STOCK -> "Inventory items"
                OperationsSection.STOCK_LEDGER -> "Stock movement history"
                OperationsSection.PROJECTS -> "Customer projects"
                OperationsSection.SUPPLIERS -> "Suppliers"
                OperationsSection.PURCHASES -> "Purchase history"
                OperationsSection.PURCHASE_ORDERS -> localizedUiText("Purchase orders and approvals")
                OperationsSection.GOODS_RECEIPTS -> localizedUiText("Goods received notes")
                OperationsSection.SUPPLIER_RETURNS -> localizedUiText("Supplier returns")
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
                if (section != OperationsSection.STOCK_LEDGER && section != OperationsSection.GOODS_RECEIPTS) {
                    Button(onClick = {
                        barcodeScanPurpose = "CREATE"
                        resetForm(when(section) {
                            OperationsSection.STOCK -> "stock"
                            OperationsSection.STOCK_LEDGER -> "stock"
                            OperationsSection.PROJECTS -> "project"
                            OperationsSection.SUPPLIERS -> "supplier"
                            OperationsSection.PURCHASES -> "purchase"
                            OperationsSection.PURCHASE_ORDERS -> "purchaseorder"
                            OperationsSection.GOODS_RECEIPTS -> "goodsreceipt"
                            OperationsSection.SUPPLIER_RETURNS -> "supplierreturn"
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
                OperationsSection.PURCHASE_ORDERS -> {
                    if (purchaseOrders.isEmpty()) item { EmptyOperationsCard(localizedUiText("Create a purchase order before receiving stock. Existing purchase history remains separate.")) }
                    items(purchaseOrders, key = { it.id }) { order ->
                        val lines = purchaseOrderItems.filter { it.purchaseOrderId == order.id }
                        val accepted = goodsReceiptItems.filter { item -> goodsReceipts.any { it.id == item.goodsReceiptId && it.purchaseOrderId == order.id && it.status == GoodsReceiptStatus.POSTED } }
                            .groupBy { it.purchaseOrderItemId }.mapValues { (_, rows) -> rows.sumOf { it.acceptedQuantity } }
                        Card {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(order.orderNumber, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Text(order.supplierName + " • " + order.status.replace("_", " "))
                                Text("Total: " + Formatters.formatCurrency(order.totalAmount, order.currencyCode))
                                lines.forEach { line ->
                                    Text(line.description + " • " + (accepted[line.id] ?: 0.0) + " / " + line.quantity + " " + line.unit, style = MaterialTheme.typography.bodySmall)
                                }
                                if (order.notes.isNotBlank()) Text(order.notes, style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = {
                                        onGeneratePurchaseOrderPdf(order, lines) { file ->
                                            ShareHelper.sharePdf(context, file, "Purchase Order ${order.orderNumber}")
                                        }
                                    }) { Text("PDF") }
                                    OutlinedButton(onClick = {
                                        onGeneratePurchaseOrderJpg(order, lines) { file ->
                                            ShareHelper.shareImageJpg(context, file, "Purchase Order ${order.orderNumber}")
                                        }
                                    }) { Text("JPG") }
                                }
                                if (!readOnly) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (order.status == PurchaseOrderStatus.DRAFT) {
                                        TextButton(onClick = { onTransitionPurchaseOrder(order.id, PurchaseOrderStatus.APPROVED) }) { Text(localizedUiText("Approve")) }
                                    }
                                    if (order.status == PurchaseOrderStatus.APPROVED) {
                                        TextButton(onClick = { onTransitionPurchaseOrder(order.id, PurchaseOrderStatus.SENT) }) { Text(localizedUiText("Mark Sent")) }
                                    }
                                    if (order.status == PurchaseOrderStatus.SENT || order.status == PurchaseOrderStatus.APPROVED || order.status == PurchaseOrderStatus.PARTIALLY_RECEIVED) {
                                        TextButton(onClick = {
                                            selectedPurchaseOrderForReceiving = order
                                            resetForm("goodsreceipt")
                                            selectedPurchaseOrderForReceiving = order
                                            receiptLines.clear()
                                            receiptLines.addAll(lines.map { line ->
                                                val alreadyReceived = accepted[line.id] ?: 0.0
                                                GoodsReceiptDraftLine(
                                                    purchaseOrderItemId = line.id,
                                                    description = line.description,
                                                    unit = line.unit,
                                                    remainingQuantity = (line.quantity - alreadyReceived).coerceAtLeast(0.0),
                                                    acceptedQuantity = (line.quantity - alreadyReceived).coerceAtLeast(0.0).toString(),
                                                    unitCost = line.unitCost.toString()
                                                )
                                            })
                                        }) { Text(localizedUiText(localizedUiText("Receive Goods"))) }
                                    }
                                    if (order.status == PurchaseOrderStatus.DRAFT || order.status == PurchaseOrderStatus.APPROVED || order.status == PurchaseOrderStatus.SENT && goodsReceipts.none { it.purchaseOrderId == order.id && it.status == GoodsReceiptStatus.POSTED }) {
                                        TextButton(onClick = { onTransitionPurchaseOrder(order.id, PurchaseOrderStatus.CANCELLED) }) { Text("Cancel") }
                                    }
                                }
                            }
                        }
                    }
                }
                OperationsSection.GOODS_RECEIPTS -> {
                    if (goodsReceipts.isEmpty()) item { EmptyOperationsCard("Posted goods receipts will appear here. Receive goods from an approved or sent purchase order.") }
                    items(goodsReceipts, key = { it.id }) { receipt ->
                        val order = purchaseOrders.firstOrNull { it.id == receipt.purchaseOrderId }
                        val rows = goodsReceiptItems.filter { it.goodsReceiptId == receipt.id }
                        Card { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(receipt.receiptNumber, fontWeight = FontWeight.Bold)
                            Text((order?.orderNumber ?: "Purchase order") + " • " + receipt.status)
                            rows.forEach { row ->
                                val itemName = inventory.firstOrNull { it.id == row.inventoryItemId }?.name ?: purchaseOrderItems.firstOrNull { it.id == row.purchaseOrderItemId }?.description.orEmpty()
                                Text(itemName + " • Accepted: " + row.acceptedQuantity + " • Rejected: " + row.rejectedQuantity, style = MaterialTheme.typography.bodySmall)
                            }
                            if (receipt.notes.isNotBlank()) Text(receipt.notes, style = MaterialTheme.typography.bodySmall)
                        } }
                    }
                }
                OperationsSection.SUPPLIER_RETURNS -> {
                    if (supplierReturns.isEmpty()) item { EmptyOperationsCard("Record returned stock against an accepted goods receipt.") }
                    items(supplierReturns, key = { it.id }) { record ->
                        val lines = supplierReturnItems.filter { it.supplierReturnId == record.id }
                        Card { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(record.returnNumber, fontWeight = FontWeight.Bold)
                            Text(record.supplierName + " • " + record.status)
                            Text("Total: " + Formatters.formatCurrency(record.totalAmount, currencyCode))
                            lines.forEach { line -> Text(line.description + " • " + line.quantity + " " + line.unit, style = MaterialTheme.typography.bodySmall) }
                            if (record.reason.isNotBlank()) Text(record.reason, style = MaterialTheme.typography.bodySmall)
                        } }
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
            title = { Text(localizedUiText(when(dialog) {
                "stock" -> "Add Stock Item"; "stockout" -> "Record Material Used"; "stockadjust" -> "Adjust Stock"
                "project" -> "New Project"; "supplier" -> "New Supplier"
                "purchase" -> "Record Purchase"; "purchaseorder" -> "New Purchase Order"; "goodsreceipt" -> "Receive Goods"; "supplierreturn" -> "Supplier Return"
                "supplierpayment" -> "Record Supplier Payment"; "cost" -> "Add Project Cost"
                else -> "Add Reminder"
            })) },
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
                            Text(localizedUiText("Supplier"))
                            var supplierMenu by remember { mutableStateOf(false) }
                            OutlinedButton(onClick = { supplierMenu = true }) { Text(suppliers.firstOrNull { it.id == supplierId }?.name ?: localizedUiText("Choose supplier")) }
                            DropdownMenu(expanded = supplierMenu, onDismissRequest = { supplierMenu = false }) {
                                suppliers.forEach { s -> DropdownMenuItem(text = { Text(s.name) }, onClick = { supplierId = s.id; supplierMenu = false }) }
                            }
                            Text("Stock item (optional)")
                            var stockMenu by remember { mutableStateOf(false) }
                            OutlinedButton(onClick = { stockMenu = true }) { Text(inventory.firstOrNull { it.id == inventoryId }?.name ?: localizedUiText("Choose stock item")) }
                            DropdownMenu(expanded = stockMenu, onDismissRequest = { stockMenu = false }) {
                                inventory.forEach { item -> DropdownMenuItem(text = { Text(item.name) }, onClick = { inventoryId = item.id; stockMenu = false }) }
                            }
                        }
                        "purchaseorder" -> {
                            val subtotalPreview = poLines.sumOf { (it.quantity.toDoubleOrNull() ?: 0.0) * (it.unitCost.toDoubleOrNull() ?: 0.0) }
                            val discountPreview = poDiscount.toDoubleOrNull() ?: 0.0
                            val taxPreview = poTax.toDoubleOrNull() ?: 0.0
                            Text(localizedUiText("Purchase order items"), fontWeight = FontWeight.SemiBold)
                            poLines.forEachIndexed { index, line ->
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                                    Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text("${localizedUiText("Item")} ${index + 1}", fontWeight = FontWeight.SemiBold)
                                            if (poLines.size > 1) TextButton(onClick = { poLines.removeAt(index) }) { Text(localizedUiText("Remove")) }
                                        }
                                        OpsField(line.description, { poLines[index] = poLines[index].copy(description = it) }, localizedUiText("Item description"))
                                        OpsField(line.unit, { poLines[index] = poLines[index].copy(unit = it) }, "Unit")
                                        OpsField(line.quantity, { poLines[index] = poLines[index].copy(quantity = it) }, localizedUiText("Quantity"), true)
                                        OpsField(line.unitCost, { poLines[index] = poLines[index].copy(unitCost = it) }, localizedUiText("Unit cost"), true)
                                        Text("Line total: " + Formatters.formatCurrency((line.quantity.toDoubleOrNull() ?: 0.0) * (line.unitCost.toDoubleOrNull() ?: 0.0), currencyCode), style = MaterialTheme.typography.bodySmall)
                                        var stockMenu by remember(index) { mutableStateOf(false) }
                                        OutlinedButton(onClick = { stockMenu = true }) {
                                            Text(inventory.firstOrNull { it.id == line.inventoryId }?.name ?: localizedUiText("Link stock item (optional)"))
                                        }
                                        DropdownMenu(expanded = stockMenu, onDismissRequest = { stockMenu = false }) {
                                            DropdownMenuItem(text = { Text(localizedUiText("No stock link")) }, onClick = { poLines[index] = poLines[index].copy(inventoryId = null); stockMenu = false })
                                            inventory.forEach { stock -> DropdownMenuItem(text = { Text(stock.name) }, onClick = {
                                                poLines[index] = poLines[index].copy(inventoryId = stock.id, description = stock.name, unit = stock.unit, unitCost = stock.averageCost.toString())
                                                stockMenu = false
                                            }) }
                                        }
                                    }
                                }
                            }
                            OutlinedButton(onClick = { poLines.add(PurchaseOrderDraftLine()) }) { Text("+ " + localizedUiText("Add item")) }
                            OpsField(poDiscount, { poDiscount = it }, "Discount", true)
                            OpsField(poTax, { poTax = it }, localizedUiText("Tax"), true)
                            Text(localizedUiText("Subtotal") + ": " + Formatters.formatCurrency(subtotalPreview, currencyCode), style = MaterialTheme.typography.bodySmall)
                            Text(localizedUiText("Discount") + ": " + Formatters.formatCurrency(discountPreview, currencyCode), style = MaterialTheme.typography.bodySmall)
                            Text(localizedUiText("Tax") + ": " + Formatters.formatCurrency(taxPreview, currencyCode), style = MaterialTheme.typography.bodySmall)
                            Text(localizedUiText("Total") + ": " + Formatters.formatCurrency(subtotalPreview - discountPreview + taxPreview, currencyCode), fontWeight = FontWeight.SemiBold)
                            Text("Supplier")
                            var poSupplierMenu by remember { mutableStateOf(false) }
                            OutlinedButton(onClick = { poSupplierMenu = true }) { Text(suppliers.firstOrNull { it.id == supplierId }?.name ?: "Choose supplier") }
                            DropdownMenu(expanded = poSupplierMenu, onDismissRequest = { poSupplierMenu = false }) {
                                suppliers.forEach { s -> DropdownMenuItem(text = { Text(s.name) }, onClick = { supplierId = s.id; poSupplierMenu = false }) }
                            }
                        }
                        "goodsreceipt" -> {
                            val order = selectedPurchaseOrderForReceiving ?: error("Select a purchase order.")
                            Text(localizedUiText("Purchase order") + ": " + order.orderNumber)
                            Text(localizedUiText("Supplier") + ": " + order.supplierName)
                            if (receiptLines.isEmpty()) Text("This purchase order has no remaining item lines.")
                            receiptLines.forEachIndexed { index, line ->
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                                    Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text(line.description, fontWeight = FontWeight.SemiBold)
                                        Text(localizedUiText("Remaining accepted quantity") + ": " + line.remainingQuantity + " " + line.unit, style = MaterialTheme.typography.bodySmall)
                                        OpsField(line.acceptedQuantity, { receiptLines[index] = receiptLines[index].copy(acceptedQuantity = it) }, localizedUiText("Accepted quantity"), true)
                                        OpsField(line.rejectedQuantity, { receiptLines[index] = receiptLines[index].copy(rejectedQuantity = it) }, localizedUiText("Rejected quantity"), true)
                                        OpsField(line.unitCost, { receiptLines[index] = receiptLines[index].copy(unitCost = it) }, localizedUiText("Unit cost"), true)
                                    }
                                }
                            }
                            OpsField(description, { description = it }, "Receiving notes")
                        }
                        "supplierreturn" -> {
                            Text(localizedUiText("Goods Receipts"))
                            var returnReceiptMenu by remember { mutableStateOf(false) }
                            OutlinedButton(onClick = { returnReceiptMenu = true }) {
                                Text(goodsReceipts.firstOrNull { it.id == selectedGoodsReceiptId }?.receiptNumber ?: localizedUiText("Choose goods receipt"))
                            }
                            DropdownMenu(expanded = returnReceiptMenu, onDismissRequest = { returnReceiptMenu = false }) {
                                goodsReceipts.filter { it.status == GoodsReceiptStatus.POSTED }.forEach { grn ->
                                    DropdownMenuItem(text = { Text(grn.receiptNumber) }, onClick = {
                                        selectedGoodsReceiptId = grn.id
                                        val receiptRows = goodsReceiptItems.filter { it.goodsReceiptId == grn.id && it.inventoryItemId != null }
                                        val priorReturnIds = supplierReturns.filter { it.goodsReceiptId == grn.id && it.status == SupplierReturnStatus.POSTED }.map { it.id }.toSet()
                                        val alreadyReturned = supplierReturnItems.filter { it.supplierReturnId in priorReturnIds && it.inventoryItemId != null }
                                            .groupBy { it.inventoryItemId!! }.mapValues { (_, rows) -> rows.sumOf { it.quantity } }
                                        val availableByStock = receiptRows.groupBy { it.inventoryItemId!! }
                                            .mapValues { (stockId, rows) -> rows.sumOf { it.acceptedQuantity } - (alreadyReturned[stockId] ?: 0.0) }
                                        returnLines.clear()
                                        availableByStock.forEach { (stockId, available) ->
                                            if (available > 0.0000001) {
                                                val stock = inventory.firstOrNull { it.id == stockId }
                                                val sourceLine = receiptRows.firstOrNull { it.inventoryItemId == stockId }
                                                if (stock != null && sourceLine != null) returnLines.add(
                                                    SupplierReturnDraftLine(stockId, stock.name, stock.unit, available, "0", sourceLine.unitCost.toString())
                                                )
                                            }
                                        }
                                        returnReceiptMenu = false
                                    })
                                }
                            }
                            if (returnLines.isEmpty()) Text(localizedUiText("No eligible accepted stock remains on this receipt."))
                            returnLines.forEachIndexed { index, line ->
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                                    Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text(line.description, fontWeight = FontWeight.SemiBold)
                                        Text(localizedUiText("Available to return") + ": " + line.availableQuantity + " " + line.unit, style = MaterialTheme.typography.bodySmall)
                                        OpsField(line.quantity, { returnLines[index] = returnLines[index].copy(quantity = it) }, localizedUiText("Return quantity"), true)
                                        OpsField(line.unitCost, { returnLines[index] = returnLines[index].copy(unitCost = it) }, localizedUiText("Unit cost"), true)
                                    }
                                }
                            }
                            OpsField(returnReason, { returnReason = it }, "Return reason")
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
                            "purchaseorder" -> {
                                require(poLines.isNotEmpty()) { "Add at least one purchase order item." }
                                val discountValue = poDiscount.toDoubleOrNull() ?: error("Enter a valid discount.")
                                val taxValue = poTax.toDoubleOrNull() ?: error("Enter a valid tax amount.")
                                require(discountValue.isFinite() && taxValue.isFinite() && discountValue >= 0.0 && taxValue >= 0.0) { "Enter valid discount and tax amounts." }
                                val savedLines = poLines.map { line ->
                                    val qty = line.quantity.toDoubleOrNull() ?: error("Enter a valid quantity for every item.")
                                    val unitCost = line.unitCost.toDoubleOrNull() ?: error("Enter a valid unit cost for every item.")
                                    require(line.description.isNotBlank() && line.unit.isNotBlank() && qty.isFinite() && unitCost.isFinite() && qty > 0.0 && unitCost >= 0.0) { "Each item needs a description, unit, positive quantity and valid unit cost." }
                                    val lineTotal = qty * unitCost
                                    require(lineTotal.isFinite()) { "Item line total is too large." }
                                    PurchaseOrderItemEntity(purchaseOrderId = 0, inventoryItemId = line.inventoryId, description = line.description.trim(), unit = line.unit.trim(), quantity = qty, unitCost = unitCost, lineTotal = lineTotal)
                                }
                                val subtotal = savedLines.sumOf { it.lineTotal }
                                val total = subtotal - discountValue + taxValue
                                require(total >= 0.0) { "Discount cannot exceed the order subtotal." }
                                onSavePurchaseOrder(
                                    PurchaseOrderEntity(
                                        orderNumber = "", supplierId = supplierId,
                                        supplierName = suppliers.firstOrNull { it.id == supplierId }?.name.orEmpty(),
                                        supplierPhone = suppliers.firstOrNull { it.id == supplierId }?.phone.orEmpty(),
                                        currencyCode = currencyCode, subtotal = subtotal, discount = discountValue,
                                        tax = taxValue, totalAmount = total, notes = description
                                    ), savedLines
                                )
                            }
                            "goodsreceipt" -> {
                                val order = selectedPurchaseOrderForReceiving ?: error("Select a purchase order.")
                                val orderLines = purchaseOrderItems.filter { it.purchaseOrderId == order.id }.associateBy { it.id }
                                val receiptItems = receiptLines.mapNotNull { draft ->
                                    val acceptedQty = draft.acceptedQuantity.toDoubleOrNull() ?: error("Enter a valid accepted quantity for ${draft.description}.")
                                    val rejectedQty = draft.rejectedQuantity.toDoubleOrNull() ?: error("Enter a valid rejected quantity for ${draft.description}.")
                                    val unitCost = draft.unitCost.toDoubleOrNull() ?: error("Enter a valid unit cost for ${draft.description}.")
                                    require(acceptedQty.isFinite() && rejectedQty.isFinite() && unitCost.isFinite() && acceptedQty >= 0.0 && rejectedQty >= 0.0 && unitCost >= 0.0) { "Enter valid quantities and cost for every receipt line." }
                                    require(acceptedQty + rejectedQty <= draft.remainingQuantity + 0.0000001) { "Accepted plus rejected quantity exceeds the remaining order quantity for ${draft.description}." }
                                    if (acceptedQty + rejectedQty <= 0.0) null else {
                                        val orderLine = orderLines[draft.purchaseOrderItemId] ?: error("Purchase order item not found.")
                                        GoodsReceiptItemEntity(
                                            goodsReceiptId = 0, purchaseOrderItemId = orderLine.id, inventoryItemId = orderLine.inventoryItemId,
                                            acceptedQuantity = acceptedQty, rejectedQuantity = rejectedQty, unitCost = unitCost,
                                            rejectionReason = if (rejectedQty > 0.0) description else ""
                                        )
                                    }
                                }
                                require(receiptItems.isNotEmpty()) { "Enter at least one accepted or rejected quantity." }
                                onPostGoodsReceipt(
                                    GoodsReceiptEntity(receiptNumber = "", purchaseOrderId = order.id, supplierId = order.supplierId, notes = description),
                                    receiptItems
                                )
                                selectedPurchaseOrderForReceiving = null
                            }
                            "supplierreturn" -> {
                                val grnId = selectedGoodsReceiptId ?: error("Choose the goods receipt.")
                                val grn = goodsReceipts.firstOrNull { it.id == grnId } ?: error("Goods receipt not found.")
                                require(returnReason.isNotBlank()) { "Enter a return reason." }
                                val returnItems = returnLines.mapNotNull { line ->
                                    val qty = line.quantity.toDoubleOrNull() ?: error("Enter a valid return quantity for ${line.description}.")
                                    val unitCost = line.unitCost.toDoubleOrNull() ?: error("Enter a valid unit cost for ${line.description}.")
                                    require(qty.isFinite() && unitCost.isFinite() && qty >= 0.0 && unitCost >= 0.0) { "Enter valid return quantities and costs." }
                                    require(qty <= line.availableQuantity + 0.0000001) { "Return quantity exceeds the remaining accepted quantity for ${line.description}." }
                                    if (qty <= 0.0) null else SupplierReturnItemEntity(
                                        supplierReturnId = 0, inventoryItemId = line.inventoryItemId, description = line.description,
                                        unit = line.unit, quantity = qty, unitCost = unitCost, lineTotal = qty * unitCost
                                    )
                                }
                                require(returnItems.isNotEmpty()) { "Enter a positive return quantity for at least one item." }
                                val total = returnItems.sumOf { it.lineTotal }
                                onPostSupplierReturn(
                                    SupplierReturnEntity(
                                        returnNumber = "", supplierId = grn.supplierId,
                                        supplierName = suppliers.firstOrNull { it.id == grn.supplierId }?.name.orEmpty(),
                                        purchaseOrderId = grn.purchaseOrderId, goodsReceiptId = grn.id,
                                        totalAmount = total, reason = returnReason.trim()
                                    ), returnItems
                                )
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
