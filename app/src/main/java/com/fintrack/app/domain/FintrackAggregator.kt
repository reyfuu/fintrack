package com.fintrack.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

object FintrackAggregator {

    fun computeSummary(transactions: List<Transaction>): Summary {
        var totalIncome = 0L
        var totalExpense = 0L
        for (tx in transactions) {
            when (tx.type) {
                TransactionType.INCOME -> totalIncome += tx.amount
                TransactionType.EXPENSE -> totalExpense += tx.amount
                TransactionType.TRANSFER -> Unit
            }
        }
        return Summary(
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            balance = totalIncome - totalExpense
        )
    }

    fun computeWalletSummary(transactions: List<Transaction>): WalletSummary {
        var cashIn = 0L
        var cashOut = 0L
        var digitalIn = 0L
        var digitalOut = 0L
        var cashToDigital = 0L // net; negatif berarti Digital ke Cash
        for (tx in transactions) {
            when (tx.wallet) {
                Wallet.CASH -> when (tx.type) {
                    TransactionType.INCOME -> cashIn += tx.amount
                    TransactionType.EXPENSE -> cashOut += tx.amount
                    TransactionType.TRANSFER -> cashToDigital += tx.amount
                }
                Wallet.DIGITAL -> when (tx.type) {
                    TransactionType.INCOME -> digitalIn += tx.amount
                    TransactionType.EXPENSE -> digitalOut += tx.amount
                    TransactionType.TRANSFER -> cashToDigital -= tx.amount
                }
            }
        }
        return WalletSummary(
            cash = Summary(cashIn, cashOut, cashIn - cashOut - cashToDigital),
            digital = Summary(digitalIn, digitalOut, digitalIn - digitalOut + cashToDigital)
        )
    }

    fun computeMonthlySummary(
        transactions: List<Transaction>,
        maxMonths: Int = 12
    ): List<MonthlySummary> {
        if (transactions.isEmpty() || maxMonths <= 0) return emptyList()
        val byMonth = mutableMapOf<String, Pair<Long, Long>>()
        for (tx in transactions) {
            if (tx.date.length < 7 || tx.type == TransactionType.TRANSFER) continue
            val ym = tx.date.substring(0, 7)
            val current = byMonth[ym] ?: (0L to 0L)
            byMonth[ym] = when (tx.type) {
                TransactionType.INCOME -> (current.first + tx.amount) to current.second
                TransactionType.EXPENSE -> current.first to (current.second + tx.amount)
                TransactionType.TRANSFER -> current
            }
        }
        return byMonth.entries
            .sortedByDescending { it.key }
            .take(maxMonths)
            .sortedBy { it.key }
            .map { (month, pair) ->
                MonthlySummary(
                    month = month,
                    income = pair.first,
                    expense = pair.second,
                    balance = pair.first - pair.second
                )
            }
    }

    fun computeCategoryBreakdown(transactions: List<Transaction>): List<CategoryBreakdown> {
        val byCategory = mutableMapOf<String, Long>()
        var totalExpense = 0L
        for (tx in transactions) {
            if (tx.type != TransactionType.EXPENSE) continue
            byCategory[tx.category] = (byCategory[tx.category] ?: 0L) + tx.amount
            totalExpense += tx.amount
        }
        if (totalExpense <= 0L) return emptyList()
        return byCategory.entries
            .sortedByDescending { it.value }
            .map { (name, amount) ->
                CategoryBreakdown(
                    name = name,
                    amount = amount,
                    percentage = ((amount.toDouble() / totalExpense.toDouble()) * 100.0).toFloat()
                )
            }
    }

    fun availableCategories(transactions: List<Transaction>): List<String> =
        transactions.map { it.category }.distinct().sorted()

    fun availableYears(transactions: List<Transaction>): List<Int> =
        transactions.mapNotNull { tx ->
            if (tx.date.length >= 4) tx.date.substring(0, 4).toIntOrNull() else null
        }.distinct().sortedDescending()

    fun filterByPeriod(
        transactions: List<Transaction>,
        year: Int?,
        month: Int?
    ): List<Transaction> {
        if (year == null && month == null) return transactions
        val yearPrefix = year?.let { String.format(Locale.US, "%04d", it) }
        val monthStr = month?.let { String.format(Locale.US, "%02d", it) }
        return transactions.filter { tx ->
            if (tx.date.length < 7) return@filter false
            val matchesYear = yearPrefix == null || tx.date.startsWith(yearPrefix)
            val matchesMonth = monthStr == null || tx.date.substring(5, 7) == monthStr
            matchesYear && matchesMonth
        }
    }

    fun computeWeeklySummary(transactions: List<Transaction>): List<WeeklySummary> {
        if (transactions.isEmpty()) return emptyList()
        val byWeekStart = mutableMapOf<LocalDate, Pair<Long, Long>>()
        for (tx in transactions) {
            if (tx.type == TransactionType.TRANSFER) continue
            val date = runCatching { LocalDate.parse(tx.date) }.getOrNull() ?: continue
            val weekStart = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val current = byWeekStart[weekStart] ?: (0L to 0L)
            byWeekStart[weekStart] = when (tx.type) {
                TransactionType.INCOME -> (current.first + tx.amount) to current.second
                TransactionType.EXPENSE -> current.first to (current.second + tx.amount)
                TransactionType.TRANSFER -> current
            }
        }
        val startFmt = DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("id-ID"))
        val endFmt = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("id-ID"))
        return byWeekStart.entries
            .sortedByDescending { it.key }
            .map { (start, pair) ->
                val end = start.plusDays(6)
                val startStr = if (start.year == end.year) start.format(startFmt) else start.format(endFmt)
                WeeklySummary(
                    weekLabel = "$startStr – ${end.format(endFmt)}",
                    startDate = start.toString(),
                    endDate = end.toString(),
                    income = pair.first,
                    expense = pair.second,
                    balance = pair.first - pair.second
                )
            }
    }

    fun filterTransactions(
        transactions: List<Transaction>,
        filter: HistoryFilter
    ): List<Transaction> {
        val q = filter.query.trim().lowercase()
        val matched = transactions.filter { tx ->
            (filter.type == null || tx.type == filter.type) &&
                (filter.wallet == null || tx.wallet == filter.wallet ||
                    tx.type == TransactionType.TRANSFER) &&
                (filter.category == null || tx.category == filter.category) &&
                (q.isEmpty() ||
                    tx.category.lowercase().contains(q) ||
                    tx.description.lowercase().contains(q))
        }
        return when (filter.sortOrder) {
            HistorySortOrder.ENTRY_DATE -> matched.sortedWith(
                compareByDescending<Transaction> { it.createdAt }.thenByDescending { it.id }
            )
            HistorySortOrder.TRANSACTION_DATE -> matched.sortedWith(
                compareByDescending<Transaction> { it.date }.thenByDescending { it.id }
            )
        }
    }
}
