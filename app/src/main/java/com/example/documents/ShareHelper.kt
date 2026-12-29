package com.example.documents

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.local.BusinessProfileEntity
import com.example.data.local.InvoiceWithDetails
import com.example.data.local.PaymentStatus
import com.example.data.local.QuotationWithDetails
import com.example.util.Formatters
import java.io.File

object ShareHelper {

    fun uriForFile(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun shareImageJpg(context: Context, imageFile: File, title: String, caption: String = "") {
        val uri = uriForFile(context, imageFile)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            if (caption.isNotBlank()) putExtra(Intent.EXTRA_TEXT, caption)
            putExtra(Intent.EXTRA_SUBJECT, title)
            clipData = ClipData.newRawUri(title, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun shareImageJpgToWhatsApp(context: Context, imageFile: File, title: String, caption: String = "") {
        val uri = uriForFile(context, imageFile)
        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            if (caption.isNotBlank()) putExtra(Intent.EXTRA_TEXT, caption)
            putExtra(Intent.EXTRA_SUBJECT, title)
            clipData = ClipData.newRawUri(title, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val whatsappIntent = baseIntent.clone() as Intent
        whatsappIntent.setPackage("com.whatsapp")
        val businessIntent = baseIntent.clone() as Intent
        businessIntent.setPackage("com.whatsapp.w4b")
        when {
            whatsappIntent.resolveActivity(context.packageManager) != null -> context.startActivity(whatsappIntent)
            businessIntent.resolveActivity(context.packageManager) != null -> context.startActivity(businessIntent)
            else -> shareImageJpg(context, imageFile, title, caption)
        }
    }

    fun sharePdf(context: Context, pdfFile: File, title: String) {
        val uri = uriForFile(context, pdfFile)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            clipData = ClipData.newRawUri(title, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun shareCsv(context: Context, csvFile: File, title: String) {
        val uri = uriForFile(context, csvFile)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            clipData = ClipData.newRawUri(title, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun shareText(context: Context, text: String, subject: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(sendIntent, subject).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun shareBackupJson(context: Context, backupFile: File, businessName: String) {
        val uri = uriForFile(context, backupFile)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "$businessName Database Backup")
            putExtra(Intent.EXTRA_TEXT, "Attached is the verified backup file for $businessName.")
            clipData = ClipData.newRawUri("Database Backup", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, "Share Backup (Gmail / Drive)").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun buildInvoiceTextSummary(
        details: InvoiceWithDetails,
        profile: BusinessProfileEntity
    ): String {
        val inv = details.invoice
        val cur = profile.currencyCode
        return buildString {
            appendLine("*${profile.businessName}*")
            appendLine("Tel / WhatsApp: ${profile.phone} | Reg: ${profile.registrationNumber}")
            appendLine("------------------------------")
            appendLine("INVOICE #${inv.invoiceNumber}")
            appendLine("Date: ${Formatters.formatDate(inv.invoiceDateMillis)}")
            appendLine("Customer: ${inv.customerName}")
            if (inv.projectName.isNotBlank()) appendLine("Project: ${inv.projectName}")
            if (inv.projectLocation.isNotBlank()) appendLine("Location: ${inv.projectLocation}")
            appendLine("Status: ${PaymentStatus.label(inv.paymentStatus)}")
            appendLine("------------------------------")
            details.items.sortedBy { it.sortOrder }.forEach { item ->
                val loc = if (item.locationLabel.isNotBlank()) "[${item.locationLabel}] " else ""
                appendLine("• $loc${item.description}: ${Formatters.formatQuantity(item.quantity)} x ${Formatters.formatCurrency(item.unitPrice, cur)} = ${Formatters.formatCurrency(item.lineTotal, cur)}")
            }
            appendLine("------------------------------")
            appendLine("Subtotal: ${Formatters.formatCurrency(inv.subtotal, cur)}")
            if (inv.discount > 0.0) appendLine("Discount: ${Formatters.formatCurrency(inv.discount, cur)}")
            appendLine("Net Total: ${Formatters.formatCurrency(inv.netTotal, cur)}")
            appendLine("Advance Paid: ${Formatters.formatCurrency(inv.advancePayment, cur)}")
            if (inv.previousPayments > 0.0) appendLine("Previous Payments: ${Formatters.formatCurrency(inv.previousPayments, cur)}")
            appendLine("*Remaining Balance: ${Formatters.formatCurrency(inv.remainingBalance, cur)}*")
        }.trim()
    }

    fun buildQuotationTextSummary(
        details: QuotationWithDetails,
        profile: BusinessProfileEntity
    ): String {
        val q = details.quotation
        val cur = profile.currencyCode
        return buildString {
            appendLine("*${profile.businessName}*")
            appendLine("Tel / WhatsApp: ${profile.phone} | Reg: ${profile.registrationNumber}")
            appendLine("------------------------------")
            appendLine("QUOTATION #${q.quotationNumber}")
            appendLine("Date: ${Formatters.formatDate(q.quotationDateMillis)}")
            appendLine("Customer: ${q.customerName}")
            if (q.projectName.isNotBlank()) appendLine("Project: ${q.projectName}")
            if (q.projectLocation.isNotBlank()) appendLine("Location: ${q.projectLocation}")
            appendLine("Validity: ${q.validityPeriod}")
            appendLine("------------------------------")
            details.items.sortedBy { it.sortOrder }.forEach { item ->
                val loc = if (item.locationLabel.isNotBlank()) "[${item.locationLabel}] " else ""
                appendLine("• $loc${item.description}: ${Formatters.formatQuantity(item.quantity)} x ${Formatters.formatCurrency(item.unitPrice, cur)} = ${Formatters.formatCurrency(item.lineTotal, cur)}")
            }
            appendLine("------------------------------")
            appendLine("Subtotal: ${Formatters.formatCurrency(q.subtotal, cur)}")
            if (q.discount > 0.0) appendLine("Discount: ${Formatters.formatCurrency(q.discount, cur)}")
            appendLine("*Grand Total: ${Formatters.formatCurrency(q.grandTotal, cur)}*")
        }.trim()
    }
}
