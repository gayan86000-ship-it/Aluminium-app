package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CustomerEntity
import com.example.data.local.InvoiceWithDetails
import com.example.data.local.QuotationWithDetails
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.components.SectionHeader
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.TealSecondary
import com.example.ui.theme.WarningAmber
import com.example.util.Formatters

data class CustomerLedgerPaymentRow(
    val id: String,
    val invoiceNumber: String,
    val paymentDateMillis: Long,
    val amount: Double,
    val paymentMethod: String,
    val notes: String
)

@Composable
fun CustomersScreen(
    customers: List<CustomerEntity>,
    openAddImmediately: Boolean = false,
    onConsumeOpenAdd: () -> Unit = {},
    onSaveCustomer: (CustomerEntity) -> Unit,
    onDeleteCustomer: (Long) -> Unit,
    onOpenCustomerDetail: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var showFormDialog by remember(openAddImmediately) {
        if (openAddImmediately) {
            onConsumeOpenAdd()
            mutableStateOf(true)
        } else {
            mutableStateOf(false)
        }
    }
    var deleteCandidate by remember { mutableStateOf<CustomerEntity?>(null) }

    val filtered = remember(customers, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) customers
        else customers.filter {
            it.name.lowercase().contains(q) ||
                it.phone.lowercase().contains(q) ||
                it.whatsapp.lowercase().contains(q) ||
                it.address.lowercase().contains(q)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingCustomer = null
                    showFormDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("add_customer_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Customer")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Customers",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${customers.size} saved client profiles",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                placeholder = { Text("Search by name, phone, or address") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_search_input")
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (filtered.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Default.People,
                    title = if (customers.isEmpty()) "No Customers Yet" else "No Matching Customers",
                    subtitle = if (customers.isEmpty()) {
                        "Add customers to quickly link invoices, quotations, and view project history."
                    } else {
                        "Try searching with a different name or phone number."
                    },
                    actionLabel = if (customers.isEmpty()) "Add Customer" else null,
                    onAction = if (customers.isEmpty()) {
                        {
                            editingCustomer = null
                            showFormDialog = true
                        }
                    } else null
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { customer ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenCustomerDetail(customer.id) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = customer.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (customer.phone.isNotBlank() || customer.whatsapp.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = buildString {
                                                if (customer.phone.isNotBlank()) append("Tel: ${customer.phone}")
                                                if (customer.whatsapp.isNotBlank()) {
                                                    if (isNotEmpty()) append("  •  ")
                                                    append("WA: ${customer.whatsapp}")
                                                }
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    if (customer.address.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = customer.address,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        editingCustomer = customer
                                        showFormDialog = true
                                    }
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit Customer")
                                }
                                IconButton(onClick = { deleteCandidate = customer }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Delete Customer",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFormDialog) {
        CustomerFormDialog(
            initial = editingCustomer,
            onDismiss = { showFormDialog = false },
            onSave = { saved ->
                onSaveCustomer(saved)
                showFormDialog = false
            }
        )
    }

    deleteCandidate?.let { candidate ->
        ConfirmDeleteDialog(
            title = "Delete Customer?",
            message = "Remove ${candidate.name} from your customer directory? Existing invoices and quotations will preserve their saved customer details.",
            onConfirm = {
                onDeleteCustomer(candidate.id)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null }
        )
    }
}

@Composable
fun CustomerFormDialog(
    initial: CustomerEntity?,
    onDismiss: () -> Unit,
    onSave: (CustomerEntity) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var phone by remember(initial) { mutableStateOf(initial?.phone ?: "") }
    var whatsapp by remember(initial) { mutableStateOf(initial?.whatsapp ?: "") }
    var address by remember(initial) { mutableStateOf(initial?.address ?: "") }
    var notes by remember(initial) { mutableStateOf(initial?.notes ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial == null) "Add Customer" else "Edit Customer",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMsg = null
                    },
                    label = { Text("Customer Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("customer_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = whatsapp,
                    onValueChange = { whatsapp = it },
                    label = { Text("WhatsApp Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Address") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                errorMsg?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) {
                        errorMsg = "Customer name is required."
                    } else {
                        onSave(
                            (initial ?: CustomerEntity(name = name.trim())).copy(
                                name = name.trim(),
                                phone = phone.trim(),
                                whatsapp = whatsapp.trim(),
                                address = address.trim(),
                                notes = notes.trim()
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_customer_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerDetailScreen(
    customer: CustomerEntity?,
    invoices: List<InvoiceWithDetails>,
    quotations: List<QuotationWithDetails>,
    currencyCode: String,
    onBack: () -> Unit,
    onSaveCustomer: (CustomerEntity) -> Unit,
    onDeleteCustomer: (Long) -> Unit,
    onCreateInvoiceForCustomer: (Long) -> Unit,
    onCreateQuotationForCustomer: (Long) -> Unit,
    onOpenInvoice: (Long) -> Unit,
    onOpenQuotation: (Long) -> Unit
) {
    var showEdit by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }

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
                title = { Text(customer?.name ?: "Customer Details", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (customer != null) {
                        IconButton(onClick = { showEdit = true }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Customer")
                        }
                        IconButton(onClick = { showDelete = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Customer", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (customer == null) {
            EmptyStateCard(
                icon = Icons.Default.People,
                title = "Customer Not Found",
                subtitle = "This customer may have been removed.",
                modifier = Modifier.padding(innerPadding).padding(16.dp)
            )
        } else {
            val totalBilled = invoices.sumOf { it.invoice.netTotal }
            val outstanding = invoices.sumOf { it.invoice.remainingBalance }
            val totalReceived = invoices.sumOf { details ->
                details.invoice.advancePayment + details.payments.sumOf { it.amount }
            }
            val paymentHistory = buildList {
                invoices.forEach { details ->
                    val invoice = details.invoice
                    if (invoice.advancePayment > 0.0) {
                        add(CustomerLedgerPaymentRow("advance_${invoice.id}", invoice.invoiceNumber, invoice.invoiceDateMillis, invoice.advancePayment, "Advance", "Invoice advance"))
                    }
                    details.payments.forEach { payment ->
                        add(CustomerLedgerPaymentRow("payment_${payment.id}", invoice.invoiceNumber, payment.paymentDateMillis, payment.amount, payment.paymentMethod, payment.notes))
                    }
                }
            }.sortedByDescending { it.paymentDateMillis }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(customer.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            if (customer.phone.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Phone, contentDescription = "Phone", modifier = Modifier.size(16.dp), tint = TealSecondary)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Phone: ${customer.phone}  |  WhatsApp: ${customer.whatsapp.ifBlank { "-" }}", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            if (customer.address.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.LocationOn, contentDescription = "Address", modifier = Modifier.size(16.dp), tint = TealSecondary)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(customer.address, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            if (customer.notes.isNotBlank()) {
                                Text("Notes: ${customer.notes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Invoiced", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        Formatters.formatCurrency(totalBilled, currencyCode),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Received", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        Formatters.formatCurrency(totalReceived, currencyCode),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                                        fontWeight = FontWeight.Bold,
                                        color = TealSecondary
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                    Text("Outstanding", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        Formatters.formatCurrency(outstanding, currencyCode),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                                        fontWeight = FontWeight.Bold,
                                        color = if (outstanding > 0.0) WarningAmber else TealSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onCreateInvoiceForCustomer(customer.id) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("New Invoice")
                        }
                        OutlinedButton(
                            onClick = { onCreateQuotationForCustomer(customer.id) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.RequestQuote, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("New Quote")
                        }
                    }
                }

                item { SectionHeader(title = "Invoice History (${invoices.size})") }
                if (invoices.isEmpty()) {
                    item {
                        Text("No invoices recorded for this customer yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    items(invoices, key = { "inv_${it.invoice.id}" }) { invDetails ->
                        val inv = invDetails.invoice
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { onOpenInvoice(inv.id) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Invoice #${inv.invoiceNumber}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${Formatters.formatDate(inv.invoiceDateMillis)} • ${inv.projectName.ifBlank { "General Work" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        Formatters.formatCurrency(inv.netTotal, currencyCode),
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    PaymentStatusBadge(status = inv.paymentStatus)
                                }
                            }
                        }
                    }
                }

                item { SectionHeader(title = "Payment History (${paymentHistory.size})") }
                if (paymentHistory.isEmpty()) {
                    item {
                        Text("No payments recorded for this customer yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    items(paymentHistory, key = { it.id }) { payment ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Invoice #${payment.invoiceNumber}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${Formatters.formatDate(payment.paymentDateMillis)} • ${payment.paymentMethod}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (payment.notes.isNotBlank()) {
                                        Text(payment.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Text(
                                    Formatters.formatCurrency(payment.amount, currencyCode),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                    fontWeight = FontWeight.Bold,
                                    color = TealSecondary
                                )
                            }
                        }
                    }
                }

                item { SectionHeader(title = "Quotation History (${quotations.size})") }
                if (quotations.isEmpty()) {
                    item {
                        Text("No quotations recorded for this customer yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    items(quotations, key = { "quo_${it.quotation.id}" }) { qDetails ->
                        val q = qDetails.quotation
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { onOpenQuotation(q.id) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Quotation #${q.quotationNumber}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${Formatters.formatDate(q.quotationDateMillis)} • ${q.projectName.ifBlank { "Estimate" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    Formatters.formatCurrency(q.grandTotal, currencyCode),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEdit && customer != null) {
        CustomerFormDialog(
            initial = customer,
            onDismiss = { showEdit = false },
            onSave = {
                onSaveCustomer(it)
                showEdit = false
            }
        )
    }

    if (showDelete && customer != null) {
        ConfirmDeleteDialog(
            title = "Delete Customer?",
            message = "Delete ${customer.name} permanently?",
            onConfirm = {
                showDelete = false
                onDeleteCustomer(customer.id)
            },
            onDismiss = { showDelete = false }
        )
    }
}
