package com.cadence.routine.feature.onboarding

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cadence.routine.core.audio.CadenceSoundEngine
import com.cadence.routine.core.designsystem.FourLeafCloverShape
import com.cadence.routine.core.designsystem.LocalCadenceColors
import com.cadence.routine.core.designsystem.LocalCadenceFontFamily
import com.cadence.routine.core.designsystem.LocalCadenceFontScale
import com.cadence.routine.core.designsystem.LocalCadenceGlassStyle
import com.cadence.routine.core.designsystem.LocalCadenceMotion
import com.cadence.routine.core.designsystem.ScallopedCookieShape
import com.cadence.routine.core.designsystem.cadenceTabularMetricStyle
import com.cadence.routine.core.designsystem.components.CadenceGlassSurface
import com.cadence.routine.core.designsystem.components.LiquidBackdropHost
import com.cadence.routine.core.designsystem.components.ScallopedHaloBadge
import com.cadence.routine.core.designsystem.components.SurfaceBentoCard
import com.cadence.routine.core.designsystem.components.TonalBentoCard
import com.cadence.routine.core.designsystem.components.WavyProgressIndicator
import com.cadence.routine.core.designsystem.components.tactilePressScale
import com.cadence.routine.core.designsystem.glass.rememberLiquidBackdropState
import com.cadence.routine.core.haptics.HapticsEngine
import com.cadence.routine.core.permissions.CadencePermissions
import com.cadence.routine.core.permissions.PermissionsHubRows
import com.cadence.routine.core.permissions.RestrictedPermissionTarget
import com.cadence.routine.core.permissions.RestrictedSettingsGuideSheet
import com.cadence.routine.data.local.HabitColorTone
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.StrictnessTier
import com.cadence.routine.data.preferences.GlassStyle
import com.cadence.routine.data.preferences.ThemeMode
import com.cadence.routine.data.preferences.UserPreferences
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun OnboardingScreen(
    preferences: UserPreferences,
    viewModel: OnboardingViewModel,
    soundEngine: CadenceSoundEngine,
    hapticsEngine: HapticsEngine,
    onSelectTheme: (ThemeMode) -> Unit,
    onSkipOnboarding: () -> Unit,
    onCompleteOnboarding: (showSpotlight: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalCadenceColors.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    val motion = LocalCadenceMotion.current
    val scope = rememberCoroutineScope()
    val hydrationState by viewModel.uiState.collectAsStateWithLifecycle()
    val totalPages = 5
    val pagerState = rememberPagerState(pageCount = { totalPages })
    val hazeState = remember { HazeState() }
    val skipInteraction = remember { MutableInteractionSource() }
    val nextInteraction = remember { MutableInteractionSource() }
    val saveInteraction = remember { MutableInteractionSource() }
    val startInteraction = remember { MutableInteractionSource() }
    var restrictedGuideTarget by remember { mutableStateOf<RestrictedPermissionTarget?>(null) }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .drop(1)
            .collect {
                soundEngine.playDetentTick()
            }
    }

    val blurRadius by animateDpAsState(
        targetValue = if (
            restrictedGuideTarget != null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            motion.animationsEnabled
        ) {
            14.dp
        } else {
            0.dp
        },
        animationSpec = tween(durationMillis = if (motion.animationsEnabled) 200 else 0),
        label = "onboarding_guide_blur",
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
            .then(
                if (blurRadius > 0.dp) {
                    Modifier.blur(radius = blurRadius, edgeTreatment = BlurredEdgeTreatment.Rectangle)
                } else {
                    Modifier
                },
            ),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            val liquidBackdropState = rememberLiquidBackdropState()
            LiquidBackdropHost(
                key = "onboarding",
                hazeState = hazeState,
                liquidBackdropState = liquidBackdropState,
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.canvas),
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
                    when (page) {
                        0 -> WelcomeThemePage(
                            activeTheme = preferences.themeMode,
                            onSelectTheme = { mode ->
                                soundEngine.playSoftTap()
                                onSelectTheme(mode)
                            },
                        )

                        1 -> FrequencyModesPage()

                        2 -> StrictnessDemoPage(
                            soundEngine = soundEngine,
                            hapticsEngine = hapticsEngine,
                        )

                        3 -> HydrationSetupPage(
                            state = hydrationState,
                            soundEngine = soundEngine,
                            onStartMinutesChanged = viewModel::setStartTimeMinutes,
                            onEndMinutesChanged = viewModel::setEndTimeMinutes,
                            onGlassSizeChanged = viewModel::setGlassSizeMl,
                            onStepGlasses = viewModel::stepTargetGlasses,
                            onIntervalChanged = viewModel::setIntervalMinutes,
                            onStrictnessChanged = viewModel::setStrictness,
                        )

                        4 -> PermissionsHubPage(
                            soundEngine = soundEngine,
                            simulateMissingPermissions = preferences.simulateMissingPermissions,
                            onOpenRestrictedGuide = { target -> restrictedGuideTarget = target },
                        )
                    }
                }
            }

            // Top floating glass bar with tabular indicator and always-visible Skip pill
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                CadenceGlassSurface(
                    shape = CircleShape,
                    solidColor = colors.card,
                    liquidBlurRadius = 7.dp,
                    hazeState = hazeState,
                    backdropState = liquidBackdropState,
                    modifier = Modifier.shadow(elevation = 6.dp, shape = CircleShape, clip = false),
                ) {
                    Text(
                        text = "${pagerState.currentPage + 1} / $totalPages",
                        style = cadenceTabularMetricStyle(
                            fontFamily = fontFamily,
                            sizeSp = 12.5f,
                            fontScale = fontScale,
                            weight = FontWeight.SemiBold,
                        ),
                        color = if (LocalCadenceGlassStyle.current != GlassStyle.SOLID) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }

                CadenceGlassSurface(
                    shape = CircleShape,
                    solidColor = colors.card,
                    liquidBlurRadius = 7.dp,
                    hazeState = hazeState,
                    backdropState = liquidBackdropState,
                    modifier = Modifier
                        .tactilePressScale(interactionSource = skipInteraction)
                        .shadow(elevation = 6.dp, shape = CircleShape, clip = false)
                        .clickable(
                            interactionSource = skipInteraction,
                            indication = null,
                        ) {
                            soundEngine.playSoftTap()
                            onSkipOnboarding()
                        },
                ) {
                    Text(
                        text = "Skip",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                    )
                }
            }
        }

        // Dedicated bottom navigation Column — guarantees zero CTA/pager indicator overlap
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when (pagerState.currentPage) {
                3 -> {
                    Button(
                        onClick = {
                            viewModel.saveHydrationAndContinue {
                                soundEngine.playHabitComplete()
                                scope.launch {
                                    pagerState.animateScrollToPage(4)
                                }
                            }
                        },
                        enabled = !hydrationState.isSaving,
                        interactionSource = saveInteraction,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        contentPadding = PaddingValues(vertical = 16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .tactilePressScale(interactionSource = saveInteraction),
                    ) {
                        Text(
                            text = if (hydrationState.isSaving) "Saving..." else "Save Hydration & Continue",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp),
                        )
                    }

                    OnboardingPagerDots(
                        totalPages = totalPages,
                        currentPage = pagerState.currentPage,
                        onSelectPage = { index ->
                            soundEngine.playTabSelect(index)
                            scope.launch { pagerState.animateScrollToPage(index) }
                        },
                    )
                }

                4 -> {
                    Button(
                        onClick = {
                            soundEngine.playHabitComplete()
                            onCompleteOnboarding(hydrationState.hydrationSaved)
                        },
                        interactionSource = startInteraction,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        contentPadding = PaddingValues(vertical = 16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .tactilePressScale(interactionSource = startInteraction),
                    ) {
                        Text(
                            text = "Start Using Cadence",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp),
                        )
                    }

                    OnboardingPagerDots(
                        totalPages = totalPages,
                        currentPage = pagerState.currentPage,
                        onSelectPage = { index ->
                            soundEngine.playTabSelect(index)
                            scope.launch { pagerState.animateScrollToPage(index) }
                        },
                    )
                }

                else -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        OnboardingPagerDots(
                            totalPages = totalPages,
                            currentPage = pagerState.currentPage,
                            onSelectPage = { index ->
                                soundEngine.playTabSelect(index)
                                scope.launch { pagerState.animateScrollToPage(index) }
                            },
                        )

                        Button(
                            onClick = {
                                soundEngine.playTabSelect(pagerState.currentPage + 1)
                                scope.launch {
                                    pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                }
                            },
                            interactionSource = nextInteraction,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                            modifier = Modifier.tactilePressScale(interactionSource = nextInteraction),
                        ) {
                            Text(
                                text = "Next",
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    restrictedGuideTarget?.let { target ->
        RestrictedSettingsGuideSheet(
            target = target,
            soundEngine = soundEngine,
            onDismiss = { restrictedGuideTarget = null },
        )
    }
}

@Composable
private fun OnboardingPagerDots(
    totalPages: Int,
    currentPage: Int,
    onSelectPage: (Int) -> Unit,
) {
    val colors = LocalCadenceColors.current
    val motion = LocalCadenceMotion.current

    Surface(
        shape = CircleShape,
        color = colors.card,
        tonalElevation = 2.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(totalPages) { index ->
                val active = currentPage == index
                val width by animateDpAsState(
                    targetValue = if (active) 28.dp else 9.dp,
                    animationSpec = motion.expressiveSpring(),
                    label = "pager_dot_width",
                )
                val dotColor by animateColorAsState(
                    targetValue = if (active) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        colors.nestedPill
                    },
                    animationSpec = motion.expressiveSpring(),
                    label = "pager_dot_color",
                )
                Box(
                    modifier = Modifier
                        .height(9.dp)
                        .width(width)
                        .clip(CircleShape)
                        .background(dotColor)
                        .clickable { onSelectPage(index) },
                )
            }
        }
    }
}

