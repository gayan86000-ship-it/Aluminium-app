package com.example.documents

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.R
import com.example.data.local.BusinessProfileEntity
import com.example.data.local.InvoiceWithDetails
import com.example.data.local.PaymentStatus
import com.example.data.local.QuotationWithDetails
import com.example.data.local.PurchaseOrderEntity
import com.example.data.local.PurchaseOrderItemEntity
import com.example.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class ReportPdfSection(
    val title: String,
    val dateRangeLabel: String,
    val summaryMetrics: List<Pair<String, String>>,
    val columnHeaders: List<String>,
    val columnWeights: List<Float>,
    val rows: List<List<String>>
)

class PdfDocumentGenerator(private val context: Context) {

    companion object {
        private const val PAGE_WIDTH = 595
        private const val PAGE_HEIGHT = 842
        private const val MARGIN_X = 34f
        private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_X * 2)
        private const val FOOTER_Y = PAGE_HEIGHT - 36f
        private const val MAX_CONTENT_Y = PAGE_HEIGHT - 62f

        private val activeDesign = ThreadLocal<DocumentDesign?>()
        private val COLOR_NAVY: Int get() = activeDesign.get()?.headerColor ?: Color.parseColor("#0F2744")
        private val COLOR_TEAL: Int get() = activeDesign.get()?.accentColor ?: Color.parseColor("#0D7C7B")
        private val COLOR_GOLD: Int get() = activeDesign.get()?.accentColor ?: Color.parseColor("#C89B3C")
        private val COLOR_TEXT = Color.parseColor("#101828")
        private val COLOR_MUTED = Color.parseColor("#475467")
        private val COLOR_SURFACE: Int get() = activeDesign.get()?.surfaceColor ?: Color.parseColor("#F5F7FA")
        private val COLOR_BORDER = Color.parseColor("#D0D5DD")
    }

    suspend fun generateInvoicePdf(
        invoiceWithDetails: InvoiceWithDetails,
        profile: BusinessProfileEntity,
        design: DocumentDesign = DocumentDesign.Default,
        verificationUrl: String? = null
    ): File = withContext(Dispatchers.IO) {
        val previousDesign = activeDesign.get()
        activeDesign.set(design)
        try {
        val inv = invoiceWithDetails.invoice
        val items = invoiceWithDetails.items.sortedBy { it.sortOrder }
        val currency = profile.currencyCode

        val pdf = PdfDocument()
        val logoBitmap = loadLogoBitmap(profile.logoPath)

        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas

        var y = drawFullBusinessHeader(canvas, profile, logoBitmap, "INVOICE")
        y = drawDocumentInfoGrid(
            canvas = canvas,
            startY = y + 10f,
            docNumberLabel = "Invoice No:",
            docNumber = inv.invoiceNumber.ifBlank { "-" },
            dateLabel = "Invoice Date:",
            dateValue = Formatters.formatDate(inv.invoiceDateMillis),
            statusLabel = "Payment Status:",
            statusValue = PaymentStatus.label(inv.paymentStatus),
            customerName = inv.customerName,
            customerContact = inv.customerContact,
            customerAddress = inv.customerAddress,
            projectName = inv.projectName,
            projectLocation = inv.projectLocation
        )

        if (inv.description.isNotBlank()) {
            y = drawNotesBox(canvas, y + 8f, "Project Scope / Description", inv.description)
        }

        // Table Header
        y += 12f
        val colWidths = floatArrayOf(96f, 225f, 52f, 74f, 80f) // total 527f
        val headers = listOf("Location", "Description", "Qty", "Unit Price", "Line Total")
        y = drawItemTableHeader(canvas, y, headers, colWidths)

        items.forEachIndexed { idx, item ->
            val locLayout = buildStaticLayout(
                item.locationLabel.ifBlank { "-" },
                textPaint(9f, COLOR_MUTED),
                (colWidths[0] - 10f).toInt()
            )
            val descLayout = buildStaticLayout(
                item.description.ifBlank { "-" },
                textPaint(9.5f, COLOR_TEXT),
                (colWidths[1] - 10f).toInt()
            )
            val rowPadding = if (activeDesign.get()?.compact == true) 8f else 14f
            val rowHeight = maxOf(locLayout.height, descLayout.height).toFloat() + rowPadding

            if (y + rowHeight > MAX_CONTENT_Y) {
                drawFooter(canvas, profile, pageNumber)
                pdf.finishPage(page)
                pageNumber++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = page.canvas
                y = drawCompactContinuationHeader(canvas, profile, "INVOICE #${inv.invoiceNumber}")
                y = drawItemTableHeader(canvas, y + 8f, headers, colWidths)
            }

            drawInvoiceOrQuoteRow(
                canvas = canvas,
                y = y,
                rowHeight = rowHeight,
                isAlternate = idx % 2 == 1,
                colWidths = colWidths,
                locLayout = locLayout,
                descLayout = descLayout,
                qtyText = Formatters.formatQuantity(item.quantity) + item.unit.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty(),
                unitPriceText = Formatters.formatCurrency(item.unitPrice, currency),
                lineTotalText = Formatters.formatCurrency(item.lineTotal, currency)
            )
            y += rowHeight
        }

        // Totals + Bank + Signatures section
        val summaryLines = mutableListOf(
            "Subtotal" to Formatters.formatCurrency(inv.subtotal, currency)
        )
        if (inv.discount > 0.0) {
            summaryLines += "Discount" to "- ${Formatters.formatCurrency(inv.discount, currency)}"
        }
        summaryLines += "Net Total" to Formatters.formatCurrency(inv.netTotal, currency)
        summaryLines += "Advance Payment" to Formatters.formatCurrency(inv.advancePayment, currency)
        if (inv.previousPayments > 0.0) {
            summaryLines += "Additional Payments" to Formatters.formatCurrency(inv.previousPayments, currency)
        }
        val totalsBoxHeight = (summaryLines.size * 18f) + 38f
        val extraBlocksHeight = totalsBoxHeight + 115f

        if (y + extraBlocksHeight > MAX_CONTENT_Y) {
            drawFooter(canvas, profile, pageNumber)
            pdf.finishPage(page)
            pageNumber++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
            y = drawCompactContinuationHeader(canvas, profile, "INVOICE #${inv.invoiceNumber}")
        }

        y += 14f
        val endY = drawTotalsAndBankSection(
            canvas = canvas,
            startY = y,
            profile = profile,
            summaryLines = summaryLines,
            highlightLabel = "REMAINING BALANCE",
            highlightValue = Formatters.formatCurrency(inv.remainingBalance, currency),
            notes = inv.notes
        )

        val sigY = maxOf(endY + 24f, y + totalsBoxHeight + 24f)
        val finalSigY = if (sigY + 58f > MAX_CONTENT_Y) {
            drawFooter(canvas, profile, pageNumber)
            pdf.finishPage(page)
            pageNumber++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
            drawCompactContinuationHeader(canvas, profile, "INVOICE #${inv.invoiceNumber}") + 24f
        } else {
            sigY
        }

        drawSignatureArea(
            canvas = canvas,
            y = finalSigY,
            leftLabel = "Customer Signature",
            leftName = inv.customerSignature.ifBlank { inv.customerName },
            rightLabel = "Authorized Signature",
            rightName = inv.businessSignature.ifBlank { profile.businessName }
        )

        drawFooter(canvas, profile, pageNumber)
        pdf.finishPage(page)
        verificationUrl?.takeIf { it.startsWith("https://") }?.let { drawVerificationPage(pdf, profile, it, pageNumber + 1) }

        val dir = File(context.cacheDir, "documents").apply { mkdirs() }
        val safeNum = inv.invoiceNumber.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "${inv.id}" }
        val file = File(dir, "Alawala_Invoice_$safeNum.pdf")
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        logoBitmap?.recycle()
        file
        } finally {
            activeDesign.set(previousDesign)
        }
    }

    suspend fun generateQuotationPdf(
        quotationWithDetails: QuotationWithDetails,
        profile: BusinessProfileEntity,
        design: DocumentDesign = DocumentDesign.Default,
        verificationUrl: String? = null
    ): File = withContext(Dispatchers.IO) {
        val previousDesign = activeDesign.get()
        activeDesign.set(design)
        try {
        val q = quotationWithDetails.quotation
        val items = quotationWithDetails.items.sortedBy { it.sortOrder }
        val currency = profile.currencyCode

        val pdf = PdfDocument()
        val logoBitmap = loadLogoBitmap(profile.logoPath)

        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas

        var y = drawFullBusinessHeader(canvas, profile, logoBitmap, "QUOTATION")
        y = drawDocumentInfoGrid(
            canvas = canvas,
            startY = y + 10f,
            docNumberLabel = "Quotation No:",
            docNumber = q.quotationNumber.ifBlank { "-" },
            dateLabel = "Date:",
            dateValue = Formatters.formatDate(q.quotationDateMillis),
            statusLabel = "Validity:",
            statusValue = q.validityPeriod.ifBlank { "14 Days" },
            customerName = q.customerName,
            customerContact = q.customerContact,
            customerAddress = q.customerAddress,
            projectName = q.projectName,
            projectLocation = q.projectLocation
        )

        if (q.description.isNotBlank()) {
            y = drawNotesBox(canvas, y + 8f, "Project Overview", q.description)
        }

        y += 12f
        val colWidths = floatArrayOf(96f, 225f, 52f, 74f, 80f)
        val headers = listOf("Location", "Item / Service Description", "Qty", "Unit Price", "Line Total")
        y = drawItemTableHeader(canvas, y, headers, colWidths)

        items.forEachIndexed { idx, item ->
            val locLayout = buildStaticLayout(
                item.locationLabel.ifBlank { "-" },
                textPaint(9f, COLOR_MUTED),
                (colWidths[0] - 10f).toInt()
            )
            val descLayout = buildStaticLayout(
                item.description.ifBlank { "-" },
                textPaint(9.5f, COLOR_TEXT),
                (colWidths[1] - 10f).toInt()
            )
            val rowPadding = if (activeDesign.get()?.compact == true) 8f else 14f
            val rowHeight = maxOf(locLayout.height, descLayout.height).toFloat() + rowPadding

            if (y + rowHeight > MAX_CONTENT_Y) {
                drawFooter(canvas, profile, pageNumber)
                pdf.finishPage(page)
                pageNumber++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = page.canvas
                y = drawCompactContinuationHeader(canvas, profile, "QUOTATION #${q.quotationNumber}")
                y = drawItemTableHeader(canvas, y + 8f, headers, colWidths)
            }

            drawInvoiceOrQuoteRow(
                canvas = canvas,
                y = y,
                rowHeight = rowHeight,
                isAlternate = idx % 2 == 1,
                colWidths = colWidths,
                locLayout = locLayout,
                descLayout = descLayout,
                qtyText = Formatters.formatQuantity(item.quantity) + item.unit.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty(),
                unitPriceText = Formatters.formatCurrency(item.unitPrice, currency),
                lineTotalText = Formatters.formatCurrency(item.lineTotal, currency)
            )
            y += rowHeight
        }

        val summaryLines = mutableListOf(
            "Subtotal" to Formatters.formatCurrency(q.subtotal, currency)
        )
        if (q.discount > 0.0) {
            summaryLines += "Discount" to "- ${Formatters.formatCurrency(q.discount, currency)}"
        }

        val termsCombined = buildString {
            if (q.termsAndConditions.isNotBlank()) {
                append("Terms & Conditions: ").append(q.termsAndConditions)
            }
            if (q.notes.isNotBlank()) {
                if (isNotEmpty()) append("\n")
                append("Notes: ").append(q.notes)
            }
        }

        val totalsBoxHeight = (summaryLines.size * 18f) + 42f
        if (y + totalsBoxHeight + 115f > MAX_CONTENT_Y) {
            drawFooter(canvas, profile, pageNumber)
            pdf.finishPage(page)
            pageNumber++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
            y = drawCompactContinuationHeader(canvas, profile, "QUOTATION #${q.quotationNumber}")
        }

        y += 14f
        val endY = drawTotalsAndBankSection(
            canvas = canvas,
            startY = y,
            profile = profile,
            summaryLines = summaryLines,
            highlightLabel = "GRAND TOTAL",
            highlightValue = Formatters.formatCurrency(q.grandTotal, currency),
            notes = termsCombined
        )

        val sigY = maxOf(endY + 24f, y + totalsBoxHeight + 24f)
        val finalSigY = if (sigY + 58f > MAX_CONTENT_Y) {
            drawFooter(canvas, profile, pageNumber)
            pdf.finishPage(page)
            pageNumber++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
            drawCompactContinuationHeader(canvas, profile, "QUOTATION #${q.quotationNumber}") + 24f
        } else {
            sigY
        }

        drawSignatureArea(
            canvas = canvas,
            y = finalSigY,
            leftLabel = "Customer Acceptance",
            leftName = q.customerName,
            rightLabel = "Prepared By",
            rightName = q.signature.ifBlank { profile.businessName }
        )

        drawFooter(canvas, profile, pageNumber)
        pdf.finishPage(page)
        verificationUrl?.takeIf { it.startsWith("https://") }?.let { drawVerificationPage(pdf, profile, it, pageNumber + 1) }

        val dir = File(context.cacheDir, "documents").apply { mkdirs() }
        val safeNum = q.quotationNumber.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "${q.id}" }
        val file = File(dir, "Alawala_Quotation_$safeNum.pdf")
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        logoBitmap?.recycle()
        file
        } finally {
            activeDesign.set(previousDesign)
        }
    }

    suspend fun generatePurchaseOrderPdf(
        order: PurchaseOrderEntity,
        items: List<PurchaseOrderItemEntity>,
        profile: BusinessProfileEntity,
        verificationUrl: String? = null
    ): File = withContext(Dispatchers.IO) {
        val pdf = PdfDocument()
        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas
        canvas.drawColor(Color.WHITE)
        var y = drawFullBusinessHeader(canvas, profile, loadLogoBitmap(profile.logoPath), "PURCHASE ORDER")
        y = drawDocumentInfoGrid(
            canvas = canvas,
            startY = y + 10f,
            docNumberLabel = "Purchase Order No:",
            docNumber = order.orderNumber,
            dateLabel = "Order Date:",
            dateValue = Formatters.formatDate(order.orderDateMillis),
            statusLabel = "Status:",
            statusValue = order.status.replace("_", " "),
            customerName = order.supplierName,
            customerContact = order.supplierPhone,
            customerAddress = "",
            projectName = "",
            projectLocation = ""
        )
        y += 18f
        val headers = listOf("Description", "Qty", "Unit Cost", "Line Total")
        val widths = floatArrayOf(270f, 65f, 90f, 90f)
        y = drawItemTableHeader(canvas, y, headers, widths)
        items.forEachIndexed { index, item ->
            val desc = buildStaticLayout(item.description.ifBlank { "-" }, textPaint(9f, COLOR_TEXT), widths[0].toInt() - 10)
            val rowHeight = maxOf(desc.height.toFloat(), 22f) + 12f
            if (y + rowHeight > MAX_CONTENT_Y) {
                drawFooter(canvas, profile, pageNumber)
                pdf.finishPage(page)
                pageNumber++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = page.canvas
                y = drawCompactContinuationHeader(canvas, profile, "PURCHASE ORDER #${order.orderNumber}")
                y = drawItemTableHeader(canvas, y + 8f, headers, widths)
            }
            val rowRect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + rowHeight)
            if (index % 2 == 0) canvas.drawRoundRect(rowRect, 3f, 3f, fillPaint(COLOR_SURFACE))
            canvas.save()
            canvas.translate(MARGIN_X + 6f, y + 6f)
            desc.draw(canvas)
            canvas.restore()
            val qty = Formatters.formatQuantity(item.quantity) + item.unit.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
            val unit = Formatters.formatCurrency(item.unitCost, order.currencyCode)
            val total = Formatters.formatCurrency(item.lineTotal, order.currencyCode)
            canvas.drawText(qty, MARGIN_X + widths[0] + 4f, y + 19f, textPaint(8.5f, COLOR_TEXT))
            canvas.drawText(unit, MARGIN_X + widths[0] + widths[1] + 4f, y + 19f, textPaint(8.5f, COLOR_TEXT))
            val totalPaint = textPaint(8.5f, COLOR_TEXT, bold = true)
            canvas.drawText(total, PAGE_WIDTH - MARGIN_X - totalPaint.measureText(total) - 6f, y + 19f, totalPaint)
            y += rowHeight
        }
        y += 24f
        val totalLabel = "TOTAL"
        val totalValue = Formatters.formatCurrency(order.totalAmount, order.currencyCode)
        canvas.drawText(totalLabel, PAGE_WIDTH - MARGIN_X - 180f, y + 18f, textPaint(11f, COLOR_TEXT, bold = true))
        canvas.drawText(totalValue, PAGE_WIDTH - MARGIN_X - 100f, y + 18f, textPaint(11f, COLOR_TEAL, bold = true))
        if (order.notes.isNotBlank()) {
            val notes = buildStaticLayout("Notes: ${order.notes}", textPaint(8.5f, COLOR_MUTED), CONTENT_WIDTH.toInt())
            canvas.save()
            canvas.translate(MARGIN_X, y + 42f)
            notes.draw(canvas)
            canvas.restore()
        }
        drawFooter(canvas, profile, pageNumber)
        pdf.finishPage(page)
        verificationUrl?.takeIf { it.startsWith("https://") }?.let { drawVerificationPage(pdf, profile, it, pageNumber + 1) }
        val dir = File(context.cacheDir, "documents").apply { mkdirs() }
        val safeNum = order.orderNumber.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "${order.id}" }
        val file = File(dir, "BizFlow_Purchase_Order_$safeNum.pdf")
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        file
    }

    suspend fun generateReportPdf(
        report: ReportPdfSection,
        profile: BusinessProfileEntity,
        design: DocumentDesign = DocumentDesign.Default
    ): File = withContext(Dispatchers.IO) {
        val previousDesign = activeDesign.get()
        activeDesign.set(design)
        try {
        val pdf = PdfDocument()
        val logoBitmap = loadLogoBitmap(profile.logoPath)

        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas

        var y = drawFullBusinessHeader(canvas, profile, logoBitmap, "REPORT")

        // Report Title & Date Range
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 10f
        }
        y += 16f
        canvas.drawText(report.title, MARGIN_X, y, titlePaint)
        y += 15f
        canvas.drawText("Period: ${report.dateRangeLabel}", MARGIN_X, y, subPaint)

        // Summary metrics strip
        if (report.summaryMetrics.isNotEmpty()) {
            y += 10f
            val cardCount = report.summaryMetrics.size.coerceAtMost(3)
            val cardWidth = (CONTENT_WIDTH - (cardCount - 1) * 8f) / cardCount
            report.summaryMetrics.take(3).forEachIndexed { i, (label, value) ->
                val left = MARGIN_X + i * (cardWidth + 8f)
                val rect = RectF(left, y, left + cardWidth, y + 42f)
                canvas.drawRoundRect(rect, 6f, 6f, fillPaint(COLOR_SURFACE))
                canvas.drawRoundRect(rect, 6f, 6f, strokePaint(COLOR_BORDER, 0.8f))
                canvas.drawText(label, left + 8f, y + 15f, textPaint(8.5f, COLOR_MUTED))
                canvas.drawText(
                    value,
                    left + 8f,
                    y + 32f,
                    textPaint(10.5f, COLOR_NAVY, bold = true)
                )
            }
            y += 52f
        } else {
            y += 12f
        }

        val totalWeight = report.columnWeights.sum().takeIf { it > 0f } ?: 1f
        val colWidths = report.columnWeights.map { CONTENT_WIDTH * (it / totalWeight) }.toFloatArray()

        y = drawItemTableHeader(canvas, y, report.columnHeaders, colWidths)

        if (report.rows.isEmpty()) {
            canvas.drawText("No records found for the selected period.", MARGIN_X + 8f, y + 20f, subPaint)
        } else {
            report.rows.forEachIndexed { idx, row ->
                val layouts = row.mapIndexed { colIdx, cell ->
                    val w = (colWidths.getOrElse(colIdx) { 80f } - 8f).toInt().coerceAtLeast(20)
                    buildStaticLayout(cell, textPaint(8.5f, COLOR_TEXT), w)
                }
                val rowPadding = if (activeDesign.get()?.compact == true) 7f else 12f
                val rowHeight = (layouts.maxOfOrNull { it.height } ?: 14) + rowPadding

                if (y + rowHeight > MAX_CONTENT_Y) {
                    drawFooter(canvas, profile, pageNumber)
                    pdf.finishPage(page)
                    pageNumber++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                    canvas = page.canvas
                    y = drawCompactContinuationHeader(canvas, profile, report.title)
                    y = drawItemTableHeader(canvas, y + 8f, report.columnHeaders, colWidths)
                }

                if (idx % 2 == 1) {
                    canvas.drawRect(MARGIN_X, y, MARGIN_X + CONTENT_WIDTH, y + rowHeight, fillPaint(COLOR_SURFACE))
                }
                canvas.drawLine(MARGIN_X, y + rowHeight, MARGIN_X + CONTENT_WIDTH, y + rowHeight, strokePaint(COLOR_BORDER, 0.6f))

                var x = MARGIN_X
                layouts.forEachIndexed { colIdx, layout ->
                    canvas.save()
                    canvas.translate(x + 4f, y + if (activeDesign.get()?.compact == true) 3f else 6f)
                    layout.draw(canvas)
                    canvas.restore()
                    x += colWidths.getOrElse(colIdx) { 80f }
                }
                y += rowHeight
            }
        }

        drawFooter(canvas, profile, pageNumber)
        pdf.finishPage(page)

        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val safeTitle = report.title.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val file = File(dir, "Alawala_${safeTitle}.pdf")
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        logoBitmap?.recycle()
        file
        } finally {
            activeDesign.set(previousDesign)
        }
    }

    private fun drawFullBusinessHeader(
        canvas: Canvas,
        profile: BusinessProfileEntity,
        logoBitmap: Bitmap?,
        docBadge: String
    ): Float {
        val headerHeight = 96f
        val stripeHeight = when (activeDesign.get()?.template) { "minimal" -> 1.5f; "modern" -> 5f; else -> 3f }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), headerHeight, fillPaint(COLOR_NAVY))
        canvas.drawRect(0f, headerHeight, PAGE_WIDTH.toFloat(), headerHeight + stripeHeight, fillPaint(COLOR_GOLD))

        var textStartX = MARGIN_X
        if (logoBitmap != null) {
            val logoRect = RectF(MARGIN_X, 18f, MARGIN_X + 60f, 78f)
            canvas.drawRoundRect(logoRect, 8f, 8f, fillPaint(Color.WHITE))
            val innerRect = RectF(MARGIN_X + 3f, 21f, MARGIN_X + 57f, 75f)
            canvas.drawBitmap(logoBitmap, null, innerRect, null)
            textStartX = MARGIN_X + 72f
        }

        canvas.drawText(
            profile.businessName.uppercase(),
            textStartX,
            34f,
            textPaint(16f, Color.WHITE, bold = true)
        )
        canvas.drawText(
            "Tel: ${profile.phone}  |  WhatsApp: ${profile.whatsapp}",
            textStartX,
            50f,
            textPaint(9f, Color.parseColor("#E2E8F0"))
        )
        canvas.drawText(
            "Email: ${profile.email}  |  Reg No: ${profile.registrationNumber}",
            textStartX,
            63f,
            textPaint(9f, Color.parseColor("#E2E8F0"))
        )
        val servicesLine = profile.services.take(78)
        canvas.drawText(
            servicesLine,
            textStartX,
            77f,
            textPaint(8f, Color.parseColor("#CBD5E1"))
        )

        // Document badge on top-right
        val badgePaint = textPaint(15f, COLOR_NAVY, bold = true)
        val badgeWidth = maxOf(102f, badgePaint.measureText(docBadge) + 28f)
        val badgeRect = RectF(PAGE_WIDTH - MARGIN_X - badgeWidth, 24f, PAGE_WIDTH - MARGIN_X, 54f)
        canvas.drawRoundRect(badgeRect, 6f, 6f, fillPaint(COLOR_GOLD))
        val textW = badgePaint.measureText(docBadge)
        canvas.drawText(docBadge, badgeRect.centerX() - textW / 2f, 44f, badgePaint)

        return headerHeight + stripeHeight + 1f
    }

    private fun drawCompactContinuationHeader(
        canvas: Canvas,
        profile: BusinessProfileEntity,
        title: String
    ): Float {
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 40f, fillPaint(COLOR_NAVY))
        canvas.drawRect(0f, 40f, PAGE_WIDTH.toFloat(), 42f, fillPaint(COLOR_GOLD))
        canvas.drawText(profile.businessName, MARGIN_X, 25f, textPaint(11f, Color.WHITE, bold = true))
        val rightPaint = textPaint(10f, Color.parseColor("#E2E8F0"), bold = true)
        val w = rightPaint.measureText(title)
        canvas.drawText(title, PAGE_WIDTH - MARGIN_X - w, 25f, rightPaint)
        return 48f
    }

    private fun drawDocumentInfoGrid(
        canvas: Canvas,
        startY: Float,
        docNumberLabel: String,
        docNumber: String,
        dateLabel: String,
        dateValue: String,
        statusLabel: String,
        statusValue: String,
        customerName: String,
        customerContact: String,
        customerAddress: String,
        projectName: String,
        projectLocation: String
    ): Float {
        val leftWidth = 285f
        val rightX = MARGIN_X + leftWidth + 12f
        val rightWidth = CONTENT_WIDTH - leftWidth - 12f

        val customerText = buildString {
            append(customerName.ifBlank { "Walk-in Customer" })
            if (customerContact.isNotBlank()) append("\nTel: $customerContact")
            if (customerAddress.isNotBlank()) append("\n$customerAddress")
            if (projectName.isNotBlank()) append("\nProject: $projectName")
            if (projectLocation.isNotBlank()) append("\nLocation: $projectLocation")
        }
        val customerLayout = buildStaticLayout(customerText, textPaint(9.5f, COLOR_TEXT), (leftWidth - 16f).toInt())
        val boxHeight = maxOf(customerLayout.height + 28f, 82f)

        val leftRect = RectF(MARGIN_X, startY, MARGIN_X + leftWidth, startY + boxHeight)
        val rightRect = RectF(rightX, startY, rightX + rightWidth, startY + boxHeight)
        canvas.drawRoundRect(leftRect, 6f, 6f, fillPaint(COLOR_SURFACE))
        canvas.drawRoundRect(leftRect, 6f, 6f, strokePaint(COLOR_BORDER, 0.8f))
        canvas.drawRoundRect(rightRect, 6f, 6f, fillPaint(COLOR_SURFACE))
        canvas.drawRoundRect(rightRect, 6f, 6f, strokePaint(COLOR_BORDER, 0.8f))

        canvas.drawText("CUSTOMER & PROJECT", MARGIN_X + 10f, startY + 15f, textPaint(8f, COLOR_TEAL, bold = true))
        canvas.save()
        canvas.translate(MARGIN_X + 10f, startY + 22f)
        customerLayout.draw(canvas)
        canvas.restore()

        var ry = startY + 18f
        listOf(
            docNumberLabel to docNumber,
            dateLabel to dateValue,
            statusLabel to statusValue
        ).forEach { (lbl, value) ->
            canvas.drawText(lbl, rightX + 10f, ry, textPaint(9f, COLOR_MUTED))
            val valPaint = textPaint(9.5f, COLOR_NAVY, bold = true)
            val vw = valPaint.measureText(value)
            canvas.drawText(value, rightRect.right - 10f - vw, ry, valPaint)
            ry += 20f
        }

        return startY + boxHeight
    }

    private fun drawNotesBox(canvas: Canvas, startY: Float, title: String, content: String): Float {
        val layout = buildStaticLayout(content, textPaint(9f, COLOR_TEXT), (CONTENT_WIDTH - 20f).toInt())
        val h = layout.height + 24f
        val rect = RectF(MARGIN_X, startY, MARGIN_X + CONTENT_WIDTH, startY + h)
        canvas.drawRoundRect(rect, 5f, 5f, strokePaint(COLOR_BORDER, 0.8f))
        canvas.drawText(title, MARGIN_X + 10f, startY + 14f, textPaint(8f, COLOR_TEAL, bold = true))
        canvas.save()
        canvas.translate(MARGIN_X + 10f, startY + 19f)
        layout.draw(canvas)
        canvas.restore()
        return startY + h
    }

    private fun drawItemTableHeader(
        canvas: Canvas,
        y: Float,
        headers: List<String>,
        colWidths: FloatArray
    ): Float {
        val headerH = 24f
        canvas.drawRect(MARGIN_X, y, MARGIN_X + CONTENT_WIDTH, y + headerH, fillPaint(COLOR_NAVY))
        val p = textPaint(8.5f, Color.WHITE, bold = true)
        var x = MARGIN_X
        headers.forEachIndexed { idx, title ->
            val w = colWidths.getOrElse(idx) { 80f }
            if (idx >= 2 && headers.size == 5) {
                val tw = p.measureText(title)
                canvas.drawText(title, x + w - 6f - tw, y + 15.5f, p)
            } else {
                canvas.drawText(title, x + 5f, y + 15.5f, p)
            }
            x += w
        }
        return y + headerH
    }

    private fun drawInvoiceOrQuoteRow(
        canvas: Canvas,
        y: Float,
        rowHeight: Float,
        isAlternate: Boolean,
        colWidths: FloatArray,
        locLayout: StaticLayout,
        descLayout: StaticLayout,
        qtyText: String,
        unitPriceText: String,
        lineTotalText: String
    ) {
        if (isAlternate) {
            canvas.drawRect(MARGIN_X, y, MARGIN_X + CONTENT_WIDTH, y + rowHeight, fillPaint(COLOR_SURFACE))
        }
        canvas.drawLine(MARGIN_X, y + rowHeight, MARGIN_X + CONTENT_WIDTH, y + rowHeight, strokePaint(COLOR_BORDER, 0.6f))

        var x = MARGIN_X
        canvas.save()
        canvas.translate(x + 5f, y + 7f)
        locLayout.draw(canvas)
        canvas.restore()
        x += colWidths[0]

        canvas.save()
        canvas.translate(x + 5f, y + 7f)
        descLayout.draw(canvas)
        canvas.restore()
        x += colWidths[1]

        val numPaint = textPaint(9f, COLOR_TEXT)
        val boldNumPaint = textPaint(9f, COLOR_NAVY, bold = true)

        val qW = numPaint.measureText(qtyText)
        canvas.drawText(qtyText, x + colWidths[2] - 6f - qW, y + 16f, numPaint)
        x += colWidths[2]

        val uW = numPaint.measureText(unitPriceText)
        canvas.drawText(unitPriceText, x + colWidths[3] - 6f - uW, y + 16f, numPaint)
        x += colWidths[3]

        val lW = boldNumPaint.measureText(lineTotalText)
        canvas.drawText(lineTotalText, x + colWidths[4] - 6f - lW, y + 16f, boldNumPaint)
    }

    private fun drawTotalsAndBankSection(
        canvas: Canvas,
        startY: Float,
        profile: BusinessProfileEntity,
        summaryLines: List<Pair<String, String>>,
        highlightLabel: String,
        highlightValue: String,
        notes: String
    ): Float {
        val leftWidth = 260f
        val totalsX = MARGIN_X + leftWidth + 16f
        val totalsWidth = CONTENT_WIDTH - leftWidth - 16f

        // Left side: Bank details + notes
        var leftY = startY
        val hasBank = listOf(profile.bankName, profile.accountName, profile.accountNumber).any { it.isNotBlank() }
        if (hasBank) {
            val bankText = buildString {
                if (profile.bankName.isNotBlank()) append("Bank: ${profile.bankName}\n")
                if (profile.accountName.isNotBlank()) append("Account Name: ${profile.accountName}\n")
                if (profile.accountNumber.isNotBlank()) append("Account No: ${profile.accountNumber}\n")
                if (profile.bankBranch.isNotBlank()) append("Branch: ${profile.bankBranch}")
            }.trim()
            val bankLayout = buildStaticLayout(bankText, textPaint(8.5f, COLOR_TEXT), (leftWidth - 16f).toInt())
            val bRect = RectF(MARGIN_X, leftY, MARGIN_X + leftWidth, leftY + bankLayout.height + 24f)
            canvas.drawRoundRect(bRect, 5f, 5f, fillPaint(COLOR_SURFACE))
            canvas.drawRoundRect(bRect, 5f, 5f, strokePaint(COLOR_BORDER, 0.7f))
            canvas.drawText("BANK DETAILS", MARGIN_X + 8f, leftY + 13f, textPaint(8f, COLOR_TEAL, bold = true))
            canvas.save()
            canvas.translate(MARGIN_X + 8f, leftY + 18f)
            bankLayout.draw(canvas)
            canvas.restore()
            leftY = bRect.bottom + 8f
        }

        if (notes.isNotBlank()) {
            val notesLayout = buildStaticLayout(notes, textPaint(8.5f, COLOR_MUTED), leftWidth.toInt())
            canvas.save()
            canvas.translate(MARGIN_X, leftY)
            notesLayout.draw(canvas)
            canvas.restore()
            leftY += notesLayout.height + 6f
        }

        // Right side: Totals Box
        var ty = startY
        summaryLines.forEach { (label, valText) ->
            canvas.drawText(label, totalsX + 8f, ty + 12f, textPaint(9.5f, COLOR_MUTED))
            val vp = textPaint(9.5f, COLOR_TEXT, bold = true)
            val vw = vp.measureText(valText)
            canvas.drawText(valText, totalsX + totalsWidth - 8f - vw, ty + 12f, vp)
            ty += 18f
        }

        ty += 4f
        val barRect = RectF(totalsX, ty, totalsX + totalsWidth, ty + 28f)
        canvas.drawRoundRect(barRect, 6f, 6f, fillPaint(COLOR_NAVY))
        canvas.drawText(highlightLabel, totalsX + 10f, ty + 18f, textPaint(9f, Color.WHITE, bold = true))
        val hvPaint = textPaint(11f, COLOR_GOLD, bold = true)
        val hvw = hvPaint.measureText(highlightValue)
        canvas.drawText(highlightValue, totalsX + totalsWidth - 10f - hvw, ty + 18f, hvPaint)

        return maxOf(leftY, barRect.bottom)
    }

    private fun drawSignatureArea(
        canvas: Canvas,
        y: Float,
        leftLabel: String,
        leftName: String,
        rightLabel: String,
        rightName: String
    ) {
        val linePaint = strokePaint(COLOR_MUTED, 0.9f)
        val sigWidth = 175f
        canvas.drawLine(MARGIN_X, y + 22f, MARGIN_X + sigWidth, y + 22f, linePaint)
        canvas.drawText(leftLabel, MARGIN_X, y + 34f, textPaint(8.5f, COLOR_MUTED, bold = true))
        canvas.drawText(leftName, MARGIN_X, y + 45f, textPaint(8.5f, COLOR_TEXT))

        val rightX = PAGE_WIDTH - MARGIN_X - sigWidth
        canvas.drawLine(rightX, y + 22f, rightX + sigWidth, y + 22f, linePaint)
        canvas.drawText(rightLabel, rightX, y + 34f, textPaint(8.5f, COLOR_MUTED, bold = true))
        canvas.drawText(rightName, rightX, y + 45f, textPaint(8.5f, COLOR_TEXT))
    }


    private fun drawVerificationPage(pdf: PdfDocument, profile: BusinessProfileEntity, url: String, pageNumber: Int) {
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 96f, fillPaint(COLOR_NAVY))
        canvas.drawText(profile.businessName, MARGIN_X, 42f, textPaint(18f, Color.WHITE, bold = true))
        canvas.drawText("DOCUMENT VERIFICATION", MARGIN_X, 68f, textPaint(11f, COLOR_GOLD, bold = true))
        val qr = DocumentQrCode.createBitmap(url, 240)
        val left = (PAGE_WIDTH - 220f) / 2f
        canvas.drawBitmap(qr, null, RectF(left, 160f, left + 220f, 380f), Paint(Paint.ANTI_ALIAS_FLAG))
        qr.recycle()
        val title = "Scan this QR code to verify this document online."
        val titlePaint = textPaint(12f, COLOR_TEXT, bold = true)
        canvas.drawText(title, (PAGE_WIDTH - titlePaint.measureText(title)) / 2f, 420f, titlePaint)
        val note = "Verification confirms the details registered in BizFlow at the time of QR issuance."
        val notePaint = textPaint(9f, COLOR_MUTED)
        canvas.drawText(note, (PAGE_WIDTH - notePaint.measureText(note)) / 2f, 446f, notePaint)
        val urlPaint = textPaint(7f, COLOR_MUTED)
        val safeUrl = url.take(90)
        canvas.drawText(safeUrl, (PAGE_WIDTH - urlPaint.measureText(safeUrl)) / 2f, 474f, urlPaint)
        drawFooter(canvas, profile, pageNumber)
        pdf.finishPage(page)
    }

    private fun drawFooter(canvas: Canvas, profile: BusinessProfileEntity, pageNumber: Int) {
        canvas.drawLine(MARGIN_X, FOOTER_Y - 12f, PAGE_WIDTH - MARGIN_X, FOOTER_Y - 12f, strokePaint(COLOR_BORDER, 0.7f))
        val leftFooter = "${profile.businessName} • Reg: ${profile.registrationNumber} • ${profile.phone}"
        canvas.drawText(leftFooter, MARGIN_X, FOOTER_Y, textPaint(8f, COLOR_MUTED))
        val pageText = "Page $pageNumber"
        val p = textPaint(8f, COLOR_MUTED)
        canvas.drawText(pageText, PAGE_WIDTH - MARGIN_X - p.measureText(pageText), FOOTER_Y, p)
    }

    private fun loadLogoBitmap(logoPath: String?): Bitmap? {
        if (!logoPath.isNullOrBlank() && File(logoPath).exists()) {
            BitmapFactory.decodeFile(logoPath)?.let { return it }
        }
        return BitmapFactory.decodeResource(context.resources, R.drawable.app_icon_foreground_1796110059677)
    }

    private fun fillPaint(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }

    private fun strokePaint(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        this.strokeWidth = width
        style = Paint.Style.STROKE
    }

    private fun textPaint(size: Float, color: Int, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        val design = activeDesign.get()
        this.textSize = size * (design?.fontScale ?: 1f) * if (design?.compact == true) 0.92f else 1f
        this.color = color
        this.typeface = if (bold) Typeface.create(Typeface.DEFAULT, Typeface.BOLD) else Typeface.DEFAULT
    }

    private fun buildStaticLayout(text: String, paint: TextPaint, width: Int): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(10))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 1f)
            .build()
}
