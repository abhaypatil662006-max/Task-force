package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DailyProductivityBucket(
    val dayKey: String,
    val shortDayLabel: String,
    val fullDateLabel: String,
    val completedCount: Int,
    val activeCount: Int,
    val isToday: Boolean
) {
    val totalCount: Int
        get() = completedCount + activeCount

    val completionPercent: Int
        get() = if (totalCount == 0) {
            0
        } else {
            ((completedCount.toFloat() / totalCount.toFloat()) * 100f).toInt().coerceIn(0, 100)
        }
}

data class WeeklyProductivitySummary(
    val days: List<DailyProductivityBucket> = emptyList(),
    val todayCompleted: Int = 0,
    val todayActive: Int = 0,
    val weekCompletedTotal: Int = 0,
    val currentActiveTotal: Int = 0,
    val activeStreakDays: Int = 0,
    val bestDayLabel: String = "—",
    val bestDayCompleted: Int = 0
) {
    val hasAnyActivity: Boolean
        get() = weekCompletedTotal > 0 || currentActiveTotal > 0 || days.any { it.totalCount > 0 }

    val completionRatePercent: Int
        get() {
            val denom = weekCompletedTotal + currentActiveTotal
            if (denom <= 0) return 0
            return ((weekCompletedTotal.toFloat() / denom.toFloat()) * 100f).toInt().coerceIn(0, 100)
        }

    val peakDailyCount: Int
        get() = days.maxOfOrNull { maxOf(it.completedCount, it.activeCount) }?.coerceAtLeast(1) ?: 1
}

/**
 * Computes a rolling 7-day (6 days ago -> today) productivity breakdown comparing
 * completed tasks per day against active (open) tasks on each day.
 */
object WeeklyProductivityCalculator {

    fun calculate(
        activeTasks: List<TaskWithSubTasks>,
        completedTasks: List<TaskWithSubTasks>,
        nowMillis: Long = System.currentTimeMillis()
    ): WeeklyProductivitySummary {
        val allTasks = activeTasks + completedTasks
        val shortDayFmt = SimpleDateFormat("EEE", Locale.getDefault())
        val fullDateFmt = SimpleDateFormat("EEE, MMM d", Locale.getDefault())

        val todayCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val buckets = (-6..0).map { offset ->
            val dayStartCal = (todayCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, offset)
            }
            val dayStart = dayStartCal.timeInMillis
            val dayEnd = (dayStartCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, 1)
                add(Calendar.MILLISECOND, -1)
            }.timeInMillis

            val isToday = offset == 0
            val completedOnDay = completedTasks.count { item ->
                val doneAt = item.task.completedAtMillis ?: item.task.createdAtMillis
                doneAt in dayStart..dayEnd
            }

            val activeOnDay = if (isToday) {
                activeTasks.size
            } else {
                allTasks.count { item ->
                    val task = item.task
                    val existedByDayEnd = task.createdAtMillis <= dayEnd
                    if (!existedByDayEnd) {
                        false
                    } else if (!task.isCompleted) {
                        true
                    } else {
                        val doneAt = task.completedAtMillis
                        doneAt != null && doneAt > dayEnd
                    }
                }
            }

            val dateObj = Date(dayStart)
            DailyProductivityBucket(
                dayKey = todayDayKey(dayStart),
                shortDayLabel = if (isToday) "Today" else shortDayFmt.format(dateObj),
                fullDateLabel = if (isToday) "${fullDateFmt.format(dateObj)} • Today" else fullDateFmt.format(dateObj),
                completedCount = completedOnDay,
                activeCount = activeOnDay,
                isToday = isToday
            )
        }

        val todayBucket = buckets.lastOrNull()
        val weekCompletedTotal = buckets.sumOf { it.completedCount }
        val bestDay = buckets.maxByOrNull { it.completedCount }

        // Streak counts consecutive days with >= 1 completed task ending today (or yesterday if today has 0 yet)
        var streak = 0
        val startIdx = if ((buckets.lastOrNull()?.completedCount ?: 0) > 0) {
            buckets.lastIndex
        } else {
            buckets.lastIndex - 1
        }
        for (idx in startIdx downTo 0) {
            if (buckets[idx].completedCount > 0) {
                streak += 1
            } else {
                break
            }
        }

        return WeeklyProductivitySummary(
            days = buckets,
            todayCompleted = todayBucket?.completedCount ?: 0,
            todayActive = activeTasks.size,
            weekCompletedTotal = weekCompletedTotal,
            currentActiveTotal = activeTasks.size,
            activeStreakDays = streak,
            bestDayLabel = if ((bestDay?.completedCount ?: 0) > 0) bestDay?.shortDayLabel ?: "—" else "—",
            bestDayCompleted = bestDay?.completedCount ?: 0
        )
    }
}
