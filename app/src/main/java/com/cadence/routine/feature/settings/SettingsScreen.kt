package com.cadence.routine.feature.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.cadence.routine.BuildConfig
import com.cadence.routine.core.alarm.ActiveQuietState
import com.cadence.routine.core.alarm.QuietWindowEvaluator
import com.cadence.routine.core.audio.CadenceSoundEngine
import com.cadence.routine.core.designsystem.FourLeafCloverShape
import com.cadence.routine.core.designsystem.LocalCadenceColors
import com.cadence.routine.core.designsystem.LocalCadenceFontFamily
import com.cadence.routine.core.designsystem.LocalCadenceFontScale
import com.cadence.routine.core.designsystem.LocalCadenceMotion
import com.cadence.routine.core.designsystem.RoundedPentagonShape
import com.cadence.routine.core.designsystem.ScallopedCookieShape
import com.cadence.routine.core.designsystem.accentSpecFor
import com.cadence.routine.core.designsystem.cadenceTabularMetricStyle
import com.cadence.routine.core.designsystem.components.CadenceSnackbarData
import com.cadence.routine.core.designsystem.components.ExpressiveSwitch
import com.cadence.routine.core.designsystem.components.LiquidBackdropHost
import com.cadence.routine.core.designsystem.components.SurfaceBentoCard
import com.cadence.routine.core.designsystem.components.TonalBentoCard
import com.cadence.routine.core.designsystem.components.tactilePressScale
import com.cadence.routine.core.haptics.HapticsEngine
import com.cadence.routine.core.permissions.CadencePermissionSnapshot
import com.cadence.routine.core.permissions.CadencePermissions
import com.cadence.routine.core.permissions.PermissionsHubRows
import com.cadence.routine.core.permissions.RestrictedPermissionTarget
import com.cadence.routine.core.permissions.RestrictedSettingsGuideSheet
import com.cadence.routine.core.rewards.RewardsSummary
import com.cadence.routine.core.update.GitHubReleaseInfo
import com.cadence.routine.core.update.UpdateUiState
import com.cadence.routine.data.local.HabitColorTone
import com.cadence.routine.data.local.entity.QuietAfterWindowPolicy
import com.cadence.routine.data.local.entity.QuietWindowEntity
import com.cadence.routine.data.preferences.AccentPalette
import com.cadence.routine.data.preferences.AppFont
import com.cadence.routine.data.preferences.DockStyle
import com.cadence.routine.data.preferences.GlassStyle
import com.cadence.routine.data.preferences.PerformanceMode
import com.cadence.routine.data.preferences.SoundProfile
import com.cadence.routine.data.preferences.ThemeMode
import com.cadence.routine.data.preferences.UserPreferences
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    soundEngine: CadenceSoundEngine,
    hapticsEngine: HapticsEngine,
    rewardsSummary: RewardsSummary = RewardsSummary(),
    updateUiState: UpdateUiState = UpdateUiState.Idle,
    pendingUpdateRelease: GitHubReleaseInfo? = null,
    canInstallPackages: Boolean = true,
    onOpenRewards: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    onSheetVisibilityChanged: (Boolean) -> Unit = {},
    onCycleTheme: () -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectAccentPalette: (AccentPalette) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onSelectAppFont: (AppFont) -> Unit,
    onSelectGlassStyle: (GlassStyle) -> Unit,
    onCycleGlassStyle: () -> Unit,
    onSelectDockStyle: (DockStyle) -> Unit,
    onChangeDockScale: (Float) -> Unit,
    onChangeFontScale: (Float) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onChangeSoundVolume: (Float) -> Unit,
    onSelectSoundProfile: (SoundProfile) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleRespectRingerMode: (Boolean) -> Unit = {},
    onSelectPerformanceMode: (PerformanceMode) -> Unit,
    onToggleDisableAnimations: (Boolean) -> Unit,
    onToggleAutoUpdateNotifications: (Boolean) -> Unit = {},
    onCheckUpdatesNow: () -> Unit = {},
    onOpenUpdateSheet: () -> Unit = {},
    onSimulateUpdateSheet: () -> Unit = {},
    onTriggerUpdateNotification: () -> Unit = {},
    frozenQueueCount: Int = 0,
    quietWindows: List<QuietWindowEntity> = emptyList(),
    activeQuietState: ActiveQuietState = ActiveQuietState(),
    onToggleManualPauseQuick: () -> Unit = {},
    onApplyManualPause: (untilEpochMs: Long, policy: QuietAfterWindowPolicy) -> Unit = { _, _ -> },
    onResumeManualPauseNow: () -> Unit = {},
    onToggleQuietWindow: (Long, Boolean) -> Unit = { _, _ -> },
    onSaveQuietWindow: (QuietWindowEntity) -> Unit = {},
    onDeleteQuietWindow: (Long) -> Unit = {},
    developerLabActions: DeveloperLabActions = DeveloperLabActions(),
    onReplayTutorial: () -> Unit,
    onResetPreferences: () -> Unit,
    onShowSnackbar: (CadenceSnackbarData) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalCadenceColors.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    val motion = LocalCadenceMotion.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showAppearanceSheet by remember { mutableStateOf(false) }
    var showPerformanceSheet by remember { mutableStateOf(false) }
    var showPermissionsSheet by remember { mutableStateOf(false) }
    var showDeveloperLabSheet by remember { mutableStateOf(false) }
    var showQuietWindowsSheet by remember { mutableStateOf(false) }
    var showManualPauseSheet by remember { mutableStateOf(false) }
    var previewRestrictedGuideTarget by remember { mutableStateOf<RestrictedPermissionTarget?>(null) }
    var permissionSnapshot by remember {
        mutableStateOf(
            CadencePermissions.snapshot(
                context = context,
                simulateMissing = preferences.simulateMissingPermissions,
            ),
        )
    }
    var lastVolumeNotch by remember { mutableIntStateOf(-1) }

    LaunchedEffect(preferences.simulateMissingPermissions) {
        permissionSnapshot = CadencePermissions.snapshot(
            context = context,
            simulateMissing = preferences.simulateMissingPermissions,
        )
    }

    DisposableEffect(lifecycleOwner, preferences.simulateMissingPermissions) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionSnapshot = CadencePermissions.snapshot(
                    context = context,
                    simulateMissing = preferences.simulateMissingPermissions,
                )
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(
        showAppearanceSheet,
        showPerformanceSheet,
        showPermissionsSheet,
        showDeveloperLabSheet,
        showQuietWindowsSheet,
        showManualPauseSheet,
        previewRestrictedGuideTarget,
    ) {
        onSheetVisibilityChanged(
            showAppearanceSheet ||
                showPerformanceSheet ||
                showPermissionsSheet ||
                showDeveloperLabSheet ||
                showQuietWindowsSheet ||
                showManualPauseSheet ||
                previewRestrictedGuideTarget != null,
        )
    }
    DisposableEffect(Unit) {
        onDispose { onSheetVisibilityChanged(false) }
    }

    val accentSpec = accentSpecFor(preferences.accentPalette)
    val previewDots = listOf(
        if (colors.isDark) accentSpec.darkPrimary else accentSpec.lightPrimary,
        accentSpec.secondary,
        colors.lime,
    )

    LiquidBackdropHost(
        key = "settings",
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = 16.dp,
                bottom = 128.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
        item(key = "settings_header", contentType = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Preferences",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        // Quick Toggles 2x3 Pill Grid (borderless tonal pills)
        item(key = "quick_toggles", contentType = "quick_toggles") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickTogglePill(
                        label = "Theme",
                        status = preferences.themeMode.displayName,
                        icon = Icons.Rounded.Palette,
                        active = true,
                        onClick = {
                            soundEngine.playSoftTap()
                            onCycleTheme()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    QuickTogglePill(
                        label = "Sound",
                        status = if (preferences.soundEnabled) "On" else "Muted",
                        icon = if (preferences.soundEnabled) {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        },
                        active = preferences.soundEnabled,
                        onClick = {
                            val next = !preferences.soundEnabled
                            soundEngine.soundEnabled = next
                            onToggleSound(next)
                            soundEngine.playToggle(next)
                        },
                        modifier = Modifier.weight(1f),
                    )
                    QuickTogglePill(
                        label = "Haptics",
                        status = if (preferences.hapticsEnabled) "On" else "Off",
                        icon = Icons.Rounded.Vibration,
                        active = preferences.hapticsEnabled,
                        onClick = {
                            val next = !preferences.hapticsEnabled
                            hapticsEngine.hapticsEnabled = next
                            onToggleHaptics(next)
                            soundEngine.playToggle(next)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickTogglePill(
                        label = "Glass",
                        status = preferences.glassStyle.displayName,
                        icon = Icons.Rounded.BlurOn,
                        active = preferences.glassStyle != GlassStyle.SOLID,
                        onClick = {
                            val nextWillEnableGlass = preferences.glassStyle != GlassStyle.LIQUID_GLASS
                            soundEngine.playToggle(nextWillEnableGlass)
                            onCycleGlassStyle()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    QuickTogglePill(
                        label = "Motion",
                        status = preferences.performanceMode.displayName,
                        icon = Icons.Rounded.Bolt,
                        active = !preferences.disableAnimations,
                        onClick = {
                            soundEngine.playSoftTap()
                            showPerformanceSheet = true
                        },
                        modifier = Modifier.weight(1f),
                    )
                    QuickTogglePill(
                        label = "Text",
                        status = "${(preferences.fontScale * 100f).roundToInt()}%",
                        icon = Icons.Rounded.FormatSize,
                        active = preferences.fontScale != 1.0f,
                        onClick = {
                            soundEngine.playSoftTap()
                            val next = when {
                                preferences.fontScale < 0.95f -> 1.0f
                                preferences.fontScale < 1.08f -> 1.10f
                                else -> 0.90f
                            }
                            onChangeFontScale(next)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                // 1-Tap Pause Quick Toggle (single tap flips Pause ON/OFF; long-press or timer icon opens ManualPauseSheet)
                ManualPauseQuickToggleRow(
                    manualPauseEnabled = preferences.manualPauseEnabled,
                    manualPauseUntilEpochMs = preferences.manualPauseUntilEpochMs,
                    manualPausePolicy = preferences.resolvedManualPausePolicy(),
                    onToggleQuick = {
                        soundEngine.playToggle(!preferences.manualPauseEnabled)
                        onToggleManualPauseQuick()
                    },
                    onOpenPauseOptions = {
                        soundEngine.playSoftTap()
                        showManualPauseSheet = true
                    },
                )
            }
        }

        // Full-Width Vibrant Look & Feel Hero Bento Card
        item(key = "look_and_feel_hero", contentType = "hero_card") {
            TonalBentoCard(
                tone = HabitColorTone.PLUM,
                cornerRadius = 28.dp,
                watermarkShape = ScallopedCookieShape(lobes = 8, depthFraction = 0.12f),
                onClick = {
                    soundEngine.playSoftTap()
                    showAppearanceSheet = true
                },
            ) { spec ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            previewDots.forEach { dotColor ->
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(dotColor),
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Theme, Font & Glass",
                                style = MaterialTheme.typography.titleSmall,
                                color = spec.subtleText,
                            )
                        }

                        Text(
                            text = "Look & Feel",
                            style = MaterialTheme.typography.headlineMedium,
                            color = spec.onContainer,
                        )

                        val accentSummary = if (preferences.useDynamicColor) {
                            "Dynamic"
                        } else {
                            preferences.accentPalette.displayName
                        }
                        Text(
                            text = "${preferences.themeMode.displayName}  •  $accentSummary  •  ${preferences.appFont.displayName}  •  ${preferences.glassStyle.displayName}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = spec.subtleText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(spec.pillContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Open Look & Feel",
                            tint = spec.onPill,
                        )
                    }
                }
            }
        }

        // Quiet Schedules Bento Card (Sleep, College & Custom Windows)
        item(key = "quiet_schedules_card", contentType = "quiet_schedules") {
            TonalBentoCard(
                tone = HabitColorTone.ROYAL_BLUE,
                cornerRadius = 26.dp,
                watermarkShape = RoundedPentagonShape(),
                onClick = {
                    soundEngine.playSoftTap()
                    showQuietWindowsSheet = true
                },
                modifier = Modifier.fillMaxWidth(),
            ) { spec ->
                val enabledCount = quietWindows.count { it.isEnabled }
                val summaryText = if (activeQuietState.isActive && !activeQuietState.isManual) {
                    val endSuffix = if (activeQuietState.endsAtEpochMs > 0L) {
                        " until ${QuietWindowEvaluator.formatEpochTime(activeQuietState.endsAtEpochMs)}"
                    } else {
                        ""
                    }
                    "${activeQuietState.label} active$endSuffix  •  ${activeQuietState.effectivePolicy.label}"
                } else {
                    "$enabledCount active of ${quietWindows.size} schedules  •  Tap to configure"
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bedtime,
                                contentDescription = null,
                                tint = spec.subtleText,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Sleep & College",
                                style = MaterialTheme.typography.labelMedium,
                                color = spec.subtleText,
                            )
                        }
                        Text(
                            text = "Quiet Schedules",
                            style = MaterialTheme.typography.titleLarge,
                            color = spec.onContainer,
                        )
                        Text(
                            text = summaryText,
                            style = cadenceTabularMetricStyle(
                                fontFamily = fontFamily,
                                sizeSp = 12.5f,
                                fontScale = fontScale,
                                weight = FontWeight.Medium,
                            ),
                            color = spec.subtleText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(spec.pillContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Open Quiet Schedules",
                            tint = spec.onPill,
                        )
                    }
                }
            }
        }

        // Full-Width Sound & Haptics Bento Card (volume, 3-way Sound Profile, 4 SFX test pills)
        item(key = "sound_haptics_card", contentType = "sound_haptics") {
            TonalBentoCard(
                tone = HabitColorTone.TEAL,
                cornerRadius = 26.dp,
                watermarkShape = FourLeafCloverShape(),
                modifier = Modifier.fillMaxWidth(),
            ) { spec ->
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Sound & Haptics",
                                style = MaterialTheme.typography.titleLarge,
                                color = spec.onContainer,
                            )
                            Text(
                                text = "${preferences.soundProfile.displayName} timbre  •  Master volume ${(preferences.soundVolume * 100f).roundToInt()}%",
                                style = cadenceTabularMetricStyle(
                                    fontFamily = fontFamily,
                                    sizeSp = 12.5f,
                                    fontScale = fontScale,
                                    weight = FontWeight.Medium,
                                ),
                                color = spec.subtleText,
                            )
                        }

                        ExpressiveSwitch(
                            checked = preferences.soundEnabled,
                            onCheckedChange = { enabled ->
                                soundEngine.soundEnabled = enabled
                                onToggleSound(enabled)
                                soundEngine.playToggle(enabled)
                            },
                        )
                    }

                    Slider(
                        value = preferences.soundVolume,
                        onValueChange = { raw ->
                            val notch = (raw * 10f).roundToInt()
                            if (notch != lastVolumeNotch) {
                                lastVolumeNotch = notch
                                soundEngine.soundVolume = raw
                                soundEngine.playDetentTick()
                            }
                            onChangeSoundVolume(raw)
                        },
                        enabled = preferences.soundEnabled,
                        valueRange = 0f..1f,
                        steps = 9,
                        colors = SliderDefaults.colors(
                            thumbColor = spec.pillContainer,
                            activeTrackColor = spec.pillContainer,
                            inactiveTrackColor = spec.onContainer.copy(alpha = 0.16f),
                            activeTickColor = spec.onPill,
                            inactiveTickColor = spec.onContainer.copy(alpha = 0.35f),
                        ),
                    )

                    // Single-row 3-way Sound Profile Selector (Droplet | Wood | Glass)
                    Surface(
                        shape = CircleShape,
                        color = spec.onContainer.copy(alpha = 0.10f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            SoundProfile.entries.forEach { profile ->
                                val selected = preferences.soundProfile == profile
                                val bg by animateColorAsState(
                                    targetValue = if (selected) spec.pillContainer else Color.Transparent,
                                    animationSpec = motion.expressiveSpring(),
                                    label = "sound_profile_bg",
                                )
                                val fg = if (selected) spec.onPill else spec.onContainer
                                val interactionSource = remember { MutableInteractionSource() }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .tactilePressScale(interactionSource = interactionSource)
                                        .clip(CircleShape)
                                        .background(bg)
                                        .clickable(
                                            interactionSource = interactionSource,
                                            indication = null,
                                        ) {
                                            soundEngine.playProfileSignaturePreview(profile)
                                            onSelectSoundProfile(profile)
                                        }
                                        .padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = profile.displayName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = fg,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    // Single-row Interactive SFX Preview Strip (Tap, Toggle, Tab, Droplet, Chime)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SoundPreviewPill(
                            label = "Tap",
                            containerColor = spec.onContainer.copy(alpha = 0.12f),
                            textColor = spec.onContainer,
                            onClick = {
                                soundEngine.playSoftTap()
                            },
                            modifier = Modifier.weight(1f),
                        )
                        SoundPreviewPill(
                            label = "Toggle",
                            containerColor = spec.onContainer.copy(alpha = 0.12f),
                            textColor = spec.onContainer,
                            onClick = {
                                soundEngine.playToggle(true)
                            },
                            modifier = Modifier.weight(1f),
                        )
                        SoundPreviewPill(
                            label = "Tab",
                            containerColor = spec.onContainer.copy(alpha = 0.12f),
                            textColor = spec.onContainer,
                            onClick = {
                                soundEngine.playTabSelect(1)
                            },
                            modifier = Modifier.weight(1f),
                        )
                        SoundPreviewPill(
                            label = "Droplet",
                            containerColor = spec.onContainer.copy(alpha = 0.12f),
                            textColor = spec.onContainer,
                            onClick = {
                                soundEngine.playHydrationDroplet()
                            },
                            modifier = Modifier.weight(1f),
                        )
                        SoundPreviewPill(
                            label = "Chime",
                            containerColor = spec.onContainer.copy(alpha = 0.12f),
                            textColor = spec.onContainer,
                            onClick = {
                                soundEngine.playHabitComplete()
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    HorizontalDivider(color = spec.onContainer.copy(alpha = 0.12f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Respect Silent & Vibrate",
                                style = MaterialTheme.typography.titleSmall,
                                color = spec.onContainer,
                            )
                            Text(
                                text = "Freeze reminders and mute audio until phone returns to Ringing",
                                style = MaterialTheme.typography.bodySmall,
                                color = spec.subtleText,
                            )
                        }
                        ExpressiveSwitch(
                            checked = preferences.respectRingerMode,
                            onCheckedChange = { enabled ->
                                soundEngine.respectRingerMode = enabled
                                onToggleRespectRingerMode(enabled)
                                soundEngine.playToggle(enabled)
                            },
                        )
                    }
                }
            }
        }

        // Performance & Motion Bento Card
        item(key = "performance_motion_card", contentType = "performance_card") {
            TonalBentoCard(
                tone = HabitColorTone.BRONZE,
                cornerRadius = 26.dp,
                watermarkShape = RoundedPentagonShape(),
                onClick = {
                    soundEngine.playSoftTap()
                    showPerformanceSheet = true
                },
                modifier = Modifier.fillMaxWidth(),
            ) { spec ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Performance & Motion",
                            style = MaterialTheme.typography.titleLarge,
                            color = spec.onContainer,
                        )
                        Text(
                            text = "${preferences.performanceMode.displayName}  •  ${if (preferences.disableAnimations) "Reduced motion" else "120fps expressive springs"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = spec.subtleText,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ExpressiveSwitch(
                            checked = !preferences.disableAnimations,
                            onCheckedChange = { enabled ->
                                soundEngine.playToggle(enabled)
                                onToggleDisableAnimations(!enabled)
                            },
                        )
                    }
                }
            }
        }

        // Rewards & Milestones Bento Card
        item(key = "rewards_milestones_card", contentType = "rewards_card") {
            TonalBentoCard(
                tone = HabitColorTone.BRONZE,
                cornerRadius = 26.dp,
                watermarkShape = FourLeafCloverShape(),
                onClick = {
                    soundEngine.playSoftTap()
                    onOpenRewards()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { spec ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Rewards & Milestones",
                            style = MaterialTheme.typography.titleLarge,
                            color = spec.onContainer,
                        )
                        Text(
                            text = "${rewardsSummary.momentumStreak}d streak  •  ${rewardsSummary.unlockedMilestones.size}/8 milestones  •  ${rewardsSummary.unlockedEasterEggs.size}/8 trophies",
                            style = cadenceTabularMetricStyle(
                                fontFamily = fontFamily,
                                sizeSp = 12.5f,
                                fontScale = fontScale,
                                weight = FontWeight.Medium,
                            ),
                            color = spec.subtleText,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(ScallopedCookieShape(lobes = 8, depthFraction = 0.12f))
                            .background(spec.pillContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = spec.onPill,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
            }
        }

        // Updates Card
        item(key = "updates_card", contentType = "updates_card") {
            val checkInteraction = remember { MutableInteractionSource() }
            val readyRelease = pendingUpdateRelease ?: when (updateUiState) {
                is UpdateUiState.Available -> updateUiState.release
                is UpdateUiState.Downloading -> updateUiState.release
                is UpdateUiState.PermissionRequired -> updateUiState.release
                is UpdateUiState.ReadyToInstall -> updateUiState.release
                else -> null
            }
            val isChecking = updateUiState is UpdateUiState.Checking
            val statusBadgeText = when {
                isChecking -> "Checking"
                readyRelease != null -> "v${readyRelease.normalizedVersion} Ready"
                updateUiState is UpdateUiState.UpToDate -> "Up to date"
                else -> null
            }
            val lastCheckedLabel = remember(preferences.lastUpdateCheckEpochMs) {
                if (preferences.lastUpdateCheckEpochMs <= 0L) {
                    "Not checked yet"
                } else {
                    val fmt = SimpleDateFormat("MMM d, HH:mm", Locale.ENGLISH)
                    "Checked ${fmt.format(Date(preferences.lastUpdateCheckEpochMs))}"
                }
            }

            SurfaceBentoCard(
                containerColor = colors.card,
                cornerRadius = 26.dp,
            ) {
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                enabled = readyRelease != null,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                soundEngine.playSoftTap()
                                onOpenUpdateSheet()
                            }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.nestedPill),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Updates",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (statusBadgeText != null) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (readyRelease != null) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            colors.nestedPill
                                        },
                                    ) {
                                        Text(
                                            text = statusBadgeText,
                                            style = cadenceTabularMetricStyle(
                                                fontFamily = fontFamily,
                                                sizeSp = 11f,
                                                fontScale = fontScale,
                                                weight = FontWeight.SemiBold,
                                            ),
                                            color = if (readyRelease != null) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else if (colors.isDark && updateUiState is UpdateUiState.UpToDate) {
                                                colors.lime
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}  •  $lastCheckedLabel",
                                style = cadenceTabularMetricStyle(
                                    fontFamily = fontFamily,
                                    sizeSp = 12f,
                                    fontScale = fontScale,
                                    weight = FontWeight.Normal,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Box(
                            modifier = Modifier
                                .tactilePressScale(interactionSource = checkInteraction, enabled = !isChecking)
                                .clip(CircleShape)
                                .background(
                                    if (readyRelease != null) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        colors.nestedPill
                                    },
                                )
                                .clickable(
                                    interactionSource = checkInteraction,
                                    indication = null,
                                    enabled = !isChecking,
                                ) {
                                    soundEngine.playSoftTap()
                                    if (readyRelease != null) {
                                        onOpenUpdateSheet()
                                    } else {
                                        onCheckUpdatesNow()
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = when {
                                    isChecking -> "..."
                                    readyRelease != null -> "Update"
                                    else -> "Check Now"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (readyRelease != null) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        color = colors.nestedPill,
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.nestedPill),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Update Notifications",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Notify quietly when a new release arrives",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        ExpressiveSwitch(
                            checked = preferences.autoUpdateNotificationsEnabled,
                            onCheckedChange = { enabled ->
                                soundEngine.playToggle(enabled)
                                onToggleAutoUpdateNotifications(enabled)
                            },
                        )
                    }
                }
            }
        }

        // Clean Grouped General Card with Subtle Replay Tutorial Row
        item(key = "general_group", contentType = "general_group") {
            SurfaceBentoCard(
                containerColor = colors.card,
                cornerRadius = 26.dp,
            ) {
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    SettingsActionRow(
                        title = "Permissions & Reliability",
                        subtitle = "${permissionSnapshot.totalGrantedCount}/6 granted  •  Alerts, alarms, battery, and shields",
                        icon = Icons.Rounded.VerifiedUser,
                        iconTint = if (permissionSnapshot.coreAlarmGrantedCount == 4 && colors.isDark) {
                            colors.lime
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        onClick = {
                            soundEngine.playSoftTap()
                            permissionSnapshot = CadencePermissions.snapshot(
                                context = context,
                                simulateMissing = preferences.simulateMissingPermissions,
                            )
                            showPermissionsSheet = true
                        },
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        color = colors.nestedPill,
                    )
                    SettingsActionRow(
                        title = "Replay Tutorial",
                        subtitle = "Revisit theme, schedule, and focus walkthrough",
                        icon = Icons.Rounded.School,
                        iconTint = MaterialTheme.colorScheme.primary,
                        onClick = {
                            soundEngine.playTabSelect(0)
                            onReplayTutorial()
                        },
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        color = colors.nestedPill,
                    )
                    SettingsActionRow(
                        title = "Reset Preferences",
                        subtitle = "Restore default OLED theme and audio settings",
                        icon = Icons.Rounded.RestartAlt,
                        iconTint = colors.coral,
                        onClick = {
                            soundEngine.playUndoOrDelete()
                            onResetPreferences()
                            onShowSnackbar(
                                CadenceSnackbarData(
                                    message = "Preferences restored to defaults",
                                    icon = Icons.Rounded.RestartAlt,
                                ),
                            )
                        },
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        color = colors.nestedPill,
                    )
                    SettingsActionRow(
                        title = "Developer Lab",
                        subtitle = "Quick test triggers, updater checks, and diagnostics",
                        icon = Icons.Rounded.BugReport,
                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = {
                            soundEngine.playSoftTap()
                            showDeveloperLabSheet = true
                        },
                    )
                }
            }
        }
    }
    }

    if (showAppearanceSheet) {
        AppearanceSheet(
            preferences = preferences,
            soundEngine = soundEngine,
            onSelectThemeMode = onSelectThemeMode,
            onSelectAccentPalette = onSelectAccentPalette,
            onToggleDynamicColor = onToggleDynamicColor,
            onSelectAppFont = onSelectAppFont,
            onSelectGlassStyle = onSelectGlassStyle,
            onSelectDockStyle = onSelectDockStyle,
            onChangeDockScale = onChangeDockScale,
            onChangeFontScale = onChangeFontScale,
            onDismiss = { showAppearanceSheet = false },
        )
    }

    if (showPerformanceSheet) {
        PerformanceModeSheet(
            currentMode = preferences.performanceMode,
            disableAnimations = preferences.disableAnimations,
            soundEngine = soundEngine,
            onSelectPerformanceMode = onSelectPerformanceMode,
            onToggleDisableAnimations = onToggleDisableAnimations,
            onDismiss = { showPerformanceSheet = false },
        )
    }

    if (showPermissionsSheet) {
        PermissionsHubSheet(
            snapshot = permissionSnapshot,
            simulateMissingPermissions = preferences.simulateMissingPermissions,
            soundEngine = soundEngine,
            onRefreshSnapshot = {
                permissionSnapshot = CadencePermissions.snapshot(
                    context = context,
                    simulateMissing = preferences.simulateMissingPermissions,
                )
            },
            onDismiss = { showPermissionsSheet = false },
        )
    }

    if (showDeveloperLabSheet) {
        DeveloperLabSheet(
            soundEngine = soundEngine,
            canInstallPackages = canInstallPackages,
            autoUpdateNotificationsEnabled = preferences.autoUpdateNotificationsEnabled,
            skippedVersion = preferences.skippedVersion,
            lastNotifiedVersion = preferences.lastNotifiedVersion,
            frozenQueueCount = frozenQueueCount,
            activeQuietState = activeQuietState,
            simulateMissingPermissions = preferences.simulateMissingPermissions,
            respectRingerMode = preferences.respectRingerMode,
            forceBypassFreeze = preferences.forceBypassFreeze,
            actions = developerLabActions.copy(
                onPreviewRestrictedSettingsGuide = {
                    showDeveloperLabSheet = false
                    previewRestrictedGuideTarget = RestrictedPermissionTarget.OVERLAY
                },
            ),
            onDismiss = { showDeveloperLabSheet = false },
        )
    }

    if (showManualPauseSheet) {
        ManualPauseSheet(
            manualPauseEnabled = preferences.manualPauseEnabled,
            manualPauseUntilEpochMs = preferences.manualPauseUntilEpochMs,
            currentPolicy = preferences.resolvedManualPausePolicy(),
            soundEngine = soundEngine,
            onApplyPause = onApplyManualPause,
            onResumeNow = onResumeManualPauseNow,
            onDismiss = { showManualPauseSheet = false },
        )
    }

    if (showQuietWindowsSheet) {
        QuietWindowsSheet(
            windows = quietWindows,
            activeQuietState = activeQuietState,
            soundEngine = soundEngine,
            onToggleWindow = onToggleQuietWindow,
            onSaveWindow = onSaveQuietWindow,
            onDeleteWindow = onDeleteQuietWindow,
            onDismiss = { showQuietWindowsSheet = false },
        )
    }

    previewRestrictedGuideTarget?.let { target ->
        RestrictedSettingsGuideSheet(
            target = target,
            soundEngine = soundEngine,
            onDismiss = { previewRestrictedGuideTarget = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PermissionsHubSheet(
    snapshot: CadencePermissionSnapshot,
    simulateMissingPermissions: Boolean,
    soundEngine: CadenceSoundEngine,
    onRefreshSnapshot: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val colors = LocalCadenceColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var lastPromptStartMs by remember { mutableStateOf(0L) }
    var restrictedGuideTarget by remember { mutableStateOf<RestrictedPermissionTarget?>(null) }
    var pendingRestrictedTarget by remember { mutableStateOf<RestrictedPermissionTarget?>(null) }
    var returnedRestrictedStillDenied by remember { mutableStateOf<RestrictedPermissionTarget?>(null) }

    DisposableEffect(lifecycleOwner, simulateMissingPermissions) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshSnapshot()
                val attempted = pendingRestrictedTarget
                if (attempted != null) {
                    val fresh = CadencePermissions.snapshot(
                        context = context,
                        simulateMissing = simulateMissingPermissions,
                    )
                    val granted = when (attempted) {
                        RestrictedPermissionTarget.OVERLAY -> fresh.overlayGranted
                        RestrictedPermissionTarget.USAGE_ACCESS -> fresh.usageAccessGranted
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
        onRefreshSnapshot()
        val elapsedMs = System.currentTimeMillis() - lastPromptStartMs
        if (!granted && elapsedMs < 180L) {
            CadencePermissions.openAppNotificationSettings(context)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.sheetContainer,
        scrimColor = Color.Black.copy(alpha = 0.62f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Permissions & Reliability",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Needed for timely rings, lock screen takeovers, and app shields.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = {
                        soundEngine.playSoftTap()
                        onDismiss()
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            returnedRestrictedStillDenied?.let { deniedTarget ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable {
                            soundEngine.playSoftTap()
                            restrictedGuideTarget = deniedTarget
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

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = colors.sheetField,
                modifier = Modifier.fillMaxWidth(),
            ) {
                PermissionsHubRows(
                    snapshot = snapshot,
                    soundEngine = soundEngine,
                    iconBgColor = colors.sheetContainer,
                    dividerColor = colors.sheetContainer,
                    onShowRestrictedGuide = { target -> restrictedGuideTarget = target },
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
                    modifier = Modifier.padding(18.dp),
                )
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
private fun SoundPreviewPill(
    label: String,
    containerColor: Color,
    textColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        shape = CircleShape,
        color = containerColor,
        modifier = modifier
            .tactilePressScale(interactionSource = interactionSource)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Box(
            modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
                color = textColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PerformanceModeSheet(
    currentMode: PerformanceMode,
    disableAnimations: Boolean,
    soundEngine: CadenceSoundEngine,
    onSelectPerformanceMode: (PerformanceMode) -> Unit,
    onToggleDisableAnimations: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalCadenceColors.current
    val motion = LocalCadenceMotion.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.sheetContainer,
        scrimColor = Color.Black.copy(alpha = 0.62f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Performance & Motion",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(
                    onClick = {
                        soundEngine.playSoftTap()
                        onDismiss()
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Clean single-row segmented pill inside full-width modal sheet
            Surface(
                shape = CircleShape,
                color = colors.sheetField,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    PerformanceMode.entries.forEach { mode ->
                        val selected = currentMode == mode
                        val bg by animateColorAsState(
                            targetValue = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                Color.Transparent
                            },
                            animationSpec = motion.expressiveSpring(),
                            label = "perf_pill_bg",
                        )
                        val fg = if (selected) {
                            MaterialTheme.colorScheme.onPrimary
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
                                    onSelectPerformanceMode(mode)
                                }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = mode.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = fg,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = colors.sheetField,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Reduce motion",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Turn off spring bounces and flowing waves",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    ExpressiveSwitch(
                        checked = disableAnimations,
                        onCheckedChange = { disabled ->
                            soundEngine.playToggle(disabled)
                            onToggleDisableAnimations(disabled)
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ManualPauseQuickToggleRow(
    manualPauseEnabled: Boolean,
    manualPauseUntilEpochMs: Long,
    manualPausePolicy: QuietAfterWindowPolicy,
    onToggleQuick: () -> Unit,
    onOpenPauseOptions: () -> Unit,
) {
    val colors = LocalCadenceColors.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    val interactionSource = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (manualPauseEnabled) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            colors.card
        },
        label = "pause_quick_bg",
    )
    val labelFg = if (manualPauseEnabled) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val statusFg = if (manualPauseEnabled) {
        if (colors.isDark) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    val statusText = when {
        manualPauseEnabled && manualPauseUntilEpochMs > 0L ->
            "Until ${QuietWindowEvaluator.formatEpochTime(manualPauseUntilEpochMs)}  •  ${manualPausePolicy.label}"
        manualPauseEnabled ->
            "Paused until turned off  •  ${manualPausePolicy.label}"
        else ->
            "Off  •  Tap to pause reminders, hold for timer"
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = bg,
        modifier = Modifier
            .fillMaxWidth()
            .tactilePressScale(interactionSource = interactionSource)
            .clip(RoundedCornerShape(22.dp))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onToggleQuick,
                onLongClick = onOpenPauseOptions,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.NotificationsPaused,
                contentDescription = "Pause reminders",
                tint = statusFg,
                modifier = Modifier.size(21.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = if (manualPauseEnabled) "Pause Active" else "Pause Reminders",
                    style = MaterialTheme.typography.titleSmall,
                    color = labelFg,
                )
                Text(
                    text = statusText,
                    style = cadenceTabularMetricStyle(
                        fontFamily = fontFamily,
                        sizeSp = 11.5f,
                        fontScale = fontScale,
                        weight = FontWeight.Medium,
                    ),
                    color = statusFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        if (manualPauseEnabled) {
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.24f)
                        } else {
                            colors.nestedPill
                        },
                    )
                    .clickable(onClick = onOpenPauseOptions),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = "Set pause timer",
                    tint = labelFg,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun QuickTogglePill(
    label: String,
    status: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalCadenceColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (active) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            colors.card
        },
        label = "quick_toggle_bg",
    )
    val labelFg = if (active) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val statusFg = if (active) {
        if (colors.isDark) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = bg,
        modifier = modifier
            .tactilePressScale(interactionSource = interactionSource)
            .clip(RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = statusFg,
                modifier = Modifier.size(20.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = labelFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = status,
                    style = MaterialTheme.typography.labelSmall,
                    color = statusFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    onClick: () -> Unit,
) {
    val colors = LocalCadenceColors.current
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tactilePressScale(interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 20.dp, vertical = 15.dp),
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
                tint = iconTint,
                modifier = Modifier.size(19.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
