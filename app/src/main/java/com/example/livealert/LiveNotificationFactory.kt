package com.example.livealert

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.Icon
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.LivePinSettings
import com.example.data.TaskPriority
import com.example.data.TaskWithSubTasks
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Builds Android 16 & 17 Live Update promoted notifications (Notification.ProgressStyle +
 * requestPromotedOngoing + setShortCriticalText + live countdown chronometer) and OnePlus
 * OxygenOS Live Alert-compatible continuous notifications with zero RemoteViews.
 */
object LiveNotificationFactory {

    private const val SIGNAL_CRIMSON = 0xFFEB0028.toInt()
    private const val MINT_PULSE = 0xFF00D09C.toInt()
    private const val ELECTRIC_AMBER = 0xFFFFA726.toInt()
    private const val SLATE_TRACK = 0xFF3A3A48.toInt()

    fun buildLiveCapsuleNotification(
        context: Context,
        focusTask: TaskWithSubTasks,
        allPinnedTasks: List<TaskWithSubTasks>,
        completedTodayCount: Int,
        settings: LivePinSettings,
        alertNow: Boolean = false
    ): Notification {
        val now = System.currentTimeMillis()
        val dueAt = focusTask.task.dueAtMillis
        val isOverdue = dueAt != null && dueAt <= now
        val hasFutureDue = dueAt != null && dueAt > now
        val pinnedCount = allPinnedTasks.size

        val title = focusTask.task.title.ifBlank { context.getString(R.string.app_name) }
        val subtitle = buildSubtitle(context, focusTask, pinnedCount, isOverdue, dueAt)
        val subHeader = buildSubHeader(focusTask, pinnedCount, isOverdue)
        val chipText = buildStatusChipText(pinnedCount, isOverdue, hasFutureDue, dueAt, now)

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
                completedTodayCount = completedTodayCount,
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
                snoozeIntent = snoozeIntent,
                dismissGuardIntent = dismissGuardIntent
            )
        } else {
            buildCompatContinuousNotification(
                context = context,
                channelId = channelId,
                focusTask = focusTask,
                pinnedCount = pinnedCount,
                title = title,
                subtitle = subtitle,
                subHeader = subHeader,
                dueAt = dueAt,
                hasFutureDue = hasFutureDue,
                settings = settings,
                alertNow = alertNow,
                openAppIntent = openAppIntent,
                completeIntent = completeIntent,
                nextIntent = nextIntent,
                snoozeIntent = snoozeIntent,
                dismissGuardIntent = dismissGuardIntent
            )
        }

        // Enforce continuous pinned flags so it remains locked until marked completed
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
        val dueAt = task.dueAtMillis
        val isOverdue = dueAt != null && dueAt <= now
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

        val subtitle = buildSubtitle(context, taskWithSubTasks, 1, isOverdue, dueAt)

        val builder = NotificationCompat.Builder(context, LiveNotificationChannels.CHANNEL_INDIVIDUAL_PINS)
            .setSmallIcon(R.drawable.ic_stat_livepin)
            .setContentTitle(task.title)
            .setContentText(subtitle)
            .setSubText("${task.category.label} • ${task.priority.label}")
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setColor(accentColorForPriority(task.priority))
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

        if (taskWithSubTasks.totalSubTaskCount > 0) {
            builder.setProgress(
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
        completedTodayCount: Int,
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
        snoozeIntent: PendingIntent,
        dismissGuardIntent: PendingIntent
    ): Notification {
        val accent = accentColorForPriority(focusTask.task.priority)
        val progressStyle = buildProgressStyle(
            context = context,
            focusTask = focusTask,
            pinnedCount = pinnedCount,
            completedTodayCount = completedTodayCount,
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
            .setColorized(true)
            .setCategory(Notification.CATEGORY_PROGRESS)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(openAppIntent)
            .setDeleteIntent(dismissGuardIntent)
            .setStyle(progressStyle)
            .setFlag(Notification.FLAG_NO_CLEAR, true)

        // Request Android 16/17 Live Update / OnePlus Live Alerts promoted ongoing pill
        builder.extras.putBoolean("android.requestPromotedOngoing", true)

        if (hasFutureDue && dueAt != null && settings.showChronometerInPill) {
            // Android 16/17 status chip renders a live countdown when usesChronometer + countDown are set
            builder.setWhen(dueAt)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
        } else {
            // Concise <= 7-char status chip guaranteed to show in OnePlus Live Alerts & Android 16/17 pill
            builder.setShowWhen(false)
            builder.setShortCriticalText(chipText)
        }

        // Primary one-tap completion action directly inside the live notification
        builder.addAction(
            Notification.Action.Builder(
                Icon.createWithResource(context, R.drawable.ic_action_done),
                context.getString(R.string.notif_action_complete),
                completeIntent
            ).build()
        )

        if (pinnedCount > 1) {
            builder.addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(context, R.drawable.ic_action_next),
                    "${context.getString(R.string.notif_action_next)} (${pinnedCount - 1})",
                    nextIntent
                ).build()
            )
        }

        builder.addAction(
            Notification.Action.Builder(
                Icon.createWithResource(context, R.drawable.ic_action_snooze),
                context.getString(R.string.notif_action_snooze),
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
        accentColor: Int
    ): Notification.ProgressStyle {
        val totalSteps = focusTask.totalSubTaskCount
        val doneSteps = focusTask.completedSubTaskCount

        val progressValue: Int
        val segments: List<Notification.ProgressStyle.Segment>
        val points: List<Notification.ProgressStyle.Point>

        if (totalSteps > 0) {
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
        } else {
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

        return Notification.ProgressStyle()
            .setStyledByProgress(false)
            .setProgress(progressValue)
            .setProgressTrackerIcon(Icon.createWithResource(context, R.drawable.ic_stat_livepin))
            .setProgressSegments(segments)
            .setProgressPoints(points)
    }

    private fun buildCompatContinuousNotification(
        context: Context,
        channelId: String,
        focusTask: TaskWithSubTasks,
        pinnedCount: Int,
        title: String,
        subtitle: String,
        subHeader: String,
        dueAt: Long?,
        hasFutureDue: Boolean,
        settings: LivePinSettings,
        alertNow: Boolean,
        openAppIntent: PendingIntent,
        completeIntent: PendingIntent,
        nextIntent: PendingIntent,
        snoozeIntent: PendingIntent,
        dismissGuardIntent: PendingIntent
    ): Notification {
        val accent = accentColorForPriority(focusTask.task.priority)
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_livepin)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setSubText(subHeader)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(!alertNow)
            .setColor(accent)
            .setColorized(true)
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

        if (pinnedCount > 1) {
            builder.addAction(
                R.drawable.ic_action_next,
                "${context.getString(R.string.notif_action_next)} (${pinnedCount - 1})",
                nextIntent
            )
        }

        builder.addAction(
            R.drawable.ic_action_snooze,
            context.getString(R.string.notif_action_snooze),
            snoozeIntent
        )

        if (focusTask.totalSubTaskCount > 0) {
            builder.setProgress(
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

        if (focusTask.task.notes.isNotBlank()) {
            builder.setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("${focusTask.task.notes}\n\n$subtitle")
            )
        }

        return builder.build()
    }

    private fun buildSubHeader(
        focusTask: TaskWithSubTasks,
        pinnedCount: Int,
        isOverdue: Boolean
    ): String {
        val status = if (isOverdue) "OVERDUE" else "LIVE PIN"
        val queue = if (pinnedCount > 1) " • +${pinnedCount - 1} more" else ""
        return "$status • ${focusTask.task.category.label}$queue"
    }

    private fun buildSubtitle(
        context: Context,
        focusTask: TaskWithSubTasks,
        pinnedCount: Int,
        isOverdue: Boolean,
        dueAt: Long?
    ): String {
        val parts = mutableListOf<String>()
        if (focusTask.totalSubTaskCount > 0) {
            parts += "${focusTask.completedSubTaskCount}/${focusTask.totalSubTaskCount} steps done"
        }
        if (dueAt != null) {
            val formatted = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(dueAt))
            parts += if (isOverdue) "Due since $formatted" else "Due $formatted"
        }
        if (focusTask.task.notes.isNotBlank() && parts.size < 2) {
            parts += focusTask.task.notes.take(64)
        }
        if (parts.isEmpty()) {
            parts += if (pinnedCount > 1) {
                "$pinnedCount tasks locked until completed"
            } else {
                context.getString(R.string.notif_locked_until_done)
            }
        }
        return parts.joinToString(" • ")
    }

    private fun buildStatusChipText(
        pinnedCount: Int,
        isOverdue: Boolean,
        hasFutureDue: Boolean,
        dueAt: Long?,
        now: Long
    ): String {
        if (isOverdue) return "DUE"
        if (hasFutureDue && dueAt != null) {
            val diffMins = ((dueAt - now) / 60_000L).coerceAtLeast(1L)
            return when {
                diffMins < 60L -> "${diffMins}m"
                diffMins < 24 * 60L -> "${diffMins / 60L}h"
                else -> "${diffMins / (24 * 60L)}d"
            }
        }
        return if (pinnedCount > 1) "$pinnedCount PIN" else "LIVE"
    }

    private fun accentColorForPriority(priority: TaskPriority): Int = when (priority) {
        TaskPriority.CRITICAL -> SIGNAL_CRIMSON
        TaskPriority.HIGH -> ELECTRIC_AMBER
        TaskPriority.NORMAL -> MINT_PULSE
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

    /**
     * Android 17 safe: Notification actions target LivePinService directly via
     * PendingIntent.getForegroundService rather than self-broadcasts so user taps
     * execute immediately even if the app process was cached/frozen.
     */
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
