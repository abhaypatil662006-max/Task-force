package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpenseDao {

    @Query("SELECT * FROM daily_expenses WHERE dayKey = :dayKey ORDER BY createdAtMillis DESC")
    fun observeExpensesForDay(dayKey: String): Flow<List<ExpenseEntryEntity>>

    @Query("SELECT * FROM daily_expenses ORDER BY dayKey DESC, createdAtMillis DESC")
    fun observeAllExpenses(): Flow<List<ExpenseEntryEntity>>

    @Query("SELECT * FROM daily_expenses ORDER BY createdAtMillis DESC LIMIT 300")
    fun observeRecentExpenses(): Flow<List<ExpenseEntryEntity>>

    @Query("SELECT * FROM daily_expenses WHERE dayKey LIKE :monthPrefix || '%' ORDER BY dayKey DESC, createdAtMillis DESC")
    fun observeExpensesForMonth(monthPrefix: String): Flow<List<ExpenseEntryEntity>>

    @Query("SELECT * FROM daily_expenses WHERE dayKey = :dayKey ORDER BY createdAtMillis DESC")
    suspend fun getExpensesForDayOnce(dayKey: String): List<ExpenseEntryEntity>

    @Query("SELECT * FROM daily_expenses WHERE dayKey LIKE :monthPrefix || '%' ORDER BY dayKey DESC, createdAtMillis DESC")
    suspend fun getExpensesForMonthOnce(monthPrefix: String): List<ExpenseEntryEntity>

    @Query("SELECT * FROM daily_expenses ORDER BY createdAtMillis DESC LIMIT :limit")
    suspend fun getRecentExpensesOnce(limit: Int = 500): List<ExpenseEntryEntity>

    @Query("SELECT * FROM daily_expenses ORDER BY dayKey DESC, createdAtMillis DESC")
    suspend fun getAllExpensesOnce(): List<ExpenseEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(entry: ExpenseEntryEntity): Long

    @Update
    suspend fun updateExpense(entry: ExpenseEntryEntity)

    @Query("DELETE FROM daily_expenses WHERE id = :id")
    suspend fun deleteExpenseById(id: Long)

    @Query("DELETE FROM daily_expenses WHERE dayKey = :dayKey")
    suspend fun clearExpensesForDay(dayKey: String)
}
