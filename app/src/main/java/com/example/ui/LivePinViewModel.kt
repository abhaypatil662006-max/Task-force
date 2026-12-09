package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.budget.ParsedTransaction
import com.example.budget.TransactionMessageParser
import com.example.budget.UpiStatementParseOutcome
import com.example.capsule.CapsuleAction
import com.example.capsule.CapsuleSnapshot
import com.example.capsule.LiveCapsuleRegistry
import com.example.data.AppBackdropStyle
import com.example.data.BackupOperationResult
import com.example.data.CapsuleRightStyle
import com.example.data.DailySpendSummary
import com.example.data.DaySpendHistory
import com.example.data.ExpenseCategory
import com.example.data.ExpenseEntryEntity
import com.example.data.LivePinSettings
import com.example.data.MonthlySpendSummary
import com.example.data.PeopleDuesSummary
import com.example.data.PersonDueEntity
import com.example.data.TaskCategory
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.data.TaskRepository
import com.example.data.TaskWithSubTasks
import com.example.data.TransactionImportResult
import com.example.data.WeeklyProductivityCalculator
import com.example.data.WeeklyProductivitySummary
import com.example.data.WeeklySpendBucket
import com.example.data.currentMonthKey
import com.example.data.formatMonthLabel
import com.example.data.todayDayKey
import com.example.livealert.LiveCapabilitiesStatus
import com.example.livealert.LiveDiagnostics
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppTab {
    LIVE,
    MONEY,
    LEDGER,
    DONE,
    SETUP
}

enum class TaskFilter {
    ALL_ACTIVE,
    HIGH_PRIORITY,
    PINNED_LIVE,
    SCHEDULED
}

enum class TaskSortMode(val label: String) {
    PRIORITY("Priority"),
    PINNED_FIRST("Pinned"),
    DUE_SOON("Due Soon")
}

data class LivePinUiState(
    val activeTasks: List<TaskWithSubTasks> = emptyList(),
    val completedTasks: List<TaskWithSubTasks> = emptyList(),
    val settings: LivePinSettings = LivePinSettings(),
    val selectedFilter: TaskFilter = TaskFilter.ALL_ACTIVE,
    val selectedSortMode: TaskSortMode = TaskSortMode.PRIORITY,
    val nowMillis: Long = System.currentTimeMillis(),
    val capabilities: LiveCapabilitiesStatus? = null,
    val dailySpendSummary: DailySpendSummary = DailySpendSummary(),
    val monthlySpendSummary: MonthlySpendSummary = MonthlySpendSummary(),
    val allExpenses: List<ExpenseEntryEntity> = emptyList(),
    val peopleDuesSummary: PeopleDuesSummary = PeopleDuesSummary(),
    val capsuleSnapshot: CapsuleSnapshot = CapsuleSnapshot(),
    val weeklyProductivitySummary: WeeklyProductivitySummary = WeeklyProductivitySummary()
) {
    val livePinnedTasks: List<TaskWithSubTasks>
        get() = activeTasks.filter { it.task.isLivePinned }

    val highPriorityCount: Int
        get() = activeTasks.count { it.task.priority == TaskPriority.HIGH }

    val mediumPriorityCount: Int
        get() = activeTasks.count { it.task.priority == TaskPriority.MEDIUM }

    val lowPriorityCount: Int
        get() = activeTasks.count { it.task.priority == TaskPriority.LOW }

    val focusTask: TaskWithSubTasks?
        get() = livePinnedTasks.firstOrNull { it.task.id == settings.activeFocusTaskId }
            ?: livePinnedTasks.firstOrNull()

    val filteredActiveTasks: List<TaskWithSubTasks>
        get() {
            val base = when (selectedFilter) {
                TaskFilter.ALL_ACTIVE -> activeTasks
                TaskFilter.HIGH_PRIORITY -> activeTasks.filter { it.task.priority == TaskPriority.HIGH }
                TaskFilter.PINNED_LIVE -> activeTasks.filter { it.task.isLivePinned }
                TaskFilter.SCHEDULED -> activeTasks.filter { it.task.dueAtMillis != null }
            }
            return when (selectedSortMode) {
                TaskSortMode.PRIORITY -> base.sortedWith(
                    compareByDescending<TaskWithSubTasks> { it.task.priority.weight }
                        .thenByDescending { it.timeProgress(nowMillis)?.isOverdue == true }
                        .thenByDescending { it.task.isLivePinned }
                        .thenBy { it.task.dueAtMillis ?: Long.MAX_VALUE }
                        .thenByDescending { it.task.createdAtMillis }
                )
                TaskSortMode.PINNED_FIRST -> base.sortedWith(
                    compareByDescending<TaskWithSubTasks> { it.task.isLivePinned }
                        .thenByDescending { it.task.priority.weight }
                        .thenBy { it.task.dueAtMillis ?: Long.MAX_VALUE }
                        .thenByDescending { it.task.createdAtMillis }
                )
                TaskSortMode.DUE_SOON -> base.sortedWith(
                    compareBy<TaskWithSubTasks> { it.task.dueAtMillis ?: Long.MAX_VALUE }
                        .thenByDescending { it.task.priority.weight }
                        .thenByDescending { it.task.isLivePinned }
                        .thenByDescending { it.task.createdAtMillis }
                )
            }
        }
}

