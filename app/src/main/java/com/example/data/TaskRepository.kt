package com.example.data

import android.content.Context
import android.net.Uri
import com.example.budget.ParsedTransaction
import com.example.budget.TransactionMessageParser
import com.example.budget.UpiHistoryImporter
import com.example.budget.UpiStatementParseOutcome
import com.example.livealert.LivePinService
import com.example.livealert.ReminderAlarmScheduler
import com.example.widget.LiveCapsuleWidgetProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

data class TransactionImportResult(
    val logged: List<ParsedTransaction>,
    val skippedDuplicates: Int
)

class TaskRepository(
    private val context: Context,
    private val taskDao: TaskDao,
    private val expenseDao: ExpenseDao,
    private val personDueDao: PersonDueDao,
    private val merchantRuleDao: MerchantRuleDao,
    private val settingsStore: SettingsDataStore,
    private val alarmScheduler: ReminderAlarmScheduler
) {
    val activeTasks: Flow<List<TaskWithSubTasks>> = taskDao.observeActiveTasks()
    val completedTasks: Flow<List<TaskWithSubTasks>> = taskDao.observeCompletedTasks()
    val completedCount: Flow<Int> = taskDao.observeCompletedCount()
    val recentExpenses: Flow<List<ExpenseEntryEntity>> = expenseDao.observeRecentExpenses()
    val allExpenses: Flow<List<ExpenseEntryEntity>> = expenseDao.observeAllExpenses()
    val personDues: Flow<List<PersonDueEntity>> = personDueDao.observeAllPersonDues()
    val merchantRules: Flow<List<MerchantRuleEntity>> = merchantRuleDao.observeAllRules()
    val settings: Flow<LivePinSettings> = settingsStore.settingsFlow

    fun observeExpensesForMonth(monthPrefix: String): Flow<List<ExpenseEntryEntity>> {
        return expenseDao.observeExpensesForMonth(monthPrefix)
    }

    suspend fun saveTask(
        existingId: Long?,
        title: String,
        notes: String,
        category: TaskCategory,
        priority: TaskPriority,
        dueAtMillis: Long?,
        isLivePinned: Boolean,
        subTaskTitles: List<Pair<Long, Pair<String, Boolean>>>,
        sourceApp: String = "",
        recurrence: TaskRecurrence = TaskRecurrence.NONE
    ): Long {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return -1L
        val cleanSourceApp = sourceApp.trim()

        val now = System.currentTimeMillis()
        val taskId = if (existingId != null && existingId > 0L) {
            val current = taskDao.getTaskById(existingId)
            val newTimerStart = when {
                dueAtMillis == null -> current?.timerStartMillis ?: now
                current?.dueAtMillis != dueAtMillis -> now
                else -> current.timerStartMillis.takeIf { it > 0L } ?: now
            }
            val updated = (current ?: ReminderTaskEntity(id = existingId, title = cleanTitle)).copy(
                title = cleanTitle,
                notes = notes.trim(),
                category = category,
                priority = priority,
                dueAtMillis = dueAtMillis,
                isLivePinned = isLivePinned,
                timerStartMillis = newTimerStart,
                sourceApp = cleanSourceApp,
                recurrence = recurrence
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
                    isLivePinned = isLivePinned,
                    createdAtMillis = now,
                    timerStartMillis = now,
                    sourceApp = cleanSourceApp,
                    recurrence = recurrence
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
        val spawnedNextId = completeTaskAndSpawnNext(taskDao, alarmScheduler, taskId)
        if (spawnedNextId != null) {
            settingsStore.setActiveFocusTaskId(spawnedNextId)
        }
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

    suspend fun updateTaskPriority(taskId: Long, priority: TaskPriority) {
        taskDao.updateTaskPriority(taskId, priority)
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

    suspend fun cyclePreviousLiveFocus() {
        val pinned = taskDao.getActiveLivePinnedTasksOnce()
        if (pinned.size <= 1) return
        val currentId = settingsStore.getSettingsOnce().activeFocusTaskId
        val idx = pinned.indexOfFirst { it.task.id == currentId }
        val prevIdx = if (idx <= 0) pinned.lastIndex else idx - 1
        settingsStore.setActiveFocusTaskId(pinned[prevIdx].task.id)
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

    suspend fun restoreDeletedTask(snapshot: TaskWithSubTasks) {
        taskDao.insertTask(snapshot.task)
        if (snapshot.subTasks.isNotEmpty()) {
            taskDao.insertSubTasks(snapshot.subTasks)
        }
        if (!snapshot.task.isCompleted) {
            alarmScheduler.scheduleForTask(snapshot.task)
            if (snapshot.task.isLivePinned) {
                settingsStore.setActiveFocusTaskId(snapshot.task.id)
            }
        }
        syncLiveNotificationBar()
    }

    suspend fun clearCompletedTasks() {
        taskDao.clearCompletedTasks()
    }

    suspend fun setSwipeGuardEnabled(enabled: Boolean) {
        settingsStore.setSwipeGuardEnabled(enabled)
        syncLiveNotificationBar()
    }

    suspend fun setFloatingIslandOverlayEnabled(enabled: Boolean) {
        settingsStore.setFloatingIslandOverlayEnabled(enabled)
        syncLiveNotificationBar()
    }

    suspend fun setKeepPinnedWhenEmpty(enabled: Boolean) {
        settingsStore.setKeepPinnedWhenEmpty(enabled)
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

    suspend fun setThemeMode(mode: AppThemeMode) {
        settingsStore.setThemeMode(mode)
    }

    suspend fun setAccentPreset(preset: AccentPreset) {
        settingsStore.setAccentPreset(preset)
        syncLiveNotificationBar()
    }

    suspend fun setGlossIntensity(intensity: GlossIntensity) {
        settingsStore.setGlossIntensity(intensity)
    }

    suspend fun setCardTranslucency(translucency: Float) {
        settingsStore.setCardTranslucency(translucency)
    }

    suspend fun setCardRoundness(roundness: CardRoundness) {
        settingsStore.setCardRoundness(roundness)
    }

    suspend fun setCardDensity(density: CardDensity) {
        settingsStore.setCardDensity(density)
    }

    suspend fun setAuroraEnabled(enabled: Boolean) {
        settingsStore.setAuroraEnabled(enabled)
    }

    suspend fun setFluidMotionEnabled(enabled: Boolean) {
        settingsStore.setFluidMotionEnabled(enabled)
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        settingsStore.setHapticsEnabled(enabled)
    }

    suspend fun setDefaultSnoozeMinutes(minutes: Int) {
        settingsStore.setDefaultSnoozeMinutes(minutes)
        syncLiveNotificationBar()
    }

    suspend fun addExpense(
        amount: Double,
        title: String,
        category: ExpenseCategory = ExpenseCategory.FOOD,
        note: String = "",
        paidTo: String = "",
        year: Int? = null,
        month: Int? = null,
        dayOfMonth: Int? = null
    ) {
        if (amount <= 0.0) return
        val cleanPaidTo = paidTo.trim()
        val cleanTitle = title.trim().ifEmpty { cleanPaidTo.ifEmpty { category.label } }
        val now = System.currentTimeMillis()
        val timestampMillis = if (year != null && month != null && dayOfMonth != null) {
            buildDateMillisPreservingTime(year, month, dayOfMonth, now)
        } else {
            now
        }
        expenseDao.insertExpense(
            ExpenseEntryEntity(
                title = cleanTitle,
                amount = amount,
                category = category,
                note = note.trim(),
                dayKey = todayDayKey(timestampMillis),
                createdAtMillis = timestampMillis,
                paidTo = cleanPaidTo
            )
        )
        learnMerchantRule(cleanPaidTo.ifEmpty { cleanTitle }, category)
        syncLiveNotificationBar()
    }

    suspend fun updateExpense(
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
        if (amount <= 0.0) return
        val cleanPaidTo = paidTo.trim()
        val cleanTitle = title.trim().ifEmpty { cleanPaidTo.ifEmpty { category.label } }
        val updatedMillis = buildDateMillisPreservingTime(
            year = year,
            month = month,
            dayOfMonth = dayOfMonth,
            referenceTimeMillis = existing.createdAtMillis
        )
        val updated = existing.copy(
            title = cleanTitle,
            amount = amount,
            category = category,
            note = note.trim(),
            dayKey = todayDayKey(updatedMillis),
            createdAtMillis = updatedMillis,
            paidTo = cleanPaidTo
        )
        expenseDao.updateExpense(updated)
        learnMerchantRule(cleanPaidTo.ifEmpty { cleanTitle }, category)
        // Also remember mapping from the original merchant name if the user renamed it
        val oldMerchant = existing.effectivePaidTo
        if (oldMerchant.isNotBlank() && !oldMerchant.equals(cleanPaidTo, ignoreCase = true)) {
            val oldKey = MerchantRuleMatcher.normalizeKey(oldMerchant)
            if (oldKey.length >= 3) {
                merchantRuleDao.upsertRule(
                    MerchantRuleEntity(
                        merchantKey = oldKey,
                        displayName = cleanPaidTo.ifEmpty { cleanTitle },
                        category = category,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                )
            }
        }
        syncLiveNotificationBar()
    }

    private suspend fun learnMerchantRule(merchantName: String, category: ExpenseCategory) {
        val clean = merchantName.trim()
        if (clean.length < 2) return
        val key = MerchantRuleMatcher.normalizeKey(clean)
        if (key.length < 3) return
        // Avoid learning generic category names like "Food", "Other", "Expense"
        if (ExpenseCategory.entries.any { it.label.equals(clean, ignoreCase = true) }) return
        merchantRuleDao.upsertRule(
            MerchantRuleEntity(
                merchantKey = key,
                displayName = clean,
                category = category,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    private fun buildDateMillisPreservingTime(
        year: Int,
        month: Int,
        dayOfMonth: Int,
        referenceTimeMillis: Long
    ): Long {
        val refCal = java.util.Calendar.getInstance().apply { timeInMillis = referenceTimeMillis }
        val cal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.YEAR, year.coerceIn(2000, 2100))
            set(java.util.Calendar.MONTH, (month - 1).coerceIn(0, 11))
            val maxDay = getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
            set(java.util.Calendar.DAY_OF_MONTH, dayOfMonth.coerceIn(1, maxDay))
            set(java.util.Calendar.HOUR_OF_DAY, refCal.get(java.util.Calendar.HOUR_OF_DAY))
            set(java.util.Calendar.MINUTE, refCal.get(java.util.Calendar.MINUTE))
            set(java.util.Calendar.SECOND, refCal.get(java.util.Calendar.SECOND))
            set(java.util.Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    suspend fun deleteExpense(expenseId: Long) {
        expenseDao.deleteExpenseById(expenseId)
        syncLiveNotificationBar()
    }

    suspend fun restoreExpense(entry: ExpenseEntryEntity) {
        expenseDao.insertExpense(entry)
        syncLiveNotificationBar()
    }

    suspend fun clearTodayExpenses() {
        expenseDao.clearExpensesForDay(todayDayKey())
        syncLiveNotificationBar()
    }

    suspend fun addPersonDue(
        personName: String,
        amount: Double,
        note: String = "",
        alsoLogExpenseToday: Boolean = false
    ) {
        val cleanName = personName.trim()
        if (cleanName.isEmpty() || amount <= 0.0) return
        val cleanNote = note.trim()
        val now = System.currentTimeMillis()
        personDueDao.insertPersonDue(
            PersonDueEntity(
                personName = cleanName,
                totalAmount = amount,
                receivedAmount = 0.0,
                note = cleanNote,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
        if (alsoLogExpenseToday) {
            val expenseTitle = if (cleanNote.isNotEmpty()) "$cleanName • $cleanNote" else "Paid for $cleanName"
            expenseDao.insertExpense(
                ExpenseEntryEntity(
                    title = expenseTitle,
                    amount = amount,
                    category = ExpenseCategory.OTHER,
                    note = "To take from $cleanName",
                    dayKey = todayDayKey(now),
                    createdAtMillis = now,
                    paidTo = cleanName
                )
            )
        }
        syncLiveNotificationBar()
    }

    suspend fun recordPersonPayment(id: Long, receivedDelta: Double) {
        if (receivedDelta <= 0.0) return
        val current = personDueDao.getPersonDueById(id) ?: return
        val nextReceived = (current.receivedAmount + receivedDelta).coerceAtMost(current.totalAmount)
        personDueDao.updatePersonDue(
            current.copy(
                receivedAmount = nextReceived,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        syncLiveNotificationBar()
    }

    suspend fun addMoreSpentOnPerson(
        id: Long,
        additionalAmount: Double,
        noteAppend: String = "",
        alsoLogExpenseToday: Boolean = false
    ) {
        if (additionalAmount <= 0.0) return
        val current = personDueDao.getPersonDueById(id) ?: return
        val cleanAppend = noteAppend.trim()
        val nextNote = when {
            cleanAppend.isEmpty() -> current.note
            current.note.isBlank() -> cleanAppend
            else -> "${current.note}, $cleanAppend"
        }
        val now = System.currentTimeMillis()
        personDueDao.updatePersonDue(
            current.copy(
                totalAmount = current.totalAmount + additionalAmount,
                note = nextNote,
                updatedAtMillis = now
            )
        )
        if (alsoLogExpenseToday) {
            val expenseTitle = if (cleanAppend.isNotEmpty()) "${current.personName} • $cleanAppend" else "Paid for ${current.personName}"
            expenseDao.insertExpense(
                ExpenseEntryEntity(
                    title = expenseTitle,
                    amount = additionalAmount,
                    category = ExpenseCategory.OTHER,
                    note = "To take from ${current.personName}",
                    dayKey = todayDayKey(now),
                    createdAtMillis = now,
                    paidTo = current.personName
                )
            )
        }
        syncLiveNotificationBar()
    }

    suspend fun settlePersonDue(id: Long) {
        val current = personDueDao.getPersonDueById(id) ?: return
        personDueDao.updatePersonDue(
            current.copy(
                receivedAmount = current.totalAmount,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        syncLiveNotificationBar()
    }

    suspend fun deletePersonDue(id: Long) {
        personDueDao.deletePersonDueById(id)
        syncLiveNotificationBar()
    }

    suspend fun restorePersonDue(entry: PersonDueEntity) {
        personDueDao.insertPersonDue(entry)
        syncLiveNotificationBar()
    }

    suspend fun clearSettledPersonDues() {
        personDueDao.clearSettledDues()
        syncLiveNotificationBar()
    }

    suspend fun setDailyBudget(amount: Double, currencySymbol: String) {
        settingsStore.setDailyBudgetAmount(amount)
        settingsStore.setCurrencySymbol(currencySymbol)
        syncLiveNotificationBar()
    }

    suspend fun setMonthlyBudget(amount: Double) {
        settingsStore.setMonthlyBudgetAmount(amount)
        syncLiveNotificationBar()
    }

    suspend fun setCategoryBudget(category: ExpenseCategory, amount: Double) {
        settingsStore.setCategoryBudget(category, amount)
        syncLiveNotificationBar()
    }

    suspend fun setPinDailyBudgetLive(enabled: Boolean) {
        settingsStore.setPinDailyBudgetLive(enabled)
        syncLiveNotificationBar()
    }

    suspend fun setAutoTrackTransactionMessages(enabled: Boolean) {
        settingsStore.setAutoTrackTransactionMessages(enabled)
    }

    suspend fun importTransactionMessage(rawMessage: String): ParsedTransaction? {
        return importTransactionMessages(rawMessage).logged.firstOrNull()
    }

    suspend fun parseUpiStatementUri(
        uri: Uri,
        password: String = ""
    ): UpiStatementParseOutcome = withContext(Dispatchers.IO) {
        UpiHistoryImporter.parseFromUri(context, uri, password)
    }

    fun parseUpiHistoryText(rawBlock: String): List<ParsedTransaction> {
        return UpiHistoryImporter.parseTextOrCsv(rawBlock)
    }

    suspend fun importTransactionMessages(rawBlock: String): TransactionImportResult {
        val parsedList = UpiHistoryImporter.parseTextOrCsv(rawBlock)
        return importParsedTransactions(parsedList)
    }

    suspend fun importParsedTransactions(parsedList: List<ParsedTransaction>): TransactionImportResult {
        if (parsedList.isEmpty()) {
            return TransactionImportResult(logged = emptyList(), skippedDuplicates = 0)
        }

        val now = System.currentTimeMillis()
        val existingRecent = expenseDao.getRecentExpensesOnce(2000).toMutableList()
        val learnedRules = merchantRuleDao.getAllRulesOnce()
        val newlyLogged = mutableListOf<ParsedTransaction>()
        var skippedDuplicates = 0

        for (rawTxn in parsedList) {
            val matchedRule = MerchantRuleMatcher.findMatch(rawTxn.merchant, learnedRules)
            val txn = if (matchedRule != null) {
                rawTxn.copy(
                    merchant = matchedRule.displayName,
                    category = matchedRule.category
                )
            } else {
                rawTxn
            }
            val targetDayKey = txn.dayKey ?: todayDayKey(now)
            val targetTimeMillis = txn.occurredAtMillis ?: now
            val refSuffix = txn.referenceId?.takeLast(6)

            val isDuplicate = existingRecent.any { existing ->
                val sameRef = !refSuffix.isNullOrBlank() &&
                    existing.note.contains(refSuffix, ignoreCase = true) &&
                    kotlin.math.abs(existing.amount - txn.amount) < 0.01
                val sameAmountAndMerchant = existing.dayKey == targetDayKey &&
                    kotlin.math.abs(existing.amount - txn.amount) < 0.01 &&
                    (existing.title.equals(txn.merchant, ignoreCase = true) ||
                        existing.title.equals(rawTxn.merchant, ignoreCase = true)) &&
                    (
                        (txn.occurredAtMillis != null && kotlin.math.abs(existing.createdAtMillis - txn.occurredAtMillis) <= 60_000L) ||
                            (txn.occurredAtMillis == null && kotlin.math.abs(now - existing.createdAtMillis) <= 300_000L)
                        )
                sameRef || sameAmountAndMerchant
            }

            if (isDuplicate) {
                skippedDuplicates += 1
                continue
            }

            val note = buildString {
                append("Auto (${txn.sourceLabel})")
                if (matchedRule != null) {
                    append(" • Smart Rule")
                }
                if (!refSuffix.isNullOrBlank()) {
                    append(" #$refSuffix")
                }
            }
            val entry = ExpenseEntryEntity(
                title = txn.merchant,
                amount = txn.amount,
                category = txn.category,
                note = note,
                dayKey = targetDayKey,
                createdAtMillis = targetTimeMillis,
                paidTo = txn.merchant
            )
            expenseDao.insertExpense(entry)
            existingRecent.add(0, entry)
            newlyLogged += txn
        }

        if (newlyLogged.isNotEmpty()) {
            syncLiveNotificationBar()
        }

        return TransactionImportResult(
            logged = newlyLogged,
            skippedDuplicates = skippedDuplicates
        )
    }

    suspend fun setCapsuleRightStyle(style: CapsuleRightStyle) {
        settingsStore.setCapsuleRightStyle(style)
        syncLiveNotificationBar()
    }

    suspend fun setBackdropStyle(style: AppBackdropStyle) {
        settingsStore.setBackdropStyle(style)
    }

    suspend fun setCustomBackdropPhoto(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val destFile = File(context.filesDir, "livepin_custom_backdrop.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext false
            settingsStore.setCustomBackdropPhoto(destFile.absolutePath, System.currentTimeMillis())
            true
        }.getOrDefault(false)
    }

    suspend fun exportBackupToUri(uri: Uri): BackupOperationResult = withContext(Dispatchers.IO) {
        runCatching {
            val tasks = taskDao.getAllTasksWithSubTasksOnce()
            val expenses = expenseDao.getAllExpensesOnce()
            val dues = personDueDao.getAllPersonDuesOnce()
            val rules = merchantRuleDao.getAllRulesOnce()
            val currentSettings = settingsStore.getSettingsOnce()
            val snapshot = OfflineBackupSnapshot(
                tasks = tasks,
                expenses = expenses,
                personDues = dues,
                merchantRules = rules,
                dailyBudgetAmount = currentSettings.dailyBudgetAmount,
                monthlyBudgetAmount = currentSettings.monthlyBudgetAmount,
                currencySymbol = currentSettings.currencySymbol,
                categoryBudgets = currentSettings.categoryBudgets
            )
            val json = OfflineBackupManager.encodeSnapshotToJson(snapshot)
            val written = OfflineBackupManager.writeTextToUri(context, uri, json)
            if (written) {
                BackupOperationResult(
                    success = true,
                    summary = "Backed up ${tasks.size} tasks, ${expenses.size} expenses, ${dues.size} dues & ${rules.size} smart rules offline."
                )
            } else {
                BackupOperationResult(false, "Could not write backup file.")
            }
        }.getOrElse {
            BackupOperationResult(false, "Backup failed: ${it.message ?: "unknown error"}")
        }
    }

    suspend fun restoreBackupFromUri(uri: Uri): BackupOperationResult = withContext(Dispatchers.IO) {
        runCatching {
            val raw = OfflineBackupManager.readTextFromUri(context, uri)
                ?: return@withContext BackupOperationResult(false, "Could not read selected backup file.")
            val snapshot = OfflineBackupManager.decodeSnapshotFromJson(raw)

            val existingTasks = taskDao.getAllTasksWithSubTasksOnce()
            var addedTasks = 0
            for (item in snapshot.tasks) {
                val duplicate = existingTasks.any {
                    it.task.title.equals(item.task.title, ignoreCase = true) &&
                        it.task.createdAtMillis == item.task.createdAtMillis
                }
                if (!duplicate) {
                    val newTaskId = taskDao.insertTask(item.task.copy(id = 0L))
                    if (item.subTasks.isNotEmpty()) {
                        taskDao.insertSubTasks(
                            item.subTasks.mapIndexed { idx, st ->
                                st.copy(id = 0L, taskId = newTaskId, position = idx)
                            }
                        )
                    }
                    if (!item.task.isCompleted) {
                        taskDao.getTaskById(newTaskId)?.let { alarmScheduler.scheduleForTask(it) }
                    }
                    addedTasks++
                }
            }

            val existingExpenses = expenseDao.getAllExpensesOnce()
            var addedExpenses = 0
            for (exp in snapshot.expenses) {
                val duplicate = existingExpenses.any {
                    it.dayKey == exp.dayKey &&
                        kotlin.math.abs(it.amount - exp.amount) < 0.01 &&
                        it.createdAtMillis == exp.createdAtMillis &&
                        it.title.equals(exp.title, ignoreCase = true)
                }
                if (!duplicate) {
                    expenseDao.insertExpense(exp.copy(id = 0L))
                    addedExpenses++
                }
            }

            val existingDues = personDueDao.getAllPersonDuesOnce()
            var addedDues = 0
            for (due in snapshot.personDues) {
                val duplicate = existingDues.any {
                    it.personName.equals(due.personName, ignoreCase = true) &&
                        it.createdAtMillis == due.createdAtMillis
                }
                if (!duplicate) {
                    personDueDao.insertPersonDue(due.copy(id = 0L))
                    addedDues++
                }
            }

            if (snapshot.merchantRules.isNotEmpty()) {
                merchantRuleDao.upsertRules(snapshot.merchantRules)
            }
            if (snapshot.dailyBudgetAmount > 0.0) {
                settingsStore.setDailyBudgetAmount(snapshot.dailyBudgetAmount)
            }
            if (snapshot.monthlyBudgetAmount > 0.0) {
                settingsStore.setMonthlyBudgetAmount(snapshot.monthlyBudgetAmount)
            }
            if (snapshot.currencySymbol.isNotBlank()) {
                settingsStore.setCurrencySymbol(snapshot.currencySymbol)
            }
            if (snapshot.categoryBudgets.isNotEmpty()) {
                settingsStore.setCategoryBudgets(snapshot.categoryBudgets)
            }

            syncLiveNotificationBar()
            BackupOperationResult(
                success = true,
                summary = "Restored $addedTasks tasks, $addedExpenses expenses, $addedDues dues & ${snapshot.merchantRules.size} rules."
            )
        }.getOrElse {
            BackupOperationResult(false, "Invalid backup JSON: ${it.message ?: "parse error"}")
        }
    }

    suspend fun exportExpensesCsvToUri(uri: Uri): BackupOperationResult = withContext(Dispatchers.IO) {
        runCatching {
            val expenses = expenseDao.getAllExpensesOnce()
            val currency = settingsStore.getSettingsOnce().currencySymbol
            val csv = OfflineBackupManager.encodeExpensesToCsv(expenses, currency)
            val written = OfflineBackupManager.writeTextToUri(context, uri, csv)
            if (written) {
                BackupOperationResult(
                    success = true,
                    summary = "Exported ${expenses.size} expenses to CSV spreadsheet."
                )
            } else {
                BackupOperationResult(false, "Could not save CSV file.")
            }
        }.getOrElse {
            BackupOperationResult(false, "CSV export failed: ${it.message ?: "unknown error"}")
        }
    }

    fun triggerTestLiveAlert() {
        LivePinService.requestSync(context, LivePinService.ACTION_TEST_LIVE_ALERT)
    }

    fun syncLiveNotificationBar() {
        LiveCapsuleWidgetProvider.requestUpdateAll(context)
        LivePinService.requestSync(context, LivePinService.ACTION_SYNC)
    }

    companion object {
        /**
         * Marks [taskId] completed in history and, if it has a repeating [TaskRecurrence],
         * automatically creates and schedules the next occurrence (preserving subtasks reset
         * to unchecked, priority, category, source app, and live pin state).
         * Returns the newly spawned task ID if recurring, otherwise null.
         */
        suspend fun completeTaskAndSpawnNext(
            taskDao: TaskDao,
            alarmScheduler: ReminderAlarmScheduler,
            taskId: Long
        ): Long? {
            val snapshot = taskDao.getTaskWithSubTasksById(taskId)
            val now = System.currentTimeMillis()
            taskDao.markTaskCompleted(taskId, now)
            alarmScheduler.cancelForTask(taskId)

            val task = snapshot?.task ?: return null
            if (task.recurrence == TaskRecurrence.NONE) return null

            val baseDue = task.dueAtMillis ?: now
            var nextDue = task.recurrence.nextDueMillis(baseDue)
            // Ensure the next occurrence is strictly in the future if completing a long-overdue task
            var guard = 0
            while (nextDue <= now && guard < 366) {
                nextDue = task.recurrence.nextDueMillis(nextDue)
                guard++
            }

            val nextTask = ReminderTaskEntity(
                title = task.title,
                notes = task.notes,
                category = task.category,
                priority = task.priority,
                dueAtMillis = nextDue,
                isLivePinned = task.isLivePinned,
                isCompleted = false,
                completedAtMillis = null,
                createdAtMillis = now,
                timerStartMillis = now,
                sourceApp = task.sourceApp,
                recurrence = task.recurrence
            )
            val nextId = taskDao.insertTask(nextTask)
            if (snapshot.orderedSubTasks.isNotEmpty()) {
                taskDao.insertSubTasks(
                    snapshot.orderedSubTasks.mapIndexed { idx, step ->
                        SubTaskEntity(
                            taskId = nextId,
                            title = step.title,
                            isDone = false,
                            position = idx
                        )
                    }
                )
            }
            taskDao.getTaskById(nextId)?.let { alarmScheduler.scheduleForTask(it) }
            return nextId
        }
    }
}
