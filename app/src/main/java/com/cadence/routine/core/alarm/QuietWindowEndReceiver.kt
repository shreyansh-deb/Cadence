package com.cadence.routine.core.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.cadence.routine.CadenceApplication
import com.cadence.routine.core.permissions.CadencePermissions
import com.cadence.routine.data.local.entity.QuietAfterWindowPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Boundary wake-up receiver triggered when a `HOLD_AND_RESUME` Quiet Window or a timed
 * Manual Pause expires. Auto-resumes held reminders if no other Quiet Window remains active,
 * or reschedules cleanly to the next end boundary.
 */
class QuietWindowEndReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_QUIET_WINDOW_ENDED) return
        val appContext = context.applicationContext
        val app = appContext as? CadenceApplication ?: return
        val pendingResult = goAsync()

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val nowMs = System.currentTimeMillis()
                app.container.userPreferencesRepository.clearExpiredManualPauseIfNeeded(nowMs)
                val nextState = QuietWindowEvaluator.evaluateCurrent(appContext, nowEpochMs = nowMs)

                if (nextState.isActive) {
                    if (nextState.endsAtEpochMs > nowMs) {
                        scheduleEndBoundary(appContext, nextState.endsAtEpochMs)
                    } else {
                        cancelEndBoundary(appContext)
                    }
                    return@launch
                }

                // Clean up any expired 1-minute Developer Lab test windows
                app.container.cadenceRepository.deleteTestQuietWindows()
                cancelEndBoundary(appContext)

                if (app.container.cadenceRepository.getFrozenReminderCount() > 0) {
                    FrozenReminderResumer.resumeQueuedReminders(appContext)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_QUIET_WINDOW_ENDED = "com.cadence.routine.action.QUIET_WINDOW_ENDED"
        private const val REQUEST_CODE_BOUNDARY = 998_500

        fun scheduleEndBoundary(
            context: Context,
            triggerAtMillis: Long,
        ) {
            if (triggerAtMillis <= 0L) return
            val appContext = context.applicationContext
            val manager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = buildPendingIntent(appContext)
            val safeTriggerAt = maxOf(triggerAtMillis, System.currentTimeMillis() + 500L)
            runCatching {
                if (CadencePermissions.hasExactAlarmPermission(appContext)) {
                    manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTriggerAt, pi)
                } else {
                    manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTriggerAt, pi)
                }
            }
        }

        fun cancelEndBoundary(context: Context) {
            val appContext = context.applicationContext
            val manager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = buildPendingIntent(appContext)
            runCatching {
                manager.cancel(pi)
                pi.cancel()
            }
        }

        suspend fun reconcileEndBoundarySchedule(context: Context): ActiveQuietState {
            val appContext = context.applicationContext
            val app = appContext as? CadenceApplication ?: return ActiveQuietState()
            val nowMs = System.currentTimeMillis()
            val state = QuietWindowEvaluator.evaluateCurrent(appContext, nowEpochMs = nowMs)
            val frozenCount = app.container.cadenceRepository.getFrozenReminderCount()

            val needsBoundaryWakeup = state.isActive && state.endsAtEpochMs > nowMs && (
                (state.isManual && state.endsAtEpochMs > 0L) ||
                    state.effectivePolicy == QuietAfterWindowPolicy.HOLD_AND_RESUME ||
                    frozenCount > 0
                )

            if (needsBoundaryWakeup) {
                scheduleEndBoundary(appContext, state.endsAtEpochMs)
            } else {
                cancelEndBoundary(appContext)
            }
            return state
        }

        private fun buildPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, QuietWindowEndReceiver::class.java).apply {
                action = ACTION_QUIET_WINDOW_ENDED
            }
            return PendingIntent.getBroadcast(
                context,
                REQUEST_CODE_BOUNDARY,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
