package com.example.livealert

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput as CompatRemoteInput
import com.example.MainActivity
import com.example.R
import com.example.data.DailySpendSummary
import com.example.data.LivePinSettings
import com.example.data.MonthlySpendSummary
import com.example.data.TaskPriority
import com.example.data.TaskWithSubTasks
import com.example.data.TimeProgressInfo
import com.example.data.formatCompactMoney
import com.example.data.formatMoney
import com.example.data.strictMonthlyOverspendHeadline
import com.example.data.strictMonthlyOverspendWarning
import com.example.data.strictOverspendHeadline
import com.example.data.strictOverspendWarning
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Builds Android 16 & 17 Live Update promoted notifications (Notification.ProgressStyle +
 * requestPromotedOngoing + setShortCriticalText + live countdown chronometer + time-based progress),
 * Samsung One UI 7 & 8 Now Bar / Live Notifications metadata, and OnePlus OxygenOS Live Alert
 * continuous notifications displaying pending tasks, budgets, and focus timers. Uses zero RemoteViews
 * for full Android 16/17 & Samsung Now Bar compliance.
 */
object LiveNotificationFactory {

    private const val SIGNAL_CRIMSON = 0xFFEB0028.toInt()
    private const val MINT_PULSE = 0xFF00D09C.toInt()
    private const val ELECTRIC_AMBER = 0xFFFFA726.toInt()
    private const val SLATE_TRACK = 0xFF3A3A48.toInt()

    /**
     * Builds the promoted Live Update & Samsung One UI 7/8 Now Bar ongoing-activity extras bundle.
     * Harmlessly ignored on non-Samsung devices while allowing Samsung Galaxy status-bar chips
     * and lock-screen Now Bar pills to render LivePin's title, subtitle, chip badge, and tint.
     */
    private fun buildLiveAlertExtras(
        context: Context,
        primaryInfo: String,
        secondaryInfo: String,
        chipText: String,
        accentColorArgb: Int
    ): Bundle = Bundle().apply {
        putBoolean("android.requestPromotedOngoing", true)
        putInt("android.ongoingActivityNoti.style", 1)
        putString("android.ongoingActivityNoti.primaryInfo", primaryInfo.take(48))
        putString("android.ongoingActivityNoti.secondaryInfo", secondaryInfo.take(72))
        putString("android.ongoingActivityNoti.nowbarPrimaryInfo", primaryInfo.take(36))
        putString("android.ongoingActivityNoti.nowbarSecondaryInfo", secondaryInfo.take(56))
        putString("android.ongoingActivityNoti.chipExpandedText", chipText.take(10))
        putInt("android.ongoingActivityNoti.chipBgColor", accentColorArgb)
        putInt("android.ongoingActivityNoti.actionType", 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            putParcelable(
                "android.ongoingActivityNoti.chipIcon",
                Icon.createWithResource(context, R.drawable.ic_stat_livepin)
            )
        }
    }

    fun buildLiveCapsuleNotification(
        context: Context,
        focusTask: TaskWithSubTasks,
        allPinnedTasks: List<TaskWithSubTasks>,
        completedTodayCount: Int,
        settings: LivePinSettings,
        budgetSummary: DailySpendSummary? = null,
        monthlySummary: MonthlySpendSummary? = null,
        alertNow: Boolean = false
    ): Notification {
        val now = System.currentTimeMillis()
        val timeProgress = focusTask.timeProgress(now)
        val dueAt = focusTask.task.dueAtMillis
        val isOverdue = timeProgress?.isOverdue == true
        val isHighPriority = focusTask.task.priority == TaskPriority.HIGH
        val overdueCount = allPinnedTasks.count { it.timeProgress(now)?.isOverdue == true }
        val highPriorityCount = allPinnedTasks.count { it.task.priority == TaskPriority.HIGH }
        val hasFutureDue = dueAt != null && dueAt > now
        val pinnedCount = allPinnedTasks.size
        val activeBudget = budgetSummary?.takeIf { settings.pinDailyBudgetLive }
        val activeMonthly = monthlySummary?.takeIf { settings.pinDailyBudgetLive }

        val rawTitle = focusTask.task.title.ifBlank { context.getString(R.string.app_name) }
        val title = when {
            activeMonthly?.isOverBudget == true -> "⚠ ${strictMonthlyOverspendHeadline(activeMonthly)} • $rawTitle"
            activeBudget?.isOverBudget == true -> "⚠ ${strictOverspendHeadline(activeBudget)} • $rawTitle"
            isOverdue -> "⚠ OVERDUE • $rawTitle"
            else -> rawTitle
        }
        val baseSubtitle = buildPendingListSubtitle(
            context = context,
            focusTask = focusTask,
            allPinnedTasks = allPinnedTasks,
            timeProgress = timeProgress,
            overdueCount = overdueCount
        )
        val subtitle = if (activeMonthly != null) {
            val moneyTag = if (activeMonthly.isOverBudget) {
                "MONTH OVER BY ${formatCompactMoney(abs(activeMonthly.remainingThisMonth), activeMonthly.currencySymbol)}!"
            } else {
                val monthSpent = formatCompactMoney(activeMonthly.spentThisMonth, activeMonthly.currencySymbol)
                val monthLeft = formatCompactMoney(activeMonthly.remainingThisMonth, activeMonthly.currencySymbol)
                "Month $monthSpent spent ($monthLeft left)"
            }
            "$moneyTag • $baseSubtitle"
        } else if (activeBudget != null) {
            val moneyTag = if (activeBudget.isOverBudget) {
                "OVER BY ${formatCompactMoney(abs(activeBudget.remainingToday), activeBudget.currencySymbol)}!"
            } else {
                "Spent ${formatCompactMoney(activeBudget.spentToday, activeBudget.currencySymbol)} • ${formatCompactMoney(activeBudget.remainingToday, activeBudget.currencySymbol)} left"
            }
            "$moneyTag • $baseSubtitle"
        } else {
            baseSubtitle
        }
        val subHeader = buildSubHeader(focusTask, pinnedCount, timeProgress, overdueCount, highPriorityCount)
        val chipText = buildStatusChipText(pinnedCount, overdueCount, isHighPriority, timeProgress, hasFutureDue, dueAt, now)

        val openAppIntent = createOpenAppPendingIntent(context, focusTask.task.id)
        val completeIntent = createServiceActionPendingIntent(
            context = context,
            action = LivePinService.ACTION_COMPLETE_TASK,
            taskId = focusTask.task.id,
            requestCode = 1001
        )
        val nextIntent = createServiceActionPendingIntent(
            context = context,
            action = LivePinService.ACTION_NEXT_TASK,
            taskId = focusTask.task.id,
            requestCode = 1002
        )
        val snoozeIntent = createServiceActionPendingIntent(
            context = context,
            action = LivePinService.ACTION_SNOOZE_TASK,
            taskId = focusTask.task.id,
            requestCode = 1003
        )
        val nextStepIntent = createServiceActionPendingIntent(
            context = context,
            action = LivePinService.ACTION_COMPLETE_NEXT_SUBTASK,
            taskId = focusTask.task.id,
            requestCode = 1005
        )
        val quickAddIntent = createMutableServiceActionPendingIntent(
            context = context,
            action = LivePinService.ACTION_QUICK_ADD_FROM_NOTIFICATION,
            taskId = focusTask.task.id,
            requestCode = 1006
        )
        val dismissGuardIntent = createDismissGuardPendingIntent(context, focusTask.task.id, 1004)

        val channelId = if (alertNow) {
            LiveNotificationChannels.CHANNEL_ALARM_PULSE
        } else {
            LiveNotificationChannels.CHANNEL_LIVE_CAPSULE
        }

        val notification = if (Build.VERSION.SDK_INT >= 36) {
            buildAndroid16PlusLiveUpdate(
                context = context,
                channelId = channelId,
                focusTask = focusTask,
                pinnedCount = pinnedCount,
                overdueCount = overdueCount,
                completedTodayCount = completedTodayCount,
                timeProgress = timeProgress,
                title = title,
                subtitle = subtitle,
                subHeader = subHeader,
                chipText = chipText,
                dueAt = dueAt,
                hasFutureDue = hasFutureDue,
                settings = settings,
                alertNow = alertNow,
                openAppIntent = openAppIntent,
                completeIntent = completeIntent,
                nextIntent = nextIntent,
                nextStepIntent = nextStepIntent,
                quickAddIntent = quickAddIntent,
                snoozeIntent = snoozeIntent,
                dismissGuardIntent = dismissGuardIntent
            )
        } else {
            buildCompatPendingListNotification(
                context = context,
                channelId = channelId,
                focusTask = focusTask,
                allPinnedTasks = allPinnedTasks,
                overdueCount = overdueCount,
                timeProgress = timeProgress,
                title = title,
                subtitle = subtitle,
                subHeader = subHeader,
                chipText = chipText,
                dueAt = dueAt,
                hasFutureDue = hasFutureDue,
                settings = settings,
                alertNow = alertNow,
                openAppIntent = openAppIntent,
                completeIntent = completeIntent,
                nextIntent = nextIntent,
                nextStepIntent = nextStepIntent,
                quickAddIntent = quickAddIntent,
                snoozeIntent = snoozeIntent,
                dismissGuardIntent = dismissGuardIntent,
                budgetSummary = activeBudget,
                monthlySummary = activeMonthly
            )
        }

        // Enforce continuous pinned flags so it remains locked until marked completed
        notification.flags = notification.flags or
            Notification.FLAG_ONGOING_EVENT or
            Notification.FLAG_NO_CLEAR
        return notification
    }

