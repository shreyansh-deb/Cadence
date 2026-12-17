package com.cadence.routine.feature.lockdown

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cadence.routine.CadenceApplication
import com.cadence.routine.core.alarm.AlarmNotificationHelper
import com.cadence.routine.core.alarm.CadenceAlarmService
import com.cadence.routine.core.alarm.HabitAlarmScheduler
import com.cadence.routine.core.alarm.ReminderResolutionCoordinator
import com.cadence.routine.core.alarm.TestTriggerConstants
import com.cadence.routine.core.audio.CadenceSoundEngine
import com.cadence.routine.core.designsystem.CadenceTheme
import com.cadence.routine.core.designsystem.LocalCadenceColors
import com.cadence.routine.core.designsystem.LocalCadenceFontFamily
import com.cadence.routine.core.designsystem.LocalCadenceFontScale
import com.cadence.routine.core.designsystem.LocalCadenceMotion
import com.cadence.routine.core.designsystem.cadenceTabularMetricStyle
import com.cadence.routine.core.designsystem.components.ScallopedHaloBadge
import com.cadence.routine.core.designsystem.components.WavyProgressIndicator
import com.cadence.routine.core.designsystem.components.habitIconFor
import com.cadence.routine.core.haptics.HapticsEngine
import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.HabitColorTone
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.HabitIconKey
import com.cadence.routine.data.local.HabitLogEntity
import com.cadence.routine.data.local.StrictnessTier
import com.cadence.routine.data.local.entity.ShieldRuleType
import com.cadence.routine.data.preferences.ThemeMode
import com.cadence.routine.data.preferences.UserPreferences
import com.cadence.routine.feature.widget.HydrationGlanceWidget
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Full-screen Material 3 Expressive pitch-black OLED Lockdown takeover (Tier 3).
 * Disables gesture/hardware back dismissal and requires a 3-second hold-to-complete
 * wavy pill or an intentional 1-second hold to snooze for 10 minutes.
 */
class LockdownActivity : ComponentActivity() {

    private var activeHabitId by mutableLongStateOf(-1L)
    private var activeIsTestTrigger by mutableStateOf(false)
    private var fallbackTitle by mutableStateOf("Cadence Reminder")
    private var fallbackSubtitle by mutableStateOf("")
    private var fallbackColorTone by mutableStateOf(HabitColorTone.PLUM)
    private var fallbackFrequency by mutableStateOf(FrequencyType.DAILY)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        configureLockscreenFlags()
        super.onCreate(savedInstanceState)

        val rawHabitId = savedInstanceState?.getLong(HabitAlarmScheduler.EXTRA_HABIT_ID, -1L)
            ?: intent.getLongExtra(HabitAlarmScheduler.EXTRA_HABIT_ID, -1L)
        activeIsTestTrigger = TestTriggerConstants.isTest(
            habitId = rawHabitId,
            isTestTrigger = savedInstanceState?.getBoolean(TestTriggerConstants.EXTRA_IS_TEST_TRIGGER, false)
                ?: intent.getBooleanExtra(TestTriggerConstants.EXTRA_IS_TEST_TRIGGER, false),
        )
        activeHabitId = if (activeIsTestTrigger && rawHabitId <= 0L) {
            TestTriggerConstants.TEST_HABIT_ID
        } else {
            rawHabitId
        }
        fallbackTitle = savedInstanceState?.getString(HabitAlarmScheduler.EXTRA_TITLE)
            ?: intent.getStringExtra(HabitAlarmScheduler.EXTRA_TITLE)
            ?: intent.getStringExtra(CadenceAlarmService.EXTRA_HABIT_TITLE)
            ?: if (activeIsTestTrigger) TestTriggerConstants.TEST_TITLE else "Cadence Reminder"
        fallbackSubtitle = savedInstanceState?.getString(HabitAlarmScheduler.EXTRA_SUBTITLE)
            ?: intent.getStringExtra(HabitAlarmScheduler.EXTRA_SUBTITLE)
            ?: intent.getStringExtra(CadenceAlarmService.EXTRA_HABIT_SUBTITLE)
            ?: if (activeIsTestTrigger) TestTriggerConstants.TEST_SUBTITLE else ""
        val toneRaw = savedInstanceState?.getString(HabitAlarmScheduler.EXTRA_COLOR_TONE)
            ?: intent.getStringExtra(HabitAlarmScheduler.EXTRA_COLOR_TONE)
        fallbackColorTone = runCatching {
            if (!toneRaw.isNullOrBlank()) HabitColorTone.valueOf(toneRaw) else HabitColorTone.PLUM
        }.getOrDefault(HabitColorTone.PLUM)
        val freqRaw = savedInstanceState?.getString(EXTRA_FREQUENCY_TYPE)
            ?: intent.getStringExtra(EXTRA_FREQUENCY_TYPE)
        fallbackFrequency = if (activeIsTestTrigger && activeHabitId == TestTriggerConstants.TEST_HABIT_ID) {
            FrequencyType.DAILY
        } else {
            runCatching {
                if (!freqRaw.isNullOrBlank()) FrequencyType.valueOf(freqRaw) else FrequencyType.DAILY
            }.getOrDefault(FrequencyType.DAILY)
        }

