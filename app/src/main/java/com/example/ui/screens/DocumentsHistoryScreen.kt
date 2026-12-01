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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.InvoiceWithDetails
import com.example.data.local.QuotationWithDetails
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.TealSecondary
import com.example.ui.viewmodel.DocumentFilterType
import com.example.ui.viewmodel.DocumentHistoryFilter
import com.example.util.Formatters

private sealed class HistoryEntry {
    abstract val sortDate: Long
    data class Inv(val data: InvoiceWithDetails) : HistoryEntry() {
        override val sortDate: Long get() = data.invoice.invoiceDateMillis
    }
    data class Quo(val data: QuotationWithDetails) : HistoryEntry() {
        override val sortDate: Long get() = data.quotation.quotationDateMillis
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentsHistoryScreen(
    invoices: List<InvoiceWithDetails>,
    quotations: List<QuotationWithDetails>,
    filter: DocumentHistoryFilter,
    currencyCode: String,
    onQueryChange: (String) -> Unit,
    onTypeChange: (DocumentFilterType) -> Unit,
    onDateRangeChange: (Long?, Long?) -> Unit,
    onClearDateRange: () -> Unit,
    onCreateInvoice: () -> Unit,
    onCreateQuotation: () -> Unit,
    onPreviewInvoice: (Long) -> Unit,
    onEditInvoice: (Long) -> Unit,
    onDuplicateInvoice: (Long) -> Unit,
    onPreviewQuotation: (Long) -> Unit,
    onEditQuotation: (Long) -> Unit,
    onDuplicateQuotation: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDateRangeDialog by remember { mutableStateOf(false) }

    val combined = remember(invoices, quotations) {
        (invoices.map { HistoryEntry.Inv(it) } + quotations.map { HistoryEntry.Quo(it) })
            .sortedByDescending { it.sortDate }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Documents & History",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${invoices.size} invoices • ${quotations.size} quotations",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onCreateInvoice,
                modifier = Modifier.weight(1f).testTag("docs_new_invoice_btn")
            ) {
                Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("New Invoice")
            }
            OutlinedButton(
                onClick = onCreateQuotation,
                modifier = Modifier.weight(1f).testTag("docs_new_quotation_btn")
            ) {
                Icon(Icons.Default.RequestQuote, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("New Quote")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = filter.query,
            onValueChange = onQueryChange,
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
            placeholder = { Text("Search by number, customer, or project") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("documents_search_input")
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = filter.type == DocumentFilterType.ALL,
                onClick = { onTypeChange(DocumentFilterType.ALL) },
                label = { Text("All") }
            )
            FilterChip(
                selected = filter.type == DocumentFilterType.INVOICES,
                onClick = { onTypeChange(DocumentFilterType.INVOICES) },
                label = { Text("Invoices") }
            )
            FilterChip(
                selected = filter.type == DocumentFilterType.QUOTATIONS,
                onClick = { onTypeChange(DocumentFilterType.QUOTATIONS) },
                label = { Text("Quotes") }
            )
            Spacer(modifier = Modifier.weight(1f))
            if (filter.startDateMillis != null || filter.endDateMillis != null) {
                IconButton(onClick = onClearDateRange) {
                    Icon(Icons.Default.Close, contentDescription = "Clear Date Filter")
                }
            }
            IconButton(onClick = { showDateRangeDialog = true }) {
                Icon(
                    Icons.Default.DateRange,
                    contentDescription = "Filter by Date Range",
                    tint = if (filter.startDateMillis != null) TealSecondary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (filter.startDateMillis != null && filter.endDateMillis != null) {
            Text(
                text = "Filtered: ${Formatters.formatDate(filter.startDateMillis)} - ${Formatters.formatDate(filter.endDateMillis)}",
                style = MaterialTheme.typography.labelSmall,
                color = TealSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
        }

        if (combined.isEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            EmptyStateCard(
                icon = Icons.Default.Description,
                title = "No Documents Found",
                subtitle = "Create a new invoice or quotation, or adjust your search and date filters.",
                actionLabel = "Create Invoice",
                onAction = onCreateInvoice
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(
                    items = combined,
                    key = { entry ->
                        when (entry) {
                            is HistoryEntry.Inv -> "inv_${entry.data.invoice.id}"
                            is HistoryEntry.Quo -> "quo_${entry.data.quotation.id}"
                        }
                    }
                ) { entry ->
                    when (entry) {
                        is HistoryEntry.Inv -> {
                            val inv = entry.data.invoice
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onPreviewInvoice(inv.id) },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(color = NavyPrimary, shape = RoundedCornerShape(6.dp)) {
                                                Text(
                                                    "INVOICE",
                                                    color = Color.White,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                            Text(
                                                "#${inv.invoiceNumber.ifBlank { "-" }}",
                                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        PaymentStatusBadge(status = inv.paymentStatus)
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(inv.customerName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${Formatters.formatDate(inv.invoiceDateMillis)} • ${inv.projectName.ifBlank { inv.projectLocation.ifBlank { "Aluminium / Interior Job" } }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                "Total: ${Formatters.formatCurrency(inv.netTotal, currencyCode)}",
                                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                "Balance: ${Formatters.formatCurrency(inv.remainingBalance, currencyCode)}",
                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                        Row {
                                            IconButton(onClick = { onEditInvoice(inv.id) }) {
                                                Icon(Icons.Default.Edit, contentDescription = "Edit Invoice")
                                            }
                                            IconButton(onClick = { onDuplicateInvoice(inv.id) }) {
                                                Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate Invoice")
                                            }
                                            IconButton(onClick = { onPreviewInvoice(inv.id) }) {
                                                Icon(Icons.Default.Share, contentDescription = "Preview and Share Invoice")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        is HistoryEntry.Quo -> {
                            val q = entry.data.quotation
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onPreviewQuotation(q.id) },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(color = TealSecondary, shape = RoundedCornerShape(6.dp)) {
                                                Text(
                                                    "QUOTATION",
                                                    color = Color.White,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                            Text(
                                                "#${q.quotationNumber.ifBlank { "-" }}",
                                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        if (q.convertedInvoiceId != null) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                                shape = RoundedCornerShape(50)
                                            ) {
                                                Text(
                                                    "Converted",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(q.customerName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${Formatters.formatDate(q.quotationDateMillis)} • Valid: ${q.validityPeriod}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "Total: ${Formatters.formatCurrency(q.grandTotal, currencyCode)}",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                                            fontWeight = FontWeight.Bold
                                        )
                                        Row {
                                            IconButton(onClick = { onEditQuotation(q.id) }) {
                                                Icon(Icons.Default.Edit, contentDescription = "Edit Quotation")
                                            }
                                            IconButton(onClick = { onDuplicateQuotation(q.id) }) {
                                                Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate Quotation")
                                            }
                                            IconButton(onClick = { onPreviewQuotation(q.id) }) {
                                                Icon(Icons.Default.Share, contentDescription = "Preview and Share Quotation")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDateRangeDialog) {
        val initStart = filter.startDateMillis?.let {
            Formatters.epochMillisToLocalDate(it).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val initEnd = filter.endDateMillis?.let {
            Formatters.epochMillisToLocalDate(it).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val state = rememberDateRangePickerState(
            initialSelectedStartDateMillis = initStart,
            initialSelectedEndDateMillis = initEnd
        )
        DatePickerDialog(
            onDismissRequest = { showDateRangeDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    val s = state.selectedStartDateMillis?.let {
                        val d = java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneOffset.UTC).toLocalDate()
                        Formatters.localDateToEpochMillis(d)
                    }
                    val e = state.selectedEndDateMillis?.let {
                        val d = java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneOffset.UTC).toLocalDate()
                        Formatters.localDateToEpochMillis(d)
                    }
                    onDateRangeChange(s, e)
                    showDateRangeDialog = false
                }) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangeDialog = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DateRangePicker(state = state, modifier = Modifier.height(420.dp))
        }
    }
}
