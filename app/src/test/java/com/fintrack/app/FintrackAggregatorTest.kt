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

    @Test
    fun filterByPeriod_filtersByYearAndMonthAccurately() {
        val list = listOf(
            tx(id = 1, type = TransactionType.EXPENSE, amount = 100_000L, date = "2025-12-05"),
            tx(id = 2, type = TransactionType.EXPENSE, amount = 250_000L, date = "2025-06-15"),
            tx(id = 3, type = TransactionType.EXPENSE, amount = 400_000L, date = "2026-12-10"),
            tx(id = 4, type = TransactionType.INCOME, amount = 1_000_000L, date = "2026-11-01")
        )

        assertEquals(listOf(2026, 2025), FintrackAggregator.availableYears(list))

        val year2025 = FintrackAggregator.filterByPeriod(list, year = 2025, month = null)
        assertEquals(2, year2025.size)
        assertEquals(350_000L, FintrackAggregator.computeSummary(year2025).totalExpense)

        val decemberAll = FintrackAggregator.filterByPeriod(list, year = null, month = 12)
        assertEquals(2, decemberAll.size)
        assertEquals(500_000L, FintrackAggregator.computeSummary(decemberAll).totalExpense)

        val december2026 = FintrackAggregator.filterByPeriod(list, year = 2026, month = 12)
        assertEquals(1, december2026.size)
        assertEquals(400_000L, FintrackAggregator.computeSummary(december2026).totalExpense)
    }

    @Test
    fun computeWeeklySummary_groupsTransactionsByMondayToSundayWeek() {
        val list = listOf(
            // Week 1: Mon 2026-12-07 .. Sun 2026-12-13
            tx(id = 1, type = TransactionType.EXPENSE, amount = 50_000L, date = "2026-12-07"),
            tx(id = 2, type = TransactionType.EXPENSE, amount = 75_000L, date = "2026-12-12"),
            tx(id = 3, type = TransactionType.INCOME, amount = 300_000L, date = "2026-12-10"),
            // Week 2: Mon 2026-11-30 .. Sun 2026-12-06
            tx(id = 4, type = TransactionType.EXPENSE, amount = 120_000L, date = "2026-12-02")
        )
        val weeks = FintrackAggregator.computeWeeklySummary(list)
        assertEquals(2, weeks.size)
        // Newest week first
        assertEquals("2026-12-07", weeks[0].startDate)
        assertEquals("2026-12-13", weeks[0].endDate)
        assertEquals(300_000L, weeks[0].income)
        assertEquals(125_000L, weeks[0].expense)
        assertEquals(175_000L, weeks[0].balance)

        assertEquals("2026-11-30", weeks[1].startDate)
        assertEquals("2026-12-06", weeks[1].endDate)
        assertEquals(0L, weeks[1].income)
        assertEquals(120_000L, weeks[1].expense)
        assertEquals(-120_000L, weeks[1].balance)
    }

    @Test
    fun filterTransactions_sortsByEntryDateDescendingByDefault() {
        val olderEntryDec = tx(
            id = 1,
            type = TransactionType.EXPENSE,
            amount = 50_000L,
            date = "2026-12-10"
        ).copy(createdAt = 1_000L)
        val newerEntryNov = tx(
            id = 2,
            type = TransactionType.EXPENSE,
            amount = 18_900L,
            date = "2026-11-18"
        ).copy(createdAt = 2_000L)

        val defaultSorted = FintrackAggregator.filterTransactions(
            listOf(olderEntryDec, newerEntryNov),
            com.fintrack.app.domain.HistoryFilter()
        )
        assertEquals(2L, defaultSorted.first().id)

        val txDateSorted = FintrackAggregator.filterTransactions(
            listOf(olderEntryDec, newerEntryNov),
            com.fintrack.app.domain.HistoryFilter(
                sortOrder = com.fintrack.app.domain.HistorySortOrder.TRANSACTION_DATE
            )
        )
        assertEquals(1L, txDateSorted.first().id)
    }

    @Test
    fun transfer_movesBalanceBetweenWalletsWithoutCountingAsIncomeOrExpense() {
        fun tx(wallet: com.fintrack.app.domain.Wallet, amount: Long) = com.fintrack.app.domain.Transaction(
            type = com.fintrack.app.domain.TransactionType.TRANSFER,
            amount = amount,
            category = "Transfer",
            date = "2026-12-01",
            wallet = wallet
        )
        val list = listOf(
            tx(com.fintrack.app.domain.Wallet.CASH, 100L),
            tx(com.fintrack.app.domain.Wallet.DIGITAL, 30L)
        )

        val wallets = com.fintrack.app.domain.FintrackAggregator.computeWalletSummary(list)
        org.junit.Assert.assertEquals(-70L, wallets.cash.balance)
        org.junit.Assert.assertEquals(70L, wallets.digital.balance)
        org.junit.Assert.assertEquals(
            com.fintrack.app.domain.Summary(),
            com.fintrack.app.domain.FintrackAggregator.computeSummary(list)
        )
        org.junit.Assert.assertTrue(
            com.fintrack.app.domain.FintrackAggregator.computeMonthlySummary(list).isEmpty()
        )
    }
}
