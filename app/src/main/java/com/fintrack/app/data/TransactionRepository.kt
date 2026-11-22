package com.fintrack.app.data

import com.fintrack.app.domain.Transaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface TransactionStore {
    fun observeAll(): Flow<List<Transaction>>
    suspend fun insert(transaction: Transaction): Long
    suspend fun update(transaction: Transaction)
    suspend fun deleteById(id: Long)
}

class TransactionRepository(
    private val dao: TransactionDao
) : TransactionStore {

    override fun observeAll(): Flow<List<Transaction>> =
        dao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override suspend fun insert(transaction: Transaction): Long =
        dao.insert(TransactionEntity.fromDomain(transaction.copy(id = 0L)))

    override suspend fun update(transaction: Transaction) {
        dao.update(TransactionEntity.fromDomain(transaction))
    }

    override suspend fun deleteById(id: Long) {
        dao.deleteById(id)
    }
}
