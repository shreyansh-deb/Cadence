package com.cadence.routine.feature.shields

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cadence.routine.CadenceApplication
import com.cadence.routine.MainActivity
import com.cadence.routine.core.audio.CadenceSoundEngine
import com.cadence.routine.core.designsystem.CadenceTheme
import com.cadence.routine.core.designsystem.LocalCadenceColors
import com.cadence.routine.core.designsystem.LocalCadenceFontFamily
import com.cadence.routine.core.designsystem.LocalCadenceFontScale
import com.cadence.routine.core.designsystem.LocalCadenceMotion
import com.cadence.routine.core.designsystem.ScallopedCookieShape
import com.cadence.routine.core.designsystem.cadenceTabularMetricStyle
import com.cadence.routine.core.designsystem.components.ScallopedHaloBadge
import com.cadence.routine.core.designsystem.components.WavyProgressIndicator
import com.cadence.routine.core.designsystem.components.tactilePressScale
import com.cadence.routine.core.haptics.HapticsEngine
import com.cadence.routine.core.shield.ShieldBlockDecision
import com.cadence.routine.data.local.HabitColorTone
import com.cadence.routine.data.local.entity.ShieldRuleType
import com.cadence.routine.data.preferences.ThemeMode
import com.cadence.routine.data.preferences.UserPreferences
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Pitch-black OLED Material 3 Expressive focus blocker screen shown when a monitored app
 * matches a SCHEDULED, DAILY_LIMIT, or HABIT_GATED rule.
 */
class ShieldBlockActivity : ComponentActivity() {

    private var ruleId by mutableLongStateOf(-1L)
    private var ruleTitle by mutableStateOf("Focus Shield")
    private var ruleTypeName by mutableStateOf(ShieldRuleType.SCHEDULED.name)
    private var blockedPackage by mutableStateOf("")
    private var appLabel by mutableStateOf("App")
    private var reasonSubtitle by mutableStateOf("Shield active")
    private var linkedHabitId by mutableLongStateOf(-1L)
    private var gracePassesRemaining by mutableIntStateOf(2)
    private var isPreview by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        readExtrasFrom(savedInstanceState, intent)

        val container = (application as CadenceApplication).container

