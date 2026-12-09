package com.example.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import java.util.Calendar

enum class TaskPriority(val label: String, val weight: Int) {
    LOW("Low", 1),
    MEDIUM("Medium", 2),
    HIGH("High", 3)
}

enum class TaskCategory(val label: String) {
    URGENT("Urgent"),
    WORK("Work"),
    PERSONAL("Personal"),
    HEALTH("Health"),
    ERRAND("Errand")
}

enum class TaskRecurrence(val label: String, val shortLabel: String) {
    NONE("Once", ""),
    DAILY("Daily", "Daily"),
    WEEKDAYS("Weekdays", "Mon–Fri"),
    WEEKLY("Weekly", "Weekly"),
    MONTHLY("Monthly", "Monthly");

    /**
     * Computes the next occurrence timestamp after [baseMillis], preserving time-of-day.
     * For [WEEKDAYS], Saturday/Sunday automatically advance to Monday.
     */
    fun nextDueMillis(baseMillis: Long): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = baseMillis }
        when (this) {
            NONE -> return baseMillis
            DAILY -> cal.add(Calendar.DAY_OF_YEAR, 1)
            WEEKDAYS -> {
                cal.add(Calendar.DAY_OF_YEAR, 1)
                while (
                    cal.get(Calendar.DAY_OF_WEEK) == Calendar.SATURDAY ||
                    cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
                ) {
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            WEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, 1)
            MONTHLY -> cal.add(Calendar.MONTH, 1)
        }
        return cal.timeInMillis
    }
}

@Entity(tableName = "reminder_tasks")
data class ReminderTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val notes: String = "",
    val category: TaskCategory = TaskCategory.PERSONAL,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val dueAtMillis: Long? = null,
    val isLivePinned: Boolean = true,
    val isCompleted: Boolean = false,
    val completedAtMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val timerStartMillis: Long = System.currentTimeMillis(),
    val sourceApp: String = "",
    val recurrence: TaskRecurrence = TaskRecurrence.NONE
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

data class TimeProgressInfo(
    val startMillis: Long,
    val dueAtMillis: Long,
    val elapsedMillis: Long,
    val totalMillis: Long,
    val remainingMillis: Long,
    val fraction: Float,
    val percent: Int,
    val isOverdue: Boolean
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

    fun timeProgress(nowMillis: Long): TimeProgressInfo? {
        val due = task.dueAtMillis ?: return null
        val start = when {
            task.timerStartMillis > 0L && task.timerStartMillis < due -> task.timerStartMillis
            task.createdAtMillis < due -> task.createdAtMillis
            else -> due - 60_000L
        }
        val total = (due - start).coerceAtLeast(1_000L)
        val elapsed = (nowMillis - start).coerceIn(0L, total)
        val fraction = (elapsed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        val percent = (fraction * 100f).toInt().coerceIn(0, 100)
        return TimeProgressInfo(
            startMillis = start,
            dueAtMillis = due,
            elapsedMillis = elapsed,
            totalMillis = total,
            remainingMillis = due - nowMillis,
            fraction = fraction,
            percent = percent,
            isOverdue = nowMillis >= due
        )
    }
}

enum class AppThemeMode(val label: String) {
    SYSTEM("Auto"),
    DARK("Dark"),
    LIGHT("Light")
}

enum class AccentPreset(
    val label: String,
    val primaryHex: Long,
    val brightHex: Long
) {
    CRIMSON("Crimson", 0xFFEB0028L, 0xFFFF2B4AL),
    COBALT("Cobalt", 0xFF2970FFL, 0xFF5A9BFFL),
    EMERALD("Emerald", 0xFF00B889L, 0xFF00E5ACL),
    AMETHYST("Orchid", 0xFF8B5CF6L, 0xFFB494FFL),
    SOLAR("Solar", 0xFFEA580CL, 0xFFFF9F2EL)
}

enum class GlossIntensity(val label: String, val sheenMultiplier: Float) {
    SUBTLE("Subtle", 0.45f),
    CRYSTAL("Crystal", 1.0f),
    LIQUID("Liquid", 1.45f)
}

enum class CardRoundness(val label: String, val radiusDp: Int) {
    SHARP("Crisp", 14),
    SMOOTH("Smooth", 22),
    PILL("Fluid", 28)
}

enum class CardDensity(val label: String) {
    COMPACT("Compact"),
    COMFORTABLE("Comfy")
}

enum class CapsuleRightStyle(val label: String, val shortLabel: String) {
    METRIC("Stat Pill", "Stat"),
    PROGRESS_RING("Ring Gauge", "Ring"),
    QUICK_DONE("Quick Tap", "Tap"),
    MINIMAL("Minimal", "Dot")
}

enum class AppBackdropStyle(
    val label: String,
    val previewTopHex: Long,
    val previewBottomHex: Long
) {
    AURORA("Aurora", 0xFF280B16L, 0xFF0A1428L),
    MIDNIGHT_MESH("Midnight", 0xFF09122CL, 0xFF1E3A8AL),
    SUNSET_GLOW("Sunset", 0xFF5A1836L, 0xFFB45309L),
    EMERALD_MIST("Forest", 0xFF052E26L, 0xFF0F766EL),
    ROYAL_VELVET("Velvet", 0xFF2E1065L, 0xFF6D28D9L),
    PURE_MINIMAL("Solid", 0xFF09090DL, 0xFF171720L),
    CUSTOM_PHOTO("My Photo", 0xFF334155L, 0xFF475569L)
}

data class LivePinSettings(
    val swipeGuardEnabled: Boolean = true,
    val floatingIslandOverlayEnabled: Boolean = true,
    val keepPinnedWhenEmpty: Boolean = false,
    val pinEachTaskSeparately: Boolean = false,
    val showChronometerInPill: Boolean = true,
    val vibrateOnTrigger: Boolean = true,
    val activeFocusTaskId: Long = -1L,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val accentPreset: AccentPreset = AccentPreset.CRIMSON,
    val glossIntensity: GlossIntensity = GlossIntensity.CRYSTAL,
    val cardTranslucency: Float = 0.55f,
    val cardRoundness: CardRoundness = CardRoundness.SMOOTH,
    val cardDensity: CardDensity = CardDensity.COMFORTABLE,
    val auroraEnabled: Boolean = true,
    val fluidMotionEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val defaultSnoozeMinutes: Int = 10,
    val dailyBudgetAmount: Double = 1000.0,
    val monthlyBudgetAmount: Double = 0.0,
    val currencySymbol: String = "₹",
    val pinDailyBudgetLive: Boolean = true,
    val autoTrackTransactionMessages: Boolean = true,
    val capsuleRightStyle: CapsuleRightStyle = CapsuleRightStyle.METRIC,
    val backdropStyle: AppBackdropStyle = AppBackdropStyle.AURORA,
    val customBackdropPath: String = "",
    val customBackdropVersion: Long = 0L,
    val categoryBudgets: Map<ExpenseCategory, Double> = emptyMap()
)
