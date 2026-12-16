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
import androidx.compose.runtime.Immutable
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.cadence.routine.CadenceApplication
import com.cadence.routine.MainActivity
import com.cadence.routine.R
import com.cadence.routine.core.permissions.CadencePermissions
import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.StrictnessTier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

@Immutable
data class FrozenReminderEntry(
    val habitId: Long,
    val title: String,
    val subtitle: String,
    val strictness: StrictnessTier,
    val queuedAtEpochMs: Long,
)

/**
 * Shared persistent queue of reminders paused while the device ringer is silenced/vibrate.
 */
object FrozenReminderQueue {

    private const val PREFS_NAME = "cadence_frozen_reminders"
    private const val KEY_QUEUE_JSON = "queue_json"

    private val lock = Any()
    private val _entries = MutableStateFlow<List<FrozenReminderEntry>>(emptyList())

    fun observe(context: Context): StateFlow<List<FrozenReminderEntry>> {
        synchronized(lock) {
            if (_entries.value.isEmpty()) {
                _entries.value = readFromPrefs(context.applicationContext)
            }
        }
        return _entries.asStateFlow()
    }

    fun getAll(context: Context): List<FrozenReminderEntry> = synchronized(lock) {
        val loaded = readFromPrefs(context.applicationContext)
        _entries.value = loaded
        loaded
    }

    fun enqueue(context: Context, entry: FrozenReminderEntry): Int = synchronized(lock) {
        val appContext = context.applicationContext
        val current = readFromPrefs(appContext).toMutableList()
        current += entry
        writeToPrefs(appContext, current)
        _entries.value = current
        current.size
    }

    fun drainAll(context: Context): List<FrozenReminderEntry> = synchronized(lock) {
        val appContext = context.applicationContext
        val current = readFromPrefs(appContext)
        writeToPrefs(appContext, emptyList())
        _entries.value = emptyList()
        current
    }

    fun clear(context: Context) {
        synchronized(lock) {
            writeToPrefs(context.applicationContext, emptyList())
            _entries.value = emptyList()
        }
    }

    fun isDeviceSilenced(context: Context): Boolean {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return false
        return audioManager.ringerMode != AudioManager.RINGER_MODE_NORMAL
    }

