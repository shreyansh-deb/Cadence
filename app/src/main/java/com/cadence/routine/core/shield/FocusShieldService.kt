package com.cadence.routine.core.shield

import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.cadence.routine.CadenceApplication
import com.cadence.routine.MainActivity
import com.cadence.routine.R
import com.cadence.routine.core.alarm.NotificationChannels
import com.cadence.routine.core.permissions.CadencePermissions
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.HabitLogEntity
import com.cadence.routine.data.local.entity.ShieldRuleEntity
import com.cadence.routine.data.local.entity.ShieldRuleType
import com.cadence.routine.feature.shields.ShieldBlockActivity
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
 * Low-overhead Android 14/15 `specialUse` foreground service enforcing active [ShieldRuleEntity] rules.
 * Runs a 1,000ms usage loop strictly while `powerManager.isInteractive == true`, suspends on screen OFF,
 * debounces launches cleanly, and stops itself immediately when zero rules remain active.
 */
class FocusShieldService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var collectorsStarted = false
    private var monitorJob: Job? = null
    private var logCollectorJob: Job? = null
    private var receiverRegistered = false

    @Volatile
    private var activeRules: List<ShieldRuleEntity> = emptyList()

    @Volatile
    private var habitsById: Map<Long, HabitEntity> = emptyMap()

    @Volatile
    private var logsByHabitId: Map<Long, HabitLogEntity> = emptyMap()

    @Volatile
    private var currentLogsDate: LocalDate = LocalDate.now()

    @Volatile
    private var lastKnownForegroundPkg: String? = null

    private var lastLaunchedAtMs: Long = 0L
    private var lastLaunchedPkg: String? = null
    private var lastLaunchedRuleId: Long = -1L
    private var lastOverlayWarnAtMs: Long = 0L
    private var lastNotifiedRuleCount: Int = -1

    private val powerManager: PowerManager? by lazy {
        getSystemService(Context.POWER_SERVICE) as? PowerManager
    }

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    suspendMonitorLoop()
                    lastKnownForegroundPkg = null
                }

                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    if (powerManager?.isInteractive == true) {
                        ensureMonitorLoopRunning()
                    }
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        registerScreenReceiverSafely()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val countHint = intent?.getIntExtra(EXTRA_ACTIVE_RULE_COUNT, 1)?.coerceAtLeast(1) ?: 1
        lastNotifiedRuleCount = countHint
        NotificationChannels.ensureCreated(this)

        ServiceCompat.startForeground(
            this,
            NOTIF_ID,
            buildMonitorNotification(countHint),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
        )

        if (intent?.action == ACTION_STOP_MONITOR) {
            stopMonitorAndSelf()
            return START_NOT_STICKY
        }

        startCollectorsIfNeeded()
        if (powerManager?.isInteractive == true) {
            ensureMonitorLoopRunning()
        }

        return START_STICKY
    }

    override fun onDestroy() {
        suspendMonitorLoop()
        logCollectorJob?.cancel()
        logCollectorJob = null
        unregisterScreenReceiverSafely()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startCollectorsIfNeeded() {
        if (collectorsStarted) return
        collectorsStarted = true

        val app = applicationContext as? CadenceApplication ?: return
        val container = app.container
        val repo = container.cadenceRepository
        val dao = container.database.cadenceDao()

        serviceScope.launch {
            repo.observeActiveShields().collect { rules ->
                activeRules = rules
                if (rules.isEmpty() || !AppUsageTracker.hasUsageStatsPermission(this@FocusShieldService)) {
                    stopMonitorAndSelf()
                } else if (rules.size != lastNotifiedRuleCount) {
                    lastNotifiedRuleCount = rules.size
                    updateMonitorNotification(rules.size)
                }
            }
        }

        serviceScope.launch {
            dao.observeAllHabits().collect { list ->
                habitsById = list.associateBy { it.id }
            }
        }

        restartLogCollector(currentLogsDate)
    }

    private fun restartLogCollector(date: LocalDate) {
        currentLogsDate = date
        val app = applicationContext as? CadenceApplication ?: return
        val dao = app.container.database.cadenceDao()
        logCollectorJob?.cancel()
        logCollectorJob = serviceScope.launch {
            dao.observeLogsForDate(date.toString()).collect { logs ->
                logsByHabitId = logs.associateBy { it.habitId }
            }
        }
    }

    private fun ensureMonitorLoopRunning() {
        if (monitorJob?.isActive == true) return
        val app = applicationContext as? CadenceApplication ?: return
        val appsRepo = app.container.installedAppsRepository

        monitorJob = serviceScope.launch {
            var cachedLaunchers = appsRepo.getLauncherPackages()
            var cachedImes = appsRepo.getActiveInputMethodPackages()
            var tickCounter = 0

            while (isActive && powerManager?.isInteractive == true) {
                if (!AppUsageTracker.hasUsageStatsPermission(this@FocusShieldService)) {
                    stopMonitorAndSelf()
                    break
                }

                val today = LocalDate.now()
                if (today != currentLogsDate) {
                    restartLogCollector(today)
                }

                if (tickCounter % 30 == 0) {
                    cachedLaunchers = appsRepo.getLauncherPackages()
                    cachedImes = appsRepo.getActiveInputMethodPackages()
                }
                tickCounter++

                val rulesSnapshot = activeRules
                if (rulesSnapshot.isNotEmpty()) {
                    val lookback = if (lastKnownForegroundPkg == null) 120_000L else 10_000L
                    val resumedPkg = AppUsageTracker.getForegroundPackage(
                        context = this@FocusShieldService,
                        lookbackMs = lookback,
                    )
                    if (resumedPkg != null) {
                        lastKnownForegroundPkg = resumedPkg
                    }

                    val targetPkg = lastKnownForegroundPkg
                    if (targetPkg != null) {
                        val limitPackages = rulesSnapshot
                            .filter { it.ruleType == ShieldRuleType.DAILY_LIMIT }
                            .flatMap { it.blockedPackages() }
                            .toSet()

                        val usageByPackage = if (limitPackages.isNotEmpty()) {
                            AppUsageTracker.getTodayUsageMillis(
                                context = this@FocusShieldService,
                                packages = limitPackages,
                            )
                        } else {
                            emptyMap()
                        }

                        val decision = ShieldRuleEvaluator.evaluate(
                            packageName = targetPkg,
                            rules = rulesSnapshot,
                            habitsById = habitsById,
                            logsByHabitId = logsByHabitId,
                            usageMillisByPackage = usageByPackage,
                            nowMillis = System.currentTimeMillis(),
                            launcherPackages = cachedLaunchers,
                            imePackages = cachedImes,
                        )

                        if (decision != null) {
                            dispatchBlockDecision(decision, appsRepo.getAppLabel(decision.blockedPackage))
                        }
                    }
                }

                delay(1_000L)
            }
        }
    }

    private fun suspendMonitorLoop() {
        monitorJob?.cancel()
        monitorJob = null
    }

    private fun dispatchBlockDecision(decision: ShieldBlockDecision, appLabel: String) {
        val now = System.currentTimeMillis()
        val sameRecent = (now - lastLaunchedAtMs) < 1_500L &&
            decision.blockedPackage == lastLaunchedPkg &&
            decision.ruleId == lastLaunchedRuleId
        if (sameRecent) return

        lastLaunchedAtMs = now
        lastLaunchedPkg = decision.blockedPackage
        lastLaunchedRuleId = decision.ruleId

        if (CadencePermissions.hasOverlayPermission(this)) {
            runCatching {
                startActivity(
                    ShieldBlockActivity.createIntent(
                        context = this,
                        decision = decision,
                        appLabel = appLabel,
                        isPreview = false,
                    ),
                )
            }
        } else {
            maybeShowOverlayMissingFallback(appLabel, decision, now)
        }
    }

    @SuppressLint("MissingPermission")
    private fun maybeShowOverlayMissingFallback(
        appLabel: String,
        decision: ShieldBlockDecision,
        now: Long,
    ) {
        if (now - lastOverlayWarnAtMs < 30_000L) return
        if (!CadencePermissions.hasNotificationPermission(this)) return
        lastOverlayWarnAtMs = now

        val notif = NotificationCompat.Builder(this, NotificationChannels.CHANNEL_SHIELD_MONITOR)
            .setSmallIcon(R.drawable.ic_cadence_notification)
            .setContentTitle("$appLabel is paused (${decision.ruleTitle})")
            .setContentText("${decision.reasonSubtitle} • Enable Display Over Apps to show full-screen shield")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .setContentIntent(buildOpenShieldsPendingIntent())
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(this).notify(OVERLAY_FALLBACK_NOTIF_ID, notif)
        }
    }

    @SuppressLint("MissingPermission")
    private fun updateMonitorNotification(activeCount: Int) {
        if (!CadencePermissions.hasNotificationPermission(this)) return
        runCatching {
            NotificationManagerCompat.from(this).notify(NOTIF_ID, buildMonitorNotification(activeCount))
        }
    }

    private fun buildMonitorNotification(activeCount: Int): Notification {
        val ruleWord = if (activeCount == 1) "rule" else "rules"
        return NotificationCompat.Builder(this, NotificationChannels.CHANNEL_SHIELD_MONITOR)
            .setSmallIcon(R.drawable.ic_cadence_notification)
            .setContentTitle("Focus Shields active")
            .setContentText("$activeCount $ruleWord monitoring")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .setSilent(true)
            .setShowWhen(false)
            .setContentIntent(buildOpenShieldsPendingIntent())
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private fun buildOpenShieldsPendingIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_OPEN_TAB, "SHIELDS")
        }
        return PendingIntent.getActivity(
            this,
            51_000,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun registerScreenReceiverSafely() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        runCatching {
            ContextCompat.registerReceiver(
                this,
                screenStateReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            receiverRegistered = true
        }
    }

    private fun unregisterScreenReceiverSafely() {
        if (!receiverRegistered) return
        runCatching { unregisterReceiver(screenStateReceiver) }
        receiverRegistered = false
    }

    private fun stopMonitorAndSelf() {
        suspendMonitorLoop()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    companion object {
        const val NOTIF_ID = 4201
        private const val OVERLAY_FALLBACK_NOTIF_ID = 4202
        const val ACTION_START_MONITOR = "com.cadence.routine.action.START_SHIELD_MONITOR"
        const val ACTION_STOP_MONITOR = "com.cadence.routine.action.STOP_SHIELD_MONITOR"
        const val EXTRA_ACTIVE_RULE_COUNT = "extra_active_rule_count"

        fun startIntent(context: Context, activeCount: Int): Intent =
            Intent(context, FocusShieldService::class.java).apply {
                action = ACTION_START_MONITOR
                putExtra(EXTRA_ACTIVE_RULE_COUNT, activeCount)
            }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, FocusShieldService::class.java))
            }
        }
    }
}
