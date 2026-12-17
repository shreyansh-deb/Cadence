package com.cadence.routine.core.alarm

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.setViewTreeOnBackPressedDispatcherOwner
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
import com.cadence.routine.R
import com.cadence.routine.core.designsystem.CadenceTheme
import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.HabitColorTone
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.HabitIconKey
import com.cadence.routine.data.local.HabitLogEntity
import com.cadence.routine.data.local.StrictnessTier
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
 * Attaches and manages an opaque, focus-locking [WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY]
 * Lockdown takeover pinned above all apps, Home launcher, notification shade, and Recents until the
 * user completes the 3-second hold pill (or 1-second intentional snooze hold).
 */
class LockdownOverlayManager(private val context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val windowManager = appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager

    private var rootContainer: LockdownOverlayFrameLayout? = null
    private var currentLayoutParams: WindowManager.LayoutParams? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var activeHabitId: Long = -1L
    private var activeIsTestTrigger: Boolean = false
    private var onFocusLostCallback: (() -> Unit)? = null

    val isShowing: Boolean
        get() = rootContainer != null

    fun isAttachedAndVisible(): Boolean {
        val frame = rootContainer ?: return false
        return frame.isAttachedToWindow && frame.visibility == View.VISIBLE
    }

    fun hasWindowFocus(): Boolean {
        return rootContainer?.hasWindowFocus() == true
    }

    fun reinforceFrontLock() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { reinforceFrontLock() }
            return
        }
        val frame = rootContainer ?: return
        val params = currentLayoutParams ?: return
        val wm = windowManager ?: return
        if (!frame.isAttachedToWindow) return

        closeSystemDialogsSafely()
        applyImmersiveOverlayMode(frame)
        frame.requestFocus()
        try {
            wm.updateViewLayout(frame, params)
        } catch (t: Throwable) {
            Log.w(TAG, "updateViewLayout ignored", t)
        }
    }

    fun show(
        habitId: Long,
        isTestTrigger: Boolean,
        fallbackTitle: String = "Cadence Reminder",
        fallbackSubtitle: String = "",
        fallbackColorTone: HabitColorTone = HabitColorTone.PLUM,
        fallbackFrequency: FrequencyType = FrequencyType.DAILY,
        onFocusLost: (() -> Unit)? = null,
        onAttachFailed: (() -> Unit)? = null,
        onDismissFinished: (userResolved: Boolean) -> Unit,
    ) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post {
                show(
                    habitId = habitId,
                    isTestTrigger = isTestTrigger,
                    fallbackTitle = fallbackTitle,
                    fallbackSubtitle = fallbackSubtitle,
                    fallbackColorTone = fallbackColorTone,
                    fallbackFrequency = fallbackFrequency,
                    onFocusLost = onFocusLost,
                    onAttachFailed = onAttachFailed,
                    onDismissFinished = onDismissFinished,
                )
            }
            return
        }
        val wm = windowManager ?: run {
            onAttachFailed?.invoke()
            return
        }
        if (!Settings.canDrawOverlays(appContext)) {
            Log.w(TAG, "Overlay permission unavailable; falling back to LockdownActivity")
            onAttachFailed?.invoke()
            return
        }
        val app = appContext as? CadenceApplication ?: run {
            onAttachFailed?.invoke()
            return
        }
        val container = app.container

        onFocusLostCallback = onFocusLost

        val existingFrame = rootContainer
        if (
            existingFrame != null &&
            existingFrame.isAttachedToWindow &&
            activeHabitId == habitId &&
            activeIsTestTrigger == isTestTrigger
        ) {
            reinforceFrontLock()
            return
        }
        dismissInternal()

        val isTest = TestTriggerConstants.isTest(habitId, isTestTrigger)
        val resolvedId = if (isTest && habitId <= 0L) TestTriggerConstants.TEST_HABIT_ID else habitId
        activeHabitId = resolvedId
        activeIsTestTrigger = isTest

        val syntheticFallback = HabitEntity(
            id = resolvedId,
            title = fallbackTitle.ifBlank {
                if (isTest) TestTriggerConstants.TEST_TITLE else "Cadence Reminder"
            },
            subtitle = fallbackSubtitle.ifBlank {
                if (isTest) TestTriggerConstants.TEST_SUBTITLE else ""
            },
            colorTone = fallbackColorTone.name,
            frequencyType = if (isTest && resolvedId == TestTriggerConstants.TEST_HABIT_ID) {
                FrequencyType.DAILY.name
            } else {
                fallbackFrequency.name
            },
            strictness = StrictnessTier.LOCKDOWN.name,
        )

        val themedContext = ContextThemeWrapper(appContext, R.style.Theme_Cadence)
        val owner = OverlayLifecycleOwner()
        val frame = LockdownOverlayFrameLayout(
            context = themedContext,
            onReapplyImmersive = { view -> applyImmersiveOverlayMode(view) },
            onFocusLost = {
                closeSystemDialogsSafely()
                onFocusLostCallback?.invoke()
            },
        ).apply {
            isFocusable = true
            isFocusableInTouchMode = true
            keepScreenOn = true
            setBackgroundColor(android.graphics.Color.BLACK)
        }

        val composeView = ComposeView(themedContext).apply {
            setContent {
                val prefs by container.userPreferencesRepository.userPreferencesFlow
                    .collectAsStateWithLifecycle(initialValue = UserPreferences())
                val scope = rememberCoroutineScope()

                var habit by remember(resolvedId, isTest, fallbackTitle) {
                    mutableStateOf<HabitEntity?>(if (isTest) syntheticFallback else null)
                }
                var todayLog by remember { mutableStateOf<HabitLogEntity?>(null) }
                var isClosing by remember { mutableStateOf(false) }

                LaunchedEffect(resolvedId, isTest) {
                    val loaded = if (!isTest && resolvedId > 0L) {
                        container.cadenceRepository.getHabitById(resolvedId)
                    } else {
                        null
                    }
                    when {
                        loaded != null -> {
                            habit = loaded
                            todayLog = container.cadenceRepository.getTodayLog(loaded.id)
                        }

                        isTest -> {
                            habit = syntheticFallback
                            todayLog = null
                        }

                        else -> {
                            dismissInternal()
                            onDismissFinished(false)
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
                                    AlarmNotificationHelper.cancelNotification(
                                        appContext,
                                        resolvedHabit.id,
                                        isTest,
                                    )
                                    val resolution = ReminderResolutionCoordinator.resolveCompletion(
                                        habitId = resolvedHabit.id,
                                        isTestTrigger = isTest,
                                        cadenceRepository = container.cadenceRepository,
                                        habitAlarmScheduler = container.habitAlarmScheduler,
                                        fallbackHabit = resolvedHabit,
                                        onShieldKeeperEarned = {
                                            container.userPreferencesRepository.markShieldKeeperEarned()
                                        },
                                        onRefreshHydrationWidget = {
                                            HydrationGlanceWidget.refreshAll(appContext)
                                        },
                                    )
                                    if (resolution.wasTestTrigger) {
                                        mainHandler.post {
                                            Toast.makeText(
                                                appContext,
                                                TestTriggerConstants.TEST_DISMISSED_TOAST,
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        }
                                    }
                                    delay(220L)
                                    dismissInternal()
                                    onDismissFinished(true)
                                }
                            },
                            onSnoozeHold = {
                                if (isClosing) return@LockdownScreenContent
                                isClosing = true
                                scope.launch {
                                    AlarmNotificationHelper.cancelNotification(
                                        appContext,
                                        resolvedHabit.id,
                                        isTest,
                                    )
                                    val snoozedReal = ReminderResolutionCoordinator.resolveSnooze(
                                        habitId = resolvedHabit.id,
                                        isTestTrigger = isTest,
                                        delayMinutes = 10,
                                        cadenceRepository = container.cadenceRepository,
                                        habitAlarmScheduler = container.habitAlarmScheduler,
                                        onSnoozeRecorded = { snoozedId, dateKey ->
                                            container.userPreferencesRepository.markHabitSnoozedToday(
                                                habitId = snoozedId,
                                                dateKey = dateKey,
                                            )
                                        },
                                    )
                                    if (!snoozedReal) {
                                        mainHandler.post {
                                            Toast.makeText(
                                                appContext,
                                                TestTriggerConstants.TEST_DISMISSED_TOAST,
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        }
                                    }
                                    delay(160L)
                                    dismissInternal()
                                    onDismissFinished(true)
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
            WindowManager.LayoutParams.FLAG_FULLSCREEN or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.OPAQUE,
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        // Initialize SavedState & Lifecycle AND attach all ViewTree owners strictly BEFORE addView()
        owner.attachToView(frame)

        val attached = try {
            wm.addView(frame, params)
            frame.addOnAttachStateChangeListener(
                object : View.OnAttachStateChangeListener {
                    override fun onViewAttachedToWindow(v: View) {
                        applyImmersiveOverlayMode(v)
                    }

                    override fun onViewDetachedFromWindow(v: View) = Unit
                },
            )
            frame.setOnApplyWindowInsetsListener { v, insets ->
                applyImmersiveOverlayMode(v)
                insets
            }
            frame.post {
                applyImmersiveOverlayMode(frame)
                frame.requestFocus()
            }
            true
        } catch (e: WindowManager.BadTokenException) {
            Log.e(TAG, "Lockdown overlay addView BadTokenException", e)
            false
        } catch (e: SecurityException) {
            Log.e(TAG, "Lockdown overlay addView SecurityException", e)
            false
        } catch (t: Throwable) {
            Log.e(TAG, "Lockdown overlay addView unexpected error", t)
            false
        }

        if (attached) {
            rootContainer = frame
            currentLayoutParams = params
            lifecycleOwner = owner
            _overlayActiveFlow.value = true
        } else {
            owner.detachFromView(frame)
            activeHabitId = -1L
            activeIsTestTrigger = false
            onFocusLostCallback = null
            _overlayActiveFlow.value = false
            onAttachFailed?.invoke()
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
        currentLayoutParams = null
        lifecycleOwner = null
        activeHabitId = -1L
        activeIsTestTrigger = false
        onFocusLostCallback = null
        _overlayActiveFlow.value = false

        if (frame != null) {
            try {
                windowManager?.removeViewImmediate(frame)
            } catch (_: IllegalArgumentException) {
                // Already detached
            } catch (t: Throwable) {
                Log.w(TAG, "removeViewImmediate failed; falling back to removeView", t)
                try {
                    windowManager?.removeView(frame)
                } catch (_: IllegalArgumentException) {
                } catch (_: Throwable) {
                }
            }
            owner?.detachFromView(frame)
        }
    }

    private fun closeSystemDialogsSafely() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            @Suppress("DEPRECATION")
            runCatching {
                appContext.sendBroadcast(Intent(Intent.ACTION_CLOSE_SYSTEM_DIALOGS))
            }
        }
    }

    private fun applyImmersiveOverlayMode(view: View) {
        if (!view.isAttachedToWindow) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                view.windowInsetsController?.apply {
                    hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                    systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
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

    private class LockdownOverlayFrameLayout(
        context: Context,
        private val onReapplyImmersive: (View) -> Unit,
        private val onFocusLost: () -> Unit,
    ) : FrameLayout(context) {

        private fun isBlockedKey(keyCode: Int): Boolean {
            return keyCode == KeyEvent.KEYCODE_BACK ||
                keyCode == KeyEvent.KEYCODE_APP_SWITCH ||
                keyCode == KeyEvent.KEYCODE_MENU ||
                keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
                keyCode == KeyEvent.KEYCODE_VOLUME_DOWN ||
                keyCode == KeyEvent.KEYCODE_VOLUME_MUTE
        }

        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (isBlockedKey(event.keyCode)) {
                return true
            }
            return super.dispatchKeyEvent(event)
        }

        override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
            if (isBlockedKey(keyCode)) {
                return true
            }
            return super.onKeyDown(keyCode, event)
        }

        override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
            if (isBlockedKey(keyCode)) {
                return true
            }
            return super.onKeyUp(keyCode, event)
        }

        override fun dispatchTouchEvent(ev: MotionEvent?): Boolean {
            onReapplyImmersive(this)
            return super.dispatchTouchEvent(ev)
        }

        override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
            super.onWindowFocusChanged(hasWindowFocus)
            if (!hasWindowFocus) {
                onFocusLost()
                post {
                    onReapplyImmersive(this)
                    requestFocus()
                }
            } else {
                onReapplyImmersive(this)
            }
        }
    }

    private class OverlayLifecycleOwner :
        LifecycleOwner,
        SavedStateRegistryOwner,
        ViewModelStoreOwner,
        OnBackPressedDispatcherOwner {

        private val lifecycleRegistry = LifecycleRegistry(this)
        private val savedStateController = SavedStateRegistryController.create(this)
        private val store = ViewModelStore()
        private val backDispatcher = OnBackPressedDispatcher {
            // Consumed while Lockdown overlay is active
        }

        override val lifecycle: Lifecycle
            get() = lifecycleRegistry

        override val savedStateRegistry: SavedStateRegistry
            get() = savedStateController.savedStateRegistry

        override val viewModelStore: ViewModelStore
            get() = store

        override val onBackPressedDispatcher: OnBackPressedDispatcher
            get() = backDispatcher

        fun attachToView(view: View) {
            savedStateController.performAttach()
            savedStateController.performRestore(null)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
            view.setViewTreeLifecycleOwner(this)
            view.setViewTreeSavedStateRegistryOwner(this)
            view.setViewTreeViewModelStoreOwner(this)
            view.setViewTreeOnBackPressedDispatcherOwner(this)
        }

        fun detachFromView(view: View) {
            runCatching {
                if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
                }
                if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.CREATED)) {
                    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
                    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
                }
            }
            store.clear()
            view.setViewTreeLifecycleOwner(null)
            view.setViewTreeSavedStateRegistryOwner(null)
            view.setViewTreeViewModelStoreOwner(null)
        }
    }

    companion object {
        private const val TAG = "LockdownOverlayManager"
        private val _overlayActiveFlow = MutableStateFlow(false)
        val overlayActiveFlow: StateFlow<Boolean> = _overlayActiveFlow.asStateFlow()
    }
}
