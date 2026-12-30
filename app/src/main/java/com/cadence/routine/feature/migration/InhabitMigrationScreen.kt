package com.cadence.routine.feature.migration

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cadence.routine.core.audio.CadenceSoundEngine
import com.cadence.routine.core.designsystem.LocalCadenceColors
import com.cadence.routine.core.designsystem.LocalCadenceFontFamily
import com.cadence.routine.core.designsystem.LocalCadenceFontScale
import com.cadence.routine.core.designsystem.cadenceTabularMetricStyle
import com.cadence.routine.core.designsystem.components.ExpressiveSwitch
import com.cadence.routine.core.designsystem.components.tactilePressScale
import com.cadence.routine.core.designsystem.shape.G2RoundedCornerShape
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 100% solid opaque full-screen migration surface guiding Cadence users to Inhabit.
 * Uses G2 continuous curvature (`smoothing = 0.6f`), tabular numerals on active UI font,
 * zero Unicode emojis, and full 5-theme Light/Dark parity.
 */
@Composable
fun InhabitMigrationScreen(
    state: InhabitMigrationState,
    remindersPaused: Boolean,
    soundEngine: CadenceSoundEngine,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onGrantInstallPermission: () -> Unit,
    onInstallApk: (File) -> Unit,
    onRetry: () -> Unit,
    onOpenFallbackReleases: (String) -> Unit,
    onOpenInhabit: () -> Unit,
    onUninstallCadence: () -> Unit,
    onTogglePauseReminders: (Boolean) -> Unit,
    onContinueToCadence: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalCadenceColors.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    val versionPillText = when (state) {
        is InhabitMigrationState.Ready -> "Inhabit v${state.versionName}"
        is InhabitMigrationState.Downloading -> "Inhabit v${state.versionName}"
        is InhabitMigrationState.Installed -> "Inhabit installed"
        else -> "com.inhabit.app"
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp)
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                ),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Top bar with version badge and subtle close button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = G2RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = versionPillText,
                        style = cadenceTabularMetricStyle(
                            fontFamily = fontFamily,
                            sizeSp = 12f,
                            fontScale = fontScale,
                            weight = FontWeight.SemiBold,
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }

                val closeInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .tactilePressScale(interactionSource = closeInteraction)
                        .clip(CircleShape)
                        .background(colors.card)
                        .clickable(
                            interactionSource = closeInteraction,
                            indication = null,
                        ) {
                            soundEngine.playSoftTap()
                            onContinueToCadence()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Continue to Cadence",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // Header identity transition: Cadence -> Inhabit
            Surface(
                shape = G2RoundedCornerShape(28.dp),
                color = colors.card,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        AppTransitionBadge(
                            label = "Cadence",
                            sublabel = "Current",
                            background = colors.nestedPill,
                            contentTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        AppTransitionBadge(
                            label = "Inhabit",
                            sublabel = "New home",
                            background = MaterialTheme.colorScheme.primaryContainer,
                            contentTint = MaterialTheme.colorScheme.onSurface,
                        ) {
                            InhabitSquircleGlyph(
                                strokeColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                dotColor = MaterialTheme.colorScheme.primary,
                                size = 26.dp,
                            )
                        }
                    }

                    Text(
                        text = if (state is InhabitMigrationState.Installed) {
                            "Inhabit is ready on your phone"
                        } else {
                            "Cadence has moved to Inhabit"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (state is InhabitMigrationState.Installed) {
                            "Open Inhabit to finish setting up your routines, then remove Cadence when ready."
                        } else {
                            "This is the final Cadence update. Install Inhabit right here to stay up to date."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Always-visible Developer Transfer Message card (before and during download)
            Surface(
                shape = G2RoundedCornerShape(26.dp),
                color = colors.elevated,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "A note from the developer",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Cadence has been renamed and rebuilt as Inhabit (com.inhabit.app). All new features, bug fixes, and future releases live in Inhabit going forward.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "What is waiting in Inhabit: daily, weekly, and monthly reports with 9:16 Story cards, the living presence mark, linked habits, improved rolling hydration timers, Quiet Windows, Silent and Vibrate Freeze, and offline JSON backup.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Because the app ID changed, Inhabit installs as a separate app alongside Cadence. Once you finish moving your routines over, you can safely uninstall Cadence to avoid duplicate reminders.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Dynamic state, progress, and action footer
            Surface(
                shape = G2RoundedCornerShape(26.dp),
                color = colors.card,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    when (state) {
                        is InhabitMigrationState.CheckingRelease -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.5.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = "Checking latest Inhabit release...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        is InhabitMigrationState.Ready -> {
                            val sizeLabel = if (state.apkSizeBytes > 0L) {
                                "${formatMb(state.apkSizeBytes)} MB"
                            } else {
                                "Signed APK"
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Ready to download",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "v${state.versionName}  •  $sizeLabel",
                                    style = cadenceTabularMetricStyle(
                                        fontFamily = fontFamily,
                                        sizeSp = 12.5f,
                                        fontScale = fontScale,
                                        weight = FontWeight.SemiBold,
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }

                            Button(
                                onClick = {
                                    soundEngine.playSoftTap()
                                    onStartDownload()
                                },
                                shape = G2RoundedCornerShape(20.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                contentPadding = PaddingValues(vertical = 15.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(19.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Download & Install Inhabit",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }

                        is InhabitMigrationState.Downloading -> {
                            val percent = (state.progress * 100f).roundToInt().coerceIn(0, 100)
                            val sizeReadout = if (state.totalBytes > 0L) {
                                "${formatMb(state.bytesDownloaded)} / ${formatMb(state.totalBytes)} MB"
                            } else {
                                "${formatMb(state.bytesDownloaded)} MB"
                            }
                            Text(
                                text = "Downloading Inhabit v${state.versionName}  •  $percent%  •  $sizeReadout",
                                style = cadenceTabularMetricStyle(
                                    fontFamily = fontFamily,
                                    sizeSp = 13f,
                                    fontScale = fontScale,
                                    weight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )

                            val animatedProgress by animateFloatAsState(
                                targetValue = state.progress.coerceIn(0f, 1f),
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                                label = "migration_download_progress",
                            )
                            val trackColor = colors.nestedPill
                            val barColor = MaterialTheme.colorScheme.primary
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(G2RoundedCornerShape(8.dp)),
                            ) {
                                drawRect(color = trackColor)
                                val fillW = size.width * animatedProgress
                                if (fillW > 2f) {
                                    drawRect(
                                        brush = Brush.horizontalGradient(
                                            listOf(barColor, barColor.copy(alpha = 0.85f)),
                                        ),
                                        size = Size(fillW, size.height),
                                    )
                                }
                            }

                            val cancelInteraction = remember { MutableInteractionSource() }
                            Surface(
                                shape = G2RoundedCornerShape(18.dp),
                                color = colors.nestedPill,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tactilePressScale(interactionSource = cancelInteraction)
                                    .clip(G2RoundedCornerShape(18.dp))
                                    .clickable(
                                        interactionSource = cancelInteraction,
                                        indication = null,
                                    ) {
                                        soundEngine.playUndoOrDelete()
                                        onCancelDownload()
                                    },
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 13.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "Cancel",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }

                        is InhabitMigrationState.NeedsInstallPermission -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Security,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "Allow Cadence to install apps, then Android will launch the Inhabit installer automatically.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            Button(
                                onClick = {
                                    soundEngine.playSoftTap()
                                    onGrantInstallPermission()
                                },
                                shape = G2RoundedCornerShape(20.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                contentPadding = PaddingValues(vertical = 15.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.InstallMobile,
                                    contentDescription = null,
                                    modifier = Modifier.size(19.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Allow Install Permission",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }

                        is InhabitMigrationState.ReadyToInstall -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "The Inhabit installer is downloaded and ready. Tap below if the system prompt did not open.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            Button(
                                onClick = {
                                    soundEngine.playSoftTap()
                                    onInstallApk(state.apkFile)
                                },
                                shape = G2RoundedCornerShape(20.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                contentPadding = PaddingValues(vertical = 15.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.InstallMobile,
                                    contentDescription = null,
                                    modifier = Modifier.size(19.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Install Inhabit",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }

                        is InhabitMigrationState.Installed -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = if (colors.isDark) colors.lime else colors.emerald,
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(
                                    text = "Inhabit is installed on this device.",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }

                            Surface(
                                shape = G2RoundedCornerShape(18.dp),
                                color = colors.nestedPill,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.NotificationsPaused,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Pause Cadence reminders",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "Prevents duplicate alarms from both apps",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    ExpressiveSwitch(
                                        checked = remindersPaused,
                                        onCheckedChange = { paused ->
                                            soundEngine.playToggle(paused)
                                            onTogglePauseReminders(paused)
                                        },
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    soundEngine.playHabitComplete()
                                    onOpenInhabit()
                                },
                                shape = G2RoundedCornerShape(20.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                contentPadding = PaddingValues(vertical = 15.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Open Inhabit",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            val uninstallInteraction = remember { MutableInteractionSource() }
                            Surface(
                                shape = G2RoundedCornerShape(20.dp),
                                color = colors.nestedPill,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tactilePressScale(interactionSource = uninstallInteraction)
                                    .clip(G2RoundedCornerShape(20.dp))
                                    .clickable(
                                        interactionSource = uninstallInteraction,
                                        indication = null,
                                    ) {
                                        soundEngine.playUndoOrDelete()
                                        onUninstallCadence()
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 14.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = colors.coral,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Uninstall Cadence",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }

                        is InhabitMigrationState.Error -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = colors.coral,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            Button(
                                onClick = {
                                    soundEngine.playSoftTap()
                                    onRetry()
                                },
                                shape = G2RoundedCornerShape(20.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                contentPadding = PaddingValues(vertical = 15.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Retry",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }

                            val browserInteraction = remember { MutableInteractionSource() }
                            Surface(
                                shape = G2RoundedCornerShape(20.dp),
                                color = colors.nestedPill,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tactilePressScale(interactionSource = browserInteraction)
                                    .clip(G2RoundedCornerShape(20.dp))
                                    .clickable(
                                        interactionSource = browserInteraction,
                                        indication = null,
                                    ) {
                                        soundEngine.playSoftTap()
                                        onOpenFallbackReleases(state.fallbackReleaseUrl)
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 13.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(17.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Open GitHub Releases",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                TextButton(
                    onClick = {
                        soundEngine.playSoftTap()
                        onContinueToCadence()
                    },
                ) {
                    Text(
                        text = "Continue to Cadence for now",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * Compact tonal migration banner pinned near the top of TodayScreen whenever the user
 * dismisses the full-screen migration flow.
 */
@Composable
fun CadenceMigrationBanner(
    isInhabitInstalled: Boolean,
    onSwitchClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalCadenceColors.current
    val interaction = remember { MutableInteractionSource() }

    Surface(
        shape = G2RoundedCornerShape(22.dp),
        color = colors.elevated,
        modifier = modifier
            .fillMaxWidth()
            .tactilePressScale(interactionSource = interaction)
            .clip(G2RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onSwitchClick,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(G2RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                InhabitSquircleGlyph(
                    strokeColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    dotColor = MaterialTheme.colorScheme.primary,
                    size = 20.dp,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = if (isInhabitInstalled) {
                        "Inhabit is ready to open"
                    } else {
                        "Cadence has moved to Inhabit"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isInhabitInstalled) {
                        "Open Inhabit or pause Cadence alarms"
                    } else {
                        "Tap to read the note and install"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                shape = G2RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primary,
            ) {
                Text(
                    text = if (isInhabitInstalled) "Open" else "Switch",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }
    }
}

@Composable
private fun AppTransitionBadge(
    label: String,
    sublabel: String,
    background: Color,
    contentTint: Color,
    icon: @Composable () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(G2RoundedCornerShape(18.dp))
                .background(background),
            contentAlignment = Alignment.Center,
        ) {
            icon()
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = contentTint,
        )
        Text(
            text = sublabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun InhabitSquircleGlyph(
    strokeColor: Color,
    dotColor: Color,
    size: Dp,
) {
    val frameShape = remember { G2RoundedCornerShape(6.dp) }
    val stemShape = remember { G2RoundedCornerShape(3.dp) }
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokePx = (w * 0.11f).coerceAtLeast(1.8f)
        val outline = frameShape.createOutline(Size(w, h), layoutDirection, this)
        drawOutline(
            outline = outline,
            color = strokeColor,
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
        )
        val stemW = w * 0.18f
        val stemH = h * 0.34f
        val stemTop = h * 0.44f
        val stemLeft = (w - stemW) / 2f
        val stemOutline = stemShape.createOutline(Size(stemW, stemH), layoutDirection, this)
        translate(left = stemLeft, top = stemTop) {
            drawOutline(outline = stemOutline, color = strokeColor)
        }
        drawCircle(
            color = dotColor,
            radius = w * 0.11f,
            center = Offset(w / 2f, h * 0.27f),
        )
    }
}

private fun formatMb(bytes: Long): String {
    val mb = bytes.toDouble() / (1024.0 * 1024.0)
    return String.format(Locale.ENGLISH, "%.1f", mb)
}
