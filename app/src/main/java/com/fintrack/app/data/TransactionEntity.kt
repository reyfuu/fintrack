package com.fintrack.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.fintrack.app.domain.Transaction
import com.fintrack.app.domain.TransactionType
import com.fintrack.app.domain.Wallet

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["date"]),
        Index(value = ["type"]),
        Index(value = ["wallet"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val type: String,
    val amount: Long,
    val category: String,
    val date: String,
    val description: String = "",
    val wallet: String = Wallet.CASH.dbValue,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): Transaction = Transaction(
        id = id,
        type = TransactionType.fromDb(type),
        amount = amount,
        category = category,
        date = date,
        description = description,
        wallet = Wallet.fromDb(wallet),
        createdAt = createdAt
    )

    companion object {
        fun fromDomain(tx: Transaction): TransactionEntity = TransactionEntity(
            id = tx.id,
            type = tx.type.dbValue,
            amount = tx.amount,
            category = tx.category,
            date = tx.date,
            description = tx.description,
            wallet = tx.wallet.dbValue,
            createdAt = if (tx.createdAt > 0L) tx.createdAt else System.currentTimeMillis()
        )
    }
}
