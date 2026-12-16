package com.cadence.routine.core.permissions

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cadence.routine.core.audio.CadenceSoundEngine
import com.cadence.routine.core.designsystem.LocalCadenceColors
import com.cadence.routine.core.designsystem.components.tactilePressScale
import com.cadence.routine.data.local.HabitColorTone

/**
 * Shared 6-row Android permission checklist used inside Onboarding Page 5
 * and Settings -> Permissions & Reliability.
 */
@Composable
fun PermissionsHubRows(
    snapshot: CadencePermissionSnapshot,
    soundEngine: CadenceSoundEngine,
    iconBgColor: Color,
    dividerColor: Color,
    onRequestNotifications: () -> Unit,
    modifier: Modifier = Modifier,
    onShowRestrictedGuide: ((RestrictedPermissionTarget) -> Unit)? = null,
    onRestrictedAttempted: ((RestrictedPermissionTarget) -> Unit)? = null,
) {
    val context = LocalContext.current
    val colors = LocalCadenceColors.current

    Column(modifier = modifier) {
        if (!snapshot.overlayGranted) {
            val roseTone = colors.tonalBento(HabitColorTone.ROSE)
            val bannerInteraction = remember { MutableInteractionSource() }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = roseTone.start,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp)
                    .tactilePressScale(interactionSource = bannerInteraction)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(
                        interactionSource = bannerInteraction,
                        indication = null,
                    ) {
                        soundEngine.playSoftTap()
                        onRestrictedAttempted?.invoke(RestrictedPermissionTarget.OVERLAY)
                        CadencePermissions.openOverlaySettings(context)
                    },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = roseTone.onContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Grant Display Over Apps to make Lockdown 100% un-bypassable over Home, Back, and Recents.",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = roseTone.onContainer,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        PermissionItemRow(
            title = "Notifications",
            subtitle = "Shows gentle reminders, alarm controls, and habit check-ins.",
            icon = Icons.Rounded.NotificationsActive,
            iconBgColor = iconBgColor,
            granted = snapshot.notificationsGranted,
            onGrantClick = {
                soundEngine.playSoftTap()
                onRequestNotifications()
            },
        )
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 12.dp),
            color = dividerColor,
        )
        PermissionItemRow(
            title = "Exact Alarms",
            subtitle = "Fires your habits and water reminders on the exact minute without Android delaying them.",
            icon = Icons.Rounded.Alarm,
            iconBgColor = iconBgColor,
            granted = snapshot.exactAlarmsGranted,
            onGrantClick = {
                soundEngine.playSoftTap()
                CadencePermissions.openExactAlarmSettings(context)
            },
        )
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 12.dp),
            color = dividerColor,
        )
        PermissionItemRow(
            title = "Full-Screen Takeovers",
            subtitle = "Wakes your screen directly for strict Lockdown reminders even when locked.",
            icon = Icons.Rounded.Fullscreen,
            iconBgColor = iconBgColor,
            granted = snapshot.fullScreenIntentGranted,
            onGrantClick = {
                soundEngine.playSoftTap()
                CadencePermissions.openFullScreenIntentSettings(context)
            },
        )
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 12.dp),
            color = dividerColor,
        )
        PermissionItemRow(
            title = "Display Over Apps",
            subtitle = "Keeps Lockdown reminders and Focus Shields pinned over other apps so they can't be swiped away.",
            icon = Icons.Rounded.Layers,
            iconBgColor = iconBgColor,
            granted = snapshot.overlayGranted,
            restrictedHintClick = if (!snapshot.overlayGranted && onShowRestrictedGuide != null) {
                {
                    soundEngine.playSoftTap()
                    onShowRestrictedGuide(RestrictedPermissionTarget.OVERLAY)
                }
            } else {
                null
            },
            onGrantClick = {
                soundEngine.playSoftTap()
                onRestrictedAttempted?.invoke(RestrictedPermissionTarget.OVERLAY)
                CadencePermissions.openOverlaySettings(context)
            },
        )
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 12.dp),
            color = dividerColor,
        )
        PermissionItemRow(
            title = "Usage Access",
            subtitle = "Detects when a shielded app opens and tracks your Daily Cap time budget.",
            icon = Icons.Rounded.QueryStats,
            iconBgColor = iconBgColor,
            granted = snapshot.usageAccessGranted,
            restrictedHintClick = if (!snapshot.usageAccessGranted && onShowRestrictedGuide != null) {
                {
                    soundEngine.playSoftTap()
                    onShowRestrictedGuide(RestrictedPermissionTarget.USAGE_ACCESS)
                }
            } else {
                null
            },
            onGrantClick = {
                soundEngine.playSoftTap()
                onRestrictedAttempted?.invoke(RestrictedPermissionTarget.USAGE_ACCESS)
                CadencePermissions.openUsageAccessSettings(context)
            },
        )
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 12.dp),
            color = dividerColor,
        )
        PermissionItemRow(
            title = "Unrestricted Battery",
            subtitle = "Stops Android from pausing your alarms, Lockdown, or Focus Shields in the background.",
            icon = Icons.Rounded.BatteryChargingFull,
            iconBgColor = iconBgColor,
            granted = snapshot.batteryOptimizationExempt,
            onGrantClick = {
                soundEngine.playSoftTap()
                BatteryOptimizationHelper.requestIgnoreBatteryOptimizations(context)
            },
        )
    }
}

@Composable
private fun PermissionItemRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconBgColor: Color,
    granted: Boolean,
    onGrantClick: () -> Unit,
    restrictedHintClick: (() -> Unit)? = null,
) {
    val colors = LocalCadenceColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(iconBgColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (granted) {
                    if (colors.isDark) colors.lime else colors.emerald
                } else {
                    MaterialTheme.colorScheme.primary
                },
                modifier = Modifier.size(20.dp),
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (restrictedHintClick != null) {
                Text(
                    text = "Restricted on Android 13+? Quick 10s unlock guide",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .clip(CircleShape)
                        .clickable(onClick = restrictedHintClick)
                        .padding(vertical = 2.dp),
                )
            }
        }

        if (granted) {
            Surface(
                shape = CircleShape,
                color = colors.emerald,
                modifier = Modifier.defaultMinSize(minWidth = 96.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = colors.onEmerald,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "Granted",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onEmerald,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        } else {
            val grantInteraction = remember { MutableInteractionSource() }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .defaultMinSize(minWidth = 96.dp)
                    .tactilePressScale(interactionSource = grantInteraction)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = grantInteraction,
                        indication = null,
                        onClick = onGrantClick,
                    ),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Grant",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}
