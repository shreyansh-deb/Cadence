package com.cadence.routine.core.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.cadence.routine.CadenceApplication
import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.HabitIconKey
import com.cadence.routine.data.local.entity.ShieldRuleType
import com.cadence.routine.feature.widget.HydrationGlanceWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Handles inline notification actions ("Mark Done", "+1 Glass", and "Snooze 15m")
 * across Gentle and Alarm/Lockdown notifications.
 */
class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val habitId = intent.getLongExtra(HabitAlarmScheduler.EXTRA_HABIT_ID, -1L)
        if (habitId <= 0L) return
        val notifId = intent.getIntExtra(
            EXTRA_NOTIFICATION_ID,
            AlarmNotificationHelper.notificationIdForHabit(habitId),
        )

        AlarmNotificationHelper.cancelNotification(context, habitId)
        runCatching { NotificationManagerCompat.from(context).cancel(notifId) }
        CadenceAlarmService.stop(context)

        val app = context.applicationContext as? CadenceApplication ?: return
        val container = app.container
        val pendingResult = goAsync()

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                when (action) {
                    ACTION_MARK_DONE -> {
                        val habit = container.cadenceRepository.getHabitById(habitId) ?: return@launch
                        if (habit.resolvedFrequency() == FrequencyType.INTERVAL) {
                            container.cadenceRepository.incrementIntervalHabit(habit, delta = 1)
                            if (habit.resolvedIconKey() == HabitIconKey.WATER) {
                                HydrationGlanceWidget.refreshAll(context)
                            }
                        } else {
                            container.cadenceRepository.markHabitCompletedForToday(habit)
                        }
                        container.habitAlarmScheduler.cancelPendingSnooze(habit.id)
                        container.habitAlarmScheduler.scheduleHabit(habit, minLeadMs = 15_000L)
                        val linkedShield = container.cadenceRepository.observeActiveShields().first()
                            .any { it.ruleType == ShieldRuleType.HABIT_GATED && it.linkedHabitId == habit.id }
                        if (linkedShield) {
                            container.userPreferencesRepository.markShieldKeeperEarned()
                        }
                    }

                    ACTION_SNOOZE -> {
                        val delayMinutes = intent.getIntExtra(EXTRA_SNOOZE_MINUTES, 15)
                        container.userPreferencesRepository.markHabitSnoozedToday(
                            habitId = habitId,
                            dateKey = LocalDate.now().toString(),
                        )
                        container.habitAlarmScheduler.scheduleSnooze(habitId, delayMinutes)
                    }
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
