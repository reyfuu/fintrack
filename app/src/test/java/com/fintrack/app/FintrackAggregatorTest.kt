package com.fintrack.app

import com.fintrack.app.domain.Categories
import com.fintrack.app.domain.FintrackAggregator
import com.fintrack.app.domain.HistoryFilter
import com.fintrack.app.domain.Transaction
import com.fintrack.app.domain.TransactionType
import com.fintrack.app.domain.Wallet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FintrackAggregatorTest {

    private fun tx(
        id: Long = 1L,
        type: TransactionType = TransactionType.EXPENSE,
        amount: Long = 10_000L,
        category: String = "Makanan",
        date: String = "2026-10-03",
        description: String = "",
        wallet: Wallet = Wallet.CASH
    ) = Transaction(
        id = id,
        type = type,
        amount = amount,
        category = category,
        date = date,
        description = description,
        wallet = wallet
    )

    @Test
    fun emptyList_returnsZeroedSummariesAndEmptyCollections() {
        val summary = FintrackAggregator.computeSummary(emptyList())
        assertEquals(0L, summary.totalIncome)
        assertEquals(0L, summary.totalExpense)
        assertEquals(0L, summary.balance)

        val wallets = FintrackAggregator.computeWalletSummary(emptyList())
        assertEquals(0L, wallets.cash.balance)
        assertEquals(0L, wallets.digital.balance)

        assertTrue(FintrackAggregator.computeMonthlySummary(emptyList()).isEmpty())
        assertTrue(FintrackAggregator.computeCategoryBreakdown(emptyList()).isEmpty())
    }

    @Test
    fun incomeOnly_producesEmptyExpenseCategoryBreakdown() {
        val list = listOf(tx(type = TransactionType.INCOME, amount = 5_000_000L, category = "Gaji"))
        assertTrue(FintrackAggregator.computeCategoryBreakdown(list).isEmpty())
    }

    @Test
    fun multiBillionAmounts_aggregateWithoutOverflow() {
        val list = listOf(
            tx(id = 1, type = TransactionType.INCOME, amount = 2_500_000_000L, category = "Investasi", wallet = Wallet.DIGITAL),
            tx(id = 2, type = TransactionType.INCOME, amount = 1_500_000_000L, category = "Bonus", wallet = Wallet.CASH),
            tx(id = 3, type = TransactionType.EXPENSE, amount = 500_000_000L, category = "Belanja", wallet = Wallet.DIGITAL)
        )
        val summary = FintrackAggregator.computeSummary(list)
        assertEquals(4_000_000_000L, summary.totalIncome)
        assertEquals(500_000_000L, summary.totalExpense)
        assertEquals(3_500_000_000L, summary.balance)
    }

    @Test
    fun walletSummary_splitsCashAndDigitalIndependently() {
        val list = listOf(
            tx(id = 1, type = TransactionType.INCOME, amount = 1_000_000L, wallet = Wallet.CASH),
            tx(id = 2, type = TransactionType.EXPENSE, amount = 250_000L, wallet = Wallet.CASH),
            tx(id = 3, type = TransactionType.INCOME, amount = 2_000_000L, wallet = Wallet.DIGITAL),
            tx(id = 4, type = TransactionType.EXPENSE, amount = 750_000L, wallet = Wallet.DIGITAL)
        )
        val wallets = FintrackAggregator.computeWalletSummary(list)
        assertEquals(750_000L, wallets.cash.balance)
        assertEquals(1_000_000L, wallets.cash.totalIncome)
        assertEquals(250_000L, wallets.cash.totalExpense)
        assertEquals(1_250_000L, wallets.digital.balance)
        assertEquals(2_000_000L, wallets.digital.totalIncome)
        assertEquals(750_000L, wallets.digital.totalExpense)
    }

    @Test
    fun monthlySummary_takesLatest12MonthsSortedAscending() {
        val months = listOf(
            "2025-09", "2025-10", "2025-11", "2025-12",
            "2026-01", "2026-02", "2026-03", "2026-04",
            "2026-05", "2026-06", "2026-07", "2026-08",
            "2026-09", "2026-10"
        )
        val list = months.mapIndexed { idx, ym ->
            tx(id = idx.toLong(), type = TransactionType.INCOME, amount = 100_000L, date = "$ym-15")
        }
        val result = FintrackAggregator.computeMonthlySummary(list)
        assertEquals(12, result.size)
        assertEquals("2025-11", result.first().month)
        assertEquals("2026-10", result.last().month)
    }

    @Test
    fun categoryBreakdown_sortedDescendingWithAccuratePercentages() {
        val list = listOf(
            tx(id = 1, type = TransactionType.EXPENSE, amount = 100_000L, category = "Transportasi"),
            tx(id = 2, type = TransactionType.EXPENSE, amount = 300_000L, category = "Makanan"),
            tx(id = 3, type = TransactionType.EXPENSE, amount = 100_000L, category = "Makanan"),
            tx(id = 4, type = TransactionType.INCOME, amount = 5_000_000L, category = "Gaji")
        )
        val breakdown = FintrackAggregator.computeCategoryBreakdown(list)
        assertEquals(2, breakdown.size)
        assertEquals("Makanan", breakdown[0].name)
        assertEquals(400_000L, breakdown[0].amount)
        assertEquals(80f, breakdown[0].percentage, 0.01f)
        assertEquals("Transportasi", breakdown[1].name)
        assertEquals(100_000L, breakdown[1].amount)
        assertEquals(20f, breakdown[1].percentage, 0.01f)
    }

    @Test
    fun filterTransactions_appliesTypeWalletCategoryAndCaseInsensitiveQuery() {
        val list = listOf(
            tx(id = 1, type = TransactionType.EXPENSE, category = "Makanan", description = "Kopi Susu", wallet = Wallet.DIGITAL),
            tx(id = 2, type = TransactionType.EXPENSE, category = "Makanan", description = "Nasi Goreng", wallet = Wallet.CASH),
            tx(id = 3, type = TransactionType.INCOME, category = "Gaji", description = "Kopi bonus", wallet = Wallet.DIGITAL)
        )
        val filtered = FintrackAggregator.filterTransactions(
            list,
            HistoryFilter(
                type = TransactionType.EXPENSE,
                wallet = Wallet.DIGITAL,
                category = "Makanan",
                query = "kopi"
            )
        )
        assertEquals(1, filtered.size)
        assertEquals(1L, filtered.first().id)
    }

    @Test
    fun categories_sanitizeForTypeClearsIncompatibleCategory() {
        assertEquals("", Categories.sanitizeForType("Makanan", TransactionType.INCOME))
        assertEquals("Gaji", Categories.sanitizeForType("Gaji", TransactionType.INCOME))
        assertEquals("Lainnya", Categories.sanitizeForType("Lainnya", TransactionType.EXPENSE))
    }
}
