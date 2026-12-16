package com.cadence.routine.feature.shields

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import com.cadence.routine.core.designsystem.components.CadenceSnackbarData
import com.cadence.routine.core.designsystem.components.ExpressiveSwitch
import com.cadence.routine.core.designsystem.components.LiquidBackdropHost
import com.cadence.routine.core.designsystem.components.ScallopedHaloBadge
import com.cadence.routine.core.designsystem.components.SurfaceBentoCard
import com.cadence.routine.core.designsystem.components.TonalBentoCard
import com.cadence.routine.core.designsystem.components.cadenceItemPlacement
import com.cadence.routine.core.designsystem.components.tactilePressScale
import com.cadence.routine.core.permissions.BatteryOptimizationHelper
import com.cadence.routine.core.permissions.CadencePermissions
import com.cadence.routine.core.permissions.RestrictedPermissionTarget
import com.cadence.routine.core.permissions.RestrictedSettingsGuideSheet
import com.cadence.routine.core.shield.AppUsageTracker
import com.cadence.routine.core.shield.InstalledAppsRepository
import com.cadence.routine.core.shield.ShieldRuleEvaluator
import com.cadence.routine.data.local.HabitColorTone
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.HabitLogEntity
import com.cadence.routine.data.local.entity.ShieldRuleEntity
import com.cadence.routine.data.local.entity.ShieldRuleType
import com.cadence.routine.data.preferences.GlassStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ShieldsScreen(
    rules: List<ShieldRuleEntity>,
    habits: List<HabitEntity>,
    todayLogsByHabitId: Map<Long, HabitLogEntity>,
    installedAppsRepository: InstalledAppsRepository,
    soundEngine: CadenceSoundEngine,
    shieldsIntroDismissed: Boolean = false,
    onSetShieldsIntroDismissed: (Boolean) -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    onSheetVisibilityChanged: (Boolean) -> Unit = {},
    onToggleRule: (ShieldRuleEntity, Boolean) -> Unit,
    onSaveRule: (ShieldRuleEntity) -> Unit,
    onDeleteRule: (ShieldRuleEntity) -> Unit,
    onSeedStarterShields: () -> Unit,
    onReconcileService: () -> Unit,
    onPreviewRule: (ShieldRuleEntity) -> Unit,
    onShowSnackbar: (CadenceSnackbarData) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalCadenceColors.current
    val glassStyle = LocalCadenceGlassStyle.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    val motion = LocalCadenceMotion.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var overlayReady by remember { mutableStateOf(CadencePermissions.hasOverlayPermission(context)) }
    var usageReady by remember { mutableStateOf(CadencePermissions.hasUsageAccessPermission(context)) }
    var batteryExempt by remember {
        mutableStateOf(BatteryOptimizationHelper.isIgnoringBatteryOptimizations(context))
    }
    var usageRefreshNonce by remember { mutableIntStateOf(0) }
    var usageMillisByPackage by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var editingRule by remember { mutableStateOf<ShieldRuleEntity?>(null) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var useGuidedPreset by remember { mutableStateOf(false) }
    var restrictedGuideTarget by remember { mutableStateOf<RestrictedPermissionTarget?>(null) }
    var pendingRestrictedTarget by remember { mutableStateOf<RestrictedPermissionTarget?>(null) }
    var returnedRestrictedStillDenied by remember { mutableStateOf<RestrictedPermissionTarget?>(null) }
    val newRuleInteraction = remember { MutableInteractionSource() }
    val helpInteraction = remember { MutableInteractionSource() }

    LaunchedEffect(showCreateSheet, restrictedGuideTarget) {
        onSheetVisibilityChanged(showCreateSheet || restrictedGuideTarget != null)
    }
    DisposableEffect(Unit) {
        onDispose { onSheetVisibilityChanged(false) }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlayReady = CadencePermissions.hasOverlayPermission(context)
                usageReady = CadencePermissions.hasUsageAccessPermission(context)
                batteryExempt = BatteryOptimizationHelper.isIgnoringBatteryOptimizations(context)
                val attempted = pendingRestrictedTarget
                if (attempted != null) {
                    val granted = when (attempted) {
                        RestrictedPermissionTarget.OVERLAY -> overlayReady
                        RestrictedPermissionTarget.USAGE_ACCESS -> usageReady
                    }
                    returnedRestrictedStillDenied = if (!granted) attempted else null
                    pendingRestrictedTarget = null
                }
                usageRefreshNonce++
                onReconcileService()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val monitoredPackages = remember(rules) {
        rules.flatMap { it.blockedPackages() }.toSet()
    }
    val habitsById = remember(habits) { habits.associateBy { it.id } }

    LaunchedEffect(monitoredPackages, usageReady, usageRefreshNonce) {
        usageMillisByPackage = if (usageReady && monitoredPackages.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                AppUsageTracker.getTodayUsageMillis(context, monitoredPackages)
            }
        } else {
            emptyMap()
        }
    }

    val activeRulesCount = rules.count { it.isActive }
    val permissionsReady = usageReady && overlayReady
    val permissionsBannerNeeded = !usageReady || !overlayReady || !batteryExempt
    val totalTrackedMinutes = remember(usageMillisByPackage) {
        (usageMillisByPackage.values.sum() / 60_000L).toInt()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas),
    ) {
        LiquidBackdropHost(
            key = "shields",
            modifier = Modifier.fillMaxSize(),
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
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
            item(key = "shields_header", contentType = "header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 172.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "App limits & gates",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Shields",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            // Top Focus Status Bento Hero Card
            item(key = "shields_status_hero", contentType = "status_hero") {
                val heroTone = when {
                    !permissionsReady -> HabitColorTone.ROYAL_BLUE
                    activeRulesCount > 0 -> HabitColorTone.TEAL
                    else -> HabitColorTone.PLUM
                }
                TonalBentoCard(
                    tone = heroTone,
                    cornerRadius = 28.dp,
                    watermarkShape = ScallopedCookieShape(lobes = 8, depthFraction = 0.12f),
                    modifier = cadenceItemPlacement(motion.animationsEnabled),
                ) { spec ->
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                ScallopedHaloBadge(
                                    icon = Icons.Rounded.Shield,
                                    badgeColor = spec.pillContainer,
                                    iconTint = spec.onPill,
                                    haloColor = spec.pillContainer,
                                    badgeSize = 46.dp,
                                    iconSize = 21.dp,
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = when {
                                            activeRulesCount == 0 -> "Focus Guard Standby"
                                            permissionsReady -> "Guarding $activeRulesCount ${if (activeRulesCount == 1) "Rule" else "Rules"}"
                                            else -> "$activeRulesCount ${if (activeRulesCount == 1) "Rule" else "Rules"} Ready"
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        color = spec.onContainer,
                                    )
                                    val usageSummary = if (monitoredPackages.isEmpty()) {
                                        "Select apps on any rule to track usage"
                                    } else {
                                        "${formatDurationMinutes(totalTrackedMinutes)} across ${monitoredPackages.size} ${if (monitoredPackages.size == 1) "app" else "apps"} today"
                                    }
                                    Text(
                                        text = usageSummary,
                                        style = cadenceTabularMetricStyle(
                                            fontFamily = fontFamily,
                                            sizeSp = 12.5f,
                                            fontScale = fontScale,
                                            weight = FontWeight.Medium,
                                        ),
                                        color = spec.subtleText,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            val badgeBg = when {
                                permissionsReady && activeRulesCount > 0 -> colors.emerald
                                !permissionsReady -> Color(0xFFB45309)
                                else -> spec.onContainer.copy(alpha = 0.14f)
                            }
                            val badgeFg = when {
                                permissionsReady && activeRulesCount > 0 -> colors.onEmerald
                                !permissionsReady -> Color(0xFFFFF3DC)
                                else -> spec.onContainer
                            }
                            val badgeLabel = when {
                                permissionsReady && activeRulesCount > 0 -> "Shield Active"
                                !permissionsReady -> "Setup Needed"
                                else -> "Paused"
                            }

                            Surface(
                                shape = CircleShape,
                                color = badgeBg,
                            ) {
                                Text(
                                    text = badgeLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = badgeFg,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Compact Permission Banner — auto-hides once Usage Access, Display Over Apps & Battery Exemption are granted
            if (permissionsBannerNeeded) {
                item(key = "shields_permissions_banner", contentType = "permissions_banner") {
                    SurfaceBentoCard(
                        containerColor = colors.card,
                        cornerRadius = 24.dp,
                        modifier = cadenceItemPlacement(motion.animationsEnabled),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "Permissions for reliable shields",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                PermissionBadgeButton(
                                    label = "Usage Access",
                                    icon = Icons.Rounded.QueryStats,
                                    granted = usageReady,
                                    pillContainer = colors.nestedPill,
                                    textColor = MaterialTheme.colorScheme.onSurface,
                                    onClick = {
                                        soundEngine.playSoftTap()
                                        pendingRestrictedTarget = RestrictedPermissionTarget.USAGE_ACCESS
                                        CadencePermissions.openUsageAccessSettings(context)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                PermissionBadgeButton(
                                    label = "Display Over Apps",
                                    icon = Icons.Rounded.Layers,
                                    granted = overlayReady,
                                    pillContainer = colors.nestedPill,
                                    textColor = MaterialTheme.colorScheme.onSurface,
                                    onClick = {
                                        soundEngine.playSoftTap()
                                        pendingRestrictedTarget = RestrictedPermissionTarget.OVERLAY
                                        CadencePermissions.openOverlaySettings(context)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (!usageReady || !overlayReady) {
                                val guideTarget = returnedRestrictedStillDenied ?: when {
                                    !overlayReady -> RestrictedPermissionTarget.OVERLAY
                                    else -> RestrictedPermissionTarget.USAGE_ACCESS
                                }
                                Text(
                                    text = if (returnedRestrictedStillDenied != null) {
                                        "Saw \"Restricted setting\"? Quick 10s unlock guide"
                                    } else {
                                        "Restricted on Android 13+? Quick 10s unlock guide"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            soundEngine.playSoftTap()
                                            restrictedGuideTarget = guideTarget
                                        }
                                        .padding(vertical = 2.dp),
                                )
                            }
                            if (!batteryExempt) {
                                PermissionBadgeButton(
                                    label = "Unrestricted Battery",
                                    subtitleOverride = "Prevents Android from pausing your alarms, Lockdown, or Shields in the background.",
                                    icon = Icons.Rounded.BatteryChargingFull,
                                    granted = false,
                                    pillContainer = colors.nestedPill,
                                    textColor = MaterialTheme.colorScheme.onSurface,
                                    onClick = {
                                        soundEngine.playSoftTap()
                                        BatteryOptimizationHelper.requestIgnoreBatteryOptimizations(context)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }

            if (!shieldsIntroDismissed) {
                item(key = "shields_intro_explainer", contentType = "intro_card") {
                    AnimatedVisibility(
                        visible = !shieldsIntroDismissed,
                        enter = fadeIn(tween(200)) + expandVertically(),
                        exit = fadeOut(tween(150)) + shrinkVertically(),
                    ) {
                        ShieldsHowItWorksCard(
                            soundEngine = soundEngine,
                            onCreateFirstShield = {
                                soundEngine.playSoftTap()
                                onSetShieldsIntroDismissed(true)
                                editingRule = null
                                useGuidedPreset = true
                                showCreateSheet = true
                            },
                            onDismiss = {
                                soundEngine.playSoftTap()
                                onSetShieldsIntroDismissed(true)
                            },
                            modifier = cadenceItemPlacement(motion.animationsEnabled),
                        )
                    }
                }
            }

            if (rules.isEmpty()) {
                item(key = "shields_empty_starter", contentType = "empty_state") {
                    val starterInteraction = remember { MutableInteractionSource() }
                    val createInteraction = remember { MutableInteractionSource() }
                    TonalBentoCard(
                        tone = HabitColorTone.PLUM,
                        cornerRadius = 28.dp,
                        watermarkShape = FourLeafCloverShape(),
                        modifier = cadenceItemPlacement(motion.animationsEnabled),
                    ) { spec ->
                        Column(
                            modifier = Modifier.padding(22.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Text(
                                text = "Create your first shield",
                                style = MaterialTheme.typography.headlineSmall,
                                color = spec.onContainer,
                            )
                            Text(
                                text = "Start with Night Wind-Down (23:30 - 07:00) and Evening Earn Unlock, then pick which apps to guard.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = spec.subtleText,
                            )

                            Button(
                                onClick = {
                                    soundEngine.playHabitComplete()
                                    onSeedStarterShields()
                                    onShowSnackbar(
                                        CadenceSnackbarData(
                                            message = "Starter shields added — tap to select apps",
                                            icon = Icons.Rounded.AutoAwesome,
                                        ),
                                    )
                                },
                                interactionSource = starterInteraction,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = spec.pillContainer,
                                    contentColor = spec.onPill,
                                ),
                                contentPadding = PaddingValues(vertical = 13.dp, horizontal = 18.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tactilePressScale(interactionSource = starterInteraction),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Add Starter Shields",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                )
                            }

                            Surface(
                                shape = CircleShape,
                                color = spec.onContainer.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tactilePressScale(interactionSource = createInteraction)
                                    .clip(CircleShape)
                                    .clickable(
                                        interactionSource = createInteraction,
                                        indication = null,
                                    ) {
                                        soundEngine.playSoftTap()
                                        editingRule = null
                                        useGuidedPreset = true
                                        showCreateSheet = true
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = spec.onContainer,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Build Custom Rule",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = spec.onContainer,
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                item(key = "shields_rules_heading", contentType = "section_header") {
                    Text(
                        text = "Focus Rules",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = cadenceItemPlacement(
                            enabled = motion.animationsEnabled,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        ),
                    )
                }

                items(
                    items = rules,
                    key = { "shield_${it.id}" },
                    contentType = { "shield_card" },
                ) { rule ->
                    ShieldRuleCard(
                        rule = rule,
                        habitsById = habitsById,
                        todayLogsByHabitId = todayLogsByHabitId,
                        usageMillisByPackage = usageMillisByPackage,
                        installedAppsRepository = installedAppsRepository,
                        onClick = {
                            soundEngine.playSoftTap()
                            editingRule = rule
                            useGuidedPreset = false
                            showCreateSheet = true
                        },
                        onToggle = { enabled ->
                            soundEngine.playToggle(enabled)
                            onToggleRule(rule, enabled)
                        },
                        onDelete = {
                            soundEngine.playUndoOrDelete()
                            onDeleteRule(rule)
                        },
                        modifier = cadenceItemPlacement(motion.animationsEnabled),
                    )
                }
            }
        }
        }

        // Floating glass "?" guide button + "+ New Rule" utility pill at TopEnd
        val isDarkBackdrop = MaterialTheme.colorScheme.background.luminance() < 0.5f
        val rulePillTint = when (glassStyle) {
            GlassStyle.SOLID -> MaterialTheme.colorScheme.primary
            GlassStyle.CLEAR -> MaterialTheme.colorScheme.primary.copy(alpha = if (isDarkBackdrop) 0.58f else 0.78f)
            GlassStyle.LIQUID_GLASS -> MaterialTheme.colorScheme.primary.copy(alpha = if (isDarkBackdrop) 0.20f else 0.22f)
        }
        val rulePillFg = if (glassStyle == GlassStyle.LIQUID_GLASS) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onPrimary
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 20.dp, end = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CadenceGlassSurface(
                shape = CircleShape,
                solidColor = colors.card,
                liquidBlurRadius = 7.dp,
                modifier = Modifier
                    .tactilePressScale(interactionSource = helpInteraction)
                    .size(38.dp)
                    .shadow(elevation = 8.dp, shape = CircleShape, clip = false)
                    .clickable(
                        interactionSource = helpInteraction,
                        indication = null,
                    ) {
                        soundEngine.playSoftTap()
                        onSetShieldsIntroDismissed(!shieldsIntroDismissed)
                    },
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                    contentDescription = "How Focus Shields Work",
                    tint = if (!shieldsIntroDismissed) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.size(19.dp),
                )
            }

            CadenceGlassSurface(
                shape = CircleShape,
                solidColor = MaterialTheme.colorScheme.primary,
                liquidBlurRadius = 7.dp,
                tintOverride = rulePillTint,
                liquidTintOverride = rulePillTint,
                modifier = Modifier
                    .tactilePressScale(interactionSource = newRuleInteraction)
                    .shadow(elevation = 10.dp, shape = CircleShape, clip = false)
                    .clickable(
                        interactionSource = newRuleInteraction,
                        indication = null,
                    ) {
                        soundEngine.playSoftTap()
                        editingRule = null
                        useGuidedPreset = false
                        showCreateSheet = true
                    },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = rulePillFg,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "New Rule",
                        style = MaterialTheme.typography.labelLarge,
                        color = rulePillFg,
                    )
                }
            }
        }
    }

    if (showCreateSheet) {
        AddEditShieldSheet(
            existingRule = editingRule,
            habits = habits,
            installedAppsRepository = installedAppsRepository,
            soundEngine = soundEngine,
            guidedPreset = useGuidedPreset,
            onSave = { rule ->
                onSaveRule(rule)
                showCreateSheet = false
            },
            onDelete = { rule ->
                onDeleteRule(rule)
                showCreateSheet = false
            },
            onPreviewShield = { rule ->
                onPreviewRule(rule)
            },
            onDismiss = { showCreateSheet = false },
        )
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
private fun ShieldsHowItWorksCard(
    soundEngine: CadenceSoundEngine,
    onCreateFirstShield: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val createInteraction = remember { MutableInteractionSource() }
    val dismissInteraction = remember { MutableInteractionSource() }

    TonalBentoCard(
        tone = HabitColorTone.ROYAL_BLUE,
        cornerRadius = 28.dp,
        watermarkShape = ScallopedCookieShape(lobes = 8, depthFraction = 0.12f),
        modifier = modifier,
    ) { spec ->
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "How Focus Shields Work",
                style = MaterialTheme.typography.headlineSmall,
                color = spec.onContainer,
            )

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ShieldExplainerRow(
                    icon = Icons.Rounded.Schedule,
                    title = "Quiet Hours",
                    description = "Block distracting apps automatically during set hours (e.g., 11:30 PM - 7:00 AM).",
                    badgeBg = spec.pillContainer,
                    badgeFg = spec.onPill,
                    titleColor = spec.onContainer,
                    bodyColor = spec.subtleText,
                )
                ShieldExplainerRow(
                    icon = Icons.Rounded.Lock,
                    title = "Earn Unlock",
                    description = "Keep apps paused after a set time until you check off a habit like Evening Dry Fruits.",
                    badgeBg = spec.pillContainer,
                    badgeFg = spec.onPill,
                    titleColor = spec.onContainer,
                    bodyColor = spec.subtleText,
                )
                ShieldExplainerRow(
                    icon = Icons.Rounded.Timer,
                    title = "Daily Cap",
                    description = "Set a daily time budget. Hit the cap, and apps pause until midnight.",
                    badgeBg = spec.pillContainer,
                    badgeFg = spec.onPill,
                    titleColor = spec.onContainer,
                    bodyColor = spec.subtleText,
                )
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = spec.onContainer.copy(alpha = 0.10f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Need an app urgently? Hold 3s on any shield for a 5-minute Grace Pass.",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = spec.onContainer,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        soundEngine.playSoftTap()
                        onCreateFirstShield()
                    },
                    interactionSource = createInteraction,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = spec.pillContainer,
                        contentColor = spec.onPill,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .tactilePressScale(interactionSource = createInteraction),
                ) {
                    Text(
                        text = "Create Your First Shield",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = spec.onContainer.copy(alpha = 0.14f),
                    modifier = Modifier
                        .tactilePressScale(interactionSource = dismissInteraction)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = dismissInteraction,
                            indication = null,
                            onClick = onDismiss,
                        ),
                ) {
                    Text(
                        text = "Got it",
                        style = MaterialTheme.typography.labelLarge,
                        color = spec.onContainer,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ShieldExplainerRow(
    icon: ImageVector,
    title: String,
    description: String,
    badgeBg: Color,
    badgeFg: Color,
    titleColor: Color,
    bodyColor: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(ScallopedCookieShape(lobes = 8, depthFraction = 0.12f))
                .background(badgeBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = badgeFg,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = titleColor,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = bodyColor,
            )
        }
    }
}

@Composable
private fun PermissionBadgeButton(
    label: String,
    icon: ImageVector,
    granted: Boolean,
    pillContainer: Color,
    textColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitleOverride: String? = null,
) {
    val colors = LocalCadenceColors.current
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = pillContainer,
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
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.Check else icon,
                contentDescription = null,
                tint = if (granted) {
                    if (colors.isDark) colors.lime else colors.emerald
                } else {
                    MaterialTheme.colorScheme.primary
                },
                modifier = Modifier.size(16.dp),
            )
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitleOverride ?: if (granted) "Granted" else "Tap to allow",
                    style = MaterialTheme.typography.bodySmall,
                    color = textColor.copy(alpha = 0.72f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ShieldRuleCard(
    rule: ShieldRuleEntity,
    habitsById: Map<Long, HabitEntity>,
    todayLogsByHabitId: Map<Long, HabitLogEntity>,
    usageMillisByPackage: Map<String, Long>,
    installedAppsRepository: InstalledAppsRepository,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalCadenceColors.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    val spec = colors.tonalBento(rule.resolvedTone())
    val deleteInteraction = remember { MutableInteractionSource() }
    val blockedPackages = remember(rule.blockedPackagesCsv) { rule.blockedPackages() }

    val linkedHabit = rule.linkedHabitId?.let { habitsById[it] }
    val habitUnlockedToday = linkedHabit != null &&
        ShieldRuleEvaluator.isHabitCompletedToday(linkedHabit, todayLogsByHabitId[linkedHabit.id])

    val summaryText = when (rule.ruleType) {
        ShieldRuleType.SCHEDULED ->
            "${rule.windowLabel()}  •  ${HabitEntity.formatDaysMask(rule.daysOfWeekMask)}"

        ShieldRuleType.DAILY_LIMIT -> {
            val usedMin = (blockedPackages.sumOf { usageMillisByPackage[it] ?: 0L } / 60_000L).toInt()
            "${formatDurationMinutes(usedMin)} / ${rule.dailyLimitMinutes}m used today"
        }

        ShieldRuleType.HABIT_GATED -> {
            val timePrefix = if (rule.startTimeMinutes == 0) {
                "All day"
            } else {
                "After ${HabitEntity.formatMinutes(rule.startTimeMinutes)}"
            }
            val gateSuffix = if (linkedHabit != null) {
                if (habitUnlockedToday) "Unlocked via ${linkedHabit.title}" else "Until ${linkedHabit.title}"
            } else {
                "Tap to link a habit"
            }
            "$timePrefix  •  $gateSuffix"
        }
    }

    val badgeIcon = when (rule.ruleType) {
        ShieldRuleType.SCHEDULED -> Icons.Rounded.Schedule
        ShieldRuleType.DAILY_LIMIT -> Icons.Rounded.Timer
        ShieldRuleType.HABIT_GATED -> Icons.Rounded.Lock
    }

    SurfaceBentoCard(
        containerColor = colors.card,
        cornerRadius = 24.dp,
        watermarkShape = FourLeafCloverShape(),
        watermarkColor = spec.start,
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ScallopedHaloBadge(
                    icon = badgeIcon,
                    badgeColor = spec.start,
                    iconTint = spec.onContainer,
                    haloColor = spec.pillContainer,
                    badgeSize = 44.dp,
                    iconSize = 20.dp,
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = rule.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = summaryText,
                        style = cadenceTabularMetricStyle(
                            fontFamily = fontFamily,
                            sizeSp = 12.5f,
                            fontScale = fontScale,
                            weight = FontWeight.Normal,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                ExpressiveSwitch(
                    checked = rule.isActive,
                    onCheckedChange = onToggle,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = colors.nestedPill,
                    ) {
                        Text(
                            text = rule.ruleType.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }

                    if (blockedPackages.isEmpty()) {
                        Surface(
                            shape = CircleShape,
                            color = colors.nestedPill,
                        ) {
                            Text(
                                text = "Select apps",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            blockedPackages.take(4).forEach { pkg ->
                                AppIconThumbnail(
                                    packageName = pkg,
                                    installedAppsRepository = installedAppsRepository,
                                    size = 24.dp,
                                )
                            }
                            if (blockedPackages.size > 4) {
                                Surface(
                                    shape = CircleShape,
                                    color = colors.nestedPill,
                                ) {
                                    Text(
                                        text = "+${blockedPackages.size - 4}",
                                        style = cadenceTabularMetricStyle(
                                            fontFamily = fontFamily,
                                            sizeSp = 11f,
                                            fontScale = fontScale,
                                            weight = FontWeight.SemiBold,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                IconButton(
                    onClick = onDelete,
                    interactionSource = deleteInteraction,
                    modifier = Modifier
                        .tactilePressScale(interactionSource = deleteInteraction)
                        .size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete Rule",
                        tint = colors.coral,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

private fun formatDurationMinutes(totalMinutes: Int): String {
    if (totalMinutes < 60) return "${totalMinutes}m"
    val h = totalMinutes / 60
    val m = totalMinutes % 60
    return if (m == 0) "${h}h" else "${h}h ${m}m"
}
