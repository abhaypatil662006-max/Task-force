package com.example.capsule

import kotlinx.coroutines.flow.Flow
import kotlin.math.abs

/**
 * Generic contract allowing any app module (Task Manager, Budget Tracker, Countdown Timer,
 * or future modules) to push live content and interactive actions into the Live Capsule system
 * (both the background floating Home Screen capsule and the in-app Dynamic Camera Capsule)
 * without any module-specific hardcoded logic in the capsule UI or service.
 */
interface ReminderProvider {
    /** Stable unique identifier for this module (e.g., "task_manager", "budget_tracker", "countdown_timer"). */
    val providerId: String

    /** Human-readable module name displayed in Setup / module switcher. */
    val displayName: String

    /** Short description explaining what this module pins to the Live Capsule. */
    val description: String

    /** Relative priority used when selecting the default headline item (higher wins). */
    val basePriority: Int
        get() = 50

    /**
     * Reactive stream of this module's current capsule item.
     * Emit null if the module is disabled or hidden from the capsule completely.
     */
    fun observeCapsuleItem(): Flow<CapsuleItem?>

    /**
     * One-shot snapshot evaluated at [nowMillis], used by background services and instant syncs.
     */
    suspend fun getCurrentCapsuleItem(nowMillis: Long = System.currentTimeMillis()): CapsuleItem?

    /**
     * Executes an action dispatched from either the floating background capsule or the in-app capsule.
     */
    suspend fun handleAction(action: CapsuleAction)
}

/**
 * Generic action command dispatched from any Live Capsule surface back to the owning [ReminderProvider].
 */
data class CapsuleAction(
    val providerId: String,
    val actionId: String,
    val targetId: String = "",
    val payload: String = ""
)

/**
 * Visual tone for a capsule action button.
 */
enum class CapsuleButtonTone {
    POSITIVE,
    ACCENT,
    DANGER,
    NEUTRAL
}

/**
 * Generic interactive button rendered inside an expanded Live Capsule card.
 */
data class CapsuleActionButton(
    val label: String,
    val action: CapsuleAction,
    val tone: CapsuleButtonTone = CapsuleButtonTone.NEUTRAL,
    val weight: Float = 1f
)

/**
 * Generic row item inside a capsule's secondary list (e.g., Up Next tasks, Timer presets, Recent spends).
 */
data class CapsuleQueueItem(
    val id: String,
    val label: String,
    val trailingText: String? = null,
    val isHighlighted: Boolean = false,
    val onClickAction: CapsuleAction? = null,
    val onCheckAction: CapsuleAction? = null
)

/**
 * Optional compact cross-info strip shown at the bottom of a provider's expanded capsule view.
 */
data class CapsuleFooterStrip(
    val text: String,
    val isAlert: Boolean = false,
    val actionLabel: String? = null,
    val action: CapsuleAction? = null,
    val switchToProviderId: String? = null
)

/**
 * Generic progress & live-clock descriptor.
 * When [isTicking] is true and [endMillis] is non-null, capsule renderers automatically refresh
 * elapsed/remaining time and progress fraction every second without hardcoded module logic.
 */
data class CapsuleProgress(
    val fraction: Float,
    val leftLabel: String,
    val rightLabel: String,
    val startMillis: Long? = null,
    val endMillis: Long? = null,
    val isTicking: Boolean = false,
    val isOverdue: Boolean = false
) {
    fun evaluateAt(nowMillis: Long): EvaluatedCapsuleProgress {
        if (!isTicking || endMillis == null) {
            return EvaluatedCapsuleProgress(
                fraction = fraction.coerceIn(0.03f, 1f),
                leftLabel = leftLabel,
                rightLabel = rightLabel,
                collapsedStatOverride = null,
                isOverdue = isOverdue
            )
        }
        val start = (startMillis ?: (endMillis - 60_000L)).coerceAtMost(endMillis - 1_000L)
        val total = (endMillis - start).coerceAtLeast(1_000L)
        val elapsed = (nowMillis - start).coerceIn(0L, total)
        val remaining = endMillis - nowMillis
        val overdueNow = remaining <= 0L
        val liveFraction = (elapsed.toFloat() / total.toFloat()).coerceIn(0.03f, 1f)
        return EvaluatedCapsuleProgress(
            fraction = liveFraction,
            leftLabel = CapsuleTimeFormat.shortClock(elapsed),
            rightLabel = if (overdueNow) "TIME UP" else "${CapsuleTimeFormat.shortClock(remaining)} left",
            collapsedStatOverride = if (overdueNow) "DUE" else CapsuleTimeFormat.compactCountdown(remaining),
            isOverdue = overdueNow
        )
    }
}

