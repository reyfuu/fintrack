package com.fintrack.app.domain

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

sealed interface ValidationResult {
    data class Valid(
        val amount: Long,
        val category: String,
        val date: String,
        val description: String
    ) : ValidationResult

    data class Invalid(val message: String) : ValidationResult
}

object TransactionValidator {
    private val strictIsoDate: DateTimeFormatter =
        DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT)

    fun validate(
        amountInput: String,
        category: String,
        date: String,
        description: String
    ): ValidationResult {
        val trimmedAmount = amountInput.trim()
        val parsedAmount = trimmedAmount.toLongOrNull()
            ?: return ValidationResult.Invalid("Jumlah harus berupa angka bulat yang valid.")
        if (parsedAmount <= 0L) {
            return ValidationResult.Invalid("Jumlah transaksi harus lebih dari 0.")
        }

        val trimmedCategory = category.trim()
        if (trimmedCategory.isEmpty()) {
            return ValidationResult.Invalid("Pilih kategori transaksi terlebih dahulu.")
        }

        val trimmedDate = date.trim()
        val validDate = runCatching { LocalDate.parse(trimmedDate, strictIsoDate) }.isSuccess
        if (!validDate) {
            return ValidationResult.Invalid("Format tanggal tidak valid (gunakan YYYY-MM-DD).")
        }

        return ValidationResult.Valid(
            amount = parsedAmount,
            category = trimmedCategory,
            date = trimmedDate,
            description = description.trim()
        )
    }
}
