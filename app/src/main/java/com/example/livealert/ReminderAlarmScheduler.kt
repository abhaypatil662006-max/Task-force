package com.example.livealert

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.ReminderTaskEntity

class ReminderAlarmScheduler(private val context: Context) {

    private val alarmManager: AlarmManager?
        get() = context.getSystemService(AlarmManager::class.java)

    fun scheduleForTask(task: ReminderTaskEntity) {
        val dueAt = task.dueAtMillis
        if (task.isCompleted || dueAt == null) {
            cancelForTask(task.id)
            return
        }

        val now = System.currentTimeMillis()
        if (dueAt <= now) {
            // Already due — immediately enter live action if pinned or trigger notification sync
            return
        }

        val manager = alarmManager ?: return
        val pendingIntent = createAlarmPendingIntent(task.id)

        val canScheduleExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { manager.canScheduleExactAlarms() }.getOrDefault(false)
        } else {
            true
        }

        runCatching {
            if (canScheduleExact) {
                manager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    dueAt,
                    pendingIntent
                )
            } else {
                manager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    dueAt,
                    pendingIntent
                )
            }
        }
    }

    fun cancelForTask(taskId: Long) {
        val manager = alarmManager ?: return
        val pendingIntent = createAlarmPendingIntent(taskId)
        runCatching {
            manager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    private fun createAlarmPendingIntent(taskId: Long): PendingIntent {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ReminderAlarmReceiver.ACTION_REMINDER_DUE
            putExtra(LivePinService.EXTRA_TASK_ID, taskId)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(
            context,
            (ALARM_REQUEST_OFFSET + (taskId % 100_000L)).toInt(),
            intent,
            flags
        )
    }

    companion object {
        private const val ALARM_REQUEST_OFFSET = 40_000
    }
}