    /**
     * Dedicated continuous Daily Budget Live Notification when 0 tasks are pinned (or primary
     * money-tracking mode is active). Shows Spent vs Remaining, progress bar, inline + Log Spend,
     * quick +50 / +100 buttons, and triggers strict overspend warning if budget is exceeded.
     */
    fun buildDailyBudgetLiveNotification(
        context: Context,
        budgetSummary: DailySpendSummary,
        monthlySummary: MonthlySpendSummary? = null,
        settings: LivePinSettings,
        alertNow: Boolean = false
    ): Notification {
        val openAppIntent = createOpenAppPendingIntent(context, -2L)
        val dismissGuardIntent = createDismissGuardPendingIntent(context, -2L, 1199)
        val quickLogIntent = createMutableServiceActionPendingIntent(
            context = context,
            action = LivePinService.ACTION_QUICK_LOG_EXPENSE,
            taskId = -2L,
            requestCode = 1198
        )
        val quick50Intent = createQuickSpendPendingIntent(context, 50.0, 1196)
        val quick100Intent = createQuickSpendPendingIntent(context, 100.0, 1197)

        val currency = budgetSummary.currencySymbol
        val useMonthly = monthlySummary != null
        val isOver = if (useMonthly) monthlySummary!!.isOverBudget else budgetSummary.isOverBudget
        val pct = (if (useMonthly) monthlySummary!!.spentPercent else budgetSummary.spentPercent).coerceIn(0, 100)
        val spentStr = formatMoney(if (useMonthly) monthlySummary!!.spentThisMonth else budgetSummary.spentToday, currency)
        val limitStr = formatMoney(if (useMonthly) monthlySummary!!.effectiveMonthlyBudget else budgetSummary.dailyBudget, currency)
        val leftStr = formatMoney(
            (if (useMonthly) monthlySummary!!.remainingThisMonth else budgetSummary.remainingToday).coerceAtLeast(0.0),
            currency
        )
        val todayStr = formatCompactMoney(budgetSummary.spentToday, currency)

        val title = when {
            isOver && useMonthly -> "⚠ ${strictMonthlyOverspendHeadline(monthlySummary!!)}"
            isOver -> "⚠ ${strictOverspendHeadline(budgetSummary)}"
            useMonthly -> "$spentStr spent • $leftStr left (${monthlySummary!!.monthLabel})"
            else -> "$leftStr remaining today • Daily Budget"
        }
        val subtitle = when {
            isOver && useMonthly -> strictMonthlyOverspendWarning(monthlySummary!!)
            isOver -> strictOverspendWarning(budgetSummary)
            useMonthly -> "Month $spentStr / $limitStr ($pct%) • Today $todayStr"
            else -> "Spent $spentStr of $limitStr ($pct% used) • ${budgetSummary.todayEntries.size} logged today"
        }
        val subText = when {
            isOver -> "⚠ OVER LIMIT • PAUSE SPENDING"
            useMonthly -> "MONTHLY SPENT • $pct% USED"
            else -> "DAILY MONEY • $pct% USED"
        }
        val chipText = if (isOver) {
            "OVER"
        } else {
            val chipVal = if (useMonthly) monthlySummary!!.spentThisMonth else budgetSummary.remainingToday
            formatCompactMoney(chipVal, currency).take(7)
        }
        val accent = when {
            isOver -> SIGNAL_CRIMSON
            pct >= 80 -> ELECTRIC_AMBER
            else -> MINT_PULSE
        }
        val channelId = if (alertNow || isOver) {
            LiveNotificationChannels.CHANNEL_ALARM_PULSE
        } else {
            LiveNotificationChannels.CHANNEL_LIVE_CAPSULE
        }

        val notification = if (Build.VERSION.SDK_INT >= 36) {
            val remoteInput = RemoteInput.Builder(LivePinService.KEY_QUICK_EXPENSE_TEXT)
                .setLabel("e.g. 150 Coffee or 80")
                .build()
            val logAction = Notification.Action.Builder(
                Icon.createWithResource(context, R.drawable.ic_stat_livepin),
                "+ Log Spend",
                quickLogIntent
            ).addRemoteInput(remoteInput).build()
            val add50Action = Notification.Action.Builder(
                Icon.createWithResource(context, R.drawable.ic_action_snooze),
                "+${budgetSummary.currencySymbol}50",
                quick50Intent
            ).build()
            val add100Action = Notification.Action.Builder(
                Icon.createWithResource(context, R.drawable.ic_action_snooze),
                "+${budgetSummary.currencySymbol}100",
                quick100Intent
            ).build()

            val segments = buildList {
                if (pct > 0) add(Notification.ProgressStyle.Segment(pct).setColor(accent))
                if (100 - pct > 0) add(Notification.ProgressStyle.Segment(100 - pct).setColor(SLATE_TRACK))
            }
            val progressStyle = Notification.ProgressStyle()
                .setStyledByProgress(false)
                .setProgress(pct)
                .setProgressTrackerIcon(Icon.createWithResource(context, R.drawable.ic_stat_livepin))
                .setProgressSegments(segments)

            val builder = Notification.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_stat_livepin)
                .setLargeIcon(createGlossyBadgeBitmap(accent, if (isOver) "!" else budgetSummary.currencySymbol))
                .setContentTitle(title)
                .setContentText(subtitle)
                .setSubText(subText)
                .setOngoing(true)
                .setAutoCancel(false)
                .setOnlyAlertOnce(!alertNow)
                .setColor(accent)
                .setColorized(false)
                .setCategory(Notification.CATEGORY_PROGRESS)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(openAppIntent)
                .setDeleteIntent(dismissGuardIntent)
                .setShowWhen(false)
                .setShortCriticalText(chipText)
                .setStyle(progressStyle)
                .addAction(logAction)
                .addAction(add50Action)
                .addAction(add100Action)
                .setFlag(Notification.FLAG_NO_CLEAR, true)

            builder.addExtras(
                buildLiveAlertExtras(
                    context = context,
                    primaryInfo = title,
                    secondaryInfo = subtitle,
                    chipText = chipText,
                    accentColorArgb = accent
                )
            )
            builder.build()
        } else {
            val compatInput = CompatRemoteInput.Builder(LivePinService.KEY_QUICK_EXPENSE_TEXT)
                .setLabel("e.g. 150 Coffee or 80")
                .build()
            val logAction = NotificationCompat.Action.Builder(
                R.drawable.ic_stat_livepin,
                "+ Log Spend",
                quickLogIntent
            ).addRemoteInput(compatInput).build()

            val builder = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_stat_livepin)
                .setLargeIcon(createGlossyBadgeBitmap(accent, if (isOver) "!" else budgetSummary.currencySymbol))
                .setContentTitle(title)
                .setContentText(subtitle)
                .setSubText(subText)
                .setOngoing(true)
                .setAutoCancel(false)
                .setOnlyAlertOnce(!alertNow)
                .setColor(accent)
                .setColorized(false)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .setProgress(100, pct, false)
                .setContentIntent(openAppIntent)
                .setDeleteIntent(dismissGuardIntent)
                .addAction(logAction)
                .addAction(R.drawable.ic_action_snooze, "+${budgetSummary.currencySymbol}50", quick50Intent)
                .addAction(R.drawable.ic_action_snooze, "+${budgetSummary.currencySymbol}100", quick100Intent)

