package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Transaction
    @Query(
        """
        SELECT * FROM reminder_tasks
        WHERE isCompleted = 0
        ORDER BY isLivePinned DESC,
                 CASE priority
                     WHEN 'HIGH' THEN 3
                     WHEN 'CRITICAL' THEN 3
                     WHEN 'MEDIUM' THEN 2
                     ELSE 1
                 END DESC,
                 CASE WHEN dueAtMillis IS NULL THEN 1 ELSE 0 END ASC,
                 dueAtMillis ASC,
                 createdAtMillis DESC
        """
    )
    fun observeActiveTasks(): Flow<List<TaskWithSubTasks>>

    @Transaction
    @Query(
        """
        SELECT * FROM reminder_tasks
        WHERE isCompleted = 1
        ORDER BY completedAtMillis DESC, createdAtMillis DESC
        """
    )
    fun observeCompletedTasks(): Flow<List<TaskWithSubTasks>>

    @Transaction
    @Query(
        """
        SELECT * FROM reminder_tasks
        WHERE isCompleted = 0 AND isLivePinned = 1
        ORDER BY CASE priority
                     WHEN 'HIGH' THEN 3
                     WHEN 'CRITICAL' THEN 3
                     WHEN 'MEDIUM' THEN 2
                     ELSE 1
                 END DESC,
                 CASE WHEN dueAtMillis IS NULL THEN 1 ELSE 0 END ASC,
                 dueAtMillis ASC,
                 createdAtMillis ASC
        """
    )
    suspend fun getActiveLivePinnedTasksOnce(): List<TaskWithSubTasks>

    @Query("SELECT * FROM reminder_tasks WHERE isCompleted = 0 AND dueAtMillis IS NOT NULL")
    suspend fun getScheduledIncompleteTasksOnce(): List<ReminderTaskEntity>

    @Transaction
    @Query("SELECT * FROM reminder_tasks WHERE id = :taskId LIMIT 1")
    suspend fun getTaskWithSubTasksById(taskId: Long): TaskWithSubTasks?

    @Transaction
    @Query("SELECT * FROM reminder_tasks ORDER BY createdAtMillis DESC")
    suspend fun getAllTasksWithSubTasksOnce(): List<TaskWithSubTasks>

    @Query("SELECT * FROM reminder_tasks WHERE id = :taskId LIMIT 1")
    suspend fun getTaskById(taskId: Long): ReminderTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: ReminderTaskEntity): Long

    @Update
    suspend fun updateTask(task: ReminderTaskEntity)

    @Query("DELETE FROM reminder_tasks WHERE id = :taskId")
    suspend fun deleteTaskById(taskId: Long)

    @Query("DELETE FROM reminder_tasks WHERE isCompleted = 1")
    suspend fun clearCompletedTasks()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubTasks(subTasks: List<SubTaskEntity>)

    @Query("DELETE FROM sub_tasks WHERE taskId = :taskId")
    suspend fun deleteSubTasksForTask(taskId: Long)

    @Query("UPDATE sub_tasks SET isDone = :isDone WHERE id = :subTaskId")
    suspend fun setSubTaskDone(subTaskId: Long, isDone: Boolean)

    @Query(
        """
        UPDATE reminder_tasks
        SET isCompleted = 1, isLivePinned = 0, completedAtMillis = :completedAt
        WHERE id = :taskId
        """
    )
    suspend fun markTaskCompleted(taskId: Long, completedAt: Long = System.currentTimeMillis())

    @Query(
        """
        UPDATE reminder_tasks
        SET isCompleted = 0, isLivePinned = :pinLive, completedAtMillis = NULL
        WHERE id = :taskId
        """
    )
    suspend fun restoreTask(taskId: Long, pinLive: Boolean = true)

    @Query("UPDATE reminder_tasks SET isLivePinned = :isPinned WHERE id = :taskId")
    suspend fun setLivePinned(taskId: Long, isPinned: Boolean)

    @Query("UPDATE reminder_tasks SET priority = :priority WHERE id = :taskId")
    suspend fun updateTaskPriority(taskId: Long, priority: TaskPriority)

    @Query("UPDATE reminder_tasks SET dueAtMillis = :newDueAt, timerStartMillis = :startedAt, isLivePinned = 1 WHERE id = :taskId")
    suspend fun snoozeTask(taskId: Long, newDueAt: Long, startedAt: Long = System.currentTimeMillis())

    @Query("SELECT COUNT(*) FROM reminder_tasks WHERE isCompleted = 1")
    fun observeCompletedCount(): Flow<Int>
}
