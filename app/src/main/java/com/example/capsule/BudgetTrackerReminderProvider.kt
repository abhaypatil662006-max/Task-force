package com.example.capsule

import android.graphics.Color
import com.example.data.ExpenseCategory
import com.example.data.ExpenseDao
import com.example.data.ExpenseEntryEntity
import com.example.data.LivePinSettings
import com.example.data.MonthlySpendSummary
import com.example.data.PersonDueDao
import com.example.data.PersonDueEntity
import com.example.data.SettingsDataStore
import com.example.data.currentMonthKey
import com.example.data.formatCompactMoney
import com.example.data.formatMoney
import com.example.data.formatMonthLabel
import com.example.data.strictMonthlyOverspendHeadline
import com.example.data.strictMonthlyOverspendWarning
import com.example.data.todayDayKey
import java.util.Calendar
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlin.math.abs

/**
 * Concrete [ReminderProvider] for the Monthly & Daily Budget Tracker module.
 * Pushes live Monthly Spent, Monthly Remaining, Today's Spent, money remaining to take from people,
 * overspend warnings, and one-tap quick expense buttons into the Live Capsule system.
 */
class BudgetTrackerReminderProvider(
    private val expenseDao: ExpenseDao,
    private val personDueDao: PersonDueDao,
    private val settingsStore: SettingsDataStore
) : ReminderProvider {

    override val providerId: String = PROVIDER_ID
    override val displayName: String = "Budget"
    override val description: String = "Live monthly & daily spent balance, people dues to take & overspend alerts."
    override val basePriority: Int = 65

    override fun observeCapsuleItem(): Flow<CapsuleItem?> {
        return combine(
            expenseDao.observeAllExpenses(),
            personDueDao.observeAllPersonDues(),
            settingsStore.settingsFlow
        ) { allExpenses, personDues, settings ->
            val nowMillis = System.currentTimeMillis()
            val todayKey = todayDayKey(nowMillis)
            val monthKey = currentMonthKey(nowMillis)
            val monthEntries = allExpenses.filter { it.dayKey.startsWith(monthKey) }
            val todayEntries = monthEntries.filter { it.dayKey == todayKey }
            buildCapsuleItem(monthEntries, todayEntries, personDues, nowMillis, settings)
        }
    }

    override suspend fun getCurrentCapsuleItem(nowMillis: Long): CapsuleItem? {
        val todayKey = todayDayKey(nowMillis)
        val monthKey = currentMonthKey(nowMillis)
        val monthEntries = expenseDao.getExpensesForMonthOnce(monthKey)
        val todayEntries = monthEntries.filter { it.dayKey == todayKey }
        val personDues = personDueDao.getAllPersonDuesOnce()
        val settings = settingsStore.getSettingsOnce()
        return buildCapsuleItem(monthEntries, todayEntries, personDues, nowMillis, settings)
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
        monthEntries: List<ExpenseEntryEntity>,
        todayEntries: List<ExpenseEntryEntity>,
        personDues: List<PersonDueEntity>,
        nowMillis: Long,
        settings: LivePinSettings
    ): CapsuleItem {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH).coerceAtLeast(28)
        val currentDay = cal.get(Calendar.DAY_OF_MONTH).coerceIn(1, daysInMonth)

        val monthlySummary = MonthlySpendSummary(
            monthKey = currentMonthKey(nowMillis),
            monthLabel = formatMonthLabel(nowMillis),
            daysInMonth = daysInMonth,
            currentDayOfMonth = currentDay,
            dailyBudget = settings.dailyBudgetAmount,
            customMonthlyBudget = settings.monthlyBudgetAmount,
            currencySymbol = settings.currencySymbol,
            spentThisMonth = monthEntries.sumOf { it.amount },
            monthEntries = monthEntries
        )

        val spentToday = todayEntries.sumOf { it.amount }
        val totalToTake = personDues.sumOf { it.remainingAmount }
        val currency = monthlySummary.currencySymbol
        val isOver = monthlySummary.isOverBudget

        val monthSpentStr = formatMoney(monthlySummary.spentThisMonth, currency)
        val monthLimitStr = formatCompactMoney(monthlySummary.effectiveMonthlyBudget, currency)
        val monthRemStr = formatCompactMoney(monthlySummary.remainingThisMonth.coerceAtLeast(0.0), currency)
        val todaySpentStr = formatCompactMoney(spentToday, currency)
        val compactMonthSpent = formatCompactMoney(monthlySummary.spentThisMonth, currency)

        val subtitleText = buildString {
            append("Left $monthRemStr of $monthLimitStr (${monthlySummary.spentPercent}%)")
            append(" • Today $todaySpentStr")
            if (totalToTake > 0.005) {
                append(" • Take ${formatCompactMoney(totalToTake, currency)}")
            }
        }

        val accentColor = when {
            isOver -> Color.parseColor("#EB0028")
            monthlySummary.spentPercent >= 80 -> Color.parseColor("#FFA726")
            else -> Color.parseColor("#00B889")
        }

        val quickAmounts = listOf(50.0, 100.0, 200.0)
        val primaryActions = quickAmounts.map { amt ->
            CapsuleActionButton(
                label = "+$currency${amt.toInt()}",
                action = CapsuleAction(
                    providerId = providerId,
                    actionId = ACTION_QUICK_LOG_EXPENSE,
                    payload = "$amt|Quick Spend"
                ),
                tone = if (isOver) CapsuleButtonTone.DANGER else CapsuleButtonTone.NEUTRAL,
                weight = 1f
            )
        }

        val recentQueue = monthEntries.take(2).map { entry ->
            CapsuleQueueItem(
                id = entry.id.toString(),
                label = entry.effectivePaidTo,
                trailingText = formatCompactMoney(entry.amount, currency),
                isHighlighted = isOver
            )
        }

        return CapsuleItem(
            providerId = providerId,
            tabLabel = if (isOver) "Budget !" else "Budget",
            title = if (isOver) {
                strictMonthlyOverspendHeadline(monthlySummary)
            } else {
                "$monthSpentStr spent this month"
            },
            subtitle = subtitleText,
            collapsedStatText = if (isOver) "OVER" else compactMonthSpent,
            accentColorArgb = accentColor,
            badgeSymbol = if (isOver) "!" else currency,
            isUrgent = isOver && settings.pinDailyBudgetLive,
            isActiveContent = settings.pinDailyBudgetLive,
            priorityScore = when {
                isOver && settings.pinDailyBudgetLive -> 125
                settings.pinDailyBudgetLive -> basePriority
                else -> 15
            },
            progress = CapsuleProgress(
                fraction = monthlySummary.spentFraction.coerceIn(0.03f, 1f),
                leftLabel = "Month $compactMonthSpent",
                rightLabel = "${monthlySummary.spentPercent}% of $monthLimitStr",
                isTicking = false,
                isOverdue = isOver
            ),
            warningBanner = if (isOver) strictMonthlyOverspendWarning(monthlySummary) else null,
            quickTapAction = CapsuleAction(
                providerId = providerId,
                actionId = ACTION_QUICK_LOG_EXPENSE,
                payload = "50|Quick Spend"
            ),
            primaryActions = primaryActions,
            queueSectionTitle = if (recentQueue.isNotEmpty()) {
                "${monthlySummary.monthLabel.uppercase()} (${monthEntries.size})"
            } else {
                null
            },
            queueItems = recentQueue,
            openAppTarget = CapsuleNavigationTarget.MONEY
        )
    }

    companion object {
        const val PROVIDER_ID = "budget_tracker"
        const val ACTION_QUICK_LOG_EXPENSE = "quick_log_expense"
    }
}
