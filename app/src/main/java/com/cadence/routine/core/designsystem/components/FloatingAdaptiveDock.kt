package com.cadence.routine.core.designsystem.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp as lerpDp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp as lerpFloat
import com.cadence.routine.core.audio.CadenceSoundEngine
import com.cadence.routine.core.designsystem.LocalCadenceColors
import com.cadence.routine.core.designsystem.LocalCadenceMotion
import com.cadence.routine.data.preferences.DockStyle
import com.cadence.routine.data.preferences.GlassStyle
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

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
 * Pure physics helpers governing continuous thumb dragging, rubber-band edge resistance,
 * velocity-driven squash-and-stretch, velocity-projected snapping, and slot proximity.
 */
object DockPhysics {
    const val EDGE_RUBBER_FACTOR = 0.20f
    const val VELOCITY_PROJECTION_SECONDS = 0.075f
    const val MAX_STRETCH = 0.09f
    const val STRETCH_VELOCITY_DIVISOR = 4500f

    fun applyRubberBand(
        rawOffsetPx: Float,
        minOffsetPx: Float = 0f,
        maxOffsetPx: Float,
    ): Float {
        return when {
            rawOffsetPx < minOffsetPx -> minOffsetPx + (rawOffsetPx - minOffsetPx) * EDGE_RUBBER_FACTOR
            rawOffsetPx > maxOffsetPx -> maxOffsetPx + (rawOffsetPx - maxOffsetPx) * EDGE_RUBBER_FACTOR
            else -> rawOffsetPx
        }
    }

    fun invertRubberBand(
        displayOffsetPx: Float,
        minOffsetPx: Float = 0f,
        maxOffsetPx: Float,
    ): Float {
        return when {
            displayOffsetPx < minOffsetPx -> {
                minOffsetPx + (displayOffsetPx - minOffsetPx) / EDGE_RUBBER_FACTOR
            }
            displayOffsetPx > maxOffsetPx -> {
                maxOffsetPx + (displayOffsetPx - maxOffsetPx) / EDGE_RUBBER_FACTOR
            }
            else -> displayOffsetPx
        }
    }

    fun calculateStretch(
        velocityX: Float,
        animationsEnabled: Boolean,
    ): Float {
        if (!animationsEnabled) return 0f
        return (abs(velocityX) / STRETCH_VELOCITY_DIVISOR).coerceIn(0f, MAX_STRETCH)
    }

    fun hoveredIndexForOffset(
        currentOffsetPx: Float,
        slotWidthPx: Float,
        tabCount: Int,
    ): Int {
        if (slotWidthPx <= 0f || tabCount <= 1) return 0
        return (currentOffsetPx / slotWidthPx).roundToInt().coerceIn(0, tabCount - 1)
    }

    fun projectSnapIndex(
        currentOffsetPx: Float,
        velocityX: Float,
        slotWidthPx: Float,
        tabCount: Int,
    ): Int {
        if (slotWidthPx <= 0f || tabCount <= 1) return 0
        val projectedX = currentOffsetPx + velocityX * VELOCITY_PROJECTION_SECONDS
        return (projectedX / slotWidthPx).roundToInt().coerceIn(0, tabCount - 1)
    }

    fun tabProximity(
        indicatorCenterX: Float,
        tabIndex: Int,
        slotWidthPx: Float,
    ): Float {
        if (slotWidthPx <= 0f) return if (tabIndex == 0) 1f else 0f
        val slotCenterX = (tabIndex + 0.5f) * slotWidthPx
        return (1f - abs(indicatorCenterX - slotCenterX) / slotWidthPx).coerceIn(0f, 1f)
    }
}

/**
 * Flagship thumb-draggable floating bottom navigation pill featuring continuous spring physics,
 * velocity-driven liquid squash-and-stretch, magnetic tab detents, proximity icon micro-interactions,
 * and full compatibility across SOLID, TRANSLUCENT, and LIQUID_GLASS surfaces.
 */
