package com.example.livealert

import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.data.LivePinDatabase
import com.example.data.ReminderTaskEntity
import com.example.data.SettingsDataStore
import com.example.data.TaskCategory
import com.example.data.TaskPriority
import com.example.data.TaskWithSubTasks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class LivePinService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val postedIndividualIds = mutableSetOf<Int>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        LiveNotificationChannels.ensureChannelsCreated(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_SYNC
        val taskId = intent?.getLongExtra(EXTRA_TASK_ID, -1L) ?: -1L

        // Immediately satisfy startForeground contract on Android 14-17 before async DB work
        ensureImmediateForegroundPlaceholder()

        serviceScope.launch {
            try {
                handleServiceAction(action, taskId)
            } catch (e: Exception) {
                Log.e(TAG, "Error handling LivePinService action=$action", e)
            }
        }

        return START_STICKY
    }

    private fun ensureImmediateForegroundPlaceholder() {
        val placeholder = androidx.core.app.NotificationCompat.Builder(
            this,
            LiveNotificationChannels.CHANNEL_LIVE_CAPSULE
        )
            .setSmallIcon(com.example.R.drawable.ic_stat_livepin)
            .setContentTitle(getString(com.example.R.string.app_name))
            .setContentText(getString(com.example.R.string.notif_locked_until_done))
            .setOngoing(true)
            .setSilent(true)
            .setCategory(androidx.core.app.NotificationCompat.CATEGORY_REMINDER)
            .build()

        startForegroundSafely(FOREGROUND_NOTIFICATION_ID, placeholder)
    }

    private suspend fun handleServiceAction(action: String, taskId: Long) {
        val db = LivePinDatabase.getInstance(applicationContext)
        val dao = db.taskDao()
        val settingsStore = SettingsDataStore(applicationContext)
        val alarmScheduler = ReminderAlarmScheduler(applicationContext)

        var alertPulse = false

        when (action) {
            ACTION_COMPLETE_TASK -> {
                if (taskId > 0L) {
                    dao.markTaskCompleted(taskId)
                    alarmScheduler.cancelForTask(taskId)
                    cancelIndividualNotification(taskId)
                }
            }

            ACTION_SNOOZE_TASK -> {
                if (taskId > 0L) {
                    val newDue = System.currentTimeMillis() + 10 * 60_000L
                    dao.snoozeTask(taskId, newDue)
                    dao.getTaskById(taskId)?.let { alarmScheduler.scheduleForTask(it) }
                }
            }

            ACTION_NEXT_TASK -> {
                val pinned = dao.getActiveLivePinnedTasksOnce()
                if (pinned.size > 1) {
                    val currentId = settingsStore.getSettingsOnce().activeFocusTaskId
                    val currentIndex = pinned.indexOfFirst { it.task.id == currentId }
                    val nextIndex = if (currentIndex == -1) 1 else (currentIndex + 1) % pinned.size
                    settingsStore.setActiveFocusTaskId(pinned[nextIndex].task.id)
                }
            }

            ACTION_TRIGGER_DUE -> {
                if (taskId > 0L) {
                    val task = dao.getTaskById(taskId)
                    if (task != null && !task.isCompleted) {
                        dao.setLivePinned(taskId, true)
                        settingsStore.setActiveFocusTaskId(taskId)
                        alertPulse = true
                    }
                }
            }

            ACTION_REPIN_AFTER_DISMISS -> {
                val settings = settingsStore.getSettingsOnce()
                if (!settings.swipeGuardEnabled) {
                    // User intentionally turned off Swipe Guard; allow dismissal to stay cleared
                    return
                }
            }

            ACTION_TEST_LIVE_ALERT -> {
                val now = System.currentTimeMillis()
                val existingPinned = dao.getActiveLivePinnedTasksOnce()
                if (existingPinned.isEmpty()) {
                    val testId = dao.insertTask(
                        ReminderTaskEntity(
                            title = "LivePin Active Test",
                            notes = "Swipe-locked in your notification bar until you tap Mark Done.",
                            category = TaskCategory.URGENT,
                            priority = TaskPriority.CRITICAL,
                            dueAtMillis = now + 15 * 60_000L,
                            isLivePinned = true
                        )
                    )
                    settingsStore.setActiveFocusTaskId(testId)
                }
                alertPulse = true
            }
        }

        val pinnedTasks = dao.getActiveLivePinnedTasksOnce()
        val notificationManager = getSystemService(NotificationManager::class.java)

        if (pinnedTasks.isEmpty()) {
            clearAllIndividualNotifications(notificationManager)
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        val settings = settingsStore.getSettingsOnce()
        val focusTask = selectFocusTask(pinnedTasks, settings.activeFocusTaskId)
        if (focusTask.task.id != settings.activeFocusTaskId) {
            settingsStore.setActiveFocusTaskId(focusTask.task.id)
        }

        val completedCount = runCatching { dao.observeCompletedCount().first() }.getOrDefault(0)

        val liveCapsuleNotification = LiveNotificationFactory.buildLiveCapsuleNotification(
            context = applicationContext,
            focusTask = focusTask,
            allPinnedTasks = pinnedTasks,
            completedTodayCount = completedCount,
            settings = settings,
            alertNow = alertPulse
        )

        startForegroundSafely(FOREGROUND_NOTIFICATION_ID, liveCapsuleNotification)

        if (alertPulse && settings.vibrateOnTrigger) {
            triggerSubtleHapticPulse()
        }

        // Sync optional individual pinned notifications for every other pinned task
        if (settings.pinEachTaskSeparately && notificationManager != null) {
            val activeNotificationIds = mutableSetOf<Int>()
            pinnedTasks.filter { it.task.id != focusTask.task.id }.forEach { item ->
                val notifId = individualNotificationId(item.task.id)
                activeNotificationIds += notifId
                val indivNotif = LiveNotificationFactory.buildIndividualTaskNotification(
                    context = applicationContext,
                    taskWithSubTasks = item,
                    settings = settings
                )
                runCatching { notificationManager.notify(notifId, indivNotif) }
            }
            val staleIds = postedIndividualIds - activeNotificationIds
            staleIds.forEach { notificationManager.cancel(it) }
            postedIndividualIds.clear()
            postedIndividualIds.addAll(activeNotificationIds)
        } else {
            clearAllIndividualNotifications(notificationManager)
        }
    }

    private fun selectFocusTask(
        pinnedTasks: List<TaskWithSubTasks>,
        preferredFocusId: Long
    ): TaskWithSubTasks {
        return pinnedTasks.firstOrNull { it.task.id == preferredFocusId } ?: pinnedTasks.first()
    }

    private fun startForegroundSafely(id: Int, notification: Notification) {
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        runCatching {
            ServiceCompat.startForeground(this, id, notification, fgsType)
        }.onFailure { err ->
            Log.w(TAG, "Unable to promote foreground service: ${err.message}")
            getSystemService(NotificationManager::class.java)?.notify(id, notification)
        }
    }

    private fun cancelIndividualNotification(taskId: Long) {
        val notifId = individualNotificationId(taskId)
        getSystemService(NotificationManager::class.java)?.cancel(notifId)
        postedIndividualIds.remove(notifId)
    }

    private fun clearAllIndividualNotifications(manager: NotificationManager?) {
        if (manager == null) return
        postedIndividualIds.forEach { manager.cancel(it) }
        postedIndividualIds.clear()
    }

    private fun triggerSubtleHapticPulse() {
        runCatching {
            val pattern = longArrayOf(0L, 120L, 70L, 160L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(VibratorManager::class.java)
                vm?.defaultVibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                val vibrator = getSystemService(Vibrator::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(pattern, -1)
                }
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "LivePinService"
        const val FOREGROUND_NOTIFICATION_ID = 1001
        private const val INDIVIDUAL_ID_BASE = 20_000

        const val EXTRA_TASK_ID = "extra_task_id"

        const val ACTION_SYNC = "com.example.livealert.ACTION_SYNC"
        const val ACTION_COMPLETE_TASK = "com.example.livealert.ACTION_COMPLETE_TASK"
        const val ACTION_NEXT_TASK = "com.example.livealert.ACTION_NEXT_TASK"
        const val ACTION_SNOOZE_TASK = "com.example.livealert.ACTION_SNOOZE_TASK"
        const val ACTION_TRIGGER_DUE = "com.example.livealert.ACTION_TRIGGER_DUE"
        const val ACTION_REPIN_AFTER_DISMISS = "com.example.livealert.ACTION_REPIN_AFTER_DISMISS"
        const val ACTION_TEST_LIVE_ALERT = "com.example.livealert.ACTION_TEST_LIVE_ALERT"

        private fun individualNotificationId(taskId: Long): Int =
            INDIVIDUAL_ID_BASE + (taskId % 10_000L).toInt()

        fun requestSync(context: Context, action: String = ACTION_SYNC, taskId: Long = -1L) {
            if (!LiveDiagnostics.inspect(context).notificationsGranted) return
            val intent = Intent(context, LivePinService::class.java).apply {
                this.action = action
                if (taskId > 0L) putExtra(EXTRA_TASK_ID, taskId)
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }.onFailure { err ->
                Log.w(TAG, "Deferred FGS start ($action): ${err.message}")
            }
        }
    }
}