            if (isOver) {
                builder.setStyle(
                    NotificationCompat.BigTextStyle()
                        .setBigContentTitle(title)
                        .bigText(subtitle)
                )
            } else {
                val entriesToShow = if (useMonthly) monthlySummary!!.monthEntries else budgetSummary.todayEntries
                val inbox = NotificationCompat.InboxStyle()
                    .setBigContentTitle(
                        if (useMonthly) {
                            "${monthlySummary!!.monthLabel}: $spentStr spent • $leftStr left"
                        } else {
                            "Today: $spentStr spent • $leftStr left"
                        }
                    )
                    .setSummaryText(
                        if (useMonthly) {
                            "Limit: $limitStr ($pct%) • Today: $todayStr"
                        } else {
                            "Daily limit: $limitStr ($pct% used)"
                        }
                    )
                entriesToShow.take(4).forEach { entry ->
                    inbox.addLine("• ${entry.effectivePaidTo} (${entry.category.label}): ${formatMoney(entry.amount, currency)}")
                }
                if (entriesToShow.isEmpty()) {
                    inbox.addLine("No expenses logged yet — full $limitStr remaining!")
                }
                builder.setStyle(inbox)
            }

            builder.addExtras(
                buildLiveAlertExtras(
                    context = context,
                    primaryInfo = title,
                    secondaryInfo = subtitle,
                    chipText = chipText,
                    accentColorArgb = accent
                )
            )
            builder.build()
        }

        notification.flags = notification.flags or
            Notification.FLAG_ONGOING_EVENT or
            Notification.FLAG_NO_CLEAR
        return notification
    }

    fun buildAllClearNotification(
        context: Context,
        completedTodayCount: Int,
        settings: LivePinSettings
    ): Notification {
        val openAppIntent = createOpenAppPendingIntent(context, -1L)
        val dismissGuardIntent = createDismissGuardPendingIntent(context, -1L, 1099)
        val quickAddIntent = createMutableServiceActionPendingIntent(
            context = context,
            action = LivePinService.ACTION_QUICK_ADD_FROM_NOTIFICATION,
            taskId = -1L,
            requestCode = 1098
        )
        val accent = settings.accentPreset.primaryHex.toInt()
        val title = "All Clear • LivePin Ready"
        val subtitle = if (completedTodayCount > 0) {
            "0 pending • $completedTodayCount completed • Quick-pin from shade"
        } else {
            "0 pending tasks • Tap + Quick Pin below to add from shade"
        }

        val notification = if (Build.VERSION.SDK_INT >= 36) {
            val remoteInput = RemoteInput.Builder(LivePinService.KEY_QUICK_ADD_TEXT)
                .setLabel("Type a task to pin live…")
                .build()
            val quickPinAction = Notification.Action.Builder(
                Icon.createWithResource(context, R.drawable.ic_stat_livepin),
                "+ Quick Pin",
                quickAddIntent
            ).addRemoteInput(remoteInput).build()

            val builder = Notification.Builder(context, LiveNotificationChannels.CHANNEL_LIVE_CAPSULE)
                .setSmallIcon(R.drawable.ic_stat_livepin)
                .setLargeIcon(createGlossyBadgeBitmap(MINT_PULSE, "✓"))
                .setContentTitle(title)
                .setContentText(subtitle)
                .setSubText("LIVE PIN • READY")
                .setOngoing(true)
                .setAutoCancel(false)
                .setOnlyAlertOnce(true)
                .setColor(accent)
                .setColorized(false)
                .setCategory(Notification.CATEGORY_STATUS)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(openAppIntent)
                .setDeleteIntent(dismissGuardIntent)
                .setShowWhen(false)
                .setShortCriticalText("CLEAR")
                .addAction(quickPinAction)
                .setFlag(Notification.FLAG_NO_CLEAR, true)

            builder.addExtras(
                buildLiveAlertExtras(
                    context = context,
                    primaryInfo = title,
                    secondaryInfo = subtitle,
                    chipText = "CLEAR",
                    accentColorArgb = accent
                )
            )
            builder.build()
        } else {
            val compatInput = CompatRemoteInput.Builder(LivePinService.KEY_QUICK_ADD_TEXT)
                .setLabel("Type a task to pin live…")
                .build()
            val quickPinAction = NotificationCompat.Action.Builder(
                R.drawable.ic_stat_livepin,
                "+ Quick Pin",
                quickAddIntent
            ).addRemoteInput(compatInput).build()

            NotificationCompat.Builder(context, LiveNotificationChannels.CHANNEL_LIVE_CAPSULE)
                .setSmallIcon(R.drawable.ic_stat_livepin)
                .setLargeIcon(createGlossyBadgeBitmap(MINT_PULSE, "✓"))
                .setContentTitle(title)
                .setContentText(subtitle)
                .setSubText("LIVE PIN • READY")
                .setOngoing(true)
                .setAutoCancel(false)
                .setOnlyAlertOnce(true)
                .setColor(accent)
                .setColorized(false)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(openAppIntent)
                .setDeleteIntent(dismissGuardIntent)
                .addAction(quickPinAction)
                .addExtras(
                    buildLiveAlertExtras(
                        context = context,
                        primaryInfo = title,
                        secondaryInfo = subtitle,
                        chipText = "CLEAR",
                        accentColorArgb = accent
                    )
                )
                .build()
        }

        notification.flags = notification.flags or
            Notification.FLAG_ONGOING_EVENT or
            Notification.FLAG_NO_CLEAR
        return notification
    }

    fun buildIndividualTaskNotification(
        context: Context,
        taskWithSubTasks: TaskWithSubTasks,
        settings: LivePinSettings
    ): Notification {
        val task = taskWithSubTasks.task
        val now = System.currentTimeMillis()
        val timeProgress = taskWithSubTasks.timeProgress(now)
        val isOverdue = timeProgress?.isOverdue == true
        val dueAt = task.dueAtMillis
        val hasFutureDue = dueAt != null && dueAt > now

        val openAppIntent = createOpenAppPendingIntent(context, task.id)
        val reqBase = (20_000 + (task.id % 10_000L) * 4).toInt()
        val completeIntent = createServiceActionPendingIntent(
            context = context,
            action = LivePinService.ACTION_COMPLETE_TASK,
            taskId = task.id,
            requestCode = reqBase + 1
        )
        val snoozeIntent = createServiceActionPendingIntent(
            context = context,
            action = LivePinService.ACTION_SNOOZE_TASK,
            taskId = task.id,
            requestCode = reqBase + 2
        )
        val dismissGuardIntent = createDismissGuardPendingIntent(context, task.id, reqBase + 3)

        val subtitle = buildPendingListSubtitle(
            context = context,
            focusTask = taskWithSubTasks,
            allPinnedTasks = listOf(taskWithSubTasks),
            timeProgress = timeProgress,
            overdueCount = if (isOverdue) 1 else 0
        )

        val isHighPriority = task.priority == TaskPriority.HIGH
        val displayTitle = when {
            isOverdue -> "⚠ OVERDUE • ${task.title}"
            else -> task.title
        }
        val subText = when {
            isOverdue -> "⚠ OVERDUE • ${task.category.label}"
            isHighPriority -> "HIGH PRIORITY • ${task.category.label}"
            else -> "${task.category.label} • ${task.priority.label}"
        }

        val taskAccent = if (isOverdue) SIGNAL_CRIMSON else settings.accentPreset.primaryHex.toInt()

        val builder = NotificationCompat.Builder(context, LiveNotificationChannels.CHANNEL_INDIVIDUAL_PINS)
            .setSmallIcon(R.drawable.ic_stat_livepin)
            .setContentTitle(displayTitle)
            .setContentText(subtitle)
            .setSubText(subText)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setColor(taskAccent)
            .setColorized(false)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openAppIntent)
            .setDeleteIntent(dismissGuardIntent)
            .addAction(
                R.drawable.ic_action_done,
                context.getString(R.string.notif_action_complete),
                completeIntent
            )
            .addAction(
                R.drawable.ic_action_snooze,
                context.getString(R.string.notif_action_snooze),
                snoozeIntent
            )

        when {
            timeProgress != null -> builder.setProgress(100, timeProgress.percent, false)
            taskWithSubTasks.totalSubTaskCount > 0 -> builder.setProgress(
                taskWithSubTasks.totalSubTaskCount,
                taskWithSubTasks.completedSubTaskCount,
                false
            )
        }

        if (hasFutureDue && dueAt != null && settings.showChronometerInPill) {
            builder.setWhen(dueAt)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
        }

        if (task.notes.isNotBlank()) {
            builder.setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("${task.notes}\n\n$subtitle")
            )
        }

        val notification = builder.build()
        notification.flags = notification.flags or
            Notification.FLAG_ONGOING_EVENT or
            Notification.FLAG_NO_CLEAR
        return notification
    }

    @androidx.annotation.RequiresApi(36)
    private fun buildAndroid16PlusLiveUpdate(
        context: Context,
        channelId: String,
        focusTask: TaskWithSubTasks,
        pinnedCount: Int,
        overdueCount: Int,
        completedTodayCount: Int,
        timeProgress: TimeProgressInfo?,
        title: String,
        subtitle: String,
        subHeader: String,
        chipText: String,
        dueAt: Long?,
        hasFutureDue: Boolean,
        settings: LivePinSettings,
        alertNow: Boolean,
        openAppIntent: PendingIntent,
        completeIntent: PendingIntent,
        nextIntent: PendingIntent,
        nextStepIntent: PendingIntent,
        quickAddIntent: PendingIntent,
        snoozeIntent: PendingIntent,
        dismissGuardIntent: PendingIntent
    ): Notification {
        val accent = if (overdueCount > 0) {
            SIGNAL_CRIMSON
        } else {
            settings.accentPreset.primaryHex.toInt()
        }
        val progressStyle = buildProgressStyle(
            context = context,
            focusTask = focusTask,
            pinnedCount = pinnedCount,
            completedTodayCount = completedTodayCount,
            timeProgress = timeProgress,
            accentColor = accent
        )

        val builder = Notification.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_livepin)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setSubText(subHeader)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(!alertNow)
            .setColor(accent)
            .setColorized(false)
            .setCategory(Notification.CATEGORY_PROGRESS)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(openAppIntent)
            .setDeleteIntent(dismissGuardIntent)
            .setStyle(progressStyle)
            .setFlag(Notification.FLAG_NO_CLEAR, true)

        // Request Android 16/17 Live Update, Samsung Now Bar, and OnePlus Live Alerts promoted pill
        builder.addExtras(
            buildLiveAlertExtras(
                context = context,
                primaryInfo = title,
                secondaryInfo = subtitle,
                chipText = chipText,
                accentColorArgb = accent
            )
        )

        if (hasFutureDue && dueAt != null && settings.showChronometerInPill) {
            builder.setWhen(dueAt)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
        } else {
            builder.setShowWhen(false)
            builder.setShortCriticalText(chipText)
        }

        // Action 1: Mark focused task Done
        builder.addAction(
            Notification.Action.Builder(
                Icon.createWithResource(context, R.drawable.ic_action_done),
                context.getString(R.string.notif_action_complete),
                completeIntent
            ).build()
        )

        // Action 2 (Smart Interactive): Tick next checklist step OR cycle next pinned task OR inline Quick-Pin
        val hasOpenSubTask = focusTask.orderedSubTasks.any { !it.isDone }
        when {
            hasOpenSubTask -> {
                builder.addAction(
                    Notification.Action.Builder(
                        Icon.createWithResource(context, R.drawable.ic_action_done),
                        "Step ${focusTask.completedSubTaskCount + 1}/${focusTask.totalSubTaskCount}",
                        nextStepIntent
                    ).build()
                )
            }
            pinnedCount > 1 -> {
                builder.addAction(
                    Notification.Action.Builder(
                        Icon.createWithResource(context, R.drawable.ic_action_next),
                        "${context.getString(R.string.notif_action_next)} (${pinnedCount - 1})",
                        nextIntent
                    ).build()
                )
            }
            else -> {
                val remoteInput = RemoteInput.Builder(LivePinService.KEY_QUICK_ADD_TEXT)
                    .setLabel("Quick-pin a new task…")
                    .build()
                builder.addAction(
                    Notification.Action.Builder(
                        Icon.createWithResource(context, R.drawable.ic_stat_livepin),
                        "+ Quick Pin",
                        quickAddIntent
                    ).addRemoteInput(remoteInput).build()
                )
            }
        }

        // Action 3: Custom Snooze / Timer Boost
        builder.addAction(
            Notification.Action.Builder(
                Icon.createWithResource(context, R.drawable.ic_action_snooze),
                "+${settings.defaultSnoozeMinutes}m",
                snoozeIntent
            ).build()
        )

        return builder.build()
    }

    @androidx.annotation.RequiresApi(36)
    private fun buildProgressStyle(
        context: Context,
        focusTask: TaskWithSubTasks,
        pinnedCount: Int,
        completedTodayCount: Int,
        timeProgress: TimeProgressInfo?,
        accentColor: Int
    ): Notification.ProgressStyle {
        val totalSteps = focusTask.totalSubTaskCount
        val doneSteps = focusTask.completedSubTaskCount

        val progressValue: Int
        val segments: List<Notification.ProgressStyle.Segment>
        val points: List<Notification.ProgressStyle.Point>

        when {
            timeProgress != null -> {
                val pct = timeProgress.percent.coerceIn(0, 100)
                progressValue = pct
                val remaining = (100 - pct).coerceAtLeast(0)
                val elapsedColor = if (timeProgress.isOverdue) SIGNAL_CRIMSON else ELECTRIC_AMBER
                segments = buildList {
                    if (pct > 0) {
                        add(Notification.ProgressStyle.Segment(pct).setColor(elapsedColor))
                    }
                    if (remaining > 0) {
                        add(Notification.ProgressStyle.Segment(remaining).setColor(SLATE_TRACK))
                    }
                }
                points = listOf(
                    Notification.ProgressStyle.Point(25).setColor(if (pct >= 25) elapsedColor else Color.WHITE),
                    Notification.ProgressStyle.Point(50).setColor(if (pct >= 50) elapsedColor else Color.WHITE),
                    Notification.ProgressStyle.Point(75).setColor(if (pct >= 75) elapsedColor else Color.WHITE)
                )
            }

            totalSteps > 0 -> {
                val pct = ((doneSteps * 100) / totalSteps).coerceIn(0, 100)
                progressValue = pct
                val remaining = (100 - pct).coerceAtLeast(0)
                segments = buildList {
                    if (pct > 0) {
                        add(Notification.ProgressStyle.Segment(pct).setColor(MINT_PULSE))
                    }
                    if (remaining > 0) {
                        add(Notification.ProgressStyle.Segment(remaining).setColor(accentColor))
                    }
                }
                points = (1 until totalSteps).map { idx ->
                    val pos = (idx * 100) / totalSteps
                    Notification.ProgressStyle.Point(pos)
                        .setColor(if (idx <= doneSteps) MINT_PULSE else Color.WHITE)
                }
            }

            else -> {
                val totalPool = (completedTodayCount + pinnedCount).coerceAtLeast(1)
                val pct = ((completedTodayCount * 100) / totalPool).coerceIn(6, 96)
                progressValue = pct
                segments = listOf(
                    Notification.ProgressStyle.Segment(pct).setColor(MINT_PULSE),
                    Notification.ProgressStyle.Segment((100 - pct).coerceAtLeast(1)).setColor(SLATE_TRACK)
                )
                points = listOf(
                    Notification.ProgressStyle.Point(pct).setColor(accentColor)
                )
            }
        }

        return Notification.ProgressStyle()
            .setStyledByProgress(false)
            .setProgress(progressValue)
            .setProgressTrackerIcon(Icon.createWithResource(context, R.drawable.ic_stat_livepin))
            .setProgressSegments(segments)
            .setProgressPoints(points)
    }

    private fun buildCompatPendingListNotification(
        context: Context,
        channelId: String,
        focusTask: TaskWithSubTasks,
        allPinnedTasks: List<TaskWithSubTasks>,
        overdueCount: Int,
        timeProgress: TimeProgressInfo?,
        title: String,
        subtitle: String,
        subHeader: String,
        chipText: String,
        dueAt: Long?,
        hasFutureDue: Boolean,
        settings: LivePinSettings,
        alertNow: Boolean,
        openAppIntent: PendingIntent,
        completeIntent: PendingIntent,
        nextIntent: PendingIntent,
        nextStepIntent: PendingIntent,
        quickAddIntent: PendingIntent,
        snoozeIntent: PendingIntent,
        dismissGuardIntent: PendingIntent,
        budgetSummary: DailySpendSummary? = null,
        monthlySummary: MonthlySpendSummary? = null
    ): Notification {
        val accent = if (monthlySummary?.isOverBudget == true || budgetSummary?.isOverBudget == true || overdueCount > 0) {
            SIGNAL_CRIMSON
        } else {
            settings.accentPreset.primaryHex.toInt()
        }
        val pinnedCount = allPinnedTasks.size
        val now = System.currentTimeMillis()

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_livepin)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setSubText(subHeader)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(!alertNow)
            .setColor(accent)
            .setColorized(false)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openAppIntent)
            .setDeleteIntent(dismissGuardIntent)
            .addAction(
                R.drawable.ic_action_done,
                context.getString(R.string.notif_action_complete),
                completeIntent
            )

        val hasOpenSubTask = focusTask.orderedSubTasks.any { !it.isDone }
        when {
            hasOpenSubTask -> {
                builder.addAction(
                    R.drawable.ic_action_done,
                    "Step ${focusTask.completedSubTaskCount + 1}/${focusTask.totalSubTaskCount}",
                    nextStepIntent
                )
            }
            pinnedCount > 1 -> {
                builder.addAction(
                    R.drawable.ic_action_next,
                    "${context.getString(R.string.notif_action_next)} (${pinnedCount - 1})",
                    nextIntent
                )
            }
            else -> {
                val compatInput = CompatRemoteInput.Builder(LivePinService.KEY_QUICK_ADD_TEXT)
                    .setLabel("Quick-pin a new task…")
                    .build()
                builder.addAction(
                    NotificationCompat.Action.Builder(
                        R.drawable.ic_stat_livepin,
                        "+ Quick Pin",
                        quickAddIntent
                    ).addRemoteInput(compatInput).build()
                )
            }
        }

        builder.addAction(
            R.drawable.ic_action_snooze,
            "+${settings.defaultSnoozeMinutes}m",
            snoozeIntent
        )

        when {
            timeProgress != null -> builder.setProgress(100, timeProgress.percent, false)
            focusTask.totalSubTaskCount > 0 -> builder.setProgress(
                focusTask.totalSubTaskCount,
                focusTask.completedSubTaskCount,
                false
            )
        }

        if (hasFutureDue && dueAt != null && settings.showChronometerInPill) {
            builder.setWhen(dueAt)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
        }

        // Display the full current list of pending pinned tasks (and focused subtasks) in InboxStyle
        val highCount = allPinnedTasks.count { it.task.priority == TaskPriority.HIGH }
        val bigTitle = when {
            overdueCount > 0 ->
                "⚠ $overdueCount Overdue • $pinnedCount Pending ${if (pinnedCount == 1) "Task" else "Tasks"}"
            highCount > 0 ->
                "$highCount High Priority • $pinnedCount Pending ${if (pinnedCount == 1) "Task" else "Tasks"}"
            else ->
                "$pinnedCount Pending Live ${if (pinnedCount == 1) "Task" else "Tasks"}"
        }
        val inboxStyle = NotificationCompat.InboxStyle()
            .setBigContentTitle(bigTitle)
            .setSummaryText(context.getString(R.string.notif_locked_until_done))

        allPinnedTasks.take(5).forEachIndexed { idx, item ->
            val tp = item.timeProgress(now)
            val isItemHigh = item.task.priority == TaskPriority.HIGH
            val marker = if (item.task.id == focusTask.task.id) "▶" else "•"
            val highTag = if (isItemHigh) " [High]" else ""
            val progressTag = when {
                tp != null && tp.isOverdue -> " ⚠ [OVERDUE]"
                tp != null -> " [${tp.percent}% elapsed]"
                item.totalSubTaskCount > 0 -> " [${item.completedSubTaskCount}/${item.totalSubTaskCount}]"
                else -> ""
            }
            inboxStyle.addLine("$marker ${idx + 1}. ${item.task.title}$highTag$progressTag")
            if (item.task.id == focusTask.task.id && item.orderedSubTasks.isNotEmpty()) {
                item.orderedSubTasks.take(2).forEach { step ->
                    val tick = if (step.isDone) "✓" else "○"
                    inboxStyle.addLine("    $tick ${step.title}")
                }
            }
        }
        if (pinnedCount > 5) {
            inboxStyle.addLine("+${pinnedCount - 5} more pending tasks")
        }
        if (monthlySummary != null) {
            val moneyLine = if (monthlySummary.isOverBudget) {
                "⚠ ${strictMonthlyOverspendHeadline(monthlySummary)}"
            } else {
                val todayPart = budgetSummary?.let { " • Today ${formatCompactMoney(it.spentToday, monthlySummary.currencySymbol)}" } ?: ""
                "Month Spent: ${formatMoney(monthlySummary.spentThisMonth, monthlySummary.currencySymbol)} • ${formatMoney(monthlySummary.remainingThisMonth, monthlySummary.currencySymbol)} left$todayPart"
            }
            inboxStyle.addLine(moneyLine)
        } else if (budgetSummary != null) {
            val moneyLine = if (budgetSummary.isOverBudget) {
                "⚠ ${strictOverspendHeadline(budgetSummary)}"
            } else {
                "Today's Money: ${formatMoney(budgetSummary.spentToday, budgetSummary.currencySymbol)} spent • ${formatMoney(budgetSummary.remainingToday, budgetSummary.currencySymbol)} left"
            }
            inboxStyle.addLine(moneyLine)
        }
        builder.setStyle(inboxStyle)
        builder.addExtras(
            buildLiveAlertExtras(
                context = context,
                primaryInfo = title,
                secondaryInfo = subtitle,
                chipText = chipText,
                accentColorArgb = accent
            )
        )

        return builder.build()
    }

    private fun buildSubHeader(
        focusTask: TaskWithSubTasks,
        pinnedCount: Int,
        timeProgress: TimeProgressInfo?,
        overdueCount: Int,
        highPriorityCount: Int
    ): String {
        val status = when {
            overdueCount > 1 -> "⚠ $overdueCount OVERDUE"
            timeProgress?.isOverdue == true || overdueCount == 1 -> "⚠ OVERDUE"
            focusTask.task.priority == TaskPriority.HIGH -> "HIGH PRIORITY"
            timeProgress != null -> "${timeProgress.percent}% TIME ELAPSED"
            highPriorityCount > 0 -> "$highPriorityCount HIGH"
            else -> "LIVE PIN"
        }
        val queue = if (pinnedCount > 1) " • $pinnedCount pending" else ""
        return "$status • ${focusTask.task.category.label}$queue"
    }

    private fun buildPendingListSubtitle(
        context: Context,
        focusTask: TaskWithSubTasks,
        allPinnedTasks: List<TaskWithSubTasks>,
        timeProgress: TimeProgressInfo?,
        overdueCount: Int
    ): String {
        val parts = mutableListOf<String>()
        if (timeProgress != null) {
            val formatted = SimpleDateFormat("h:mm a", Locale.getDefault())
                .format(Date(timeProgress.dueAtMillis))
            parts += if (timeProgress.isOverdue) {
                "OVERDUE • Due since $formatted"
            } else {
                "${timeProgress.percent}% elapsed • Due $formatted"
            }
        } else if (overdueCount > 0) {
            parts += "⚠ $overdueCount overdue ${if (overdueCount == 1) "task" else "tasks"}"
        } else if (focusTask.totalSubTaskCount > 0) {
            parts += "${focusTask.completedSubTaskCount}/${focusTask.totalSubTaskCount} steps done"
        }

        val otherPending = allPinnedTasks
            .filter { it.task.id != focusTask.task.id }
            .take(2)
            .map { item -> item.task.title }

        if (otherPending.isNotEmpty()) {
            val extra = (allPinnedTasks.size - 1 - otherPending.size).coerceAtLeast(0)
            val tail = if (extra > 0) " +$extra more" else ""
            parts += "Next: ${otherPending.joinToString(", ")}$tail"
        } else if (focusTask.task.notes.isNotBlank() && parts.size < 2) {
            parts += focusTask.task.notes.take(64)
        }

        if (parts.isEmpty()) {
            parts += context.getString(R.string.notif_locked_until_done)
        }
        return parts.joinToString(" • ")
    }

    private fun buildStatusChipText(
        pinnedCount: Int,
        overdueCount: Int,
        isHighPriority: Boolean,
        timeProgress: TimeProgressInfo?,
        hasFutureDue: Boolean,
        dueAt: Long?,
        now: Long
    ): String {
        if (overdueCount > 1) return "${overdueCount} DUE"
        if (timeProgress?.isOverdue == true || overdueCount == 1) return "DUE"
        if (timeProgress != null) return "${timeProgress.percent}%"
        if (hasFutureDue && dueAt != null) {
            val diffMins = ((dueAt - now) / 60_000L).coerceAtLeast(1L)
            return when {
                diffMins < 60L -> "${diffMins}m"
                diffMins < 24 * 60L -> "${diffMins / 60L}h"
                else -> "${diffMins / (24 * 60L)}d"
            }
        }
        if (isHighPriority) return "HIGH"
        return if (pinnedCount > 1) "$pinnedCount PIN" else "LIVE"
    }

    private fun accentColorForPriority(priority: TaskPriority): Int = when (priority) {
        TaskPriority.HIGH -> SIGNAL_CRIMSON
        TaskPriority.MEDIUM -> ELECTRIC_AMBER
        TaskPriority.LOW -> MINT_PULSE
    }

    private fun createOpenAppPendingIntent(context: Context, taskId: Long): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(LivePinService.EXTRA_TASK_ID, taskId)
        }
        return PendingIntent.getActivity(
            context,
            9000,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createServiceActionPendingIntent(
        context: Context,
        action: String,
        taskId: Long,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, LivePinService::class.java).apply {
            this.action = action
            putExtra(LivePinService.EXTRA_TASK_ID, taskId)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            PendingIntent.getForegroundService(context, requestCode, intent, flags)
        } else {
            PendingIntent.getService(context, requestCode, intent, flags)
        }
    }

    private fun createMutableServiceActionPendingIntent(
        context: Context,
        action: String,
        taskId: Long,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, LivePinService::class.java).apply {
            this.action = action
            putExtra(LivePinService.EXTRA_TASK_ID, taskId)
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            PendingIntent.getForegroundService(context, requestCode, intent, flags)
        } else {
            PendingIntent.getService(context, requestCode, intent, flags)
        }
    }

    private fun createQuickSpendPendingIntent(
        context: Context,
        amount: Double,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, LivePinService::class.java).apply {
            action = LivePinService.ACTION_QUICK_LOG_EXPENSE
            putExtra(LivePinService.EXTRA_EXPENSE_AMOUNT, amount)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            PendingIntent.getForegroundService(context, requestCode, intent, flags)
        } else {
            PendingIntent.getService(context, requestCode, intent, flags)
        }
    }

    private fun createGlossyBadgeBitmap(accentColor: Int, symbol: String): Bitmap {
        val size = 144
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = size / 2f
        val cy = size / 2f
        val outerR = size * 0.48f
        val orbR = size * 0.42f

        val r = Color.red(accentColor)
        val g = Color.green(accentColor)
        val b = Color.blue(accentColor)

        // Subtle outer color-tinted ambient glow halo
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, outerR,
                intArrayOf(
                    Color.argb(120, r, g, b),
                    Color.argb(42, r, g, b),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0.55f, 0.82f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, outerR, glowPaint)

        // Circular translucent color-tinted glass orb body
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx - orbR, cy - orbR, cx + orbR, cy + orbR,
                Color.argb(
                    236,
                    (r + 54).coerceAtMost(255),
                    (g + 48).coerceAtMost(255),
                    (b + 54).coerceAtMost(255)
                ),
                Color.argb(
                    228,
                    (r * 0.62f).toInt(),
                    (g * 0.62f).toInt(),
                    (b * 0.68f).toInt()
                ),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, orbR, basePaint)

        // Upper liquid-glass specular sheen dome
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx - orbR * 0.28f, cy - orbR * 0.42f, orbR * 1.15f,
                intArrayOf(
                    Color.argb(175, 255, 255, 255),
                    Color.argb(46, 255, 255, 255),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.42f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, orbR, sheenPaint)

        // Subtle lower bounce-light tint
        val bouncePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx + orbR * 0.25f, cy + orbR * 0.55f, orbR * 0.85f,
                intArrayOf(Color.argb(72, 255, 255, 255), Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, orbR, bouncePaint)

        // Crisp frosted glass rim ring
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.2f
            shader = LinearGradient(
                cx, cy - orbR, cx, cy + orbR,
                Color.argb(185, 255, 255, 255),
                Color.argb(64, 255, 255, 255),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, orbR - 1.6f, rimPaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = 54f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setShadowLayer(4f, 0f, 2f, Color.argb(90, 0, 0, 0))
        }
        val fm = textPaint.fontMetrics
        val baseline = cy - (fm.ascent + fm.descent) / 2f
        canvas.drawText(symbol.take(2), cx, baseline, textPaint)

        return bmp
    }

    /**
     * Builds a generic glossy foreground notification for any [com.example.capsule.ReminderProvider]
     * item (e.g., Countdown Timer or future third-party/feature modules) with zero hardcoded module logic.
     */
    fun buildProviderCapsuleNotification(
        context: Context,
        item: com.example.capsule.CapsuleItem,
        settings: LivePinSettings,
        alertNow: Boolean = false
    ): Notification {
        val openAppIntent = createOpenAppPendingIntent(context, -1L)
        val dismissGuardIntent = createDismissGuardPendingIntent(context, -1L, 4204)
        val channelId = if (alertNow) {
            LiveNotificationChannels.CHANNEL_ALARM_PULSE
        } else {
            LiveNotificationChannels.CHANNEL_LIVE_CAPSULE
        }
        val progress = item.progress
        val badgeText = item.badgeSymbol?.take(2)?.ifBlank { "LP" } ?: "LP"

        val pct = ((progress?.fraction ?: 0f) * 100f).toInt().coerceIn(0, 100)
        val chipText = item.collapsedStatText.take(7).ifBlank { item.tabLabel.take(6).uppercase() }

        val notification = if (Build.VERSION.SDK_INT >= 36) {
            val segments = buildList {
                if (pct > 0) add(Notification.ProgressStyle.Segment(pct).setColor(item.accentColorArgb))
                if (100 - pct > 0) add(Notification.ProgressStyle.Segment(100 - pct).setColor(SLATE_TRACK))
            }
            val progressStyle = Notification.ProgressStyle()
                .setStyledByProgress(false)
                .setProgress(pct)
                .setProgressTrackerIcon(Icon.createWithResource(context, R.drawable.ic_stat_livepin))
                .setProgressSegments(segments)

            val builder = Notification.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_stat_livepin)
                .setLargeIcon(createGlossyBadgeBitmap(item.accentColorArgb, badgeText))
                .setContentTitle(item.title)
                .setContentText(item.warningBanner ?: item.subtitle)
                .setSubText("${item.tabLabel} • LivePin")
                .setColor(item.accentColorArgb)
                .setColorized(false)
                .setOngoing(true)
                .setAutoCancel(false)
                .setOnlyAlertOnce(!alertNow)
                .setCategory(Notification.CATEGORY_PROGRESS)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(openAppIntent)
                .setStyle(progressStyle)
                .setFlag(Notification.FLAG_NO_CLEAR, true)

            if (settings.swipeGuardEnabled) {
                builder.setDeleteIntent(dismissGuardIntent)
            }
            if (progress != null && progress.isTicking && progress.endMillis != null && settings.showChronometerInPill) {
                builder.setWhen(progress.endMillis)
                    .setShowWhen(true)
                    .setUsesChronometer(true)
                    .setChronometerCountDown(true)
            } else {
                builder.setShowWhen(false)
                builder.setShortCriticalText(chipText)
            }
            builder.addExtras(
                buildLiveAlertExtras(
                    context = context,
                    primaryInfo = item.title,
                    secondaryInfo = item.warningBanner ?: item.subtitle,
                    chipText = chipText,
                    accentColorArgb = item.accentColorArgb
                )
            )
            item.primaryActions.take(3).forEachIndexed { idx, actionBtn ->
                builder.addAction(
                    Notification.Action.Builder(
                        Icon.createWithResource(context, R.drawable.ic_stat_livepin),
                        actionBtn.label,
                        createProviderActionPendingIntent(
                            context = context,
                            action = actionBtn.action,
                            requestCode = 4300 + idx
                        )
                    ).build()
                )
            }
            builder.build()
        } else {
            val builder = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_stat_livepin)
                .setLargeIcon(createGlossyBadgeBitmap(item.accentColorArgb, badgeText))
                .setContentTitle(item.title)
                .setContentText(item.warningBanner ?: item.subtitle)
                .setSubText("${item.tabLabel} • LivePin")
                .setColor(item.accentColorArgb)
                .setColorized(false)
                .setOngoing(true)
                .setAutoCancel(false)
                .setOnlyAlertOnce(!alertNow)
                .setSilent(!alertNow)
                .setPriority(if (alertNow || item.isUrgent) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .setContentIntent(openAppIntent)

            if (settings.swipeGuardEnabled) {
                builder.setDeleteIntent(dismissGuardIntent)
            }

            if (progress != null) {
                if (progress.isTicking && progress.endMillis != null && settings.showChronometerInPill) {
                    builder.setWhen(progress.endMillis)
                    builder.setShowWhen(true)
                    builder.setUsesChronometer(true)
                    builder.setChronometerCountDown(true)
                }
                builder.setProgress(100, pct, false)
            }

            val bigText = buildString {
                append(item.subtitle)
                if (!item.warningBanner.isNullOrBlank()) {
                    append("\n")
                    append(item.warningBanner)
                }
                if (item.queueItems.isNotEmpty()) {
                    append("\n")
                    append(item.queueItems.joinToString(" • ") { it.label })
                }
            }
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            builder.addExtras(
                buildLiveAlertExtras(
                    context = context,
                    primaryInfo = item.title,
                    secondaryInfo = item.warningBanner ?: item.subtitle,
                    chipText = chipText,
                    accentColorArgb = item.accentColorArgb
                )
            )

            item.primaryActions.take(3).forEachIndexed { idx, actionBtn ->
                builder.addAction(
                    0,
                    actionBtn.label,
                    createProviderActionPendingIntent(
                        context = context,
                        action = actionBtn.action,
                        requestCode = 4300 + idx
                    )
                )
            }
            builder.build()
        }

        notification.flags = notification.flags or
            Notification.FLAG_ONGOING_EVENT or
            Notification.FLAG_NO_CLEAR
        return notification
    }

    private fun createProviderActionPendingIntent(
        context: Context,
        action: com.example.capsule.CapsuleAction,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, LivePinService::class.java).apply {
            this.action = LivePinService.ACTION_PROVIDER_ACTION
            putExtra(LivePinService.EXTRA_PROVIDER_ID, action.providerId)
            putExtra(LivePinService.EXTRA_PROVIDER_ACTION_ID, action.actionId)
            putExtra(LivePinService.EXTRA_PROVIDER_TARGET_ID, action.targetId)
            putExtra(LivePinService.EXTRA_PROVIDER_PAYLOAD, action.payload)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            PendingIntent.getForegroundService(context, requestCode, intent, flags)
        } else {
            PendingIntent.getService(context, requestCode, intent, flags)
        }
    }

    private fun createDismissGuardPendingIntent(
        context: Context,
        taskId: Long,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, LivePinDismissReceiver::class.java).apply {
            action = LivePinDismissReceiver.ACTION_NOTIFICATION_DISMISSED
            putExtra(LivePinService.EXTRA_TASK_ID, taskId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
