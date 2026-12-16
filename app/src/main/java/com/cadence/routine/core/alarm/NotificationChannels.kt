package com.cadence.routine.core.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build

/**
 * Registers the three strictness notification channels idempotently on [com.cadence.routine.CadenceApplication].
 */
object NotificationChannels {

    const val CHANNEL_GENTLE = "cadence_gentle"
    const val CHANNEL_ALARM = "cadence_alarm"
    const val CHANNEL_LOCKDOWN = "cadence_lockdown"
    const val CHANNEL_SHIELD_MONITOR = "cadence_shield_monitor"
    const val CHANNEL_UPDATES = "cadence_updates"

    fun ensureCreated(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val gentleChannel = NotificationChannel(
            CHANNEL_GENTLE,
            "Gentle Reminders",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Calm habit and hydration notifications with quick actions"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 100L, 70L, 100L)
            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            if (soundUri != null) {
                setSound(
                    soundUri,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
            }
        }

        val alarmChannel = NotificationChannel(
            CHANNEL_ALARM,
            "Habit Alarms",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Persistent habit alarms that ring until marked done or snoozed"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            enableVibration(false)
            setSound(null, null)
        }

        val lockdownChannel = NotificationChannel(
            CHANNEL_LOCKDOWN,
            "Lockdown Reminders",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Full-screen focus lock alerts requiring intentional hold dismissal"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            enableVibration(false)
            setSound(null, null)
        }

        val shieldMonitorChannel = NotificationChannel(
            CHANNEL_SHIELD_MONITOR,
            "Focus Shield Monitor",
            NotificationManager.IMPORTANCE_MIN,
        ).apply {
            description = "Quiet background notification while focus shields are guarding selected apps"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            enableVibration(false)
            setShowBadge(false)
            setSound(null, null)
        }

        val updatesChannel = NotificationChannel(
            CHANNEL_UPDATES,
            "App Updates",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Alerts when a newer signed Cadence release is available"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        manager.createNotificationChannels(
            listOf(
                gentleChannel,
                alarmChannel,
                lockdownChannel,
                shieldMonitorChannel,
                updatesChannel,
            ),
        )
    }
}
