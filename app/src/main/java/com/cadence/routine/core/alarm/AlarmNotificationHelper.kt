package com.cadence.routine.core.alarm

import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.cadence.routine.MainActivity
import com.cadence.routine.R
import com.cadence.routine.core.permissions.CadencePermissions
import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.feature.lockdown.LockdownActivity

/**
 * Shared notification builder and dismissal utilities for Gentle, Alarm, and Lockdown tiers.
 */
object AlarmNotificationHelper {

    fun notificationIdForHabit(habitId: Long): Int =
        10_000 + ((habitId and 0x7FFFL).toInt())

    fun cancelNotification(context: Context, habitId: Long) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(notificationIdForHabit(habitId))
        }
    }

    @SuppressLint("MissingPermission")
    fun showGentleNotification(
        context: Context,
        habit: HabitEntity,
    ) {
        if (!CadencePermissions.hasNotificationPermission(context)) return
        NotificationChannels.ensureCreated(context)

        val notifId = notificationIdForHabit(habit.id)
        val isInterval = habit.resolvedFrequency() == FrequencyType.INTERVAL
        val doneAction = buildDoneAction(context, habit.id, notifId, isInterval)
        val snoozeAction = buildSnoozeAction(context, habit.id, notifId, delayMinutes = 15)
        val bodyText = habit.subtitle.ifBlank { habit.scheduleSummary() }

        val notification = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_GENTLE)
            .setSmallIcon(R.drawable.ic_cadence_notification)
            .setContentTitle(habit.title)
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(buildOpenAppPendingIntent(context, habit.id))
            .setAutoCancel(true)
            .addAction(doneAction)
            .addAction(snoozeAction)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        }
    }

    fun buildAlarmServiceNotification(
        context: Context,
        habitId: Long,
        habitTitle: String,
        habitSubtitle: String,
        isInterval: Boolean,
        isLockdown: Boolean,
        isTestTrigger: Boolean,
    ): Notification {
        NotificationChannels.ensureCreated(context)
        val notifId = notificationIdForHabit(habitId)
        val channelId = if (isLockdown) {
            NotificationChannels.CHANNEL_LOCKDOWN
        } else {
            NotificationChannels.CHANNEL_ALARM
        }
        val bodyText = habitSubtitle.ifBlank {
            if (isLockdown) {
                "Hold 3s on lockdown screen to complete"
            } else {
                "Tap Done or Snooze to silence alarm"
            }
        }

        val doneAction = buildDoneAction(context, habitId, notifId, isInterval)
        val snoozeAction = buildSnoozeAction(context, habitId, notifId, delayMinutes = 15)
        val contentIntent = if (isLockdown) {
            buildLockdownPendingIntent(context, habitId, isTestTrigger)
        } else {
            buildOpenAppPendingIntent(context, habitId)
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_cadence_notification)
            .setContentTitle(habitTitle)
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(contentIntent)
            .addAction(doneAction)
            .addAction(snoozeAction)

        if (isLockdown && CadencePermissions.hasFullScreenIntentPermission(context)) {
            builder.setFullScreenIntent(
                buildLockdownPendingIntent(context, habitId, isTestTrigger),
                true,
            )
        }

        return builder.build()
    }

    /**
     * Fallback urgent notification used if starting a background foreground service
     * is blocked by OS battery/exact-alarm policies on Android 12+.
     */
    @SuppressLint("MissingPermission")
    fun showUrgentNotificationFallback(
        context: Context,
        habit: HabitEntity,
        isLockdown: Boolean,
        isTestTrigger: Boolean,
    ) {
        if (!CadencePermissions.hasNotificationPermission(context)) return
        val notification = buildAlarmServiceNotification(
            context = context,
            habitId = habit.id,
            habitTitle = habit.title,
            habitSubtitle = habit.subtitle.ifBlank { habit.scheduleSummary() },
            isInterval = habit.resolvedFrequency() == FrequencyType.INTERVAL,
            isLockdown = isLockdown,
            isTestTrigger = isTestTrigger,
        )
        runCatching {
            NotificationManagerCompat.from(context)
                .notify(notificationIdForHabit(habit.id), notification)
        }
    }

    fun buildLockdownPendingIntent(
        context: Context,
        habitId: Long,
        isTestTrigger: Boolean,
    ): PendingIntent {
        val intent = LockdownActivity.createIntent(
            context = context,
            habitId = habitId,
            isTestTrigger = isTestTrigger,
        )
        return PendingIntent.getActivity(
            context,
            200_000 + ((habitId and 0x7FFFL).toInt()),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buildOpenAppPendingIntent(context: Context, habitId: Long): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            100_000 + ((habitId and 0x7FFFL).toInt()),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buildDoneAction(
        context: Context,
        habitId: Long,
        notifId: Int,
        isInterval: Boolean,
    ): NotificationCompat.Action {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_MARK_DONE
            putExtra(HabitAlarmScheduler.EXTRA_HABIT_ID, habitId)
            putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notifId)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            notifId * 4 + 1,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Action.Builder(
            0,
            if (isInterval) "+1 Glass" else "Mark Done",
            pi,
        ).build()
    }

    private fun buildSnoozeAction(
        context: Context,
        habitId: Long,
        notifId: Int,
        delayMinutes: Int,
    ): NotificationCompat.Action {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_SNOOZE
            putExtra(HabitAlarmScheduler.EXTRA_HABIT_ID, habitId)
            putExtra(NotificationActionReceiver.EXTRA_SNOOZE_MINUTES, delayMinutes)
            putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notifId)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            notifId * 4 + 2,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Action.Builder(
            0,
            "Snooze ${delayMinutes}m",
            pi,
        ).build()
    }
}
