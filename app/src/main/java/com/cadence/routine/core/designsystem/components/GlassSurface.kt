package com.cadence.routine.core.designsystem.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cadence.routine.core.designsystem.LocalCadenceColors
import com.cadence.routine.core.designsystem.LocalCadenceGlassStyle
import com.cadence.routine.core.designsystem.LocalCadenceMotion
import com.cadence.routine.core.designsystem.ScallopedCookieShape
import com.cadence.routine.data.preferences.GlassStyle
import com.cadence.routine.data.preferences.PerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

val LocalCadenceHazeState = staticCompositionLocalOf<HazeState?> { null }

private val GlassTintMorphSpec = tween<Color>(
    durationMillis = 220,
    easing = FastOutSlowInEasing,
)

/**
 * Applies SOLID tonal fill or live in-window FROSTED / TRANSPARENT Haze backdrop blur:
 * - FROSTED: 22.dp blur + 0.78f surface alpha + 1.dp specular rim (18% top -> 4% bottom)
 * - TRANSPARENT: 14.dp blur + 0.52f surface alpha + 1.dp specular rim (24% top -> 6% bottom)
 * Bypassed automatically in LITE performance mode or API < 31 with clean translucent fallback.
 */
fun Modifier.cadenceGlassSurface(
    shape: Shape,
    solidColor: Color,
    hazeState: HazeState? = null,
    glassStyle: GlassStyle? = null,
    tintOverride: Color? = null,
): Modifier = composed {
    val colors = LocalCadenceColors.current
    val motion = LocalCadenceMotion.current
    val resolvedStyle = glassStyle ?: LocalCadenceGlassStyle.current
    val resolvedHaze = hazeState ?: LocalCadenceHazeState.current
    val liveBlurSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        motion.performanceMode != PerformanceMode.LITE

    val targetTintColor = tintOverride ?: when (resolvedStyle) {
        GlassStyle.FROSTED -> solidColor.copy(alpha = 0.78f)
        GlassStyle.TRANSPARENT -> solidColor.copy(alpha = 0.52f)
        GlassStyle.SOLID -> solidColor
    }

    val targetFallbackTint = when (resolvedStyle) {
        GlassStyle.FROSTED -> (tintOverride ?: solidColor).copy(alpha = 0.90f)
        GlassStyle.TRANSPARENT -> (tintOverride ?: solidColor).copy(alpha = 0.76f)
        GlassStyle.SOLID -> solidColor
    }

    val targetRimTop = when (resolvedStyle) {
        GlassStyle.TRANSPARENT -> Color.White.copy(alpha = 0.24f)
        GlassStyle.FROSTED -> Color.White.copy(alpha = 0.18f)
        GlassStyle.SOLID -> Color.Transparent
    }
    val targetRimBottom = when (resolvedStyle) {
        GlassStyle.TRANSPARENT -> Color.White.copy(alpha = 0.06f)
        GlassStyle.FROSTED -> Color.White.copy(alpha = 0.04f)
        GlassStyle.SOLID -> Color.Transparent
    }

    val animTint by if (motion.themeMorphEnabled) {
        animateColorAsState(targetTintColor, GlassTintMorphSpec, label = "glass_tint")
    } else {
        rememberUpdatedState(targetTintColor)
    }
    val animFallback by if (motion.themeMorphEnabled) {
        animateColorAsState(targetFallbackTint, GlassTintMorphSpec, label = "glass_fallback")
    } else {
        rememberUpdatedState(targetFallbackTint)
    }
    val animRimTop by if (motion.themeMorphEnabled) {
        animateColorAsState(targetRimTop, GlassTintMorphSpec, label = "glass_rim_top")
    } else {
        rememberUpdatedState(targetRimTop)
    }
    val animRimBottom by if (motion.themeMorphEnabled) {
        animateColorAsState(targetRimBottom, GlassTintMorphSpec, label = "glass_rim_bottom")
    } else {
        rememberUpdatedState(targetRimBottom)
    }

    when {
        resolvedStyle == GlassStyle.SOLID -> {
            this
                .clip(shape)
                .background(solidColor)
        }

        resolvedHaze != null -> {
            val hazeStyle = HazeStyle(
                backgroundColor = colors.canvas,
                tint = HazeTint(animTint),
                blurRadius = if (resolvedStyle == GlassStyle.TRANSPARENT) 14.dp else 22.dp,
                noiseFactor = if (resolvedStyle == GlassStyle.TRANSPARENT) 0.02f else 0.05f,
                fallbackTint = HazeTint(animFallback),
            )
            val rimBrush = Brush.verticalGradient(listOf(animRimTop, animRimBottom))
            this
                .clip(shape)
                .hazeEffect(state = resolvedHaze, style = hazeStyle) {
                    blurEnabled = liveBlurSupported
                }
                .border(width = 1.dp, brush = rimBrush, shape = shape)
        }

        else -> {
            val rimBrush = Brush.verticalGradient(listOf(animRimTop, animRimBottom))
            this
                .clip(shape)
                .background(animFallback)
                .border(width = 1.dp, brush = rimBrush, shape = shape)
        }
    }
}

/**
 * Tactile Orion Store press scale (`0.97f` spring compress) deferred strictly to the
 * `graphicsLayer` draw phase so pressing triggers zero layout/composition passes.
 */
fun Modifier.tactilePressScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val motion = LocalCadenceMotion.current
    val scaleState: State<Float> = if (motion.animationsEnabled) {
        animateFloatAsState(
            targetValue = if (enabled && pressed) 0.97f else 1f,
            animationSpec = motion.snappyDockSpring(),
            label = "tactile_press_scale",
        )
    } else {
        rememberUpdatedState(if (enabled && pressed) 0.985f else 1f)
    }
    this.graphicsLayer {
        val s = scaleState.value
        scaleX = s
        scaleY = s
    }
}

/**
 * Layered concentric scalloped icon halo (10% outer + 20% inner translucent
 * ScallopedCookieShape layers) inspired by Orion Store featured cards.
 */
@Composable
fun ScallopedHaloBadge(
    icon: ImageVector,
    badgeColor: Color,
    iconTint: Color,
    haloColor: Color,
    modifier: Modifier = Modifier,
    badgeSize: Dp = 46.dp,
    iconSize: Dp = 21.dp,
    coreShape: Shape = ScallopedCookieShape(lobes = 8, depthFraction = 0.11f),
    contentDescription: String? = null,
) {
    val outerShape = ScallopedCookieShape(lobes = 8, depthFraction = 0.10f)
    Box(
        modifier = modifier.size(badgeSize + 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(badgeSize + 18.dp)
                .clip(outerShape)
                .background(haloColor.copy(alpha = 0.10f)),
        )
        Box(
            modifier = Modifier
                .size(badgeSize + 9.dp)
                .clip(outerShape)
                .background(haloColor.copy(alpha = 0.20f)),
        )
        Box(
            modifier = Modifier
                .size(badgeSize)
                .clip(coreShape)
                .background(badgeColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

/**
 * Shared 120fps LazyColumn item fade & placement spec honoring global animation settings.
 */
fun LazyItemScope.cadenceItemPlacement(
    enabled: Boolean,
    modifier: Modifier = Modifier,
): Modifier = if (enabled) {
    modifier.animateItem(
        fadeInSpec = tween(180),
        placementSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        fadeOutSpec = tween(140),
    )
} else {
    modifier
}
