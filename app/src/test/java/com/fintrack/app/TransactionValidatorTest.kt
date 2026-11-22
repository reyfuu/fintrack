package com.fintrack.app

import com.fintrack.app.domain.TransactionValidator
import com.fintrack.app.domain.ValidationResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionValidatorTest {

    @Test
    fun validate_rejectsEmptyAmount() {
        val result = TransactionValidator.validate("", "Makanan", "2026-10-03", "")
        assertTrue(result is ValidationResult.Invalid)
    }

    @Test
    fun validate_rejectsZeroAndNegativeAmount() {
        assertTrue(TransactionValidator.validate("0", "Makanan", "2026-10-03", "") is ValidationResult.Invalid)
        assertTrue(TransactionValidator.validate("-10000", "Makanan", "2026-10-03", "") is ValidationResult.Invalid)
    }

    @Test
    fun validate_rejectsNonNumericAndOverflowAmount() {
        assertTrue(TransactionValidator.validate("12abc", "Makanan", "2026-10-03", "") is ValidationResult.Invalid)
        assertTrue(TransactionValidator.validate("99999999999999999999999", "Makanan", "2026-10-03", "") is ValidationResult.Invalid)
    }

    @Test
    fun validate_rejectsBlankCategory() {
        assertTrue(TransactionValidator.validate("25000", "", "2026-10-03", "") is ValidationResult.Invalid)
        assertTrue(TransactionValidator.validate("25000", "   ", "2026-10-03", "") is ValidationResult.Invalid)
    }

    @Test
    fun validate_rejectsInvalidDates() {
        assertTrue(TransactionValidator.validate("25000", "Makanan", "2026-02-30", "") is ValidationResult.Invalid)
        assertTrue(TransactionValidator.validate("25000", "Makanan", "not-a-date", "") is ValidationResult.Invalid)
    }

    @Test
    fun validate_acceptsValidInputAndTrimsFields() {
        val result = TransactionValidator.validate(" 150000 ", " Makanan ", "2026-10-03", "  Makan siang  ")
        assertEquals(
            ValidationResult.Valid(
                amount = 150_000L,
                category = "Makanan",
                date = "2026-10-03",
                description = "Makan siang"
            ),
            result
        )
    }
}
