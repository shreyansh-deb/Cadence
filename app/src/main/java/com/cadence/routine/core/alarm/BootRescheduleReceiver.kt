package com.cadence.routine.core.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.cadence.routine.CadenceApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Re-arms all active habit schedules after reboot, clock/timezone edits,
 * or exact-alarm permission changes, and restores/resumes any queued frozen reminders.
 */
class BootRescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val app = context.applicationContext as? CadenceApplication ?: return
        val pendingResult = goAsync()

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                NotificationChannels.ensureCreated(context)
                app.container.habitAlarmScheduler.rescheduleAllActiveHabits()
                val quietState = QuietWindowEndReceiver.reconcileEndBoundarySchedule(context)
                val frozenCount = app.container.cadenceRepository.getFrozenReminderCount()
                if (frozenCount > 0 && !quietState.isActive) {
                    if (FrozenReminderResumer.isRingerNormal(context)) {
                        FrozenReminderResumer.resumeQueuedReminders(context)
                    } else {
                        runCatching {
                            ContextCompat.startForegroundService(
                                context,
                                ReminderFreezeWatcherService.startWatchIntent(context),
                            )
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
        )
    }
}
