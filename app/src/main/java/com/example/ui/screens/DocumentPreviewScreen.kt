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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.BusinessProfileEntity
import com.example.data.local.InvoiceWithDetails
import com.example.data.local.QuotationWithDetails
import com.example.documents.ShareHelper
import com.example.ui.components.AppDatePickerField
import com.example.ui.components.BusinessLogoAvatar
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.TealSecondary
import com.example.util.Formatters
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoicePreviewScreen(
    details: InvoiceWithDetails?,
    profile: BusinessProfileEntity,
    isGeneratingFile: Boolean,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onDuplicate: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onRecordPayment: (Long, Double, Long, String, String) -> Unit,
    onDeletePayment: (Long, Long) -> Unit,
    onGenerateJpg: (InvoiceWithDetails, (File) -> Unit) -> Unit,
    onGeneratePdf: (InvoiceWithDetails, (File) -> Unit) -> Unit,
    canUseWhatsAppShare: Boolean = true
) {
    val context = LocalContext.current
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showPaymentDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(details?.let { "Invoice #${it.invoice.invoiceNumber}" } ?: "Invoice") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (details != null) {
                        IconButton(onClick = { onEdit(details.invoice.id) }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Invoice")
                        }
                        IconButton(onClick = { onDuplicate(details.invoice.id) }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate Invoice")
                        }
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Invoice", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (details == null) {
            EmptyStateCard(
                icon = Icons.Default.Receipt,
                title = "Invoice Not Found",
                subtitle = "This invoice may have been deleted.",
                modifier = Modifier.padding(innerPadding).padding(16.dp)
            )
            return@Scaffold
        }

        val inv = details.invoice
        val cur = profile.currencyCode

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isGeneratingFile) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            }

            // Share Actions Card (WhatsApp JPG, PDF, Text)
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Share Document", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        if (canUseWhatsAppShare) {
                            Button(
                                onClick = {
                                    onGenerateJpg(details) { file ->
                                        ShareHelper.shareImageJpgToWhatsApp(
                                            context = context,
                                            imageFile = file,
                                            title = "Share Invoice #${inv.invoiceNumber} Image",
                                            caption = "${profile.businessName} - Invoice #${inv.invoiceNumber}"
                                        )
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = TealSecondary),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("share_invoice_jpg_btn")
                            ) {
                                Icon(Icons.Default.Image, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Share as JPG Image (WhatsApp)")
                            }
                        } else {
                            Text("WhatsApp JPG sharing is a Premium feature.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    onGeneratePdf(details) { file ->
                                        ShareHelper.sharePdf(
                                            context = context,
                                            pdfFile = file,
                                            title = "Share Invoice #${inv.invoiceNumber} PDF"
                                        )
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("share_invoice_pdf_btn")
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share PDF")
                            }
                            OutlinedButton(
                                onClick = {
                                    ShareHelper.shareText(
                                        context = context,
                                        text = ShareHelper.buildInvoiceTextSummary(details, profile),
                                        subject = "Invoice #${inv.invoiceNumber}"
                                    )
                                },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("share_invoice_text_btn")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share Text")
                            }
                        }
                    }
                }
            }

            // Document Header Preview
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            BusinessLogoAvatar(logoPath = profile.logoPath, size = 48.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(profile.businessName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Tel: ${profile.phone} • Reg: ${profile.registrationNumber}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            PaymentStatusBadge(status = inv.paymentStatus)
                        }
                        HorizontalDivider()
                        SummaryRow("Invoice No", inv.invoiceNumber, bold = true)
                        SummaryRow("Date", Formatters.formatDate(inv.invoiceDateMillis))
                        SummaryRow("Customer", inv.customerName)
                        if (inv.customerContact.isNotBlank()) SummaryRow("Contact", inv.customerContact)
                        if (inv.projectName.isNotBlank()) SummaryRow("Project", inv.projectName)
                        if (inv.projectLocation.isNotBlank()) SummaryRow("Location", inv.projectLocation)
                    }
                }
            }

            // Line Items Preview
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Items & Services", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        details.items.sortedBy { it.sortOrder }.forEach { item ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                if (item.locationLabel.isNotBlank()) {
                                    Text(
                                        item.locationLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TealSecondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(item.description, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        Formatters.formatCurrency(item.lineTotal, cur),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    "${Formatters.formatQuantity(item.quantity)}${item.unit.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()} x ${Formatters.formatCurrency(item.unitPrice, cur)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                HorizontalDivider(modifier = Modifier.padding(top = 6.dp))
                            }
                        }

                        SummaryRow("Subtotal", Formatters.formatCurrency(inv.subtotal, cur))
                        if (inv.discount > 0.0) SummaryRow("Discount", "- ${Formatters.formatCurrency(inv.discount, cur)}")
                        SummaryRow("Net Total", Formatters.formatCurrency(inv.netTotal, cur), bold = true)
                        SummaryRow("Advance Payment", Formatters.formatCurrency(inv.advancePayment, cur))
                        SummaryRow("Previous Payments", Formatters.formatCurrency(inv.previousPayments, cur))
                        SummaryRow("Remaining Balance", Formatters.formatCurrency(inv.remainingBalance, cur), bold = true)
                    }
                }
            }

            // Payment History & Record Payment
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Payment History (${details.payments.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Button(onClick = { showPaymentDialog = true }) {
                                Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Payment")
                            }
                        }
                        if (details.payments.isEmpty()) {
                            Text("No additional payments recorded yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            details.payments.forEach { p ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            Formatters.formatCurrency(p.amount, cur),
                                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            "${Formatters.formatDate(p.paymentDateMillis)} • ${p.paymentMethod}${if (p.notes.isNotBlank()) " • ${p.notes}" else ""}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onDeletePayment(inv.id, p.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete Payment", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm && details != null) {
        ConfirmDeleteDialog(
            title = "Delete Invoice?",
            message = "Delete Invoice #${details.invoice.invoiceNumber} and its linked payment records?",
            onConfirm = {
                showDeleteConfirm = false
                onDelete(details.invoice.id)
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    if (showPaymentDialog && details != null) {
        RecordInvoicePaymentDialog(
            remainingBalance = details.invoice.remainingBalance,
            onDismiss = { showPaymentDialog = false },
            onSave = { amount, dateMillis, method, notes ->
                onRecordPayment(details.invoice.id, amount, dateMillis, method, notes)
                showPaymentDialog = false
            }
        )
    }
}

@Composable
private fun RecordInvoicePaymentDialog(
    remainingBalance: Double,
    onDismiss: () -> Unit,
    onSave: (Double, Long, String, String) -> Unit
) {
    var amountText by remember {
        mutableStateOf(if (remainingBalance > 0.0) remainingBalance.toString() else "")
    }
    var dateMillis by remember { mutableStateOf(Formatters.todayEpochMillis()) }
    var method by remember { mutableStateOf("Cash") }
    var notes by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Invoice Payment", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        errorMsg = null
                    },
                    label = { Text("Payment Amount (LKR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                AppDatePickerField(
                    label = "Payment Date",
                    dateMillis = dateMillis,
                    onDateSelected = { dateMillis = it }
                )
                OutlinedTextField(
                    value = method,
                    onValueChange = { method = it },
                    label = { Text("Payment Method (Cash / Bank Transfer)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                errorMsg?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = Formatters.parsePositiveDouble(amountText)
                if (amt == null) {
                    errorMsg = "Enter a valid positive amount."
                } else {
                    onSave(amt, dateMillis, method, notes)
                }
            }) {
                Text("Save Payment")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuotationPreviewScreen(
    details: QuotationWithDetails?,
    profile: BusinessProfileEntity,
    isGeneratingFile: Boolean,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onDuplicate: (Long) -> Unit,
    onConvertToInvoice: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onGenerateJpg: (QuotationWithDetails, (File) -> Unit) -> Unit,
    onGeneratePdf: (QuotationWithDetails, (File) -> Unit) -> Unit,
    canUseWhatsAppShare: Boolean = true
) {
    val context = LocalContext.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(details?.let { "Quotation #${it.quotation.quotationNumber}" } ?: "Quotation") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (details != null) {
                        IconButton(onClick = { onEdit(details.quotation.id) }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Quotation")
                        }
                        IconButton(onClick = { onDuplicate(details.quotation.id) }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate Quotation")
                        }
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Quotation", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (details == null) {
            EmptyStateCard(
                icon = Icons.Default.Receipt,
                title = "Quotation Not Found",
                subtitle = "This quotation may have been deleted.",
                modifier = Modifier.padding(innerPadding).padding(16.dp)
            )
            return@Scaffold
        }

        val q = details.quotation
        val cur = profile.currencyCode

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isGeneratingFile) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            }

            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Share & Convert", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        if (canUseWhatsAppShare) {
                            Button(
                                onClick = {
                                    onGenerateJpg(details) { file ->
                                        ShareHelper.shareImageJpgToWhatsApp(
                                            context = context,
                                            imageFile = file,
                                            title = "Share Quotation #${q.quotationNumber} Image",
                                            caption = "${profile.businessName} - Quotation #${q.quotationNumber}"
                                        )
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = TealSecondary),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("share_quote_jpg_btn")
                            ) {
                                Icon(Icons.Default.Image, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Share as JPG Image (WhatsApp)")
                            }
                        } else {
                            Text("WhatsApp JPG sharing is a Premium feature.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    onGeneratePdf(details) { file ->
                                        ShareHelper.sharePdf(context, file, "Share Quotation #${q.quotationNumber} PDF")
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share PDF")
                            }
                            OutlinedButton(
                                onClick = {
                                    ShareHelper.shareText(
                                        context,
                                        ShareHelper.buildQuotationTextSummary(details, profile),
                                        "Quotation #${q.quotationNumber}"
                                    )
                                },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share Text")
                            }
                        }
                        OutlinedButton(
                            onClick = { onConvertToInvoice(q.id) },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("convert_quote_to_invoice_btn")
                        ) {
                            Icon(Icons.Default.Receipt, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Convert Quotation to Invoice")
                        }
                    }
                }
            }

            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            BusinessLogoAvatar(logoPath = profile.logoPath, size = 48.dp)
                            Column {
                                Text(profile.businessName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Tel: ${profile.phone} • Reg: ${profile.registrationNumber}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        HorizontalDivider()
                        SummaryRow("Quotation No", q.quotationNumber, bold = true)
                        SummaryRow("Date", Formatters.formatDate(q.quotationDateMillis))
                        SummaryRow("Customer", q.customerName)
                        if (q.customerContact.isNotBlank()) SummaryRow("Contact", q.customerContact)
                        if (q.projectName.isNotBlank()) SummaryRow("Project", q.projectName)
                        if (q.projectLocation.isNotBlank()) SummaryRow("Location", q.projectLocation)
                        SummaryRow("Validity", q.validityPeriod)
                    }
                }
            }

            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Quoted Items", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        details.items.sortedBy { it.sortOrder }.forEach { item ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                if (item.locationLabel.isNotBlank()) {
                                    Text(item.locationLabel, style = MaterialTheme.typography.labelSmall, color = TealSecondary, fontWeight = FontWeight.Bold)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(item.description, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        Formatters.formatCurrency(item.lineTotal, cur),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    "${Formatters.formatQuantity(item.quantity)}${item.unit.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()} x ${Formatters.formatCurrency(item.unitPrice, cur)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                HorizontalDivider(modifier = Modifier.padding(top = 6.dp))
                            }
                        }

                        SummaryRow("Subtotal", Formatters.formatCurrency(q.subtotal, cur))
                        if (q.discount > 0.0) SummaryRow("Discount", "- ${Formatters.formatCurrency(q.discount, cur)}")
                        SummaryRow("Grand Total", Formatters.formatCurrency(q.grandTotal, cur), bold = true)
                    }
                }
            }

            if (q.termsAndConditions.isNotBlank() || q.notes.isNotBlank()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (q.termsAndConditions.isNotBlank()) {
                                Text("Terms & Conditions", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text(q.termsAndConditions, style = MaterialTheme.typography.bodySmall)
                            }
                            if (q.notes.isNotBlank()) {
                                Text("Notes", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text(q.notes, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm && details != null) {
        ConfirmDeleteDialog(
            title = "Delete Quotation?",
            message = "Delete Quotation #${details.quotation.quotationNumber} permanently?",
            onConfirm = {
                showDeleteConfirm = false
                onDelete(details.quotation.id)
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}
