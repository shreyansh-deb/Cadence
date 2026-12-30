package com.cadence.routine

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cadence.routine.feature.migration.InhabitMigrationRepository
import com.cadence.routine.feature.migration.InhabitMigrationScreen
import com.cadence.routine.feature.migration.InhabitMigrationState
import com.cadence.routine.feature.migration.InhabitMigrationViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import com.cadence.routine.core.alarm.AlarmNotificationHelper
import com.cadence.routine.core.alarm.CadenceAlarmService
import com.cadence.routine.core.alarm.FrozenReminderResumer
import com.cadence.routine.core.alarm.QuietWindowEndReceiver
import com.cadence.routine.core.alarm.QuietWindowEvaluator
import com.cadence.routine.core.alarm.ReminderFreezeWatcherService
import com.cadence.routine.core.alarm.TestTriggerConstants
import com.cadence.routine.core.permissions.CadencePermissions
import com.cadence.routine.core.shield.FocusShieldService
import com.cadence.routine.data.local.StrictnessTier
import com.cadence.routine.data.local.entity.QuietAfterWindowPolicy
import com.cadence.routine.data.local.entity.QuietWindowEntity
import com.cadence.routine.feature.lockdown.LockdownActivity
import com.cadence.routine.feature.settings.DeveloperLabActions
import com.cadence.routine.core.designsystem.CadenceTheme
import com.cadence.routine.core.designsystem.LocalCadenceColors
import com.cadence.routine.core.designsystem.LocalCadenceGlassStyle
import com.cadence.routine.core.designsystem.LocalCadenceMotion
import com.cadence.routine.core.designsystem.components.CadenceGlassSurface
import com.cadence.routine.core.designsystem.components.CadenceSnackbarData
import com.cadence.routine.core.designsystem.components.CadenceTab
import com.cadence.routine.core.designsystem.components.ExpressiveSnackbarHost
import com.cadence.routine.core.designsystem.components.FloatingAdaptiveDock
import com.cadence.routine.core.designsystem.components.LocalCadenceHazeState
import com.cadence.routine.core.designsystem.components.tactilePressScale
import com.cadence.routine.core.designsystem.glass.LocalLiquidBackdropCaptureEnabled
import com.cadence.routine.core.designsystem.glass.LocalLiquidBackdropState
import com.cadence.routine.core.designsystem.glass.rememberLiquidBackdropState
import com.cadence.routine.core.rewards.EasterEggDetector
import com.cadence.routine.core.rewards.EasterEggId
import com.cadence.routine.core.rewards.StreakAndRewardsEngine
import com.cadence.routine.core.shield.ShieldBlockDecision
import com.cadence.routine.core.update.GitHubReleaseInfo
import com.cadence.routine.core.update.UpdateUiState
import com.cadence.routine.feature.update.UpdateAvailableSheet
import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.HabitIconKey
import com.cadence.routine.data.local.HabitLogEntity
import com.cadence.routine.data.local.entity.ShieldRuleType
import com.cadence.routine.data.preferences.GlassStyle
import com.cadence.routine.data.preferences.PerformanceMode
import com.cadence.routine.data.preferences.UserPreferences
import com.cadence.routine.di.AppContainer
import com.cadence.routine.feature.onboarding.OnboardingScreen
import com.cadence.routine.feature.onboarding.OnboardingViewModel
import com.cadence.routine.feature.rewards.RewardsSheet
import com.cadence.routine.feature.routines.AddEditHabitSheet
import com.cadence.routine.feature.routines.RoutinesScreen
import com.cadence.routine.feature.settings.SettingsScreen
import com.cadence.routine.feature.shields.ShieldBlockActivity
import com.cadence.routine.feature.shields.ShieldsScreen
import com.cadence.routine.feature.today.TodayCompletionController
import com.cadence.routine.feature.today.TodayScreen
import com.cadence.routine.feature.widget.HydrationGlanceWidget
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

class MainActivity : ComponentActivity() {

    private var requestedTabFromIntent by mutableStateOf<CadenceTab?>(null)
    private var requestedLinkedHabitId by mutableStateOf<Long?>(null)
    private var requestedOpenUpdateSheet by mutableStateOf(false)
    private var requestedSimulatedUpdate by mutableStateOf(false)
    private var intentDispatchNonce by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        consumeNavigationIntent(intent)

        val container = (application as CadenceApplication).container
        var isPrefsReady = false
        splashScreen.setKeepOnScreenCondition { !isPrefsReady }

