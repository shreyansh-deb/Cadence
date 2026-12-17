package com.cadence.routine.core.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
import com.cadence.routine.CadenceApplication
import com.cadence.routine.feature.widget.HydrationGlanceWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Handles inline notification actions ("Mark Done", "+1 Glass", and "Snooze 15m")
 * for Gentle and Alarm notifications while strictly isolating test triggers from real data.
 */
class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val habitId = intent.getLongExtra(HabitAlarmScheduler.EXTRA_HABIT_ID, -1L)
        val isTestTrigger = TestTriggerConstants.isTest(
            habitId = habitId,
            isTestTrigger = intent.getBooleanExtra(TestTriggerConstants.EXTRA_IS_TEST_TRIGGER, false),
        )
        if (!isTestTrigger && habitId <= 0L) return

        val notifId = intent.getIntExtra(
            EXTRA_NOTIFICATION_ID,
            AlarmNotificationHelper.notificationIdForHabit(habitId, isTestTrigger),
        )

        AlarmNotificationHelper.cancelNotification(context, habitId, isTestTrigger)
        runCatching { NotificationManagerCompat.from(context).cancel(notifId) }
        val wasAlarmRunning = CadenceAlarmService.isRunningFlow.value
        CadenceAlarmService.stop(context)

        val app = context.applicationContext as? CadenceApplication ?: return
        val container = app.container
        val appContext = context.applicationContext
        val pendingResult = goAsync()

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                if (isTestTrigger) {
                    when (action) {
                        ACTION_MARK_DONE -> container.soundEngine.playHabitComplete()
                        ACTION_SNOOZE -> container.soundEngine.playSoftTap()
                    }
                    Handler(Looper.getMainLooper()).post {
                        Toast.makeText(
                            appContext,
                            TestTriggerConstants.TEST_DISMISSED_TOAST,
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                    if (wasAlarmRunning) {
                        FrozenReminderResumer.scheduleNextFrozenIfQueued(appContext, delayMs = 3_000L)
                    }
                    return@launch
                }

                when (action) {
                    ACTION_MARK_DONE -> {
                        val result = ReminderResolutionCoordinator.resolveCompletion(
                            habitId = habitId,
                            isTestTrigger = false,
                            cadenceRepository = container.cadenceRepository,
                            habitAlarmScheduler = container.habitAlarmScheduler,
                            onShieldKeeperEarned = {
                                container.userPreferencesRepository.markShieldKeeperEarned()
                            },
                            onRefreshHydrationWidget = {
                                HydrationGlanceWidget.refreshAll(appContext)
                            },
                        )
                        if (result.resolvedHabit != null) {
                            container.soundEngine.playHabitComplete()
                        }
                        FrozenReminderResumer.stopWatcherIfQueueEmpty(appContext)
                    }

                    ACTION_SNOOZE -> {
                        val delayMinutes = intent.getIntExtra(EXTRA_SNOOZE_MINUTES, 15)
                        ReminderResolutionCoordinator.resolveSnooze(
                            habitId = habitId,
                            isTestTrigger = false,
                            delayMinutes = delayMinutes,
                            cadenceRepository = container.cadenceRepository,
                            habitAlarmScheduler = container.habitAlarmScheduler,
                            onSnoozeRecorded = { snoozedId, dateKey ->
                                container.userPreferencesRepository.markHabitSnoozedToday(
                                    habitId = snoozedId,
                                    dateKey = dateKey,
                                )
                            },
                        )
                        container.soundEngine.playSoftTap()
                    }
                }
                if (wasAlarmRunning) {
                    FrozenReminderResumer.scheduleNextFrozenIfQueued(appContext, delayMs = 3_000L)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_MARK_DONE = "com.cadence.routine.action.MARK_DONE"
        const val ACTION_SNOOZE = "com.cadence.routine.action.SNOOZE"

        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
    }
}
