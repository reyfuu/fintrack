package com.fintrack.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.fintrack.app.data.TransactionStore
import com.fintrack.app.domain.CategoryBreakdown
import com.fintrack.app.domain.FintrackAggregator
import com.fintrack.app.domain.HistoryFilter
import com.fintrack.app.domain.HistorySortOrder
import com.fintrack.app.domain.MonthlySummary
import com.fintrack.app.domain.Summary
import com.fintrack.app.domain.Transaction
import com.fintrack.app.domain.TransactionType
import com.fintrack.app.domain.Wallet
import com.fintrack.app.domain.WalletSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FintrackUiState(
    val transactions: List<Transaction> = emptyList(),
    val filteredTransactions: List<Transaction> = emptyList(),
    val summary: Summary = Summary(),
    val walletSummary: WalletSummary = WalletSummary(),
    val monthlySummary: List<MonthlySummary> = emptyList(),
    val categoryBreakdown: List<CategoryBreakdown> = emptyList(),
    val availableCategories: List<String> = emptyList(),
    val filter: HistoryFilter = HistoryFilter(),
    val isSaving: Boolean = false,
    val snackbarMessage: String? = null
)

class FintrackViewModel(
    private val store: TransactionStore
) : ViewModel() {

    private val filterFlow = MutableStateFlow(HistoryFilter())
    private val isSavingFlow = MutableStateFlow(false)
    private val snackbarFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<FintrackUiState> = combine(
        store.observeAll(),
        filterFlow,
        isSavingFlow,
        snackbarFlow
    ) { transactions, filter, isSaving, snackbar ->
        val availableCategories = FintrackAggregator.availableCategories(transactions)
        val effectiveFilter = if (filter.category != null && filter.category !in availableCategories) {
            filterFlow.update { current ->
                if (current.category == filter.category) current.copy(category = null) else current
            }
            filter.copy(category = null)
        } else {
            filter
        }
        FintrackUiState(
            transactions = transactions,
            filteredTransactions = FintrackAggregator.filterTransactions(transactions, effectiveFilter),
            summary = FintrackAggregator.computeSummary(transactions),
            walletSummary = FintrackAggregator.computeWalletSummary(transactions),
            monthlySummary = FintrackAggregator.computeMonthlySummary(transactions),
            categoryBreakdown = FintrackAggregator.computeCategoryBreakdown(transactions),
            availableCategories = availableCategories,
            filter = effectiveFilter,
            isSaving = isSaving,
            snackbarMessage = snackbar
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = FintrackUiState()
    )

    fun setTypeFilter(type: TransactionType?) {
        filterFlow.update { it.copy(type = type) }
    }

    fun setWalletFilter(wallet: Wallet?) {
        filterFlow.update { it.copy(wallet = wallet) }
    }

    fun setCategoryFilter(category: String?) {
        filterFlow.update { it.copy(category = category) }
    }

    fun setSearchQuery(query: String) {
        filterFlow.update { it.copy(query = query) }
    }

    fun setSortOrder(sortOrder: HistorySortOrder) {
        filterFlow.update { it.copy(sortOrder = sortOrder) }
    }

    fun clearSnackbar() {
        snackbarFlow.value = null
    }

    fun saveTransaction(
        transaction: Transaction,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (isSavingFlow.value) return
        viewModelScope.launch {
            isSavingFlow.value = true
            try {
                runCatching {
                    if (transaction.id == 0L) {
                        store.insert(transaction)
                    } else {
                        store.update(transaction)
                    }
                }.onSuccess {
                    onSuccess()
                }.onFailure { err ->
                    val message = "Gagal menyimpan transaksi: ${err.message ?: "Kesalahan tidak diketahui"}"
                    onError(message)
                }
            } finally {
                isSavingFlow.value = false
            }
        }
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch {
            runCatching {
                store.deleteById(id)
            }.onFailure { err ->
                snackbarFlow.value = "Gagal menghapus transaksi: ${err.message ?: "Kesalahan tidak diketahui"}"
            }
        }
    }

    companion object {
        fun factory(store: TransactionStore): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    FintrackViewModel(store) as T
            }
    }
}