        setContent {
            val prefs by container.userPreferencesRepository.userPreferencesFlow
                .collectAsStateWithLifecycle(initialValue = UserPreferences())
            val scope = rememberCoroutineScope()

            var appIconBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
            LaunchedEffect(blockedPackage) {
                appIconBitmap = if (blockedPackage.isNotBlank()) {
                    container.installedAppsRepository.loadAppIcon(blockedPackage)
                } else {
                    null
                }
            }

            val resolvedType = runCatching { ShieldRuleType.valueOf(ruleTypeName) }
                .getOrDefault(ShieldRuleType.SCHEDULED)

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
                        val window = (view.context as? Activity)?.window ?: return@SideEffect
                        val controller = WindowCompat.getInsetsController(window, view)
                        controller.isAppearanceLightStatusBars = false
                        controller.isAppearanceLightNavigationBars = false
                    }
                }

                // Back gesture returns cleanly to Home launcher rather than blocked app
                BackHandler(enabled = true) {
                    navigateToHomeLauncher()
                }

                ShieldBlockScreen(
                    appLabel = appLabel,
                    appIcon = appIconBitmap,
                    ruleTitle = ruleTitle,
                    ruleType = resolvedType,
                    reasonSubtitle = reasonSubtitle,
                    gracePassesRemaining = gracePassesRemaining,
                    isPreview = isPreview,
                    soundEngine = container.soundEngine,
                    hapticsEngine = container.hapticsEngine,
                    onOpenHabitInCadence = {
                        container.soundEngine.playSoftTap()
                        val openIntent = Intent(this@ShieldBlockActivity, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP
                            putExtra(MainActivity.EXTRA_OPEN_TAB, "TODAY")
                            if (linkedHabitId > 0L) {
                                putExtra(MainActivity.EXTRA_LINKED_HABIT_ID, linkedHabitId)
                            }
                        }
                        startActivity(openIntent)
                        finish()
                    },
                    onBackToHome = {
                        container.soundEngine.playSoftTap()
                        navigateToHomeLauncher()
                    },
                    onGrantGracePass = { onDone ->
                        scope.launch {
                            if (!isPreview && ruleId > 0L) {
                                container.cadenceRepository.grantShieldGracePass(ruleId)
                            }
                            delay(340L)
                            onDone()
                            finish()
                        }
                    },
                )
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(EXTRA_RULE_ID, ruleId)
        outState.putString(EXTRA_RULE_TITLE, ruleTitle)
        outState.putString(EXTRA_RULE_TYPE, ruleTypeName)
        outState.putString(EXTRA_BLOCKED_PACKAGE, blockedPackage)
        outState.putString(EXTRA_APP_LABEL, appLabel)
        outState.putString(EXTRA_REASON_SUBTITLE, reasonSubtitle)
        outState.putLong(EXTRA_LINKED_HABIT_ID, linkedHabitId)
        outState.putInt(EXTRA_GRACE_PASSES_REMAINING, gracePassesRemaining)
        outState.putBoolean(EXTRA_IS_PREVIEW, isPreview)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readExtrasFrom(null, intent)
    }

    private fun readExtrasFrom(savedState: Bundle?, intent: Intent) {
        ruleId = savedState?.getLong(EXTRA_RULE_ID) ?: intent.getLongExtra(EXTRA_RULE_ID, -1L)
        ruleTitle = savedState?.getString(EXTRA_RULE_TITLE)
            ?: intent.getStringExtra(EXTRA_RULE_TITLE).orEmpty().ifEmpty { "Focus Shield" }
        ruleTypeName = savedState?.getString(EXTRA_RULE_TYPE)
            ?: intent.getStringExtra(EXTRA_RULE_TYPE).orEmpty().ifEmpty { ShieldRuleType.SCHEDULED.name }
        blockedPackage = savedState?.getString(EXTRA_BLOCKED_PACKAGE)
            ?: intent.getStringExtra(EXTRA_BLOCKED_PACKAGE).orEmpty()
        appLabel = savedState?.getString(EXTRA_APP_LABEL)
            ?: intent.getStringExtra(EXTRA_APP_LABEL).orEmpty().ifEmpty { "Selected App" }
        reasonSubtitle = savedState?.getString(EXTRA_REASON_SUBTITLE)
            ?: intent.getStringExtra(EXTRA_REASON_SUBTITLE).orEmpty().ifEmpty { "Focus rule active" }
        linkedHabitId = savedState?.getLong(EXTRA_LINKED_HABIT_ID)
            ?: intent.getLongExtra(EXTRA_LINKED_HABIT_ID, -1L)
        gracePassesRemaining = savedState?.getInt(EXTRA_GRACE_PASSES_REMAINING)
            ?: intent.getIntExtra(EXTRA_GRACE_PASSES_REMAINING, 2)
        isPreview = savedState?.getBoolean(EXTRA_IS_PREVIEW)
            ?: intent.getBooleanExtra(EXTRA_IS_PREVIEW, false)
    }

    private fun navigateToHomeLauncher() {
        runCatching {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(homeIntent)
        }
        finish()
    }

    companion object {
        private const val EXTRA_RULE_ID = "extra_shield_rule_id"
        private const val EXTRA_RULE_TITLE = "extra_shield_rule_title"
        private const val EXTRA_RULE_TYPE = "extra_shield_rule_type"
        private const val EXTRA_BLOCKED_PACKAGE = "extra_shield_blocked_pkg"
        private const val EXTRA_APP_LABEL = "extra_shield_app_label"
        private const val EXTRA_REASON_SUBTITLE = "extra_shield_reason"
        private const val EXTRA_LINKED_HABIT_ID = "extra_shield_linked_habit_id"
        private const val EXTRA_GRACE_PASSES_REMAINING = "extra_shield_grace_remaining"
        private const val EXTRA_IS_PREVIEW = "extra_shield_is_preview"

        fun createIntent(
            context: Context,
            decision: ShieldBlockDecision,
            appLabel: String,
            isPreview: Boolean = false,
        ): Intent = Intent(context, ShieldBlockActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_RULE_ID, decision.ruleId)
            putExtra(EXTRA_RULE_TITLE, decision.ruleTitle)
            putExtra(EXTRA_RULE_TYPE, decision.ruleType.name)
            putExtra(EXTRA_BLOCKED_PACKAGE, decision.blockedPackage)
            putExtra(EXTRA_APP_LABEL, appLabel)
            putExtra(EXTRA_REASON_SUBTITLE, decision.reasonSubtitle)
            putExtra(EXTRA_LINKED_HABIT_ID, decision.linkedHabitId ?: -1L)
            putExtra(EXTRA_GRACE_PASSES_REMAINING, decision.gracePassesRemainingToday)
            putExtra(EXTRA_IS_PREVIEW, isPreview)
        }
    }
}

