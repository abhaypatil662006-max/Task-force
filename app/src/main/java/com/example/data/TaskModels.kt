package com.example.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

enum class TaskPriority(val label: String, val weight: Int) {
    CRITICAL("Critical", 3),
    HIGH("High", 2),
    NORMAL("Normal", 1)
}

enum class TaskCategory(val label: String) {
    URGENT("Urgent"),
    WORK("Work"),
    PERSONAL("Personal"),
    HEALTH("Health"),
    ERRAND("Errand")
}

@Entity(tableName = "reminder_tasks")
data class ReminderTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val notes: String = "",
    val category: TaskCategory = TaskCategory.PERSONAL,
    val priority: TaskPriority = TaskPriority.HIGH,
    val dueAtMillis: Long? = null,
    val isLivePinned: Boolean = true,
    val isCompleted: Boolean = false,
    val completedAtMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "sub_tasks",
    foreignKeys = [
        ForeignKey(
            entity = ReminderTaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("taskId")]
)
data class SubTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val taskId: Long,
    val title: String,
    val isDone: Boolean = false,
    val position: Int = 0
)

data class TaskWithSubTasks(
    @Embedded val task: ReminderTaskEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "taskId"
    )
    val subTasks: List<SubTaskEntity> = emptyList()
) {
    val orderedSubTasks: List<SubTaskEntity>
        get() = subTasks.sortedBy { it.position }

    val completedSubTaskCount: Int
        get() = subTasks.count { it.isDone }

    val totalSubTaskCount: Int
        get() = subTasks.size

    val progressFraction: Float
        get() = if (subTasks.isEmpty()) {
            if (task.isCompleted) 1f else 0f
        } else {
            completedSubTaskCount.toFloat() / subTasks.size.toFloat()
        }
}

data class LivePinSettings(
    val swipeGuardEnabled: Boolean = true,
    val pinEachTaskSeparately: Boolean = false,
    val showChronometerInPill: Boolean = true,
    val vibrateOnTrigger: Boolean = true,
    val activeFocusTaskId: Long = -1L
)
