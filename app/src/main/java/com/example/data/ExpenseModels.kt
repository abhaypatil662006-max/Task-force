package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

enum class ExpenseCategory(val label: String) {
    FOOD("Food"),
    TRAVEL("Travel"),
    SHOPPING("Shopping"),
    BILLS("Bills"),
    GROCERIES("Groceries"),
    OTHER("Other")
}

@Entity(tableName = "daily_expenses")
data class ExpenseEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val amount: Double,
    val category: ExpenseCategory = ExpenseCategory.FOOD,
    val note: String = "",
    val dayKey: String = todayDayKey(),
    val createdAtMillis: Long = System.currentTimeMillis(),
    val paidTo: String = ""
) {
    /** Best display label for "To Whom" money was paid (falls back to title for legacy/UPI rows). */
    val effectivePaidTo: String
        get() = paidTo.trim().ifEmpty { title.trim() }
}

data class DaySpendHistory(
    val dayKey: String,
    val displayLabel: String,
    val totalSpent: Double,
    val entryCount: Int
)

data class DailySpendSummary(
    val dayKey: String = todayDayKey(),
    val dailyBudget: Double = 1000.0,
    val currencySymbol: String = "₹",
    val spentToday: Double = 0.0,
    val todayEntries: List<ExpenseEntryEntity> = emptyList(),
    val recentHistory: List<DaySpendHistory> = emptyList()
) {
    val remainingToday: Double
        get() = dailyBudget - spentToday

    val spentFraction: Float
        get() = if (dailyBudget <= 0.0) {
            if (spentToday > 0.0) 1f else 0f
        } else {
            (spentToday / dailyBudget).toFloat().coerceIn(0f, 1f)
        }

    val spentPercent: Int
        get() = if (dailyBudget <= 0.0) {
            if (spentToday > 0.0) 100 else 0
        } else {
            ((spentToday / dailyBudget) * 100.0).toInt().coerceAtLeast(0)
        }

    val isOverBudget: Boolean
        get() = dailyBudget > 0.0 && spentToday > dailyBudget

    val categoryTotals: List<Pair<ExpenseCategory, Double>>
        get() = todayEntries
            .groupBy { it.category }
            .map { (cat, list) -> cat to list.sumOf { it.amount } }
            .sortedByDescending { it.second }
}

data class WeeklySpendBucket(
    val weekIndex: Int,
    val label: String,
    val spent: Double,
    val target: Double,
    val isCurrentWeek: Boolean
) {
    val isOverTarget: Boolean
        get() = target > 0.0 && spent > target
}

data class MonthlySpendSummary(
    val monthKey: String = currentMonthKey(),
    val monthLabel: String = formatMonthLabel(),
    val daysInMonth: Int = 30,
    val currentDayOfMonth: Int = 1,
    val dailyBudget: Double = 1000.0,
    val customMonthlyBudget: Double = 0.0,
    val currencySymbol: String = "₹",
    val spentThisMonth: Double = 0.0,
    val monthEntries: List<ExpenseEntryEntity> = emptyList(),
    val weeklyBuckets: List<WeeklySpendBucket> = emptyList()
) {
    val isCustomMonthlyBudget: Boolean
        get() = customMonthlyBudget > 0.0

    val effectiveMonthlyBudget: Double
        get() = if (customMonthlyBudget > 0.0) {
            customMonthlyBudget
        } else {
            dailyBudget * daysInMonth.coerceAtLeast(1)
        }

    val remainingThisMonth: Double
        get() = effectiveMonthlyBudget - spentThisMonth

    val spentFraction: Float
        get() = if (effectiveMonthlyBudget <= 0.0) {
            if (spentThisMonth > 0.0) 1f else 0f
        } else {
            (spentThisMonth / effectiveMonthlyBudget).toFloat().coerceIn(0f, 1f)
        }

    val spentPercent: Int
        get() = if (effectiveMonthlyBudget <= 0.0) {
            if (spentThisMonth > 0.0) 100 else 0
        } else {
            ((spentThisMonth / effectiveMonthlyBudget) * 100.0).toInt().coerceAtLeast(0)
        }

    val expectedPaceFraction: Float
        get() = (currentDayOfMonth.toFloat() / daysInMonth.coerceAtLeast(1).toFloat()).coerceIn(0.02f, 1f)

    val isOverBudget: Boolean
        get() = effectiveMonthlyBudget > 0.0 && spentThisMonth > effectiveMonthlyBudget

    val isAheadOfPace: Boolean
        get() = !isOverBudget && spentThisMonth > 0.0 && spentFraction > (expectedPaceFraction + 0.06f)

    val remainingDaysInclusive: Int
        get() = (daysInMonth - currentDayOfMonth + 1).coerceAtLeast(1)

    val dailySafeAllowance: Double
        get() = (remainingThisMonth / remainingDaysInclusive.toDouble()).coerceAtLeast(0.0)

    val categoryTotals: List<Pair<ExpenseCategory, Double>>
        get() = monthEntries
            .groupBy { it.category }
            .map { (cat, list) -> cat to list.sumOf { it.amount } }
            .sortedByDescending { it.second }
}

