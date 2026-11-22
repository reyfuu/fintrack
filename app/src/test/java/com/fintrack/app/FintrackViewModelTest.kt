package com.fintrack.app

import com.fintrack.app.data.TransactionStore
import com.fintrack.app.domain.Transaction
import com.fintrack.app.domain.TransactionType
import com.fintrack.app.domain.Wallet
import com.fintrack.app.ui.FintrackViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FintrackViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeTransactionStore(
        private val failOnWrite: Boolean = false
    ) : TransactionStore {
        private var nextId = 1L
        private val items = MutableStateFlow<List<Transaction>>(emptyList())

        override fun observeAll(): Flow<List<Transaction>> = items

        override suspend fun insert(transaction: Transaction): Long {
            if (failOnWrite) throw IllegalStateException("Disk full")
            val id = nextId++
            val saved = transaction.copy(id = id)
            items.value = (items.value + saved).sortedWith(
                compareByDescending<Transaction> { it.date }.thenByDescending { it.id }
            )
            return id
        }

        override suspend fun update(transaction: Transaction) {
            if (failOnWrite) throw IllegalStateException("Disk full")
            items.value = items.value.map { if (it.id == transaction.id) transaction else it }
                .sortedWith(compareByDescending<Transaction> { it.date }.thenByDescending { it.id })
        }

        override suspend fun deleteById(id: Long) {
            if (failOnWrite) throw IllegalStateException("Disk full")
            items.value = items.value.filterNot { it.id == id }
        }
    }

    @Test
    fun saveUpdateDelete_updatesSummariesAndFilteredTransactions() = runTest {
        val store = FakeTransactionStore()
        val vm = FintrackViewModel(store)
        val collectJob = backgroundScope.launch(testDispatcher) { vm.uiState.collect() }

        vm.saveTransaction(
            Transaction(
                type = TransactionType.INCOME,
                amount = 1_000_000L,
                category = "Gaji",
                date = "2026-10-01",
                description = "Gaji Oktober",
                wallet = Wallet.DIGITAL
            )
        )
        vm.saveTransaction(
            Transaction(
                type = TransactionType.EXPENSE,
                amount = 200_000L,
                category = "Makanan",
                date = "2026-10-02",
                description = "Belanja dapur",
                wallet = Wallet.CASH
            )
        )

        assertEquals(2, vm.uiState.value.transactions.size)
        assertEquals(800_000L, vm.uiState.value.summary.balance)
        assertEquals(1_000_000L, vm.uiState.value.walletSummary.digital.balance)
        assertEquals(-200_000L, vm.uiState.value.walletSummary.cash.balance)

        val expense = vm.uiState.value.transactions.first { it.type == TransactionType.EXPENSE }
        vm.saveTransaction(expense.copy(amount = 300_000L))
        assertEquals(700_000L, vm.uiState.value.summary.balance)

        vm.setTypeFilter(TransactionType.EXPENSE)
        assertEquals(1, vm.uiState.value.filteredTransactions.size)
        assertEquals(700_000L, vm.uiState.value.summary.balance)

        vm.deleteTransaction(expense.id)
        assertEquals(1, vm.uiState.value.transactions.size)
        assertEquals(1_000_000L, vm.uiState.value.summary.balance)

        collectJob.cancel()
    }

    @Test
    fun storeError_surfacesViaOnErrorOnSaveAndSnackbarOnDelete() = runTest {
        val store = FakeTransactionStore(failOnWrite = true)
        val vm = FintrackViewModel(store)
        val collectJob = backgroundScope.launch(testDispatcher) { vm.uiState.collect() }

        var saveError: String? = null
        vm.saveTransaction(
            transaction = Transaction(
                type = TransactionType.EXPENSE,
                amount = 50_000L,
                category = "Makanan",
                date = "2026-10-03"
            ),
            onError = { saveError = it }
        )

        assertNotNull(saveError)

        vm.deleteTransaction(99L)
        assertNotNull(vm.uiState.value.snackbarMessage)
        vm.clearSnackbar()
        assertNull(vm.uiState.value.snackbarMessage)

        collectJob.cancel()
    }

    @Test
    fun categoryFilter_clearedPermanentlyWhenCategoryDeletedAndReAdded() = runTest {
        val store = FakeTransactionStore()
        val vm = FintrackViewModel(store)
        val collectJob = backgroundScope.launch(testDispatcher) { vm.uiState.collect() }

        vm.saveTransaction(
            Transaction(
                type = TransactionType.EXPENSE,
                amount = 50_000L,
                category = "Makanan",
                date = "2026-10-03"
            )
        )
        vm.setCategoryFilter("Makanan")
        assertEquals("Makanan", vm.uiState.value.filter.category)

        val txId = vm.uiState.value.transactions.first().id
        vm.deleteTransaction(txId)
        assertNull(vm.uiState.value.filter.category)

        vm.saveTransaction(
            Transaction(
                type = TransactionType.EXPENSE,
                amount = 75_000L,
                category = "Makanan",
                date = "2026-10-04"
            )
        )
        assertNull(vm.uiState.value.filter.category)

        collectJob.cancel()
    }
}
