package com.cadence.routine.core.designsystem.glass

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.cadence.routine.core.designsystem.LocalCadenceColors
import com.cadence.routine.core.designsystem.LocalCadenceGlassStyle
import com.cadence.routine.core.designsystem.LocalCadenceMotion
import com.cadence.routine.data.preferences.GlassStyle
import com.cadence.routine.data.preferences.PerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import org.intellij.lang.annotations.Language
import kotlin.math.min
import kotlin.math.roundToInt

enum class LiquidGlassVariant {
    /** 2-stage Gaussian blur -> non-inverting AGSL refraction, vibrancy, and luminous tint body. */
    TRANSLUCENT_BLURRED,

    /** Ported verbatim from Folio: 1-stage AGSL refraction/aberration + thin clear interior tint + specular rim. */
    CRYSTAL_CLEAR,
}

@Stable
class LiquidBackdropState(
    val graphicsLayer: GraphicsLayer,
) {
    var backdropOriginInWindow by mutableStateOf(Offset.Zero)
    var backdropSizePx by mutableStateOf(IntSize.Zero)
}

val LocalLiquidBackdropState = staticCompositionLocalOf<LiquidBackdropState?> { null }
val LocalLiquidBackdropCaptureEnabled = staticCompositionLocalOf { true }

@Composable
fun rememberLiquidBackdropState(): LiquidBackdropState {
    val layer = rememberGraphicsLayer()
    return remember(layer) { LiquidBackdropState(layer) }
}

fun isLiquidGlassShaderActive(performanceMode: PerformanceMode): Boolean {
    return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        performanceMode != PerformanceMode.LITE &&
        liquidGlassShaderSupported
}

/**
 * Records scrolling content into a shared [GraphicsLayer] when optical glass ([GlassStyle.TRANSLUCENT] or
 * [GlassStyle.LIQUID_GLASS]) is active. Explicitly paints [MaterialTheme.colorScheme.background] inside
 * the recorded layer first so background regions reflect OLED, Dark, Dusk, or Light.
 */
fun Modifier.liquidGlassBackdropSource(
    state: LiquidBackdropState? = null,
    enabled: Boolean? = null,
): Modifier = composed {
    val resolvedState = state ?: LocalLiquidBackdropState.current
    val glassStyle = LocalCadenceGlassStyle.current
    val motion = LocalCadenceMotion.current
    val captureEnabledByHost = LocalLiquidBackdropCaptureEnabled.current
    val activeBackgroundColor = MaterialTheme.colorScheme.background
    val shouldCapture = enabled ?: (
        captureEnabledByHost &&
            (glassStyle == GlassStyle.TRANSLUCENT || glassStyle == GlassStyle.LIQUID_GLASS) &&
            isLiquidGlassShaderActive(motion.performanceMode)
        )

    if (resolvedState == null || !shouldCapture) {
        this
    } else {
        this
            .onSizeChanged { measured ->
                resolvedState.backdropSizePx = measured
            }
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    resolvedState.backdropOriginInWindow = coords.boundsInWindow().topLeft
                }
            }
            .drawWithContent {
                val recordSize = if (
                    resolvedState.backdropSizePx.width > 0 &&
                    resolvedState.backdropSizePx.height > 0
                ) {
                    resolvedState.backdropSizePx
                } else {
                    IntSize(
                        width = size.width.roundToInt().coerceAtLeast(1),
                        height = size.height.roundToInt().coerceAtLeast(1),
                    )
                }
                resolvedState.graphicsLayer.record(size = recordSize) {
                    drawRect(color = activeBackgroundColor)
                    this@drawWithContent.drawContent()
                }
                drawLayer(resolvedState.graphicsLayer)
            }
    }
}

/**
 * Optical backdrop renderer behind foreground controls:
 * - [LiquidGlassVariant.TRANSLUCENT_BLURRED] ([GlassStyle.TRANSLUCENT]): 2-stage Gaussian blur ([blurRadius], 7–9.dp)
 *   chained into non-inverting AGSL refraction + vibrancy + luminous glass body on API 33+, with low-blur
 *   Haze fallback on API 26–32 / LITE mode.
 * - [LiquidGlassVariant.CRYSTAL_CLEAR] ([GlassStyle.LIQUID_GLASS]): Direct port of Folio's Liquid Glass
 *   (surfaceLayer crop with 1:1 window-coordinate alignment -> [FOLIO_AGSL_LIQUID_GLASS] -> thin
 *   clear interior tint -> radial specular rim gleam + linear rim border) on API 33+, with Folio's
 *   low-opacity fallback on API 26–32 / LITE mode.
 */
