package com.example.livealert

import android.app.Notification
import android.app.NotificationManager
import android.app.RemoteInput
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
import com.example.LivePinApplication
import com.example.MainActivity
import com.example.capsule.CapsuleAction
import com.example.capsule.CapsuleNavigationTarget
import com.example.capsule.LiveCapsuleRegistry
import com.example.data.DailySpendSummary
import com.example.data.ExpenseCategory
import com.example.data.ExpenseEntryEntity
import com.example.data.LivePinDatabase
import com.example.data.MonthlySpendSummary
import com.example.data.ReminderTaskEntity
import com.example.data.SettingsDataStore
import com.example.data.TaskCategory
import com.example.data.TaskPriority
import com.example.data.TaskWithSubTasks
import com.example.data.currentMonthKey
import com.example.data.formatMonthLabel
import com.example.data.todayDayKey
import com.example.widget.LiveCapsuleWidgetProvider
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class LivePinService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val postedIndividualIds = mutableSetOf<Int>()
    private var progressTickerJob: kotlinx.coroutines.Job? = null
    private lateinit var overlayController: LiveAlertOverlayController
    private lateinit var capsuleRegistry: LiveCapsuleRegistry

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        LiveNotificationChannels.ensureChannelsCreated(this)
        capsuleRegistry = (application as LivePinApplication).capsuleRegistry

        overlayController = LiveAlertOverlayController(
            context = applicationContext,
            onDispatchAction = { action ->
                serviceScope.launch {
                    runCatching {
                        capsuleRegistry.dispatchAction(action)
                        handleServiceAction(ACTION_SYNC, -1L)
                    }.onFailure { err ->
                        Log.e(TAG, "Failed dispatching capsule action $action", err)
                    }
                }
            },
            onSelectProvider = { providerId ->
                capsuleRegistry.selectProvider(providerId)
                serviceScope.launch {
                    runCatching { handleServiceAction(ACTION_SYNC, -1L) }
                }
            },
            onOpenApp = { target ->
                val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP
                    )
                    if (target == CapsuleNavigationTarget.QUICK_ADD_REMINDER) {
                        putExtra(MainActivity.EXTRA_OPEN_QUICK_ADD_REMINDER, true)
                    } else if (target == CapsuleNavigationTarget.MONEY) {
                        putExtra(MainActivity.EXTRA_OPEN_MONEY_TAB, true)
                    }
                }
                runCatching { startActivity(launchIntent) }
            }
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_SYNC
        val taskId = intent?.getLongExtra(EXTRA_TASK_ID, -1L) ?: -1L
        val extraMinutes = intent?.getIntExtra(EXTRA_MINUTES, 10) ?: 10
        val extraExpenseAmount = intent?.getDoubleExtra(EXTRA_EXPENSE_AMOUNT, 0.0) ?: 0.0
        val remoteResults = intent?.let { RemoteInput.getResultsFromIntent(it) }
        val quickAddText = remoteResults?.getCharSequence(KEY_QUICK_ADD_TEXT)?.toString()
        val quickExpenseText = remoteResults?.getCharSequence(KEY_QUICK_EXPENSE_TEXT)?.toString()

        val providerAction = if (action == ACTION_PROVIDER_ACTION) {
            val pId = intent?.getStringExtra(EXTRA_PROVIDER_ID).orEmpty()
            val aId = intent?.getStringExtra(EXTRA_PROVIDER_ACTION_ID).orEmpty()
            val tId = intent?.getStringExtra(EXTRA_PROVIDER_TARGET_ID).orEmpty()
            val payload = intent?.getStringExtra(EXTRA_PROVIDER_PAYLOAD).orEmpty()
            if (pId.isNotEmpty() && aId.isNotEmpty()) {
                CapsuleAction(pId, aId, tId, payload)
            } else {
                null
            }
        } else {
            null
        }

        // Immediately satisfy startForeground contract on Android 14-17 before async DB work
        ensureImmediateForegroundPlaceholder()

        serviceScope.launch {
            try {
                handleServiceAction(
                    action = action,
                    taskId = taskId,
                    quickAddText = quickAddText,
                    extraMinutes = extraMinutes,
                    quickExpenseText = quickExpenseText,
                    extraExpenseAmount = extraExpenseAmount,
                    providerAction = providerAction
                )
            } catch (e: Exception) {
                Log.e(TAG, "Error handling LivePinService action=$action", e)
            }
        }

        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        serviceScope.launch {
            runCatching { handleServiceAction(ACTION_SYNC, -1L) }
        }
        super.onTaskRemoved(rootIntent)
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

    private suspend fun handleServiceAction(
        action: String,
        taskId: Long,
        quickAddText: String? = null,
        extraMinutes: Int = 10,
        quickExpenseText: String? = null,
        extraExpenseAmount: Double = 0.0,
        providerAction: CapsuleAction? = null
    ) {
        val db = LivePinDatabase.getInstance(applicationContext)
        val dao = db.taskDao()
        val expenseDao = db.expenseDao()
        val settingsStore = SettingsDataStore(applicationContext)
        val alarmScheduler = ReminderAlarmScheduler(applicationContext)

        var alertPulse = false
        var expenseJustLogged = false

        when (action) {
            ACTION_PROVIDER_ACTION -> {
                if (providerAction != null) {
                    capsuleRegistry.dispatchAction(providerAction)
                }
            }

            ACTION_COMPLETE_TASK -> {
                if (taskId > 0L) {
                    val nextId = com.example.data.TaskRepository.completeTaskAndSpawnNext(
                        taskDao = dao,
                        alarmScheduler = alarmScheduler,
                        taskId = taskId
                    )
                    if (nextId != null) {
                        settingsStore.setActiveFocusTaskId(nextId)
                    }
                    cancelIndividualNotification(taskId)
                }
            }

            ACTION_COMPLETE_NEXT_SUBTASK -> {
                if (taskId > 0L) {
                    val pinned = dao.getActiveLivePinnedTasksOnce()
                    val target = pinned.firstOrNull { it.task.id == taskId }
                    val nextStep = target?.orderedSubTasks?.firstOrNull { !it.isDone }
                    if (nextStep != null) {
                        dao.setSubTaskDone(nextStep.id, true)
                    }
                }
            }

            ACTION_QUICK_ADD_FROM_NOTIFICATION -> {
                val clean = quickAddText?.trim().orEmpty()
                if (clean.isNotEmpty()) {
                    val now = System.currentTimeMillis()
                    val newId = dao.insertTask(
                        ReminderTaskEntity(
                            title = clean,
                            notes = "",
                            category = TaskCategory.URGENT,
                            priority = TaskPriority.MEDIUM,
                            dueAtMillis = null,
                            isLivePinned = true,
                            createdAtMillis = now,
                            timerStartMillis = now
                        )
                    )
                    settingsStore.setActiveFocusTaskId(newId)
                }
            }

            ACTION_SNOOZE_TASK -> {
                if (taskId > 0L) {
                    val snoozeMins = settingsStore.getSettingsOnce().defaultSnoozeMinutes.coerceIn(5, 60)
                    val now = System.currentTimeMillis()
                    val newDue = now + snoozeMins * 60_000L
                    dao.snoozeTask(taskId, newDue, now)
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

            ACTION_PREV_TASK -> {
                val pinned = dao.getActiveLivePinnedTasksOnce()
                if (pinned.size > 1) {
                    val currentId = settingsStore.getSettingsOnce().activeFocusTaskId
                    val currentIndex = pinned.indexOfFirst { it.task.id == currentId }
                    val prevIndex = if (currentIndex <= 0) pinned.lastIndex else currentIndex - 1
                    settingsStore.setActiveFocusTaskId(pinned[prevIndex].task.id)
                }
            }

            ACTION_SELECT_FOCUS_TASK -> {
                if (taskId > 0L) {
                    dao.setLivePinned(taskId, true)
                    settingsStore.setActiveFocusTaskId(taskId)
                }
            }

            ACTION_SET_QUICK_TIMER -> {
                if (taskId > 0L) {
                    val mins = extraMinutes.coerceIn(1, 180)
                    val now = System.currentTimeMillis()
                    val newDue = now + mins * 60_000L
                    dao.snoozeTask(taskId, newDue, now)
                    dao.getTaskById(taskId)?.let { alarmScheduler.scheduleForTask(it) }
                    settingsStore.setActiveFocusTaskId(taskId)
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
                    return
                }
            }

            ACTION_QUICK_LOG_EXPENSE -> {
                val parsed = parseQuickExpenseInput(quickExpenseText, extraExpenseAmount)
                if (parsed != null && parsed.first > 0.0) {
                    val now = System.currentTimeMillis()
                    expenseDao.insertExpense(
                        ExpenseEntryEntity(
                            title = parsed.second,
                            amount = parsed.first,
                            category = ExpenseCategory.OTHER,
                            note = "",
                            dayKey = todayDayKey(now),
                            createdAtMillis = now
                        )
                    )
                    expenseJustLogged = true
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
                            priority = TaskPriority.HIGH,
                            dueAtMillis = now + 15 * 60_000L,
                            createdAtMillis = now,
                            timerStartMillis = now,
                            isLivePinned = true
                        )
                    )
                    settingsStore.setActiveFocusTaskId(testId)
                }
                alertPulse = true
            }
        }

        val nowMillis = System.currentTimeMillis()
        val settings = settingsStore.getSettingsOnce()
        val snapshot = capsuleRegistry.getCurrentSnapshot(nowMillis)
        val pinnedTasks = dao.getActiveLivePinnedTasksOnce()
        val notificationManager = getSystemService(NotificationManager::class.java)
        val completedCount = runCatching { dao.observeCompletedCount().first() }.getOrDefault(0)

        val todayKey = todayDayKey(nowMillis)
        val monthKey = currentMonthKey(nowMillis)
        val monthExpenses = expenseDao.getExpensesForMonthOnce(monthKey)
        val todayExpenses = monthExpenses.filter { it.dayKey == todayKey }
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH).coerceAtLeast(28)
        val currentDay = cal.get(Calendar.DAY_OF_MONTH).coerceIn(1, daysInMonth)

        val budgetSummary = DailySpendSummary(
            dayKey = todayKey,
            dailyBudget = settings.dailyBudgetAmount,
            currencySymbol = settings.currencySymbol,
            spentToday = todayExpenses.sumOf { it.amount },
            todayEntries = todayExpenses
        )
        val monthlySummary = MonthlySpendSummary(
            monthKey = monthKey,
            monthLabel = formatMonthLabel(nowMillis),
            daysInMonth = daysInMonth,
            currentDayOfMonth = currentDay,
            dailyBudget = settings.dailyBudgetAmount,
            customMonthlyBudget = settings.monthlyBudgetAmount,
            currencySymbol = settings.currencySymbol,
            spentThisMonth = monthExpenses.sumOf { it.amount },
            monthEntries = monthExpenses
        )

        if (expenseJustLogged && (monthlySummary.isOverBudget || budgetSummary.isOverBudget)) {
            alertPulse = true
        }

        // Push generic provider snapshot straight to the floating background Live Capsule & Home Widget
        overlayController.update(snapshot = snapshot, settings = settings)
        LiveCapsuleWidgetProvider.requestUpdateAll(applicationContext)

        // Schedule exact wake-up refresh across ALL registered ReminderProviders (tasks, countdown timers, etc.)
        val nextTransition = snapshot.nextUrgentTransitionMillis
        if (nextTransition != null && nextTransition > nowMillis) {
            ensureProgressTickerRunning(nextTransition)
        } else {
            progressTickerJob?.cancel()
            progressTickerJob = null
        }

        // Foreground notification selection: rich task/budget notification or generic provider notification
        val primaryItem = snapshot.primaryItem
        if (pinnedTasks.isEmpty()) {
            clearAllIndividualNotifications(notificationManager)
            when {
                primaryItem != null && primaryItem.isActiveContent && primaryItem.providerId != com.example.capsule.BudgetTrackerReminderProvider.PROVIDER_ID -> {
                    val genericNotif = LiveNotificationFactory.buildProviderCapsuleNotification(
                        context = applicationContext,
                        item = primaryItem,
                        settings = settings,
                        alertNow = alertPulse || primaryItem.isUrgent
                    )
                    startForegroundSafely(FOREGROUND_NOTIFICATION_ID, genericNotif)
                    if ((alertPulse || primaryItem.isUrgent) && settings.vibrateOnTrigger) {
                        triggerSubtleHapticPulse()
                    }
                }

                settings.pinDailyBudgetLive -> {
                    val budgetNotif = LiveNotificationFactory.buildDailyBudgetLiveNotification(
                        context = applicationContext,
                        budgetSummary = budgetSummary,
                        monthlySummary = monthlySummary,
                        settings = settings,
                        alertNow = alertPulse
                    )
                    startForegroundSafely(FOREGROUND_NOTIFICATION_ID, budgetNotif)
                    if (alertPulse && settings.vibrateOnTrigger) {
                        triggerSubtleHapticPulse()
                    }
                }

                settings.keepPinnedWhenEmpty -> {
                    val clearNotif = LiveNotificationFactory.buildAllClearNotification(
                        context = applicationContext,
                        completedTodayCount = completedCount,
                        settings = settings
                    )
                    startForegroundSafely(FOREGROUND_NOTIFICATION_ID, clearNotif)
                }

                else -> {
                    overlayController.hide()
                    ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
            return
        }

        val focusTask = selectFocusTask(pinnedTasks, settings.activeFocusTaskId)
        if (focusTask.task.id != settings.activeFocusTaskId) {
            settingsStore.setActiveFocusTaskId(focusTask.task.id)
        }

        val liveCapsuleNotification = LiveNotificationFactory.buildLiveCapsuleNotification(
            context = applicationContext,
            focusTask = focusTask,
            allPinnedTasks = pinnedTasks,
            completedTodayCount = completedCount,
            settings = settings,
            budgetSummary = budgetSummary,
            monthlySummary = monthlySummary,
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

    private fun ensureProgressTickerRunning(earliestUpcomingDue: Long) {
        progressTickerJob?.cancel()
        progressTickerJob = serviceScope.launch {
            val now = System.currentTimeMillis()
            val msUntilDue = (earliestUpcomingDue - now).coerceAtLeast(0L)
            val delayMs = if (msUntilDue < 15_000L) {
                msUntilDue + 1_000L
            } else {
                15_000L
            }
            kotlinx.coroutines.delay(delayMs)
            try {
                handleServiceAction(ACTION_SYNC, -1L)
            } catch (e: Exception) {
                Log.w(TAG, "Progress ticker sync skipped: ${e.message}")
            }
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
        if (::overlayController.isInitialized) {
            overlayController.destroy()
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun parseQuickExpenseInput(
        rawText: String?,
        fallbackAmount: Double
    ): Pair<Double, String>? {
        val text = rawText?.trim().orEmpty()
        if (text.isNotEmpty()) {
            val numberMatch = Regex("""\d+(\.\d+)?""").find(text)
            val amount = numberMatch?.value?.toDoubleOrNull()
            if (amount != null && amount > 0.0) {
                val label = text.replaceFirst(numberMatch.value, "").trim().ifEmpty { "Quick Spend" }
                return amount to label
            }
        }
        return if (fallbackAmount > 0.0) fallbackAmount to "Quick Spend" else null
    }

    companion object {
        private const val TAG = "LivePinService"
        const val FOREGROUND_NOTIFICATION_ID = 1001
        private const val INDIVIDUAL_ID_BASE = 20_000

        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_MINUTES = "extra_minutes"
        const val EXTRA_EXPENSE_AMOUNT = "extra_expense_amount"
        const val EXTRA_PROVIDER_ID = "extra_provider_id"
        const val EXTRA_PROVIDER_ACTION_ID = "extra_provider_action_id"
        const val EXTRA_PROVIDER_TARGET_ID = "extra_provider_target_id"
        const val EXTRA_PROVIDER_PAYLOAD = "extra_provider_payload"
        const val KEY_QUICK_ADD_TEXT = "key_quick_add_task_text"
        const val KEY_QUICK_EXPENSE_TEXT = "key_quick_expense_text"

        const val ACTION_SYNC = "com.example.livealert.ACTION_SYNC"
        const val ACTION_PROVIDER_ACTION = "com.example.livealert.ACTION_PROVIDER_ACTION"
        const val ACTION_COMPLETE_TASK = "com.example.livealert.ACTION_COMPLETE_TASK"
        const val ACTION_COMPLETE_NEXT_SUBTASK = "com.example.livealert.ACTION_COMPLETE_NEXT_SUBTASK"
        const val ACTION_QUICK_ADD_FROM_NOTIFICATION = "com.example.livealert.ACTION_QUICK_ADD_FROM_NOTIFICATION"
        const val ACTION_QUICK_LOG_EXPENSE = "com.example.livealert.ACTION_QUICK_LOG_EXPENSE"
        const val ACTION_NEXT_TASK = "com.example.livealert.ACTION_NEXT_TASK"
        const val ACTION_PREV_TASK = "com.example.livealert.ACTION_PREV_TASK"
        const val ACTION_SELECT_FOCUS_TASK = "com.example.livealert.ACTION_SELECT_FOCUS_TASK"
        const val ACTION_SET_QUICK_TIMER = "com.example.livealert.ACTION_SET_QUICK_TIMER"
        const val ACTION_SNOOZE_TASK = "com.example.livealert.ACTION_SNOOZE_TASK"
        const val ACTION_TRIGGER_DUE = "com.example.livealert.ACTION_TRIGGER_DUE"
        const val ACTION_REPIN_AFTER_DISMISS = "com.example.livealert.ACTION_REPIN_AFTER_DISMISS"
        const val ACTION_TEST_LIVE_ALERT = "com.example.livealert.ACTION_TEST_LIVE_ALERT"

        private fun individualNotificationId(taskId: Long): Int =
            INDIVIDUAL_ID_BASE + (taskId % 10_000L).toInt()

        fun requestSync(context: Context, action: String = ACTION_SYNC, taskId: Long = -1L) {
            val status = LiveDiagnostics.inspect(context)
            if (!status.notificationsGranted && !status.overlayPermissionGranted) return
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
