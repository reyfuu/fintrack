package com.fintrack.app.domain

object FintrackAggregator {

    fun computeSummary(transactions: List<Transaction>): Summary {
        var totalIncome = 0L
        var totalExpense = 0L
        for (tx in transactions) {
            when (tx.type) {
                TransactionType.INCOME -> totalIncome += tx.amount
                TransactionType.EXPENSE -> totalExpense += tx.amount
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
        for (tx in transactions) {
            when (tx.wallet) {
                Wallet.CASH -> when (tx.type) {
                    TransactionType.INCOME -> cashIn += tx.amount
                    TransactionType.EXPENSE -> cashOut += tx.amount
                }
                Wallet.DIGITAL -> when (tx.type) {
                    TransactionType.INCOME -> digitalIn += tx.amount
                    TransactionType.EXPENSE -> digitalOut += tx.amount
                }
            }
        }
        return WalletSummary(
            cash = Summary(cashIn, cashOut, cashIn - cashOut),
            digital = Summary(digitalIn, digitalOut, digitalIn - digitalOut)
        )
    }

    fun computeMonthlySummary(
        transactions: List<Transaction>,
        maxMonths: Int = 12
    ): List<MonthlySummary> {
        if (transactions.isEmpty() || maxMonths <= 0) return emptyList()
        val byMonth = mutableMapOf<String, Pair<Long, Long>>()
        for (tx in transactions) {
            if (tx.date.length < 7) continue
            val ym = tx.date.substring(0, 7)
            val current = byMonth[ym] ?: (0L to 0L)
            byMonth[ym] = when (tx.type) {
                TransactionType.INCOME -> (current.first + tx.amount) to current.second
                TransactionType.EXPENSE -> current.first to (current.second + tx.amount)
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

    fun filterTransactions(
        transactions: List<Transaction>,
        filter: HistoryFilter
    ): List<Transaction> {
        val q = filter.query.trim().lowercase()
        return transactions.filter { tx ->
            (filter.type == null || tx.type == filter.type) &&
                (filter.wallet == null || tx.wallet == filter.wallet) &&
                (filter.category == null || tx.category == filter.category) &&
                (q.isEmpty() ||
                    tx.category.lowercase().contains(q) ||
                    tx.description.lowercase().contains(q))
        }
    }
}