@Composable
private fun ShieldBlockScreen(
    appLabel: String,
    appIcon: ImageBitmap?,
    ruleTitle: String,
    ruleType: ShieldRuleType,
    reasonSubtitle: String,
    gracePassesRemaining: Int,
    isPreview: Boolean,
    soundEngine: CadenceSoundEngine,
    hapticsEngine: HapticsEngine,
    onOpenHabitInCadence: () -> Unit,
    onBackToHome: () -> Unit,
    onGrantGracePass: (onDone: () -> Unit) -> Unit,
) {
    val colors = LocalCadenceColors.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    val motion = LocalCadenceMotion.current

    val tone = when (ruleType) {
        ShieldRuleType.SCHEDULED -> HabitColorTone.PLUM
        ShieldRuleType.DAILY_LIMIT -> HabitColorTone.BRONZE
        ShieldRuleType.HABIT_GATED -> HabitColorTone.TEAL
    }
    val toneSpec = colors.tonalBento(tone)
    val primaryInteraction = remember { MutableInteractionSource() }

    val passesAvailable = gracePassesRemaining > 0
    var isHoldingGrace by remember { mutableStateOf(false) }
    var graceHoldProgress by remember { mutableFloatStateOf(0f) }
    var graceGranted by remember { mutableStateOf(false) }

    LaunchedEffect(isHoldingGrace) {
        if (isHoldingGrace && !graceGranted && passesAvailable) {
            val durationNs = 3_000_000_000.0
            var lastBucket = -1
            var lastTimeNs = withFrameNanos { it }
            while (isHoldingGrace && !graceGranted) {
                val nowNs = withFrameNanos { it }
                val deltaNs = (nowNs - lastTimeNs).coerceAtLeast(0L)
                lastTimeNs = nowNs
                val next = (graceHoldProgress + (deltaNs / durationNs).toFloat()).coerceIn(0f, 1f)
                graceHoldProgress = next
                val bucket = (next * 6f).toInt()
                if (bucket in 1..5 && bucket != lastBucket) {
                    lastBucket = bucket
                    soundEngine.playDetentTick()
                }
                if (next >= 1f) {
                    graceGranted = true
                    isHoldingGrace = false
                    soundEngine.playToggle(true)
                    onGrantGracePass {}
                }
            }
        }
    }

    LaunchedEffect(isHoldingGrace, graceGranted) {
        if (!isHoldingGrace && !graceGranted && graceHoldProgress > 0f) {
            graceHoldProgress = 0f
        }
    }

    val animatedSpringProgress by animateFloatAsState(
        targetValue = if (graceGranted) 1f else graceHoldProgress,
        animationSpec = motion.expressiveSpring(),
        label = "shield_grace_hold",
    )
    val displayGraceProgress = if (isHoldingGrace) graceHoldProgress else animatedSpringProgress

    val pulseAlpha: Float = if (motion.animationsEnabled) {
        val infinite = rememberInfiniteTransition(label = "shield_ambient_glow")
        val anim by infinite.animateFloat(
            initialValue = 0.20f,
            targetValue = 0.40f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "shield_glow_alpha",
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
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.5f, size.height * 0.30f)
            val radius = size.minDimension * 0.86f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        toneSpec.start.copy(alpha = pulseAlpha),
                        toneSpec.end.copy(alpha = pulseAlpha * 0.38f),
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
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = toneSpec.start.copy(alpha = 0.72f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = toneSpec.onContainer,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (isPreview) "${ruleType.label} Preview" else ruleTitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = toneSpec.onContainer,
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = colors.card,
                ) {
                    Text(
                        text = ruleType.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            // Center focal piece
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
            ) {
                if (appIcon != null) {
                    val outerShape = ScallopedCookieShape(lobes = 8, depthFraction = 0.10f)
                    Box(
                        modifier = Modifier.size(104.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(104.dp)
                                .clip(outerShape)
                                .background(toneSpec.pillContainer.copy(alpha = 0.12f)),
                        )
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(outerShape)
                                .background(toneSpec.pillContainer.copy(alpha = 0.22f)),
                        )
                        Box(
                            modifier = Modifier
                                .size(78.dp)
                                .clip(ScallopedCookieShape(lobes = 8, depthFraction = 0.11f))
                                .background(colors.card),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                bitmap = appIcon,
                                contentDescription = appLabel,
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape),
                            )
                        }
                    }
                } else {
                    ScallopedHaloBadge(
                        icon = Icons.Rounded.Shield,
                        badgeColor = toneSpec.start,
                        iconTint = toneSpec.onContainer,
                        haloColor = toneSpec.pillContainer,
                        badgeSize = 84.dp,
                        iconSize = 36.dp,
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "$appLabel is paused",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )

                    Surface(
                        shape = CircleShape,
                        color = colors.card,
                    ) {
                        Text(
                            text = reasonSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            // Bottom Primary Action + 3-second Grace Pass Hold
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = {
                        if (ruleType == ShieldRuleType.HABIT_GATED) {
                            onOpenHabitInCadence()
                        } else {
                            onBackToHome()
                        }
                    },
                    interactionSource = primaryInteraction,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFB4B8FF),
                        contentColor = Color(0xFF181A45),
                    ),
                    contentPadding = PaddingValues(vertical = 16.dp, horizontal = 20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .tactilePressScale(interactionSource = primaryInteraction),
                ) {
                    Icon(
                        imageVector = if (ruleType == ShieldRuleType.HABIT_GATED) {
                            Icons.AutoMirrored.Rounded.ArrowForward
                        } else {
                            Icons.Rounded.Home
                        },
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (ruleType == ShieldRuleType.HABIT_GATED) {
                            "Open Cadence & Complete Habit"
                        } else {
                            "Back to Home"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }

                val graceCardBg by animateColorAsState(
                    targetValue = when {
                        graceGranted -> colors.emerald
                        isHoldingGrace -> colors.elevated
                        else -> colors.card
                    },
                    label = "grace_card_bg",
                )
                val graceFg = if (graceGranted) {
                    colors.onEmerald
                } else if (!passesAvailable) {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.onSurface
                }

                val remainingSec = ((1f - displayGraceProgress) * 3f).coerceIn(0f, 3f)
                val countdownText = String.format(Locale.US, "%.1fs", remainingSec)
                val quotaText = when {
                    graceGranted -> "Active 5m"
                    !passesAvailable -> "0 left today"
                    isHoldingGrace -> countdownText
                    else -> "$gracePassesRemaining left today"
                }

                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = graceCardBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .pointerInput(passesAvailable, graceGranted) {
                            if (!passesAvailable || graceGranted) return@pointerInput
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                isHoldingGrace = true
                                hapticsEngine.heavyDetent()
                                waitForUpOrCancellation()
                                isHoldingGrace = false
                            }
                        },
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = if (graceGranted) {
                                        Icons.Rounded.CheckCircle
                                    } else {
                                        Icons.Rounded.Timer
                                    },
                                    contentDescription = null,
                                    tint = graceFg,
                                    modifier = Modifier.size(19.dp),
                                )
                                AnimatedContent(
                                    targetState = Triple(graceGranted, passesAvailable, isHoldingGrace),
                                    label = "grace_label_anim",
                                ) { (granted, available, holding) ->
                                    val label = when {
                                        granted -> "5-min Grace Pass Active"
                                        !available -> "Daily grace passes used"
                                        holding -> "Keep holding..."
                                        else -> "Hold 3s for 5-min Grace Pass"
                                    }
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = graceFg,
                                    )
                                }
                            }

                            Text(
                                text = quotaText,
                                style = cadenceTabularMetricStyle(
                                    fontFamily = fontFamily,
                                    sizeSp = 12.5f,
                                    fontScale = fontScale,
                                    weight = FontWeight.SemiBold,
                                ),
                                color = if (graceGranted) {
                                    colors.lime
                                } else if (passesAvailable) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                },
                            )
                        }

                        WavyProgressIndicator(
                            progress = displayGraceProgress,
                            activeColor = if (graceGranted) colors.lime else MaterialTheme.colorScheme.primary,
                            trackColor = colors.nestedPill,
                            showPercentage = false,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))
            }
        }
    }
}
