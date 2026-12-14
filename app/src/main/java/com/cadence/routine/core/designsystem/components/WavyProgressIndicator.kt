package com.cadence.routine.core.designsystem.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cadence.routine.core.designsystem.LocalCadenceColors
import com.cadence.routine.core.designsystem.LocalCadenceFontFamily
import com.cadence.routine.core.designsystem.LocalCadenceFontScale
import com.cadence.routine.core.designsystem.LocalCadenceMotion
import com.cadence.routine.core.designsystem.cadenceTabularMetricStyle
import com.cadence.routine.data.preferences.PerformanceMode
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Material 3 Expressive animated sine-wave progress bar isolated at the leaf `Canvas` draw scope.
 * Reading animated wave phase strictly inside `Canvas` guarantees 120fps animation with
 * zero per-frame recompositions in parent cards or screens.
 */
@Composable
fun WavyProgressIndicator(
    progress: Float?,
    modifier: Modifier = Modifier,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = LocalCadenceColors.current.nestedPill,
    endDotColor: Color = activeColor,
    percentageColor: Color = activeColor,
    strokeWidth: Dp = 5.dp,
    amplitude: Dp = 4.5.dp,
    wavelength: Dp = 26.dp,
    showPercentage: Boolean = true,
) {
    val motion = LocalCadenceMotion.current

    val animatedProgressState: State<Float> = animateFloatAsState(
        targetValue = (progress ?: 0f).coerceIn(0f, 1f),
        animationSpec = motion.expressiveSpring(),
        label = "wavy_progress",
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        WavyTrackCanvas(
            isDeterminate = progress != null,
            progressState = animatedProgressState,
            animationsEnabled = motion.animationsEnabled,
            performanceMode = motion.performanceMode,
            activeColor = activeColor,
            trackColor = trackColor,
            endDotColor = endDotColor,
            strokeWidth = strokeWidth,
            amplitude = amplitude,
            wavelength = wavelength,
            modifier = Modifier
                .weight(1f)
                .height((amplitude * 2) + strokeWidth + 8.dp),
        )

        if (progress != null && showPercentage) {
            WavyPercentageReadout(
                progressState = animatedProgressState,
                percentageColor = percentageColor,
            )
        }
    }
}

/**
 * Direct-state variant for frame-driven gestures (such as press-and-hold pills or cards)
 * so leaf Canvas reads bypass spring lag and avoid recomposing parent containers.
 */
@Composable
fun WavyProgressIndicator(
    progressState: State<Float>,
    modifier: Modifier = Modifier,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = LocalCadenceColors.current.nestedPill,
    endDotColor: Color = activeColor,
    percentageColor: Color = activeColor,
    strokeWidth: Dp = 5.dp,
    amplitude: Dp = 4.5.dp,
    wavelength: Dp = 26.dp,
    showPercentage: Boolean = false,
) {
    val motion = LocalCadenceMotion.current

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        WavyTrackCanvas(
            isDeterminate = true,
            progressState = progressState,
            animationsEnabled = motion.animationsEnabled,
            performanceMode = motion.performanceMode,
            activeColor = activeColor,
            trackColor = trackColor,
            endDotColor = endDotColor,
            strokeWidth = strokeWidth,
            amplitude = amplitude,
            wavelength = wavelength,
            modifier = Modifier
                .weight(1f)
                .height((amplitude * 2) + strokeWidth + 6.dp),
        )

        if (showPercentage) {
            WavyPercentageReadout(
                progressState = progressState,
                percentageColor = percentageColor,
            )
        }
    }
}