        setContent {
            val prefs by container.userPreferencesRepository.userPreferencesFlow
                .collectAsStateWithLifecycle(initialValue = null)
            isPrefsReady = prefs != null

            val resolvedPrefs = prefs
            val activity = LocalContext.current as? Activity
            LaunchedEffect(resolvedPrefs?.performanceMode) {
                val mode = resolvedPrefs?.performanceMode ?: return@LaunchedEffect
                activity?.applyPreferredRefreshRate(mode)
            }

            if (resolvedPrefs == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                )
            } else {
                CadenceTheme(
                    themeMode = resolvedPrefs.themeMode,
                    accentPalette = resolvedPrefs.accentPalette,
                    useDynamicColor = resolvedPrefs.useDynamicColor,
                    appFont = resolvedPrefs.appFont,
                    glassStyle = resolvedPrefs.glassStyle,
                    fontScale = resolvedPrefs.fontScale,
                    performanceMode = resolvedPrefs.performanceMode,
                    disableAnimations = resolvedPrefs.disableAnimations,
                ) {
                    CadenceRootApp(
                        preferences = resolvedPrefs,
                        container = container,
                        requestedTabFromIntent = requestedTabFromIntent,
                        requestedLinkedHabitId = requestedLinkedHabitId,
                        requestedOpenUpdateSheet = requestedOpenUpdateSheet,
                        requestedSimulatedUpdate = requestedSimulatedUpdate,
                        intentDispatchNonce = intentDispatchNonce,
                        onClearIntentRoute = {
                            requestedTabFromIntent = null
                            requestedOpenUpdateSheet = false
                            requestedSimulatedUpdate = false
                        },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeNavigationIntent(intent)
    }

    private fun consumeNavigationIntent(intent: Intent?) {
        val rawTab = intent?.getStringExtra(EXTRA_OPEN_TAB)
        val parsedTab = when (rawTab) {
            "TODAY" -> CadenceTab.TODAY
            "ROUTINES" -> CadenceTab.ROUTINES
            "SHIELDS" -> CadenceTab.SHIELDS
            "SETTINGS" -> CadenceTab.SETTINGS
            else -> null
        }
        val habitId = intent?.getLongExtra(EXTRA_LINKED_HABIT_ID, -1L)?.takeIf { it > 0L }
        val openUpdate = intent?.getBooleanExtra(EXTRA_OPEN_UPDATE_SHEET, false) == true
        val simulatedUpdate = intent?.getBooleanExtra(EXTRA_UPDATE_SIMULATED, false) == true
        if (parsedTab != null || habitId != null || openUpdate) {
            requestedTabFromIntent = parsedTab ?: CadenceTab.TODAY
            requestedLinkedHabitId = habitId
            requestedOpenUpdateSheet = openUpdate
            requestedSimulatedUpdate = simulatedUpdate
            intentDispatchNonce++
        }
    }

    companion object {
        const val EXTRA_OPEN_TAB = "extra_open_tab"
        const val EXTRA_LINKED_HABIT_ID = "extra_linked_habit_id"
        const val EXTRA_OPEN_UPDATE_SHEET = "extra_open_update_sheet"
        const val EXTRA_UPDATE_SIMULATED = "extra_update_simulated"
    }
}

@Suppress("DEPRECATION")
private fun Activity.applyPreferredRefreshRate(performanceMode: PerformanceMode) {
    runCatching {
        val activeDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display
        } else {
            windowManager.defaultDisplay
        } ?: return

        val currentMode = activeDisplay.mode
        val targetModeId = if (performanceMode == PerformanceMode.LITE) {
            0
        } else {
            activeDisplay.supportedModes
                .filter {
                    it.physicalWidth == currentMode.physicalWidth &&
                        it.physicalHeight == currentMode.physicalHeight
                }
                .maxByOrNull { it.refreshRate }
                ?.modeId ?: 0
        }

        if (window.attributes.preferredDisplayModeId != targetModeId) {
            window.attributes = window.attributes.apply {
                preferredDisplayModeId = targetModeId
            }
        }
    }
}

@Composable
private fun CadenceRootApp(
    preferences: UserPreferences,
    container: AppContainer,
    requestedTabFromIntent: CadenceTab? = null,
    requestedLinkedHabitId: Long? = null,
    requestedOpenUpdateSheet: Boolean = false,
    requestedSimulatedUpdate: Boolean = false,
    intentDispatchNonce: Int = 0,
    onClearIntentRoute: () -> Unit = {},
) {
    val colors = LocalCadenceColors.current
    val motion = LocalCadenceMotion.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val appContext = context.applicationContext
    val prefsRepo = container.userPreferencesRepository
    val cadenceRepo = container.cadenceRepository
    val alarmScheduler = container.habitAlarmScheduler
    val appsRepo = container.installedAppsRepository
    val shieldController = container.shieldServiceController
    val soundEngine = container.soundEngine
    val hapticsEngine = container.hapticsEngine
    val updateManager = container.appUpdateManager
    val lifecycleOwner = LocalLifecycleOwner.current

    val migrationRepo = remember { InhabitMigrationRepository() }
    val migrationVm: InhabitMigrationViewModel = viewModel(
        factory = remember(appContext, container, migrationRepo) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return InhabitMigrationViewModel(
                        fallbackReleaseUrl = migrationRepo.fallbackReleaseUrl,
                        checkInstalled = { InhabitMigrationRepository.isInhabitInstalled(appContext) },
                        canInstallPackages = { InhabitMigrationRepository.canRequestPackageInstalls(appContext) },
                        fetchLatestRelease = { migrationRepo.fetchLatestInhabitRelease() },
                        downloadApk = { release, onProgress ->
                            migrationRepo.downloadInhabitApk(appContext, release, onProgress)
                        },
                        cleanupPartialDownload = { migrationRepo.cleanupPartialDownload(appContext) },
                        launchInstaller = { apkFile ->
                            runCatching {
                                appContext.startActivity(
                                    InhabitMigrationRepository.buildInstallApkIntent(appContext, apkFile),
                                )
                            }
                        },
                        onAutoPauseCadenceReminders = { paused ->
                            CoroutineScope(Dispatchers.IO).launch {
                                QuietWindowEvaluator.setManualPauseState(
                                    context = appContext,
                                    enabled = paused,
                                    untilEpochMs = 0L,
                                    policy = QuietAfterWindowPolicy.DROP,
                                )
                                if (paused) {
                                    val saved = container.cadenceRepository.observeAllHabits().first()
                                    saved.forEach { container.habitAlarmScheduler.cancelHabit(it.id) }
                                    runCatching { appContext.stopService(Intent(appContext, CadenceAlarmService::class.java)) }
                                    FocusShieldService.stop(appContext)
                                    ReminderFreezeWatcherService.stopWatcherAndClear(appContext)
                                } else {
                                    container.habitAlarmScheduler.rescheduleAllActiveHabits()
                                }
                            }
                        },
                    ) as T
                }
            }
        },
    )
    val migrationState by migrationVm.state.collectAsStateWithLifecycle()
    val migrationRemindersPaused by migrationVm.remindersPaused.collectAsStateWithLifecycle()
    var showMigrationScreen by rememberSaveable {
        mutableStateOf(!InhabitMigrationRepository.isInhabitInstalled(appContext))
    }

    var currentDate by remember { mutableStateOf(LocalDate.now()) }
    var highlightedHabitId by remember { mutableStateOf<Long?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val nowDate = LocalDate.now()
                if (nowDate != currentDate) {
                    currentDate = nowDate
                    scope.launch {
                        alarmScheduler.rescheduleAllActiveHabits()
                        HydrationGlanceWidget.refreshAll(appContext)
                    }
                }
                scope.launch { shieldController.reconcile() }
                scope.launch {
                    prefsRepo.clearExpiredManualPauseIfNeeded()
                    val qState = QuietWindowEndReceiver.reconcileEndBoundarySchedule(appContext)
                    if (!qState.isActive &&
                        FrozenReminderResumer.isRingerNormal(appContext) &&
                        cadenceRepo.getFrozenReminderCount() > 0
                    ) {
                        FrozenReminderResumer.resumeQueuedReminders(appContext)
                    }
                }
                updateManager.recheckInstallPermissionAndAutoLaunch()
                migrationVm.onResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(currentDate) {
        val now = LocalDateTime.now()
        val nextMidnight = currentDate.plusDays(1).atStartOfDay()
        val msUntilMidnight = ChronoUnit.MILLIS.between(now, nextMidnight).coerceAtLeast(1_000L)
        delay(msUntilMidnight + 250L)
        val rolledDate = LocalDate.now()
        if (rolledDate != currentDate) {
            currentDate = rolledDate
            alarmScheduler.rescheduleAllActiveHabits()
            HydrationGlanceWidget.refreshAll(appContext)
        }
    }

    val todayHabitsFlow = remember(currentDate) {
        cadenceRepo.observeTodayHabits(currentDate)
    }
    val todayHabits by todayHabitsFlow
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val allHabits by cadenceRepo.observeAllHabits()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val allLogs by cadenceRepo.observeAllLogs()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val shields by cadenceRepo.observeShields()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val frozenReminders by cadenceRepo.observeFrozenReminders()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val quietWindows by cadenceRepo.observeQuietWindows()
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var quietClockEpochMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(
        quietWindows,
        preferences.manualPauseEnabled,
        preferences.manualPauseUntilEpochMs,
        preferences.manualPausePolicy,
    ) {
        while (true) {
            val nowMs = System.currentTimeMillis()
            quietClockEpochMs = nowMs
            prefsRepo.clearExpiredManualPauseIfNeeded(nowMs)
            val evaluated = QuietWindowEvaluator.evaluate(
                windows = quietWindows,
                manualPauseEnabled = preferences.manualPauseEnabled,
                manualPauseUntilEpochMs = preferences.manualPauseUntilEpochMs,
                manualPausePolicy = preferences.manualPausePolicy,
                nowEpochMs = nowMs,
            )
            val nextWakeMs = when {
                evaluated.endsAtEpochMs > nowMs ->
                    (evaluated.endsAtEpochMs - nowMs + 150L).coerceAtMost(30_000L)
                else -> 30_000L
            }
            delay(nextWakeMs)
        }
    }

    val activeQuietState = remember(
        quietWindows,
        preferences.manualPauseEnabled,
        preferences.manualPauseUntilEpochMs,
        preferences.manualPausePolicy,
        quietClockEpochMs,
    ) {
        QuietWindowEvaluator.evaluate(
            windows = quietWindows,
            manualPauseEnabled = preferences.manualPauseEnabled,
            manualPauseUntilEpochMs = preferences.manualPauseUntilEpochMs,
            manualPausePolicy = preferences.manualPausePolicy,
            nowEpochMs = quietClockEpochMs,
        )
    }
    val todayLogs by remember(currentDate) {
        container.database.cadenceDao().observeLogsForDate(currentDate.toString())
    }.collectAsStateWithLifecycle(initialValue = emptyList<HabitLogEntity>())
    val todayLogsByHabitId = remember(todayLogs) { todayLogs.associateBy { it.habitId } }

    val rewardsSummary = remember(
        allHabits,
        allLogs,
        currentDate,
        preferences.unlockedMilestones,
        preferences.unlockedEasterEggs,
        preferences.shieldKeeperEarned,
    ) {
        StreakAndRewardsEngine.computeSummary(
            habits = allHabits,
            logs = allLogs,
            today = currentDate,
            persistedMilestoneKeys = preferences.unlockedMilestones,
            persistedEasterEggKeys = preferences.unlockedEasterEggs,
            shieldKeeperEarned = preferences.shieldKeeperEarned,
        )
    }

    LaunchedEffect(rewardsSummary.unlockedMilestones) {
        val currentKeys = rewardsSummary.unlockedMilestones.map { it.name }.toSet()
        val missing = currentKeys - preferences.unlockedMilestones
        if (missing.isNotEmpty()) {
            prefsRepo.recordRewardProgress(
                milestoneIds = missing,
                dateKey = currentDate.toString(),
            )
        }
    }

    var selectedTab by rememberSaveable { mutableStateOf(CadenceTab.TODAY) }
    var snackbarData by remember { mutableStateOf<CadenceSnackbarData?>(null) }
    var showHabitSheet by remember { mutableStateOf(false) }
    var editingHabit by remember { mutableStateOf<HabitEntity?>(null) }
    var isChildSheetOpen by remember { mutableStateOf(false) }
    var showRewardsSheet by remember { mutableStateOf(false) }
    var showUpdateSheet by remember { mutableStateOf(false) }
    var activeUpdateRelease by remember { mutableStateOf<GitHubReleaseInfo?>(null) }
    var awaitingManualUpdateFeedback by remember { mutableStateOf(false) }

    val updateUiState by updateManager.uiState.collectAsStateWithLifecycle()
    val pendingUpdateRelease by updateManager.pendingUpdateRelease.collectAsStateWithLifecycle()

    suspend fun evaluateRewardsAfterCompletion(
        habit: HabitEntity,
        newCompletedCount: Int,
        actionCompleted: Boolean,
    ): EasterEggId? {
        val dateKey = currentDate.toString()
        val target = habit.targetCount.coerceAtLeast(1)
        val isNowDone = if (habit.resolvedFrequency() == FrequencyType.INTERVAL) {
            actionCompleted || newCompletedCount >= target
        } else {
            actionCompleted
        }
        val syntheticLog = HabitLogEntity(
            habitId = habit.id,
            dateKey = dateKey,
            completedCount = newCompletedCount,
            isCompleted = isNowDone,
        )
        val updatedLogs = allLogs.filterNot { it.habitId == habit.id && it.dateKey == dateKey } + syntheticLog
        val postSummary = StreakAndRewardsEngine.computeSummary(
            habits = allHabits,
            logs = updatedLogs,
            today = currentDate,
            persistedMilestoneKeys = preferences.unlockedMilestones,
            persistedEasterEggKeys = preferences.unlockedEasterEggs,
            shieldKeeperEarned = preferences.shieldKeeperEarned,
        )
        val updatedTodayHabits = todayHabits.map { item ->
            if (item.habit.id == habit.id) {
                item.copy(completedCount = newCompletedCount, isCompleted = isNowDone)
            } else {
                item
            }
        }
        val alreadyPoppedToday = preferences.easterEggDailyKeys.mapNotNull { entry ->
            val parts = entry.split("@")
            if (parts.size == 2 && parts[1] == dateKey) {
                runCatching { EasterEggId.valueOf(parts[0]) }.getOrNull()
            } else {
                null
            }
        }.toSet()
        val snoozedToday = "${habit.id}@$dateKey" in preferences.snoozedHabitTodayKeys
        val eggResult = if (isNowDone || habit.resolvedFrequency() == FrequencyType.INTERVAL) {
            EasterEggDetector.detectOnAction(
                completedHabit = habit,
                newCompletedCount = newCompletedCount,
                todayHabitsAfterAction = updatedTodayHabits,
                habitStreakAfterAction = postSummary.perHabitStreaks[habit.id] ?: 0,
                nowDateTime = LocalDateTime.now(),
                alreadyPoppedToday = alreadyPoppedToday,
                snoozedToday = snoozedToday,
            )
        } else {
            null
        }
        val shieldUnlockEarned = isNowDone && shields.any {
            it.isActive && it.ruleType == ShieldRuleType.HABIT_GATED && it.linkedHabitId == habit.id
        }
        prefsRepo.recordRewardProgress(
            milestoneIds = postSummary.unlockedMilestones.map { it.name }.toSet(),
            easterEggIds = eggResult?.newlyTriggeredEggs?.map { it.name }?.toSet().orEmpty(),
            dateKey = dateKey,
            markShieldKeeper = shieldUnlockEarned,
        )
        return eggResult?.primaryToastEgg
    }

    LaunchedEffect(intentDispatchNonce) {
        val targetTab = requestedTabFromIntent
        val openUpdate = requestedOpenUpdateSheet
        val simulated = requestedSimulatedUpdate
        if (targetTab == null && !openUpdate) return@LaunchedEffect

        if (targetTab != null) {
            selectedTab = targetTab
        }
        highlightedHabitId = requestedLinkedHabitId
        val linkedId = requestedLinkedHabitId
        if (linkedId != null && linkedId > 0L) {
            val matched = allHabits.firstOrNull { it.id == linkedId }
            if (matched != null) {
                snackbarData = CadenceSnackbarData(
                    message = "Complete ${matched.title} to unlock shielded apps",
                    icon = Icons.Rounded.Check,
                )
            }
        }
        if (openUpdate) {
            if (simulated) {
                activeUpdateRelease = updateManager.openSimulatedUpdateSheet()
                showUpdateSheet = true
            } else {
                showMigrationScreen = true
                migrationVm.refreshRelease()
            }
        }
        onClearIntentRoute()
    }

    LaunchedEffect(preferences.onboardingCompleted) {
        if (!preferences.onboardingCompleted) {
            isChildSheetOpen = false
            showHabitSheet = false
            showRewardsSheet = false
            showUpdateSheet = false
        }
    }

    LaunchedEffect(updateUiState) {
        when (val state = updateUiState) {
            is UpdateUiState.Error -> {
                if (awaitingManualUpdateFeedback && !showUpdateSheet) {
                    awaitingManualUpdateFeedback = false
                    snackbarData = CadenceSnackbarData(
                        message = state.message,
                        icon = Icons.Rounded.NotificationsActive,
                    )
                }
            }

            else -> Unit
        }
    }

    val isAnySheetOpen = showHabitSheet || isChildSheetOpen || showRewardsSheet || showUpdateSheet
    val backgroundBlurRadius by animateDpAsState(
        targetValue = if (
            isAnySheetOpen &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            preferences.performanceMode != PerformanceMode.LITE
        ) {
            14.dp
        } else {
            0.dp
        },
        animationSpec = tween(durationMillis = if (preferences.disableAnimations) 0 else 200),
        label = "sheet_backdrop_blur",
    )
    val rootBlurModifier = if (backgroundBlurRadius > 0.dp) {
        Modifier.blur(
            radius = backgroundBlurRadius,
            edgeTreatment = BlurredEdgeTreatment.Rectangle,
        )
    } else {
        Modifier
    }

    // Hoist per-tab scroll states so returning to a tab restores scroll cleanly with zero jump
    val todayListState = rememberLazyListState()
    val routinesListState = rememberLazyListState()
    val shieldsListState = rememberLazyListState()
    val settingsListState = rememberLazyListState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas),
    ) {
        AnimatedContent(
            targetState = preferences.onboardingCompleted,
            modifier = Modifier
                .fillMaxSize()
                .then(rootBlurModifier),
            transitionSpec = {
                if (!motion.themeMorphEnabled) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    (
                        fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                            scaleIn(
                                initialScale = 0.96f,
                                animationSpec = tween(220, easing = FastOutSlowInEasing),
                            )
                        ) togetherWith fadeOut(tween(150, easing = LinearOutSlowInEasing))
                }
            },
            label = "onboarding_root_transition",
        ) { onboarded ->
            if (!onboarded) {
                val onboardingViewModel: OnboardingViewModel = viewModel(
                    factory = OnboardingViewModel.factory(container),
                )
                OnboardingScreen(
                    preferences = preferences,
                    viewModel = onboardingViewModel,
                    soundEngine = soundEngine,
                    hapticsEngine = hapticsEngine,
                    onSelectTheme = { mode ->
                        scope.launch { prefsRepo.setThemeMode(mode) }
                    },
                    onSkipOnboarding = {
                        selectedTab = CadenceTab.TODAY
                        scope.launch {
                            prefsRepo.completeOnboarding(showHydrationSpotlight = false)
                        }
                    },
                    onCompleteOnboarding = { showSpotlight ->
                        selectedTab = CadenceTab.TODAY
                        scope.launch {
                            prefsRepo.completeOnboarding(showHydrationSpotlight = showSpotlight)
                            HydrationGlanceWidget.refreshAll(appContext)
                        }
                    },
                )
            } else {
                val hazeState = remember { HazeState() }
                val liquidBackdropState = rememberLiquidBackdropState()
                CompositionLocalProvider(
                    LocalCadenceHazeState provides hazeState,
                    LocalLiquidBackdropState provides liquidBackdropState,
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AnimatedContent(
                            targetState = selectedTab,
                            transitionSpec = {
                                if (!motion.themeMorphEnabled) {
                                    EnterTransition.None togetherWith ExitTransition.None
                                } else {
                                    val direction = if (targetState.ordinal > initialState.ordinal) 1 else -1
                                    val enter = fadeIn(tween(170, easing = FastOutSlowInEasing)) +
                                        slideInHorizontally(tween(200, easing = FastOutSlowInEasing)) {
                                            (it * 0.05f * direction).toInt()
                                        } +
                                        scaleIn(
                                            initialScale = 0.975f,
                                            animationSpec = tween(200, easing = FastOutSlowInEasing),
                                        )
                                    val exit = fadeOut(tween(110, easing = LinearOutSlowInEasing)) +
                                        slideOutHorizontally(tween(140, easing = FastOutSlowInEasing)) {
                                            (-it * 0.03f * direction).toInt()
                                        }
                                    enter togetherWith exit
                                }
                            },
                            label = "tab_shared_axis",
                        ) { tab ->
                            CompositionLocalProvider(
                                LocalLiquidBackdropCaptureEnabled provides (tab == selectedTab),
                            ) {
                            when (tab) {
                                CadenceTab.TODAY -> TodayScreen(
                                    themeMode = preferences.themeMode,
                                    todayHabits = todayHabits,
                                    totalSavedHabitsCount = allHabits.size,
                                    hydrationUnitMl = preferences.hydrationUnitMl,
                                    currentDate = currentDate,
                                    showHydrationSpotlight = preferences.hydrationSpotlightVisible,
                                    highlightedHabitId = highlightedHabitId,
                                    onDismissHydrationSpotlight = {
                                        scope.launch { prefsRepo.setHydrationSpotlightVisible(false) }
                                    },
                                    soundEngine = soundEngine,
                                    rewardsSummary = rewardsSummary,
                                    activeQuietState = activeQuietState,
                                    heldRemindersCount = frozenReminders.size,
                                    onResumeManualPause = {
                                        scope.launch {
                                            QuietWindowEvaluator.setManualPauseState(
                                                context = appContext,
                                                enabled = false,
                                                policy = preferences.resolvedManualPausePolicy(),
                                            )
                                            snackbarData = CadenceSnackbarData(
                                                message = "Reminders resumed",
                                                icon = Icons.Rounded.NotificationsActive,
                                            )
                                        }
                                    },
                                    onOpenRewards = { showRewardsSheet = true },
                                    showMigrationBanner = !showMigrationScreen,
                                    isInhabitInstalled = migrationState is InhabitMigrationState.Installed,
                                    onOpenMigration = {
                                        showMigrationScreen = true
                                        migrationVm.refreshRelease()
                                    },
                                    listState = todayListState,
                                    onCycleTheme = {
                                        scope.launch { prefsRepo.cycleThemeMode() }
                                    },
                                    onIncrementIntervalHabit = { habit ->
                                        scope.launch {
                                            AlarmNotificationHelper.cancelNotification(appContext, habit.id)
                                            CadenceAlarmService.stop(appContext)
                                            val (prevCount, newCount) = cadenceRepo.incrementIntervalHabit(habit, date = currentDate)
                                            if (newCount >= habit.targetCount.coerceAtLeast(1)) {
                                                cadenceRepo.removeFrozenReminder(habit.id)
                                                FrozenReminderResumer.stopWatcherIfQueueEmpty(appContext)
                                            }
                                            alarmScheduler.scheduleHabit(habit)
                                            HydrationGlanceWidget.refreshAll(appContext)
                                            if (preferences.hydrationSpotlightVisible) {
                                                prefsRepo.setHydrationSpotlightVisible(false)
                                            }
                                            val poppedEgg = evaluateRewardsAfterCompletion(
                                                habit = habit,
                                                newCompletedCount = newCount,
                                                actionCompleted = newCount >= habit.targetCount.coerceAtLeast(1),
                                            )
                                            if (poppedEgg != null) {
                                                soundEngine.playHabitComplete()
                                                snackbarData = CadenceSnackbarData(
                                                    message = "${poppedEgg.snackbarTitle} — ${poppedEgg.wittyMessage}",
                                                    icon = Icons.Rounded.EmojiEvents,
                                                )
                                            } else {
                                                val unitMl = preferences.hydrationUnitMl
                                                val isWater = habit.resolvedIconKey() == HabitIconKey.WATER
                                                val msg = if (isWater) {
                                                    "Logged +$unitMl ml hydration (${newCount * unitMl} ml)"
                                                } else {
                                                    "${habit.title}: $newCount/${habit.targetCount}"
                                                }
                                                snackbarData = CadenceSnackbarData(
                                                    message = msg,
                                                    actionLabel = "Undo",
                                                    icon = Icons.Rounded.WaterDrop,
                                                    onAction = {
                                                        scope.launch {
                                                            cadenceRepo.setHabitLogState(
                                                                habitId = habit.id,
                                                                completedCount = prevCount,
                                                                isCompleted = prevCount >= habit.targetCount.coerceAtLeast(1),
                                                                date = currentDate,
                                                            )
                                                            alarmScheduler.scheduleHabit(habit)
                                                            HydrationGlanceWidget.refreshAll(appContext)
                                                            soundEngine.playUndoOrDelete()
                                                        }
                                                    },
                                                )
                                            }
                                        }
                                    },
                                    onDecrementIntervalHabit = { habit ->
                                        scope.launch {
                                            val (prevCount, newCount) = cadenceRepo.incrementIntervalHabit(habit, delta = -1, date = currentDate)
                                            if (prevCount != newCount) {
                                                alarmScheduler.scheduleHabit(habit)
                                                HydrationGlanceWidget.refreshAll(appContext)
                                                val unitMl = preferences.hydrationUnitMl
                                                val isWater = habit.resolvedIconKey() == HabitIconKey.WATER
                                                val msg = if (isWater) {
                                                    "Removed $unitMl ml hydration (${newCount * unitMl} ml)"
                                                } else {
                                                    "${habit.title}: $newCount/${habit.targetCount}"
                                                }
                                                snackbarData = CadenceSnackbarData(
                                                    message = msg,
                                                    actionLabel = "Undo",
                                                    icon = Icons.Rounded.WaterDrop,
                                                    onAction = {
                                                        scope.launch {
                                                            cadenceRepo.setHabitLogState(
                                                                habitId = habit.id,
                                                                completedCount = prevCount,
                                                                isCompleted = prevCount >= habit.targetCount.coerceAtLeast(1),
                                                                date = currentDate,
                                                            )
                                                            alarmScheduler.scheduleHabit(habit)
                                                            HydrationGlanceWidget.refreshAll(appContext)
                                                            soundEngine.playHydrationDroplet()
                                                        }
                                                    },
                                                )
                                            }
                                        }
                                    },
                                    onResetIntervalHabit = { habit ->
                                        val prevCount = todayHabits
                                            .firstOrNull { it.habit.id == habit.id }
                                            ?.completedCount ?: 0
                                        if (prevCount > 0) {
                                            scope.launch {
                                                cadenceRepo.setHabitLogState(
                                                    habitId = habit.id,
                                                    completedCount = 0,
                                                    isCompleted = false,
                                                    date = currentDate,
                                                )
                                                alarmScheduler.scheduleHabit(habit)
                                                HydrationGlanceWidget.refreshAll(appContext)
                                                snackbarData = CadenceSnackbarData(
                                                    message = "Reset ${habit.title}",
                                                    actionLabel = "Undo",
                                                    icon = Icons.Rounded.Refresh,
                                                    onAction = {
                                                        scope.launch {
                                                            cadenceRepo.setHabitLogState(
                                                                habitId = habit.id,
                                                                completedCount = prevCount,
                                                                isCompleted = prevCount >= habit.targetCount.coerceAtLeast(1),
                                                                date = currentDate,
                                                            )
                                                            alarmScheduler.scheduleHabit(habit)
                                                            HydrationGlanceWidget.refreshAll(appContext)
                                                            soundEngine.playSoftTap()
                                                        }
                                                    },
                                                )
                                            }
                                        }
                                    },
                                    onSetHabitCompleted = { habitWithLog, targetCompleted ->
                                        scope.launch {
                                            val nowCompleted = TodayCompletionController.setHabitCompleted(
                                                habit = habitWithLog.habit,
                                                completed = targetCompleted,
                                                date = currentDate,
                                                cadenceRepository = cadenceRepo,
                                                habitAlarmScheduler = alarmScheduler,
                                                cancelNotification = { id ->
                                                    AlarmNotificationHelper.cancelNotification(appContext, id)
                                                },
                                                stopAlarmService = {
                                                    CadenceAlarmService.stop(appContext)
                                                },
                                                stopWatcherIfEmpty = {
                                                    FrozenReminderResumer.stopWatcherIfQueueEmpty(appContext)
                                                },
                                            )
                                            if (highlightedHabitId == habitWithLog.habit.id) {
                                                highlightedHabitId = null
                                            }
                                            if (nowCompleted) {
                                                val poppedEgg = evaluateRewardsAfterCompletion(
                                                    habit = habitWithLog.habit,
                                                    newCompletedCount = habitWithLog.habit.targetCount.coerceAtLeast(1),
                                                    actionCompleted = true,
                                                )
                                                if (poppedEgg != null) {
                                                    soundEngine.playHabitComplete()
                                                    snackbarData = CadenceSnackbarData(
                                                        message = "${poppedEgg.snackbarTitle} — ${poppedEgg.wittyMessage}",
                                                        icon = Icons.Rounded.EmojiEvents,
                                                    )
                                                } else {
                                                    snackbarData = CadenceSnackbarData(
                                                        message = "Completed ${habitWithLog.habit.title}",
                                                        actionLabel = "Undo",
                                                        icon = Icons.Rounded.Check,
                                                        onAction = {
                                                            scope.launch {
                                                                TodayCompletionController.setHabitCompleted(
                                                                    habit = habitWithLog.habit,
                                                                    completed = false,
                                                                    date = currentDate,
                                                                    cadenceRepository = cadenceRepo,
                                                                    habitAlarmScheduler = alarmScheduler,
                                                                )
                                                                soundEngine.playUndoOrDelete()
                                                            }
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    onAddHabitClick = {
                                        editingHabit = null
                                        showHabitSheet = true
                                    },
                                    onSeedStarterRoutine = {
                                        scope.launch {
                                            cadenceRepo.seedStarterRoutineIfEmpty()
                                            alarmScheduler.rescheduleAllActiveHabits()
                                            HydrationGlanceWidget.refreshAll(appContext)
                                        }
                                    },
                                    onShowSnackbar = { snackbar -> snackbarData = snackbar },
                                )

                                CadenceTab.ROUTINES -> RoutinesScreen(
                                    habits = allHabits,
                                    soundEngine = soundEngine,
                                    listState = routinesListState,
                                    onAddHabit = {
                                        editingHabit = null
                                        showHabitSheet = true
                                    },
                                    onEditHabit = { habit ->
                                        editingHabit = habit
                                        showHabitSheet = true
                                    },
                                    onToggleHabitActive = { habit, active ->
                                        scope.launch {
                                            cadenceRepo.setHabitActive(habit.id, active)
                                            if (active) {
                                                alarmScheduler.scheduleHabit(habit.copy(isActive = true))
                                            } else {
                                                alarmScheduler.cancelHabit(habit.id)
                                                AlarmNotificationHelper.cancelNotification(appContext, habit.id)
                                            }
                                            HydrationGlanceWidget.refreshAll(appContext)
                                        }
                                    },
                                    onDeleteHabit = { habit ->
                                        scope.launch {
                                            cadenceRepo.deleteHabit(habit.id)
                                            alarmScheduler.cancelHabit(habit.id)
                                            AlarmNotificationHelper.cancelNotification(appContext, habit.id)
                                            snackbarData = CadenceSnackbarData(
                                                message = "Removed ${habit.title}",
                                                actionLabel = "Undo",
                                                icon = Icons.Rounded.DeleteOutline,
                                                onAction = {
                                                    scope.launch {
                                                        val restoredId = cadenceRepo.saveHabit(habit.copy(id = 0L))
                                                        alarmScheduler.scheduleHabit(habit.copy(id = restoredId))
                                                        soundEngine.playSoftTap()
                                                    }
                                                },
                                            )
                                        }
                                    },
                                    onSeedStarterRoutine = {
                                        scope.launch {
                                            cadenceRepo.seedStarterRoutineIfEmpty()
                                            alarmScheduler.rescheduleAllActiveHabits()
                                            HydrationGlanceWidget.refreshAll(appContext)
                                        }
                                    },
                                    onShowSnackbar = { snackbar -> snackbarData = snackbar },
                                )

                                CadenceTab.SHIELDS -> ShieldsScreen(
                                    rules = shields,
                                    habits = allHabits,
                                    todayLogsByHabitId = todayLogsByHabitId,
                                    installedAppsRepository = appsRepo,
                                    soundEngine = soundEngine,
                                    shieldsIntroDismissed = preferences.shieldsIntroDismissed,
                                    onSetShieldsIntroDismissed = { dismissed ->
                                        scope.launch { prefsRepo.setShieldsIntroDismissed(dismissed) }
                                    },
                                    listState = shieldsListState,
                                    onSheetVisibilityChanged = { isChildSheetOpen = it },
                                    onToggleRule = { rule, active ->
                                        scope.launch {
                                            cadenceRepo.setShieldActive(rule.id, active)
                                            shieldController.reconcile()
                                        }
                                    },
                                    onSaveRule = { rule ->
                                        scope.launch {
                                            cadenceRepo.saveShield(rule)
                                            shieldController.reconcile()
                                            snackbarData = CadenceSnackbarData(
                                                message = "Saved ${rule.title}",
                                                icon = Icons.Rounded.Check,
                                            )
                                        }
                                    },
                                    onDeleteRule = { rule ->
                                        scope.launch {
                                            cadenceRepo.deleteShield(rule.id)
                                            shieldController.reconcile()
                                            snackbarData = CadenceSnackbarData(
                                                message = "Removed ${rule.title}",
                                                actionLabel = "Undo",
                                                icon = Icons.Rounded.DeleteOutline,
                                                onAction = {
                                                    scope.launch {
                                                        cadenceRepo.saveShield(rule.copy(id = 0L))
                                                        shieldController.reconcile()
                                                        soundEngine.playSoftTap()
                                                    }
                                                },
                                            )
                                        }
                                    },
                                    onSeedStarterShields = {
                                        scope.launch {
                                            cadenceRepo.seedStarterShieldsIfEmpty()
                                            shieldController.reconcile()
                                        }
                                    },
                                    onReconcileService = {
                                        scope.launch { shieldController.reconcile() }
                                    },
                                    onPreviewRule = { rule ->
                                        val firstPkg = rule.blockedPackages().firstOrNull().orEmpty()
                                        val appLabel = if (firstPkg.isNotBlank()) {
                                            appsRepo.getAppLabel(firstPkg)
                                        } else {
                                            "Sample App"
                                        }
                                        val linkedTitle = rule.linkedHabitId
                                            ?.let { id -> allHabits.firstOrNull { it.id == id }?.title }
                                        val reason = when (rule.ruleType) {
                                            ShieldRuleType.SCHEDULED ->
                                                "${rule.title} active until ${HabitEntity.formatMinutes(rule.endTimeMinutes)}"
                                            ShieldRuleType.DAILY_LIMIT ->
                                                "${rule.dailyLimitMinutes}m daily limit reached"
                                            ShieldRuleType.HABIT_GATED ->
                                                "Complete ${linkedTitle ?: "Linked Habit"} to unlock"
                                        }
                                        val decision = ShieldBlockDecision(
                                            ruleId = rule.id,
                                            ruleTitle = rule.title,
                                            ruleType = rule.ruleType,
                                            blockedPackage = firstPkg,
                                            reasonSubtitle = reason,
                                            linkedHabitId = rule.linkedHabitId,
                                            linkedHabitTitle = linkedTitle,
                                            gracePassesRemainingToday = rule.remainingGracePassesToday(currentDate.toString()),
                                        )
                                        context.startActivity(
                                            ShieldBlockActivity.createIntent(
                                                context = context,
                                                decision = decision,
                                                appLabel = appLabel,
                                                isPreview = true,
                                            ),
                                        )
                                    },
                                    onShowSnackbar = { snackbar -> snackbarData = snackbar },
                                )

                                CadenceTab.SETTINGS -> SettingsScreen(
                                    preferences = preferences,
                                    soundEngine = soundEngine,
                                    hapticsEngine = hapticsEngine,
                                    rewardsSummary = rewardsSummary,
                                    updateUiState = updateUiState,
                                    pendingUpdateRelease = pendingUpdateRelease,
                                    canInstallPackages = updateManager.canRequestPackageInstalls(),
                                    onOpenRewards = { showRewardsSheet = true },
                                    listState = settingsListState,
                                    onSheetVisibilityChanged = { isChildSheetOpen = it },
                                    onCycleTheme = {
                                        scope.launch { prefsRepo.cycleThemeMode() }
                                    },
                                    onSelectThemeMode = { mode ->
                                        scope.launch { prefsRepo.setThemeMode(mode) }
                                    },
                                    onSelectAccentPalette = { palette ->
                                        scope.launch { prefsRepo.setAccentPalette(palette) }
                                    },
                                    onToggleDynamicColor = { enabled ->
                                        scope.launch { prefsRepo.setUseDynamicColor(enabled) }
                                    },
                                    onSelectAppFont = { font ->
                                        scope.launch { prefsRepo.setAppFont(font) }
                                    },
                                    onSelectGlassStyle = { style ->
                                        scope.launch { prefsRepo.setGlassStyle(style) }
                                    },
                                    onCycleGlassStyle = {
                                        scope.launch { prefsRepo.cycleGlassStyle() }
                                    },
                                    onSelectDockStyle = { style ->
                                        scope.launch { prefsRepo.setDockStyle(style) }
                                    },
                                    onChangeDockScale = { scale ->
                                        scope.launch { prefsRepo.setDockScale(scale) }
                                    },
                                    onChangeFontScale = { scale ->
                                        scope.launch { prefsRepo.setFontScale(scale) }
                                    },
                                    onToggleSound = { enabled ->
                                        scope.launch { prefsRepo.setSoundEnabled(enabled) }
                                    },
                                    onChangeSoundVolume = { vol ->
                                        soundEngine.soundVolume = vol
                                        scope.launch { prefsRepo.setSoundVolume(vol) }
                                    },
                                    onSelectSoundProfile = { profile ->
                                        scope.launch { prefsRepo.setSoundProfile(profile) }
                                    },
                                    onToggleHaptics = { enabled ->
                                        scope.launch { prefsRepo.setHapticsEnabled(enabled) }
                                    },
                                    onToggleRespectRingerMode = { enabled ->
                                        scope.launch {
                                            prefsRepo.setRespectRingerMode(enabled)
                                            if (!enabled && cadenceRepo.getFrozenReminderCount() > 0) {
                                                FrozenReminderResumer.resumeQueuedReminders(appContext, bypassRingerCheck = true)
                                            }
                                        }
                                    },
                                    frozenQueueCount = frozenReminders.size,
                                    quietWindows = quietWindows,
                                    activeQuietState = activeQuietState,
                                    onToggleManualPauseQuick = {
                                        scope.launch {
                                            val nextEnabled = !preferences.manualPauseEnabled
                                            val policy = preferences.resolvedManualPausePolicy()
                                            QuietWindowEvaluator.setManualPauseState(
                                                context = appContext,
                                                enabled = nextEnabled,
                                                untilEpochMs = 0L,
                                                policy = policy,
                                            )
                                            snackbarData = CadenceSnackbarData(
                                                message = if (nextEnabled) {
                                                    "Reminders paused (${policy.label})"
                                                } else {
                                                    "Reminders resumed"
                                                },
                                                icon = Icons.Rounded.NotificationsActive,
                                            )
                                        }
                                    },
                                    onApplyManualPause = { untilMs, policy ->
                                        scope.launch {
                                            QuietWindowEvaluator.setManualPauseState(
                                                context = appContext,
                                                enabled = true,
                                                untilEpochMs = untilMs,
                                                policy = policy,
                                            )
                                            val untilDesc = if (untilMs > 0L) {
                                                "until ${QuietWindowEvaluator.formatEpochTime(untilMs)}"
                                            } else {
                                                "until turned off"
                                            }
                                            snackbarData = CadenceSnackbarData(
                                                message = "Paused $untilDesc (${policy.label})",
                                                icon = Icons.Rounded.NotificationsActive,
                                            )
                                        }
                                    },
                                    onResumeManualPauseNow = {
                                        scope.launch {
                                            QuietWindowEvaluator.setManualPauseState(
                                                context = appContext,
                                                enabled = false,
                                                policy = preferences.resolvedManualPausePolicy(),
                                            )
                                            snackbarData = CadenceSnackbarData(
                                                message = "Reminders resumed",
                                                icon = Icons.Rounded.NotificationsActive,
                                            )
                                        }
                                    },
                                    onToggleQuietWindow = { windowId, enabled ->
                                        scope.launch {
                                            cadenceRepo.setQuietWindowEnabled(windowId, enabled)
                                            val nextState = QuietWindowEndReceiver.reconcileEndBoundarySchedule(appContext)
                                            if (!enabled && !nextState.isActive && cadenceRepo.getFrozenReminderCount() > 0) {
                                                FrozenReminderResumer.resumeQueuedReminders(appContext)
                                            }
                                        }
                                    },
                                    onSaveQuietWindow = { window ->
                                        scope.launch {
                                            cadenceRepo.saveQuietWindow(window)
                                            QuietWindowEndReceiver.reconcileEndBoundarySchedule(appContext)
                                            snackbarData = CadenceSnackbarData(
                                                message = "Saved ${window.name} schedule",
                                                icon = Icons.Rounded.Check,
                                            )
                                        }
                                    },
                                    onDeleteQuietWindow = { windowId ->
                                        scope.launch {
                                            cadenceRepo.deleteQuietWindow(windowId)
                                            val nextState = QuietWindowEndReceiver.reconcileEndBoundarySchedule(appContext)
                                            if (!nextState.isActive && cadenceRepo.getFrozenReminderCount() > 0) {
                                                FrozenReminderResumer.resumeQueuedReminders(appContext)
                                            }
                                            snackbarData = CadenceSnackbarData(
                                                message = "Removed schedule",
                                                icon = Icons.Rounded.DeleteOutline,
                                            )
                                        }
                                    },
                                    onSelectPerformanceMode = { mode ->
                                        scope.launch { prefsRepo.setPerformanceMode(mode) }
                                    },
                                    onToggleDisableAnimations = { disabled ->
                                        scope.launch { prefsRepo.setDisableAnimations(disabled) }
                                    },
                                    onToggleAutoUpdateNotifications = { enabled ->
                                        scope.launch { prefsRepo.setAutoUpdateNotificationsEnabled(enabled) }
                                    },
                                    onCheckUpdatesNow = {
                                        showMigrationScreen = true
                                        migrationVm.refreshRelease()
                                    },
                                    onOpenUpdateSheet = {
                                        showMigrationScreen = true
                                        migrationVm.refreshRelease()
                                    },
                                    onSimulateUpdateSheet = {
                                        activeUpdateRelease = updateManager.openSimulatedUpdateSheet()
                                        showUpdateSheet = true
                                    },
                                    onTriggerUpdateNotification = {
                                        val posted = updateManager.triggerTestUpdateNotification()
                                        snackbarData = CadenceSnackbarData(
                                            message = if (posted) {
                                                "Update notification posted — tap it to open the update sheet"
                                            } else {
                                                "Allow Notifications to test update alerts"
                                            },
                                            icon = Icons.Rounded.NotificationsActive,
                                        )
                                    },
                                    developerLabActions = DeveloperLabActions(
                                        onTriggerLockdownNow = {
                                            scope.launch {
                                                val habit = TestTriggerConstants.syntheticHabit(StrictnessTier.LOCKDOWN)
                                                val shouldFreeze = preferences.respectRingerMode &&
                                                    FrozenReminderResumer.isDeviceSilenced(appContext) &&
                                                    !preferences.forceBypassFreeze
                                                if (shouldFreeze) {
                                                    val count = ReminderFreezeWatcherService.enqueueAndWatch(
                                                        context = appContext,
                                                        habit = habit,
                                                        strictness = StrictnessTier.LOCKDOWN,
                                                        isTestTrigger = true,
                                                    )
                                                    snackbarData = CadenceSnackbarData(
                                                        message = "Lockdown frozen while muted ($count queued) — switch to Ringing or enable Force Bypass Freeze",
                                                        icon = Icons.Rounded.Lock,
                                                    )
                                                } else {
                                                    val started = runCatching {
                                                        ContextCompat.startForegroundService(
                                                            appContext,
                                                            CadenceAlarmService.startIntent(
                                                                context = appContext,
                                                                habit = habit,
                                                                isLockdown = true,
                                                                isTestTrigger = true,
                                                            ),
                                                        )
                                                    }.isSuccess
                                                    if (!started || !CadencePermissions.hasOverlayPermission(appContext)) {
                                                        runCatching {
                                                            context.startActivity(
                                                                LockdownActivity.createIntent(
                                                                    context = context,
                                                                    habitId = TestTriggerConstants.TEST_HABIT_ID,
                                                                    isTestTrigger = true,
                                                                    title = habit.title,
                                                                    subtitle = habit.subtitle,
                                                                    colorTone = habit.colorTone,
                                                                    strictness = StrictnessTier.LOCKDOWN.name,
                                                                    frequencyType = habit.frequencyType,
                                                                ),
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        },
                                        onTriggerLockdownDelayed = {
                                            scope.launch {
                                                val habit = TestTriggerConstants.syntheticHabit(StrictnessTier.LOCKDOWN)
                                                alarmScheduler.scheduleTestTrigger(
                                                    habitId = TestTriggerConstants.TEST_HABIT_ID,
                                                    delaySeconds = 3,
                                                    overrideStrictness = StrictnessTier.LOCKDOWN,
                                                    fallbackHabit = habit,
                                                )
                                                val willFreeze = preferences.respectRingerMode &&
                                                    FrozenReminderResumer.isDeviceSilenced(appContext) &&
                                                    !preferences.forceBypassFreeze
                                                snackbarData = CadenceSnackbarData(
                                                    message = if (willFreeze) {
                                                        "Lockdown fires in 3s and will freeze (phone muted)"
                                                    } else {
                                                        "Lockdown triggers in 3s — try switching apps"
                                                    },
                                                    icon = Icons.Rounded.Timer,
                                                )
                                            }
                                        },
                                        onTriggerAlarmNow = {
                                            scope.launch {
                                                val habit = TestTriggerConstants.syntheticHabit(StrictnessTier.ALARM)
                                                val shouldFreeze = preferences.respectRingerMode &&
                                                    FrozenReminderResumer.isDeviceSilenced(appContext) &&
                                                    !preferences.forceBypassFreeze
                                                if (shouldFreeze) {
                                                    val count = ReminderFreezeWatcherService.enqueueAndWatch(
                                                        context = appContext,
                                                        habit = habit,
                                                        strictness = StrictnessTier.ALARM,
                                                        isTestTrigger = true,
                                                    )
                                                    snackbarData = CadenceSnackbarData(
                                                        message = "Alarm frozen while muted ($count queued) — switch to Ringing to auto-resume",
                                                        icon = Icons.Rounded.Alarm,
                                                    )
                                                } else {
                                                    val started = runCatching {
                                                        ContextCompat.startForegroundService(
                                                            appContext,
                                                            CadenceAlarmService.startIntent(
                                                                context = appContext,
                                                                habit = habit,
                                                                isLockdown = false,
                                                                isTestTrigger = true,
                                                            ),
                                                        )
                                                    }.isSuccess
                                                    snackbarData = CadenceSnackbarData(
                                                        message = if (started) {
                                                            "Alarm started — use notification Done or Snooze"
                                                        } else {
                                                            "Grant Notifications & Alarm access to run Alarm test"
                                                        },
                                                        icon = Icons.Rounded.Alarm,
                                                    )
                                                }
                                            }
                                        },
                                        onTriggerAlarmDelayed = {
                                            scope.launch {
                                                val habit = TestTriggerConstants.syntheticHabit(StrictnessTier.ALARM)
                                                alarmScheduler.scheduleTestTrigger(
                                                    habitId = TestTriggerConstants.TEST_HABIT_ID,
                                                    delaySeconds = 3,
                                                    overrideStrictness = StrictnessTier.ALARM,
                                                    fallbackHabit = habit,
                                                )
                                                val willFreeze = preferences.respectRingerMode &&
                                                    FrozenReminderResumer.isDeviceSilenced(appContext) &&
                                                    !preferences.forceBypassFreeze
                                                snackbarData = CadenceSnackbarData(
                                                    message = if (willFreeze) {
                                                        "Alarm fires in 3s and will freeze (phone muted)"
                                                    } else {
                                                        "Alarm scheduled to fire in 3s"
                                                    },
                                                    icon = Icons.Rounded.Timer,
                                                )
                                            }
                                        },
                                        onTriggerGentleNow = {
                                            scope.launch {
                                                val habit = TestTriggerConstants.syntheticHabit(StrictnessTier.GENTLE)
                                                val shouldFreeze = preferences.respectRingerMode &&
                                                    FrozenReminderResumer.isDeviceSilenced(appContext) &&
                                                    !preferences.forceBypassFreeze
                                                if (shouldFreeze) {
                                                    val count = ReminderFreezeWatcherService.enqueueAndWatch(
                                                        context = appContext,
                                                        habit = habit,
                                                        strictness = StrictnessTier.GENTLE,
                                                        isTestTrigger = true,
                                                    )
                                                    snackbarData = CadenceSnackbarData(
                                                        message = "Gentle reminder frozen while muted ($count queued) — switch to Ringing",
                                                        icon = Icons.Rounded.NotificationsNone,
                                                    )
                                                } else if (!CadencePermissions.hasNotificationPermission(appContext)) {
                                                    snackbarData = CadenceSnackbarData(
                                                        message = "Grant Notifications permission to post alerts",
                                                        icon = Icons.Rounded.NotificationsNone,
                                                    )
                                                } else {
                                                    AlarmNotificationHelper.showGentleNotification(
                                                        context = appContext,
                                                        habit = habit,
                                                        isTestTrigger = true,
                                                    )
                                                    snackbarData = CadenceSnackbarData(
                                                        message = "Gentle notification posted for ${habit.title}",
                                                        icon = Icons.Rounded.NotificationsNone,
                                                    )
                                                }
                                            }
                                        },
                                        onPreviewShieldBlock = { ruleType ->
                                            val matchingRule = shields.firstOrNull { it.ruleType == ruleType }
                                            val firstPkg = matchingRule?.blockedPackages()?.firstOrNull().orEmpty()
                                            val appLabel = if (firstPkg.isNotBlank()) {
                                                appsRepo.getAppLabel(firstPkg)
                                            } else {
                                                "Social App"
                                            }
                                            val linkedHabit = matchingRule?.linkedHabitId
                                                ?.let { id -> allHabits.firstOrNull { it.id == id } }
                                                ?: allHabits.firstOrNull()
                                            val title = matchingRule?.title ?: when (ruleType) {
                                                ShieldRuleType.SCHEDULED -> "Quiet Hours"
                                                ShieldRuleType.HABIT_GATED -> "Earn Unlock"
                                                ShieldRuleType.DAILY_LIMIT -> "Daily Cap"
                                            }
                                            val reason = when (ruleType) {
                                                ShieldRuleType.SCHEDULED ->
                                                    "$title active until ${HabitEntity.formatMinutes(matchingRule?.endTimeMinutes ?: (7 * 60))}"
                                                ShieldRuleType.HABIT_GATED ->
                                                    "Complete ${linkedHabit?.title ?: "your routine"} to unlock"
                                                ShieldRuleType.DAILY_LIMIT ->
                                                    "${matchingRule?.dailyLimitMinutes ?: 30}m daily limit reached"
                                            }
                                            val decision = ShieldBlockDecision(
                                                ruleId = matchingRule?.id ?: -1L,
                                                ruleTitle = title,
                                                ruleType = ruleType,
                                                blockedPackage = firstPkg,
                                                reasonSubtitle = reason,
                                                linkedHabitId = linkedHabit?.id,
                                                linkedHabitTitle = linkedHabit?.title,
                                                gracePassesRemainingToday = 2,
                                            )
                                            context.startActivity(
                                                ShieldBlockActivity.createIntent(
                                                    context = context,
                                                    decision = decision,
                                                    appLabel = appLabel,
                                                    isPreview = true,
                                                ),
                                            )
                                        },
                                        onResetGracePasses = {
                                            scope.launch {
                                                cadenceRepo.resetAllGracePasses()
                                                snackbarData = CadenceSnackbarData(
                                                    message = "All Shield Grace Passes reset for today",
                                                    icon = Icons.Rounded.RestartAlt,
                                                )
                                            }
                                        },
                                        onRestartShieldMonitor = {
                                            scope.launch {
                                                FocusShieldService.stop(appContext)
                                                delay(150L)
                                                shieldController.reconcile()
                                                val hasUsage = CadencePermissions.hasUsageAccessPermission(appContext)
                                                val activeCount = shields.count { it.isActive }
                                                snackbarData = CadenceSnackbarData(
                                                    message = when {
                                                        !hasUsage -> "Grant Usage Access before starting Shield Monitor"
                                                        activeCount == 0 -> "Enable at least 1 Shield rule for active monitoring"
                                                        else -> "Focus Shield Monitor restarted ($activeCount active rules)"
                                                    },
                                                    icon = Icons.Rounded.Shield,
                                                )
                                            }
                                        },
                                        onQueueFrozenReminder = {
                                            scope.launch {
                                                val habit = TestTriggerConstants.syntheticHabit(StrictnessTier.GENTLE)
                                                val count = ReminderFreezeWatcherService.enqueueAndWatch(
                                                    context = appContext,
                                                    habit = habit,
                                                    strictness = StrictnessTier.GENTLE,
                                                    isTestTrigger = true,
                                                )
                                                val silenced = FrozenReminderResumer.isDeviceSilenced(appContext)
                                                snackbarData = CadenceSnackbarData(
                                                    message = if (silenced) {
                                                        "Queued ($count) while muted — switch to Ringing to auto-resume"
                                                    } else {
                                                        "Queued ($count) — flip Silent/Vibrate then Ringing, or tap Force Resume"
                                                    },
                                                    icon = Icons.Rounded.NotificationsActive,
                                                )
                                            }
                                        },
                                        onForceResumeFrozenQueue = {
                                            scope.launch {
                                                val resumedCount = ReminderFreezeWatcherService.forceResumeNow(appContext)
                                                snackbarData = CadenceSnackbarData(
                                                    message = if (resumedCount > 0) {
                                                        "Resumed $resumedCount frozen reminder(s)"
                                                    } else {
                                                        "Frozen queue is already empty"
                                                    },
                                                    icon = Icons.Rounded.NotificationsActive,
                                                )
                                            }
                                        },
                                        onTestDropWindow = {
                                            scope.launch {
                                                if (preferences.forceBypassFreeze) {
                                                    prefsRepo.setForceBypassFreeze(false)
                                                }
                                                cadenceRepo.deleteTestQuietWindows()
                                                val zdt = Instant.ofEpochMilli(System.currentTimeMillis()).atZone(ZoneId.systemDefault())
                                                val durationMin = if (zdt.second >= 45) 2 else 1
                                                val startMin = zdt.hour * 60 + zdt.minute
                                                val endEpochMs = zdt.withSecond(0).withNano(0).plusMinutes(durationMin.toLong()).toInstant().toEpochMilli()
                                                cadenceRepo.saveQuietWindow(
                                                    QuietWindowEntity(
                                                        name = "${QuietWindowEntity.TEST_WINDOW_PREFIX}Drop Window",
                                                        iconKey = QuietWindowEntity.ICON_NOTIFICATIONS_PAUSED,
                                                        startMinuteOfDay = startMin,
                                                        endMinuteOfDay = (startMin + durationMin) % (24 * 60),
                                                        daysOfWeekMask = 127,
                                                        afterWindowPolicy = QuietAfterWindowPolicy.DROP.name,
                                                        isEnabled = true,
                                                    ),
                                                )
                                                QuietWindowEndReceiver.scheduleEndBoundary(appContext, endEpochMs)
                                                snackbarData = CadenceSnackbarData(
                                                    message = "Drop window active until ${QuietWindowEvaluator.formatEpochTime(endEpochMs)} — fire Lockdown (3s) to test",
                                                    icon = Icons.Rounded.Timer,
                                                )
                                            }
                                        },
                                        onTestHoldWindow = {
                                            scope.launch {
                                                if (preferences.forceBypassFreeze) {
                                                    prefsRepo.setForceBypassFreeze(false)
                                                }
                                                cadenceRepo.deleteTestQuietWindows()
                                                val zdt = Instant.ofEpochMilli(System.currentTimeMillis()).atZone(ZoneId.systemDefault())
                                                val durationMin = if (zdt.second >= 45) 2 else 1
                                                val startMin = zdt.hour * 60 + zdt.minute
                                                val endEpochMs = zdt.withSecond(0).withNano(0).plusMinutes(durationMin.toLong()).toInstant().toEpochMilli()
                                                cadenceRepo.saveQuietWindow(
                                                    QuietWindowEntity(
                                                        name = "${QuietWindowEntity.TEST_WINDOW_PREFIX}Hold Window",
                                                        iconKey = QuietWindowEntity.ICON_SCHOOL,
                                                        startMinuteOfDay = startMin,
                                                        endMinuteOfDay = (startMin + durationMin) % (24 * 60),
                                                        daysOfWeekMask = 127,
                                                        afterWindowPolicy = QuietAfterWindowPolicy.HOLD_AND_RESUME.name,
                                                        isEnabled = true,
                                                    ),
                                                )
                                                QuietWindowEndReceiver.scheduleEndBoundary(appContext, endEpochMs)
                                                snackbarData = CadenceSnackbarData(
                                                    message = "Hold window active until ${QuietWindowEvaluator.formatEpochTime(endEpochMs)} — held tests auto-resume then",
                                                    icon = Icons.Rounded.Timer,
                                                )
                                            }
                                        },
                                        onClearTestWindows = {
                                            scope.launch {
                                                cadenceRepo.deleteTestQuietWindows()
                                                val nextState = QuietWindowEndReceiver.reconcileEndBoundarySchedule(appContext)
                                                if (!nextState.isActive && cadenceRepo.getFrozenReminderCount() > 0) {
                                                    FrozenReminderResumer.resumeQueuedReminders(appContext)
                                                }
                                                snackbarData = CadenceSnackbarData(
                                                    message = "Sandbox test windows cleared",
                                                    icon = Icons.Rounded.DeleteOutline,
                                                )
                                            }
                                        },
                                        onPopRandomEasterEgg = {
                                            scope.launch {
                                                val alreadyUnlocked = preferences.unlockedEasterEggs
                                                    .mapNotNull { runCatching { EasterEggId.valueOf(it) }.getOrNull() }
                                                    .toSet()
                                                val pool = EasterEggId.entries.filter { it !in alreadyUnlocked }
                                                    .ifEmpty { EasterEggId.entries }
                                                val egg = pool.random()
                                                prefsRepo.recordRewardProgress(
                                                    milestoneIds = emptySet(),
                                                    easterEggIds = setOf(egg.name),
                                                    dateKey = currentDate.toString(),
                                                    markShieldKeeper = false,
                                                )
                                                snackbarData = CadenceSnackbarData(
                                                    message = "${egg.snackbarTitle} — ${egg.wittyMessage}",
                                                    icon = Icons.Rounded.EmojiEvents,
                                                )
                                            }
                                        },
                                        onTriggerHydrationDouble = {
                                            scope.launch {
                                                cadenceRepo.setHydrationDoubleGoal(
                                                    date = currentDate,
                                                    unitMl = preferences.hydrationUnitMl,
                                                )
                                                HydrationGlanceWidget.refreshAll(appContext)
                                                prefsRepo.recordRewardProgress(
                                                    milestoneIds = emptySet(),
                                                    easterEggIds = setOf(EasterEggId.HYDRATION_200.name),
                                                    dateKey = currentDate.toString(),
                                                    markShieldKeeper = false,
                                                )
                                                val egg = EasterEggId.HYDRATION_200
                                                snackbarData = CadenceSnackbarData(
                                                    message = "${egg.snackbarTitle} — ${egg.wittyMessage}",
                                                    icon = Icons.Rounded.WaterDrop,
                                                )
                                            }
                                        },
                                        onSimulateSevenDayStreak = {
                                            scope.launch {
                                                val target = cadenceRepo.simulateSevenDayStreak(currentDate)
                                                HydrationGlanceWidget.refreshAll(appContext)
                                                val updatedHabits = cadenceRepo.getAllHabitsOnce()
                                                val updatedLogs = cadenceRepo.getAllLogsOnce()
                                                val post = StreakAndRewardsEngine.computeSummary(
                                                    habits = updatedHabits,
                                                    logs = updatedLogs,
                                                    today = currentDate,
                                                    persistedMilestoneKeys = preferences.unlockedMilestones,
                                                    persistedEasterEggKeys = preferences.unlockedEasterEggs,
                                                    shieldKeeperEarned = preferences.shieldKeeperEarned,
                                                )
                                                prefsRepo.recordRewardProgress(
                                                    milestoneIds = post.unlockedMilestones.map { it.name }.toSet(),
                                                    easterEggIds = emptySet(),
                                                    dateKey = currentDate.toString(),
                                                    markShieldKeeper = false,
                                                )
                                                snackbarData = CadenceSnackbarData(
                                                    message = "Simulated 7-day streak on ${target.title}",
                                                    icon = Icons.Rounded.LocalFireDepartment,
                                                )
                                            }
                                        },
                                        onResetTodayLogs = {
                                            scope.launch {
                                                cadenceRepo.resetLogsForDate(currentDate)
                                                alarmScheduler.rescheduleAllActiveHabits()
                                                HydrationGlanceWidget.refreshAll(appContext)
                                                snackbarData = CadenceSnackbarData(
                                                    message = "Cleared today's habit and hydration logs",
                                                    icon = Icons.Rounded.DeleteOutline,
                                                )
                                            }
                                        },
                                        onCheckRealGitHubNow = {
                                            awaitingManualUpdateFeedback = true
                                            updateManager.checkForUpdates(force = true)
                                        },
                                        onSimulateUpdateSheet = {
                                            activeUpdateRelease = updateManager.openSimulatedUpdateSheet()
                                            showUpdateSheet = true
                                        },
                                        onTriggerUpdateNotification = {
                                            val posted = updateManager.triggerTestUpdateNotification()
                                            snackbarData = CadenceSnackbarData(
                                                message = if (posted) {
                                                    "Update notification posted — tap it to open the update sheet"
                                                } else {
                                                    "Allow Notifications to test update alerts"
                                                },
                                                icon = Icons.Rounded.NotificationsActive,
                                            )
                                        },
                                        onToggleSimulateMissingPermissions = { enabled ->
                                            scope.launch {
                                                prefsRepo.setSimulateMissingPermissions(enabled)
                                            }
                                        },
                                        onToggleForceBypassFreeze = { enabled ->
                                            scope.launch {
                                                prefsRepo.setForceBypassFreeze(enabled)
                                            }
                                        },
                                        onReplayOnboarding = {
                                            snackbarData = null
                                            scope.launch { prefsRepo.setOnboardingCompleted(false) }
                                        },
                                        onForceSyncWidget = {
                                            scope.launch {
                                                HydrationGlanceWidget.refreshAll(appContext)
                                                snackbarData = CadenceSnackbarData(
                                                    message = "Home screen widget refreshed",
                                                    icon = Icons.Rounded.Layers,
                                                )
                                            }
                                        },
                                        onRebuildSoundCache = {
                                            scope.launch {
                                                val loadedCount = soundEngine.rebuildSoundCache()
                                                soundEngine.playProfileSignaturePreview(preferences.soundProfile)
                                                snackbarData = CadenceSnackbarData(
                                                    message = "Rebuilt $loadedCount WAV samples in cadence_sfx_v4",
                                                    icon = Icons.Rounded.GraphicEq,
                                                )
                                            }
                                        },
                                        onFullFreshInstallReset = {
                                            snackbarData = null
                                            scope.launch {
                                                allHabits.forEach { alarmScheduler.cancelHabit(it.id) }
                                                runCatching { appContext.stopService(Intent(appContext, CadenceAlarmService::class.java)) }
                                                FocusShieldService.stop(appContext)
                                                ReminderFreezeWatcherService.stopWatcherAndClear(appContext)
                                                cadenceRepo.clearAllDatabaseData()
                                                prefsRepo.clearAllForFreshInstall()
                                                HydrationGlanceWidget.refreshAll(appContext)
                                            }
                                        },
                                    ),
                                    onReplayTutorial = {
                                        snackbarData = null
                                        scope.launch { prefsRepo.setOnboardingCompleted(false) }
                                    },
                                    onResetPreferences = {
                                        scope.launch { prefsRepo.resetPreferences(keepOnboardingState = true) }
                                    },
                                    onShowSnackbar = { snackbar -> snackbarData = snackbar },
                                )
                            }
                            }
                        }

                        // Detached glass + Action Button on Today & Routines
                        if (selectedTab == CadenceTab.TODAY || selectedTab == CadenceTab.ROUTINES) {
                            val glassStyle = LocalCadenceGlassStyle.current
                            val isDarkBackdrop = MaterialTheme.colorScheme.background.luminance() < 0.5f
                            val fabInteraction = remember { MutableInteractionSource() }
                            val fabLiftState = animateDpAsState(
                                targetValue = if (snackbarData != null) 72.dp else 0.dp,
                                animationSpec = motion.snappyDockSpring(),
                                label = "fab_snackbar_dodge",
                            )
                            val fabBaseColor = MaterialTheme.colorScheme.primary
                            val fabTint = when (glassStyle) {
                                GlassStyle.SOLID -> fabBaseColor
                                GlassStyle.TRANSLUCENT -> fabBaseColor.copy(alpha = if (isDarkBackdrop) 0.20f else 0.22f)
                                GlassStyle.LIQUID_GLASS -> Color.Transparent
                            }
                            val fabContentTint = if (glassStyle == GlassStyle.SOLID) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }

                            CadenceGlassSurface(
                                shape = CircleShape,
                                solidColor = fabBaseColor,
                                liquidBlurRadius = 7.dp,
                                tintOverride = fabTint,
                                liquidTintOverride = fabTint,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .navigationBarsPadding()
                                    .padding(end = 20.dp, bottom = 94.dp)
                                    .graphicsLayer {
                                        translationY = -fabLiftState.value.toPx()
                                    }
                                    .tactilePressScale(interactionSource = fabInteraction)
                                    .size(56.dp)
                                    .shadow(elevation = 10.dp, shape = CircleShape, clip = false)
                                    .clickable(
                                        interactionSource = fabInteraction,
                                        indication = null,
                                    ) {
                                        soundEngine.playSoftTap()
                                        editingHabit = null
                                        showHabitSheet = true
                                    },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Add Habit",
                                    tint = fabContentTint,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }

                        // Detached Floating Snackbar + Adaptive Dock pinned at bottom
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            ExpressiveSnackbarHost(
                                snackbarData = snackbarData,
                                onDismiss = { snackbarData = null },
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            )

                            FloatingAdaptiveDock(
                                selectedTab = selectedTab,
                                dockStyle = preferences.dockStyle,
                                dockScale = preferences.dockScale,
                                glassStyle = preferences.glassStyle,
                                soundEngine = soundEngine,
                                onTabSelected = { tab ->
                                    selectedTab = tab
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showHabitSheet) {
        AddEditHabitSheet(
            existingHabit = editingHabit,
            hydrationUnitMl = preferences.hydrationUnitMl,
            soundEngine = soundEngine,
            onSave = { habit ->
                scope.launch {
                    val savedId = cadenceRepo.saveHabit(habit)
                    val persisted = habit.copy(id = savedId)
                    if (persisted.isActive) {
                        alarmScheduler.scheduleHabit(persisted)
                    } else {
                        alarmScheduler.cancelHabit(savedId)
                    }
                    HydrationGlanceWidget.refreshAll(appContext)
                    showHabitSheet = false
                    editingHabit = null
                    snackbarData = CadenceSnackbarData(
                        message = "Saved ${habit.title}",
                        icon = Icons.Rounded.Check,
                    )
                }
            },
            onDelete = { habit ->
                scope.launch {
                    cadenceRepo.deleteHabit(habit.id)
                    alarmScheduler.cancelHabit(habit.id)
                    AlarmNotificationHelper.cancelNotification(appContext, habit.id)
                    HydrationGlanceWidget.refreshAll(appContext)
                    showHabitSheet = false
                    editingHabit = null
                    snackbarData = CadenceSnackbarData(
                        message = "Removed ${habit.title}",
                        actionLabel = "Undo",
                        icon = Icons.Rounded.DeleteOutline,
                        onAction = {
                            scope.launch {
                                val restoredId = cadenceRepo.saveHabit(habit.copy(id = 0L))
                                alarmScheduler.scheduleHabit(habit.copy(id = restoredId))
                                HydrationGlanceWidget.refreshAll(appContext)
                                soundEngine.playSoftTap()
                            }
                        },
                    )
                }
            },
            onTestReminder = { draftHabit ->
                scope.launch {
                    val savedId = cadenceRepo.saveHabit(draftHabit)
                    val persisted = draftHabit.copy(id = savedId)
                    if (persisted.isActive) {
                        alarmScheduler.scheduleHabit(persisted)
                    }
                    alarmScheduler.scheduleTestTrigger(
                        habitId = savedId,
                        delaySeconds = 5,
                        fallbackHabit = persisted,
                    )
                    showHabitSheet = false
                    editingHabit = null
                    val tierLabel = persisted.resolvedStrictness().label
                    snackbarData = CadenceSnackbarData(
                        message = "Triggering $tierLabel in 5 seconds — lock your phone or switch apps to test",
                        icon = Icons.Rounded.NotificationsActive,
                    )
                }
            },
            onDismiss = {
                showHabitSheet = false
                editingHabit = null
            },
        )
    }

    if (showRewardsSheet) {
        RewardsSheet(
            summary = rewardsSummary,
            soundEngine = soundEngine,
            onDismiss = { showRewardsSheet = false },
        )
    }

    val sheetRelease = activeUpdateRelease
    if (showUpdateSheet && sheetRelease != null) {
        UpdateAvailableSheet(
            release = sheetRelease,
            uiState = updateUiState,
            soundEngine = soundEngine,
            onStartDownload = { release -> updateManager.startDownload(release) },
            onCancelDownload = { updateManager.cancelDownload() },
            onRequestInstallPermission = { updateManager.requestInstallPermissionAndAutoResume() },
            onInstallReady = { apkFile, release ->
                updateManager.launchInstallerOrRequestPermission(apkFile, release)
            },
            onSimulatedInstallComplete = {
                showUpdateSheet = false
                snackbarData = CadenceSnackbarData(
                    message = "Simulated update flow completed cleanly",
                    icon = Icons.Rounded.Check,
                )
            },
            onSkipVersion = { version ->
                updateManager.skipVersion(version)
                showUpdateSheet = false
                snackbarData = CadenceSnackbarData(
                    message = "Skipped v$version",
                    icon = Icons.Rounded.Check,
                )
            },
            onDismiss = { showUpdateSheet = false },
        )
    }

    if (showMigrationScreen) {
        BackHandler { showMigrationScreen = false }
        InhabitMigrationScreen(
            state = migrationState,
            remindersPaused = migrationRemindersPaused,
            soundEngine = soundEngine,
            onStartDownload = { migrationVm.startDownload() },
            onCancelDownload = { migrationVm.cancelDownload() },
            onGrantInstallPermission = {
                migrationVm.markWaitingForInstallPermission()
                runCatching {
                    appContext.startActivity(InhabitMigrationRepository.buildInstallPermissionIntent(appContext))
                }
            },
            onInstallApk = { apkFile -> migrationVm.retryInstallOrRequestPermission(apkFile) },
            onRetry = { migrationVm.refreshRelease() },
            onOpenFallbackReleases = { url ->
                runCatching {
                    appContext.startActivity(InhabitMigrationRepository.buildOpenUrlIntent(url))
                }
            },
            onOpenInhabit = {
                val launch = InhabitMigrationRepository.buildOpenInhabitIntent(appContext)
                if (launch != null) {
                    runCatching { appContext.startActivity(launch) }
                } else {
                    snackbarData = CadenceSnackbarData(
                        message = "Could not open Inhabit. Try launching it from your home screen.",
                        icon = Icons.Rounded.NotificationsActive,
                    )
                }
            },
            onUninstallCadence = {
                val uninstallIntent = InhabitMigrationRepository.buildUninstallCadenceIntent(context)
                val launched = runCatching {
                    context.startActivity(uninstallIntent)
                }.isSuccess
                if (!launched) {
                    val openedSettings = runCatching {
                        context.startActivity(InhabitMigrationRepository.buildAppInfoIntent(context))
                    }.isSuccess
                    if (openedSettings) {
                        snackbarData = CadenceSnackbarData(
                            message = "Opening App Info. Tap Uninstall to remove Cadence.",
                            icon = Icons.Rounded.DeleteOutline,
                        )
                    } else {
                        snackbarData = CadenceSnackbarData(
                            message = "Open Android Settings -> Apps -> Cadence to uninstall.",
                            icon = Icons.Rounded.DeleteOutline,
                        )
                    }
                }
            },
            onTogglePauseReminders = { paused -> migrationVm.setCadenceRemindersPaused(paused) },
            onContinueToCadence = { showMigrationScreen = false },
        )
    }
}
