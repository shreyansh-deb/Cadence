package com.cadence.routine.feature.settings

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.core.content.ContextCompat
import com.cadence.routine.BuildConfig
import com.cadence.routine.core.alarm.ActiveQuietState
import com.cadence.routine.core.alarm.QuietWindowEvaluator
import com.cadence.routine.core.audio.CadenceSoundEngine
import com.cadence.routine.core.designsystem.LocalCadenceColors
import com.cadence.routine.core.designsystem.LocalCadenceFontFamily
import com.cadence.routine.core.designsystem.LocalCadenceFontScale
import com.cadence.routine.core.designsystem.ScallopedCookieShape
import com.cadence.routine.core.designsystem.cadenceTabularMetricStyle
import com.cadence.routine.core.designsystem.components.ExpressiveSwitch
import com.cadence.routine.core.designsystem.components.tactilePressScale
import com.cadence.routine.data.local.entity.ShieldRuleType

@Immutable
data class DeveloperLabActions(
    val onTriggerLockdownNow: () -> Unit = {},
    val onTriggerLockdownDelayed: () -> Unit = {},
    val onTriggerAlarmNow: () -> Unit = {},
    val onTriggerAlarmDelayed: () -> Unit = {},
    val onTriggerGentleNow: () -> Unit = {},
    val onPreviewShieldBlock: (ShieldRuleType) -> Unit = {},
    val onResetGracePasses: () -> Unit = {},
    val onRestartShieldMonitor: () -> Unit = {},
    val onQueueFrozenReminder: () -> Unit = {},
    val onForceResumeFrozenQueue: () -> Unit = {},
    val onPopRandomEasterEgg: () -> Unit = {},
    val onTriggerHydrationDouble: () -> Unit = {},
    val onSimulateSevenDayStreak: () -> Unit = {},
    val onResetTodayLogs: () -> Unit = {},
    val onCheckRealGitHubNow: () -> Unit = {},
    val onSimulateUpdateSheet: () -> Unit = {},
    val onTriggerUpdateNotification: () -> Unit = {},
    val onPreviewRestrictedSettingsGuide: () -> Unit = {},
    val onToggleSimulateMissingPermissions: (Boolean) -> Unit = {},
    val onToggleForceBypassFreeze: (Boolean) -> Unit = {},
    val onTestDropWindow: () -> Unit = {},
    val onTestHoldWindow: () -> Unit = {},
    val onClearTestWindows: () -> Unit = {},
    val onReplayOnboarding: () -> Unit = {},
    val onForceSyncWidget: () -> Unit = {},
    val onRebuildSoundCache: () -> Unit = {},
    val onFullFreshInstallReset: () -> Unit = {},
)

