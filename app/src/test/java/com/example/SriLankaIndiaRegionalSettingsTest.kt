package com.example

import com.example.data.local.SUPPORTED_APP_LANGUAGES
import com.example.util.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SriLankaIndiaRegionalSettingsTest {
    @Test
    fun onlySinhalaEnglishAndTamilAreSupported() {
        assertEquals(setOf("en", "si", "ta"), SUPPORTED_APP_LANGUAGES)
    }

    @Test
    fun onlyUsdLkrAndInrAreSupported() {
        assertEquals(setOf("USD", "LKR", "INR"), Formatters.supportedCurrencyCodes)
    }

    @Test
    fun formatsUsdLkrAndIndianRupeeWithExpectedSymbolsAndGrouping() {
        assertEquals("$ 1,234,567.89", Formatters.formatCurrency(1_234_567.89, "USD"))
        assertEquals("LKR 1,234,567.89", Formatters.formatCurrency(1_234_567.89, "LKR"))
        assertEquals("₹ 12,34,567.89", Formatters.formatCurrency(1_234_567.89, "INR"))
    }

    @Test
    fun unsupportedLegacyCurrencyFallsBackToLkr() {
        assertEquals("LKR", Formatters.normalizeCurrencyCode("EUR"))
        assertTrue(Formatters.supportedCurrencyCodes.contains(Formatters.normalizeCurrencyCode("inr")))
    }
}
