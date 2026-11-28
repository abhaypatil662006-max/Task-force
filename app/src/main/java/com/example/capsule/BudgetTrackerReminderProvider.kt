package com.example.capsule

import android.graphics.Color
import com.example.data.DailySpendSummary
import com.example.data.ExpenseCategory
import com.example.data.ExpenseDao
import com.example.data.ExpenseEntryEntity
import com.example.data.LivePinSettings
import com.example.data.PersonDueDao
import com.example.data.PersonDueEntity
import com.example.data.SettingsDataStore
import com.example.data.formatCompactMoney
import com.example.data.formatMoney
import com.example.data.strictOverspendHeadline
import com.example.data.strictOverspendWarning
import com.example.data.todayDayKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlin.math.abs

/**
 * Concrete [ReminderProvider] for the Daily Budget Tracker module.
 * Pushes today's remaining budget, spend progress, money remaining to take from people,
 * overspend warnings, and one-tap quick expense buttons into the Live Capsule system.
 */
class BudgetTrackerReminderProvider(
    private val expenseDao: ExpenseDao,
    private val personDueDao: PersonDueDao,
    private val settingsStore: SettingsDataStore
) : ReminderProvider {

    override val providerId: String = PROVIDER_ID
    override val displayName: String = "Budget"
    override val description: String = "Live daily spending balance, people dues to take & overspend alerts."
    override val basePriority: Int = 65

    override fun observeCapsuleItem(): Flow<CapsuleItem?> {
        return combine(
            expenseDao.observeRecentExpenses(),
            personDueDao.observeAllPersonDues(),
            settingsStore.settingsFlow
        ) { recentExpenses, personDues, settings ->
            val todayKey = todayDayKey()
            val todayEntries = recentExpenses.filter { it.dayKey == todayKey }
            buildCapsuleItem(todayEntries, personDues, todayKey, settings)
        }
    }

    override suspend fun getCurrentCapsuleItem(nowMillis: Long): CapsuleItem? {
        val todayKey = todayDayKey(nowMillis)
        val todayEntries = expenseDao.getExpensesForDayOnce(todayKey)
        val personDues = personDueDao.getAllPersonDuesOnce()
        val settings = settingsStore.getSettingsOnce()
        return buildCapsuleItem(todayEntries, personDues, todayKey, settings)
    }

    override suspend fun handleAction(action: CapsuleAction) {
        if (action.providerId != providerId) return
        when (action.actionId) {
            ACTION_QUICK_LOG_EXPENSE -> {
                val parts = action.payload.split("|", limit = 2)
                val amount = parts.firstOrNull()?.toDoubleOrNull() ?: return
                if (amount <= 0.0) return
                val label = parts.getOrNull(1)?.trim().orEmpty().ifEmpty { "Quick Spend" }
                val now = System.currentTimeMillis()
                expenseDao.insertExpense(
                    ExpenseEntryEntity(
                        title = label,
                        amount = amount,
                        category = ExpenseCategory.OTHER,
                        note = "",
                        dayKey = todayDayKey(now),
                        createdAtMillis = now
                    )
                )
            }
        }
    }

    private fun buildCapsuleItem(
        todayEntries: List<ExpenseEntryEntity>,
        personDues: List<PersonDueEntity>,
        todayKey: String,
        settings: LivePinSettings
    ): CapsuleItem {
        val summary = DailySpendSummary(
            dayKey = todayKey,
            dailyBudget = settings.dailyBudgetAmount,
            currencySymbol = settings.currencySymbol,
            spentToday = todayEntries.sumOf { it.amount },
            todayEntries = todayEntries
        )
        val totalToTake = personDues.sumOf { it.remainingAmount }
        val isOver = summary.isOverBudget
        val spentStr = formatMoney(summary.spentToday, summary.currencySymbol)
        val limitStr = formatMoney(summary.dailyBudget, summary.currencySymbol)
        val remStr = formatMoney(summary.remainingToday.coerceAtLeast(0.0), summary.currencySymbol)
        val compactRem = formatCompactMoney(abs(summary.remainingToday), summary.currencySymbol)
        val subtitleText = buildString {
            append("Spent $spentStr of $limitStr (${summary.spentPercent}%)")
            if (totalToTake > 0.005) {
                append(" • To take ${formatCompactMoney(totalToTake, summary.currencySymbol)}")
            }
        }

        val accentColor = when {
            isOver -> Color.parseColor("#EB0028")
            summary.spentPercent >= 75 -> Color.parseColor("#FFA726")
            else -> Color.parseColor("#00B889")
        }

        val quickAmounts = listOf(50.0, 100.0, 200.0)
        val primaryActions = quickAmounts.map { amt ->
            CapsuleActionButton(
                label = "+${summary.currencySymbol}${amt.toInt()}",
                action = CapsuleAction(
                    providerId = providerId,
                    actionId = ACTION_QUICK_LOG_EXPENSE,
                    payload = "$amt|Quick Spend"
                ),
                tone = if (isOver) CapsuleButtonTone.DANGER else CapsuleButtonTone.NEUTRAL,
                weight = 1f
            )
        }

        val recentQueue = todayEntries.take(2).map { entry ->
            CapsuleQueueItem(
                id = entry.id.toString(),
                label = entry.title,
                trailingText = formatCompactMoney(entry.amount, summary.currencySymbol),
                isHighlighted = isOver
            )
        }

        return CapsuleItem(
            providerId = providerId,
            tabLabel = if (isOver) "Budget !" else "Budget",
            title = if (isOver) strictOverspendHeadline(summary) else "$remStr left today",
            subtitle = subtitleText,
            collapsedStatText = if (isOver) "OVER" else compactRem,
            accentColorArgb = accentColor,
            badgeSymbol = if (isOver) "!" else summary.currencySymbol,
            isUrgent = isOver && settings.pinDailyBudgetLive,
            isActiveContent = settings.pinDailyBudgetLive,
            priorityScore = when {
                isOver && settings.pinDailyBudgetLive -> 125
                settings.pinDailyBudgetLive -> basePriority
                else -> 15
            },
            progress = CapsuleProgress(
                fraction = summary.spentFraction.coerceIn(0.03f, 1f),
                leftLabel = "Spent $spentStr",
                rightLabel = "${summary.spentPercent}% of $limitStr",
                isTicking = false,
                isOverdue = isOver
            ),
            warningBanner = if (isOver) strictOverspendWarning(summary) else null,
            quickTapAction = CapsuleAction(
                providerId = providerId,
                actionId = ACTION_QUICK_LOG_EXPENSE,
                payload = "50|Quick Spend"
            ),
            primaryActions = primaryActions,
            queueSectionTitle = if (recentQueue.isNotEmpty()) "TODAY'S SPENDS (${todayEntries.size})" else null,
            queueItems = recentQueue,
            openAppTarget = CapsuleNavigationTarget.MONEY
        )
    }

    companion object {
        const val PROVIDER_ID = "budget_tracker"
        const val ACTION_QUICK_LOG_EXPENSE = "quick_log_expense"
    }
}