@Composable
private fun WelcomeThemePage(
    activeTheme: ThemeMode,
    onSelectTheme: (ThemeMode) -> Unit,
) {
    val colors = LocalCadenceColors.current
    val previewThemes = listOf(
        ThemeOption(ThemeMode.OLED, "OLED", Icons.Rounded.Bedtime, "Pure black"),
        ThemeOption(ThemeMode.DARK, "Dark", Icons.Rounded.Bedtime, "Deep slate"),
        ThemeOption(ThemeMode.DUSK, "Dusk", Icons.Rounded.GraphicEq, "Night indigo"),
        ThemeOption(ThemeMode.LIGHT, "Light", Icons.Rounded.WbSunny, "Crisp day"),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 66.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        TonalBentoCard(
            tone = HabitColorTone.PLUM,
            cornerRadius = 28.dp,
            watermarkShape = ScallopedCookieShape(lobes = 8, depthFraction = 0.12f),
        ) { spec ->
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    ScallopedHaloBadge(
                        icon = Icons.Rounded.GraphicEq,
                        badgeColor = spec.pillContainer,
                        iconTint = spec.onPill,
                        haloColor = spec.pillContainer,
                        badgeSize = 54.dp,
                        iconSize = 26.dp,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Cadence",
                            style = MaterialTheme.typography.titleSmall,
                            color = spec.subtleText,
                        )
                        Text(
                            text = "Routines that feel tactile.",
                            style = MaterialTheme.typography.headlineMedium,
                            color = spec.onContainer,
                        )
                    }
                }

                Text(
                    text = "Track hydration windows, daily anchors, and weekly deep-focus rituals with zero visual noise.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = spec.subtleText,
                )

                WavyProgressIndicator(
                    progress = 0.68f,
                    activeColor = spec.pillContainer,
                    trackColor = if (colors.isDark) Color.Black.copy(alpha = 0.25f) else spec.onContainer.copy(alpha = 0.14f),
                    percentageColor = spec.onContainer,
                    showPercentage = true,
                )
            }
        }

        Text(
            text = "Choose your canvas",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            previewThemes.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    pair.forEach { option ->
                        val selected = activeTheme == option.mode ||
                            (activeTheme == ThemeMode.SYSTEM && option.mode == ThemeMode.DARK)
                        val containerBg by animateColorAsState(
                            targetValue = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                colors.card
                            },
                            label = "theme_preview_card",
                        )
                        val fg = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                        val subFg = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }

                        val cardInteraction = remember { MutableInteractionSource() }
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = containerBg,
                            modifier = Modifier
                                .weight(1f)
                                .tactilePressScale(interactionSource = cardInteraction)
                                .clip(RoundedCornerShape(24.dp))
                                .clickable(
                                    interactionSource = cardInteraction,
                                    indication = null,
                                ) { onSelectTheme(option.mode) },
                        ) {
                            Row(
                                modifier = Modifier.padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(
                                            if (selected) {
                                                ScallopedCookieShape(lobes = 8)
                                            } else {
                                                CircleShape
                                            },
                                        )
                                        .background(
                                            if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                colors.nestedPill
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = option.icon,
                                        contentDescription = null,
                                        tint = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Column {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = fg,
                                    )
                                    Text(
                                        text = option.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = subFg,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class ThemeOption(
    val mode: ThemeMode,
    val label: String,
    val icon: ImageVector,
    val subtitle: String,
)

@Composable
private fun FrequencyModesPage() {
    val colors = LocalCadenceColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 66.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "Three Cadence rhythms",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = "Built around real schedules, not noisy lists.",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )

        TonalBentoCard(
            tone = HabitColorTone.ROYAL_BLUE,
            cornerRadius = 26.dp,
            watermarkShape = ScallopedCookieShape(lobes = 8, depthFraction = 0.11f),
        ) { spec ->
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ScallopedHaloBadge(
                            icon = Icons.Rounded.WaterDrop,
                            badgeColor = spec.pillContainer,
                            iconTint = spec.onPill,
                            haloColor = spec.pillContainer,
                            badgeSize = 42.dp,
                            iconSize = 19.dp,
                        )
                        Column {
                            Text(
                                text = "Hydration Window",
                                style = MaterialTheme.typography.titleMedium,
                                color = spec.onContainer,
                            )
                            Text(
                                text = "08:00 - 24:00  •  Every 90m",
                                style = MaterialTheme.typography.bodySmall,
                                color = spec.subtleText,
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = spec.onContainer.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = "Interval",
                            style = MaterialTheme.typography.labelSmall,
                            color = spec.onContainer,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                        )
                    }
                }

                WavyProgressIndicator(
                    progress = 0.625f,
                    activeColor = spec.pillContainer,
                    trackColor = if (colors.isDark) Color.Black.copy(alpha = 0.25f) else spec.onContainer.copy(alpha = 0.14f),
                    percentageColor = spec.onContainer,
                    showPercentage = true,
                )
            }
        }

        TonalBentoCard(
            tone = HabitColorTone.BRONZE,
            cornerRadius = 26.dp,
            watermarkShape = FourLeafCloverShape(),
        ) { spec ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    ScallopedHaloBadge(
                        icon = Icons.Rounded.NotificationsActive,
                        badgeColor = spec.pillContainer,
                        iconTint = spec.onPill,
                        haloColor = spec.pillContainer,
                        badgeSize = 42.dp,
                        iconSize = 19.dp,
                    )
                    Column {
                        Text(
                            text = "Evening Dry Fruits",
                            style = MaterialTheme.typography.titleMedium,
                            color = spec.onContainer,
                        )
                        Text(
                            text = "19:30 Daily cue so nutrition stays effortless",
                            style = MaterialTheme.typography.bodySmall,
                            color = spec.subtleText,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = spec.onContainer.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = "Daily",
                        style = MaterialTheme.typography.labelSmall,
                        color = spec.onContainer,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                    )
                }
            }
        }

        TonalBentoCard(
            tone = HabitColorTone.TEAL,
            cornerRadius = 26.dp,
            watermarkShape = FourLeafCloverShape(),
        ) { spec ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    ScallopedHaloBadge(
                        icon = Icons.Rounded.CalendarMonth,
                        badgeColor = spec.pillContainer,
                        iconTint = spec.onPill,
                        haloColor = spec.pillContainer,
                        badgeSize = 42.dp,
                        iconSize = 19.dp,
                    )
                    Column {
                        Text(
                            text = "Friday Content Session",
                            style = MaterialTheme.typography.titleMedium,
                            color = spec.onContainer,
                        )
                        Text(
                            text = "Appears only on scheduled weekdays",
                            style = MaterialTheme.typography.bodySmall,
                            color = spec.subtleText,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = spec.onContainer.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = "Weekly",
                        style = MaterialTheme.typography.labelSmall,
                        color = spec.onContainer,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StrictnessDemoPage(
    soundEngine: CadenceSoundEngine,
    hapticsEngine: HapticsEngine,
) {
    val colors = LocalCadenceColors.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    var isHolding by remember { mutableStateOf(false) }
    var holdProgress by remember { mutableFloatStateOf(0f) }
    var unlocked by remember { mutableStateOf(false) }
    val resetInteraction = remember { MutableInteractionSource() }

    LaunchedEffect(isHolding) {
        if (isHolding && !unlocked) {
            val totalDurationNs = 3_000_000_000.0
            var lastTickBucket = -1
            var lastTimeNs = withFrameNanos { it }
            while (isHolding && !unlocked) {
                val nowNs = withFrameNanos { it }
                val deltaNs = (nowNs - lastTimeNs).coerceAtLeast(0L)
                lastTimeNs = nowNs
                val next = (holdProgress + (deltaNs / totalDurationNs).toFloat()).coerceIn(0f, 1f)
                holdProgress = next
                val bucket = (next * 6f).toInt()
                if (bucket != lastTickBucket && next < 1f) {
                    lastTickBucket = bucket
                    soundEngine.playDetentTick()
                }
                if (next >= 1f) {
                    unlocked = true
                    isHolding = false
                    soundEngine.playHabitComplete()
                }
            }
        }
    }

    val animatedIdleProgress by animateFloatAsState(
        targetValue = if (unlocked) 1f else holdProgress,
        animationSpec = LocalCadenceMotion.current.expressiveSpring(),
        label = "hold_demo_progress",
    )
    val displayProgress = if (isHolding) holdProgress else animatedIdleProgress

    LaunchedEffect(isHolding, unlocked) {
        if (!isHolding && !unlocked && holdProgress > 0f) {
            holdProgress = 0f
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 66.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Escalating strictness",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = "Choose how firmly Cadence protects your focus.",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )

        SurfaceBentoCard(
            containerColor = colors.card,
            cornerRadius = 26.dp,
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                StrictnessLadderRow(
                    step = "01",
                    title = "Gentle",
                    subtitle = "Quiet visual alert and droplet pop",
                    icon = Icons.Rounded.NotificationsNone,
                    tint = MaterialTheme.colorScheme.primary,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = colors.nestedPill,
                )
                StrictnessLadderRow(
                    step = "02",
                    title = "Alarm",
                    subtitle = "Persistent chime until acknowledged",
                    icon = Icons.Rounded.Alarm,
                    tint = if (colors.isDark) colors.lime else colors.emerald,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = colors.nestedPill,
                )
                StrictnessLadderRow(
                    step = "03",
                    title = "Lockdown",
                    subtitle = "Full-screen focus check requiring a 3s hold",
                    icon = Icons.Rounded.Lock,
                    tint = colors.coral,
                )
            }
        }

        SurfaceBentoCard(
            containerColor = colors.card,
            cornerRadius = 28.dp,
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Interactive hold demo",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (unlocked) {
                        Surface(
                            shape = CircleShape,
                            color = colors.nestedPill,
                            modifier = Modifier
                                .tactilePressScale(interactionSource = resetInteraction)
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = resetInteraction,
                                    indication = null,
                                ) {
                                    unlocked = false
                                    holdProgress = 0f
                                    soundEngine.playUndoOrDelete()
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Reset demo",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "Reset",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }

                val pillBg by animateColorAsState(
                    targetValue = when {
                        unlocked -> colors.emerald
                        isHolding -> MaterialTheme.colorScheme.primaryContainer
                        else -> colors.nestedPill
                    },
                    label = "hold_pill_bg",
                )
                val pillFg = when {
                    unlocked -> colors.onEmerald
                    isHolding -> MaterialTheme.colorScheme.onPrimaryContainer
                    else -> MaterialTheme.colorScheme.onSurface
                }

                val remainingSec = ((1f - displayProgress) * 3f).coerceIn(0f, 3f)
                val remainingFormatted = String.format(Locale.US, "%.1fs", remainingSec)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(pillBg)
                        .pointerInput(unlocked) {
                            if (unlocked) return@pointerInput
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                isHolding = true
                                hapticsEngine.heavyDetent()
                                waitForUpOrCancellation()
                                isHolding = false
                            }
                        }
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = if (unlocked) Icons.Rounded.CheckCircle else Icons.Rounded.TouchApp,
                                    contentDescription = null,
                                    tint = pillFg,
                                    modifier = Modifier.size(22.dp),
                                )
                                AnimatedContent(
                                    targetState = unlocked,
                                    label = "hold_demo_label",
                                ) { done ->
                                    Text(
                                        text = when {
                                            done -> "Lockdown Dismissed"
                                            isHolding -> "Keep Holding..."
                                            else -> "Press & Hold 3s to Dismiss"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = pillFg,
                                    )
                                }
                            }

                            Text(
                                text = if (unlocked) "Done" else remainingFormatted,
                                style = cadenceTabularMetricStyle(
                                    fontFamily = fontFamily,
                                    sizeSp = 13f,
                                    fontScale = fontScale,
                                    weight = FontWeight.SemiBold,
                                ),
                                color = if (unlocked) colors.lime else MaterialTheme.colorScheme.primary,
                            )
                        }

                        WavyProgressIndicator(
                            progress = displayProgress,
                            activeColor = if (unlocked) colors.lime else MaterialTheme.colorScheme.primary,
                            trackColor = colors.card.copy(alpha = 0.65f),
                            showPercentage = false,
                        )
                    }
                }

                Text(
                    text = "Releasing early springs the wave back. Intentional effort breaks mindless snoozing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun StrictnessLadderRow(
    step: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
) {
    val colors = LocalCadenceColors.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(colors.nestedPill),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = step,
            style = cadenceTabularMetricStyle(
                fontFamily = fontFamily,
                sizeSp = 12.5f,
                fontScale = fontScale,
                weight = FontWeight.SemiBold,
            ),
            color = tint,
        )
    }
}

@Composable
private fun HydrationSetupPage(
    state: OnboardingHydrationUiState,
    soundEngine: CadenceSoundEngine,
    onStartMinutesChanged: (Int) -> Unit,
    onEndMinutesChanged: (Int) -> Unit,
    onGlassSizeChanged: (Int) -> Unit,
    onStepGlasses: (Int) -> Unit,
    onIntervalChanged: (Int) -> Unit,
    onStrictnessChanged: (StrictnessTier) -> Unit,
) {
    val context = LocalContext.current
    val colors = LocalCadenceColors.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    val motion = LocalCadenceMotion.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 66.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Hydration setup",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = "Set Up Your Hydration Tracker",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "Tailor your daily water window and reminders so your home screen starts ready.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        SurfaceBentoCard(
            containerColor = colors.card,
            cornerRadius = 28.dp,
            watermarkShape = ScallopedCookieShape(lobes = 8, depthFraction = 0.11f),
            watermarkColor = MaterialTheme.colorScheme.primary,
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // Header with scalloped badge + live goal summary
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val plumSpec = colors.tonalBento(HabitColorTone.PLUM)
                    ScallopedHaloBadge(
                        icon = Icons.Rounded.WaterDrop,
                        badgeColor = plumSpec.start,
                        iconTint = plumSpec.onContainer,
                        haloColor = plumSpec.pillContainer,
                        badgeSize = 46.dp,
                        iconSize = 21.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Daily Hydration Goal",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = String.format(
                                Locale.US,
                                "%d glasses  •  %,d ml",
                                state.targetGlasses,
                                state.dailyGoalMl,
                            ),
                            style = cadenceTabularMetricStyle(
                                fontFamily = fontFamily,
                                sizeSp = 13f,
                                fontScale = fontScale,
                                weight = FontWeight.SemiBold,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                // Active Window
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Active window",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OnboardingTimePill(
                            label = "Start",
                            minutes = state.startTimeMinutes,
                            onClick = {
                                val h = (state.startTimeMinutes / 60).coerceIn(0, 23)
                                val m = state.startTimeMinutes % 60
                                TimePickerDialog(
                                    context,
                                    { _, pickedH, pickedM ->
                                        soundEngine.playSoftTap()
                                        onStartMinutesChanged(pickedH * 60 + pickedM)
                                    },
                                    h,
                                    m,
                                    true,
                                ).show()
                            },
                            modifier = Modifier.weight(1f),
                        )
                        OnboardingTimePill(
                            label = "End",
                            minutes = state.endTimeMinutes,
                            onClick = {
                                val h = (state.endTimeMinutes / 60).coerceIn(0, 23)
                                val m = state.endTimeMinutes % 60
                                TimePickerDialog(
                                    context,
                                    { _, pickedH, pickedM ->
                                        soundEngine.playSoftTap()
                                        onEndMinutesChanged(pickedH * 60 + pickedM)
                                    },
                                    h,
                                    m,
                                    true,
                                ).show()
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Glass size + Daily Glasses Stepper
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Glass size & daily glasses",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(250, 300, 500).forEach { ml ->
                            val selected = state.glassSizeMl == ml
                            val bg by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    colors.nestedPill
                                },
                                animationSpec = motion.expressiveSpring(),
                                label = "glass_ml_chip",
                            )
                            val fg = if (selected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                            Surface(
                                shape = CircleShape,
                                color = bg,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .clickable {
                                        soundEngine.playHydrationDroplet()
                                        onGlassSizeChanged(ml)
                                    },
                            ) {
                                Text(
                                    text = "$ml ml",
                                    style = cadenceTabularMetricStyle(
                                        fontFamily = fontFamily,
                                        sizeSp = 13f,
                                        fontScale = fontScale,
                                        weight = FontWeight.SemiBold,
                                    ),
                                    color = fg,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 10.dp),
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = colors.nestedPill,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = "${state.targetGlasses} glasses daily",
                                    style = cadenceTabularMetricStyle(
                                        fontFamily = fontFamily,
                                        sizeSp = 15f,
                                        fontScale = fontScale,
                                        weight = FontWeight.SemiBold,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = String.format(Locale.US, "Daily target: %,d ml", state.dailyGoalMl),
                                    style = cadenceTabularMetricStyle(
                                        fontFamily = fontFamily,
                                        sizeSp = 12f,
                                        fontScale = fontScale,
                                        weight = FontWeight.Medium,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OnboardingStepperButton(
                                    icon = Icons.Rounded.Remove,
                                    contentDescription = "Fewer glasses",
                                    enabled = state.targetGlasses > 1,
                                    onClick = {
                                        soundEngine.playDetentTick()
                                        onStepGlasses(-1)
                                    },
                                )
                                Text(
                                    text = "${state.targetGlasses}",
                                    style = cadenceTabularMetricStyle(
                                        fontFamily = fontFamily,
                                        sizeSp = 16f,
                                        fontScale = fontScale,
                                        weight = FontWeight.Bold,
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                OnboardingStepperButton(
                                    icon = Icons.Rounded.Add,
                                    contentDescription = "More glasses",
                                    enabled = state.targetGlasses < 20,
                                    onClick = {
                                        soundEngine.playDetentTick()
                                        onStepGlasses(1)
                                    },
                                )
                            }
                        }
                    }
                }

                // Reminder Cadence
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Reminder cadence",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            60 to "Every 60m",
                            90 to "Every 90m",
                            120 to "Every 2h",
                        ).forEach { (mins, label) ->
                            val selected = state.intervalMinutes == mins
                            val bg by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    colors.nestedPill
                                },
                                animationSpec = motion.expressiveSpring(),
                                label = "cadence_chip_bg",
                            )
                            val fg = if (selected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                            Surface(
                                shape = CircleShape,
                                color = bg,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .clickable {
                                        soundEngine.playSoftTap()
                                        onIntervalChanged(mins)
                                    },
                            ) {
                                Text(
                                    text = label,
                                    style = cadenceTabularMetricStyle(
                                        fontFamily = fontFamily,
                                        sizeSp = 12.5f,
                                        fontScale = fontScale,
                                        weight = FontWeight.SemiBold,
                                    ),
                                    color = fg,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 10.dp),
                                )
                            }
                        }
                    }
                }

                // Reminder Strictness 3-way segmented pill
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Reminder strictness",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        shape = CircleShape,
                        color = colors.nestedPill,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            StrictnessTier.entries.forEach { tier ->
                                val selected = state.strictness == tier
                                val bg by animateColorAsState(
                                    targetValue = if (selected) {
                                        when (tier) {
                                            StrictnessTier.GENTLE -> MaterialTheme.colorScheme.primary
                                            StrictnessTier.ALARM -> colors.lime
                                            StrictnessTier.LOCKDOWN -> colors.coral
                                        }
                                    } else {
                                        Color.Transparent
                                    },
                                    animationSpec = motion.expressiveSpring(),
                                    label = "onb_strictness_bg",
                                )
                                val fg = if (selected) {
                                    when (tier) {
                                        StrictnessTier.GENTLE -> MaterialTheme.colorScheme.onPrimary
                                        StrictnessTier.ALARM -> colors.onLime
                                        StrictnessTier.LOCKDOWN -> colors.onCoral
                                    }
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(CircleShape)
                                        .background(bg)
                                        .clickable {
                                            soundEngine.playSoftTap()
                                            onStrictnessChanged(tier)
                                        }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = tier.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = fg,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = state.strictness.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingTimePill(
    label: String,
    minutes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalCadenceColors.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = colors.nestedPill,
        modifier = modifier
            .tactilePressScale(interactionSource = interactionSource)
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = HabitEntity.formatMinutes(minutes),
                style = cadenceTabularMetricStyle(
                    fontFamily = fontFamily,
                    sizeSp = 14f,
                    fontScale = fontScale,
                    weight = FontWeight.SemiBold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun OnboardingStepperButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalCadenceColors.current
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .tactilePressScale(interactionSource = interactionSource, enabled = enabled)
            .size(34.dp)
            .clip(CircleShape)
            .background(if (enabled) colors.card else colors.card.copy(alpha = 0.45f))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
            },
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun PermissionsHubPage(
    soundEngine: CadenceSoundEngine,
    simulateMissingPermissions: Boolean,
    onOpenRestrictedGuide: (RestrictedPermissionTarget) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val colors = LocalCadenceColors.current

    var permissionSnapshot by remember {
        mutableStateOf(
            CadencePermissions.snapshot(context, simulateMissing = simulateMissingPermissions),
        )
    }
    LaunchedEffect(simulateMissingPermissions) {
        permissionSnapshot = CadencePermissions.snapshot(
            context = context,
            simulateMissing = simulateMissingPermissions,
        )
    }
    var pendingRestrictedTarget by remember { mutableStateOf<RestrictedPermissionTarget?>(null) }
    var returnedRestrictedStillDenied by remember { mutableStateOf<RestrictedPermissionTarget?>(null) }
    var lastPromptStartMs by remember { mutableStateOf(0L) }

    DisposableEffect(lifecycleOwner, simulateMissingPermissions) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val updated = CadencePermissions.snapshot(
                    context = context,
                    simulateMissing = simulateMissingPermissions,
                )
                permissionSnapshot = updated
                val attempted = pendingRestrictedTarget
                if (attempted != null) {
                    val granted = when (attempted) {
                        RestrictedPermissionTarget.OVERLAY -> updated.overlayGranted
                        RestrictedPermissionTarget.USAGE_ACCESS -> updated.usageAccessGranted
                    }
                    returnedRestrictedStillDenied = if (!granted) attempted else null
                    pendingRestrictedTarget = null
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionSnapshot = CadencePermissions.snapshot(
            context = context,
            simulateMissing = simulateMissingPermissions,
        )
        val elapsedMs = System.currentTimeMillis() - lastPromptStartMs
        if (!granted && elapsedMs < 180L) {
            CadencePermissions.openAppNotificationSettings(context)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 66.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Permissions",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = "Grant only what you want active.",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "All permissions stay optional — you can adjust or enable any of these anytime in Settings or Shields.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        returnedRestrictedStillDenied?.let { deniedTarget ->
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable {
                        soundEngine.playSoftTap()
                        onOpenRestrictedGuide(deniedTarget)
                    },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Saw \"Restricted setting\" for ${deniedTarget.label}?",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = "Tap for the quick 10-second Android 13+ unlock guide",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                    ) {
                        Text(
                            text = "Guide",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        SurfaceBentoCard(
            containerColor = colors.card,
            cornerRadius = 28.dp,
        ) {
            PermissionsHubRows(
                snapshot = permissionSnapshot,
                soundEngine = soundEngine,
                iconBgColor = colors.nestedPill,
                dividerColor = colors.nestedPill,
                onShowRestrictedGuide = onOpenRestrictedGuide,
                onRestrictedAttempted = { target -> pendingRestrictedTarget = target },
                onRequestNotifications = {
                    val runtimeGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS,
                        ) == PackageManager.PERMISSION_GRANTED
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !runtimeGranted) {
                        lastPromptStartMs = System.currentTimeMillis()
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        CadencePermissions.openAppNotificationSettings(context)
                    }
                },
                modifier = Modifier.padding(20.dp),
            )
        }
    }
}
