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
import com.example.data.local.QuotationEntity
import com.example.data.local.QuotationItemEntity
import com.example.data.local.QuotationWithDetails
import com.example.ui.components.AppDatePickerField
import com.example.ui.theme.JetBrainsMono
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuotationEditorScreen(
    editQuoteId: Long? = null,
    duplicateFromId: Long? = null,
    preselectedCustomerId: Long? = null,
    customers: List<CustomerEntity>,
    inventoryItems: List<InventoryItemEntity> = emptyList(),
    currencyCode: String,
    businessName: String,
    loadQuotation: suspend (Long) -> QuotationWithDetails?,
    onSaveQuotation: (QuotationEntity, List<QuotationItemEntity>, onSaved: (Long) -> Unit) -> Unit,
    onNavigateToPreview: (Long) -> Unit,
    onBack: () -> Unit
) {
    var isLoaded by remember { mutableStateOf(false) }
    var existingCreatedAt by remember { mutableStateOf(System.currentTimeMillis()) }
    var convertedInvoiceId by remember { mutableStateOf<Long?>(null) }
    var quotationNumber by remember { mutableStateOf("") }
    var quotationDateMillis by remember { mutableStateOf(Formatters.todayEpochMillis()) }
    var selectedCustomerId by remember { mutableStateOf<Long?>(preselectedCustomerId) }
    var customerName by remember { mutableStateOf("") }
    var customerContact by remember { mutableStateOf("") }
    var customerAddress by remember { mutableStateOf("") }
    var projectName by remember { mutableStateOf("") }
    var projectLocation by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var discountText by remember { mutableStateOf("0") }
    var validityPeriod by remember { mutableStateOf("14 Days") }
    var termsAndConditions by remember {
        mutableStateOf("50% advance payment upon confirmation. Balance upon completion.")
    }
    var notes by remember { mutableStateOf("") }
    var signature by remember { mutableStateOf(businessName) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showCustomerPicker by remember { mutableStateOf(false) }
    var showInventoryScanner by remember { mutableStateOf(false) }
    var scanTargetIndex by remember { mutableStateOf(0) }

    val lineItems = remember { mutableStateListOf(EditableLineItem()) }

    LaunchedEffect(editQuoteId, duplicateFromId, preselectedCustomerId) {
        if (isLoaded) return@LaunchedEffect
        when {
            editQuoteId != null && editQuoteId > 0L -> {
                loadQuotation(editQuoteId)?.let { data ->
                    val q = data.quotation
                    existingCreatedAt = q.createdAt
                    convertedInvoiceId = q.convertedInvoiceId
                    quotationNumber = q.quotationNumber
                    quotationDateMillis = q.quotationDateMillis
                    selectedCustomerId = q.customerId
                    customerName = q.customerName
                    customerContact = q.customerContact
                    customerAddress = q.customerAddress
                    projectName = q.projectName
                    projectLocation = q.projectLocation
                    description = q.description
                    discountText = if (q.discount == 0.0) "0" else q.discount.toString()
                    validityPeriod = q.validityPeriod
                    termsAndConditions = q.termsAndConditions
                    notes = q.notes
                    signature = q.signature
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
                loadQuotation(duplicateFromId)?.let { data ->
                    val q = data.quotation
                    // Keep the original number on edit; new and duplicated quotations receive a number when saved.
                    quotationNumber = ""
                    quotationDateMillis = Formatters.todayEpochMillis()
                    selectedCustomerId = q.customerId
                    customerName = q.customerName
                    customerContact = q.customerContact
                    customerAddress = q.customerAddress
                    projectName = q.projectName
                    projectLocation = q.projectLocation
                    description = q.description
                    discountText = if (q.discount == 0.0) "0" else q.discount.toString()
                    validityPeriod = q.validityPeriod
                    termsAndConditions = q.termsAndConditions
                    notes = q.notes
                    signature = q.signature.ifBlank { businessName }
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
    val grandTotal = maxOf(0.0, Formatters.roundCurrency(subtotal - discountVal))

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
                            editQuoteId != null && editQuoteId > 0L -> "Edit Quotation"
                            duplicateFromId != null -> "Duplicate Quotation"
                            else -> "New Quotation"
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
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Quotation Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = quotationNumber.ifBlank { "Generated automatically when saved" },
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Quotation Number (Automatic)") },
                            placeholder = { Text("QTN-2026-0001") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("quotation_number_input")
                        )
                        AppDatePickerField(
                            label = "Quotation Date",
                            dateMillis = quotationDateMillis,
                            onDateSelected = { quotationDateMillis = it }
                        )
                        OutlinedTextField(
                            value = validityPeriod,
                            onValueChange = { validityPeriod = it },
                            label = { Text("Validity Period") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Customer & Project", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                            modifier = Modifier.fillMaxWidth().testTag("quotation_customer_name_input")
                        )
                        OutlinedTextField(
                            value = customerContact,
                            onValueChange = { customerContact = it },
                            label = { Text("Contact Number") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = customerAddress,
                            onValueChange = { customerAddress = it },
                            label = { Text("Address") },
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = projectName,
                            onValueChange = { projectName = it },
                            label = { Text("Project Details") },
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
                            label = { Text("Overview / Scope") },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Quoted Items (${lineItems.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                if (lineItems.none { it.description.isBlank() }) lineItems.add(EditableLineItem())
                                scanTargetIndex = lineItems.indexOfFirst { it.description.isBlank() }.coerceAtLeast(0)
                                showInventoryScanner = true
                            }
                        ) { Text("Scan Stock") }
                        OutlinedButton(onClick = { lineItems.add(EditableLineItem()) }) {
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
                            label = { Text("Item Description *") },
                            singleLine = true,
                            modifier = Modifier.width(170.dp).testTag("quotation_item_desc_$index")
                        )
                        OutlinedTextField(
                            value = item.locationLabel,
                            onValueChange = { lineItems[index] = item.copy(locationLabel = it) },
                            label = { Text("Area") },
                            singleLine = true,
                            modifier = Modifier.width(125.dp)
                        )
                        OutlinedTextField(
                            value = item.qtyText,
                            onValueChange = { lineItems[index] = item.copy(qtyText = it) },
                            label = { Text("Qty") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.width(76.dp).testTag("quotation_item_qty_$index")
                        )
                        OutlinedTextField(
                            value = item.unit,
                            onValueChange = { lineItems[index] = item.copy(unit = it) },
                            label = { Text("Unit") },
                            singleLine = true,
                            modifier = Modifier.width(90.dp).testTag("quotation_item_unit_$index")
                        )
                        OutlinedTextField(
                            value = item.unitPriceText,
                            onValueChange = { lineItems[index] = item.copy(unitPriceText = it) },
                            label = { Text("Price") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.width(112.dp).testTag("quotation_item_price_$index")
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

            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Quotation Summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = discountText,
                            onValueChange = { discountText = it },
                            label = { Text("Discount (LKR)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        HorizontalDivider()
                        SummaryRow("Subtotal", Formatters.formatCurrency(subtotal, currencyCode))
                        if (discountVal > 0.0) {
                            SummaryRow("Discount", "- ${Formatters.formatCurrency(discountVal, currencyCode)}")
                        }
                        SummaryRow("Grand Total", Formatters.formatCurrency(grandTotal, currencyCode), bold = true)
                    }
                }
            }

            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = termsAndConditions,
                            onValueChange = { termsAndConditions = it },
                            label = { Text("Terms & Conditions") },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Notes") },
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = signature,
                            onValueChange = { signature = it },
                            label = { Text("Prepared By / Signature") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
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
                        val validItems = lineItems.filter { it.description.isNotBlank() }
                        val hasInvalidNumbers = lineItems.any {
                            Formatters.parseNonNegativeDouble(it.qtyText) == null ||
                                Formatters.parseNonNegativeDouble(it.unitPriceText) == null
                        }
                        when {
                            customerName.isBlank() -> validationError = "Customer Name is required."
                            validItems.isEmpty() -> validationError = "Add at least one item description."
                            hasInvalidNumbers -> validationError = "Quantities and unit prices cannot be negative or invalid."
                            validDiscount == null -> validationError = "Discount cannot be negative."
                            else -> {
                                val entity = QuotationEntity(
                                    id = editQuoteId?.takeIf { it > 0L } ?: 0L,
                                    quotationNumber = quotationNumber.trim(),
                                    quotationDateMillis = quotationDateMillis,
                                    customerId = selectedCustomerId,
                                    customerName = customerName.trim(),
                                    customerContact = customerContact.trim(),
                                    customerAddress = customerAddress.trim(),
                                    projectName = projectName.trim(),
                                    projectLocation = projectLocation.trim(),
                                    description = description.trim(),
                                    discount = validDiscount,
                                    validityPeriod = validityPeriod.trim().ifBlank { "14 Days" },
                                    termsAndConditions = termsAndConditions.trim(),
                                    notes = notes.trim(),
                                    signature = signature.trim().ifBlank { businessName },
                                    convertedInvoiceId = convertedInvoiceId,
                                    createdAt = existingCreatedAt
                                )
                                val itemEntities = validItems.mapIndexed { idx, li ->
                                    QuotationItemEntity(
                                        quotationId = entity.id,
                                        locationLabel = li.locationLabel.trim(),
                                        description = li.description.trim(),
                                        quantity = li.qty,
                                        unit = li.unit.trim(),
                                        unitPrice = li.unitPrice,
                                        lineTotal = li.lineTotal,
                                        sortOrder = idx
                                    )
                                }
                                onSaveQuotation(entity, itemEntities) { savedId ->
                                    onNavigateToPreview(savedId)
                                }
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_quotation_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save & Preview Quotation")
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