@Composable
fun LiquidGlassBackdropLayer(
    shape: Shape,
    modifier: Modifier = Modifier,
    variant: LiquidGlassVariant = LiquidGlassVariant.TRANSLUCENT_BLURRED,
    cornerRadius: Dp? = null,
    blurRadius: Dp = 8.dp,
    refractionBoost: Float = 0f,
    tintOverride: Color? = null,
    hazeState: HazeState? = null,
    backdropState: LiquidBackdropState? = LocalLiquidBackdropState.current,
) {
    val cadenceColors = LocalCadenceColors.current
    val motion = LocalCadenceMotion.current
    val density = LocalDensity.current
    val activeBg = MaterialTheme.colorScheme.background
    val activeSurface = MaterialTheme.colorScheme.surface
    val activePrimary = MaterialTheme.colorScheme.primary
    val activeOnBg = MaterialTheme.colorScheme.onBackground
    val isDarkBackdrop = activeBg.luminance() < 0.5f

    if (variant == LiquidGlassVariant.CRYSTAL_CLEAR) {
        val useAgsl = backdropState != null && isLiquidGlassShaderActive(motion.performanceMode)
        val explicitColor = tintOverride?.takeIf { it.alpha > 0f }
        val baseSurface = explicitColor ?: cadenceColors.card
        val interiorAlpha = when {
            explicitColor != null -> if (isDarkBackdrop) 0.78f else 0.84f
            isDarkBackdrop -> 0.13f
            else -> 0.25f
        }
        val interiorTint = baseSurface.copy(alpha = interiorAlpha)
        val rimGradient = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDarkBackdrop) 0.42f else 0.88f),
                Color.White.copy(alpha = if (isDarkBackdrop) 0.12f else 0.36f),
                Color.White.copy(alpha = if (isDarkBackdrop) 0.04f else 0.18f),
                Color.White.copy(alpha = if (isDarkBackdrop) 0.14f else 0.40f),
            ),
        )

        val graphicsContext = LocalGraphicsContext.current
        val surfaceLayer = remember(useAgsl, graphicsContext) {
            if (useAgsl) graphicsContext.createGraphicsLayer() else null
        }
        DisposableEffect(surfaceLayer, graphicsContext) {
            onDispose {
                if (surfaceLayer != null) {
                    graphicsContext.releaseGraphicsLayer(surfaceLayer)
                }
            }
        }
        val agslHolder = remember(useAgsl) {
            if (useAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                FolioLiquidGlassShaderHolder()
            } else {
                null
            }
        }
        var glassOriginInWindow by remember { mutableStateOf(Offset.Zero) }
        val clampedBoost = if (motion.animationsEnabled) {
            refractionBoost.coerceIn(0f, 1f)
        } else {
            0f
        }
        val fallbackRadiusDp = cornerRadius ?: 28.dp

        val canRunAgsl = useAgsl &&
            surfaceLayer != null &&
            agslHolder != null &&
            backdropState != null

        val refractionMod = if (canRunAgsl) {
            val sharedLayer = backdropState!!.graphicsLayer
            Modifier
                .onGloballyPositioned { coords ->
                    if (coords.isAttached) {
                        glassOriginInWindow = coords.boundsInWindow().topLeft
                    }
                }
                .drawWithContent {
                    val sl = surfaceLayer!!
                    val holder = agslHolder!!
                    val w = size.width.roundToInt()
                    val h = size.height.roundToInt()
                    val radiusPx = if (shape == CircleShape && cornerRadius == null) {
                        min(size.width, size.height) * 0.5f
                    } else {
                        cornerRadius?.toPx() ?: fallbackRadiusDp.toPx()
                    }
                    if (!sharedLayer.isReleased &&
                        !sl.isReleased &&
                        w > 2 && h > 2 &&
                        backdropState.backdropSizePx.width > 2
                    ) {
                        val dx = glassOriginInWindow.x - backdropState.backdropOriginInWindow.x
                        val dy = glassOriginInWindow.y - backdropState.backdropOriginInWindow.y
                        sl.record(IntSize(w, h)) {
                            translate(left = -dx, top = -dy) {
                                drawLayer(sharedLayer)
                            }
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            holder.applyTo(
                                layer = sl,
                                width = size.width,
                                height = size.height,
                                cornerRadiusPx = radiusPx,
                                refractionPx = 10.5.dp.toPx() + clampedBoost * 1.5.dp.toPx(),
                                aberrationPx = 1.4.dp.toPx(),
                            )
                        }
                        drawLayer(sl)
                    }
                    // Folio's exact thin clear interior tint over refracted lens + top-left specular gleam
                    drawRect(color = interiorTint)
                    drawSpecularRimHighlight(
                        isDark = isDarkBackdrop,
                        cornerRadiusPx = radiusPx,
                    )
                }
        } else {
            Modifier.background(
                color = baseSurface.copy(
                    alpha = when {
                        explicitColor != null -> 0.90f
                        isDarkBackdrop -> 0.54f
                        else -> 0.72f
                    },
                ),
                shape = shape,
            )
        }

        Box(
            modifier = modifier
                .clip(shape)
                .then(refractionMod)
                .border(width = 1.dp, brush = rimGradient, shape = shape),
        )
        return
    }

    // TRANSLUCENT_BLURRED (GlassStyle.TRANSLUCENT): untouched 2-stage pipeline + API < 33 fallback
    val glassTint = tintOverride ?: if (!isDarkBackdrop) {
        Color.White.copy(alpha = 0.42f)
    } else {
        lerp(activeSurface, activeBg, 0.22f).copy(alpha = 0.26f)
    }

    val canUseRealShader = backdropState != null && isLiquidGlassShaderActive(motion.performanceMode)

    if (canUseRealShader) {
        val currentBackdrop = backdropState!!
        var glassOriginInWindow by remember { mutableStateOf(Offset.Zero) }
        var boxSize by remember { mutableStateOf(IntSize.Zero) }
        val explicitRadiusPx = with(density) { cornerRadius?.toPx() ?: -1f }
        val blurPx = with(density) { blurRadius.toPx().coerceAtLeast(1f) }
        val clampedBoost = if (motion.animationsEnabled) {
            refractionBoost.coerceIn(0f, 1f)
        } else {
            0f
        }

        val effect = rememberClearBlurredGlassRenderEffect(
            size = boxSize,
            explicitCornerRadiusPx = explicitRadiusPx,
            blurPx = blurPx,
            refractionBoost = clampedBoost,
            isDark = isDarkBackdrop,
            glassTint = glassTint,
        )

        if (effect != null || boxSize == IntSize.Zero) {
            val lightContrastBorder = if (!isDarkBackdrop) {
                Modifier.border(
                    width = 0.75.dp,
                    color = activeOnBg.copy(alpha = 0.10f),
                    shape = shape,
                )
            } else {
                Modifier
            }
            Box(
                modifier = modifier
                    .clip(shape)
                    .then(lightContrastBorder),
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { boxSize = it }
                        .onGloballyPositioned { coords ->
                            if (coords.isAttached) {
                                glassOriginInWindow = coords.boundsInWindow().topLeft
                            }
                        }
                        .graphicsLayer {
                            if (effect != null) {
                                renderEffect = effect
                                this.shape = shape
                                clip = true
                            }
                        },
                ) {
                    val dx = glassOriginInWindow.x - currentBackdrop.backdropOriginInWindow.x
                    val dy = glassOriginInWindow.y - currentBackdrop.backdropOriginInWindow.y
                    translate(left = -dx, top = -dy) {
                        drawLayer(currentBackdrop.graphicsLayer)
                    }
                }
            }
            return
        }
    }

    // API 26–32 or LITE mode fallback for TRANSLUCENT
    val fallbackTint = tintOverride ?: if (!isDarkBackdrop) {
        lerp(Color.White, activePrimary, 0.04f).copy(
            alpha = if (motion.performanceMode == PerformanceMode.LITE) 0.56f else 0.44f,
        )
    } else {
        lerp(activeSurface, activeBg, 0.25f).copy(
            alpha = if (motion.performanceMode == PerformanceMode.LITE) 0.50f else 0.34f,
        )
    }

    val topSheenBrush = Brush.verticalGradient(
        0.0f to Color.White.copy(alpha = if (isDarkBackdrop) 0.10f else 0.24f),
        0.55f to Color.Transparent,
        1.0f to Color.Transparent,
    )

    val directionalRim = Brush.linearGradient(
        0.0f to Color.White.copy(alpha = if (isDarkBackdrop) 0.44f else 0.80f),
        0.48f to Color.White.copy(alpha = 0.06f),
        1.0f to if (isDarkBackdrop) {
            Color.White.copy(alpha = 0.20f)
        } else {
            activeOnBg.copy(alpha = 0.12f)
        },
    )

    val liveFallbackBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        motion.performanceMode != PerformanceMode.LITE &&
        hazeState != null

    val baseMod = modifier.clip(shape)
    val blurMod = if (liveFallbackBlur) {
        val clearFallbackStyle = HazeStyle(
            backgroundColor = activeBg,
            tint = HazeTint(fallbackTint),
            blurRadius = blurRadius,
            noiseFactor = 0.02f,
            fallbackTint = HazeTint(fallbackTint),
        )
        baseMod.hazeEffect(state = hazeState!!, style = clearFallbackStyle) {
            blurEnabled = true
        }
    } else {
        baseMod.background(fallbackTint)
    }

    Box(
        modifier = blurMod
            .background(brush = topSheenBrush)
            .border(
                width = 0.85.dp,
                brush = directionalRim,
                shape = shape,
            ),
    )
}

