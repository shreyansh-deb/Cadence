package com.cadence.routine.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

val CadenceShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/**
 * Smooth 8-lobe scalloped rosette used sparingly for active palette swatches
 * and expressive snackbar icon badges.
 */
class ScallopedCookieShape(
    private val lobes: Int = 8,
    private val depthFraction: Float = 0.095f,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val path = buildHarmonicOrganicPath(
            size = size,
            lobes = lobes,
            depthFraction = depthFraction,
            phaseOffsetRad = 0.0,
        )
        return Outline.Generic(path)
    }
}

/**
 * Smooth 4-leaf organic clover shape for expressive Bento icon containers.
 */
class FourLeafCloverShape(
    private val depthFraction: Float = 0.145f,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val path = buildHarmonicOrganicPath(
            size = size,
            lobes = 4,
            depthFraction = depthFraction,
            phaseOffsetRad = PI / 4.0,
        )
        return Outline.Generic(path)
    }
}

/**
 * Soft rounded pentagon with gently convex sides for Bento visual accents.
 */
class RoundedPentagonShape(
    private val cornerRadiusRatio: Float = 0.24f,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val radius = min(size.width, size.height) / 2f
        val sides = 5
        val vertices = Array(sides) { i ->
            val angle = -PI / 2.0 + (2.0 * PI * i / sides)
            Pair(
                cx + (radius * cos(angle)).toFloat(),
                cy + (radius * sin(angle)).toFloat(),
            )
        }
        val t = cornerRadiusRatio.coerceIn(0.05f, 0.42f)
        val path = Path()
        for (i in 0 until sides) {
            val prev = vertices[(i - 1 + sides) % sides]
            val curr = vertices[i]
            val next = vertices[(i + 1) % sides]

            val startX = curr.first + (prev.first - curr.first) * t
            val startY = curr.second + (prev.second - curr.second) * t
            val endX = curr.first + (next.first - curr.first) * t
            val endY = curr.second + (next.second - curr.second) * t

            if (i == 0) {
                path.moveTo(startX, startY)
            } else {
                path.lineTo(startX, startY)
            }
            path.quadraticTo(curr.first, curr.second, endX, endY)
        }
        path.close()
        return Outline.Generic(path)
    }
}

private fun buildHarmonicOrganicPath(
    size: Size,
    lobes: Int,
    depthFraction: Float,
    phaseOffsetRad: Double,
): Path {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val maxR = min(size.width, size.height) / 2f
    val safeDepth = depthFraction.coerceIn(0.02f, 0.28f).toDouble()
    val steps = (lobes * 18).coerceAtLeast(72)

    fun radiusAt(theta: Double): Float {
        val harmonic = 1.0 - safeDepth + safeDepth * cos(lobes * (theta - phaseOffsetRad))
        return (maxR * harmonic).toFloat()
    }

    val points = Array(steps) { idx ->
        val theta = (2.0 * PI * idx) / steps
        val r = radiusAt(theta)
        Pair(
            cx + (r * cos(theta)).toFloat(),
            cy + (r * sin(theta)).toFloat(),
        )
    }

    val path = Path()
    // Midpoint quadratic spline ensures C1-continuous smooth curves all around
    val firstMidX = (points[steps - 1].first + points[0].first) / 2f
    val firstMidY = (points[steps - 1].second + points[0].second) / 2f
    path.moveTo(firstMidX, firstMidY)

    for (i in 0 until steps) {
        val curr = points[i]
        val next = points[(i + 1) % steps]
        val midX = (curr.first + next.first) / 2f
        val midY = (curr.second + next.second) / 2f
        path.quadraticTo(curr.first, curr.second, midX, midY)
    }
    path.close()
    return path
}
