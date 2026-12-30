package com.cadence.routine.core.designsystem.shape

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan

/**
 * Hardware-accelerated G2 continuous curvature (squircle) [Shape] matching Inhabit.
 */
@Immutable
data class G2RoundedCornerShape(
    val topStart: Dp,
    val topEnd: Dp,
    val bottomEnd: Dp,
    val bottomStart: Dp,
    val smoothing: Float = DEFAULT_SMOOTHING,
) : Shape {

    constructor(radius: Dp, smoothing: Float = DEFAULT_SMOOTHING) : this(
        topStart = radius,
        topEnd = radius,
        bottomEnd = radius,
        bottomStart = radius,
        smoothing = smoothing,
    )

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) {
            return Outline.Rectangle(Rect.Zero)
        }
        val isRtl = layoutDirection == LayoutDirection.Rtl
        val rawTL = with(density) { (if (isRtl) topEnd else topStart).toPx() }
        val rawTR = with(density) { (if (isRtl) topStart else topEnd).toPx() }
        val rawBR = with(density) { (if (isRtl) bottomStart else bottomEnd).toPx() }
        val rawBL = with(density) { (if (isRtl) bottomEnd else bottomStart).toPx() }

        val layout = computeLayout(w, h, rawTL, rawTR, rawBR, rawBL, smoothing)
        if (layout.isRectangle) {
            return Outline.Rectangle(Rect(0f, 0f, w, h))
        }
        return Outline.Generic(buildG2PathFromLayout(layout))
    }

    companion object {
        const val DEFAULT_SMOOTHING = 0.6f
        private const val EPS = 0.001f

        internal data class CornerParams(
            val r: Float,
            val p: Float,
            val s: Float,
            val betaRad: Double,
            val arcSweepDeg: Float,
            val arcInsetAlongEdge: Float,
            val p1DistFromI: Float,
        )

        internal data class SquircleLayout(
            val width: Float,
            val height: Float,
            val topLeft: CornerParams,
            val topRight: CornerParams,
            val bottomRight: CornerParams,
            val bottomLeft: CornerParams,
        ) {
            val isRectangle: Boolean
                get() = topLeft.r <= EPS && topRight.r <= EPS && bottomRight.r <= EPS && bottomLeft.r <= EPS
        }

        internal fun computeLayout(
            width: Float,
            height: Float,
            rawTL: Float,
            rawTR: Float,
            rawBR: Float,
            rawBL: Float,
            requestedSmoothing: Float = DEFAULT_SMOOTHING,
        ): SquircleLayout {
            val zero = CornerParams(0f, 0f, 0f, 0.0, 0f, 0f, 0f)
            if (!width.isFinite() || !height.isFinite() || width <= 0f || height <= 0f) {
                return SquircleLayout(0f, 0f, zero, zero, zero, zero)
            }
            val safeSmoothing = if (requestedSmoothing.isFinite()) requestedSmoothing.coerceIn(0f, 1f) else DEFAULT_SMOOTHING
            val minEdge = min(width, height)
            val halfMin = minEdge * 0.5f

            var tl = min(if (rawTL.isFinite()) rawTL.coerceAtLeast(0f) else 0f, halfMin)
            var tr = min(if (rawTR.isFinite()) rawTR.coerceAtLeast(0f) else 0f, halfMin)
            var br = min(if (rawBR.isFinite()) rawBR.coerceAtLeast(0f) else 0f, halfMin)
            var bl = min(if (rawBL.isFinite()) rawBL.coerceAtLeast(0f) else 0f, halfMin)

            val scale = minOf(
                if (tl + tr > width) width / (tl + tr) else 1f,
                if (bl + br > width) width / (bl + br) else 1f,
                if (tl + bl > height) height / (tl + bl) else 1f,
                if (tr + br > height) height / (tr + br) else 1f,
            )
            if (scale < 1f) {
                tl *= scale
                tr *= scale
                br *= scale
                bl *= scale
            }

            return SquircleLayout(
                width = width,
                height = height,
                topLeft = computeCornerParams(tl, halfMin, safeSmoothing),
                topRight = computeCornerParams(tr, halfMin, safeSmoothing),
                bottomRight = computeCornerParams(br, halfMin, safeSmoothing),
                bottomLeft = computeCornerParams(bl, halfMin, safeSmoothing),
            )
        }

        private fun computeCornerParams(
            radius: Float,
            edgeBudget: Float,
            requestedSmoothing: Float,
        ): CornerParams {
            if (radius <= EPS || edgeBudget <= EPS) {
                return CornerParams(0f, 0f, 0f, 0.0, 0f, 0f, 0f)
            }
            val r = min(radius, edgeBudget)
            val maxRatio = edgeBudget / r
            val s = when {
                requestedSmoothing <= EPS || maxRatio <= 1f + EPS -> 0f
                maxRatio >= 1f + requestedSmoothing -> requestedSmoothing
                else -> (maxRatio - 1f).coerceIn(0f, requestedSmoothing)
            }
            if (s <= EPS) {
                return CornerParams(r, r, 0f, 0.0, 90f, r, 0f)
            }
            val p = min(r * (1f + s), edgeBudget)
            val betaRad = Math.toRadians(45.0 * s)
            val halfBeta = betaRad * 0.5
            val arcSweepDeg = (90.0 * (1.0 - s)).toFloat()
            val arcInsetFromCorner = (r * (1.0 - tan(halfBeta))).toFloat()
            val maxK = (p - arcInsetFromCorner).coerceAtLeast(0f)
            val cosHalf = cos(halfBeta)
            val exactK = (0.75 * r * sin(halfBeta) / (cosHalf * cosHalf * cosHalf)).toFloat()
            return CornerParams(r, p, s, betaRad, arcSweepDeg, arcInsetFromCorner, exactK.coerceIn(0f, maxK))
        }

        private fun buildG2PathFromLayout(layout: SquircleLayout): Path {
            val width = layout.width
            val height = layout.height
            val cTL = layout.topLeft
            val cTR = layout.topRight
            val cBR = layout.bottomRight
            val cBL = layout.bottomLeft
            val path = Path()

            path.moveTo(cTL.p, 0f)
            path.lineTo((width - cTR.p).coerceAtLeast(cTL.p), 0f)
            if (cTR.r > EPS) {
                val sinB = sin(cTR.betaRad).toFloat()
                val cosB = cos(cTR.betaRad).toFloat()
                if (cTR.s > EPS) {
                    val ix = width - cTR.arcInsetAlongEdge
                    path.cubicTo(ix - cTR.p1DistFromI, 0f, ix, 0f, width - cTR.r + cTR.r * sinB, cTR.r - cTR.r * cosB)
                }
                if (cTR.arcSweepDeg > EPS) {
                    path.arcTo(
                        Rect(width - 2f * cTR.r, 0f, width, 2f * cTR.r),
                        (-90.0 + Math.toDegrees(cTR.betaRad)).toFloat(),
                        cTR.arcSweepDeg,
                        false,
                    )
                }
                if (cTR.s > EPS) {
                    val iy = cTR.arcInsetAlongEdge
                    path.cubicTo(width, iy, width, iy + cTR.p1DistFromI, width, cTR.p)
                }
            }

            path.lineTo(width, (height - cBR.p).coerceAtLeast(cTR.p))
            if (cBR.r > EPS) {
                val sinB = sin(cBR.betaRad).toFloat()
                val cosB = cos(cBR.betaRad).toFloat()
                if (cBR.s > EPS) {
                    val iy = height - cBR.arcInsetAlongEdge
                    path.cubicTo(width, iy - cBR.p1DistFromI, width, iy, width - cBR.r + cBR.r * cosB, height - cBR.r + cBR.r * sinB)
                }
                if (cBR.arcSweepDeg > EPS) {
                    path.arcTo(
                        Rect(width - 2f * cBR.r, height - 2f * cBR.r, width, height),
                        Math.toDegrees(cBR.betaRad).toFloat(),
                        cBR.arcSweepDeg,
                        false,
                    )
                }
                if (cBR.s > EPS) {
                    val ix = width - cBR.arcInsetAlongEdge
                    path.cubicTo(ix, height, ix - cBR.p1DistFromI, height, width - cBR.p, height)
                }
            }

            path.lineTo(cBL.p.coerceAtMost(width - cBR.p), height)
            if (cBL.r > EPS) {
                val sinB = sin(cBL.betaRad).toFloat()
                val cosB = cos(cBL.betaRad).toFloat()
                if (cBL.s > EPS) {
                    val ix = cBL.arcInsetAlongEdge
                    path.cubicTo(ix + cBL.p1DistFromI, height, ix, height, cBL.r - cBL.r * sinB, height - cBL.r + cBL.r * cosB)
                }
                if (cBL.arcSweepDeg > EPS) {
                    path.arcTo(
                        Rect(0f, height - 2f * cBL.r, 2f * cBL.r, height),
                        (90.0 + Math.toDegrees(cBL.betaRad)).toFloat(),
                        cBL.arcSweepDeg,
                        false,
                    )
                }
                if (cBL.s > EPS) {
                    val iy = height - cBL.arcInsetAlongEdge
                    path.cubicTo(0f, iy, 0f, iy - cBL.p1DistFromI, 0f, height - cBL.p)
                }
            }

            path.lineTo(0f, cTL.p.coerceAtMost(height - cBL.p))
            if (cTL.r > EPS) {
                val sinB = sin(cTL.betaRad).toFloat()
                val cosB = cos(cTL.betaRad).toFloat()
                if (cTL.s > EPS) {
                    val iy = cTL.arcInsetAlongEdge
                    path.cubicTo(0f, iy + cTL.p1DistFromI, 0f, iy, cTL.r - cTL.r * cosB, cTL.r - cTL.r * sinB)
                }
                if (cTL.arcSweepDeg > EPS) {
                    path.arcTo(
                        Rect(0f, 0f, 2f * cTL.r, 2f * cTL.r),
                        (180.0 + Math.toDegrees(cTL.betaRad)).toFloat(),
                        cTL.arcSweepDeg,
                        false,
                    )
                }
                if (cTL.s > EPS) {
                    val ix = cTL.arcInsetAlongEdge
                    path.cubicTo(ix, 0f, ix + cTL.p1DistFromI, 0f, cTL.p, 0f)
                }
            }

            path.close()
            return path
        }
    }
}

@Suppress("FunctionName")
fun G2TopRoundedShape(
    radius: Dp,
    smoothing: Float = G2RoundedCornerShape.DEFAULT_SMOOTHING,
): G2RoundedCornerShape = G2RoundedCornerShape(
    topStart = radius,
    topEnd = radius,
    bottomEnd = 0.dp,
    bottomStart = 0.dp,
    smoothing = smoothing,
)
