package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.CustomerEntity
import com.example.data.local.InventoryItemEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceItemEntity
import com.example.data.local.InvoiceWithDetails
import com.example.data.local.PaymentStatus
import com.example.data.local.QuotationWithDetails
import com.example.ui.components.AppDatePickerField
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.theme.JetBrainsMono
import com.example.util.Formatters

data class EditableLineItem(
    val locationLabel: String = "",
    val description: String = "",
    val qtyText: String = "1",
    val unit: String = "",
    val unitPriceText: String = ""
) {
    val qty: Double get() = Formatters.parseNonNegativeDouble(qtyText) ?: 0.0
    val unitPrice: Double get() = Formatters.parseNonNegativeDouble(unitPriceText) ?: 0.0
    val lineTotal: Double get() = Formatters.roundCurrency(qty * unitPrice)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceEditorScreen(
    editInvoiceId: Long? = null,
    duplicateFromId: Long? = null,
    fromQuoteId: Long? = null,
    preselectedCustomerId: Long? = null,
    customers: List<CustomerEntity>,
    inventoryItems: List<InventoryItemEntity> = emptyList(),
    currencyCode: String,
    businessName: String,
    loadInvoice: suspend (Long) -> InvoiceWithDetails?,
    loadQuotation: suspend (Long) -> QuotationWithDetails?,
    onSaveInvoice: (InvoiceEntity, List<InvoiceItemEntity>, onSaved: (Long) -> Unit) -> Unit,
    onNavigateToPreview: (Long) -> Unit,
    onBack: () -> Unit
) {
    var isLoaded by remember { mutableStateOf(false) }
    var existingCreatedAt by remember { mutableStateOf(System.currentTimeMillis()) }
    var invoiceNumber by remember { mutableStateOf("") }
    var invoiceDateMillis by remember { mutableStateOf(Formatters.todayEpochMillis()) }
    var selectedCustomerId by remember { mutableStateOf<Long?>(preselectedCustomerId) }
    var customerName by remember { mutableStateOf("") }
    var customerContact by remember { mutableStateOf("") }
    var customerAddress by remember { mutableStateOf("") }
    var projectName by remember { mutableStateOf("") }
    var projectLocation by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var discountText by remember { mutableStateOf("0") }
    var advanceText by remember { mutableStateOf("0") }
    var previousPayments by remember { mutableStateOf(0.0) }
    var notes by remember { mutableStateOf("") }
    var customerSignature by remember { mutableStateOf("") }
    var businessSignature by remember { mutableStateOf(businessName) }
    var sourceQuotationId by remember { mutableStateOf<Long?>(fromQuoteId) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showCustomerPicker by remember { mutableStateOf(false) }
    var showInventoryScanner by remember { mutableStateOf(false) }
    var scanTargetIndex by remember { mutableStateOf(0) }

    val lineItems = remember { mutableStateListOf(EditableLineItem()) }

    LaunchedEffect(editInvoiceId, duplicateFromId, fromQuoteId, preselectedCustomerId) {
        if (isLoaded) return@LaunchedEffect
        when {
            editInvoiceId != null && editInvoiceId > 0L -> {
                loadInvoice(editInvoiceId)?.let { data ->
                    val inv = data.invoice
                    existingCreatedAt = inv.createdAt
                    invoiceNumber = inv.invoiceNumber
                    invoiceDateMillis = inv.invoiceDateMillis
                    selectedCustomerId = inv.customerId
                    customerName = inv.customerName
                    customerContact = inv.customerContact
                    customerAddress = inv.customerAddress
                    projectName = inv.projectName
                    projectLocation = inv.projectLocation
                    description = inv.description
                    discountText = if (inv.discount == 0.0) "0" else inv.discount.toString()
                    advanceText = if (inv.advancePayment == 0.0) "0" else inv.advancePayment.toString()
                    previousPayments = inv.previousPayments
                    notes = inv.notes
                    customerSignature = inv.customerSignature
                    businessSignature = inv.businessSignature
                    sourceQuotationId = inv.sourceQuotationId
                    lineItems.clear()
                    if (data.items.isEmpty()) lineItems.add(EditableLineItem())
                    else data.items.sortedBy { it.sortOrder }.forEach {
                        lineItems.add(
                            EditableLineItem(
                                locationLabel = it.locationLabel,
                                description = it.description,
                                qtyText = Formatters.formatQuantity(it.quantity).replace(",", ""),
                                unit = it.unit,
                                unitPriceText = it.unitPrice.toString()
                            )
                        )
                    }
                }
            }
            duplicateFromId != null && duplicateFromId > 0L -> {
                loadInvoice(duplicateFromId)?.let { data ->
                    val inv = data.invoice
                    // Keep the original number on edit; new and duplicated invoices receive a number when saved.
                    invoiceNumber = ""
                    invoiceDateMillis = Formatters.todayEpochMillis()
                    selectedCustomerId = inv.customerId
                    customerName = inv.customerName
                    customerContact = inv.customerContact
                    customerAddress = inv.customerAddress
                    projectName = inv.projectName
                    projectLocation = inv.projectLocation
                    description = inv.description
                    discountText = if (inv.discount == 0.0) "0" else inv.discount.toString()
                    advanceText = "0"
                    previousPayments = 0.0
                    notes = inv.notes
                    customerSignature = inv.customerSignature
                    businessSignature = inv.businessSignature.ifBlank { businessName }
                    lineItems.clear()
                    if (data.items.isEmpty()) lineItems.add(EditableLineItem())
                    else data.items.sortedBy { it.sortOrder }.forEach {
                        lineItems.add(
                            EditableLineItem(
                                locationLabel = it.locationLabel,
                                description = it.description,
                                qtyText = Formatters.formatQuantity(it.quantity).replace(",", ""),
                                unit = it.unit,
                                unitPriceText = it.unitPrice.toString()
                            )
                        )
                    }
                }
            }
            fromQuoteId != null && fromQuoteId > 0L -> {
                loadQuotation(fromQuoteId)?.let { data ->
                    val q = data.quotation
                    invoiceNumber = ""
                    invoiceDateMillis = Formatters.todayEpochMillis()
                    selectedCustomerId = q.customerId
                    customerName = q.customerName
                    customerContact = q.customerContact
                    customerAddress = q.customerAddress
                    projectName = q.projectName
                    projectLocation = q.projectLocation
                    description = q.description
                    discountText = if (q.discount == 0.0) "0" else q.discount.toString()
                    notes = q.notes
                    businessSignature = q.signature.ifBlank { businessName }
                    sourceQuotationId = q.id
                    lineItems.clear()
                    if (data.items.isEmpty()) lineItems.add(EditableLineItem())
                    else data.items.sortedBy { it.sortOrder }.forEach {
                        lineItems.add(
                            EditableLineItem(
                                locationLabel = it.locationLabel,
                                description = it.description,
                                qtyText = Formatters.formatQuantity(it.quantity).replace(",", ""),
                                unit = it.unit,
                                unitPriceText = it.unitPrice.toString()
                            )
                        )
                    }
                }
            }
            preselectedCustomerId != null -> {
                customers.find { it.id == preselectedCustomerId }?.let { c ->
                    selectedCustomerId = c.id
                    customerName = c.name
                    customerContact = c.phone.ifBlank { c.whatsapp }
                    customerAddress = c.address
                }
            }
        }
        isLoaded = true
    }

    val subtotal = Formatters.roundCurrency(lineItems.sumOf { it.lineTotal })
    val discountVal = Formatters.parseNonNegativeDouble(discountText) ?: 0.0
    val advanceVal = Formatters.parseNonNegativeDouble(advanceText) ?: 0.0
    val netTotal = maxOf(0.0, Formatters.roundCurrency(subtotal - discountVal))
    val totalPaid = Formatters.roundCurrency(advanceVal + previousPayments)
    val remainingBalance = maxOf(0.0, Formatters.roundCurrency(netTotal - totalPaid))
    val computedStatus = when {
        remainingBalance <= 0.01 && (netTotal > 0.0 || totalPaid > 0.0) -> PaymentStatus.PAID
        totalPaid > 0.0 -> PaymentStatus.PARTIALLY_PAID
        else -> PaymentStatus.UNPAID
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
                title = {
                    Text(
                        when {
                            editInvoiceId != null && editInvoiceId > 0L -> "Edit Invoice"
                            fromQuoteId != null -> "Convert Quote to Invoice"
                            duplicateFromId != null -> "Duplicate Invoice"
                            else -> "New Invoice"
                        }
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Document Details Card
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("01  Invoice Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = invoiceNumber.ifBlank { "Generated automatically when saved" },
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Invoice Number (Automatic)") },
                            placeholder = { Text("INV-2026-0001") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("invoice_number_input")
                        )
                        AppDatePickerField(
                            label = "Invoice Date",
                            dateMillis = invoiceDateMillis,
                            onDateSelected = { invoiceDateMillis = it }
                        )
                    }
                }
            }

            // Customer & Project Card
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("02  Customer Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (customers.isNotEmpty()) {
                                Box {
                                    OutlinedButton(onClick = { showCustomerPicker = true }) {
                                        Text("Select Customer")
                                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
                                    }
                                    DropdownMenu(
                                        expanded = showCustomerPicker,
                                        onDismissRequest = { showCustomerPicker = false }
                                    ) {
                                        customers.forEach { c ->
                                            DropdownMenuItem(
                                                text = { Text("${c.name} (${c.phone})") },
                                                onClick = {
                                                    selectedCustomerId = c.id
                                                    customerName = c.name
                                                    customerContact = c.phone.ifBlank { c.whatsapp }
                                                    customerAddress = c.address
                                                    showCustomerPicker = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = customerName,
                            onValueChange = {
                                customerName = it
                                validationError = null
                            },
                            label = { Text("Customer Name *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("invoice_customer_name_input")
                        )
                        OutlinedTextField(
                            value = customerContact,
                            onValueChange = { customerContact = it },
                            label = { Text("Customer Contact Number") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = customerAddress,
                            onValueChange = { customerAddress = it },
                            label = { Text("Customer Address") },
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Project details are kept separate from customer contact details.
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("03  Project Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = projectName,
                            onValueChange = { projectName = it },
                            label = { Text("Project Name (e.g. Pantry & Ceiling Works)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = projectLocation,
                            onValueChange = { projectLocation = it },
                            label = { Text("Project Location") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = { Text("General Description / Scope") },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Items Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("04  Items & Services (${lineItems.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                if (lineItems.none { it.description.isBlank() }) lineItems.add(EditableLineItem())
                                scanTargetIndex = lineItems.indexOfFirst { it.description.isBlank() }.coerceAtLeast(0)
                                showInventoryScanner = true
                            }
                        ) { Text("Scan Stock") }
                        OutlinedButton(
                            onClick = { lineItems.add(EditableLineItem()) },
                            modifier = Modifier.testTag("add_invoice_item_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Item")
                        }
                    }
                }
            }

            itemsIndexed(lineItems) { index, item ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = item.description,
                            onValueChange = { lineItems[index] = item.copy(description = it) },
                            label = { Text("Item / Service *") },
                            singleLine = true,
                            modifier = Modifier.width(170.dp).testTag("invoice_item_desc_$index")
                        )
                        OutlinedTextField(
                            value = item.locationLabel,
                            onValueChange = { lineItems[index] = item.copy(locationLabel = it) },
                            label = { Text("Area / Location") },
                            singleLine = true,
                            modifier = Modifier.width(145.dp)
                        )
                        OutlinedTextField(
                            value = item.qtyText,
                            onValueChange = { lineItems[index] = item.copy(qtyText = it) },
                            label = { Text("Qty") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.width(76.dp).testTag("invoice_item_qty_$index")
                        )
                        OutlinedTextField(
                            value = item.unit,
                            onValueChange = { lineItems[index] = item.copy(unit = it) },
                            label = { Text("Unit") },
                            singleLine = true,
                            modifier = Modifier.width(90.dp).testTag("invoice_item_unit_$index")
                        )
                        OutlinedTextField(
                            value = item.unitPriceText,
                            onValueChange = { lineItems[index] = item.copy(unitPriceText = it) },
                            label = { Text("Price") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.width(112.dp).testTag("invoice_item_price_$index")
                        )
                        Column(modifier = Modifier.width(125.dp)) {
                            Text("Line Total", style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = Formatters.formatCurrency(item.lineTotal, currencyCode),
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        if (lineItems.size > 1) {
                            IconButton(onClick = { lineItems.removeAt(index) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove Item", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            // Payment details and calculated totals
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("05  Payments & Total", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = discountText,
                                onValueChange = { discountText = it },
                                label = { Text("Discount (LKR)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = advanceText,
                                onValueChange = { advanceText = it },
                                label = { Text("Advance Payment (LKR)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("invoice_advance_input")
                            )
                        }

                        HorizontalDivider()
                        SummaryRow("Subtotal", Formatters.formatCurrency(subtotal, currencyCode))
                        if (discountVal > 0.0) {
                            SummaryRow("Discount", "- ${Formatters.formatCurrency(discountVal, currencyCode)}")
                        }
                        SummaryRow("Net Total", Formatters.formatCurrency(netTotal, currencyCode), bold = true)
                        SummaryRow("Advance Payment", Formatters.formatCurrency(advanceVal, currencyCode))
                        if (previousPayments > 0.0) {
                            SummaryRow("Additional Payments", Formatters.formatCurrency(previousPayments, currencyCode))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Remaining Balance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                Formatters.formatCurrency(remainingBalance, currencyCode),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Payment Status", style = MaterialTheme.typography.bodyMedium)
                            PaymentStatusBadge(status = computedStatus)
                        }
                    }
                }
            }

            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("06  Notes & Signatures", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Notes") },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = customerSignature,
                                onValueChange = { customerSignature = it },
                                label = { Text("Customer Signature") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = businessSignature,
                                onValueChange = { businessSignature = it },
                                label = { Text("Business Signature") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            validationError?.let { err ->
                item {
                    Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }

            item {
                Button(
                    onClick = {
                        val validDiscount = Formatters.parseNonNegativeDouble(discountText)
                        val validAdvance = Formatters.parseNonNegativeDouble(advanceText)
                        val validItems = lineItems.filter { it.description.isNotBlank() }
                        val hasInvalidNumbers = lineItems.any {
                            Formatters.parseNonNegativeDouble(it.qtyText) == null ||
                                Formatters.parseNonNegativeDouble(it.unitPriceText) == null
                        }
                        when {
                            customerName.isBlank() -> validationError = "Customer Name is required."
                            validItems.isEmpty() -> validationError = "Add at least one item description."
                            hasInvalidNumbers -> validationError = "Quantities and unit prices cannot be negative or invalid."
                            validDiscount == null || validAdvance == null -> validationError = "Discount and advance cannot be negative."
                            else -> {
                                val entity = InvoiceEntity(
                                    id = editInvoiceId?.takeIf { it > 0L } ?: 0L,
                                    invoiceNumber = invoiceNumber.trim(),
                                    invoiceDateMillis = invoiceDateMillis,
                                    customerId = selectedCustomerId,
                                    customerName = customerName.trim(),
                                    customerContact = customerContact.trim(),
                                    customerAddress = customerAddress.trim(),
                                    projectName = projectName.trim(),
                                    projectLocation = projectLocation.trim(),
                                    description = description.trim(),
                                    discount = validDiscount,
                                    advancePayment = validAdvance,
                                    previousPayments = previousPayments,
                                    notes = notes.trim(),
                                    customerSignature = customerSignature.trim(),
                                    businessSignature = businessSignature.trim().ifBlank { businessName },
                                    sourceQuotationId = sourceQuotationId,
                                    createdAt = existingCreatedAt
                                )
                                val itemEntities = validItems.mapIndexed { idx, li ->
                                    InvoiceItemEntity(
                                        invoiceId = entity.id,
                                        locationLabel = li.locationLabel.trim(),
                                        description = li.description.trim(),
                                        quantity = li.qty,
                                        unit = li.unit.trim(),
                                        unitPrice = li.unitPrice,
                                        lineTotal = li.lineTotal,
                                        sortOrder = idx
                                    )
                                }
                                onSaveInvoice(entity, itemEntities) { savedId ->
                                    onNavigateToPreview(savedId)
                                }
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_invoice_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("07  Save & Preview Invoice")
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
    if (showInventoryScanner) {
        BarcodeScannerDialog(
            onBarcodeDetected = { code ->
                val stockItem = inventoryItems.firstOrNull {
                    it.barcode.equals(code, ignoreCase = true) || it.sku.equals(code, ignoreCase = true)
                }
                if (stockItem == null) {
                    validationError = "No matching stock item. Check the barcode or SKU and try again."
                } else {
                    val index = scanTargetIndex.coerceIn(0, lineItems.lastIndex)
                    lineItems[index] = lineItems[index].copy(
                        description = stockItem.name,
                        unit = stockItem.unit,
                        unitPriceText = stockItem.salePrice.toString()
                    )
                    validationError = null
                }
                showInventoryScanner = false
            },
            onDismiss = { showInventoryScanner = false }
        )
    }
}

@Composable
fun SummaryRow(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold
        )
    }
}
