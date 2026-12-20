package com.fintrack.app.domain

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

object Formatters {
    private val indonesianLocale: Locale = Locale.forLanguageTag("id-ID")
    private val shortDateFormatter = DateTimeFormatter.ofPattern("d MMM", indonesianLocale)
    private val fullDateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", indonesianLocale)
    private val monthLabelFormatter = DateTimeFormatter.ofPattern("MMM yyyy", indonesianLocale)
    private val fullMonthYearFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", indonesianLocale)

    fun formatIdr(amount: Long): String {
        val sign = if (amount < 0L) "-" else ""
        val digits = if (amount == Long.MIN_VALUE) {
            "9223372036854775808"
        } else {
            abs(amount).toString()
        }
        val grouped = buildString(digits.length + digits.length / 3) {
            for (i in digits.indices) {
                if (i > 0 && (digits.length - i) % 3 == 0) {
                    append('.')
                }
                append(digits[i])
            }
        }
        return "${sign}Rp$grouped"
    }

    fun formatCompactIdr(amount: Long): String {
        if (amount == 0L) return "0"
        val sign = if (amount < 0L) "-" else ""
        val absVal = abs(amount)
        return when {
            absVal >= 1_000_000_000L -> "$sign${formatCompactUnit(absVal, 1_000_000_000L, "M")}"
            absVal >= 1_000_000L -> "$sign${formatCompactUnit(absVal, 1_000_000L, "jt")}"
            absVal >= 1_000L -> "$sign${formatCompactUnit(absVal, 1_000L, "rb")}"
            else -> "$sign$absVal"
        }
    }

    private fun formatCompactUnit(value: Long, unit: Long, suffix: String): String {
        val whole = value / unit
        val tenth = ((value % unit) * 10L) / unit
        return if (tenth == 0L) "$whole$suffix" else "$whole,$tenth$suffix"
    }

    fun formatShortDate(isoDate: String): String =
        runCatching { LocalDate.parse(isoDate).format(shortDateFormatter) }
            .getOrDefault(isoDate)

    fun formatFullDate(isoDate: String): String =
        runCatching { LocalDate.parse(isoDate).format(fullDateFormatter) }
            .getOrDefault(isoDate)

    fun formatMonthLabel(yearMonth: String): String =
        runCatching { YearMonth.parse(yearMonth).format(monthLabelFormatter) }
            .getOrDefault(yearMonth)

    fun formatFullMonthYear(yearMonth: String): String =
        runCatching { YearMonth.parse(yearMonth).format(fullMonthYearFormatter) }
            .getOrDefault(yearMonth)
}
