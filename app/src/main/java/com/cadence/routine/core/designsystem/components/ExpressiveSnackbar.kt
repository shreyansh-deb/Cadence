package com.cadence.routine.core.designsystem.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cadence.routine.core.designsystem.CadencePaletteTokens
import com.cadence.routine.core.designsystem.LocalCadenceGlassStyle
import com.cadence.routine.core.designsystem.LocalCadenceMotion
import com.cadence.routine.core.designsystem.ScallopedCookieShape
import com.cadence.routine.data.preferences.GlassStyle
import kotlinx.coroutines.delay

@Immutable
data class CadenceSnackbarData(
    val id: Long = System.nanoTime(),
    val message: String,
    val actionLabel: String? = null,
    val icon: ImageVector = Icons.Rounded.WaterDrop,
    val onAction: (() -> Unit)? = null,
)

/**
 * Detached royal-indigo (#474ED1) floating pill positioned cleanly above the adaptive dock.
 * Features a left ScallopedCookieShape lavender icon badge, crisp white copy, dark
 * translucent action pill, and X dismiss button.
 */
@Composable
fun ExpressiveSnackbarHost(
    snackbarData: CadenceSnackbarData?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    autoDismissMs: Long = 4200L,
) {
    val motion = LocalCadenceMotion.current

    LaunchedEffect(snackbarData?.id) {
        if (snackbarData != null) {
            delay(autoDismissMs)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = snackbarData != null,
        modifier = modifier,
        enter = slideInVertically(
            animationSpec = motion.snappyDockSpring(),
            initialOffsetY = { it / 2 },
        ) + fadeIn(tween(150)) + scaleIn(
            animationSpec = motion.snappyDockSpring(),
            initialScale = 0.94f,
        ),
        exit = slideOutVertically(
            animationSpec = motion.snappyDockSpring(),
            targetOffsetY = { it / 2 },
        ) + fadeOut(tween(120)) + scaleOut(targetScale = 0.94f),
    ) {
        snackbarData?.let { data ->
            ExpressiveSnackbar(
                data = data,
                onDismiss = onDismiss,
            )
        }
    }
}

@Composable
fun ExpressiveSnackbar(
    data: CadenceSnackbarData,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDarkBackdrop = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val glassStyle = LocalCadenceGlassStyle.current
    val snackbarTint = when (glassStyle) {
        GlassStyle.SOLID -> CadencePaletteTokens.SnackbarIndigo
        GlassStyle.CLEAR -> CadencePaletteTokens.SnackbarIndigo.copy(alpha = if (isDarkBackdrop) 0.34f else 0.72f)
        GlassStyle.LIQUID_GLASS -> Color.Transparent
    }
    val messageColor = if (glassStyle == GlassStyle.LIQUID_GLASS) {
        MaterialTheme.colorScheme.onSurface
    } else {
        Color.White
    }
    val actionChipBg = if (glassStyle == GlassStyle.LIQUID_GLASS && !isDarkBackdrop) {
        Color(0xD922277A)
    } else {
        Color(0x52090B2E)
    }
    val actionInteraction = remember { MutableInteractionSource() }
    val dismissInteraction = remember { MutableInteractionSource() }

    CadenceGlassSurface(
        shape = CircleShape,
        solidColor = CadencePaletteTokens.SnackbarIndigo,
        tintOverride = snackbarTint,
        liquidTintOverride = snackbarTint.takeIf { it.alpha > 0f },
        glassStyle = glassStyle,
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 12.dp, shape = CircleShape, clip = false),
    ) {
        Row(
            modifier = Modifier
                .padding(start = 8.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(ScallopedCookieShape(lobes = 8, depthFraction = 0.11f))
                    .background(Color(0xFFDCE0FF)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = data.icon,
                    contentDescription = null,
                    tint = Color(0xFF22277A),
                    modifier = Modifier.size(19.dp),
                )
            }

            Text(
                text = data.message,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = messageColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )

            if (data.actionLabel != null && data.onAction != null) {
                Box(
                    modifier = Modifier
                        .tactilePressScale(interactionSource = actionInteraction)
                        .clip(CircleShape)
                        .background(actionChipBg)
                        .clickable(
                            interactionSource = actionInteraction,
                            indication = null,
                        ) {
                            data.onAction.invoke()
                            onDismiss()
                        }
                        .padding(horizontal = 13.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = data.actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFFE6E8FF),
                    )
                }
            }

            IconButton(
                onClick = onDismiss,
                interactionSource = dismissInteraction,
                modifier = Modifier
                    .tactilePressScale(interactionSource = dismissInteraction)
                    .size(32.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(17.dp),
                )
            }
        }
    }
}
