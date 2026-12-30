package com.example

import com.example.ui.screens.reportExportAccess
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportExportAccessTest {
    @Test
    fun freePlanCanExportPdfButNotJpgOrCsv() {
        val access = reportExportAccess(canExportAdvanced = false)

        assertTrue(access.pdf)
        assertFalse(access.jpg)
        assertFalse(access.csv)
    }

    @Test
    fun premiumPlanCanExportAllSupportedReportFormats() {
        val access = reportExportAccess(canExportAdvanced = true)

        assertTrue(access.pdf)
        assertTrue(access.jpg)
        assertTrue(access.csv)
    }
}
