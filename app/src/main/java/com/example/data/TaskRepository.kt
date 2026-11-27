package com.example.data

import android.content.Context
import com.example.livealert.LivePinService
import com.example.livealert.ReminderAlarmScheduler
import kotlinx.coroutines.flow.Flow

class TaskRepository(
    private val context: Context,
    private val taskDao: TaskDao,
    private val settingsStore: SettingsDataStore,
    private val alarmScheduler: ReminderAlarmScheduler
) {
    val activeTasks: Flow<List<TaskWithSubTasks>> = taskDao.observeActiveTasks()
    val completedTasks: Flow<List<TaskWithSubTasks>> = taskDao.observeCompletedTasks()
    val completedCount: Flow<Int> = taskDao.observeCompletedCount()
    val settings: Flow<LivePinSettings> = settingsStore.settingsFlow

    suspend fun saveTask(
        existingId: Long?,
        title: String,
        notes: String,
        category: TaskCategory,
        priority: TaskPriority,
        dueAtMillis: Long?,
        isLivePinned: Boolean,
        subTaskTitles: List<Pair<Long, Pair<String, Boolean>>>
    ): Long {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return -1L

        val taskId = if (existingId != null && existingId > 0L) {
            val current = taskDao.getTaskById(existingId)
            val updated = (current ?: ReminderTaskEntity(id = existingId, title = cleanTitle)).copy(
                title = cleanTitle,
                notes = notes.trim(),
                category = category,
                priority = priority,
                dueAtMillis = dueAtMillis,
                isLivePinned = isLivePinned
            )
            taskDao.updateTask(updated)
            taskDao.deleteSubTasksForTask(existingId)
            existingId
        } else {
            taskDao.insertTask(
                ReminderTaskEntity(
                    title = cleanTitle,
                    notes = notes.trim(),
                    category = category,
                    priority = priority,
                    dueAtMillis = dueAtMillis,
                    isLivePinned = isLivePinned
                )
            )
        }

        val cleanedSubTasks = subTaskTitles
            .mapNotNull { (_, pair) ->
                val text = pair.first.trim()
                if (text.isEmpty()) null else text to pair.second
            }
            .mapIndexed { idx, (text, done) ->
                SubTaskEntity(
                    taskId = taskId,
                    title = text,
                    isDone = done,
                    position = idx
                )
            }

        if (cleanedSubTasks.isNotEmpty()) {
            taskDao.insertSubTasks(cleanedSubTasks)
        }

        val persisted = taskDao.getTaskById(taskId)
        if (persisted != null) {
            alarmScheduler.scheduleForTask(persisted)
        }

        if (isLivePinned) {
            settingsStore.setActiveFocusTaskId(taskId)
        }

        syncLiveNotificationBar()
        return taskId
    }

    suspend fun completeTask(taskId: Long) {
        taskDao.markTaskCompleted(taskId)
        alarmScheduler.cancelForTask(taskId)
        syncLiveNotificationBar()
    }

    suspend fun restoreTask(taskId: Long, pinLive: Boolean = true) {
        taskDao.restoreTask(taskId, pinLive)
        if (pinLive) {
            settingsStore.setActiveFocusTaskId(taskId)
        }
        taskDao.getTaskById(taskId)?.let { alarmScheduler.scheduleForTask(it) }
        syncLiveNotificationBar()
    }

    suspend fun toggleLivePin(taskId: Long, pinLive: Boolean) {
        taskDao.setLivePinned(taskId, pinLive)
        if (pinLive) {
            settingsStore.setActiveFocusTaskId(taskId)
        }
        syncLiveNotificationBar()
    }

    suspend fun focusTaskInLiveCapsule(taskId: Long) {
        taskDao.setLivePinned(taskId, true)
        settingsStore.setActiveFocusTaskId(taskId)
        syncLiveNotificationBar()
    }

    suspend fun cycleNextLiveFocus() {
        val pinned = taskDao.getActiveLivePinnedTasksOnce()
        if (pinned.size <= 1) return
        val currentId = settingsStore.getSettingsOnce().activeFocusTaskId
        val idx = pinned.indexOfFirst { it.task.id == currentId }
        val next = pinned[(idx + 1) % pinned.size]
        settingsStore.setActiveFocusTaskId(next.task.id)
        syncLiveNotificationBar()
    }

    suspend fun toggleSubTask(subTaskId: Long, isDone: Boolean) {
        taskDao.setSubTaskDone(subTaskId, isDone)
        syncLiveNotificationBar()
    }

    suspend fun snoozeTask(taskId: Long, minutes: Int = 10) {
        val newDue = System.currentTimeMillis() + minutes * 60_000L
        taskDao.snoozeTask(taskId, newDue)
        taskDao.getTaskById(taskId)?.let { alarmScheduler.scheduleForTask(it) }
        settingsStore.setActiveFocusTaskId(taskId)
        syncLiveNotificationBar()
    }

    suspend fun deleteTask(taskId: Long) {
        alarmScheduler.cancelForTask(taskId)
        taskDao.deleteTaskById(taskId)
        syncLiveNotificationBar()
    }

    suspend fun clearCompletedTasks() {
        taskDao.clearCompletedTasks()
    }

    suspend fun setSwipeGuardEnabled(enabled: Boolean) {
        settingsStore.setSwipeGuardEnabled(enabled)
        syncLiveNotificationBar()
    }

    suspend fun setPinEachTaskSeparately(enabled: Boolean) {
        settingsStore.setPinEachTaskSeparately(enabled)
        syncLiveNotificationBar()
    }

    suspend fun setShowChronometerInPill(enabled: Boolean) {
        settingsStore.setShowChronometerInPill(enabled)
        syncLiveNotificationBar()
    }

    suspend fun setVibrateOnTrigger(enabled: Boolean) {
        settingsStore.setVibrateOnTrigger(enabled)
    }

    fun triggerTestLiveAlert() {
        LivePinService.requestSync(context, LivePinService.ACTION_TEST_LIVE_ALERT)
    }

    fun syncLiveNotificationBar() {
        LivePinService.requestSync(context, LivePinService.ACTION_SYNC)
    }
}
