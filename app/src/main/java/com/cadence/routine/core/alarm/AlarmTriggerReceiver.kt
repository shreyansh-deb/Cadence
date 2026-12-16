package com.cadence.routine.core.alarm

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.cadence.routine.CadenceApplication
import com.cadence.routine.core.permissions.CadencePermissions
import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.StrictnessTier
import com.cadence.routine.feature.lockdown.LockdownActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Receives scheduled habit, snooze, and 5s test triggers, reschedules the next regular
 * occurrence, and dispatches Gentle notifications, persistent Alarms, or Lockdown takeovers.
 */
class AlarmTriggerReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null) return
        val habitId = intent.getLongExtra(HabitAlarmScheduler.EXTRA_HABIT_ID, -1L)
        if (habitId <= 0L) return
        val isTestTrigger = intent.getBooleanExtra(HabitAlarmScheduler.EXTRA_IS_TEST_TRIGGER, false)
        val isSnooze = intent.getBooleanExtra(HabitAlarmScheduler.EXTRA_IS_SNOOZE, false)
        val overrideStrictnessName = intent.getStringExtra(HabitAlarmScheduler.EXTRA_OVERRIDE_STRICTNESS)
        val overrideStrictness = overrideStrictnessName?.let { raw ->
            runCatching { StrictnessTier.valueOf(raw) }.getOrNull()
        }

        val app = context.applicationContext as? CadenceApplication ?: return
        val container = app.container
        val pendingResult = goAsync()

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val habit = container.cadenceRepository.getHabitById(habitId) ?: return@launch

                if (!isTestTrigger) {
                    if (!habit.isActive) {
                        container.habitAlarmScheduler.cancelHabit(habit.id)
                        return@launch
                    }

                    // Always arm the next scheduled slot right away so the cadence never drops.
                    container.habitAlarmScheduler.scheduleHabit(habit, minLeadMs = 15_000L)

                    val today = LocalDate.now()
                    val todayLog = container.cadenceRepository.getTodayLog(habit.id, today)
                    val target = habit.targetCount.coerceAtLeast(1)
                    val alreadyDoneToday = if (habit.resolvedFrequency() == FrequencyType.INTERVAL) {
                        todayLog != null && (todayLog.isCompleted || todayLog.completedCount >= target)
                    } else {
                        todayLog?.isCompleted == true
                    }
                    if (alreadyDoneToday) return@launch
                    if (!isSnooze && !habit.isScheduledForDate(today)) return@launch
                }

                val effectiveStrictness = overrideStrictness ?: habit.resolvedStrictness()
                when (effectiveStrictness) {
                    StrictnessTier.GENTLE -> {
                        AlarmNotificationHelper.showGentleNotification(context, habit)
                    }

                    StrictnessTier.ALARM -> {
                        val alarmStarted = runCatching {
                            ContextCompat.startForegroundService(
                                context,
                                CadenceAlarmService.startIntent(
                                    context = context,
                                    habit = habit,
                                    isLockdown = false,
                                    isTestTrigger = isTestTrigger,
                                ),
                            )
                        }.isSuccess
                        if (!alarmStarted) {
                            AlarmNotificationHelper.showUrgentNotificationFallback(
                                context = context,
                                habit = habit,
                                isLockdown = false,
                                isTestTrigger = isTestTrigger,
                            )
                        }
                    }

                    StrictnessTier.LOCKDOWN -> {
                        val lockdownServiceStarted = runCatching {
                            ContextCompat.startForegroundService(
                                context,
                                CadenceAlarmService.startIntent(
                                    context = context,
                                    habit = habit,
                                    isLockdown = true,
                                    isTestTrigger = isTestTrigger,
                                ),
                            )
                        }.isSuccess
                        if (!lockdownServiceStarted) {
                            AlarmNotificationHelper.showUrgentNotificationFallback(
                                context = context,
                                habit = habit,
                                isLockdown = true,
                                isTestTrigger = isTestTrigger,
                            )
                        }

                        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                        val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                        val unlockedAndAwake = (powerManager?.isInteractive == true) &&
                            (keyguardManager?.isKeyguardLocked == false)

                        // If service failed or overlay is missing while unlocked, bring up LockdownActivity fallback
                        if (unlockedAndAwake && (!lockdownServiceStarted || !CadencePermissions.hasOverlayPermission(context))) {
                            runCatching {
                                context.startActivity(
                                    LockdownActivity.createIntent(
                                        context = context,
                                        habitId = habit.id,
                                        isTestTrigger = isTestTrigger,
                                    ),
                                )
                            }
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