@Composable
fun FloatingAdaptiveDock(
    selectedTab: CadenceTab,
    dockStyle: DockStyle,
    dockScale: Float,
    glassStyle: GlassStyle,
    onTabSelected: (CadenceTab) -> Unit,
    modifier: Modifier = Modifier,
    soundEngine: CadenceSoundEngine? = null,
) {
    val colors = LocalCadenceColors.current
    val motion = LocalCadenceMotion.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val tabs = CadenceTab.entries
    val clampedScale = dockScale.coerceIn(0.85f, 1.15f)
    val activeBg = MaterialTheme.colorScheme.background
    val isDarkBackdrop = activeBg.luminance() < 0.5f
    val isOpticalGlass = glassStyle == GlassStyle.TRANSLUCENT || glassStyle == GlassStyle.LIQUID_GLASS
    val isCrystalGlass = glassStyle == GlassStyle.LIQUID_GLASS

    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    var isTouching by remember { mutableStateOf(false) }
    var liveStretch by remember { mutableFloatStateOf(0f) }
    val indicatorOffsetPx = remember { Animatable(0f) }

    val releaseSpring = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow,
        )
    }

    val currentSelectedTab by rememberUpdatedState(selectedTab)
    val currentOnTabSelected by rememberUpdatedState(onTabSelected)
    val currentSoundEngine by rememberUpdatedState(soundEngine)
    val currentAnimationsEnabled by rememberUpdatedState(motion.animationsEnabled)

    // Keep indicator synced if selectedTab changes externally (notifications, intent routing)
    LaunchedEffect(selectedTab, trackWidthPx, tabs.size) {
        if (trackWidthPx > 0f && !isTouching) {
            val slotW = trackWidthPx / tabs.size
            val targetPx = selectedTab.ordinal * slotW
            val needsSync = abs(indicatorOffsetPx.targetValue - targetPx) > 0.5f ||
                (!indicatorOffsetPx.isRunning && abs(indicatorOffsetPx.value - targetPx) > 0.5f)
            if (needsSync) {
                if (motion.animationsEnabled) {
                    indicatorOffsetPx.animateTo(targetPx, releaseSpring)
                } else {
                    indicatorOffsetPx.snapTo(targetPx)
                }
            }
        }
    }

    val liftScale by animateFloatAsState(
        targetValue = if (isTouching && motion.animationsEnabled) 1.08f else 1f,
        animationSpec = motion.snappyDockSpring(),
        label = "dock_lift_scale",
    )
    val animStretch by animateFloatAsState(
        targetValue = if (isTouching && motion.animationsEnabled) liveStretch else 0f,
        animationSpec = motion.snappyDockSpring(),
        label = "dock_stretch",
    )
    val refractionBoost by animateFloatAsState(
        targetValue = if (isTouching && isOpticalGlass && motion.animationsEnabled) 1f else 0f,
        animationSpec = motion.snappyDockSpring(),
        label = "dock_refraction_boost",
    )
    val shapeMorph by animateFloatAsState(
        targetValue = if (dockStyle == DockStyle.SHAPE_SHIFT && !isTouching) 1f else 0f,
        animationSpec = releaseSpring,
        label = "dock_shape_morph",
    )

    val shadowDp by animateDpAsState(
        targetValue = when {
            isTouching && motion.animationsEnabled -> when (glassStyle) {
                GlassStyle.SOLID -> 18.dp
                GlassStyle.TRANSLUCENT -> if (isDarkBackdrop) 14.dp else 11.dp
                GlassStyle.LIQUID_GLASS -> if (isDarkBackdrop) 12.dp else 9.dp
            }
            else -> when (glassStyle) {
                GlassStyle.SOLID -> 14.dp
                GlassStyle.TRANSLUCENT -> if (isDarkBackdrop) 10.dp else 8.dp
                GlassStyle.LIQUID_GLASS -> if (isDarkBackdrop) 9.dp else 7.dp
            }
        },
        animationSpec = motion.snappyDockSpring(),
        label = "dock_shadow",
    )

    val dockHeight = if (dockStyle == DockStyle.ICONS_ONLY) {
        (58f * clampedScale).dp
    } else {
        (64f * clampedScale).dp
    }
    val dockSizeModifier = if (dockStyle == DockStyle.ICONS_ONLY) {
        Modifier.width((248f * clampedScale).dp.coerceIn(204.dp, 320.dp))
    } else {
        Modifier
            .fillMaxWidth()
            .widthIn(max = (376f * clampedScale).dp)
    }

    val trackHorizontalPad = (6f * clampedScale).dp
    val trackVerticalPad = (6f * clampedScale).dp
    val primaryAccent = MaterialTheme.colorScheme.primary

    // Single-pass inner lens highlight on TRANSLUCENT & LIQUID_GLASS (zero second backdrop capture)
    val restingLensColor = when (glassStyle) {
        GlassStyle.LIQUID_GLASS -> if (isDarkBackdrop) {
            lerp(Color.White, primaryAccent, 0.30f).copy(alpha = 0.14f)
        } else {
            lerp(Color.White, primaryAccent, 0.12f).copy(alpha = 0.36f)
        }
        else -> if (isDarkBackdrop) {
            lerp(Color.White, primaryAccent, 0.22f).copy(alpha = 0.18f)
        } else {
            Color.White.copy(alpha = 0.78f)
        }
    }
    val liftedLensColor = when (glassStyle) {
        GlassStyle.LIQUID_GLASS -> if (isDarkBackdrop) {
            lerp(Color.White, primaryAccent, 0.28f).copy(alpha = 0.21f)
        } else {
            lerp(Color.White, primaryAccent, 0.10f).copy(alpha = 0.46f)
        }
        else -> if (isDarkBackdrop) {
            lerp(Color.White, primaryAccent, 0.20f).copy(alpha = 0.25f)
        } else {
            Color.White.copy(alpha = 0.88f)
        }
    }
    val targetCapsuleColor = when {
        isOpticalGlass && isTouching && motion.animationsEnabled -> liftedLensColor
        isOpticalGlass -> restingLensColor
        isDarkBackdrop -> primaryAccent
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val animCapsuleColor by animateColorAsState(
        targetValue = targetCapsuleColor,
        animationSpec = motion.snappyDockSpring(),
        label = "capsule_bg",
    )
    val targetSpecTopAlpha = when {
        !isOpticalGlass -> 0f
        isCrystalGlass && isTouching && motion.animationsEnabled -> if (isDarkBackdrop) 0.78f else 0.96f
        isCrystalGlass -> if (isDarkBackdrop) 0.46f else 0.88f
        isTouching && motion.animationsEnabled -> if (isDarkBackdrop) 0.76f else 1.0f
        else -> if (isDarkBackdrop) 0.42f else 0.92f
    }
    val animSpecTopAlpha by animateFloatAsState(
        targetValue = targetSpecTopAlpha,
        animationSpec = motion.snappyDockSpring(),
        label = "capsule_spec_alpha",
    )
    val activeSpecTop = Color.White.copy(alpha = animSpecTopAlpha)
    val capsuleBorderBrush = Brush.verticalGradient(
        0.0f to activeSpecTop,
        0.70f to Color.Transparent,
        1.0f to Color.Transparent,
    )

    val activeIconTint = when {
        isOpticalGlass && isDarkBackdrop -> Color.White
        isOpticalGlass -> MaterialTheme.colorScheme.onPrimaryContainer
        isDarkBackdrop -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    val inactiveIconTint = if (isOpticalGlass) {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.84f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val activeLabelTint = when {
        dockStyle == DockStyle.LABELED -> primaryAccent
        isOpticalGlass && isDarkBackdrop -> Color.White
        isOpticalGlass -> MaterialTheme.colorScheme.onPrimaryContainer
        isDarkBackdrop -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    val inactiveLabelTint = if (isOpticalGlass) {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    val capsuleShape: Shape = when (dockStyle) {
        DockStyle.SHAPE_SHIFT -> {
            val pillRadius = (dockHeight - (trackVerticalPad * 2)) / 2f
            val cushionRadius = (15f * clampedScale).dp
            RoundedCornerShape(lerpDp(pillRadius, cushionRadius, shapeMorph))
        }
        else -> CircleShape
    }

    fun commitSelection(targetIndex: Int) {
        val clampedIndex = targetIndex.coerceIn(0, tabs.lastIndex)
        val targetTab = tabs[clampedIndex]
        currentSoundEngine?.playTabSelect(clampedIndex)
        if (trackWidthPx > 0f) {
            val slotW = trackWidthPx / tabs.size
            val destinationPx = clampedIndex * slotW
            scope.launch {
                if (currentAnimationsEnabled) {
                    indicatorOffsetPx.animateTo(destinationPx, releaseSpring)
                } else {
                    indicatorOffsetPx.snapTo(destinationPx)
                }
            }
        }
        if (targetTab != currentSelectedTab) {
            currentOnTabSelected(targetTab)
        }
    }

    // >= 16.dp horizontal margins + navigationBarsPadding avoid Android back-gesture edge conflict
    Box(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        CadenceGlassSurface(
            shape = CircleShape,
            solidColor = colors.card,
            glassStyle = glassStyle,
            liquidBlurRadius = 9.dp,
            refractionBoost = refractionBoost,
            modifier = dockSizeModifier
                .height(dockHeight)
                .shadow(elevation = shadowDp, shape = CircleShape, clip = false),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = trackHorizontalPad, vertical = trackVerticalPad)
                    .onSizeChanged { trackSize ->
                        val newWidth = trackSize.width.toFloat()
                        if (newWidth > 0f && abs(newWidth - trackWidthPx) > 0.5f) {
                            val oldSlotW = if (trackWidthPx > 0f) trackWidthPx / tabs.size else 0f
                            trackWidthPx = newWidth
                            val newSlotW = newWidth / tabs.size
                            scope.launch {
                                if (oldSlotW > 0f && isTouching) {
                                    val normalized = indicatorOffsetPx.value / oldSlotW
                                    indicatorOffsetPx.snapTo(normalized * newSlotW)
                                } else {
                                    indicatorOffsetPx.snapTo(currentSelectedTab.ordinal * newSlotW)
                                }
                            }
                        }
                    }
                    .pointerInput(tabs.size) {
                        val touchSlop = viewConfiguration.touchSlop
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val w = trackWidthPx
                            if (w <= 0f) return@awaitEachGesture
                            val slotW = w / tabs.size
                            val maxOff = slotW * (tabs.size - 1)

                            val tracker = VelocityTracker()
                            tracker.addPosition(down.uptimeMillis, down.position)

                            var isDragging = false
                            var totalDeltaX = 0f
                            var smoothedVx = 0f
                            var rawDragOffset = DockPhysics.invertRubberBand(
                                displayOffsetPx = indicatorOffsetPx.value,
                                minOffsetPx = 0f,
                                maxOffsetPx = maxOff,
                            )
                            var lastHovered = DockPhysics.hoveredIndexForOffset(
                                currentOffsetPx = indicatorOffsetPx.value,
                                slotWidthPx = slotW,
                                tabCount = tabs.size,
                            )

                            isTouching = true
                            liveStretch = 0f

                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        if (isDragging) {
                                            val releaseVx = tracker.calculateVelocity().x.coerceIn(-6000f, 6000f)
                                            val targetIdx = DockPhysics.projectSnapIndex(
                                                currentOffsetPx = indicatorOffsetPx.value,
                                                velocityX = releaseVx,
                                                slotWidthPx = slotW,
                                                tabCount = tabs.size,
                                            )
                                            commitSelection(targetIdx)
                                        } else {
                                            val tapIdx = (change.position.x / slotW)
                                                .toInt()
                                                .coerceIn(0, tabs.lastIndex)
                                            commitSelection(tapIdx)
                                        }
                                        break
                                    }

                                    tracker.addPosition(change.uptimeMillis, change.position)
                                    val dx = change.position.x - change.previousPosition.x
                                    totalDeltaX += dx

                                    if (!isDragging && abs(totalDeltaX) > touchSlop) {
                                        isDragging = true
                                        val activeCenter = indicatorOffsetPx.value + (slotW * 0.5f)
                                        if (abs(down.position.x - activeCenter) > slotW * 0.65f) {
                                            rawDragOffset = (change.position.x - slotW * 0.5f).coerceIn(0f, maxOff)
                                        } else {
                                            rawDragOffset = DockPhysics.invertRubberBand(
                                                displayOffsetPx = indicatorOffsetPx.value,
                                                minOffsetPx = 0f,
                                                maxOffsetPx = maxOff,
                                            ) + totalDeltaX
                                        }
                                        change.consume()
                                    } else if (isDragging && dx != 0f) {
                                        rawDragOffset += dx
                                        change.consume()
                                    }

                                    if (isDragging) {
                                        val rubberOffset = DockPhysics.applyRubberBand(
                                            rawOffsetPx = rawDragOffset,
                                            minOffsetPx = 0f,
                                            maxOffsetPx = maxOff,
                                        )
                                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                            indicatorOffsetPx.snapTo(rubberOffset)
                                        }

                                        val instantVx = tracker.calculateVelocity().x.coerceIn(-6000f, 6000f)
                                        smoothedVx = (smoothedVx * 0.60f) + (instantVx * 0.40f)
                                        liveStretch = DockPhysics.calculateStretch(
                                            velocityX = smoothedVx,
                                            animationsEnabled = currentAnimationsEnabled,
                                        )

                                        val newHovered = DockPhysics.hoveredIndexForOffset(
                                            currentOffsetPx = rubberOffset,
                                            slotWidthPx = slotW,
                                            tabCount = tabs.size,
                                        )
                                        if (newHovered != lastHovered) {
                                            lastHovered = newHovered
                                            currentSoundEngine?.playDetentTick()
                                        }
                                    }
                                }
                            } finally {
                                isTouching = false
                                liveStretch = 0f
                            }
                        }
                    },
            ) {
                val slotWidthDp = with(density) { (trackWidthPx / tabs.size).coerceAtLeast(0f).toDp() }

                // Layer 1: Continuous sliding droplet capsule (draw/graphics transforms only)
                if (trackWidthPx > 0f) {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(indicatorOffsetPx.value.roundToInt(), 0) }
                            .width(slotWidthDp)
                            .fillMaxHeight(),
                        contentAlignment = if (dockStyle == DockStyle.LABELED) {
                            Alignment.TopCenter
                        } else {
                            Alignment.Center
                        },
                    ) {
                        val indicatorSizeMod = when (dockStyle) {
                            DockStyle.LABELED -> Modifier
                                .padding(top = (3f * clampedScale).dp)
                                .width((54f * clampedScale).dp)
                                .height((31f * clampedScale).dp)
                            DockStyle.SHAPE_SHIFT -> Modifier
                                .fillMaxSize()
                                .padding(horizontal = (2f * clampedScale).dp)
                            else -> Modifier.fillMaxSize()
                        }
                        val specBorderMod = if (isOpticalGlass) {
                            Modifier.border(
                                width = 0.75.dp,
                                brush = capsuleBorderBrush,
                                shape = capsuleShape,
                            )
                        } else {
                            Modifier
                        }
                        Box(
                            modifier = indicatorSizeMod
                                .graphicsLayer {
                                    scaleX = liftScale + animStretch
                                    scaleY = liftScale - (animStretch * 0.45f)
                                }
                                .clip(capsuleShape)
                                .background(animCapsuleColor)
                                .then(specBorderMod),
                        )
                    }
                }

                // Layer 2: Fixed equal-width tab slots with live proximity micro-interactions
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .selectableGroup(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.forEachIndexed { index, tab ->
                        val proximity by remember(index, tabs.size) {
                            derivedStateOf {
                                if (trackWidthPx <= 0f) {
                                    if (tab == selectedTab) 1f else 0f
                                } else {
                                    val slotW = trackWidthPx / tabs.size
                                    val center = indicatorOffsetPx.value + (slotW * 0.5f)
                                    DockPhysics.tabProximity(center, index, slotW)
                                }
                            }
                        }

                        DraggableDockSlot(
                            tab = tab,
                            isSelected = tab == selectedTab,
                            dockStyle = dockStyle,
                            scale = clampedScale,
                            proximityProvider = { proximity },
                            activeIconTint = activeIconTint,
                            inactiveIconTint = inactiveIconTint,
                            activeLabelTint = activeLabelTint,
                            inactiveLabelTint = inactiveLabelTint,
                            onActivate = { commitSelection(index) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DraggableDockSlot(
    tab: CadenceTab,
    isSelected: Boolean,
    dockStyle: DockStyle,
    scale: Float,
    proximityProvider: () -> Float,
    activeIconTint: Color,
    inactiveIconTint: Color,
    activeLabelTint: Color,
    inactiveLabelTint: Color,
    onActivate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val proximity = proximityProvider()
    val iconColor = lerp(inactiveIconTint, activeIconTint, proximity)
    val labelColor = lerp(inactiveLabelTint, activeLabelTint, proximity)
    val labelWeight = if (proximity >= 0.5f) FontWeight.SemiBold else FontWeight.Medium

    Box(
        modifier = modifier.semantics(mergeDescendants = true) {
            role = Role.Tab
            selected = isSelected
            contentDescription = tab.label
            onClick(label = tab.label) {
                onActivate()
                true
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        when (dockStyle) {
            DockStyle.ICONS_ONLY -> {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier
                        .size((22f * scale).dp)
                        .graphicsLayer {
                            val s = 1f + (0.10f * proximity)
                            scaleX = s
                            scaleY = s
                        },
                )
            }

            DockStyle.LABELED -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier.height((33f * scale).dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = null,
                            tint = iconColor,
                            modifier = Modifier
                                .size((19f * scale).dp)
                                .graphicsLayer {
                                    val s = 1f + (0.10f * proximity)
                                    scaleX = s
                                    scaleY = s
                                },
                        )
                    }
                    Spacer(modifier = Modifier.height((1.5f * scale).dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = (10f * scale).sp,
                            fontWeight = labelWeight,
                        ),
                        color = labelColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.graphicsLayer {
                            alpha = lerpFloat(0.72f, 1.0f, proximity)
                        },
                    )
                }
            }

            DockStyle.PILL, DockStyle.SHAPE_SHIFT -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier
                            .size((19.5f * scale).dp)
                            .graphicsLayer {
                                val s = 1f + (0.10f * proximity)
                                scaleX = s
                                scaleY = s
                            },
                    )
                    Spacer(modifier = Modifier.height((2f * scale).dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = (10f * scale).sp,
                            fontWeight = labelWeight,
                        ),
                        color = labelColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.graphicsLayer {
                            alpha = lerpFloat(0.70f, 1.0f, proximity)
                        },
                    )
                }
            }
        }
    }
}
