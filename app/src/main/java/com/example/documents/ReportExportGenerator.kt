package com.example.documents

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.example.data.local.BusinessProfileEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object ReportExportFormatter {
    fun toCsv(report: ReportPdfSection): String = buildString {
        appendLine((listOf(report.title, report.dateRangeLabel) + report.summaryMetrics.flatMap { listOf(it.first, it.second) })
            .joinToString(",") { csvCell(it) })
        appendLine(report.columnHeaders.joinToString(",") { csvCell(it) })
        report.rows.forEach { row ->
            appendLine(row.joinToString(",") { csvCell(it) })
        }
    }

    private fun csvCell(value: String): String =
        "\"" + value.replace("\"", "\"\"") + "\""
}

class ReportExportGenerator(private val context: Context) {
    suspend fun generateReportJpg(
        report: ReportPdfSection,
        profile: BusinessProfileEntity,
        design: DocumentDesign = DocumentDesign.Default
    ): File = withContext(Dispatchers.IO) {
        val width = 1600
        val pad = 64f
        val rowHeight = if (design.compact) 46f else 54f
        val maxRows = 550
        val visibleRows = report.rows.take(maxRows)
        val truncated = report.rows.size > maxRows
        val headerHeight = 430f
        val height = (headerHeight + visibleRows.size * rowHeight + if (truncated) 90f else 40f)
            .toInt().coerceAtMost(32700)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val navy = design.headerColor
        val teal = design.accentColor
        val muted = Color.rgb(71, 84, 103)
        val pale = design.surfaceColor
        val border = Color.rgb(208, 213, 221)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy; textSize = 42f * design.fontScale; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = muted; textSize = 24f * design.fontScale }
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 21f * design.fontScale; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(16, 24, 40); textSize = 20f * design.fontScale }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy; textSize = 23f * design.fontScale; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val headerRadius = when (design.template) { "minimal" -> 4f; "modern" -> 30f; else -> 20f }
        canvas.drawRoundRect(RectF(pad, 42f, width - pad, 150f), headerRadius, headerRadius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = navy })
        val businessPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 28f * design.fontScale; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(profile.businessName.take(54), pad + 26f, 88f, businessPaint)
        canvas.drawText("BUSINESS REPORT", pad + 26f, 126f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.LTGRAY; textSize = 20f * design.fontScale })
        canvas.drawText(report.title.take(64), pad, 210f, titlePaint)
        canvas.drawText("Period: ${report.dateRangeLabel}", pad, 252f, bodyPaint)

        var y = 278f
        val metricCount = report.summaryMetrics.size.coerceAtMost(4)
        if (metricCount > 0) {
            val gap = 14f
            val cardWidth = (width - 2 * pad - (metricCount - 1) * gap) / metricCount
            report.summaryMetrics.take(metricCount).forEachIndexed { index, metric ->
                val left = pad + index * (cardWidth + gap)
                canvas.drawRoundRect(RectF(left, y, left + cardWidth, y + 78f), 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pale })
                canvas.drawRoundRect(RectF(left, y, left + cardWidth, y + 78f), 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = border; style = Paint.Style.STROKE; strokeWidth = 2f
                })
                canvas.drawText(metric.first.take(35), left + 16f, y + 30f, bodyPaint)
                canvas.drawText(metric.second.take(34), left + 16f, y + 61f, boldPaint)
            }
            y += 100f
        } else {
            y += 18f
        }

        val columnCount = report.columnHeaders.size.coerceAtLeast(1)
        val colWidth = (width - 2 * pad) / columnCount
        canvas.drawRoundRect(RectF(pad, y, width - pad, y + 48f), 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = teal })
        report.columnHeaders.forEachIndexed { index, label ->
            canvas.drawText(label.take(22), pad + index * colWidth + 12f, y + 31f, headerPaint)
        }
        y += 48f

        visibleRows.forEachIndexed { rowIndex, row ->
            if (rowIndex % 2 == 0) {
                canvas.drawRect(pad, y, width - pad, y + rowHeight, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pale })
            }
            row.take(columnCount).forEachIndexed { index, value ->
                canvas.drawText(value.take(32), pad + index * colWidth + 12f, y + 34f, cellPaint)
            }
            canvas.drawLine(pad, y + rowHeight, width - pad, y + rowHeight, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = border; strokeWidth = 1.5f
            })
            y += rowHeight
        }
        if (truncated) {
            canvas.drawText("JPG preview shows first $maxRows rows. Export PDF or CSV for the complete report.", pad, y + 44f, bodyPaint)
        } else if (visibleRows.isEmpty()) {
            canvas.drawText("No records found for the selected period.", pad, y + 44f, bodyPaint)
        }

        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val safeName = report.title.replace(Regex("[^A-Za-z0-9_-]"), "_").take(60).ifBlank { "Business_Report" }
        val file = File(dir, "${safeName}_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 94, it) }
        bitmap.recycle()
        file
    }

    suspend fun generateReportCsv(report: ReportPdfSection): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val safeName = report.title.replace(Regex("[^A-Za-z0-9_-]"), "_").take(60).ifBlank { "Business_Report" }
        val file = File(dir, "${safeName}_${System.currentTimeMillis()}.csv")
        file.writeText(ReportExportFormatter.toCsv(report), Charsets.UTF_8)
        file
    }
}