data class EvaluatedCapsuleProgress(
    val fraction: Float,
    val leftLabel: String,
    val rightLabel: String,
    val collapsedStatOverride: String?,
    val isOverdue: Boolean
)

/**
 * Navigation intent when tapping a provider's header tile/title inside the background overlay.
 */
enum class CapsuleNavigationTarget {
    MAIN,
    MONEY,
    QUICK_ADD_REMINDER,
    SETUP
}

/**
 * Module-agnostic content payload rendered by both the background floating Live Capsule
 * and the in-app Dynamic Camera Capsule.
 */
data class CapsuleItem(
    val providerId: String,
    val tabLabel: String,
    val title: String,
    val subtitle: String,
    val collapsedStatText: String,
    val accentColorArgb: Int,
    val badgeSymbol: String? = null,
    val isUrgent: Boolean = false,
    val isActiveContent: Boolean = true,
    val priorityScore: Int = 50,
    val progress: CapsuleProgress? = null,
    val warningBanner: String? = null,
    val quickTapAction: CapsuleAction? = null,
    val primaryActions: List<CapsuleActionButton> = emptyList(),
    val quickChipsLabel: String? = null,
    val quickChips: List<CapsuleActionButton> = emptyList(),
    val queueSectionTitle: String? = null,
    val queueItems: List<CapsuleQueueItem> = emptyList(),
    val footerStrip: CapsuleFooterStrip? = null,
    val openAppTarget: CapsuleNavigationTarget = CapsuleNavigationTarget.MAIN,
    val nextUrgentTransitionMillis: Long? = null
)

/**
 * Aggregated state across all registered [ReminderProvider]s consumed by capsule renderers & service.
 */
data class CapsuleSnapshot(
    val items: List<CapsuleItem> = emptyList(),
    val selectedProviderId: String? = null
) {
    /** Active (non-idle) items sorted by dynamic priority score descending. */
    val activeItems: List<CapsuleItem>
        get() = items.filter { it.isActiveContent }.sortedByDescending { it.priorityScore }

    /**
     * Headline item shown in the collapsed camera pill:
     * 1. Any urgent item (overdue task, overspend alert, finished timer) with highest score
     * 2. Currently user-selected active provider
     * 3. Highest-priority active provider
     * 4. First available provider tab
     */
    val primaryItem: CapsuleItem?
        get() {
            val urgent = activeItems.firstOrNull { it.isUrgent }
            if (urgent != null) return urgent
            val selectedActive = selectedProviderId?.let { id ->
                items.firstOrNull { it.providerId == id && it.isActiveContent }
            }
            return selectedActive ?: activeItems.firstOrNull() ?: items.firstOrNull()
        }

    /** Item currently displayed in the expanded command card. */
    val selectedItem: CapsuleItem?
        get() = selectedProviderId?.let { id -> items.firstOrNull { it.providerId == id } }
            ?: primaryItem

    val hasAnyActiveContent: Boolean
        get() = items.any { it.isActiveContent }

    val hasUrgentItem: Boolean
        get() = items.any { it.isActiveContent && it.isUrgent }

    val nextUrgentTransitionMillis: Long?
        get() = items.mapNotNull { it.nextUrgentTransitionMillis }.minOrNull()
}

object CapsuleTimeFormat {
    fun shortClock(millis: Long): String {
        val totalSec = abs(millis) / 1_000L
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hours > 0L) {
            String.format("%dh%02d", hours, mins)
        } else {
            String.format("%02d:%02d", mins, secs)
        }
    }

    fun compactCountdown(millis: Long): String {
        val totalSec = (abs(millis) / 1_000L).coerceAtLeast(0L)
        val totalMin = totalSec / 60L
        val hours = totalMin / 60L
        val mins = totalMin % 60L
        return when {
            hours > 0L -> "${hours}h${mins}m"
            totalMin > 0L -> "${totalMin}m"
            else -> "${totalSec.coerceAtLeast(1L)}s"
        }
    }
}
