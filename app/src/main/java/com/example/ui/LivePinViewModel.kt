package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.LivePinSettings
import com.example.data.TaskCategory
import com.example.data.TaskPriority
import com.example.data.TaskRepository
import com.example.data.TaskWithSubTasks
import com.example.livealert.LiveCapabilitiesStatus
import com.example.livealert.LiveDiagnostics
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppTab {
    LIVE,
    DONE,
    SETUP
}

enum class TaskFilter {
    ALL_ACTIVE,
    PINNED_LIVE,
    SCHEDULED
}

data class LivePinUiState(
    val activeTasks: List<TaskWithSubTasks> = emptyList(),
    val completedTasks: List<TaskWithSubTasks> = emptyList(),
    val settings: LivePinSettings = LivePinSettings(),
    val selectedFilter: TaskFilter = TaskFilter.ALL_ACTIVE,
    val nowMillis: Long = System.currentTimeMillis(),
    val capabilities: LiveCapabilitiesStatus? = null
) {
    val livePinnedTasks: List<TaskWithSubTasks>
        get() = activeTasks.filter { it.task.isLivePinned }

    val focusTask: TaskWithSubTasks?
        get() = livePinnedTasks.firstOrNull { it.task.id == settings.activeFocusTaskId }
            ?: livePinnedTasks.firstOrNull()

    val filteredActiveTasks: List<TaskWithSubTasks>
        get() = when (selectedFilter) {
            TaskFilter.ALL_ACTIVE -> activeTasks
            TaskFilter.PINNED_LIVE -> activeTasks.filter { it.task.isLivePinned }
            TaskFilter.SCHEDULED -> activeTasks.filter { it.task.dueAtMillis != null }
        }
}

class LivePinViewModel(
    private val repository: TaskRepository
) : ViewModel() {

    private val selectedFilter = MutableStateFlow(TaskFilter.ALL_ACTIVE)
    private val capabilitiesFlow = MutableStateFlow<LiveCapabilitiesStatus?>(null)

    private val tickerFlow = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1_000L)
        }
    }

    val uiState: StateFlow<LivePinUiState> = combine(
        repository.activeTasks,
        repository.completedTasks,
        repository.settings,
        selectedFilter,
        tickerFlow,
        capabilitiesFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        LivePinUiState(
            activeTasks = values[0] as List<TaskWithSubTasks>,
            completedTasks = values[1] as List<TaskWithSubTasks>,
            settings = values[2] as LivePinSettings,
            selectedFilter = values[3] as TaskFilter,
            nowMillis = values[4] as Long,
            capabilities = values[5] as LiveCapabilitiesStatus?
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LivePinUiState()
    )

    fun refreshDiagnostics(context: Context) {
        val status = LiveDiagnostics.inspect(context)
        capabilitiesFlow.value = status
        if (status.notificationsGranted) {
            repository.syncLiveNotificationBar()
        }
    }

    fun selectFilter(filter: TaskFilter) {
        selectedFilter.value = filter
    }

    fun saveTask(
        existingId: Long?,
        title: String,
        notes: String,
        category: TaskCategory,
        priority: TaskPriority,
        dueAtMillis: Long?,
        isLivePinned: Boolean,
        subTasks: List<Pair<Long, Pair<String, Boolean>>>
    ) {
        viewModelScope.launch {
            repository.saveTask(
                existingId = existingId,
                title = title,
                notes = notes,
                category = category,
                priority = priority,
                dueAtMillis = dueAtMillis,
                isLivePinned = isLivePinned,
                subTaskTitles = subTasks
            )
        }
    }

    fun completeTask(taskId: Long) {
        viewModelScope.launch { repository.completeTask(taskId) }
    }

    fun restoreTask(taskId: Long, pinLive: Boolean = true) {
        viewModelScope.launch { repository.restoreTask(taskId, pinLive) }
    }

    fun toggleLivePin(taskId: Long, pinLive: Boolean) {
        viewModelScope.launch { repository.toggleLivePin(taskId, pinLive) }
    }

    fun focusTaskInCapsule(taskId: Long) {
        viewModelScope.launch { repository.focusTaskInLiveCapsule(taskId) }
    }

    fun cycleNextLiveFocus() {
        viewModelScope.launch { repository.cycleNextLiveFocus() }
    }

    fun toggleSubTask(subTaskId: Long, isDone: Boolean) {
        viewModelScope.launch { repository.toggleSubTask(subTaskId, isDone) }
    }

    fun snoozeTask(taskId: Long, minutes: Int = 10) {
        viewModelScope.launch { repository.snoozeTask(taskId, minutes) }
    }

    fun deleteTask(taskId: Long) {
        viewModelScope.launch { repository.deleteTask(taskId) }
    }

    fun clearCompletedTasks() {
        viewModelScope.launch { repository.clearCompletedTasks() }
    }

    fun setSwipeGuardEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setSwipeGuardEnabled(enabled) }
    }

    fun setPinEachTaskSeparately(enabled: Boolean) {
        viewModelScope.launch { repository.setPinEachTaskSeparately(enabled) }
    }

    fun setShowChronometerInPill(enabled: Boolean) {
        viewModelScope.launch { repository.setShowChronometerInPill(enabled) }
    }

    fun setVibrateOnTrigger(enabled: Boolean) {
        viewModelScope.launch { repository.setVibrateOnTrigger(enabled) }
    }

    fun triggerTestLiveAlert() {
        repository.triggerTestLiveAlert()
    }

    class Factory(private val repository: TaskRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(LivePinViewModel::class.java)) {
                return LivePinViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