fun todayDayKey(nowMillis: Long = System.currentTimeMillis()): String {
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
}

fun currentMonthKey(nowMillis: Long = System.currentTimeMillis()): String {
    return SimpleDateFormat("yyyy-MM", Locale.US).format(Date(nowMillis))
}

fun formatMonthLabel(nowMillis: Long = System.currentTimeMillis()): String {
    return SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(nowMillis))
}

fun formatMoney(amount: Double, currencySymbol: String): String {
    val absVal = abs(amount)
    val prefix = if (amount < -0.004) "-$currencySymbol" else currencySymbol
    val roundedInt = absVal.toLong()
    return if (abs(absVal - roundedInt.toDouble()) < 0.005) {
        val intFmt = DecimalFormat("#,##0")
        "$prefix${intFmt.format(roundedInt)}"
    } else {
        val decFmt = DecimalFormat("#,##0.00")
        "$prefix${decFmt.format(absVal)}"
    }
}

fun formatCompactMoney(amount: Double, currencySymbol: String): String {
    val absVal = abs(amount)
    val sign = if (amount < -0.004) "-" else ""
    return when {
        absVal >= 100_000 -> "${sign}${currencySymbol}${String.format(Locale.US, "%.1fL", absVal / 100_000.0)}"
        absVal >= 10_000 -> "${sign}${currencySymbol}${String.format(Locale.US, "%.1fk", absVal / 1_000.0)}"
        else -> formatMoney(amount, currencySymbol)
    }
}

fun strictOverspendHeadline(summary: DailySpendSummary): String {
    val over = formatMoney(abs(summary.remainingToday), summary.currencySymbol)
    return "DAMN IT! OVER BUDGET BY $over"
}

fun strictOverspendWarning(summary: DailySpendSummary): String {
    val over = formatMoney(abs(summary.remainingToday), summary.currencySymbol)
    val spent = formatMoney(summary.spentToday, summary.currencySymbol)
    val limit = formatMoney(summary.dailyBudget, summary.currencySymbol)
    val messages = listOf(
        "What the hell are you doing? You blew past your $limit limit by $over ($spent spent). Put your damn wallet away NOW!",
        "Damn it, stop burning cash! You're already $over over today's $limit budget. Close the app and don't spend another cent!",
        "Hell no — your daily budget is dead! $spent spent vs $limit limit ($over over). Stop making excuses and lock your damn card!",
        "Wake the hell up! You overspent by $over today ($spent / $limit). Cut the crap and stop spending until tomorrow!"
    )
    val idx = (summary.todayEntries.size % messages.size).coerceAtLeast(0)
    return messages[idx]
}

fun strictMonthlyOverspendHeadline(summary: MonthlySpendSummary): String {
    val over = formatMoney(abs(summary.remainingThisMonth), summary.currencySymbol)
    return "OVER MONTHLY LIMIT BY $over"
}

fun strictMonthlyOverspendWarning(summary: MonthlySpendSummary): String {
    val over = formatMoney(abs(summary.remainingThisMonth), summary.currencySymbol)
    val spent = formatMoney(summary.spentThisMonth, summary.currencySymbol)
    val limit = formatMoney(summary.effectiveMonthlyBudget, summary.currencySymbol)
    return "You passed your ${summary.monthLabel} limit of $limit by $over ($spent spent so far). Pause non-essential spending for the rest of the month."
}

