package com.cadence.routine.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cadence.routine.core.designsystem.FourLeafCloverShape
import com.cadence.routine.core.designsystem.LocalCadenceColors
import com.cadence.routine.core.designsystem.TonalBentoSpec
import com.cadence.routine.data.local.HabitColorTone
import com.cadence.routine.data.local.HabitIconKey

fun habitIconFor(key: HabitIconKey): ImageVector = when (key) {
    HabitIconKey.WATER -> Icons.Rounded.WaterDrop
    HabitIconKey.NUTRITION -> Icons.Rounded.Spa
    HabitIconKey.FOCUS -> Icons.Rounded.Bolt
    HabitIconKey.FITNESS -> Icons.AutoMirrored.Rounded.DirectionsRun
    HabitIconKey.READ -> Icons.AutoMirrored.Rounded.MenuBook
    HabitIconKey.SLEEP -> Icons.Rounded.Bedtime
}

/**
 * Borderless Orion-style tonal Bento card with subtle 8% organic watermark
 * bleeding softly off the bottom-right corner.
 */
@Composable
fun TonalBentoCard(
    tone: HabitColorTone,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    watermarkShape: Shape = FourLeafCloverShape(),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.(TonalBentoSpec) -> Unit,
) {
    val colors = LocalCadenceColors.current
    val spec = colors.tonalBento(tone)
    val shape = RoundedCornerShape(cornerRadius)
    val watermarkTint = if (colors.isDark) {
        Color.White.copy(alpha = 0.08f)
    } else {
        spec.onContainer.copy(alpha = 0.07f)
    }

    val interactionSource = remember { MutableInteractionSource() }
    val clickMod = if (onClick != null) {
        Modifier
            .tactilePressScale(interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
    } else {
        Modifier
    }

    Surface(
        shape = shape,
        color = Color.Transparent,
        modifier = modifier
            .then(clickMod)
            .clip(shape)
            .background(Brush.linearGradient(listOf(spec.start, spec.end))),
    ) {
        Box(modifier = Modifier.clipToBounds()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 34.dp, y = 34.dp)
                    .size(144.dp)
                    .clip(watermarkShape)
                    .background(watermarkTint),
            )
            Canvas(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(110.dp),
            ) {
                drawCircle(
                    color = watermarkTint,
                    radius = size.minDimension * 0.46f,
                    center = Offset(size.width * 0.88f, size.height * 0.88f),
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
            content(spec)
        }
    }
}

/**
 * Borderless neutral surface Bento card relying on soft tonal depth rather than stiff outlines.
 */
@Composable
fun SurfaceBentoCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    containerColor: Color = LocalCadenceColors.current.card,
    watermarkShape: Shape? = null,
    watermarkColor: Color = Color.Transparent,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val clickMod = if (onClick != null) {
        Modifier
            .tactilePressScale(interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
    } else {
        Modifier
    }

    Surface(
        shape = shape,
        color = containerColor,
        modifier = modifier
            .then(clickMod)
            .clip(shape),
    ) {
        Box(modifier = Modifier.clipToBounds()) {
            if (watermarkShape != null && watermarkColor != Color.Transparent) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 30.dp, y = 30.dp)
                        .size(120.dp)
                        .clip(watermarkShape)
                        .background(watermarkColor.copy(alpha = 0.08f)),
                )
            }
            content()
        }
    }
}
