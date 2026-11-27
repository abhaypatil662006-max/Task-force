package com.example

import android.app.Application
import com.example.data.LivePinDatabase
import com.example.data.SettingsDataStore
import com.example.data.TaskRepository
import com.example.livealert.LiveNotificationChannels
import com.example.livealert.ReminderAlarmScheduler

class LivePinApplication : Application() {

    lateinit var taskRepository: TaskRepository
        private set

    override fun onCreate() {
        super.onCreate()
        LiveNotificationChannels.ensureChannelsCreated(this)
        val database = LivePinDatabase.getInstance(this)
        val settingsStore = SettingsDataStore(this)
        val alarmScheduler = ReminderAlarmScheduler(this)
        taskRepository = TaskRepository(
            context = applicationContext,
            taskDao = database.taskDao(),
            settingsStore = settingsStore,
            alarmScheduler = alarmScheduler
        )
    }
}
