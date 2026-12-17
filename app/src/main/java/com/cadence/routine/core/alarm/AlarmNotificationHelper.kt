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
import com.cadence.routine.data.local.HabitColorTone
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.StrictnessTier
import com.cadence.routine.feature.lockdown.LockdownActivity

data class AlarmNotificationSpec(
    val notificationId: Int,
    val channelId: String,
    val title: String,
    val body: String,
    val isSilent: Boolean,
    val includeActions: Boolean,
    val openRequestCode: Int,
    val lockdownRequestCode: Int,
    val doneRequestCode: Int,
    val snoozeRequestCode: Int,
)

/**
 * Shared notification builder and dismissal utilities for Gentle, Alarm, and Lockdown tiers.
 */
object AlarmNotificationHelper {

    fun notificationIdForHabit(
        habitId: Long,
        isTestTrigger: Boolean = false,
    ): Int = if (TestTriggerConstants.isTest(habitId, isTestTrigger)) {
        TestTriggerConstants.TEST_NOTIFICATION_ID
    } else {
        10_000 + ((habitId and 0x7FFFL).toInt())
    }

    fun requestCodeForOpenApp(habitId: Long, isTestTrigger: Boolean = false): Int =
        if (TestTriggerConstants.isTest(habitId, isTestTrigger)) {
            TestTriggerConstants.TEST_REQUEST_CODE_BASE + 10
        } else {
            100_000 + ((habitId and 0x7FFFL).toInt())
        }

    fun requestCodeForLockdown(habitId: Long, isTestTrigger: Boolean = false): Int =
        if (TestTriggerConstants.isTest(habitId, isTestTrigger)) {
            TestTriggerConstants.TEST_REQUEST_CODE_BASE + 20
        } else {
            200_000 + ((habitId and 0x7FFFL).toInt())
        }

    fun requestCodeForDone(habitId: Long, notifId: Int, isTestTrigger: Boolean = false): Int =
        if (TestTriggerConstants.isTest(habitId, isTestTrigger)) {
            TestTriggerConstants.TEST_REQUEST_CODE_BASE + 30
        } else {
            notifId * 4 + 1
        }

    fun requestCodeForSnooze(habitId: Long, notifId: Int, isTestTrigger: Boolean = false): Int =
        if (TestTriggerConstants.isTest(habitId, isTestTrigger)) {
            TestTriggerConstants.TEST_REQUEST_CODE_BASE + 40
        } else {
            notifId * 4 + 2
        }

    fun buildAlarmNotificationSpec(
        habitId: Long,
        habitTitle: String,
        habitSubtitle: String,
        isLockdown: Boolean,
        isTestTrigger: Boolean,
    ): AlarmNotificationSpec {
        val isTest = TestTriggerConstants.isTest(habitId, isTestTrigger)
        val notifId = notificationIdForHabit(habitId, isTest)
        val resolvedTitle = habitTitle.ifBlank {
            if (isTest) TestTriggerConstants.TEST_TITLE else "Cadence Reminder"
        }
        val title = if (isLockdown) {
            "Lockdown active • $resolvedTitle"
        } else {
            resolvedTitle
        }
        val body = if (isLockdown) {
            "Hold on the Lockdown screen to complete or snooze"
        } else {
            habitSubtitle.ifBlank { "Tap Done or Snooze to silence alarm" }
        }
        return AlarmNotificationSpec(
            notificationId = notifId,
            channelId = if (isLockdown) {
                NotificationChannels.CHANNEL_LOCKDOWN
            } else {
                NotificationChannels.CHANNEL_ALARM
            },
            title = title,
            body = body,
            isSilent = isLockdown,
            includeActions = !isLockdown,
            openRequestCode = requestCodeForOpenApp(habitId, isTest),
            lockdownRequestCode = requestCodeForLockdown(habitId, isTest),
            doneRequestCode = requestCodeForDone(habitId, notifId, isTest),
            snoozeRequestCode = requestCodeForSnooze(habitId, notifId, isTest),
        )
    }

