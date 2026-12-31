package com.example.documents

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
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

/**
 * Generates high-resolution, print-ready JPG images of Invoices and Quotations
 * specifically optimized for WhatsApp and mobile sharing.
 */
class DocumentImageGenerator(private val context: Context) {

    companion object {
        private const val IMG_WIDTH = 1080
        private const val PAD_X = 48f
        private const val CONTENT_W = IMG_WIDTH - (PAD_X * 2)

        private val activeDesign = ThreadLocal<DocumentDesign?>()
        private val COLOR_NAVY: Int get() = activeDesign.get()?.headerColor ?: Color.parseColor("#0F2744")
        private val COLOR_TEAL: Int get() = activeDesign.get()?.accentColor ?: Color.parseColor("#0D7C7B")
        private val COLOR_GOLD: Int get() = activeDesign.get()?.accentColor ?: Color.parseColor("#C89B3C")
        private val COLOR_TEXT = Color.parseColor("#101828")
        private val COLOR_MUTED = Color.parseColor("#475467")
        private val COLOR_SURFACE: Int get() = activeDesign.get()?.surfaceColor ?: Color.parseColor("#F5F7FA")
        private val COLOR_BORDER = Color.parseColor("#D0D5DD")
    }

    suspend fun generateInvoiceJpg(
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

        val summaryLines = mutableListOf(
            "Subtotal" to Formatters.formatCurrency(inv.subtotal, currency)
        )
        if (inv.discount > 0.0) {
            summaryLines += "Discount" to "- ${Formatters.formatCurrency(inv.discount, currency)}"
        }
        summaryLines += "Net Total" to Formatters.formatCurrency(inv.netTotal, currency)
        summaryLines += "Advance Payment" to Formatters.formatCurrency(inv.advancePayment, currency)
        if (inv.previousPayments > 0.0) {
            summaryLines += "Previous Payments" to Formatters.formatCurrency(inv.previousPayments, currency)
        }

        val itemLayouts = items.map { item ->
            val labelText = buildString {
                if (item.locationLabel.isNotBlank()) append("[${item.locationLabel}] ")
                append(item.description.ifBlank { "-" })
            }
            val descLayout = buildStaticLayout(labelText, textPaint(22f, COLOR_TEXT), 520)
            val compact = activeDesign.get()?.compact == true
            val rowH = maxOf(descLayout.height.toFloat(), if (compact) 26f else 32f) + if (compact) 18f else 28f
            Triple(item, descLayout, rowH)
        }

        val customerText = buildString {
            append(inv.customerName.ifBlank { "Walk-in Customer" })
            if (inv.customerContact.isNotBlank()) append("\nPhone: ${inv.customerContact}")
            if (inv.customerAddress.isNotBlank()) append("\nAddress: ${inv.customerAddress}")
            if (inv.projectName.isNotBlank()) append("\nProject: ${inv.projectName}")
            if (inv.projectLocation.isNotBlank()) append("\nLocation: ${inv.projectLocation}")
        }
        val customerLayout = buildStaticLayout(customerText, textPaint(22f, COLOR_TEXT), 520)
        val infoBoxH = maxOf(customerLayout.height + 64f, 185f)

        val notesText = listOfNotNull(
            inv.description.takeIf { it.isNotBlank() }?.let { "Scope: $it" },
            inv.notes.takeIf { it.isNotBlank() }?.let { "Notes: $it" }
        ).joinToString("\n")
        val notesLayout = if (notesText.isNotBlank()) {
            buildStaticLayout(notesText, textPaint(21f, COLOR_MUTED), CONTENT_W.toInt() - 32)
        } else null

        val bankText = buildString {
            if (profile.bankName.isNotBlank()) append("Bank: ${profile.bankName}  ")
            if (profile.accountName.isNotBlank()) append("Account: ${profile.accountName}\n")
            if (profile.accountNumber.isNotBlank()) append("Acc No: ${profile.accountNumber}  ")
            if (profile.bankBranch.isNotBlank()) append("Branch: ${profile.bankBranch}")
        }.trim()
        val bankLayout = if (bankText.isNotBlank()) {
            buildStaticLayout(bankText, textPaint(20f, COLOR_TEXT), CONTENT_W.toInt() - 32)
        } else null

        val totalHeight = (205f + // Header
            24f + infoBoxH +
            56f + // Table header
            itemLayouts.sumOf { it.third.toDouble() }.toFloat() +
            (if (items.isEmpty()) 60f else 0f) +
            28f + (summaryLines.size * 38f) + 74f + // Totals + highlight banner
            (notesLayout?.let { it.height + 44f } ?: 0f) +
            (bankLayout?.let { it.height + 54f } ?: 0f) +
            96f // Footer
            ).toInt().coerceAtLeast(900)

        val bitmap = Bitmap.createBitmap(IMG_WIDTH, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val logo = loadLogoBitmap(profile.logoPath)
        var y = drawHeader(canvas, profile, logo, "INVOICE")

        // Customer & Doc Meta
        y += 24f
        val leftW = 550f
        val rightX = PAD_X + leftW + 20f
        val rightW = CONTENT_W - leftW - 20f
        canvas.drawRoundRect(RectF(PAD_X, y, PAD_X + leftW, y + infoBoxH), 14f, 14f, fillPaint(COLOR_SURFACE))
        canvas.drawRoundRect(RectF(PAD_X, y, PAD_X + leftW, y + infoBoxH), 14f, 14f, strokePaint(COLOR_BORDER, 2f))
        canvas.drawRoundRect(RectF(rightX, y, rightX + rightW, y + infoBoxH), 14f, 14f, fillPaint(COLOR_SURFACE))
        canvas.drawRoundRect(RectF(rightX, y, rightX + rightW, y + infoBoxH), 14f, 14f, strokePaint(COLOR_BORDER, 2f))

        canvas.drawText("BILL TO & PROJECT", PAD_X + 18f, y + 32f, textPaint(18f, COLOR_TEAL, bold = true))
        canvas.save()
        canvas.translate(PAD_X + 18f, y + 46f)
        customerLayout.draw(canvas)
        canvas.restore()

        var ry = y + 38f
        listOf(
            "Invoice No" to inv.invoiceNumber.ifBlank { "-" },
            "Date" to Formatters.formatDate(inv.invoiceDateMillis),
            "Status" to PaymentStatus.label(inv.paymentStatus)
        ).forEach { (k, v) ->
            canvas.drawText(k, rightX + 18f, ry, textPaint(20f, COLOR_MUTED))
            val vp = textPaint(22f, COLOR_NAVY, bold = true)
            canvas.drawText(v, rightX + rightW - 18f - vp.measureText(v), ry, vp)
            ry += 44f
        }
        y += infoBoxH + 24f

        // Table Header
        canvas.drawRoundRect(RectF(PAD_X, y, PAD_X + CONTENT_W, y + 52f), 10f, 10f, fillPaint(COLOR_NAVY))
        val thPaint = textPaint(20f, Color.WHITE, bold = true)
        canvas.drawText("ITEM & LOCATION", PAD_X + 16f, y + 33f, thPaint)
        val qtyH = "QTY"
        canvas.drawText(qtyH, PAD_X + 640f - thPaint.measureText(qtyH), y + 33f, thPaint)
        val rateH = "UNIT"
        canvas.drawText(rateH, PAD_X + 805f - thPaint.measureText(rateH), y + 33f, thPaint)
        val amtH = "TOTAL"
        canvas.drawText(amtH, PAD_X + CONTENT_W - 16f - thPaint.measureText(amtH), y + 33f, thPaint)
        y += 52f

        itemLayouts.forEachIndexed { idx, (item, layout, rowH) ->
            if (idx % 2 == 1) {
                canvas.drawRect(PAD_X, y, PAD_X + CONTENT_W, y + rowH, fillPaint(COLOR_SURFACE))
            }
            canvas.drawLine(PAD_X, y + rowH, PAD_X + CONTENT_W, y + rowH, strokePaint(COLOR_BORDER, 1.5f))
            canvas.save()
            canvas.translate(PAD_X + 16f, y + 14f)
            layout.draw(canvas)
            canvas.restore()

            val qtyStr = Formatters.formatQuantity(item.quantity) + item.unit.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
            val rateStr = Formatters.formatCurrency(item.unitPrice, "")
            val totalStr = Formatters.formatCurrency(item.lineTotal, "")
            val np = textPaint(20f, COLOR_TEXT)
            val bp = textPaint(21f, COLOR_NAVY, bold = true)
            canvas.drawText(qtyStr, PAD_X + 640f - np.measureText(qtyStr), y + 36f, np)
            canvas.drawText(rateStr, PAD_X + 805f - np.measureText(rateStr), y + 36f, np)
            canvas.drawText(totalStr, PAD_X + CONTENT_W - 16f - bp.measureText(totalStr), y + 36f, bp)
            y += rowH
        }

        // Totals
        y += 22f
        val totX = PAD_X + 430f
        val totW = CONTENT_W - 430f
        summaryLines.forEach { (label, value) ->
            canvas.drawText(label, totX, y + 24f, textPaint(22f, COLOR_MUTED))
            val vp = textPaint(22f, COLOR_TEXT, bold = true)
            canvas.drawText(value, totX + totW - vp.measureText(value), y + 24f, vp)
            y += 38f
        }
        y += 10f
        val balRect = RectF(totX - 16f, y, PAD_X + CONTENT_W, y + 60f)
        canvas.drawRoundRect(balRect, 12f, 12f, fillPaint(COLOR_NAVY))
        canvas.drawText("REMAINING BALANCE", totX, y + 38f, textPaint(20f, Color.WHITE, bold = true))
        val balVal = Formatters.formatCurrency(inv.remainingBalance, currency)
        val balPaint = textPaint(25f, COLOR_GOLD, bold = true)
        canvas.drawText(balVal, PAD_X + CONTENT_W - 16f - balPaint.measureText(balVal), y + 39f, balPaint)
        y = balRect.bottom + 20f

        notesLayout?.let { nl ->
            val rect = RectF(PAD_X, y, PAD_X + CONTENT_W, y + nl.height + 28f)
            canvas.drawRoundRect(rect, 10f, 10f, strokePaint(COLOR_BORDER, 1.5f))
            canvas.save()
            canvas.translate(PAD_X + 16f, y + 14f)
            nl.draw(canvas)
            canvas.restore()
            y = rect.bottom + 16f
        }

        bankLayout?.let { bl ->
            val rect = RectF(PAD_X, y, PAD_X + CONTENT_W, y + bl.height + 38f)
            canvas.drawRoundRect(rect, 10f, 10f, fillPaint(COLOR_SURFACE))
            canvas.drawText("BANK TRANSFER DETAILS", PAD_X + 16f, y + 24f, textPaint(17f, COLOR_TEAL, bold = true))
            canvas.save()
            canvas.translate(PAD_X + 16f, y + 32f)
            bl.draw(canvas)
            canvas.restore()
            y = rect.bottom + 16f
        }

        verificationUrl?.takeIf { it.startsWith("https://") }?.let { drawQrBlock(canvas, it, totalHeight.toFloat() - 320f) }
        drawBottomFooter(canvas, profile, totalHeight.toFloat())

        val dir = File(context.cacheDir, "images").apply { mkdirs() }
        val safeNum = inv.invoiceNumber.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "${inv.id}" }
        val outFile = File(dir, "Alawala_Invoice_$safeNum.jpg")
        FileOutputStream(outFile).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        bitmap.recycle()
        logo?.recycle()
        outFile
        } finally {
            activeDesign.set(previousDesign)
        }
    }

    suspend fun generateQuotationJpg(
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

        val summaryLines = mutableListOf(
            "Subtotal" to Formatters.formatCurrency(q.subtotal, currency)
        )
        if (q.discount > 0.0) {
            summaryLines += "Discount" to "- ${Formatters.formatCurrency(q.discount, currency)}"
        }

        val itemLayouts = items.map { item ->
            val labelText = buildString {
                if (item.locationLabel.isNotBlank()) append("[${item.locationLabel}] ")
                append(item.description.ifBlank { "-" })
            }
            val descLayout = buildStaticLayout(labelText, textPaint(22f, COLOR_TEXT), 520)
            val compact = activeDesign.get()?.compact == true
            val rowH = maxOf(descLayout.height.toFloat(), if (compact) 26f else 32f) + if (compact) 18f else 28f
            Triple(item, descLayout, rowH)
        }

        val customerText = buildString {
            append(q.customerName.ifBlank { "Valued Customer" })
            if (q.customerContact.isNotBlank()) append("\nPhone: ${q.customerContact}")
            if (q.customerAddress.isNotBlank()) append("\nAddress: ${q.customerAddress}")
            if (q.projectName.isNotBlank()) append("\nProject: ${q.projectName}")
            if (q.projectLocation.isNotBlank()) append("\nLocation: ${q.projectLocation}")
        }
        val customerLayout = buildStaticLayout(customerText, textPaint(22f, COLOR_TEXT), 520)
        val infoBoxH = maxOf(customerLayout.height + 64f, 185f)

        val termsText = listOfNotNull(
            q.termsAndConditions.takeIf { it.isNotBlank() }?.let { "Terms: $it" },
            q.notes.takeIf { it.isNotBlank() }?.let { "Notes: $it" }
        ).joinToString("\n")
        val termsLayout = if (termsText.isNotBlank()) {
            buildStaticLayout(termsText, textPaint(20f, COLOR_MUTED), CONTENT_W.toInt() - 32)
        } else null

        val totalHeight = (205f +
            24f + infoBoxH +
            56f +
            itemLayouts.sumOf { it.third.toDouble() }.toFloat() +
            28f + (summaryLines.size * 38f) + 74f +
            (termsLayout?.let { it.height + 44f } ?: 0f) +
            96f
            ).toInt().coerceAtLeast(880) + if (verificationUrl.isNullOrBlank()) 0 else 260

        val bitmap = Bitmap.createBitmap(IMG_WIDTH, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val logo = loadLogoBitmap(profile.logoPath)
        var y = drawHeader(canvas, profile, logo, "QUOTATION")

        y += 24f
        val leftW = 550f
        val rightX = PAD_X + leftW + 20f
        val rightW = CONTENT_W - leftW - 20f
        canvas.drawRoundRect(RectF(PAD_X, y, PAD_X + leftW, y + infoBoxH), 14f, 14f, fillPaint(COLOR_SURFACE))
        canvas.drawRoundRect(RectF(PAD_X, y, PAD_X + leftW, y + infoBoxH), 14f, 14f, strokePaint(COLOR_BORDER, 2f))
        canvas.drawRoundRect(RectF(rightX, y, rightX + rightW, y + infoBoxH), 14f, 14f, fillPaint(COLOR_SURFACE))
        canvas.drawRoundRect(RectF(rightX, y, rightX + rightW, y + infoBoxH), 14f, 14f, strokePaint(COLOR_BORDER, 2f))

        canvas.drawText("QUOTATION FOR", PAD_X + 18f, y + 32f, textPaint(18f, COLOR_TEAL, bold = true))
        canvas.save()
        canvas.translate(PAD_X + 18f, y + 46f)
        customerLayout.draw(canvas)
        canvas.restore()

        var ry = y + 38f
        listOf(
            "Quote No" to q.quotationNumber.ifBlank { "-" },
            "Date" to Formatters.formatDate(q.quotationDateMillis),
            "Validity" to q.validityPeriod.ifBlank { "14 Days" }
        ).forEach { (k, v) ->
            canvas.drawText(k, rightX + 18f, ry, textPaint(20f, COLOR_MUTED))
            val vp = textPaint(22f, COLOR_NAVY, bold = true)
            canvas.drawText(v, rightX + rightW - 18f - vp.measureText(v), ry, vp)
            ry += 44f
        }
        y += infoBoxH + 24f

        canvas.drawRoundRect(RectF(PAD_X, y, PAD_X + CONTENT_W, y + 52f), 10f, 10f, fillPaint(COLOR_NAVY))
        val thPaint = textPaint(20f, Color.WHITE, bold = true)
        canvas.drawText("ITEM & LOCATION", PAD_X + 16f, y + 33f, thPaint)
        canvas.drawText("QTY", PAD_X + 640f - thPaint.measureText("QTY"), y + 33f, thPaint)
        canvas.drawText("UNIT", PAD_X + 805f - thPaint.measureText("UNIT"), y + 33f, thPaint)
        canvas.drawText("TOTAL", PAD_X + CONTENT_W - 16f - thPaint.measureText("TOTAL"), y + 33f, thPaint)
        y += 52f

        itemLayouts.forEachIndexed { idx, (item, layout, rowH) ->
            if (idx % 2 == 1) {
                canvas.drawRect(PAD_X, y, PAD_X + CONTENT_W, y + rowH, fillPaint(COLOR_SURFACE))
            }
            canvas.drawLine(PAD_X, y + rowH, PAD_X + CONTENT_W, y + rowH, strokePaint(COLOR_BORDER, 1.5f))
            canvas.save()
            canvas.translate(PAD_X + 16f, y + 14f)
            layout.draw(canvas)
            canvas.restore()

            val qtyStr = Formatters.formatQuantity(item.quantity) + item.unit.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
            val rateStr = Formatters.formatCurrency(item.unitPrice, "")
            val totalStr = Formatters.formatCurrency(item.lineTotal, "")
            val np = textPaint(20f, COLOR_TEXT)
            val bp = textPaint(21f, COLOR_NAVY, bold = true)
            canvas.drawText(qtyStr, PAD_X + 640f - np.measureText(qtyStr), y + 36f, np)
            canvas.drawText(rateStr, PAD_X + 805f - np.measureText(rateStr), y + 36f, np)
            canvas.drawText(totalStr, PAD_X + CONTENT_W - 16f - bp.measureText(totalStr), y + 36f, bp)
            y += rowH
        }

        y += 22f
        val totX = PAD_X + 430f
        val totW = CONTENT_W - 430f
        summaryLines.forEach { (label, value) ->
            canvas.drawText(label, totX, y + 24f, textPaint(22f, COLOR_MUTED))
            val vp = textPaint(22f, COLOR_TEXT, bold = true)
            canvas.drawText(value, totX + totW - vp.measureText(value), y + 24f, vp)
            y += 38f
        }
        y += 10f
        val balRect = RectF(totX - 16f, y, PAD_X + CONTENT_W, y + 60f)
        canvas.drawRoundRect(balRect, 12f, 12f, fillPaint(COLOR_NAVY))
        canvas.drawText("GRAND TOTAL", totX, y + 38f, textPaint(21f, Color.WHITE, bold = true))
        val grandStr = Formatters.formatCurrency(q.grandTotal, currency)
        val balPaint = textPaint(25f, COLOR_GOLD, bold = true)
        canvas.drawText(grandStr, PAD_X + CONTENT_W - 16f - balPaint.measureText(grandStr), y + 39f, balPaint)
        y = balRect.bottom + 20f

        termsLayout?.let { tl ->
            val rect = RectF(PAD_X, y, PAD_X + CONTENT_W, y + tl.height + 28f)
            canvas.drawRoundRect(rect, 10f, 10f, strokePaint(COLOR_BORDER, 1.5f))
            canvas.save()
            canvas.translate(PAD_X + 16f, y + 14f)
            tl.draw(canvas)
            canvas.restore()
        }

        verificationUrl?.takeIf { it.startsWith("https://") }?.let { drawQrBlock(canvas, it, totalHeight.toFloat() - 320f) }
        drawBottomFooter(canvas, profile, totalHeight.toFloat())

        val dir = File(context.cacheDir, "images").apply { mkdirs() }
        val safeNum = q.quotationNumber.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "${q.id}" }
        val outFile = File(dir, "Alawala_Quotation_$safeNum.jpg")
        FileOutputStream(outFile).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        bitmap.recycle()
        logo?.recycle()
        outFile
        } finally {
            activeDesign.set(previousDesign)
        }
    }

    suspend fun generatePurchaseOrderJpg(
        order: PurchaseOrderEntity,
        items: List<PurchaseOrderItemEntity>,
        profile: BusinessProfileEntity,
        verificationUrl: String? = null
    ): File = withContext(Dispatchers.IO) {
        val contentHeight = 520 + items.size.coerceAtMost(40) * 58
        val totalHeight = contentHeight + if (verificationUrl.isNullOrBlank()) 90 else 500
        val bitmap = Bitmap.createBitmap(IMG_WIDTH, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val logo = loadLogoBitmap(profile.logoPath)
        var y = drawHeader(canvas, profile, logo, "PURCHASE ORDER") + 34f
        canvas.drawText("Order No: ${order.orderNumber}", PAD_X, y + 28f, textPaint(25f, COLOR_NAVY, bold = true))
        canvas.drawText("Date: ${Formatters.formatDate(order.orderDateMillis)}", PAD_X + 520f, y + 28f, textPaint(20f, COLOR_TEXT))
        y += 64f
        canvas.drawText("Supplier: ${order.supplierName}", PAD_X, y + 26f, textPaint(22f, COLOR_TEXT, bold = true))
        canvas.drawText("Status: ${order.status.replace("_", " ")}", PAD_X + 650f, y + 26f, textPaint(20f, COLOR_TEAL, bold = true))
        y += 56f
        val headers = listOf("Item / Description", "Qty", "Unit Cost", "Total")
        val xs = floatArrayOf(PAD_X, PAD_X + 620f, PAD_X + 770f, PAD_X + 970f)
        canvas.drawRect(PAD_X, y, PAD_X + CONTENT_W, y + 44f, fillPaint(COLOR_NAVY))
        headers.forEachIndexed { index, label -> canvas.drawText(label, xs[index] + 10f, y + 29f, textPaint(18f, Color.WHITE, bold = true)) }
        y += 44f
        items.take(40).forEachIndexed { index, line ->
            val row = RectF(PAD_X, y, PAD_X + CONTENT_W, y + 54f)
            if (index % 2 == 0) canvas.drawRoundRect(row, 5f, 5f, fillPaint(COLOR_SURFACE))
            canvas.drawText(line.description.take(55), xs[0] + 10f, y + 33f, textPaint(18f, COLOR_TEXT))
            canvas.drawText(Formatters.formatQuantity(line.quantity), xs[1] + 10f, y + 33f, textPaint(18f, COLOR_TEXT))
            canvas.drawText(Formatters.formatCurrency(line.unitCost, order.currencyCode), xs[2] + 10f, y + 33f, textPaint(17f, COLOR_TEXT))
            canvas.drawText(Formatters.formatCurrency(line.lineTotal, order.currencyCode), xs[3] + 10f, y + 33f, textPaint(17f, COLOR_TEXT, bold = true))
            y += 58f
        }
        y += 20f
        val total = Formatters.formatCurrency(order.totalAmount, order.currencyCode)
        canvas.drawText("TOTAL: $total", PAD_X + CONTENT_W - 320f, y + 32f, textPaint(28f, COLOR_TEAL, bold = true))
        if (order.notes.isNotBlank()) canvas.drawText("Notes: ${order.notes.take(120)}", PAD_X, y + 75f, textPaint(17f, COLOR_MUTED))
        verificationUrl?.takeIf { it.startsWith("https://") }?.let { drawQrBlock(canvas, it, totalHeight.toFloat() - 250f) }
        drawBottomFooter(canvas, profile, totalHeight.toFloat())
        val dir = File(context.cacheDir, "images").apply { mkdirs() }
        val safeNum = order.orderNumber.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "${order.id}" }
        val outFile = File(dir, "BizFlow_Purchase_Order_$safeNum.jpg")
        FileOutputStream(outFile).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        bitmap.recycle()
        logo?.recycle()
        outFile
    }

    private fun drawQrBlock(canvas: Canvas, url: String, top: Float) {
        val qr = DocumentQrCode.createBitmap(url, 200)
        val x = IMG_WIDTH - PAD_X - 220f
        canvas.drawRoundRect(RectF(x - 12f, top - 8f, IMG_WIDTH - PAD_X + 12f, top + 232f), 12f, 12f, fillPaint(Color.WHITE))
        canvas.drawRoundRect(RectF(x - 12f, top - 8f, IMG_WIDTH - PAD_X + 12f, top + 232f), 12f, 12f, strokePaint(COLOR_BORDER, 2f))
        canvas.drawBitmap(qr, null, RectF(x, top, x + 200f, top + 200f), Paint(Paint.ANTI_ALIAS_FLAG))
        qr.recycle()
        val p = textPaint(15f, COLOR_MUTED, bold = true)
        val label = "SCAN TO VERIFY"
        canvas.drawText(label, x + (200f - p.measureText(label)) / 2f, top + 220f, p)
    }

    private fun drawHeader(
        canvas: Canvas,
        profile: BusinessProfileEntity,
        logo: Bitmap?,
        badgeText: String
    ): Float {
        val headerH = 198f
        val stripeHeight = when (activeDesign.get()?.template) { "minimal" -> 3f; "modern" -> 9f; else -> 7f }
        canvas.drawRect(0f, 0f, IMG_WIDTH.toFloat(), headerH, fillPaint(COLOR_NAVY))
        canvas.drawRect(0f, headerH, IMG_WIDTH.toFloat(), headerH + stripeHeight, fillPaint(COLOR_GOLD))

        var textX = PAD_X
        if (logo != null) {
            val bgRect = RectF(PAD_X, 34f, PAD_X + 128f, 162f)
            canvas.drawRoundRect(bgRect, 18f, 18f, fillPaint(Color.WHITE))
            val innerRect = RectF(PAD_X + 6f, 40f, PAD_X + 122f, 156f)
            canvas.drawBitmap(logo, null, innerRect, null)
            textX = PAD_X + 150f
        }

        canvas.drawText(
            profile.businessName.uppercase(),
            textX,
            68f,
            textPaint(34f, Color.WHITE, bold = true)
        )
        canvas.drawText(
            "Phone: ${profile.phone}   |   WhatsApp: ${profile.whatsapp}",
            textX,
            106f,
            textPaint(21f, Color.parseColor("#E2E8F0"))
        )
        canvas.drawText(
            "Email: ${profile.email}   |   Reg No: ${profile.registrationNumber}",
            textX,
            138f,
            textPaint(20f, Color.parseColor("#CBD5E1"))
        )
        canvas.drawText(
            "Gypsum Ceiling • Pantry Cupboards • Aluminium • Glass • i Panel • Interior",
            textX,
            168f,
            textPaint(17f, COLOR_GOLD, bold = true)
        )

        val badgePaint = textPaint(26f, COLOR_NAVY, bold = true)
        val badgeW = maxOf(190f, badgePaint.measureText(badgeText) + 48f)
        val badgeRect = RectF(IMG_WIDTH - PAD_X - badgeW, 38f, IMG_WIDTH - PAD_X, 92f)
        canvas.drawRoundRect(badgeRect, 12f, 12f, fillPaint(COLOR_GOLD))
        canvas.drawText(
            badgeText,
            badgeRect.centerX() - badgePaint.measureText(badgeText) / 2f,
            74f,
            badgePaint
        )

        return headerH + stripeHeight
    }

    private fun drawBottomFooter(canvas: Canvas, profile: BusinessProfileEntity, totalHeight: Float) {
        val footerY = totalHeight - 58f
        canvas.drawRect(0f, footerY, IMG_WIDTH.toFloat(), totalHeight, fillPaint(COLOR_NAVY))
        val msg = "Thank you for choosing ${profile.businessName}  •  Call / WhatsApp: ${profile.phone}"
        val p = textPaint(20f, Color.WHITE)
        canvas.drawText(msg, (IMG_WIDTH - p.measureText(msg)) / 2f, footerY + 36f, p)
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
            .setLineSpacing(4f, 1f)
            .build()
}
