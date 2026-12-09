package com.example.capsule

import android.graphics.Color
import com.example.data.LivePinSettings
import com.example.data.TaskDao
import com.example.data.TaskPriority
import com.example.data.TaskWithSubTasks
import com.example.data.SettingsDataStore
import com.example.livealert.ReminderAlarmScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * Concrete [ReminderProvider] for the Task Manager module.
 * Translates active live-pinned reminders, sub-task checklists, and app-linked alerts
 * into generic [CapsuleItem] payloads and handles task actions dispatched from any capsule surface.
 */
class TaskManagerReminderProvider(
    private val taskDao: TaskDao,
    private val settingsStore: SettingsDataStore,
    private val alarmScheduler: ReminderAlarmScheduler
) : ReminderProvider {

    override val providerId: String = PROVIDER_ID
    override val displayName: String = "Tasks"
    override val description: String = "Pinned reminders, checklists, and alerts from other apps."
    override val basePriority: Int = 80

    override fun observeCapsuleItem(): Flow<CapsuleItem?> {
        return combine(
            taskDao.observeActiveTasks(),
            settingsStore.settingsFlow
        ) { activeTasks, settings ->
            val pinned = activeTasks.filter { it.task.isLivePinned }
            buildCapsuleItem(pinned, settings, System.currentTimeMillis())
        }
    }

    override suspend fun getCurrentCapsuleItem(nowMillis: Long): CapsuleItem? {
        val pinned = taskDao.getActiveLivePinnedTasksOnce()
        val settings = settingsStore.getSettingsOnce()
        return buildCapsuleItem(pinned, settings, nowMillis)
    }

    override suspend fun handleAction(action: CapsuleAction) {
        if (action.providerId != providerId) return
        val taskId = action.targetId.toLongOrNull() ?: -1L
        when (action.actionId) {
            ACTION_COMPLETE -> {
                if (taskId > 0L) {
                    val nextId = com.example.data.TaskRepository.completeTaskAndSpawnNext(
                        taskDao = taskDao,
                        alarmScheduler = alarmScheduler,
                        taskId = taskId
                    )
                    if (nextId != null) {
                        settingsStore.setActiveFocusTaskId(nextId)
                    }
                }
            }

            ACTION_SNOOZE -> {
                if (taskId > 0L) {
                    val mins = action.payload.toIntOrNull()
                        ?: settingsStore.getSettingsOnce().defaultSnoozeMinutes.coerceIn(5, 60)
                    val now = System.currentTimeMillis()
                    val newDue = now + mins * 60_000L
                    taskDao.snoozeTask(taskId, newDue, now)
                    taskDao.getTaskById(taskId)?.let { alarmScheduler.scheduleForTask(it) }
                    settingsStore.setActiveFocusTaskId(taskId)
                }
            }

            ACTION_SET_TIMER -> {
                if (taskId > 0L) {
                    val mins = (action.payload.toIntOrNull() ?: 15).coerceIn(1, 240)
                    val now = System.currentTimeMillis()
                    val newDue = now + mins * 60_000L
                    taskDao.snoozeTask(taskId, newDue, now)
                    taskDao.getTaskById(taskId)?.let { alarmScheduler.scheduleForTask(it) }
                    settingsStore.setActiveFocusTaskId(taskId)
                }
            }

            ACTION_NEXT -> {
                val pinned = taskDao.getActiveLivePinnedTasksOnce()
                if (pinned.size > 1) {
                    val currentId = settingsStore.getSettingsOnce().activeFocusTaskId
                    val currentIndex = pinned.indexOfFirst { it.task.id == currentId }
                    val nextIndex = if (currentIndex == -1) 1 else (currentIndex + 1) % pinned.size
                    settingsStore.setActiveFocusTaskId(pinned[nextIndex].task.id)
                }
            }

            ACTION_SELECT_FOCUS -> {
                if (taskId > 0L) {
                    taskDao.setLivePinned(taskId, true)
                    settingsStore.setActiveFocusTaskId(taskId)
                }
            }
        }
    }

    private fun buildCapsuleItem(
        pinnedTasks: List<TaskWithSubTasks>,
        settings: LivePinSettings,
        nowMillis: Long
    ): CapsuleItem {
        val accentDefault = settings.accentPreset.primaryHex.toInt()
        if (pinnedTasks.isEmpty()) {
            return CapsuleItem(
                providerId = providerId,
                tabLabel = "Tasks",
                title = "No reminder pinned right now",
                subtitle = "Pin any task or alert from WhatsApp, Gmail, Calendar, Calls, or any app.",
                collapsedStatText = "+PIN",
                accentColorArgb = Color.parseColor("#00D49E"),
                badgeSymbol = "✓",
                isUrgent = false,
                isActiveContent = false,
                priorityScore = 10,
                openAppTarget = CapsuleNavigationTarget.QUICK_ADD_REMINDER
            )
        }

        val focus = pinnedTasks.firstOrNull { it.task.id == settings.activeFocusTaskId }
            ?: pinnedTasks.first()
        val timeProgress = focus.timeProgress(nowMillis)
        val isOverdue = timeProgress?.isOverdue == true
        val isHigh = focus.task.priority == TaskPriority.HIGH
        val sourceApp = focus.task.sourceApp.trim()
        val focusIndex = pinnedTasks.indexOfFirst { it.task.id == focus.task.id }.coerceAtLeast(0)
        val queuePart = if (pinnedTasks.size > 1) " • ${focusIndex + 1}/${pinnedTasks.size}" else ""

        val accentColor = when {
            isOverdue -> Color.parseColor("#EB0028")
            else -> accentDefault
        }

        val badgeSymbol = when {
            sourceApp.isNotEmpty() -> sourceApp.first().uppercase()
            else -> pinnedTasks.size.toString()
        }

        val collapsedStat = when {
            isOverdue -> "DUE"
            timeProgress != null -> CapsuleTimeFormat.compactCountdown(timeProgress.remainingMillis)
            focus.totalSubTaskCount > 0 -> "${focus.completedSubTaskCount}/${focus.totalSubTaskCount}"
            pinnedTasks.size > 1 -> "1/${pinnedTasks.size}"
            else -> "PIN"
        }

        val subtitle = when {
            timeProgress != null -> buildString {
                if (sourceApp.isNotEmpty()) append("$sourceApp • ")
                if (isOverdue) append("Overdue") else append("${timeProgress.percent}% elapsed")
                if (isHigh && !isOverdue) append(" • High")
                append(queuePart)
            }
            focus.totalSubTaskCount > 0 -> buildString {
                if (sourceApp.isNotEmpty()) append("$sourceApp • ")
                if (isHigh) append("High Priority • ")
                append("${focus.completedSubTaskCount}/${focus.totalSubTaskCount} steps")
                append(queuePart)
            }
            else -> buildString {
                if (sourceApp.isNotEmpty()) append("$sourceApp • ")
                if (isHigh) append("High Priority • ")
                append(focus.task.category.label)
                append(queuePart)
            }
        }

        val progress = when {
            timeProgress != null -> CapsuleProgress(
                fraction = timeProgress.fraction,
                leftLabel = CapsuleTimeFormat.shortClock(timeProgress.elapsedMillis),
                rightLabel = if (isOverdue) "DUE NOW" else "${CapsuleTimeFormat.shortClock(timeProgress.remainingMillis)} left",
                startMillis = timeProgress.startMillis,
                endMillis = timeProgress.dueAtMillis,
                isTicking = !isOverdue,
                isOverdue = isOverdue
            )
            focus.totalSubTaskCount > 0 -> CapsuleProgress(
                fraction = focus.progressFraction.coerceIn(0.05f, 1f),
                leftLabel = "${focus.completedSubTaskCount}/${focus.totalSubTaskCount} steps",
                rightLabel = "${(focus.progressFraction * 100).toInt()}%",
                isTicking = false,
                isOverdue = false
            )
            else -> {
                val activeElapsed = (nowMillis - focus.task.createdAtMillis).coerceAtLeast(0L)
                CapsuleProgress(
                    fraction = 0.28f,
                    leftLabel = "Active ${CapsuleTimeFormat.shortClock(activeElapsed)}",
                    rightLabel = "PINNED",
                    isTicking = false,
                    isOverdue = false
                )
            }
        }

        val snoozeMins = settings.defaultSnoozeMinutes.coerceIn(5, 60)
        val completeAction = CapsuleAction(
            providerId = providerId,
            actionId = ACTION_COMPLETE,
            targetId = focus.task.id.toString()
        )
        val primaryActions = buildList {
            add(
                CapsuleActionButton(
                    label = "✓ Mark Done",
                    action = completeAction,
                    tone = CapsuleButtonTone.POSITIVE,
                    weight = 1.3f
                )
            )
            add(
                CapsuleActionButton(
                    label = "+${snoozeMins}m",
                    action = CapsuleAction(
                        providerId = providerId,
                        actionId = ACTION_SNOOZE,
                        targetId = focus.task.id.toString(),
                        payload = snoozeMins.toString()
                    ),
                    tone = CapsuleButtonTone.NEUTRAL,
                    weight = 0.8f
                )
            )
            if (pinnedTasks.size > 1) {
                add(
                    CapsuleActionButton(
                        label = "Next →",
                        action = CapsuleAction(providerId = providerId, actionId = ACTION_NEXT),
                        tone = CapsuleButtonTone.NEUTRAL,
                        weight = 0.8f
                    )
                )
            }
        }

        val quickChips = if (timeProgress == null) {
            listOf(10, 15, 30, 60).map { mins ->
                CapsuleActionButton(
                    label = if (mins == 60) "+1h" else "+${mins}m",
                    action = CapsuleAction(
                        providerId = providerId,
                        actionId = ACTION_SET_TIMER,
                        targetId = focus.task.id.toString(),
                        payload = mins.toString()
                    ),
                    tone = CapsuleButtonTone.NEUTRAL
                )
            }
        } else {
            emptyList()
        }

        val otherPending = pinnedTasks.filter { it.task.id != focus.task.id }.take(3)
        val queueItems = otherPending.map { queued ->
            val qHigh = queued.task.priority == TaskPriority.HIGH
            val qSource = queued.task.sourceApp.trim()
            val qLabel = buildString {
                if (qSource.isNotEmpty()) append("[$qSource] ")
                append(queued.task.title)
            }
            val qDue = queued.timeProgress(nowMillis)
            CapsuleQueueItem(
                id = queued.task.id.toString(),
                label = qLabel,
                trailingText = qDue?.let {
                    if (it.isOverdue) "DUE" else CapsuleTimeFormat.compactCountdown(it.remainingMillis)
                },
                isHighlighted = qHigh || qDue?.isOverdue == true,
                onClickAction = CapsuleAction(
                    providerId = providerId,
                    actionId = ACTION_SELECT_FOCUS,
                    targetId = queued.task.id.toString()
                ),
                onCheckAction = CapsuleAction(
                    providerId = providerId,
                    actionId = ACTION_COMPLETE,
                    targetId = queued.task.id.toString()
                )
            )
        }

        val earliestUpcomingDue = pinnedTasks
            .mapNotNull { it.task.dueAtMillis }
            .filter { it > nowMillis }
            .minOrNull()

        val score = when {
            isOverdue -> 115
            isHigh -> 98
            else -> basePriority
        }

        return CapsuleItem(
            providerId = providerId,
            tabLabel = "Tasks (${pinnedTasks.size})",
            title = focus.task.title,
            subtitle = subtitle,
            collapsedStatText = collapsedStat,
            accentColorArgb = accentColor,
            badgeSymbol = badgeSymbol,
            isUrgent = isOverdue || isHigh,
            isActiveContent = true,
            priorityScore = score,
            progress = progress,
            warningBanner = if (isOverdue) "This pinned reminder is overdue — complete or snooze it now." else null,
            quickTapAction = completeAction,
            primaryActions = primaryActions,
            quickChipsLabel = if (quickChips.isNotEmpty()) "TIMER:" else null,
            quickChips = quickChips,
            queueSectionTitle = if (queueItems.isNotEmpty()) "UP NEXT (${pinnedTasks.size - 1})" else null,
            queueItems = queueItems,
            openAppTarget = CapsuleNavigationTarget.MAIN,
            nextUrgentTransitionMillis = earliestUpcomingDue
        )
    }

    companion object {
        const val PROVIDER_ID = "task_manager"
        const val ACTION_COMPLETE = "complete"
        const val ACTION_SNOOZE = "snooze"
        const val ACTION_SET_TIMER = "set_timer"
        const val ACTION_NEXT = "next"
        const val ACTION_SELECT_FOCUS = "select_focus"
    }
}