@Composable
private fun WavyTrackCanvas(
    isDeterminate: Boolean,
    progressState: State<Float>,
    animationsEnabled: Boolean,
    performanceMode: PerformanceMode,
    activeColor: Color,
    trackColor: Color,
    endDotColor: Color,
    strokeWidth: Dp,
    amplitude: Dp,
    wavelength: Dp,
    modifier: Modifier = Modifier,
) {
    val phaseState: State<Float> = if (animationsEnabled) {
        val durationMs = if (performanceMode == PerformanceMode.LITE) 2600 else 1750
        val infiniteTransition = rememberInfiniteTransition(label = "wavy_phase")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = durationMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "wavy_phase_angle",
        )
    } else {
        rememberUpdatedState(0f)
    }

    val indeterminatePosState: State<Float> = if (!isDeterminate && animationsEnabled) {
        val infiniteTransition = rememberInfiniteTransition(label = "wavy_indeterminate")
        infiniteTransition.animateFloat(
            initialValue = -0.25f,
            targetValue = 1.05f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1650, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "wavy_indeterminate_pos",
        )
    } else {
        rememberUpdatedState(0.25f)
    }

    val reusablePath = remember { Path() }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 4f) return@Canvas

        val phase = phaseState.value
        val animatedProgress = progressState.value
        val indeterminatePosition = indeterminatePosState.value

        val centerY = h / 2f
        val strokePx = strokeWidth.toPx()
        val ampPx = amplitude.toPx().coerceAtMost((h - strokePx) / 2f)
        val wavelengthPx = wavelength.toPx().coerceAtLeast(12f)
        val horizontalPad = strokePx / 2f + 2f
        val usableWidth = (w - horizontalPad * 2f).coerceAtLeast(1f)
        val stepPx = if (performanceMode == PerformanceMode.LITE) 4f else 2f

        if (!isDeterminate) {
            drawLine(
                color = trackColor,
                start = Offset(horizontalPad, centerY),
                end = Offset(w - horizontalPad, centerY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )

            val segWidth = usableWidth * 0.42f
            val startX = (horizontalPad + indeterminatePosition * usableWidth)
                .coerceIn(horizontalPad, w - horizontalPad)
            val endX = (startX + segWidth).coerceAtMost(w - horizontalPad)

            if (endX - startX > 4f) {
                populateSineWavePath(
                    path = reusablePath,
                    startX = startX,
                    endX = endX,
                    centerY = centerY,
                    amplitudePx = ampPx,
                    wavelengthPx = wavelengthPx,
                    phase = phase,
                    stepPx = stepPx,
                    taperEdges = true,
                )
                drawPath(
                    path = reusablePath,
                    color = activeColor,
                    style = Stroke(
                        width = strokePx,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
                drawCircle(
                    color = endDotColor,
                    radius = strokePx * 0.72f,
                    center = Offset(endX, centerY),
                )
            }
        } else {
            val fillEndX = horizontalPad + usableWidth * animatedProgress
            val trackGap = strokePx * 1.4f
            val trackStartX = (fillEndX + trackGap).coerceAtMost(w - horizontalPad)

            if (trackStartX < w - horizontalPad - 2f) {
                drawLine(
                    color = trackColor,
                    start = Offset(trackStartX, centerY),
                    end = Offset(w - horizontalPad, centerY),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round,
                )
                drawCircle(
                    color = activeColor.copy(alpha = 0.42f),
                    radius = strokePx * 0.45f,
                    center = Offset(w - horizontalPad, centerY),
                )
            }

            if (animatedProgress > 0.006f && fillEndX - horizontalPad > 3f) {
                populateSineWavePath(
                    path = reusablePath,
                    startX = horizontalPad,
                    endX = fillEndX,
                    centerY = centerY,
                    amplitudePx = ampPx,
                    wavelengthPx = wavelengthPx,
                    phase = phase,
                    stepPx = stepPx,
                    taperEdges = false,
                )
                drawPath(
                    path = reusablePath,
                    color = activeColor,
                    style = Stroke(
                        width = strokePx,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )

                val endAngle = ((fillEndX - horizontalPad) / wavelengthPx) * (2.0 * PI).toFloat() - phase
                val endY = centerY + ampPx * sin(endAngle)
                drawCircle(
                    color = endDotColor,
                    radius = strokePx * 0.85f,
                    center = Offset(fillEndX, endY),
                )
            } else {
                drawCircle(
                    color = endDotColor.copy(alpha = 0.65f),
                    radius = strokePx * 0.7f,
                    center = Offset(horizontalPad, centerY),
                )
            }
        }
    }
}

@Composable
private fun WavyPercentageReadout(
    progressState: State<Float>,
    percentageColor: Color,
) {
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    val percent = (progressState.value * 100f).roundToInt().coerceIn(0, 100)
    Text(
        text = "$percent%",
        style = cadenceTabularMetricStyle(
            fontFamily = fontFamily,
            sizeSp = 13.5f,
            fontScale = fontScale,
            weight = FontWeight.SemiBold,
        ),
        color = percentageColor,
        textAlign = TextAlign.End,
        modifier = Modifier.widthIn(min = 40.dp),
    )
}

private fun populateSineWavePath(
    path: Path,
    startX: Float,
    endX: Float,
    centerY: Float,
    amplitudePx: Float,
    wavelengthPx: Float,
    phase: Float,
    stepPx: Float,
    taperEdges: Boolean,
) {
    path.reset()
    val span = (endX - startX).coerceAtLeast(1f)
    val twoPi = (2.0 * PI).toFloat()

    var x = startX
    var first = true
    while (x <= endX) {
        val localFrac = ((x - startX) / span).coerceIn(0f, 1f)
        val env = if (taperEdges) sin(PI.toFloat() * localFrac) else 1f
        val angle = ((x - startX) / wavelengthPx) * twoPi - phase
        val y = centerY + amplitudePx * env * sin(angle)
        if (first) {
            path.moveTo(x, y)
            first = false
        } else {
            path.lineTo(x, y)
        }
        x += stepPx
    }
    val endAngle = ((endX - startX) / wavelengthPx) * twoPi - phase
    val finalEnv = if (taperEdges) 0f else 1f
    path.lineTo(endX, centerY + amplitudePx * finalEnv * sin(endAngle))
}
