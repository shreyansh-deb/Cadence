package com.cadence.routine.core.designsystem.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.cadence.routine.core.designsystem.LocalCadenceColors
import com.cadence.routine.core.designsystem.LocalCadenceMotion

/**
 * Material 3 Expressive pill toggle switch displaying a crisp rounded Check icon
 * inside an expanded thumb when ON, and a Close icon when OFF.
 */
@Composable
fun ExpressiveSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = LocalCadenceColors.current
    val motion = LocalCadenceMotion.current
    val interactionSource = remember { MutableInteractionSource() }

    val trackWidth = 54.dp
    val trackHeight = 32.dp

    val thumbSize by animateDpAsState(
        targetValue = if (checked) 24.dp else 18.dp,
        animationSpec = motion.expressiveSpring(),
        label = "switch_thumb_size",
    )

    val thumbOffsetX by animateDpAsState(
        targetValue = if (checked) 26.dp else 7.dp,
        animationSpec = motion.expressiveSpring(),
        label = "switch_thumb_offset",
    )

    val trackColor by animateColorAsState(
        targetValue = when {
            !enabled -> colors.nestedPill.copy(alpha = 0.45f)
            checked -> MaterialTheme.colorScheme.primary
            else -> colors.nestedPill
        },
        animationSpec = motion.expressiveSpring(),
        label = "switch_track_color",
    )

    val thumbColor by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            checked -> MaterialTheme.colorScheme.onPrimary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = motion.expressiveSpring(),
        label = "switch_thumb_color",
    )

    val iconTint = if (checked) {
        MaterialTheme.colorScheme.primary
    } else {
        colors.nestedPill
    }

    val borderColor = if (checked) {
        Color.Transparent
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
    }

    Box(
        modifier = modifier
            .tactilePressScale(interactionSource = interactionSource, enabled = enabled)
            .size(width = trackWidth, height = trackHeight)
            .clip(CircleShape)
            .background(trackColor)
            .border(width = 1.5.dp, color = borderColor, shape = CircleShape)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = null,
                onValueChange = onCheckedChange,
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(thumbOffsetX.roundToPx(), 0) }
                .size(thumbSize)
                .clip(CircleShape)
                .background(thumbColor),
            contentAlignment = Alignment.Center,
        ) {
            Crossfade(
                targetState = checked,
                label = "switch_icon_crossfade",
            ) { isChecked ->
                Icon(
                    imageVector = if (isChecked) Icons.Rounded.Check else Icons.Rounded.Close,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(if (isChecked) 15.dp else 12.dp),
                )
            }
        }
    }
}
