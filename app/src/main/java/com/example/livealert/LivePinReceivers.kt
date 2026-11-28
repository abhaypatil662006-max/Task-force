package com.example.livealert

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.LivePinDatabase
import com.example.data.SettingsDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Anti-swipe lock guard: if the user accidentally swipes away an active pinned notification
 * on Android 14–17 while the task is still incomplete, immediately re-pins it to the status bar.
 */
class LivePinDismissReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_NOTIFICATION_DISMISSED) return
        val pendingResult = goAsync()
        val taskId = intent.getLongExtra(LivePinService.EXTRA_TASK_ID, -1L)

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = SettingsDataStore(context.applicationContext).getSettingsOnce()
                if (!settings.swipeGuardEnabled) return@launch
                val pinned = LivePinDatabase.getInstance(context.applicationContext)
                    .taskDao()
                    .getActiveLivePinnedTasksOnce()
                if (pinned.isNotEmpty() || settings.keepPinnedWhenEmpty || settings.pinDailyBudgetLive) {
                    LivePinService.requestSync(
                        context = context.applicationContext,
                        action = LivePinService.ACTION_REPIN_AFTER_DISMISS,
                        taskId = taskId
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_NOTIFICATION_DISMISSED = "com.example.livealert.ACTION_NOTIFICATION_DISMISSED"
    }
}

/**
 * Triggered by AlarmManager when a scheduled reminder reaches its due time.
 * Locks the reminder into Live Action immediately until marked completed.
 */
class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_REMINDER_DUE) return
        val taskId = intent.getLongExtra(LivePinService.EXTRA_TASK_ID, -1L)
        if (taskId <= 0L) return

        LivePinService.requestSync(
            context = context.applicationContext,
            action = LivePinService.ACTION_TRIGGER_DUE,
            taskId = taskId
        )
    }

    companion object {
        const val ACTION_REMINDER_DUE = "com.example.livealert.ACTION_REMINDER_DUE"
    }
}

/**
 * Restores live-pinned notifications and reschedules future alarms after reboot or app update.
 */
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (
            action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_LOCKED_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appContext = context.applicationContext
                val dao = LivePinDatabase.getInstance(appContext).taskDao()
                val scheduler = ReminderAlarmScheduler(appContext)

                dao.getScheduledIncompleteTasksOnce().forEach { task ->
                    scheduler.scheduleForTask(task)
                }

                val settings = SettingsDataStore(appContext).getSettingsOnce()
                val pinned = dao.getActiveLivePinnedTasksOnce()
                if (pinned.isNotEmpty() || settings.keepPinnedWhenEmpty || settings.pinDailyBudgetLive) {
                    LivePinService.requestSync(appContext, LivePinService.ACTION_SYNC)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