        val appContainer = (application as CadenceApplication).container
        val syntheticFallback = HabitEntity(
            id = activeHabitId,
            title = fallbackTitle.ifBlank {
                if (activeIsTestTrigger) TestTriggerConstants.TEST_TITLE else "Cadence Reminder"
            },
            subtitle = fallbackSubtitle.ifBlank {
                if (activeIsTestTrigger) TestTriggerConstants.TEST_SUBTITLE else ""
            },
            colorTone = fallbackColorTone.name,
            frequencyType = fallbackFrequency.name,
            strictness = StrictnessTier.LOCKDOWN.name,
        )

        setContent {
            val prefs by appContainer.userPreferencesRepository.userPreferencesFlow
                .collectAsStateWithLifecycle(initialValue = UserPreferences())
            val alarmServiceRunning by CadenceAlarmService.isRunningFlow.collectAsStateWithLifecycle()
            val scope = rememberCoroutineScope()

            var habit by remember(activeHabitId, activeIsTestTrigger, fallbackTitle) {
                mutableStateOf<HabitEntity?>(
                    if (activeIsTestTrigger) syntheticFallback else null,
                )
            }
            var todayLog by remember { mutableStateOf<HabitLogEntity?>(null) }
            var isClosing by remember { mutableStateOf(false) }

            LaunchedEffect(alarmServiceRunning) {
                if (!alarmServiceRunning && !isClosing && habit != null) {
                    finishLockdownCleanly()
                }
            }

            LaunchedEffect(activeHabitId, activeIsTestTrigger) {
                val loadedHabit = if (!activeIsTestTrigger && activeHabitId > 0L) {
                    appContainer.cadenceRepository.getHabitById(activeHabitId)
                } else {
                    null
                }
                when {
                    loadedHabit != null -> {
                        habit = loadedHabit
                        todayLog = appContainer.cadenceRepository.getTodayLog(loadedHabit.id)
                    }

                    activeIsTestTrigger -> {
                        habit = syntheticFallback
                        todayLog = null
                    }

                    else -> {
                        finishLockdownCleanly()
                    }
                }
            }

            CadenceTheme(
                themeMode = ThemeMode.OLED,
                accentPalette = prefs.accentPalette,
                useDynamicColor = prefs.useDynamicColor,
                appFont = prefs.appFont,
                glassStyle = prefs.glassStyle,
                fontScale = prefs.fontScale,
                performanceMode = prefs.performanceMode,
                disableAnimations = prefs.disableAnimations,
            ) {
                val view = LocalView.current
                if (!view.isInEditMode) {
                    SideEffect {
                        val window = (view.context as? Activity)?.window
                        if (window != null) {
                            val controller = WindowCompat.getInsetsController(window, view)
                            controller.isAppearanceLightStatusBars = false
                            controller.isAppearanceLightNavigationBars = false
                        }
                    }
                }

                // Prevent accidental hardware/gesture back dismissal
                BackHandler(enabled = true) {}

                habit?.let { resolvedHabit ->
                    LockdownScreenContent(
                        habit = resolvedHabit,
                        completedCount = todayLog?.completedCount ?: 0,
                        soundEngine = appContainer.soundEngine,
                        hapticsEngine = appContainer.hapticsEngine,
                        isClosing = isClosing,
                        onCompleteHold = {
                            if (isClosing) return@LockdownScreenContent
                            isClosing = true
                            scope.launch {
                                AlarmNotificationHelper.cancelNotification(
                                    applicationContext,
                                    resolvedHabit.id,
                                    activeIsTestTrigger,
                                )
                                CadenceAlarmService.completeOrSnoozeAndStop(applicationContext)
                                val resolution = ReminderResolutionCoordinator.resolveCompletion(
                                    habitId = resolvedHabit.id,
                                    isTestTrigger = activeIsTestTrigger,
                                    cadenceRepository = appContainer.cadenceRepository,
                                    habitAlarmScheduler = appContainer.habitAlarmScheduler,
                                    fallbackHabit = resolvedHabit,
                                    onShieldKeeperEarned = {
                                        appContainer.userPreferencesRepository.markShieldKeeperEarned()
                                    },
                                    onRefreshHydrationWidget = {
                                        HydrationGlanceWidget.refreshAll(applicationContext)
                                    },
                                )
                                if (resolution.wasTestTrigger) {
                                    Handler(Looper.getMainLooper()).post {
                                        Toast.makeText(
                                            applicationContext,
                                            TestTriggerConstants.TEST_DISMISSED_TOAST,
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                }
                                delay(220L)
                                finishLockdownCleanly()
                            }
                        },
                        onSnoozeHold = {
                            if (isClosing) return@LockdownScreenContent
                            isClosing = true
                            scope.launch {
                                AlarmNotificationHelper.cancelNotification(
                                    applicationContext,
                                    resolvedHabit.id,
                                    activeIsTestTrigger,
                                )
                                CadenceAlarmService.completeOrSnoozeAndStop(applicationContext)
                                val snoozedReal = ReminderResolutionCoordinator.resolveSnooze(
                                    habitId = resolvedHabit.id,
                                    isTestTrigger = activeIsTestTrigger,
                                    delayMinutes = 10,
                                    cadenceRepository = appContainer.cadenceRepository,
                                    habitAlarmScheduler = appContainer.habitAlarmScheduler,
                                    onSnoozeRecorded = { snoozedId, dateKey ->
                                        appContainer.userPreferencesRepository.markHabitSnoozedToday(
                                            habitId = snoozedId,
                                            dateKey = dateKey,
                                        )
                                    },
                                )
                                if (!snoozedReal) {
                                    Handler(Looper.getMainLooper()).post {
                                        Toast.makeText(
                                            applicationContext,
                                            TestTriggerConstants.TEST_DISMISSED_TOAST,
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                }
                                delay(160L)
                                finishLockdownCleanly()
                            }
                        },
                    )
                } ?: Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        isForegroundActive = true
    }

    override fun onStop() {
        isForegroundActive = false
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(HabitAlarmScheduler.EXTRA_HABIT_ID, activeHabitId)
        outState.putBoolean(HabitAlarmScheduler.EXTRA_IS_TEST_TRIGGER, activeIsTestTrigger)
        outState.putString(HabitAlarmScheduler.EXTRA_TITLE, fallbackTitle)
        outState.putString(HabitAlarmScheduler.EXTRA_SUBTITLE, fallbackSubtitle)
        outState.putString(HabitAlarmScheduler.EXTRA_COLOR_TONE, fallbackColorTone.name)
        outState.putString(EXTRA_FREQUENCY_TYPE, fallbackFrequency.name)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        activeHabitId = intent.getLongExtra(HabitAlarmScheduler.EXTRA_HABIT_ID, activeHabitId)
        activeIsTestTrigger = intent.getBooleanExtra(HabitAlarmScheduler.EXTRA_IS_TEST_TRIGGER, activeIsTestTrigger)
        intent.getStringExtra(HabitAlarmScheduler.EXTRA_TITLE)?.takeIf { it.isNotBlank() }?.let {
            fallbackTitle = it
        }
        intent.getStringExtra(HabitAlarmScheduler.EXTRA_SUBTITLE)?.let {
            fallbackSubtitle = it
        }
        intent.getStringExtra(HabitAlarmScheduler.EXTRA_COLOR_TONE)?.let { raw ->
            runCatching { HabitColorTone.valueOf(raw) }.getOrNull()?.let { fallbackColorTone = it }
        }
        intent.getStringExtra(EXTRA_FREQUENCY_TYPE)?.let { raw ->
            runCatching { FrequencyType.valueOf(raw) }.getOrNull()?.let { fallbackFrequency = it }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (
            code == KeyEvent.KEYCODE_BACK ||
            code == KeyEvent.KEYCODE_APP_SWITCH ||
            code == KeyEvent.KEYCODE_MENU ||
            code == KeyEvent.KEYCODE_VOLUME_UP ||
            code == KeyEvent.KEYCODE_VOLUME_DOWN ||
            code == KeyEvent.KEYCODE_VOLUME_MUTE
        ) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            configureImmersiveLockdownBars()
        }
    }

    private fun configureLockscreenFlags() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        configureImmersiveLockdownBars()
    }

    private fun configureImmersiveLockdownBars() {
        runCatching {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun finishLockdownCleanly() {
        if (isFinishing || isDestroyed) return
        finish()
    }

    companion object {
        private const val EXTRA_FREQUENCY_TYPE = "extra_frequency_type"

        @Volatile
        var isForegroundActive: Boolean = false
            private set

        fun createIntent(
            context: Context,
            habitId: Long,
            isTestTrigger: Boolean,
            title: String = "",
            subtitle: String = "",
            colorTone: String = HabitColorTone.PLUM.name,
            strictness: String = StrictnessTier.LOCKDOWN.name,
            frequencyType: String = FrequencyType.DAILY.name,
        ): Intent = Intent(context, LockdownActivity::class.java).apply {
            val isTest = TestTriggerConstants.isTest(habitId, isTestTrigger)
            val resolvedTitle = title.ifBlank {
                if (isTest) TestTriggerConstants.TEST_TITLE else "Cadence Reminder"
            }
            val resolvedSubtitle = subtitle.ifBlank {
                if (isTest) TestTriggerConstants.TEST_SUBTITLE else ""
            }
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(HabitAlarmScheduler.EXTRA_HABIT_ID, habitId)
            putExtra(TestTriggerConstants.EXTRA_IS_TEST_TRIGGER, isTest)
            putExtra(HabitAlarmScheduler.EXTRA_TITLE, resolvedTitle)
            putExtra(HabitAlarmScheduler.EXTRA_SUBTITLE, resolvedSubtitle)
            putExtra(HabitAlarmScheduler.EXTRA_COLOR_TONE, colorTone)
            putExtra(HabitAlarmScheduler.EXTRA_STRICTNESS, strictness)
            putExtra(EXTRA_FREQUENCY_TYPE, frequencyType)
        }
    }
}

@Composable
internal fun LockdownScreenContent(
    habit: HabitEntity,
    completedCount: Int,
    soundEngine: CadenceSoundEngine,
    hapticsEngine: HapticsEngine,
    isClosing: Boolean,
    onCompleteHold: () -> Unit,
    onSnoozeHold: () -> Unit,
) {
    val colors = LocalCadenceColors.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    val motion = LocalCadenceMotion.current
    val toneSpec = colors.tonalBento(habit.resolvedColorTone())
    val isInterval = habit.resolvedFrequency() == FrequencyType.INTERVAL

    var currentTimeLabel by remember { mutableStateOf(formatCurrentTime()) }
    LaunchedEffect(Unit) {
        while (true) {
            currentTimeLabel = formatCurrentTime()
            delay(5_000L)
        }
    }

    // 3-second hold state for completion
    var isHoldingComplete by remember { mutableStateOf(false) }
    var completeHoldProgress by remember { mutableFloatStateOf(0f) }
    var completeDone by remember { mutableStateOf(false) }

    LaunchedEffect(isHoldingComplete) {
        if (isHoldingComplete && !completeDone && !isClosing) {
            val durationNs = 3_000_000_000.0
            var lastBucket = -1
            var lastTimeNs = withFrameNanos { it }
            while (isHoldingComplete && !completeDone) {
                val nowNs = withFrameNanos { it }
                val deltaNs = (nowNs - lastTimeNs).coerceAtLeast(0L)
                lastTimeNs = nowNs
                val next = (completeHoldProgress + (deltaNs / durationNs).toFloat()).coerceIn(0f, 1f)
                completeHoldProgress = next
                // Tick every 500ms across the 3s hold (buckets 1..5)
                val bucket = (next * 6f).toInt()
                if (bucket in 1..5 && bucket != lastBucket) {
                    lastBucket = bucket
                    soundEngine.playDetentTick()
                }
                if (next >= 1f) {
                    completeDone = true
                    isHoldingComplete = false
                    soundEngine.playHabitComplete()
                    onCompleteHold()
                }
            }
        }
    }

    LaunchedEffect(isHoldingComplete, completeDone) {
        if (!isHoldingComplete && !completeDone && completeHoldProgress > 0f) {
            completeHoldProgress = 0f
        }
    }

    val animatedCompleteSpring by animateFloatAsState(
        targetValue = if (completeDone) 1f else completeHoldProgress,
        animationSpec = motion.expressiveSpring(),
        label = "lockdown_complete_spring",
    )
    val completeDisplayProgress = if (isHoldingComplete) completeHoldProgress else animatedCompleteSpring

    // 1-second hold state for intentional snooze
    var isHoldingSnooze by remember { mutableStateOf(false) }
    var snoozeHoldProgress by remember { mutableFloatStateOf(0f) }
    var snoozeDone by remember { mutableStateOf(false) }

    LaunchedEffect(isHoldingSnooze) {
        if (isHoldingSnooze && !snoozeDone && !completeDone && !isClosing) {
            val durationNs = 1_000_000_000.0
            var midTickFired = false
            var lastTimeNs = withFrameNanos { it }
            while (isHoldingSnooze && !snoozeDone) {
                val nowNs = withFrameNanos { it }
                val deltaNs = (nowNs - lastTimeNs).coerceAtLeast(0L)
                lastTimeNs = nowNs
                val next = (snoozeHoldProgress + (deltaNs / durationNs).toFloat()).coerceIn(0f, 1f)
                snoozeHoldProgress = next
                if (next >= 0.5f && !midTickFired && next < 1f) {
                    midTickFired = true
                    soundEngine.playDetentTick()
                }
                if (next >= 1f) {
                    snoozeDone = true
                    isHoldingSnooze = false
                    soundEngine.playUndoOrDelete()
                    onSnoozeHold()
                }
            }
        }
    }

    LaunchedEffect(isHoldingSnooze, snoozeDone) {
        if (!isHoldingSnooze && !snoozeDone && snoozeHoldProgress > 0f) {
            snoozeHoldProgress = 0f
        }
    }

    val animatedSnoozeSpring by animateFloatAsState(
        targetValue = if (snoozeDone) 1f else snoozeHoldProgress,
        animationSpec = motion.expressiveSpring(),
        label = "lockdown_snooze_spring",
    )
    val snoozeDisplayProgress = if (isHoldingSnooze) snoozeHoldProgress else animatedSnoozeSpring

    val pulseAlpha: Float = if (motion.animationsEnabled) {
        val infinite = rememberInfiniteTransition(label = "lockdown_ambient_glow")
        val anim by infinite.animateFloat(
            initialValue = 0.20f,
            targetValue = 0.42f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "lockdown_glow_alpha",
        )
        anim
    } else {
        0.26f
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // Ambient OLED radial glow tinted by habit color tone
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.5f, size.height * 0.30f)
            val radius = size.minDimension * 0.85f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        toneSpec.start.copy(alpha = pulseAlpha),
                        toneSpec.end.copy(alpha = pulseAlpha * 0.40f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top bar: Lockdown Active badge + Live Tabular Time
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = toneSpec.start.copy(alpha = 0.65f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = toneSpec.onContainer,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Lockdown Active",
                            style = MaterialTheme.typography.labelMedium,
                            color = toneSpec.onContainer,
                        )
                    }
                }

                Text(
                    text = currentTimeLabel,
                    style = cadenceTabularMetricStyle(
                        fontFamily = fontFamily,
                        sizeSp = 17f,
                        fontScale = fontScale,
                        weight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            // Center focal piece: concentric scalloped halo badge + title + cue
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
            ) {
                ScallopedHaloBadge(
                    icon = habitIconFor(habit.resolvedIconKey()),
                    badgeColor = toneSpec.start,
                    iconTint = toneSpec.onContainer,
                    haloColor = toneSpec.pillContainer,
                    badgeSize = 86.dp,
                    iconSize = 38.dp,
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = habit.title,
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )

                    val cueText = habit.subtitle.ifBlank { habit.scheduleSummary() }
                    Text(
                        text = cueText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )

                    if (isInterval) {
                        val target = habit.targetCount.coerceAtLeast(1)
                        Surface(
                            shape = CircleShape,
                            color = colors.card,
                        ) {
                            Text(
                                text = "${completedCount.coerceAtLeast(0)} / $target logged today",
                                style = cadenceTabularMetricStyle(
                                    fontFamily = fontFamily,
                                    sizeSp = 13f,
                                    fontScale = fontScale,
                                    weight = FontWeight.SemiBold,
                                ),
                                color = toneSpec.pillContainer,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            // Bottom intentional hold controls
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Primary 3-second hold-to-complete wavy pill
                val primaryBg by animateColorAsState(
                    targetValue = when {
                        completeDone -> colors.emerald
                        isHoldingComplete -> MaterialTheme.colorScheme.primaryContainer
                        else -> colors.card
                    },
                    label = "lockdown_primary_bg",
                )
                val primaryFg = when {
                    completeDone -> colors.onEmerald
                    isHoldingComplete -> MaterialTheme.colorScheme.onPrimaryContainer
                    else -> MaterialTheme.colorScheme.onSurface
                }
                val remainingCompleteSec = ((1f - completeDisplayProgress) * 3f).coerceIn(0f, 3f)
                val remainingCompleteText = String.format(Locale.US, "%.1fs", remainingCompleteSec)

                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = primaryBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(30.dp))
                        .pointerInput(completeDone, isClosing) {
                            if (completeDone || isClosing) return@pointerInput
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                isHoldingComplete = true
                                hapticsEngine.heavyDetent()
                                waitForUpOrCancellation()
                                isHoldingComplete = false
                            }
                        },
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = if (completeDone) {
                                        Icons.Rounded.CheckCircle
                                    } else {
                                        Icons.Rounded.TouchApp
                                    },
                                    contentDescription = null,
                                    tint = primaryFg,
                                    modifier = Modifier.size(22.dp),
                                )
                                AnimatedContent(
                                    targetState = Triple(completeDone, isHoldingComplete, isInterval),
                                    label = "lockdown_hold_label",
                                ) { (done, holding, interval) ->
                                    val label = when {
                                        done -> if (interval) "Logged +1 Glass" else "Completed"
                                        holding -> "Keep holding..."
                                        interval -> "Hold 3s for +1 glass"
                                        else -> "Hold 3s to complete"
                                    }
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = primaryFg,
                                    )
                                }
                            }

                            Text(
                                text = if (completeDone) "Done" else remainingCompleteText,
                                style = cadenceTabularMetricStyle(
                                    fontFamily = fontFamily,
                                    sizeSp = 14f,
                                    fontScale = fontScale,
                                    weight = FontWeight.SemiBold,
                                ),
                                color = if (completeDone) {
                                    colors.lime
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                            )
                        }

                        WavyProgressIndicator(
                            progress = completeDisplayProgress,
                            activeColor = if (completeDone) {
                                colors.lime
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            trackColor = colors.nestedPill,
                            showPercentage = false,
                        )
                    }
                }

                // Secondary intentional 1-second hold to snooze 10m
                val snoozeBg by animateColorAsState(
                    targetValue = if (isHoldingSnooze || snoozeDone) {
                        colors.elevated
                    } else {
                        colors.card
                    },
                    label = "lockdown_snooze_bg",
                )
                val remainingSnoozeSec = ((1f - snoozeDisplayProgress) * 1f).coerceIn(0f, 1f)
                val remainingSnoozeText = String.format(Locale.US, "%.1fs", remainingSnoozeSec)

                Surface(
                    shape = CircleShape,
                    color = snoozeBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .pointerInput(snoozeDone, completeDone, isClosing) {
                            if (snoozeDone || completeDone || isClosing) return@pointerInput
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                isHoldingSnooze = true
                                hapticsEngine.tick()
                                waitForUpOrCancellation()
                                isHoldingSnooze = false
                            }
                        },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                    ) {
                        // Subtle progress fill sweep across muted snooze pill
                        if (snoozeDisplayProgress > 0.005f) {
                            Box(
                                modifier = Modifier.matchParentSize(),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(snoozeDisplayProgress.coerceIn(0f, 1f))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Snooze,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = when {
                                        snoozeDone -> "Snoozed for 10m"
                                        isHoldingSnooze -> "Hold to confirm snooze..."
                                        else -> "Hold 1s to snooze 10m"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            Text(
                                text = if (snoozeDone) "10m" else remainingSnoozeText,
                                style = cadenceTabularMetricStyle(
                                    fontFamily = fontFamily,
                                    sizeSp = 12.5f,
                                    fontScale = fontScale,
                                    weight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}

private fun formatCurrentTime(): String =
    LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm", Locale.US))