    private fun readFromPrefs(context: Context): List<FrozenReminderEntry> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_QUEUE_JSON, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val habitId = obj.optLong("habitId", 0L)
                    val title = obj.optString("title", "").ifBlank { "Routine Check-In" }
                    val subtitle = obj.optString("subtitle", "")
                    val strictness = runCatching {
                        StrictnessTier.valueOf(obj.optString("strictness", StrictnessTier.GENTLE.name))
                    }.getOrDefault(StrictnessTier.GENTLE)
                    val queuedAt = obj.optLong("queuedAt", 0L)
                    add(
                        FrozenReminderEntry(
                            habitId = habitId,
                            title = title,
                            subtitle = subtitle,
                            strictness = strictness,
                            queuedAtEpochMs = queuedAt,
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeToPrefs(context: Context, entries: List<FrozenReminderEntry>) {
        val array = JSONArray()
        for (entry in entries) {
            val obj = JSONObject().apply {
                put("habitId", entry.habitId)
                put("title", entry.title)
                put("subtitle", entry.subtitle)
                put("strictness", entry.strictness.name)
                put("queuedAt", entry.queuedAtEpochMs)
            }
            array.put(obj)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_QUEUE_JSON, array.toString())
            .apply()
    }
}

/**
 * Watches Android ringer mode changes via [AudioManager.RINGER_MODE_CHANGED_ACTION] + fallback poller
 * and automatically resumes queued reminders the moment [AudioManager.RINGER_MODE_NORMAL] returns.
 */
class ReminderFreezeWatcherService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var watcherJob: Job? = null
    private var receiverRegistered = false
    private var sawSilencedState = false

    private val ringerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            if (intent?.action == AudioManager.RINGER_MODE_CHANGED_ACTION) {
                evaluateRingerTransition()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val queued = FrozenReminderQueue.getAll(this)
        if (intent?.action == ACTION_FORCE_RESUME) {
            promoteToForeground(queued.size, isSilenced = false)
            resumeQueuedReminders(queued)
            return START_NOT_STICKY
        }

        if (queued.isEmpty()) {
            stopWatcherCleanly()
            return START_NOT_STICKY
        }

        val silencedNow = FrozenReminderQueue.isDeviceSilenced(this)
        if (silencedNow) {
            sawSilencedState = true
        }
        promoteToForeground(queued.size, isSilenced = silencedNow)
        registerRingerWatcher()
        startFallbackPoller()
        return START_STICKY
    }

    private fun promoteToForeground(queuedCount: Int, isSilenced: Boolean) {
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
        val bodyText = when {
            isSilenced -> "Ringer silenced — queued reminders auto-resume when Ringing returns."
            sawSilencedState -> "Ringer restored — resuming now..."
            else -> "Watching ringer state (toggle Silent/Vibrate then back to Ringing, or tap Resume)."
        }
        val title = if (queuedCount <= 1) {
            "1 Reminder Frozen"
        } else {
            "$queuedCount Reminders Frozen"
        }

        val notification = NotificationCompat.Builder(this, NotificationChannels.CHANNEL_GENTLE)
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

    private fun registerRingerWatcher() {
        if (receiverRegistered) return
        val filter = IntentFilter(AudioManager.RINGER_MODE_CHANGED_ACTION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(ringerReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(ringerReceiver, filter)
        }
        receiverRegistered = true
    }

    private fun startFallbackPoller() {
        if (watcherJob?.isActive == true) return
        watcherJob = serviceScope.launch {
            while (isActive) {
                delay(750L)
                evaluateRingerTransition()
            }
        }
    }

    private fun evaluateRingerTransition() {
        val queued = FrozenReminderQueue.getAll(this)
        if (queued.isEmpty()) {
            stopWatcherCleanly()
            return
        }
        val isSilenced = FrozenReminderQueue.isDeviceSilenced(this)
        if (isSilenced) {
            if (!sawSilencedState) {
                sawSilencedState = true
                updateForegroundNotification(queued.size, isSilenced = true)
            }
        } else if (sawSilencedState) {
            resumeQueuedReminders(queued)
        }
    }

    @SuppressLint("MissingPermission")
    private fun updateForegroundNotification(queuedCount: Int, isSilenced: Boolean) {
        if (!CadencePermissions.hasNotificationPermission(this)) return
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
        val bodyText = if (isSilenced) {
            "Ringer silenced — queued reminders auto-resume when Ringing returns."
        } else {
            "Watching ringer state (toggle Silent/Vibrate then back to Ringing, or tap Resume)."
        }
        val notification = NotificationCompat.Builder(this, NotificationChannels.CHANNEL_GENTLE)
            .setSmallIcon(R.drawable.ic_cadence_notification)
            .setContentTitle(if (queuedCount <= 1) "1 Reminder Frozen" else "$queuedCount Reminders Frozen")
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentPending)
            .addAction(R.drawable.ic_cadence_notification, "Resume Now", resumePending)
            .build()
        runCatching { NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification) }
    }

    private fun resumeQueuedReminders(preloaded: List<FrozenReminderEntry>? = null) {
        serviceScope.launch {
            val drained = FrozenReminderQueue.drainAll(this@ReminderFreezeWatcherService)
                .ifEmpty { preloaded.orEmpty() }
            val app = applicationContext as? CadenceApplication
            val repo = app?.container?.cadenceRepository
            val soundEngine = app?.container?.soundEngine

            for (entry in drained) {
                val habit = (if (entry.habitId > 0L) repo?.getHabitById(entry.habitId) else null)
                    ?: HabitEntity(
                        id = if (entry.habitId > 0L) entry.habitId else 9_999L,
                        title = entry.title,
                        subtitle = entry.subtitle.ifBlank { "Resumed automatically after ringer restored" },
                        frequencyType = FrequencyType.DAILY.name,
                        strictness = entry.strictness.name,
                    )

                when (entry.strictness) {
                    StrictnessTier.GENTLE -> {
                        AlarmNotificationHelper.showGentleNotification(
                            this@ReminderFreezeWatcherService,
                            habit,
                        )
                        soundEngine?.playHabitComplete()
                    }

                    StrictnessTier.ALARM, StrictnessTier.LOCKDOWN -> {
                        val isLockdown = entry.strictness == StrictnessTier.LOCKDOWN
                        val started = runCatching {
                            ContextCompat.startForegroundService(
                                this@ReminderFreezeWatcherService,
                                CadenceAlarmService.startIntent(
                                    context = this@ReminderFreezeWatcherService,
                                    habit = habit,
                                    isLockdown = isLockdown,
                                    isTestTrigger = true,
                                ),
                            )
                        }.isSuccess
                        if (!started) {
                            AlarmNotificationHelper.showGentleNotification(
                                this@ReminderFreezeWatcherService,
                                habit,
                            )
                            soundEngine?.playHabitComplete()
                        }
                    }
                }
            }
            stopWatcherCleanly()
        }
    }

    private fun stopWatcherCleanly() {
        watcherJob?.cancel()
        if (receiverRegistered) {
            runCatching { unregisterReceiver(ringerReceiver) }
            receiverRegistered = false
        }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        watcherJob?.cancel()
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

        /**
         * Enqueues a reminder entry into [FrozenReminderQueue] and ensures the watcher FGS is running.
         * Returns the new queued count.
         */
        fun enqueueAndWatch(
            context: Context,
            habit: HabitEntity?,
            overrideTitle: String = "Hydration Check-In",
            overrideSubtitle: String = "Resumed automatically when device ringer is restored",
            strictness: StrictnessTier = StrictnessTier.GENTLE,
        ): Int {
            val entry = FrozenReminderEntry(
                habitId = habit?.id ?: 0L,
                title = habit?.title ?: overrideTitle,
                subtitle = habit?.subtitle?.takeIf { it.isNotBlank() } ?: overrideSubtitle,
                strictness = strictness,
                queuedAtEpochMs = System.currentTimeMillis(),
            )
            val count = FrozenReminderQueue.enqueue(context, entry)
            runCatching {
                ContextCompat.startForegroundService(context, startWatchIntent(context))
            }
            return count
        }

        /**
         * Forces immediate dispatch and cleanup of all queued reminders, returning how many were queued.
         */
        fun forceResumeNow(context: Context): Int {
            val pending = FrozenReminderQueue.getAll(context)
            if (pending.isNotEmpty()) {
                val started = runCatching {
                    ContextCompat.startForegroundService(context, forceResumeIntent(context))
                }.isSuccess
                if (started) return pending.size

                // Fallback direct dispatch if background FGS start was restricted
                val drained = FrozenReminderQueue.drainAll(context)
                val app = context.applicationContext as? CadenceApplication
                val soundEngine = app?.container?.soundEngine
                for (entry in drained) {
                    val habit = HabitEntity(
                        id = if (entry.habitId > 0L) entry.habitId else 9_999L,
                        title = entry.title,
                        subtitle = entry.subtitle.ifBlank { "Resumed manually from Developer Lab" },
                        frequencyType = FrequencyType.DAILY.name,
                        strictness = entry.strictness.name,
                    )
                    AlarmNotificationHelper.showGentleNotification(context, habit)
                    soundEngine?.playHabitComplete()
                }
                return drained.size
            }
            return 0
        }

        fun stopWatcher(context: Context) {
            FrozenReminderQueue.clear(context)
            runCatching {
                context.stopService(Intent(context, ReminderFreezeWatcherService::class.java))
            }
        }
    }
}