    fun cancelNotification(
        context: Context,
        habitId: Long,
        isTestTrigger: Boolean = false,
    ) {
        val manager = NotificationManagerCompat.from(context)
        val isTest = TestTriggerConstants.isTest(habitId, isTestTrigger)
        runCatching {
            manager.cancel(notificationIdForHabit(habitId, isTest))
            if (!isTest && habitId > 0L) {
                manager.cancel(notificationIdForHabit(habitId, isTestTrigger = false))
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun showGentleNotification(
        context: Context,
        habit: HabitEntity,
        isTestTrigger: Boolean = false,
    ) {
        if (!CadencePermissions.hasNotificationPermission(context)) return
        NotificationChannels.ensureCreated(context)

        val isTest = TestTriggerConstants.isTest(habit.id, isTestTrigger)
        val notifId = notificationIdForHabit(habit.id, isTest)
        val isInterval = if (isTest && habit.id == TestTriggerConstants.TEST_HABIT_ID) {
            TestTriggerConstants.TEST_IS_INTERVAL
        } else {
            habit.resolvedFrequency() == FrequencyType.INTERVAL
        }
        val doneAction = buildDoneAction(context, habit.id, notifId, isInterval, isTest)
        val snoozeAction = buildSnoozeAction(context, habit.id, notifId, delayMinutes = 15, isTest)
        val bodyText = habit.subtitle.ifBlank { habit.scheduleSummary() }

        val notification = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_GENTLE)
            .setSmallIcon(R.drawable.ic_cadence_notification)
            .setContentTitle(habit.title)
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(buildOpenAppPendingIntent(context, habit.id, isTest))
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
        colorTone: String = HabitColorTone.PLUM.name,
        frequencyType: String = if (isInterval) FrequencyType.INTERVAL.name else FrequencyType.DAILY.name,
    ): Notification {
        NotificationChannels.ensureCreated(context)
        val isTest = TestTriggerConstants.isTest(habitId, isTestTrigger)
        val spec = buildAlarmNotificationSpec(
            habitId = habitId,
            habitTitle = habitTitle,
            habitSubtitle = habitSubtitle,
            isLockdown = isLockdown,
            isTestTrigger = isTest,
        )

        val resolvedSubtitle = habitSubtitle.ifBlank {
            if (isTest) TestTriggerConstants.TEST_SUBTITLE else ""
        }
        val contentIntent = if (isLockdown) {
            buildLockdownPendingIntent(
                context = context,
                habitId = habitId,
                isTestTrigger = isTest,
                title = habitTitle,
                subtitle = resolvedSubtitle,
                colorTone = colorTone,
                frequencyType = frequencyType,
            )
        } else {
            buildOpenAppPendingIntent(context, habitId, isTest)
        }

        val builder = NotificationCompat.Builder(context, spec.channelId)
            .setSmallIcon(R.drawable.ic_cadence_notification)
            .setContentTitle(spec.title)
            .setContentText(spec.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(spec.body))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setOngoing(true)
            .setAutoCancel(false)
            .setSilent(spec.isSilent)
            .setOnlyAlertOnce(isLockdown)
            .setContentIntent(contentIntent)

        // Never expose bypass actions on Lockdown notifications; only ALARM shows Done/Snooze actions
        if (spec.includeActions) {
            val doneAction = buildDoneAction(context, habitId, spec.notificationId, isInterval, isTest)
            val snoozeAction = buildSnoozeAction(context, habitId, spec.notificationId, delayMinutes = 15, isTest)
            builder.addAction(doneAction)
            builder.addAction(snoozeAction)
        }

        if (isLockdown && CadencePermissions.hasFullScreenIntentPermission(context)) {
            builder.setFullScreenIntent(
                buildLockdownPendingIntent(
                    context = context,
                    habitId = habitId,
                    isTestTrigger = isTest,
                    title = habitTitle,
                    subtitle = resolvedSubtitle,
                    colorTone = colorTone,
                    frequencyType = frequencyType,
                ),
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
        val isTest = TestTriggerConstants.isTest(habit.id, isTestTrigger)
        val isInterval = if (isTest && habit.id == TestTriggerConstants.TEST_HABIT_ID) {
            TestTriggerConstants.TEST_IS_INTERVAL
        } else {
            habit.resolvedFrequency() == FrequencyType.INTERVAL
        }
        val notification = buildAlarmServiceNotification(
            context = context,
            habitId = habit.id,
            habitTitle = habit.title,
            habitSubtitle = habit.subtitle.ifBlank { habit.scheduleSummary() },
            isInterval = isInterval,
            isLockdown = isLockdown,
            isTestTrigger = isTest,
            colorTone = habit.colorTone,
            frequencyType = habit.frequencyType,
        )
        runCatching {
            NotificationManagerCompat.from(context)
                .notify(notificationIdForHabit(habit.id, isTest), notification)
        }
    }

    fun buildLockdownPendingIntent(
        context: Context,
        habitId: Long,
        isTestTrigger: Boolean,
        title: String = "",
        subtitle: String = "",
        colorTone: String = HabitColorTone.PLUM.name,
        frequencyType: String = FrequencyType.DAILY.name,
    ): PendingIntent {
        val isTest = TestTriggerConstants.isTest(habitId, isTestTrigger)
        val intent = LockdownActivity.createIntent(
            context = context,
            habitId = habitId,
            isTestTrigger = isTest,
            title = title,
            subtitle = subtitle,
            colorTone = colorTone,
            strictness = StrictnessTier.LOCKDOWN.name,
            frequencyType = frequencyType,
        )
        return PendingIntent.getActivity(
            context,
            requestCodeForLockdown(habitId, isTest),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buildOpenAppPendingIntent(
        context: Context,
        habitId: Long,
        isTestTrigger: Boolean,
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCodeForOpenApp(habitId, isTestTrigger),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buildDoneAction(
        context: Context,
        habitId: Long,
        notifId: Int,
        isInterval: Boolean,
        isTestTrigger: Boolean,
    ): NotificationCompat.Action {
        val isTest = TestTriggerConstants.isTest(habitId, isTestTrigger)
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_MARK_DONE
            putExtra(HabitAlarmScheduler.EXTRA_HABIT_ID, habitId)
            putExtra(TestTriggerConstants.EXTRA_IS_TEST_TRIGGER, isTest)
            putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notifId)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCodeForDone(habitId, notifId, isTest),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Action.Builder(
            0,
            if (!isTest && isInterval) "+1 Glass" else "Mark Done",
            pi,
        ).build()
    }

    private fun buildSnoozeAction(
        context: Context,
        habitId: Long,
        notifId: Int,
        delayMinutes: Int,
        isTestTrigger: Boolean,
    ): NotificationCompat.Action {
        val isTest = TestTriggerConstants.isTest(habitId, isTestTrigger)
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_SNOOZE
            putExtra(HabitAlarmScheduler.EXTRA_HABIT_ID, habitId)
            putExtra(TestTriggerConstants.EXTRA_IS_TEST_TRIGGER, isTest)
            putExtra(NotificationActionReceiver.EXTRA_SNOOZE_MINUTES, delayMinutes)
            putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notifId)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCodeForSnooze(habitId, notifId, isTest),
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
