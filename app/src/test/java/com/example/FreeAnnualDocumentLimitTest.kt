package com.example

import com.example.data.repository.calendarYearBounds
import com.example.data.repository.isFreeAnnualDocumentLimitReached
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FreeAnnualDocumentLimitTest {
    @Test
    fun freePlanLimitAllowsTwentyDocumentsAndBlocksTheTwentyFirst() {
        assertFalse(isFreeAnnualDocumentLimitReached(19))
        assertTrue(isFreeAnnualDocumentLimitReached(20))
        assertTrue(isFreeAnnualDocumentLimitReached(21))
    }

    @Test
    fun calendarYearBoundsUseLocalJanuaryFirstToNextJanuaryFirst() {
        val input = Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.JULY, 15, 12, 30, 0)
        }.timeInMillis

        val (startMillis, endMillis) = calendarYearBounds(input)
        val start = Calendar.getInstance().apply { timeInMillis = startMillis }
        val end = Calendar.getInstance().apply { timeInMillis = endMillis }

        assertEquals(2026, start.get(Calendar.YEAR))
        assertEquals(Calendar.JANUARY, start.get(Calendar.MONTH))
        assertEquals(1, start.get(Calendar.DAY_OF_MONTH))
        assertEquals(0, start.get(Calendar.HOUR_OF_DAY))
        assertEquals(2027, end.get(Calendar.YEAR))
        assertEquals(Calendar.JANUARY, end.get(Calendar.MONTH))
        assertEquals(1, end.get(Calendar.DAY_OF_MONTH))
    }
}
