package com.cadence.routine.core.alarm

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.cadence.routine.CadenceApplication
import com.cadence.routine.core.designsystem.CadenceTheme
import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.HabitIconKey
import com.cadence.routine.data.local.HabitLogEntity
import com.cadence.routine.data.local.entity.ShieldRuleType
import com.cadence.routine.data.preferences.ThemeMode
import com.cadence.routine.data.preferences.UserPreferences
import com.cadence.routine.feature.lockdown.LockdownScreenContent
import com.cadence.routine.feature.widget.HydrationGlanceWidget
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Attaches and manages a full-screen [WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY]
 * Lockdown takeover pinned above all apps, Home launcher, and Recents until the user completes
 * the 3-second hold pill (or 1-second intentional snooze hold).
 */
class LockdownOverlayManager(private val context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val windowManager = appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager

    private var rootContainer: LockdownOverlayFrameLayout? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var activeHabitId: Long = -1L
    private var activeIsTestTrigger: Boolean = false

    val isShowing: Boolean
        get() = rootContainer != null

    fun show(
        habitId: Long,
        isTestTrigger: Boolean,
        onDismissFinished: () -> Unit,
    ) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { show(habitId, isTestTrigger, onDismissFinished) }
            return
        }
        val wm = windowManager ?: return
        val app = appContext as? CadenceApplication ?: return
        val container = app.container

        if (rootContainer != null && activeHabitId == habitId && activeIsTestTrigger == isTestTrigger) {
            return
        }
        dismissInternal()

        activeHabitId = habitId
        activeIsTestTrigger = isTestTrigger

        val owner = OverlayLifecycleOwner()
        val frame = LockdownOverlayFrameLayout(appContext).apply {
            isFocusable = true
            isFocusableInTouchMode = true
            keepScreenOn = true
        }

        val composeView = ComposeView(appContext).apply {
            setContent {
                val prefs by container.userPreferencesRepository.userPreferencesFlow
                    .collectAsStateWithLifecycle(initialValue = UserPreferences())
                val scope = rememberCoroutineScope()

                var habit by remember { mutableStateOf<HabitEntity?>(null) }
                var todayLog by remember { mutableStateOf<HabitLogEntity?>(null) }
                var isClosing by remember { mutableStateOf(false) }

                LaunchedEffect(habitId) {
                    val loaded = container.cadenceRepository.getHabitById(habitId)
                    if (loaded == null && habitId > 0L) {
                        dismissInternal()
                        onDismissFinished()
                    } else {
                        habit = loaded
                        todayLog = container.cadenceRepository.getTodayLog(habitId)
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
                    BackHandler(enabled = true) {}

                    habit?.let { resolvedHabit ->
                        LockdownScreenContent(
                            habit = resolvedHabit,
                            completedCount = todayLog?.completedCount ?: 0,
                            soundEngine = container.soundEngine,
                            hapticsEngine = container.hapticsEngine,
                            isClosing = isClosing,
                            onCompleteHold = {
                                if (isClosing) return@LockdownScreenContent
                                isClosing = true
                                scope.launch {
                                    AlarmNotificationHelper.cancelNotification(appContext, resolvedHabit.id)
                                    if (resolvedHabit.resolvedFrequency() == FrequencyType.INTERVAL) {
                                        container.cadenceRepository.incrementIntervalHabit(resolvedHabit, delta = 1)
                                        if (resolvedHabit.resolvedIconKey() == HabitIconKey.WATER) {
                                            HydrationGlanceWidget.refreshAll(appContext)
                                        }
                                    } else {
                                        container.cadenceRepository.markHabitCompletedForToday(resolvedHabit)
                                    }
                                    if (!isTestTrigger) {
                                        container.habitAlarmScheduler.cancelPendingSnooze(resolvedHabit.id)
                                        container.habitAlarmScheduler.scheduleHabit(
                                            resolvedHabit,
                                            minLeadMs = 15_000L,
                                        )
                                    }
                                    val linkedShield = container.cadenceRepository.observeActiveShields().first()
                                        .any { it.ruleType == ShieldRuleType.HABIT_GATED && it.linkedHabitId == resolvedHabit.id }
                                    if (linkedShield) {
                                        container.userPreferencesRepository.markShieldKeeperEarned()
                                    }
                                    delay(220L)
                                    dismissInternal()
                                    onDismissFinished()
                                }
                            },
                            onSnoozeHold = {
                                if (isClosing) return@LockdownScreenContent
                                isClosing = true
                                scope.launch {
                                    AlarmNotificationHelper.cancelNotification(appContext, resolvedHabit.id)
                                    container.userPreferencesRepository.markHabitSnoozedToday(
                                        habitId = resolvedHabit.id,
                                        dateKey = LocalDate.now().toString(),
                                    )
                                    container.habitAlarmScheduler.scheduleSnooze(resolvedHabit.id, delayMinutes = 10)
                                    delay(160L)
                                    dismissInternal()
                                    onDismissFinished()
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

        frame.addView(
            composeView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        @Suppress("DEPRECATION")
        val flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
            WindowManager.LayoutParams.FLAG_FULLSCREEN

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        owner.attachToView(frame)

        val attached = runCatching {
            wm.addView(frame, params)
            frame.post {
                applyImmersiveOverlayMode(frame)
                frame.requestFocus()
            }
            true
        }.getOrElse { false }

        if (attached) {
            rootContainer = frame
            lifecycleOwner = owner
            _overlayActiveFlow.value = true
        } else {
            owner.detachFromView(frame)
        }
    }

    fun dismiss() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { dismissInternal() }
        } else {
            dismissInternal()
        }
    }

    private fun dismissInternal() {
        val frame = rootContainer
        val owner = lifecycleOwner
        rootContainer = null
        lifecycleOwner = null
        activeHabitId = -1L
        activeIsTestTrigger = false
        _overlayActiveFlow.value = false

        if (frame != null) {
            runCatching { windowManager?.removeViewImmediate(frame) }
                .onFailure { runCatching { windowManager?.removeView(frame) } }
            owner?.detachFromView(frame)
        }
    }

    private fun applyImmersiveOverlayMode(view: View) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                view.windowInsetsController?.let { controller ->
                    controller.systemBarsBehavior =
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    controller.hide(WindowInsets.Type.systemBars())
                }
            } else {
                @Suppress("DEPRECATION")
                view.systemUiVisibility = (
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                        View.SYSTEM_UI_FLAG_FULLSCREEN or
                        View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                        View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                        View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                        View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    )
            }
        }
    }

    private class LockdownOverlayFrameLayout(context: Context) : FrameLayout(context) {
        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (event.keyCode == KeyEvent.KEYCODE_BACK || event.keyCode == KeyEvent.KEYCODE_APP_SWITCH) {
                return true
            }
            return super.dispatchKeyEvent(event)
        }
    }

    private class OverlayLifecycleOwner :
        LifecycleOwner,
        SavedStateRegistryOwner,
        ViewModelStoreOwner {

        private val lifecycleRegistry = LifecycleRegistry(this)
        private val savedStateController = SavedStateRegistryController.create(this)
        private val store = ViewModelStore()

        override val lifecycle: Lifecycle
            get() = lifecycleRegistry

        override val savedStateRegistry: SavedStateRegistry
            get() = savedStateController.savedStateRegistry

        override val viewModelStore: ViewModelStore
            get() = store

        fun attachToView(view: View) {
            view.setViewTreeLifecycleOwner(this)
            view.setViewTreeSavedStateRegistryOwner(this)
            view.setViewTreeViewModelStoreOwner(this)
            savedStateController.performAttach()
            savedStateController.performRestore(null)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }

        fun detachFromView(view: View) {
            runCatching {
                lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
                lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
                lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            }
            store.clear()
            view.setViewTreeLifecycleOwner(null)
            view.setViewTreeSavedStateRegistryOwner(null)
            view.setViewTreeViewModelStoreOwner(null)
        }
    }

    companion object {
        private val _overlayActiveFlow = MutableStateFlow(false)
        val overlayActiveFlow: StateFlow<Boolean> = _overlayActiveFlow.asStateFlow()
    }
}