/**
 * 100% solid opaque Developer Lab providing 1-tap instant triggers for Lockdown, Alarms,
 * Focus Shields, Ringer Freeze queueing, Streaks/Easter Eggs, Updater checks, and Dev Utilities.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeveloperLabSheet(
    soundEngine: CadenceSoundEngine,
    canInstallPackages: Boolean,
    autoUpdateNotificationsEnabled: Boolean,
    skippedVersion: String,
    lastNotifiedVersion: String,
    frozenQueueCount: Int,
    activeQuietState: ActiveQuietState = ActiveQuietState(),
    simulateMissingPermissions: Boolean,
    respectRingerMode: Boolean,
    forceBypassFreeze: Boolean,
    actions: DeveloperLabActions,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val colors = LocalCadenceColors.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val audioManager = remember(context) {
        context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    var currentRingerMode by remember {
        mutableIntStateOf(audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL)
    }

    DisposableEffect(context, audioManager) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == AudioManager.RINGER_MODE_CHANGED_ACTION) {
                    currentRingerMode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
                }
            }
        }
        runCatching {
            ContextCompat.registerReceiver(
                context.applicationContext,
                receiver,
                IntentFilter(AudioManager.RINGER_MODE_CHANGED_ACTION),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
        onDispose {
            runCatching { context.applicationContext.unregisterReceiver(receiver) }
        }
    }

    val isSilenced = currentRingerMode == AudioManager.RINGER_MODE_SILENT ||
        currentRingerMode == AudioManager.RINGER_MODE_VIBRATE
    val ringerLabel = when (currentRingerMode) {
        AudioManager.RINGER_MODE_SILENT -> "Silent"
        AudioManager.RINGER_MODE_VIBRATE -> "Vibrate"
        else -> "Ringing"
    }

    val repoLabel = remember {
        val owner = BuildConfig.GITHUB_OWNER.ifBlank { "unconfigured" }
        val repo = BuildConfig.GITHUB_REPO.ifBlank { "unconfigured" }
        "$owner/$repo"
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
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(ScallopedCookieShape(lobes = 8, depthFraction = 0.12f))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BugReport,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(21.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Developer Lab",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "1-tap test modes for alarms, shields, rewards, and updates",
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
                        contentDescription = "Close Developer Lab",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Build & Live Telemetry Snapshot
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = colors.sheetField,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    LabMetricRow(
                        label = "Installed Version",
                        value = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        fontFamily = fontFamily,
                        fontScale = fontScale,
                    )
                    LabMetricRow(
                        label = "GitHub Source",
                        value = repoLabel,
                        fontFamily = fontFamily,
                        fontScale = fontScale,
                    )
                    LabMetricRow(
                        label = "Frozen Queue",
                        value = "$frozenQueueCount queued",
                        fontFamily = fontFamily,
                        fontScale = fontScale,
                    )
                    LabMetricRow(
                        label = "Ringer State",
                        value = if (respectRingerMode) "$ringerLabel (Auto-Freeze On)" else "$ringerLabel (Unrestricted)",
                        fontFamily = fontFamily,
                        fontScale = fontScale,
                    )
                    LabMetricRow(
                        label = "Install Unknown Apps",
                        value = if (canInstallPackages) "Allowed" else "Prompt Needed",
                        fontFamily = fontFamily,
                        fontScale = fontScale,
                    )
                    LabMetricRow(
                        label = "Update Alerts",
                        value = if (autoUpdateNotificationsEnabled) "Enabled (12h)" else "Paused",
                        fontFamily = fontFamily,
                        fontScale = fontScale,
                    )
                    if (skippedVersion.isNotBlank() || lastNotifiedVersion.isNotBlank()) {
                        LabMetricRow(
                            label = "Skipped / Notified",
                            value = "${skippedVersion.ifBlank { "—" }} / ${lastNotifiedVersion.ifBlank { "—" }}",
                            fontFamily = fontFamily,
                            fontScale = fontScale,
                        )
                    }
                }
            }

            // Live Silent / Vibrate Freeze Status Banner
            if (isSilenced && respectRingerMode) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (forceBypassFreeze) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        colors.coral.copy(alpha = 0.16f)
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = if (forceBypassFreeze) {
                                Icons.Rounded.Bolt
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            },
                            contentDescription = null,
                            tint = if (forceBypassFreeze) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                colors.coral
                            },
                            modifier = Modifier.size(20.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = if (forceBypassFreeze) {
                                    "Phone is $ringerLabel — Force Bypass Freeze is active"
                                } else {
                                    "Phone is currently $ringerLabel"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = if (forceBypassFreeze) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    colors.coral
                                },
                            )
                            Text(
                                text = if (forceBypassFreeze) {
                                    "Test triggers (Lockdown 3s, Alarm 3s, Gentle) will fire immediately while muted."
                                } else {
                                    "Reminders will freeze until Ringing returns (enable Force Bypass Freeze below to force-test while muted)."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (forceBypassFreeze) {
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }

            LabSectionCard(title = "Strictness & Alarms") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = colors.sheetContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp),
                        ) {
                            Text(
                                text = "Force Bypass Freeze",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Fire test Lockdown/Alarms immediately even in Silent or Vibrate",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        ExpressiveSwitch(
                            checked = forceBypassFreeze,
                            onCheckedChange = { checked ->
                                soundEngine.playToggle(checked)
                                actions.onToggleForceBypassFreeze(checked)
                            },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LabCompactChipButton(
                        label = "Lockdown Now",
                        icon = Icons.Rounded.Lock,
                        accentBg = colors.coral.copy(alpha = 0.22f),
                        accentFg = colors.coral,
                        onClick = {
                            soundEngine.playSoftTap()
                            onDismiss()
                            actions.onTriggerLockdownNow()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    LabCompactChipButton(
                        label = "Lockdown (3s)",
                        icon = Icons.Rounded.Timer,
                        accentBg = colors.coral.copy(alpha = 0.22f),
                        accentFg = colors.coral,
                        onClick = {
                            soundEngine.playSoftTap()
                            onDismiss()
                            actions.onTriggerLockdownDelayed()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LabCompactChipButton(
                        label = "Alarm Now",
                        icon = Icons.Rounded.Alarm,
                        onClick = {
                            soundEngine.playSoftTap()
                            onDismiss()
                            actions.onTriggerAlarmNow()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    LabCompactChipButton(
                        label = "Alarm (3s)",
                        icon = Icons.Rounded.Timer,
                        onClick = {
                            soundEngine.playSoftTap()
                            onDismiss()
                            actions.onTriggerAlarmDelayed()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                LabActionPill(
                    label = "Gentle Notif Now",
                    subtitle = "Post an immediate high-priority notification with Done and Snooze",
                    icon = Icons.Rounded.NotificationsNone,
                    onClick = {
                        soundEngine.playSoftTap()
                        actions.onTriggerGentleNow()
                    },
                )
            }

            LabSectionCard(title = "Focus Shields") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LabCompactChipButton(
                        label = "Quiet Hours",
                        icon = Icons.Rounded.Shield,
                        onClick = {
                            soundEngine.playSoftTap()
                            onDismiss()
                            actions.onPreviewShieldBlock(ShieldRuleType.SCHEDULED)
                        },
                        modifier = Modifier.weight(1f),
                    )
                    LabCompactChipButton(
                        label = "Earn Unlock",
                        icon = Icons.Rounded.Lock,
                        onClick = {
                            soundEngine.playSoftTap()
                            onDismiss()
                            actions.onPreviewShieldBlock(ShieldRuleType.HABIT_GATED)
                        },
                        modifier = Modifier.weight(1f),
                    )
                    LabCompactChipButton(
                        label = "Daily Cap",
                        icon = Icons.Rounded.Timer,
                        onClick = {
                            soundEngine.playSoftTap()
                            onDismiss()
                            actions.onPreviewShieldBlock(ShieldRuleType.DAILY_LIMIT)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                LabActionPill(
                    label = "Reset Grace Passes",
                    subtitle = "Clear used 5-minute Grace Pass counters on all Shield rules",
                    icon = Icons.Rounded.RestartAlt,
                    onClick = {
                        soundEngine.playUndoOrDelete()
                        actions.onResetGracePasses()
                    },
                )

                LabActionPill(
                    label = "Restart Shield Monitor",
                    subtitle = "Force-reconcile the background Usage Access monitor service",
                    icon = Icons.Rounded.Refresh,
                    onClick = {
                        soundEngine.playSoftTap()
                        actions.onRestartShieldMonitor()
                    },
                )
            }

            LabSectionCard(title = "Ringer Freeze Watcher") {
                LabActionPill(
                    label = "Queue Frozen Reminder",
                    subtitle = "Enqueue a reminder & watch Silent/Vibrate -> Ringing auto-resume ($frozenQueueCount queued)",
                    icon = Icons.AutoMirrored.Rounded.VolumeOff,
                    onClick = {
                        soundEngine.playSoftTap()
                        actions.onQueueFrozenReminder()
                    },
                )

                LabActionPill(
                    label = "Force Resume Queue",
                    subtitle = "Immediately flush queued frozen reminders and stop the watcher",
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    onClick = {
                        soundEngine.playTabSelect(1)
                        actions.onForceResumeFrozenQueue()
                    },
                )
            }

            // 3b. Quiet Windows Sandbox
            LabSectionCard(title = "Quiet Windows Sandbox") {
                val quietStatusText = if (activeQuietState.isActive) {
                    val endSuffix = if (activeQuietState.endsAtEpochMs > 0L) {
                        " until ${QuietWindowEvaluator.formatEpochTime(activeQuietState.endsAtEpochMs)}"
                    } else {
                        ""
                    }
                    "Active: ${activeQuietState.label}$endSuffix (${activeQuietState.effectivePolicy.label})"
                } else {
                    "Inactive — alarms & snoozes fire normally"
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.sheetContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = quietStatusText,
                        style = cadenceTabularMetricStyle(
                            fontFamily = fontFamily,
                            sizeSp = 12.5f,
                            fontScale = fontScale,
                            weight = FontWeight.Medium,
                        ),
                        color = if (activeQuietState.isActive) {
                            colors.coral
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LabCompactChipButton(
                        label = "Test Drop Window (1m)",
                        icon = Icons.Rounded.NotificationsPaused,
                        accentBg = colors.coral.copy(alpha = 0.22f),
                        accentFg = colors.coral,
                        onClick = {
                            soundEngine.playSoftTap()
                            actions.onTestDropWindow()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    LabCompactChipButton(
                        label = "Test Hold Window (1m)",
                        icon = Icons.Rounded.Timer,
                        onClick = {
                            soundEngine.playSoftTap()
                            actions.onTestHoldWindow()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                LabActionPill(
                    label = "Clear Test Windows",
                    subtitle = "Remove temporary 1m sandbox Quiet Windows right away",
                    icon = Icons.Rounded.DeleteOutline,
                    onClick = {
                        soundEngine.playUndoOrDelete()
                        actions.onClearTestWindows()
                    },
                )
            }

            LabSectionCard(title = "Streaks & Easter Eggs") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LabCompactChipButton(
                        label = "Pop Easter Egg",
                        icon = Icons.Rounded.EmojiEvents,
                        onClick = {
                            soundEngine.playHabitComplete()
                            actions.onPopRandomEasterEgg()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    LabCompactChipButton(
                        label = "Hydration 200%",
                        icon = Icons.Rounded.WaterDrop,
                        onClick = {
                            soundEngine.playHydrationDroplet()
                            actions.onTriggerHydrationDouble()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LabCompactChipButton(
                        label = "7-Day Streak",
                        icon = Icons.Rounded.LocalFireDepartment,
                        onClick = {
                            soundEngine.playHabitComplete()
                            actions.onSimulateSevenDayStreak()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    LabCompactChipButton(
                        label = "Reset Today Logs",
                        icon = Icons.Rounded.DeleteOutline,
                        accentBg = colors.coral.copy(alpha = 0.22f),
                        accentFg = colors.coral,
                        onClick = {
                            soundEngine.playUndoOrDelete()
                            actions.onResetTodayLogs()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            LabSectionCard(title = "Auto-Updater & Permissions UI") {
                LabActionPill(
                    label = "Check Real GitHub Now",
                    subtitle = "Bypass the 6-hour launch throttle and query GitHub Releases",
                    icon = Icons.Rounded.Refresh,
                    onClick = {
                        soundEngine.playSoftTap()
                        onDismiss()
                        actions.onCheckRealGitHubNow()
                    },
                )

                LabActionPill(
                    label = "Simulate Update Sheet",
                    subtitle = "Preview the v9.9.9 sheet and animated wavy download progress",
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = {
                        soundEngine.playSoftTap()
                        onDismiss()
                        actions.onSimulateUpdateSheet()
                    },
                )

                LabActionPill(
                    label = "Trigger Update Notification",
                    subtitle = "Post an app update alert to test tapping into the update sheet",
                    icon = Icons.Rounded.NotificationsActive,
                    onClick = {
                        soundEngine.playSoftTap()
                        actions.onTriggerUpdateNotification()
                    },
                )

                LabActionPill(
                    label = "Preview Restricted Settings Guide",
                    subtitle = "Inspect the Android 13+ side-load unlock guide sheet directly",
                    icon = Icons.Rounded.Security,
                    onClick = {
                        soundEngine.playSoftTap()
                        onDismiss()
                        actions.onPreviewRestrictedSettingsGuide()
                    },
                )
            }

            LabSectionCard(title = "Dev Controls & Utilities") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = colors.sheetContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Simulate Missing Permissions",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Show all 6 permissions ungranted in Settings & Onboarding",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        ExpressiveSwitch(
                            checked = simulateMissingPermissions,
                            onCheckedChange = { checked ->
                                soundEngine.playToggle(checked)
                                actions.onToggleSimulateMissingPermissions(checked)
                            },
                        )
                    }
                }

                LabActionPill(
                    label = "Replay Full Onboarding",
                    subtitle = "Open the 5-step guided setup from Page 1 without erasing habits",
                    icon = Icons.Rounded.School,
                    onClick = {
                        soundEngine.playTabSelect(0)
                        onDismiss()
                        actions.onReplayOnboarding()
                    },
                )

                LabActionPill(
                    label = "Force Sync Home Widget",
                    subtitle = "Push latest Room hydration progress to the Glance widget",
                    icon = Icons.Rounded.Layers,
                    onClick = {
                        soundEngine.playSoftTap()
                        actions.onForceSyncWidget()
                    },
                )

                LabActionPill(
                    label = "Rebuild Sound Cache",
                    subtitle = "Clear cadence_sfx_v4 and re-synthesize all 3 acoustic WAV banks",
                    icon = Icons.Rounded.GraphicEq,
                    onClick = {
                        actions.onRebuildSoundCache()
                    },
                )

                LabActionPill(
                    label = "Full Fresh-Install Reset",
                    subtitle = "Wipe habits, logs, shields, alarms, and preferences to day-1 state",
                    icon = Icons.Rounded.DeleteOutline,
                    iconBg = colors.coral.copy(alpha = 0.22f),
                    iconTint = colors.coral,
                    titleColor = colors.coral,
                    onClick = {
                        soundEngine.playUndoOrDelete()
                        onDismiss()
                        actions.onFullFreshInstallReset()
                    },
                )
            }
        }
    }
}

@Composable
private fun LabSectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalCadenceColors.current
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = colors.sheetField,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            content()
        }
    }
}

@Composable
private fun LabCompactChipButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentBg: Color? = null,
    accentFg: Color? = null,
) {
    val colors = LocalCadenceColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val bg = accentBg ?: colors.sheetContainer
    val fg = accentFg ?: MaterialTheme.colorScheme.onSurface
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bg,
        modifier = modifier
            .tactilePressScale(interactionSource = interactionSource)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentFg ?: MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LabMetricRow(
    label: String,
    value: String,
    fontFamily: androidx.compose.ui.text.font.FontFamily,
    fontScale: Float,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = cadenceTabularMetricStyle(
                fontFamily = fontFamily,
                sizeSp = 12f,
                fontScale = fontScale,
                weight = FontWeight.SemiBold,
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun LabActionPill(
    label: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    iconBg: Color? = null,
    iconTint: Color? = null,
    titleColor: Color? = null,
) {
    val colors = LocalCadenceColors.current
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = colors.sheetContainer,
        modifier = Modifier
            .fillMaxWidth()
            .tactilePressScale(interactionSource = interactionSource)
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(iconBg ?: MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint ?: MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = titleColor ?: MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
