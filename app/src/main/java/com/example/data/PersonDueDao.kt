package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PersonDueDao {

    @Query(
        """
        SELECT * FROM person_dues
        ORDER BY
            CASE WHEN (totalAmount - receivedAmount) > 0.005 THEN 0 ELSE 1 END ASC,
            updatedAtMillis DESC
        """
    )
    fun observeAllPersonDues(): Flow<List<PersonDueEntity>>

    @Query("SELECT * FROM person_dues ORDER BY updatedAtMillis DESC")
    suspend fun getAllPersonDuesOnce(): List<PersonDueEntity>

    @Query("SELECT * FROM person_dues WHERE id = :id LIMIT 1")
    suspend fun getPersonDueById(id: Long): PersonDueEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPersonDue(entry: PersonDueEntity): Long

    @Update
    suspend fun updatePersonDue(entry: PersonDueEntity)

    @Query("DELETE FROM person_dues WHERE id = :id")
    suspend fun deletePersonDueById(id: Long)

    @Query("DELETE FROM person_dues WHERE (totalAmount - receivedAmount) <= 0.005")
    suspend fun clearSettledDues()
}
