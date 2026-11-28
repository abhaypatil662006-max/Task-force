package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Tracks money spent on / lent to a person and how much has been taken back so far.
 */
@Entity(tableName = "person_dues")
data class PersonDueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val personName: String,
    val totalAmount: Double,
    val receivedAmount: Double = 0.0,
    val note: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val remainingAmount: Double
        get() = (totalAmount - receivedAmount).coerceAtLeast(0.0)

    val isSettled: Boolean
        get() = remainingAmount <= 0.005

    val receivedFraction: Float
        get() = if (totalAmount <= 0.0) {
            1f
        } else {
            (receivedAmount / totalAmount).toFloat().coerceIn(0f, 1f)
        }
}

/**
 * Aggregated ledger summary across all people you have spent on / lent money to.
 */
data class PeopleDuesSummary(
    val currencySymbol: String = "₹",
    val entries: List<PersonDueEntity> = emptyList()
) {
    val pendingEntries: List<PersonDueEntity>
        get() = entries.filter { !it.isSettled }

    val settledEntries: List<PersonDueEntity>
        get() = entries.filter { it.isSettled }

    val totalSpentOnPeople: Double
        get() = entries.sumOf { it.totalAmount }

    val totalReceivedFromPeople: Double
        get() = entries.sumOf { it.receivedAmount.coerceAtMost(it.totalAmount) }

    val totalRemainingToTake: Double
        get() = entries.sumOf { it.remainingAmount }

    val pendingCount: Int
        get() = pendingEntries.size

    val settledCount: Int
        get() = settledEntries.size

    val recoveryFraction: Float
        get() = if (totalSpentOnPeople <= 0.0) {
            0f
        } else {
            (totalReceivedFromPeople / totalSpentOnPeople).toFloat().coerceIn(0f, 1f)
        }
}
