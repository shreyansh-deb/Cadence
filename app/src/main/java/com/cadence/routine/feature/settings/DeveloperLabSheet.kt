package com.cadence.routine.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cadence.routine.BuildConfig
import com.cadence.routine.core.audio.CadenceSoundEngine
import com.cadence.routine.core.designsystem.LocalCadenceColors
import com.cadence.routine.core.designsystem.LocalCadenceFontFamily
import com.cadence.routine.core.designsystem.LocalCadenceFontScale
import com.cadence.routine.core.designsystem.ScallopedCookieShape
import com.cadence.routine.core.designsystem.cadenceTabularMetricStyle
import com.cadence.routine.core.designsystem.components.tactilePressScale

/**
 * Clean 100% opaque Developer Lab sandbox for inspecting the Auto-Updater pipeline live.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeveloperLabSheet(
    soundEngine: CadenceSoundEngine,
    canInstallPackages: Boolean,
    autoUpdateNotificationsEnabled: Boolean,
    skippedVersion: String,
    lastNotifiedVersion: String,
    onCheckRealGitHubNow: () -> Unit,
    onSimulateUpdateSheet: () -> Unit,
    onTriggerUpdateNotification: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalCadenceColors.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                        text = "Live diagnostics and release pipeline testing",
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

            // Build & State Snapshot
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

            // Auto-Updater Sandbox Group
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = colors.sheetField,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Auto-Updater",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    LabActionPill(
                        label = "Check Real GitHub Now",
                        subtitle = "Bypass the 6-hour launch throttle and query GitHub Releases",
                        icon = Icons.Rounded.Refresh,
                        onClick = {
                            soundEngine.playSoftTap()
                            onCheckRealGitHubNow()
                        },
                    )

                    LabActionPill(
                        label = "Simulate Update Sheet",
                        subtitle = "Preview the v9.9.9 sheet and animated wavy download progress",
                        icon = Icons.Rounded.AutoAwesome,
                        onClick = {
                            soundEngine.playSoftTap()
                            onSimulateUpdateSheet()
                        },
                    )

                    LabActionPill(
                        label = "Trigger Update Notification",
                        subtitle = "Post an app update alert to test tapping into the update sheet",
                        icon = Icons.Rounded.NotificationsActive,
                        onClick = {
                            soundEngine.playSoftTap()
                            onTriggerUpdateNotification()
                        },
                    )
                }
            }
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
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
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
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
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
