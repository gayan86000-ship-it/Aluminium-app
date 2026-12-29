package com.example

import com.example.documents.ReportExportFormatter
import com.example.documents.ReportPdfSection
import org.junit.Assert.assertEquals
import org.junit.Test

class ReportExportFormatterTest {
    @Test
    fun `csv export quotes cells and escapes embedded quotes and commas`() {
        val report = ReportPdfSection(
            title = "Income, Monthly",
            dateRangeLabel = "01/12/2026 to 29/12/2026",
            summaryMetrics = listOf("Total Income" to "LKR 125,000.00"),
            columnHeaders = listOf("Description", "Amount"),
            columnWeights = listOf(1f, 1f),
            rows = listOf(listOf("Pantry, kitchen \"premium\"", "LKR 125,000.00"))
        )

        assertEquals(
            "\"Income, Monthly\",\"01/12/2026 to 29/12/2026\",\"Total Income\",\"LKR 125,000.00\"\n" +
                "\"Description\",\"Amount\"\n" +
                "\"Pantry, kitchen \"\"premium\"\"",\"LKR 125,000.00\"\n",
            ReportExportFormatter.toCsv(report)
        )
    }
}
