package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class WeeklyProductivityCalculatorTest {

    @Test
    fun calculatesCompletedVsActiveCountsAndStreakAcrossSevenDays() {
        val nowCal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 5, 14, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = nowCal.timeInMillis
        val dayMs = 24L * 60L * 60L * 1000L

        val activeTasks = listOf(
            TaskWithSubTasks(
                task = ReminderTaskEntity(
                    id = 1L,
                    title = "Active from 2 days ago",
                    isCompleted = false,
                    createdAtMillis = now - 2 * dayMs
                )
            ),
            TaskWithSubTasks(
                task = ReminderTaskEntity(
                    id = 2L,
                    title = "Active created today",
                    isCompleted = false,
                    createdAtMillis = now - 60_000L
                )
            )
        )

        val completedTasks = listOf(
            TaskWithSubTasks(
                task = ReminderTaskEntity(
                    id = 3L,
                    title = "Done today",
                    isCompleted = true,
                    createdAtMillis = now - 2 * dayMs,
                    completedAtMillis = now - 10_000L
                )
            ),
            TaskWithSubTasks(
                task = ReminderTaskEntity(
                    id = 4L,
                    title = "Done yesterday",
                    isCompleted = true,
                    createdAtMillis = now - 3 * dayMs,
                    completedAtMillis = now - 1 * dayMs
                )
            ),
            TaskWithSubTasks(
                task = ReminderTaskEntity(
                    id = 5L,
                    title = "Done 2 days ago",
                    isCompleted = true,
                    createdAtMillis = now - 3 * dayMs,
                    completedAtMillis = now - 2 * dayMs
                )
            )
        )

        val summary = WeeklyProductivityCalculator.calculate(
            activeTasks = activeTasks,
            completedTasks = completedTasks,
            nowMillis = now
        )

        assertEquals(7, summary.days.size)
        assertTrue(summary.days.last().isToday)
        assertEquals(1, summary.todayCompleted)
        assertEquals(2, summary.todayActive)
        assertEquals(3, summary.weekCompletedTotal)
        assertEquals(3, summary.activeStreakDays)
        assertEquals(60, summary.completionRatePercent)

        // Yesterday (index 5): task 1 + task 3 were active; task 4 was completed yesterday
        val yesterday = summary.days[5]
        assertEquals(1, yesterday.completedCount)
        assertEquals(2, yesterday.activeCount)
    }
}
