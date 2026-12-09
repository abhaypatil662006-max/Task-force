package com.example

import android.app.Application
import com.example.capsule.BudgetTrackerReminderProvider
import com.example.capsule.CountdownTimerReminderProvider
import com.example.capsule.LiveCapsuleRegistry
import com.example.capsule.TaskManagerReminderProvider
import com.example.data.LivePinDatabase
import com.example.data.SettingsDataStore
import com.example.data.TaskRepository
import com.example.livealert.LiveNotificationChannels
import com.example.livealert.LivePinService
import com.example.livealert.ReminderAlarmScheduler
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class LivePinApplication : Application() {

    lateinit var taskRepository: TaskRepository
        private set

    lateinit var capsuleRegistry: LiveCapsuleRegistry
        private set

    lateinit var countdownTimerProvider: CountdownTimerReminderProvider
        private set

    override fun onCreate() {
        super.onCreate()
        runCatching { PDFBoxResourceLoader.init(applicationContext) }
        LiveNotificationChannels.ensureChannelsCreated(this)
        val database = LivePinDatabase.getInstance(this)
        val settingsStore = SettingsDataStore(this)
        val alarmScheduler = ReminderAlarmScheduler(this)
        taskRepository = TaskRepository(
            context = applicationContext,
            taskDao = database.taskDao(),
            expenseDao = database.expenseDao(),
            personDueDao = database.personDueDao(),
            merchantRuleDao = database.merchantRuleDao(),
            settingsStore = settingsStore,
            alarmScheduler = alarmScheduler
        )

        capsuleRegistry = LiveCapsuleRegistry(
            onSyncRequested = { LivePinService.requestSync(applicationContext) }
        )

        val taskManagerProvider = TaskManagerReminderProvider(
            taskDao = database.taskDao(),
            settingsStore = settingsStore,
            alarmScheduler = alarmScheduler
        )
        val budgetTrackerProvider = BudgetTrackerReminderProvider(
            expenseDao = database.expenseDao(),
            personDueDao = database.personDueDao(),
            settingsStore = settingsStore
        )
        countdownTimerProvider = CountdownTimerReminderProvider(applicationContext)

        capsuleRegistry.registerProvider(taskManagerProvider)
        capsuleRegistry.registerProvider(budgetTrackerProvider)
        capsuleRegistry.registerProvider(countdownTimerProvider)
    }
}