private fun ContentDrawScope.drawSpecularRimHighlight(
    isDark: Boolean,
    cornerRadiusPx: Float,
) {
    val r = cornerRadiusPx.coerceIn(1f, min(size.width, size.height) * 0.5f)
    val gleam = Brush.radialGradient(
        colors = listOf(
            Color.White.copy(alpha = if (isDark) 0.16f else 0.42f),
            Color.Transparent,
        ),
        center = Offset(size.width * 0.14f, size.height * 0.10f),
        radius = min(size.width, size.height) * 1.15f,
    )
    drawRoundRect(
        brush = gleam,
        cornerRadius = CornerRadius(r, r),
        style = Stroke(width = 1.25.dp.toPx()),
    )
}

private val liquidGlassShaderSupported: Boolean by lazy {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        false
    } else {
        runCatching {
            RuntimeShader(TRANSLUCENT_GLASS_AGSL)
            RuntimeShader(FOLIO_AGSL_LIQUID_GLASS)
            true
        }.getOrDefault(false)
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class FolioLiquidGlassShaderHolder {
    private val shader = RuntimeShader(FOLIO_AGSL_LIQUID_GLASS)
    private var cachedWidth = -1f
    private var cachedHeight = -1f
    private var cachedRadius = -1f
    private var cachedRefractionPx = -1f
    private var cachedAberrationPx = -1f
    private var cachedEffect: androidx.compose.ui.graphics.RenderEffect? = null

    fun applyTo(
        layer: GraphicsLayer,
        width: Float,
        height: Float,
        cornerRadiusPx: Float,
        refractionPx: Float,
        aberrationPx: Float,
    ) {
        if (
            width != cachedWidth ||
            height != cachedHeight ||
            cornerRadiusPx != cachedRadius ||
            refractionPx != cachedRefractionPx ||
            aberrationPx != cachedAberrationPx ||
            cachedEffect == null
        ) {
            shader.setFloatUniform("size", width, height)
            shader.setFloatUniform("cornerRadius", cornerRadiusPx)
            shader.setFloatUniform("refractionPx", refractionPx)
            shader.setFloatUniform("aberrationPx", aberrationPx)
            cachedEffect = RenderEffect.createRuntimeShaderEffect(shader, "content")
                .asComposeRenderEffect()
            cachedWidth = width
            cachedHeight = height
            cachedRadius = cornerRadiusPx
            cachedRefractionPx = refractionPx
            cachedAberrationPx = aberrationPx
        }
        layer.renderEffect = cachedEffect
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun rememberClearBlurredGlassRenderEffect(
    size: IntSize,
    explicitCornerRadiusPx: Float,
    blurPx: Float,
    refractionBoost: Float,
    isDark: Boolean,
    glassTint: Color,
): androidx.compose.ui.graphics.RenderEffect? {
    val shader = remember {
        runCatching { RuntimeShader(TRANSLUCENT_GLASS_AGSL) }.getOrNull()
    } ?: return null
    if (size.width <= 0 || size.height <= 0) return null

    val width = size.width.toFloat()
    val height = size.height.toFloat()
    val resolvedCornerRadius = if (explicitCornerRadiusPx > 0f) {
        explicitCornerRadiusPx
    } else {
        minOf(width, height) * 0.5f
    }

    return remember(
        shader,
        size,
        resolvedCornerRadius,
        blurPx,
        refractionBoost,
        isDark,
        glassTint,
    ) {
        runCatching {
            shader.setFloatUniform("size", width, height)
            shader.setFloatUniform("cornerRadius", resolvedCornerRadius)
            shader.setFloatUniform("isDark", if (isDark) 1f else 0f)
            shader.setFloatUniform("refractionBoost", refractionBoost)
            shader.setFloatUniform(
                "glassTint",
                glassTint.red,
                glassTint.green,
                glassTint.blue,
                glassTint.alpha,
            )
            val blurEffect = RenderEffect.createBlurEffect(
                blurPx,
                blurPx,
                Shader.TileMode.CLAMP,
            )
            val refractionEffect = RenderEffect.createRuntimeShaderEffect(shader, "content")
            // Stage 1: Gaussian blur (inner) -> Stage 2: AGSL refraction & vibrancy (outer)
            RenderEffect.createChainEffect(refractionEffect, blurEffect).asComposeRenderEffect()
        }.getOrNull()
    }
}

@Language("AGSL")
private const val TRANSLUCENT_GLASS_AGSL = """
uniform shader content;
uniform float2 size;
uniform float cornerRadius;
uniform float isDark;
uniform float refractionBoost;
uniform float4 glassTint;

float sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

float2 calcNormal(float2 p, float2 b, float r) {
    float2 e = float2(1.0, 0.0);
    float dx = sdRoundedBox(p + e.xy, b, r) - sdRoundedBox(p - e.xy, b, r);
    float dy = sdRoundedBox(p + e.yx, b, r) - sdRoundedBox(p - e.yx, b, r);
    float2 g = float2(dx, dy);
    float len = length(g);
    return len > 0.0001 ? g / len : float2(0.0, -1.0);
}

half4 main(float2 fragCoord) {
    float2 halfSize = max(size * 0.5, float2(1.0));
    float radius = clamp(cornerRadius, 1.0, min(halfSize.x, halfSize.y));
    float2 p = fragCoord - halfSize;

    float d = sdRoundedBox(p, halfSize, radius);
    float2 n = calcNormal(p, halfSize, radius);

    // Monotonic non-inverting lens profile along tight outer curve (no UV folding)
    float minDim = max(min(size.x, size.y), 2.0);
    float bevelWidth = clamp(minDim * 0.24, 10.0, 22.0);
    float edgeT = clamp(1.0 - (-d / bevelWidth), 0.0, 1.0);

    float boost = clamp(refractionBoost, 0.0, 1.0);
    float2 centerPull = (p / halfSize) * (-2.0 - boost * 1.1);
    float rimDisp = (edgeT <= 0.001 ? 0.0 : pow(max(edgeT, 0.0001), 2.2)) * (8.5 + boost * 1.3);

    float2 minBound = float2(1.0);
    float2 maxBound = max(size - float2(1.0), float2(1.5));
    float2 uv = clamp(fragCoord - n * rimDisp + centerPull, minBound, maxBound);

    // Ultra-subtle edge-only chromatic dispersion (0.0 in middle, max 1.35px on edge)
    float chroma = (edgeT <= 0.001 ? 0.0 : pow(max(edgeT, 0.0001), 3.0)) * 1.35;
    half rChan = content.eval(clamp(uv - n * chroma, minBound, maxBound)).r;
    half gChan = content.eval(uv).g;
    half bChan = content.eval(clamp(uv + n * chroma, minBound, maxBound)).b;
    half3 col = half3(rChan, gChan, bChan);

    // Vibrancy boost (1.18x saturation) + gentle dark luminance lift so Bento colors glow
    half luma = dot(col, half3(0.299, 0.587, 0.114));
    col = clamp(mix(col, half3(luma), half(-0.18)), half3(0.0), half3(1.0));
    if (isDark > 0.5) {
        col = clamp(col + half3(half(0.025)), half3(0.0), half3(1.0));
    }

    // Theme-adaptive glass body tint
    col = mix(col, half3(glassTint.rgb), half(glassTint.a));

    // Soft top-to-bottom internal liquid light gradient (zero dark inner bevel ring)
    float normY = clamp(fragCoord.y / max(size.y, 1.0), 0.0, 1.0);
    float topSheen = smoothstep(0.55, 0.0, normY) * ((isDark > 0.5 ? 0.10 : 0.22) + boost * 0.045);
    col = clamp(col + half3(half(topSheen)), half3(0.0), half3(1.0));

    // Razor-thin (1.2-1.8px) directional specular rim highlight
    float rimEdge = smoothstep(2.2, 0.0, -d);
    float2 lightDir = float2(-0.6, -0.8);
    float topArcRaw = max(dot(n, lightDir), 0.0);
    float botArcRaw = max(dot(n, -lightDir), 0.0);
    float topSpec = (topArcRaw <= 0.001 ? 0.0 : pow(max(topArcRaw, 0.0001), 2.5)) * 0.65;
    float botBounce = (botArcRaw <= 0.001 ? 0.0 : pow(max(botArcRaw, 0.0001), 3.0)) * 0.28;
    float rimIntensity = rimEdge * (topSpec + botBounce + 0.08) * (1.0 + boost * 0.22);

    half3 finalRgb = clamp(col + half3(half(rimIntensity)), half3(0.0), half3(1.0));
    return half4(finalRgb, half(1.0));
}
"""

@Language("AGSL")
private const val FOLIO_AGSL_LIQUID_GLASS = """
uniform shader content;
uniform float2 size;
uniform float cornerRadius;
uniform float refractionPx;
uniform float aberrationPx;

float sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

half4 main(float2 fragCoord) {
    float2 halfSize = size * 0.5;
    float maxR = min(halfSize.x, halfSize.y);
    float r = clamp(cornerRadius, 1.0, maxR);
    float2 centered = fragCoord - halfSize;
    float d = sdRoundedBox(centered, halfSize, r);

    if (d > 0.75) {
        return half4(0.0);
    }

    float rimSpan = clamp(min(size.x, size.y) * 0.36, 8.0, 28.0);
    float edgeDepth = clamp((-d) / rimSpan, 0.0, 1.0);
    float rimCurve = pow(1.0 - edgeDepth, 2.2);

    float eps = 1.0;
    float nx = sdRoundedBox(centered + float2(eps, 0.0), halfSize, r)
             - sdRoundedBox(centered - float2(eps, 0.0), halfSize, r);
    float ny = sdRoundedBox(centered + float2(0.0, eps), halfSize, r)
             - sdRoundedBox(centered - float2(0.0, eps), halfSize, r);
    float2 n = float2(nx, ny);
    float nLen = length(n);
    float2 dir = nLen > 0.0001 ? (n / nLen) : float2(0.0);

    float2 baseUv = fragCoord - dir * (rimCurve * refractionPx);
    float2 caShift = dir * (rimCurve * aberrationPx);

    float2 pR = clamp(baseUv + caShift, float2(0.5), size - float2(0.5));
    float2 pG = clamp(baseUv, float2(0.5), size - float2(0.5));
    float2 pB = clamp(baseUv - caShift, float2(0.5), size - float2(0.5));

    half4 cG = content.eval(pG);
    half rChan = content.eval(pR).r;
    half bChan = content.eval(pB).b;

    float aa = clamp(0.75 - d, 0.0, 1.0);
    return half4(rChan * aa, cG.g * aa, bChan * aa, cG.a * aa);
}
"""
