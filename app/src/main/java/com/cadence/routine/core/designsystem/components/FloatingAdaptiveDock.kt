package com.cadence.routine.core.designsystem.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cadence.routine.core.designsystem.FourLeafCloverShape
import com.cadence.routine.core.designsystem.LocalCadenceColors
import com.cadence.routine.core.designsystem.LocalCadenceMotion
import com.cadence.routine.core.designsystem.ScallopedCookieShape
import com.cadence.routine.data.preferences.DockStyle
import com.cadence.routine.data.preferences.GlassStyle

enum class CadenceTab(
    val label: String,
    val icon: ImageVector,
) {
    TODAY("Today", Icons.Rounded.Today),
    ROUTINES("Routines", Icons.Rounded.Loop),
    SHIELDS("Shields", Icons.Rounded.Shield),
    SETTINGS("Settings", Icons.Rounded.Tune),
}

/**
 * Detached floating bottom navigation pill (64.dp base height, CircleShape)
 * with soft periwinkle active pill (`#B4B8FF`) and deep dark indigo foreground (`#181A45`).
 */
@Composable
fun FloatingAdaptiveDock(
    selectedTab: CadenceTab,
    dockStyle: DockStyle,
    dockScale: Float,
    glassStyle: GlassStyle,
    onTabSelected: (CadenceTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalCadenceColors.current
    val motion = LocalCadenceMotion.current
    val clampedScale = dockScale.coerceIn(0.85f, 1.15f)
    val shadowDp = when (glassStyle) {
        GlassStyle.SOLID -> 14.dp
        GlassStyle.FROSTED -> 18.dp
        GlassStyle.TRANSPARENT -> 10.dp
    }

    Box(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .height((64f * clampedScale).dp)
                .shadow(elevation = shadowDp, shape = CircleShape, clip = false)
                .cadenceGlassSurface(
                    shape = CircleShape,
                    solidColor = colors.card,
                    glassStyle = glassStyle,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(horizontal = (8f * clampedScale).dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy((4f * clampedScale).dp),
            ) {
                CadenceTab.entries.forEach { tab ->
                    DockTabItem(
                        tab = tab,
                        isSelected = tab == selectedTab,
                        dockStyle = dockStyle,
                        scale = clampedScale,
                        animationsEnabled = motion.animationsEnabled,
                        onClick = { onTabSelected(tab) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DockTabItem(
    tab: CadenceTab,
    isSelected: Boolean,
    dockStyle: DockStyle,
    scale: Float,
    animationsEnabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalCadenceColors.current
    val motion = LocalCadenceMotion.current
    val interactionSource = remember { MutableInteractionSource() }

    val activePillBg = if (colors.isDark) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val activePillFg = if (colors.isDark) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }

    val pillColor by animateColorAsState(
        targetValue = if (isSelected) activePillBg else Color.Transparent,
        animationSpec = motion.snappyDockSpring(),
        label = "dock_pill_color",
    )

    val contentTint by animateColorAsState(
        targetValue = if (isSelected) activePillFg else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = motion.snappyDockSpring(),
        label = "dock_tint",
    )

    val iconSize = (20f * scale).dp
    val labelSizeSp = (13f * scale).sp

    when (dockStyle) {
        DockStyle.PILL -> {
            val hPad by animateDpAsState(
                targetValue = if (isSelected) (18f * scale).dp else (13f * scale).dp,
                animationSpec = motion.snappyDockSpring(),
                label = "pill_h_pad",
            )
            Row(
                modifier = Modifier
                    .tactilePressScale(interactionSource = interactionSource)
                    .height((48f * scale).dp)
                    .clip(CircleShape)
                    .background(pillColor)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Tab,
                        onClick = onClick,
                    )
                    .padding(horizontal = hPad),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = tab.label,
                    tint = contentTint,
                    modifier = Modifier.size(iconSize),
                )
                AnimatedVisibility(
                    visible = isSelected,
                    enter = expandHorizontally(motion.snappyDockSpring()) + fadeIn(),
                    exit = shrinkHorizontally(motion.snappyDockSpring()) + fadeOut(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(modifier = Modifier.width((7f * scale).dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = labelSizeSp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = contentTint,
                            maxLines = 1,
                            overflow = TextOverflow.Clip,
                        )
                    }
                }
            }
        }

        DockStyle.ICONS_ONLY -> {
            Box(
                modifier = Modifier
                    .tactilePressScale(interactionSource = interactionSource)
                    .size((48f * scale).dp)
                    .clip(CircleShape)
                    .background(pillColor)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Tab,
                        onClick = onClick,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = tab.label,
                    tint = contentTint,
                    modifier = Modifier.size((22f * scale).dp),
                )
            }
        }

        DockStyle.LABELED -> {
            Column(
                modifier = Modifier
                    .tactilePressScale(interactionSource = interactionSource)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Tab,
                        onClick = onClick,
                    )
                    .padding(horizontal = (10f * scale).dp, vertical = (4f * scale).dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .height((30f * scale).dp)
                        .width((48f * scale).dp)
                        .clip(CircleShape)
                        .background(pillColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = contentTint,
                        modifier = Modifier.size((19f * scale).dp),
                    )
                }
                Spacer(modifier = Modifier.height((2f * scale).dp))
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = (10f * scale).sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }

        DockStyle.SHAPE_SHIFT -> {
            val rotationState = animateFloatAsState(
                targetValue = if (isSelected && animationsEnabled) 22.5f else 0f,
                animationSpec = motion.snappyDockSpring(),
                label = "shape_shift_rot",
            )
            val badgeScaleState = animateFloatAsState(
                targetValue = if (isSelected) 1f else 0.88f,
                animationSpec = motion.snappyDockSpring(),
                label = "shape_shift_scale",
            )
            val organicShape = remember(tab.ordinal) {
                if (tab.ordinal % 2 == 0) {
                    ScallopedCookieShape(lobes = 8, depthFraction = 0.11f)
                } else {
                    FourLeafCloverShape(depthFraction = 0.15f)
                }
            }

            Column(
                modifier = Modifier
                    .tactilePressScale(interactionSource = interactionSource)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Tab,
                        onClick = onClick,
                    )
                    .padding(horizontal = (10f * scale).dp, vertical = (4f * scale).dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier.size((34f * scale).dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size((34f * scale).dp)
                            .graphicsLayer {
                                rotationZ = rotationState.value
                                val s = badgeScaleState.value
                                scaleX = s
                                scaleY = s
                            }
                            .clip(organicShape)
                            .background(pillColor),
                    )
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = contentTint,
                        modifier = Modifier.size((18f * scale).dp),
                    )
                }
                Spacer(modifier = Modifier.height((2f * scale).dp))
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = (9.5f * scale).sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}
