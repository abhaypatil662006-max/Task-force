package com.example.livealert

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import com.example.R

object LiveNotificationChannels {
    const val CHANNEL_LIVE_CAPSULE = "livepin_live_capsule_v1"
    const val CHANNEL_INDIVIDUAL_PINS = "livepin_individual_pins_v1"
    const val CHANNEL_ALARM_PULSE = "livepin_alarm_pulse_v1"

    fun ensureChannelsCreated(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        // Primary Android 16/17 Live Update & OnePlus Live Alerts channel.
        // IMPORTANCE_DEFAULT (not MIN) is required for Live Updates promotion while keeping progress updates silent.
        val liveCapsuleChannel = NotificationChannel(
            CHANNEL_LIVE_CAPSULE,
            context.getString(R.string.channel_live_capsule_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.channel_live_capsule_desc)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(true)
            setSound(null, null)
            enableVibration(false)
            enableLights(true)
            lightColor = 0xFFEB0028.toInt()
        }

        // Individual continuous pinned notifications channel
        val individualPinsChannel = NotificationChannel(
            CHANNEL_INDIVIDUAL_PINS,
            context.getString(R.string.channel_pinned_tasks_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.channel_pinned_tasks_desc)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(true)
            setSound(null, null)
            enableVibration(false)
        }

        // Time-sensitive trigger channel when a scheduled reminder fires into Live Action
        val alarmPulseChannel = NotificationChannel(
            CHANNEL_ALARM_PULSE,
            context.getString(R.string.channel_alarm_trigger_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_alarm_trigger_desc)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 180L, 90L, 220L)
            enableLights(true)
            lightColor = 0xFFEB0028.toInt()
            val ringtoneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            setSound(
                ringtoneUri,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
        }

        manager.createNotificationChannels(
            listOf(liveCapsuleChannel, individualPinsChannel, alarmPulseChannel)
        )
    }
}