class LivePinViewModel(
    private val repository: TaskRepository,
    private val capsuleRegistry: LiveCapsuleRegistry
) : ViewModel() {

    private val selectedFilter = MutableStateFlow(TaskFilter.ALL_ACTIVE)
    private val selectedSortMode = MutableStateFlow(TaskSortMode.PRIORITY)
    private val filterAndSortFlow = combine(selectedFilter, selectedSortMode) { filter, sort ->
        filter to sort
    }
    private val capabilitiesFlow = MutableStateFlow<LiveCapabilitiesStatus?>(null)
    private var lastClipboardTextHash: Int? = null

    private val tickerFlow = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1_000L)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val currentMonthExpensesFlow = tickerFlow
        .map { currentMonthKey(it) }
        .distinctUntilChanged()
        .flatMapLatest { monthKey -> repository.observeExpensesForMonth(monthKey) }

    val uiState: StateFlow<LivePinUiState> = combine(
        repository.activeTasks,
        repository.completedTasks,
        repository.settings,
        filterAndSortFlow,
        tickerFlow,
        capabilitiesFlow,
        repository.allExpenses,
        currentMonthExpensesFlow,
        capsuleRegistry.observeSnapshot(),
        repository.personDues
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val settings = values[2] as LivePinSettings
        @Suppress("UNCHECKED_CAST")
        val (filter, sortMode) = values[3] as Pair<TaskFilter, TaskSortMode>
        val nowMillis = values[4] as Long
        @Suppress("UNCHECKED_CAST")
        val allExpenses = values[6] as List<ExpenseEntryEntity>
        @Suppress("UNCHECKED_CAST")
        val monthExpenses = values[7] as List<ExpenseEntryEntity>
        val capsuleSnapshot = values[8] as CapsuleSnapshot
        @Suppress("UNCHECKED_CAST")
        val personDues = values[9] as List<PersonDueEntity>
        val todayKey = todayDayKey(nowMillis)
        val todayEntries = allExpenses.filter { it.dayKey == todayKey }
        val history = buildRecentHistory(allExpenses, todayKey)
        val spendSummary = DailySpendSummary(
            dayKey = todayKey,
            dailyBudget = settings.dailyBudgetAmount,
            currencySymbol = settings.currencySymbol,
            spentToday = todayEntries.sumOf { it.amount },
            todayEntries = todayEntries,
            recentHistory = history
        )
        val monthlySummary = buildMonthlySummary(
            monthExpenses = monthExpenses,
            settings = settings,
            nowMillis = nowMillis
        )
        val peopleSummary = PeopleDuesSummary(
            currencySymbol = settings.currencySymbol,
            entries = personDues
        )
        @Suppress("UNCHECKED_CAST")
        val activeTasks = values[0] as List<TaskWithSubTasks>
        @Suppress("UNCHECKED_CAST")
        val completedTasks = values[1] as List<TaskWithSubTasks>
        val productivitySummary = WeeklyProductivityCalculator.calculate(
            activeTasks = activeTasks,
            completedTasks = completedTasks,
            nowMillis = nowMillis
        )
        LivePinUiState(
            activeTasks = activeTasks,
            completedTasks = completedTasks,
            settings = settings,
            selectedFilter = filter,
            selectedSortMode = sortMode,
            nowMillis = nowMillis,
            capabilities = values[5] as LiveCapabilitiesStatus?,
            dailySpendSummary = spendSummary,
            monthlySpendSummary = monthlySummary,
            allExpenses = allExpenses,
            peopleDuesSummary = peopleSummary,
            capsuleSnapshot = capsuleSnapshot,
            weeklyProductivitySummary = productivitySummary
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LivePinUiState()
    )

    fun dispatchCapsuleAction(action: CapsuleAction) {
        viewModelScope.launch {
            capsuleRegistry.dispatchAction(action)
        }
    }

    fun selectCapsuleProvider(providerId: String) {
        capsuleRegistry.selectProvider(providerId)
        repository.syncLiveNotificationBar()
    }

    private fun buildMonthlySummary(
        monthExpenses: List<ExpenseEntryEntity>,
        settings: LivePinSettings,
        nowMillis: Long
    ): MonthlySpendSummary {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH).coerceAtLeast(28)
        val currentDay = cal.get(Calendar.DAY_OF_MONTH).coerceIn(1, daysInMonth)
        val monthKey = currentMonthKey(nowMillis)
        val effectiveBudget = if (settings.monthlyBudgetAmount > 0.0) {
            settings.monthlyBudgetAmount
        } else {
            settings.dailyBudgetAmount * daysInMonth
        }

        val weekCount = if (daysInMonth > 28) 5 else 4
        val currentWeekIndex = ((currentDay - 1) / 7).coerceIn(0, weekCount - 1)
        val spentByWeek = DoubleArray(weekCount)

        monthExpenses.forEach { entry ->
            val dayOfMonth = entry.dayKey.substringAfterLast("-").toIntOrNull()?.coerceIn(1, daysInMonth) ?: 1
            val bucketIdx = ((dayOfMonth - 1) / 7).coerceIn(0, weekCount - 1)
            spentByWeek[bucketIdx] += entry.amount
        }

        val weeklyBuckets = (0 until weekCount).map { idx ->
            val startDay = idx * 7 + 1
            val endDay = ((idx + 1) * 7).coerceAtMost(daysInMonth)
            val daysInBucket = (endDay - startDay + 1).coerceAtLeast(1)
            val weekTarget = effectiveBudget * (daysInBucket.toDouble() / daysInMonth.toDouble())
            WeeklySpendBucket(
                weekIndex = idx,
                label = "W${idx + 1}",
                spent = spentByWeek[idx],
                target = weekTarget,
                isCurrentWeek = idx == currentWeekIndex
            )
        }

        return MonthlySpendSummary(
            monthKey = monthKey,
            monthLabel = formatMonthLabel(nowMillis),
            daysInMonth = daysInMonth,
            currentDayOfMonth = currentDay,
            dailyBudget = settings.dailyBudgetAmount,
            customMonthlyBudget = settings.monthlyBudgetAmount,
            currencySymbol = settings.currencySymbol,
            spentThisMonth = monthExpenses.sumOf { it.amount },
            monthEntries = monthExpenses,
            weeklyBuckets = weeklyBuckets
        )
    }

    private fun buildRecentHistory(
        allExpenses: List<ExpenseEntryEntity>,
        todayKey: String
    ): List<DaySpendHistory> {
        val parseFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val labelFmt = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
        return allExpenses
            .groupBy { it.dayKey }
            .entries
            .sortedByDescending { it.key }
            .take(7)
            .map { (dayKey, items) ->
                val label = if (dayKey == todayKey) {
                    "Today"
                } else {
                    runCatching { parseFmt.parse(dayKey)?.let { labelFmt.format(it) } }.getOrNull() ?: dayKey
                }
                DaySpendHistory(
                    dayKey = dayKey,
                    displayLabel = label,
                    totalSpent = items.sumOf { it.amount },
                    entryCount = items.size
                )
            }
    }

    fun refreshDiagnostics(context: Context) {
        val status = LiveDiagnostics.inspect(context)
        capabilitiesFlow.value = status
        if (status.notificationsGranted || status.overlayPermissionGranted) {
            repository.syncLiveNotificationBar()
        }
    }

    fun selectFilter(filter: TaskFilter) {
        selectedFilter.value = filter
    }

    fun selectSortMode(mode: TaskSortMode) {
        selectedSortMode.value = mode
    }

    fun updateTaskPriority(taskId: Long, priority: TaskPriority) {
        viewModelScope.launch { repository.updateTaskPriority(taskId, priority) }
    }

    fun saveTask(
        existingId: Long?,
        title: String,
        notes: String,
        category: TaskCategory,
        priority: TaskPriority,
        dueAtMillis: Long?,
        isLivePinned: Boolean,
        subTasks: List<Pair<Long, Pair<String, Boolean>>>,
        sourceApp: String = "",
        recurrence: TaskRecurrence = TaskRecurrence.NONE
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
                subTaskTitles = subTasks,
                sourceApp = sourceApp,
                recurrence = recurrence
            )
        }
    }

    fun quickAddTask(
        title: String,
        pinLive: Boolean = true,
        dueAtMillis: Long? = null,
        priority: TaskPriority = TaskPriority.MEDIUM,
        sourceApp: String = ""
    ) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repository.saveTask(
                existingId = null,
                title = clean,
                notes = "",
                category = TaskCategory.URGENT,
                priority = priority,
                dueAtMillis = dueAtMillis,
                isLivePinned = pinLive,
                subTaskTitles = emptyList(),
                sourceApp = sourceApp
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

    fun cyclePreviousLiveFocus() {
        viewModelScope.launch { repository.cyclePreviousLiveFocus() }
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

    fun restoreDeletedTask(snapshot: TaskWithSubTasks) {
        viewModelScope.launch { repository.restoreDeletedTask(snapshot) }
    }

    fun clearCompletedTasks() {
        viewModelScope.launch { repository.clearCompletedTasks() }
    }

    fun setSwipeGuardEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setSwipeGuardEnabled(enabled) }
    }

    fun setFloatingIslandOverlayEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setFloatingIslandOverlayEnabled(enabled) }
    }

    fun setKeepPinnedWhenEmpty(enabled: Boolean) {
        viewModelScope.launch { repository.setKeepPinnedWhenEmpty(enabled) }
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

    fun setThemeMode(mode: com.example.data.AppThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setAccentPreset(preset: com.example.data.AccentPreset) {
        viewModelScope.launch { repository.setAccentPreset(preset) }
    }

    fun setGlossIntensity(intensity: com.example.data.GlossIntensity) {
        viewModelScope.launch { repository.setGlossIntensity(intensity) }
    }

    fun setCardTranslucency(translucency: Float) {
        viewModelScope.launch { repository.setCardTranslucency(translucency) }
    }

    fun setCardRoundness(roundness: com.example.data.CardRoundness) {
        viewModelScope.launch { repository.setCardRoundness(roundness) }
    }

    fun setCardDensity(density: com.example.data.CardDensity) {
        viewModelScope.launch { repository.setCardDensity(density) }
    }

    fun setAuroraEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setAuroraEnabled(enabled) }
    }

    fun setFluidMotionEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setFluidMotionEnabled(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setHapticsEnabled(enabled) }
    }

    fun setDefaultSnoozeMinutes(minutes: Int) {
        viewModelScope.launch { repository.setDefaultSnoozeMinutes(minutes) }
    }

    fun addExpense(
        amount: Double,
        title: String,
        category: ExpenseCategory = ExpenseCategory.FOOD,
        note: String = "",
        paidTo: String = "",
        year: Int? = null,
        month: Int? = null,
        dayOfMonth: Int? = null
    ) {
        viewModelScope.launch {
            repository.addExpense(
                amount = amount,
                title = title,
                category = category,
                note = note,
                paidTo = paidTo,
                year = year,
                month = month,
                dayOfMonth = dayOfMonth
            )
        }
    }

    fun updateExpense(
        existing: ExpenseEntryEntity,
        amount: Double,
        title: String,
        paidTo: String,
        category: ExpenseCategory,
        note: String,
        year: Int,
        month: Int,
        dayOfMonth: Int
    ) {
        viewModelScope.launch {
            repository.updateExpense(
                existing = existing,
                amount = amount,
                title = title,
                paidTo = paidTo,
                category = category,
                note = note,
                year = year,
                month = month,
                dayOfMonth = dayOfMonth
            )
        }
    }

    fun deleteExpense(expenseId: Long) {
        viewModelScope.launch { repository.deleteExpense(expenseId) }
    }

    fun restoreExpense(entry: ExpenseEntryEntity) {
        viewModelScope.launch { repository.restoreExpense(entry) }
    }

    fun clearTodayExpenses() {
        viewModelScope.launch { repository.clearTodayExpenses() }
    }

    fun addPersonDue(
        personName: String,
        amount: Double,
        note: String = "",
        alsoLogExpenseToday: Boolean = false
    ) {
        viewModelScope.launch {
            repository.addPersonDue(personName, amount, note, alsoLogExpenseToday)
        }
    }

    fun recordPersonPayment(id: Long, receivedDelta: Double) {
        viewModelScope.launch { repository.recordPersonPayment(id, receivedDelta) }
    }

    fun addMoreSpentOnPerson(
        id: Long,
        additionalAmount: Double,
        noteAppend: String = "",
        alsoLogExpenseToday: Boolean = false
    ) {
        viewModelScope.launch {
            repository.addMoreSpentOnPerson(id, additionalAmount, noteAppend, alsoLogExpenseToday)
        }
    }

    fun settlePersonDue(id: Long) {
        viewModelScope.launch { repository.settlePersonDue(id) }
    }

    fun deletePersonDue(id: Long) {
        viewModelScope.launch { repository.deletePersonDue(id) }
    }

    fun restorePersonDue(entry: PersonDueEntity) {
        viewModelScope.launch { repository.restorePersonDue(entry) }
    }

    fun clearSettledPersonDues() {
        viewModelScope.launch { repository.clearSettledPersonDues() }
    }

    fun setDailyBudget(amount: Double, currencySymbol: String) {
        viewModelScope.launch { repository.setDailyBudget(amount, currencySymbol) }
    }

    fun setMonthlyBudget(amount: Double) {
        viewModelScope.launch { repository.setMonthlyBudget(amount) }
    }

    fun setCategoryBudget(category: ExpenseCategory, amount: Double) {
        viewModelScope.launch { repository.setCategoryBudget(category, amount) }
    }

    fun exportBackupToUri(uri: Uri, onResult: (BackupOperationResult) -> Unit) {
        viewModelScope.launch {
            val result = repository.exportBackupToUri(uri)
            onResult(result)
        }
    }

    fun restoreBackupFromUri(uri: Uri, onResult: (BackupOperationResult) -> Unit) {
        viewModelScope.launch {
            val result = repository.restoreBackupFromUri(uri)
            onResult(result)
        }
    }

    fun exportExpensesCsvToUri(uri: Uri, onResult: (BackupOperationResult) -> Unit) {
        viewModelScope.launch {
            val result = repository.exportExpensesCsvToUri(uri)
            onResult(result)
        }
    }

    fun setPinDailyBudgetLive(enabled: Boolean) {
        viewModelScope.launch { repository.setPinDailyBudgetLive(enabled) }
    }

    fun setAutoTrackTransactionMessages(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoTrackTransactionMessages(enabled) }
    }

    fun importTransactionMessage(
        rawMessage: String,
        onResult: (ParsedTransaction?) -> Unit
    ) {
        viewModelScope.launch {
            val parsed = repository.importTransactionMessage(rawMessage)
            onResult(parsed)
        }
    }

    fun importTransactionMessages(
        rawBlock: String,
        onResult: (TransactionImportResult) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.importTransactionMessages(rawBlock)
            onResult(result)
        }
    }

    fun parseUpiStatementUri(
        uri: Uri,
        password: String = "",
        onResult: (UpiStatementParseOutcome) -> Unit
    ) {
        viewModelScope.launch {
            val outcome = repository.parseUpiStatementUri(uri, password)
            onResult(outcome)
        }
    }

    fun autoImportUpiStatementUri(
        uri: Uri,
        password: String = "",
        onResult: (UpiStatementParseOutcome, TransactionImportResult?) -> Unit
    ) {
        viewModelScope.launch {
            val outcome = repository.parseUpiStatementUri(uri, password)
            if (outcome.transactions.isNotEmpty()) {
                val imported = repository.importParsedTransactions(outcome.transactions)
                onResult(outcome, imported)
            } else {
                onResult(outcome, null)
            }
        }
    }

    fun importParsedTransactions(
        transactions: List<ParsedTransaction>,
        onResult: (TransactionImportResult) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.importParsedTransactions(transactions)
            onResult(result)
        }
    }

    /**
     * Checks clipboard text once per unique copied string. If auto-track is enabled and it contains
     * a debit SMS/UPI message, logs it automatically and invokes [onAutoLogged].
     */
    fun checkClipboardForTransaction(
        clipboardText: String?,
        autoTrackEnabled: Boolean,
        onAutoLogged: (TransactionImportResult) -> Unit
    ) {
        if (!autoTrackEnabled) return
        val clean = clipboardText?.trim().orEmpty()
        if (clean.length < 10) return
        val hash = clean.hashCode()
        if (lastClipboardTextHash == hash) return
        if (TransactionMessageParser.parseMultipleDebitTransactions(clean).isEmpty()) return

        lastClipboardTextHash = hash
        viewModelScope.launch {
            val result = repository.importTransactionMessages(clean)
            if (result.logged.isNotEmpty()) {
                onAutoLogged(result)
            }
        }
    }

    fun setCapsuleRightStyle(style: CapsuleRightStyle) {
        viewModelScope.launch { repository.setCapsuleRightStyle(style) }
    }

    fun setBackdropStyle(style: AppBackdropStyle) {
        viewModelScope.launch { repository.setBackdropStyle(style) }
    }

    fun setCustomBackdropPhoto(uri: Uri, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = repository.setCustomBackdropPhoto(uri)
            onComplete(ok)
        }
    }

    fun triggerTestLiveAlert() {
        repository.triggerTestLiveAlert()
    }

    class Factory(
        private val repository: TaskRepository,
        private val capsuleRegistry: LiveCapsuleRegistry
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(LivePinViewModel::class.java)) {
                return LivePinViewModel(repository, capsuleRegistry) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
