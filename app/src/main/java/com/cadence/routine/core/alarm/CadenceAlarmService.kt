package com.cadence.routine.core.alarm

import android.app.KeyguardManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.cadence.routine.CadenceApplication
import com.cadence.routine.core.permissions.CadencePermissions
import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.HabitColorTone
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.StrictnessTier
import com.cadence.routine.feature.lockdown.LockdownActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Foreground service handling Tier 2 (ALARM) and Tier 3 (LOCKDOWN) alerts:
 * enters foreground immediately with [ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK],
 * synthesizes and loops a soothing escalating harmonic chime on [AudioAttributes.USAGE_ALARM],
 * drives rhythmic alarm haptics, and auto-stops after a 3-minute safety timeout.
 */
class CadenceAlarmService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var mediaPlayer: MediaPlayer? = null
    private var rampJob: Job? = null
    private var timeoutJob: Job? = null
    private var playbackJob: Job? = null
    private var lockdownWatchdogJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var overlayManager: LockdownOverlayManager? = null
    private var unlockReceiverRegistered = false
    private var currentLockdownHabitId: Long = -1L
    private var currentLockdownTestTrigger: Boolean = false
    private var currentIsLockdown: Boolean = false
    private var currentTitle: String = "Cadence Reminder"
    private var currentSubtitle: String = ""
    private var currentColorTone: HabitColorTone = HabitColorTone.PLUM
    private var currentFrequency: FrequencyType = FrequencyType.DAILY

    private val screenUnlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            if (!currentIsLockdown || currentLockdownHabitId <= 0L) return
            when (intent?.action) {
                Intent.ACTION_USER_PRESENT,
                Intent.ACTION_SCREEN_ON -> {
                    presentLockdownSurface(currentLockdownHabitId, currentLockdownTestTrigger)
                }
            }
        }
    }

    private val vibrator: Vibrator? by lazy {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        }.getOrNull()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val rawHabitId = intent?.getLongExtra(HabitAlarmScheduler.EXTRA_HABIT_ID, -1L) ?: -1L
        val isTestTrigger = TestTriggerConstants.isTest(
            habitId = rawHabitId,
            isTestTrigger = intent?.getBooleanExtra(TestTriggerConstants.EXTRA_IS_TEST_TRIGGER, false) == true,
        )
        val habitId = if (isTestTrigger && rawHabitId <= 0L) {
            TestTriggerConstants.TEST_HABIT_ID
        } else {
            rawHabitId
        }
        val isLockdown = intent?.getBooleanExtra(EXTRA_IS_LOCKDOWN, false) == true
        val modeConfig = modeConfigFor(
            if (isLockdown) StrictnessTier.LOCKDOWN else StrictnessTier.ALARM,
        )
        val habitTitle = intent?.getStringExtra(EXTRA_HABIT_TITLE)
            ?: intent?.getStringExtra(HabitAlarmScheduler.EXTRA_TITLE)
            ?: if (isTestTrigger) TestTriggerConstants.TEST_TITLE else "Cadence Reminder"
        val resolvedTitle = habitTitle.ifBlank {
            if (isTestTrigger) TestTriggerConstants.TEST_TITLE else "Cadence Reminder"
        }
        val habitSubtitle = intent?.getStringExtra(EXTRA_HABIT_SUBTITLE)
            ?: intent?.getStringExtra(HabitAlarmScheduler.EXTRA_SUBTITLE)
            ?: if (isTestTrigger) TestTriggerConstants.TEST_SUBTITLE else ""
        val toneRaw = intent?.getStringExtra(HabitAlarmScheduler.EXTRA_COLOR_TONE)
        val resolvedTone = runCatching {
            if (!toneRaw.isNullOrBlank()) HabitColorTone.valueOf(toneRaw) else HabitColorTone.PLUM
        }.getOrDefault(HabitColorTone.PLUM)
        val freqRaw = intent?.getStringExtra(HabitAlarmScheduler.EXTRA_FREQUENCY_TYPE)
        val isInterval = if (isTestTrigger && habitId == TestTriggerConstants.TEST_HABIT_ID) {
            TestTriggerConstants.TEST_IS_INTERVAL
        } else {
            intent?.getBooleanExtra(EXTRA_IS_INTERVAL, false) == true
        }
        val resolvedFrequency = runCatching {
            if (!freqRaw.isNullOrBlank()) FrequencyType.valueOf(freqRaw) else if (isInterval) FrequencyType.INTERVAL else FrequencyType.DAILY
        }.getOrDefault(if (isInterval) FrequencyType.INTERVAL else FrequencyType.DAILY)

        val notifId = AlarmNotificationHelper.notificationIdForHabit(habitId, isTestTrigger)
        val notification = AlarmNotificationHelper.buildAlarmServiceNotification(
            context = this,
            habitId = habitId,
            habitTitle = resolvedTitle,
            habitSubtitle = habitSubtitle,
            isInterval = resolvedFrequency == FrequencyType.INTERVAL,
            isLockdown = isLockdown,
            isTestTrigger = isTestTrigger,
            colorTone = resolvedTone.name,
            frequencyType = resolvedFrequency.name,
        )

        ServiceCompat.startForeground(
            this,
            notifId,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
        )

        if (intent?.action == ACTION_STOP_ALARM) {
            stopAlarmAndSelf(triggerNextFrozen = false)
            return START_NOT_STICKY
        }

        _isRunningFlow.value = true
        activeSessionSnapshot = ActiveAlarmSnapshot(
            habitId = habitId,
            title = resolvedTitle,
            subtitle = habitSubtitle,
            colorTone = resolvedTone.name,
            strictness = if (isLockdown) StrictnessTier.LOCKDOWN else StrictnessTier.ALARM,
            frequencyType = resolvedFrequency.name,
            isTestTrigger = isTestTrigger,
        )
        currentIsLockdown = isLockdown
        currentLockdownHabitId = if (isLockdown) habitId else -1L
        currentLockdownTestTrigger = isTestTrigger
        currentTitle = resolvedTitle
        currentSubtitle = habitSubtitle
        currentColorTone = resolvedTone
        currentFrequency = resolvedFrequency

        acquireWakeLockSafely()
        stopPlaybackAndHaptics()
        if (modeConfig.playLoopingAudio || modeConfig.playRhythmicVibrationLoop) {
            startAlarmAudioAndHaptics()
        } else if (modeConfig.playSingleArrivalHaptic) {
            fireSingleArrivalHapticAsync()
        }

        if (isLockdown) {
            // Lockdown never auto-dismisses on a short timeout — keep active until completed or snoozed
            timeoutJob?.cancel()
            timeoutJob = null
            registerUnlockReceiverSafely()
            presentLockdownSurface(habitId, isTestTrigger)
            startLockdownWatchdog(habitId, isTestTrigger)
        } else {
            if (modeConfig.autoSafetyTimeout) {
                scheduleSafetyTimeout()
            }
            unregisterUnlockReceiverSafely()
            stopLockdownUiAndWatchdog()
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        _isRunningFlow.value = false
        activeSessionSnapshot = null
        stopLockdownUiAndWatchdog()
        unregisterUnlockReceiverSafely()
        stopPlaybackAndHaptics()
        timeoutJob?.cancel()
        timeoutJob = null
        releaseWakeLockSafely()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun fireSingleArrivalHapticAsync() {
        playbackJob = serviceScope.launch {
            val prefs = runCatching {
                (applicationContext as? CadenceApplication)
                    ?.container
                    ?.userPreferencesRepository
                    ?.userPreferencesFlow
                    ?.first()
            }.getOrNull()
            if (prefs?.hapticsEnabled == false) return@launch
            val vib = vibrator ?: return@launch
            if (!vib.hasVibrator()) return@launch
            runCatching {
                val effect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
                } else {
                    VibrationEffect.createOneShot(45L, VibrationEffect.DEFAULT_AMPLITUDE)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val attrs = VibrationAttributes.Builder()
                        .setUsage(VibrationAttributes.USAGE_ALARM)
                        .build()
                    vib.vibrate(effect, attrs)
                } else {
                    @Suppress("DEPRECATION")
                    vib.vibrate(effect)
                }
            }
        }
    }

    private fun startAlarmAudioAndHaptics() {
        stopPlaybackAndHaptics()
        playbackJob = serviceScope.launch {
            val prefs = runCatching {
                (applicationContext as? CadenceApplication)
                    ?.container
                    ?.userPreferencesRepository
                    ?.userPreferencesFlow
                    ?.first()
            }.getOrNull()

            val hapticsAllowed = prefs?.hapticsEnabled ?: true
            val maxVol = ((prefs?.soundVolume ?: 0.70f).coerceIn(0.35f, 1.0f)) * 0.90f

            if (hapticsAllowed) {
                startRhythmicVibration()
            }

            val wavFile = withContext(Dispatchers.IO) {
                ensureAlarmLoopWavFile()
            }

            val startedCustom = startMediaPlayer(
                maxVolume = maxVol,
                configureDataSource = { player ->
                    if (wavFile != null && wavFile.exists()) {
                        player.setDataSource(wavFile.absolutePath)
                    } else {
                        error("Alarm WAV missing")
                    }
                },
            )

            if (!startedCustom) {
                val fallbackUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                if (fallbackUri != null) {
                    startMediaPlayer(
                        maxVolume = maxVol,
                        configureDataSource = { player ->
                            player.setDataSource(applicationContext, fallbackUri)
                        },
                    )
                }
            }
        }
    }

    private fun startMediaPlayer(
        maxVolume: Float,
        configureDataSource: (MediaPlayer) -> Unit,
    ): Boolean {
        return runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                configureDataSource(this)
                isLooping = true
                prepare()
                setVolume(0.20f, 0.20f)
                start()
            }
            mediaPlayer = player
            launchVolumeRamp(player, targetVolume = maxVolume)
            true
        }.getOrElse {
            false
        }
    }

    private fun launchVolumeRamp(player: MediaPlayer, targetVolume: Float) {
        rampJob?.cancel()
        rampJob = serviceScope.launch {
            val steps = 32
            val startVol = 0.20f
            for (step in 1..steps) {
                if (!isActive) break
                delay(125L)
                val fraction = step.toFloat() / steps.toFloat()
                val level = (startVol + (targetVolume - startVol) * fraction).coerceIn(0f, 1f)
                runCatching {
                    if (mediaPlayer === player && player.isPlaying) {
                        player.setVolume(level, level)
                    }
                }
            }
        }
    }

    private fun startRhythmicVibration() {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        val timings = longArrayOf(0L, 180L, 140L, 220L, 1460L)
        val amplitudes = intArrayOf(0, 140, 0, 195, 0)
        val effect = if (vib.hasAmplitudeControl()) {
            VibrationEffect.createWaveform(timings, amplitudes, 0)
        } else {
            VibrationEffect.createWaveform(timings, 0)
        }

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attrs = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_ALARM)
                    .build()
                vib.vibrate(effect, attrs)
            } else {
                @Suppress("DEPRECATION")
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                @Suppress("DEPRECATION")
                vib.vibrate(effect, attrs)
            }
        }
    }

    private fun scheduleSafetyTimeout() {
        timeoutJob?.cancel()
        timeoutJob = serviceScope.launch {
            delay(SAFETY_TIMEOUT_MS)
            stopAlarmAndSelf()
        }
    }

    private fun stopPlaybackAndHaptics() {
        playbackJob?.cancel()
        playbackJob = null
        rampJob?.cancel()
        rampJob = null
        mediaPlayer?.let { player ->
            runCatching {
                if (player.isPlaying) player.stop()
            }
            runCatching { player.release() }
        }
        mediaPlayer = null
        runCatching { vibrator?.cancel() }
    }

    private fun stopAlarmAndSelf(triggerNextFrozen: Boolean = false) {
        _isRunningFlow.value = false
        activeSessionSnapshot = null
        currentIsLockdown = false
        stopLockdownUiAndWatchdog()
        stopPlaybackAndHaptics()
        timeoutJob?.cancel()
        timeoutJob = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
        if (triggerNextFrozen) {
            FrozenReminderResumer.scheduleNextFrozenIfQueued(applicationContext, delayMs = 3_000L)
        }
    }

    private fun launchLockdownActivityFallback(habitId: Long, isTestTrigger: Boolean) {
        runCatching {
            startActivity(
                LockdownActivity.createIntent(
                    context = this,
                    habitId = habitId,
                    isTestTrigger = isTestTrigger,
                    title = currentTitle,
                    subtitle = currentSubtitle,
                    colorTone = currentColorTone.name,
                    strictness = StrictnessTier.LOCKDOWN.name,
                    frequencyType = currentFrequency.name,
                ),
            )
        }
    }

    private fun presentLockdownSurface(habitId: Long, isTestTrigger: Boolean) {
        val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isInteractive = powerManager?.isInteractive == true
        val isKeyguardLocked = keyguardManager?.isKeyguardLocked == true
        val isUnlockedAndAwake = isInteractive && !isKeyguardLocked

        if (CadencePermissions.hasOverlayPermission(this) && isUnlockedAndAwake) {
            val manager = overlayManager ?: LockdownOverlayManager(this).also { overlayManager = it }
            if (manager.isAttachedAndVisible() && manager.hasWindowFocus()) {
                return
            }
            manager.show(
                habitId = habitId,
                isTestTrigger = isTestTrigger,
                fallbackTitle = currentTitle,
                fallbackSubtitle = currentSubtitle,
                fallbackColorTone = currentColorTone,
                fallbackFrequency = currentFrequency,
                onFocusLost = {
                    if (currentIsLockdown) {
                        serviceScope.launch {
                            delay(60L)
                            if (currentIsLockdown && manager.isAttachedAndVisible()) {
                                manager.reinforceFrontLock()
                            } else if (currentIsLockdown) {
                                presentLockdownSurface(habitId, isTestTrigger)
                            }
                        }
                    }
                },
                onAttachFailed = {
                    if (currentIsLockdown) {
                        launchLockdownActivityFallback(habitId, isTestTrigger)
                    }
                },
                onDismissFinished = { userResolved ->
                    stopAlarmAndSelf(triggerNextFrozen = userResolved)
                },
            )
        } else if (isInteractive && isKeyguardLocked && !LockdownActivity.isForegroundActive) {
            launchLockdownActivityFallback(habitId, isTestTrigger)
        }
    }

    private fun startLockdownWatchdog(habitId: Long, isTestTrigger: Boolean) {
        lockdownWatchdogJob?.cancel()
        lockdownWatchdogJob = serviceScope.launch {
            while (isActive && currentIsLockdown) {
                acquireWakeLockSafely()
                val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
                val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                val isInteractive = powerManager?.isInteractive == true
                val isKeyguardLocked = keyguardManager?.isKeyguardLocked == true
                val isUnlockedAndAwake = isInteractive && !isKeyguardLocked

                if (CadencePermissions.hasOverlayPermission(this@CadenceAlarmService)) {
                    if (isUnlockedAndAwake) {
                        val manager = overlayManager
                        if (manager == null || !manager.isAttachedAndVisible()) {
                            presentLockdownSurface(habitId, isTestTrigger)
                        } else if (!manager.hasWindowFocus()) {
                            manager.reinforceFrontLock()
                        }
                    } else if (isInteractive && isKeyguardLocked && !LockdownActivity.isForegroundActive) {
                        launchLockdownActivityFallback(habitId, isTestTrigger)
                    }
                } else if (isInteractive && !LockdownActivity.isForegroundActive) {
                    launchLockdownActivityFallback(habitId, isTestTrigger)
                }
                delay(LOCKDOWN_WATCHDOG_MS)
            }
        }
    }

    private fun stopLockdownUiAndWatchdog() {
        lockdownWatchdogJob?.cancel()
        lockdownWatchdogJob = null
        overlayManager?.dismiss()
        overlayManager = null
    }

    private fun registerUnlockReceiverSafely() {
        if (unlockReceiverRegistered) return
        runCatching {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_USER_PRESENT)
                addAction(Intent.ACTION_SCREEN_ON)
            }
            ContextCompat.registerReceiver(
                this,
                screenUnlockReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            unlockReceiverRegistered = true
        }
    }

    private fun unregisterUnlockReceiverSafely() {
        if (!unlockReceiverRegistered) return
        runCatching { unregisterReceiver(screenUnlockReceiver) }
        unlockReceiverRegistered = false
    }

    private fun acquireWakeLockSafely() {
        if (wakeLock?.isHeld == true) return
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            wakeLock = pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "Cadence:AlarmWakeLock",
            ).apply {
                setReferenceCounted(false)
                acquire(WAKE_LOCK_TIMEOUT_MS)
            }
        }
    }

    private fun releaseWakeLockSafely() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
        wakeLock = null
    }

    /**
     * Synthesizes a soothing 2.0s ascending warm harmonic chime loop (D5 -> F#5 -> A5 -> D6)
     * passed through a 2,400 Hz 2-pole low-pass filter so alarm rings remain musical and gentle.
     */
    private fun ensureAlarmLoopWavFile(): File? {
        return runCatching {
            val dir = File(cacheDir, "cadence_alarm")
            if (!dir.exists()) dir.mkdirs()
            val wavFile = File(dir, "cadence_alarm_loop_v1.wav")
            if (wavFile.exists() && wavFile.length() > 44L) {
                return wavFile
            }

            val sampleRate = 44_100
            val durationSec = 2.0
            val count = (sampleRate * durationSec).roundToInt()

            val notes = listOf(
                Triple(0.02, 587.33, 0.72), // D5
                Triple(0.21, 739.99, 0.80), // F#5
                Triple(0.40, 880.00, 0.88), // A5
                Triple(0.60, 1174.66, 0.96), // D6
            )

            val raw = DoubleArray(count) { i ->
                val t = i.toDouble() / sampleRate
                var sum = 0.0
                for ((startOffset, freq, gain) in notes) {
                    val localT = t - startOffset
                    if (localT >= 0.0) {
                        val attack = if (localT < 0.012) {
                            0.5 * (1.0 - cos(PI * localT / 0.012))
                        } else {
                            1.0
                        }
                        val env = attack * exp(-5.6 * localT)
                        val wave = sin(2.0 * PI * freq * localT) +
                            0.18 * sin(2.0 * PI * (freq * 2.0) * localT)
                        sum += wave * env * gain
                    }
                }
                val edgeRem = (durationSec - t).coerceAtLeast(0.0)
                val tailFade = if (edgeRem < 0.060) {
                    0.5 * (1.0 - cos(PI * edgeRem / 0.060))
                } else {
                    1.0
                }
                sum * tailFade
            }

            // Gentle 2-pole low-pass filter at 2,400 Hz
            val omega = 2.0 * PI * (2400.0 / sampleRate)
            val sinW = sin(omega)
            val cosW = cos(omega)
            val alpha = sinW / (2.0 * 0.7071067811865476)
            val a0 = 1.0 + alpha
            val b0 = ((1.0 - cosW) * 0.5) / a0
            val b1 = (1.0 - cosW) / a0
            val b2 = b0
            val a1 = (-2.0 * cosW) / a0
            val a2 = (1.0 - alpha) / a0
            var x1 = 0.0
            var x2 = 0.0
            var y1 = 0.0
            var y2 = 0.0
            val filtered = DoubleArray(count) { i ->
                val x0 = raw[i]
                val y0 = b0 * x0 + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
                x2 = x1
                x1 = x0
                y2 = y1
                y1 = y0
                y0
            }

            var peak = 0.0
            for (v in filtered) {
                val av = abs(v)
                if (av > peak) peak = av
            }
            val scale = if (peak > 1e-6) (0.72 / peak) * Short.MAX_VALUE else 0.0
            val dataBytes = count * 2
            val out = ByteArrayOutputStream(44 + dataBytes)
            out.write("RIFF".toByteArray(Charsets.US_ASCII))
            writeIntLE(out, 36 + dataBytes)
            out.write("WAVE".toByteArray(Charsets.US_ASCII))
            out.write("fmt ".toByteArray(Charsets.US_ASCII))
            writeIntLE(out, 16)
            writeShortLE(out, 1)
            writeShortLE(out, 1)
            writeIntLE(out, sampleRate)
            writeIntLE(out, sampleRate * 2)
            writeShortLE(out, 2)
            writeShortLE(out, 16)
            out.write("data".toByteArray(Charsets.US_ASCII))
            writeIntLE(out, dataBytes)

            for (idx in 0 until count) {
                val s = (filtered[idx] * scale).roundToInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                out.write(s and 0xFF)
                out.write((s ushr 8) and 0xFF)
            }

            FileOutputStream(wavFile).use { fos ->
                fos.write(out.toByteArray())
                fos.flush()
            }
            wavFile
        }.getOrNull()
    }

    private fun writeIntLE(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 24) and 0xFF)
    }

    private fun writeShortLE(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
    }

    data class ActiveAlarmSnapshot(
        val habitId: Long,
        val title: String,
        val subtitle: String,
        val colorTone: String,
        val strictness: StrictnessTier,
        val frequencyType: String,
        val isTestTrigger: Boolean,
    )

    data class AlarmServiceModeConfig(
        val strictness: StrictnessTier,
        val playLoopingAudio: Boolean,
        val playRhythmicVibrationLoop: Boolean,
        val playSingleArrivalHaptic: Boolean,
        val includeNotificationActions: Boolean,
        val autoSafetyTimeout: Boolean,
    )

    companion object {
        fun modeConfigFor(strictness: StrictnessTier): AlarmServiceModeConfig = when (strictness) {
            StrictnessTier.LOCKDOWN -> AlarmServiceModeConfig(
                strictness = StrictnessTier.LOCKDOWN,
                playLoopingAudio = false,
                playRhythmicVibrationLoop = false,
                playSingleArrivalHaptic = true,
                includeNotificationActions = false,
                autoSafetyTimeout = false,
            )

            StrictnessTier.ALARM -> AlarmServiceModeConfig(
                strictness = StrictnessTier.ALARM,
                playLoopingAudio = true,
                playRhythmicVibrationLoop = true,
                playSingleArrivalHaptic = false,
                includeNotificationActions = true,
                autoSafetyTimeout = true,
            )

            StrictnessTier.GENTLE -> AlarmServiceModeConfig(
                strictness = StrictnessTier.GENTLE,
                playLoopingAudio = false,
                playRhythmicVibrationLoop = false,
                playSingleArrivalHaptic = true,
                includeNotificationActions = true,
                autoSafetyTimeout = true,
            )
        }

        const val ACTION_START_ALARM = "com.cadence.routine.action.START_ALARM"
        const val ACTION_STOP_ALARM = "com.cadence.routine.action.STOP_ALARM"

        const val EXTRA_IS_LOCKDOWN = "extra_is_lockdown"
        const val EXTRA_HABIT_TITLE = "extra_habit_title"
        const val EXTRA_HABIT_SUBTITLE = "extra_habit_subtitle"
        const val EXTRA_IS_INTERVAL = "extra_is_interval"

        private const val SAFETY_TIMEOUT_MS = 3L * 60L * 1000L
        private const val WAKE_LOCK_TIMEOUT_MS = 10L * 60L * 1000L
        private const val LOCKDOWN_WATCHDOG_MS = 350L

        private val _isRunningFlow = MutableStateFlow(false)
        val isRunningFlow: StateFlow<Boolean> = _isRunningFlow.asStateFlow()

        @Volatile
        private var activeSessionSnapshot: ActiveAlarmSnapshot? = null

        fun currentActiveSnapshot(): ActiveAlarmSnapshot? = activeSessionSnapshot

        fun startIntent(
            context: Context,
            habit: HabitEntity,
            isLockdown: Boolean,
            isTestTrigger: Boolean,
        ): Intent = Intent(context, CadenceAlarmService::class.java).apply {
            action = ACTION_START_ALARM
            putExtra(HabitAlarmScheduler.EXTRA_HABIT_ID, habit.id)
            putExtra(EXTRA_HABIT_TITLE, habit.title)
            putExtra(HabitAlarmScheduler.EXTRA_TITLE, habit.title)
            putExtra(EXTRA_HABIT_SUBTITLE, habit.subtitle.ifBlank { habit.scheduleSummary() })
            putExtra(HabitAlarmScheduler.EXTRA_SUBTITLE, habit.subtitle.ifBlank { habit.scheduleSummary() })
            putExtra(HabitAlarmScheduler.EXTRA_COLOR_TONE, habit.colorTone)
            putExtra(HabitAlarmScheduler.EXTRA_STRICTNESS, if (isLockdown) StrictnessTier.LOCKDOWN.name else habit.strictness)
            putExtra(HabitAlarmScheduler.EXTRA_FREQUENCY_TYPE, habit.frequencyType)
            putExtra(EXTRA_IS_INTERVAL, habit.resolvedFrequency() == FrequencyType.INTERVAL)
            putExtra(EXTRA_IS_LOCKDOWN, isLockdown)
            putExtra(HabitAlarmScheduler.EXTRA_IS_TEST_TRIGGER, isTestTrigger)
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, CadenceAlarmService::class.java))
            }
        }

        fun completeOrSnoozeAndStop(context: Context) {
            val appContext = context.applicationContext
            stop(appContext)
            FrozenReminderResumer.scheduleNextFrozenIfQueued(appContext, delayMs = 3_000L)
        }
    }
}
