package com.example

import com.example.documents.DocumentDesign
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentDesignTest {
    @Test
    fun designRoundTripsWithoutLosingSelectedOptions() {
        val design = DocumentDesign(
            template = "modern",
            headerColor = 0xFF173B70.toInt(),
            accentColor = 0xFF2878C8.toInt(),
            surfaceColor = 0xFFF5F7FA.toInt(),
            fontScale = 1.15f,
            compact = true
        )

        assertEquals(design, DocumentDesign.decode(design.encode()))
    }

    @Test
    fun invalidOrUnknownStoredDesignFallsBackToDefault() {
        assertEquals(DocumentDesign.Default, DocumentDesign.decode(null))
        assertEquals(DocumentDesign.Default, DocumentDesign.decode("broken|value"))
        val pale = DocumentDesign(headerColor = 0xFFEFEFEF.toInt(), accentColor = 0xFFDDEEFF.toInt())
        assertEquals(DocumentDesign.Default, DocumentDesign.decode(pale.encode()))
    }

    @Test
    fun darkPresetColorsRemainReadableWithWhiteText() {
        val presets = listOf(
            DocumentDesign.Default,
            DocumentDesign(template = "modern", headerColor = 0xFF173B70.toInt(), accentColor = 0xFF2878C8.toInt()),
            DocumentDesign(template = "minimal", headerColor = 0xFF174D3C.toInt(), accentColor = 0xFF237347.toInt()),
            DocumentDesign(template = "classic", headerColor = 0xFF64243A.toInt(), accentColor = 0xFFB34A65.toInt()),
            DocumentDesign(template = "modern", headerColor = 0xFF292D32.toInt(), accentColor = 0xFF6B7280.toInt())
        )
        assertTrue(presets.all { it.hasReadableContrast() })
    }

    @Test
    fun darkDocumentSurfaceIsRejectedForDarkBodyText() {
        val unreadableSurface = DocumentDesign(surfaceColor = 0xFF202020.toInt())
        assertFalse(unreadableSurface.hasReadableContrast())
        assertEquals(DocumentDesign.Default, DocumentDesign.decode(unreadableSurface.encode()))
    }

    @Test
    fun paleColorsAreRejectedForWhiteDocumentText() {
        val lowContrast = DocumentDesign(
            headerColor = 0xFFEFEFEF.toInt(),
            accentColor = 0xFFDDEEFF.toInt()
        )
        assertFalse(lowContrast.hasReadableContrast())
    }
}
