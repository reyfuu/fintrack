package com.fintrack.app

import com.fintrack.app.domain.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormattersTest {

    @Test
    fun formatIdr_zero() {
        assertEquals("Rp0", Formatters.formatIdr(0L))
    }

    @Test
    fun formatIdr_standardPositive() {
        assertEquals("Rp1.500.000", Formatters.formatIdr(1_500_000L))
    }

    @Test
    fun formatIdr_negative() {
        assertEquals("-Rp50.000", Formatters.formatIdr(-50_000L))
    }

    @Test
    fun formatIdr_multiBillionWithoutOverflow() {
        assertEquals("Rp2.500.000.000", Formatters.formatIdr(2_500_000_000L))
    }

    @Test
    fun formatCompactIdr_scalesCorrectly() {
        assertEquals("0", Formatters.formatCompactIdr(0L))
        assertEquals("750", Formatters.formatCompactIdr(750L))
        assertEquals("500rb", Formatters.formatCompactIdr(500_000L))
        assertEquals("1,5jt", Formatters.formatCompactIdr(1_500_000L))
        assertEquals("2jt", Formatters.formatCompactIdr(2_000_000L))
        assertEquals("2M", Formatters.formatCompactIdr(2_000_000_000L))
        assertEquals("2,5M", Formatters.formatCompactIdr(2_500_000_000L))
    }

    @Test
    fun formatShortDate_validIsoDate() {
        val formatted = Formatters.formatShortDate("2026-10-03")
        assertTrue("Expected day 3 in '$formatted'", formatted.contains("3"))
        assertTrue("Expected Okt/Oct in '$formatted'", formatted.contains("Okt", ignoreCase = true) || formatted.contains("Oct", ignoreCase = true))
    }

    @Test
    fun formatFullDate_validIsoDate() {
        val formatted = Formatters.formatFullDate("2026-10-03")
        assertTrue("Expected 2026 in '$formatted'", formatted.contains("2026"))
        assertTrue("Expected 3 in '$formatted'", formatted.contains("3"))
    }

    @Test
    fun formatMonthLabel_validYearMonth() {
        val formatted = Formatters.formatMonthLabel("2026-10")
        assertTrue("Expected 26 or 2026 in '$formatted'", formatted.contains("26"))
    }

    @Test
    fun formatDates_malformedFallbackReturnsOriginal() {
        assertEquals("invalid-date", Formatters.formatShortDate("invalid-date"))
        assertEquals("invalid-date", Formatters.formatFullDate("invalid-date"))
        assertEquals("bad", Formatters.formatMonthLabel("bad"))
    }
}
