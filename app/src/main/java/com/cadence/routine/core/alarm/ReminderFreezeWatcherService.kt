package com.cadence.routine.core.alarm

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.cadence.routine.CadenceApplication
import com.cadence.routine.MainActivity
import com.cadence.routine.R
import com.cadence.routine.core.permissions.CadencePermissions
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.StrictnessTier
import com.cadence.routine.data.local.entity.FrozenReminderEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Sticky foreground watcher for Silent/Vibrate frozen reminders:
 * - Calls [ServiceCompat.startForeground] unconditionally on line 1 of [onStartCommand] before any async work.
 * - Listens to [AudioManager.RINGER_MODE_CHANGED_ACTION] + fallback checks and invokes
 *   [FrozenReminderResumer.resumeQueuedReminders] the instant Ringing mode returns.
 * - Stops itself cleanly once Room's `frozen_reminders` table is empty.
 */
class ReminderFreezeWatcherService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var watcherPollJob: Job? = null
    private var receiverRegistered = false

    private val ringerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            if (intent?.action == AudioManager.RINGER_MODE_CHANGED_ACTION) {
                evaluateStateAsync()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Unconditional line-1 startForeground prevents ForegroundServiceDidNotStartInTimeException
        val initialSilenced = FrozenReminderResumer.isDeviceSilenced(this)
        promoteToForegroundImmediate(queuedCount = 1, isSilenced = initialSilenced)

        registerRingerReceiverSafely()
        startFallbackPollerSafely()

        val action = intent?.action
        serviceScope.launch {
            val app = applicationContext as? CadenceApplication
            val frozenDao = app?.container?.database?.frozenReminderDao()

            if (action == ACTION_FORCE_RESUME) {
                FrozenReminderResumer.forceResumeAllNow(applicationContext)
                stopWatcherCleanly()
                return@launch
            }

            if (FrozenReminderResumer.isRingerNormal(applicationContext)) {
                FrozenReminderResumer.resumeQueuedReminders(applicationContext)
                val remaining = frozenDao?.countOnce() ?: 0
                if (remaining == 0) {
                    stopWatcherCleanly()
                } else {
                    updateForegroundNotification(remaining, isSilenced = false)
                }
                return@launch
            }

            val count = frozenDao?.countOnce() ?: 0
            if (count == 0) {
                stopWatcherCleanly()
            } else {
                updateForegroundNotification(count, isSilenced = true)
            }
        }

        return START_STICKY
    }

    private fun promoteToForegroundImmediate(queuedCount: Int, isSilenced: Boolean) {
        val notification = buildWatcherNotification(queuedCount, isSilenced)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildWatcherNotification(queuedCount: Int, isSilenced: Boolean): android.app.Notification {
        NotificationChannels.ensureCreated(this)
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentPending = PendingIntent.getActivity(
            this,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val resumePending = PendingIntent.getService(
            this,
            NOTIFICATION_ID + 1,
            forceResumeIntent(this),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val title = if (queuedCount <= 1) "1 Reminder Frozen" else "$queuedCount Reminders Frozen"
        val bodyText = if (isSilenced) {
            "Ringer silenced — queued reminders auto-resume when Ringing returns."
        } else {
            "Checking queued reminders for resume..."
        }
        return NotificationCompat.Builder(this, NotificationChannels.CHANNEL_GENTLE)
            .setSmallIcon(R.drawable.ic_cadence_notification)
            .setContentTitle(title)
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentPending)
            .addAction(
                R.drawable.ic_cadence_notification,
                "Resume Now",
                resumePending,
            )
            .build()
    }

    @SuppressLint("MissingPermission")
    private fun updateForegroundNotification(queuedCount: Int, isSilenced: Boolean) {
        if (!CadencePermissions.hasNotificationPermission(this)) return
        runCatching {
            NotificationManagerCompat.from(this)
                .notify(NOTIFICATION_ID, buildWatcherNotification(queuedCount, isSilenced))
        }
    }

    private fun registerRingerReceiverSafely() {
        if (receiverRegistered) return
        val filter = IntentFilter(AudioManager.RINGER_MODE_CHANGED_ACTION)
        runCatching {
            ContextCompat.registerReceiver(
                this,
                ringerReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            receiverRegistered = true
        }
    }

    private fun startFallbackPollerSafely() {
        if (watcherPollJob?.isActive == true) return
        watcherPollJob = serviceScope.launch {
            while (isActive) {
                delay(1_000L)
                if (FrozenReminderResumer.isRingerNormal(applicationContext)) {
                    evaluateStateAsync()
                }
            }
        }
    }

    private fun evaluateStateAsync() {
        serviceScope.launch {
            val app = applicationContext as? CadenceApplication ?: return@launch
            val frozenDao = app.container.database.frozenReminderDao()
            if (FrozenReminderResumer.isRingerNormal(applicationContext)) {
                FrozenReminderResumer.resumeQueuedReminders(applicationContext)
                if (frozenDao.countOnce() == 0) {
                    stopWatcherCleanly()
                }
            } else {
                val count = frozenDao.countOnce()
                if (count == 0) {
                    stopWatcherCleanly()
                } else {
                    updateForegroundNotification(count, isSilenced = true)
                }
            }
        }
    }

    private fun stopWatcherCleanly() {
        watcherPollJob?.cancel()
        watcherPollJob = null
        if (receiverRegistered) {
            runCatching { unregisterReceiver(ringerReceiver) }
            receiverRegistered = false
        }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        watcherPollJob?.cancel()
        watcherPollJob = null
        if (receiverRegistered) {
            runCatching { unregisterReceiver(ringerReceiver) }
            receiverRegistered = false
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 41_001
        const val ACTION_START_WATCH = "com.cadence.routine.action.START_FREEZE_WATCH"
        const val ACTION_FORCE_RESUME = "com.cadence.routine.action.FORCE_RESUME_FROZEN"

        fun startWatchIntent(context: Context): Intent =
            Intent(context, ReminderFreezeWatcherService::class.java).apply {
                action = ACTION_START_WATCH
            }

        fun forceResumeIntent(context: Context): Intent =
            Intent(context, ReminderFreezeWatcherService::class.java).apply {
                action = ACTION_FORCE_RESUME
            }

        suspend fun enqueueAndWatch(
            context: Context,
            habit: HabitEntity,
            strictness: StrictnessTier = habit.resolvedStrictness(),
            isTestTrigger: Boolean = false,
        ): Int {
            val appContext = context.applicationContext
            val app = appContext as? CadenceApplication ?: return 0
            val isTest = TestTriggerConstants.isTest(habit.id, isTestTrigger)
            val keyId = if (!isTest) {
                habit.id
            } else {
                TestTriggerConstants.frozenKeyForStrictness(strictness)
            }
            val entry = FrozenReminderEntity(
                habitId = keyId,
                title = habit.title.ifBlank {
                    if (isTest) TestTriggerConstants.TEST_TITLE else "Routine Check-In"
                },
                subtitle = habit.subtitle.ifBlank {
                    if (isTest) TestTriggerConstants.TEST_SUBTITLE else habit.scheduleSummary()
                },
                colorTone = habit.colorTone,
                strictness = strictness.name,
                frequencyType = habit.frequencyType,
                queuedAtEpochMs = System.currentTimeMillis(),
                dateKey = LocalDate.now().toString(),
                isTestTrigger = isTest,
            )
            app.container.cadenceRepository.enqueueFrozenReminder(entry)
            runCatching {
                ContextCompat.startForegroundService(appContext, startWatchIntent(appContext))
            }
            return app.container.cadenceRepository.getFrozenReminderCount()
        }

        suspend fun forceResumeNow(context: Context): Int =
            FrozenReminderResumer.forceResumeAllNow(context.applicationContext)

        fun stopWatcherServiceOnly(context: Context) {
            runCatching {
                context.applicationContext.stopService(
                    Intent(context.applicationContext, ReminderFreezeWatcherService::class.java),
                )
            }
        }

        suspend fun stopWatcherAndClear(context: Context) {
            val appContext = context.applicationContext
            val app = appContext as? CadenceApplication
            app?.container?.cadenceRepository?.clearAllFrozenReminders()
            stopWatcherServiceOnly(appContext)
        }
    }
}
