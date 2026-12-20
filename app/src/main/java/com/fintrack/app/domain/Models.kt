package com.fintrack.app.domain

enum class TransactionType(val dbValue: String, val label: String) {
    INCOME("income", "Pemasukan"),
    EXPENSE("expense", "Pengeluaran"),
    /** Pindah saldo antar dompet: [Transaction.wallet] asal, [Wallet.other] tujuan. */
    TRANSFER("transfer", "Transfer");

    companion object {
        fun fromDb(value: String): TransactionType =
            entries.firstOrNull { it.dbValue.equals(value, ignoreCase = true) } ?: EXPENSE
    }
}

enum class Wallet(val dbValue: String, val label: String, val title: String, val subtitle: String) {
    CASH("cash", "Cash", "Dompet Biasa", "Cash / Tunai"),
    DIGITAL("digital", "Digital", "Dompet Digital", "E-Wallet / QRIS");

    val other: Wallet get() = if (this == CASH) DIGITAL else CASH

    companion object {
        fun fromDb(value: String): Wallet =
            entries.firstOrNull { it.dbValue.equals(value, ignoreCase = true) } ?: CASH
    }
}

object Categories {
    val income: List<String> = listOf("Gaji", "Freelance", "Investasi", "Bonus", "Lainnya")
    val expense: List<String> = listOf(
        "Makanan",
        "Transportasi",
        "Utilitas",
        "Hiburan",
        "Belanja",
        "Kesehatan",
        "Lainnya"
    )

    fun forType(type: TransactionType): List<String> =
        when (type) {
            TransactionType.INCOME -> income
            TransactionType.EXPENSE -> expense
            TransactionType.TRANSFER -> listOf(TransactionType.TRANSFER.label)
        }

    fun sanitizeForType(category: String, type: TransactionType): String =
        if (category in forType(type)) category else ""
}

data class Transaction(
    val id: Long = 0L,
    val type: TransactionType,
    val amount: Long,
    val category: String,
    /** Plain ISO calendar date 'YYYY-MM-DD'. */
    val date: String,
    val description: String = "",
    val wallet: Wallet = Wallet.CASH,
    val createdAt: Long = 0L
)

data class Summary(
    val totalIncome: Long = 0L,
    val totalExpense: Long = 0L,
    val balance: Long = 0L
)

data class WalletSummary(
    val cash: Summary = Summary(),
    val digital: Summary = Summary()
)

data class MonthlySummary(
    /** 'YYYY-MM' */
    val month: String,
    val income: Long,
    val expense: Long,
    val balance: Long
)

data class WeeklySummary(
    val weekLabel: String,
    val startDate: String,
    val endDate: String,
    val income: Long,
    val expense: Long,
    val balance: Long
)

data class CategoryBreakdown(
    val name: String,
    val amount: Long,
    val percentage: Float
)

enum class HistorySortOrder(val label: String) {
    ENTRY_DATE("Tanggal Masuk"),
    TRANSACTION_DATE("Tanggal Nota")
}

data class HistoryFilter(
    val type: TransactionType? = null,
    val wallet: Wallet? = null,
    val category: String? = null,
    val query: String = "",
    val sortOrder: HistorySortOrder = HistorySortOrder.ENTRY_DATE
)
