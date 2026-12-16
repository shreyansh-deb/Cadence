package com.cadence.routine.core.designsystem.components

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cadence.routine.core.designsystem.LocalCadenceGlassStyle
import com.cadence.routine.core.designsystem.LocalCadenceMotion
import com.cadence.routine.core.designsystem.ScallopedCookieShape
import com.cadence.routine.core.designsystem.glass.LiquidBackdropState
import com.cadence.routine.core.designsystem.glass.LiquidGlassBackdropLayer
import com.cadence.routine.core.designsystem.glass.LiquidGlassVariant
import com.cadence.routine.core.designsystem.glass.LocalLiquidBackdropState
import com.cadence.routine.core.designsystem.glass.isLiquidGlassShaderActive
import com.cadence.routine.core.designsystem.glass.liquidGlassBackdropSource
import com.cadence.routine.data.preferences.GlassStyle
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

val LocalCadenceHazeState = staticCompositionLocalOf<HazeState?> { null }

/**
 * Combined backdrop source attached strictly to scrollable LazyColumn/HorizontalPager content
 * so floating controls (dock, FAB, snackbar, top utility pills) stay outside the capture tree.
 */
fun Modifier.cadenceBackdropSource(
    key: String,
    hazeState: HazeState? = null,
    liquidBackdropState: LiquidBackdropState? = null,
): Modifier = composed {
    val resolvedHaze = hazeState ?: LocalCadenceHazeState.current
    val resolvedLiquid = liquidBackdropState ?: LocalLiquidBackdropState.current
    val glassStyle = LocalCadenceGlassStyle.current
    val motion = LocalCadenceMotion.current
    val needsHazeSource = glassStyle == GlassStyle.TRANSLUCENT &&
        !isLiquidGlassShaderActive(motion.performanceMode)

    val withHaze = if (resolvedHaze != null && needsHazeSource) {
        this.hazeSource(state = resolvedHaze, key = key)
    } else {
        this
    }
    withHaze.liquidGlassBackdropSource(state = resolvedLiquid)
}

/**
 * Full-bleed root backdrop recorder enclosing scrolling content cleanly BEFORE any
 * `statusBarsPadding()` or `navigationBarsPadding()` so recorded backdrop bounds match
 * exact window coordinates with zero status-bar vertical shift.
 */
@Composable
fun LiquidBackdropHost(
    key: String,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = LocalCadenceHazeState.current,
    liquidBackdropState: LiquidBackdropState? = LocalLiquidBackdropState.current,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .cadenceBackdropSource(
                key = key,
                hazeState = hazeState,
                liquidBackdropState = liquidBackdropState,
            ),
        content = content,
    )
}

/**
 * Unified floating container rendering:
 * - [GlassStyle.SOLID]: 100% opaque tonal surfaces matching the active theme.
 * - [GlassStyle.TRANSLUCENT]: 2-stage GPU blur + non-inverting AGSL refraction + vibrancy + luminous glass body
 *   on API 33+, with low-blur Haze fallback on API < 33 / LITE mode.
 * - [GlassStyle.LIQUID_GLASS]: Pure 1-stage crystal-clear AGSL optical refraction (zero blur, zero milky
 *   middle wash, curved-edge refraction, edge-only chromatic split, and directional specular rim).
 */
@Composable
fun CadenceGlassSurface(
    shape: Shape,
    solidColor: Color,
    modifier: Modifier = Modifier,
    cornerRadius: Dp? = null,
    liquidBlurRadius: Dp = 8.dp,
    refractionBoost: Float = 0f,
    hazeState: HazeState? = LocalCadenceHazeState.current,
    backdropState: LiquidBackdropState? = LocalLiquidBackdropState.current,
    glassStyle: GlassStyle = LocalCadenceGlassStyle.current,
    tintOverride: Color? = null,
    liquidTintOverride: Color? = null,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    when (glassStyle) {
        GlassStyle.SOLID -> {
            Box(
                modifier = modifier
                    .clip(shape)
                    .background(solidColor),
                contentAlignment = contentAlignment,
                content = content,
            )
        }

        GlassStyle.TRANSLUCENT -> {
            Box(
                modifier = modifier.clip(shape),
                contentAlignment = contentAlignment,
            ) {
                LiquidGlassBackdropLayer(
                    shape = shape,
                    variant = LiquidGlassVariant.TRANSLUCENT_BLURRED,
                    cornerRadius = cornerRadius,
                    blurRadius = liquidBlurRadius,
                    refractionBoost = refractionBoost,
                    tintOverride = liquidTintOverride ?: tintOverride,
                    hazeState = hazeState,
                    backdropState = backdropState,
                    modifier = Modifier.matchParentSize(),
                )
                content()
            }
        }

        GlassStyle.LIQUID_GLASS -> {
            Box(
                modifier = modifier.clip(shape),
                contentAlignment = contentAlignment,
            ) {
                LiquidGlassBackdropLayer(
                    shape = shape,
                    variant = LiquidGlassVariant.CRYSTAL_CLEAR,
                    cornerRadius = cornerRadius,
                    blurRadius = 0.dp,
                    refractionBoost = refractionBoost,
                    tintOverride = liquidTintOverride,
                    hazeState = hazeState,
                    backdropState = backdropState,
                    modifier = Modifier.matchParentSize(),
                )
                content()
            }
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
    coreRotationDegrees: (() -> Float)? = null,
    contentDescription: String? = null,
) {
    val outerShape = ScallopedCookieShape(lobes = 8, depthFraction = 0.10f)
    Box(
        modifier = modifier
            .size(badgeSize + 18.dp)
            .then(
                if (coreRotationDegrees != null) {
                    Modifier.graphicsLayer {
                        rotationZ = coreRotationDegrees()
                    }
                } else {
                    Modifier
                },
            ),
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
            contentAlignment = androidx.compose.ui.Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier
                    .size(iconSize)
                    .then(
                        if (coreRotationDegrees != null) {
                            Modifier.graphicsLayer {
                                rotationZ = -coreRotationDegrees()
                            }
                        } else {
                            Modifier
                        },
                    ),
            )
        }
    }
}

fun LazyItemScope.cadenceItemPlacement(animationsEnabled: Boolean): Modifier {
    return if (animationsEnabled) {
        Modifier.animateItem()
    } else {
        Modifier
    }
}

fun LazyItemScope.cadenceItemPlacement(
    enabled: Boolean,
    modifier: Modifier,
): Modifier {
    return modifier.then(
        if (enabled) {
            Modifier.animateItem()
        } else {
            Modifier
        },
    )
}
