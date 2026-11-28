package com.example.livealert

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

data class LiveCapabilitiesStatus(
    val sdkInt: Int,
    val isAndroid16OrHigher: Boolean,
    val isOnePlusDevice: Boolean,
    val manufacturerLabel: String,
    val notificationsGranted: Boolean,
    val promotedLiveUpdatesAllowed: Boolean,
    val exactAlarmsAllowed: Boolean,
    val batteryUnrestricted: Boolean,
    val overlayPermissionGranted: Boolean,
    val notificationListenerGranted: Boolean = false
) {
    val isFullyReadyForLiveAction: Boolean
        get() = notificationsGranted && (!isAndroid16OrHigher || promotedLiveUpdatesAllowed)
}

object LiveDiagnostics {

    fun inspect(context: Context): LiveCapabilitiesStatus {
        val sdk = Build.VERSION.SDK_INT
        val isAndroid16Plus = sdk >= 36
        val manufacturer = (Build.MANUFACTURER ?: "Android").trim()
        val brand = (Build.BRAND ?: "").trim()
        val isOnePlus = manufacturer.equals("OnePlus", ignoreCase = true) ||
            brand.equals("OnePlus", ignoreCase = true)

        val notificationsGranted = if (sdk >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val notificationManager = context.getSystemService(NotificationManager::class.java)
        val promotedAllowed = if (sdk >= 36 && notificationManager != null) {
            runCatching { notificationManager.canPostPromotedNotifications() }.getOrDefault(false)
        } else {
            notificationsGranted
        }

        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val exactAlarmsAllowed = if (sdk >= Build.VERSION_CODES.S && alarmManager != null) {
            runCatching { alarmManager.canScheduleExactAlarms() }.getOrDefault(true)
        } else {
            true
        }

        val powerManager = context.getSystemService(PowerManager::class.java)
        val batteryUnrestricted = powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: false
        val overlayPermissionGranted = runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
        val notificationListenerGranted = runCatching {
            NotificationManagerCompat.getEnabledListenerPackages(context)
                .contains(context.packageName)
        }.getOrDefault(false)

        return LiveCapabilitiesStatus(
            sdkInt = sdk,
            isAndroid16OrHigher = isAndroid16Plus,
            isOnePlusDevice = isOnePlus,
            manufacturerLabel = if (isOnePlus) "OnePlus (OxygenOS)" else manufacturer,
            notificationsGranted = notificationsGranted,
            promotedLiveUpdatesAllowed = promotedAllowed,
            exactAlarmsAllowed = exactAlarmsAllowed,
            batteryUnrestricted = batteryUnrestricted,
            overlayPermissionGranted = overlayPermissionGranted,
            notificationListenerGranted = notificationListenerGranted
        )
    }

    fun openPromotedNotificationsSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= 36) {
            val promotedActions = listOf(
                "android.settings.APP_NOTIFICATION_PROMOTION_SETTINGS",
                "android.settings.ACTION_MANAGE_APP_PROMOTED_NOTIFICATIONS"
            )
            for (action in promotedActions) {
                val intent = Intent(action).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (intent.resolveActivity(context.packageManager) != null) {
                    runCatching {
                        context.startActivity(intent)
                        return
                    }
                }
            }
        }
        val fallback = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        launchSafely(context, fallback)
    }

    fun openNotificationChannelSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                putExtra(Settings.EXTRA_CHANNEL_ID, LiveNotificationChannels.CHANNEL_LIVE_CAPSULE)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        }
        launchSafely(context, intent)
    }

    fun openExactAlarmSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        }
        launchSafely(context, intent)
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        launchSafely(context, intent)
    }

    fun openAppInfoSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
        launchSafely(context, intent)
    }

    fun openOverlayPermissionSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )
        launchSafely(context, intent)
    }

    fun openNotificationListenerSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        launchSafely(context, intent)
    }

    private fun launchSafely(context: Context, intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(fallback) }
        }
    }
}
