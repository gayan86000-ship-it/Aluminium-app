package com.example.documents

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import com.example.data.local.BusinessProfileEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Creates a shareable JPG report using only the selected business profile and supplied report rows. */
class ReportImageGenerator(private val context: Context) {
    suspend fun generate(section: ReportPdfSection, profile: BusinessProfileEntity): File =
        withContext(Dispatchers.IO) {
            val width = 1080
            val pad = 56f
            val contentWidth = width - pad * 2
            val rowHeight = 76f
            val summaryHeight = 54f + section.summaryMetrics.size * 54f
            val tableHeight = 80f + section.rows.size * rowHeight
            val height = (pad * 2 + 260f + summaryHeight + tableHeight + 80f).toInt().coerceAtLeast(900)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)

            val navy = Color.rgb(15, 39, 68)
            val teal = Color.rgb(13, 124, 123)
            val muted = Color.rgb(71, 84, 103)
            val border = Color.rgb(220, 225, 232)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = navy; textSize = 42f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
            var y = pad + 54f
            canvas.drawText(profile.businessName.ifBlank { "Business Report" }, pad, y, paint)
            paint.textSize = 25f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            paint.color = muted
            y += 46f
            val contact = listOf(profile.phone, profile.email, profile.address).filter { it.isNotBlank() }.joinToString("  |  ")
            if (contact.isNotBlank()) { canvas.drawText(contact.take(90), pad, y, paint); y += 42f }
            paint.color = teal
            paint.textSize = 34f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText(section.title, pad, y + 4f, paint)
            y += 48f
            paint.color = muted
            paint.textSize = 22f
            paint.typeface = Typeface.DEFAULT
            canvas.drawText(section.dateRangeLabel, pad, y, paint)
            y += 42f
            canvas.drawLine(pad, y, width - pad, y, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = border; strokeWidth = 2f })
            y += 30f

            paint.color = navy
            paint.textSize = 24f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText("SUMMARY", pad, y, paint)
            y += 38f
            paint.textSize = 22f
            section.summaryMetrics.forEach { (label, value) ->
                paint.typeface = Typeface.DEFAULT
                paint.color = muted
                canvas.drawText(label.take(42), pad, y, paint)
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                paint.color = navy
                val valueWidth = paint.measureText(value)
                canvas.drawText(value, width - pad - valueWidth, y, paint)
                y += 48f
            }
            y += 20f

            val columns = section.columnHeaders
            if (columns.isNotEmpty()) {
                val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; textSize = 20f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val headerTop = y
                canvas.drawRoundRect(pad, headerTop - 30f, width - pad, headerTop + 32f, 10f, 10f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = navy })
                val colWidth = contentWidth / columns.size
                columns.forEachIndexed { index, title ->
                    canvas.drawText(title.take(22), pad + index * colWidth + 12f, headerTop + 10f, headerPaint)
                }
                y += 72f
                val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = navy; textSize = 19f }
                section.rows.forEachIndexed { rowIndex, row ->
                    if (rowIndex % 2 == 0) {
                        canvas.drawRect(pad, y - 34f, width - pad, y + 30f,
                            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(246, 248, 251) })
                    }
                    row.take(columns.size).forEachIndexed { index, value ->
                        canvas.drawText(value.replace("\n", " ").take(26), pad + index * colWidth + 12f, y + 4f, cellPaint)
                    }
                    canvas.drawLine(pad, y + 32f, width - pad, y + 32f,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = border; strokeWidth = 1f })
                    y += rowHeight
                }
            }
            paint.color = muted
            paint.textSize = 18f
            canvas.drawText("Generated " + SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date()), pad, height - 34f, paint)

            val safeName = section.title.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "report" }
            val file = File(context.cacheDir, safeName + "-" + System.currentTimeMillis() + ".jpg")
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 94, it) }
            bitmap.recycle()
            file
        }
}
