package com.cadence.routine

import com.cadence.routine.core.designsystem.components.DockPhysics
import org.junit.Assert.assertEquals
import org.junit.Test

class FloatingDockPhysicsTest {

    @Test
    fun rubberBandIsLinearInsideBoundsAndResistsOutsideEdges() {
        assertEquals(120f, DockPhysics.applyRubberBand(120f, 0f, 300f), 0.001f)
        assertEquals(-20f, DockPhysics.applyRubberBand(-100f, 0f, 300f), 0.001f)
        assertEquals(320f, DockPhysics.applyRubberBand(400f, 0f, 300f), 0.001f)

        assertEquals(-100f, DockPhysics.invertRubberBand(-20f, 0f, 300f), 0.001f)
        assertEquals(400f, DockPhysics.invertRubberBand(320f, 0f, 300f), 0.001f)
    }

    @Test
    fun stretchRespectsAnimationToggleAndClampsAtMax() {
        assertEquals(0f, DockPhysics.calculateStretch(4500f, animationsEnabled = false), 0.0001f)
        assertEquals(0.05f, DockPhysics.calculateStretch(225f, animationsEnabled = true), 0.001f)
        assertEquals(0.09f, DockPhysics.calculateStretch(-9000f, animationsEnabled = true), 0.001f)
    }

    @Test
    fun velocityProjectionSnapsForwardAndStaysClamped() {
        val slotW = 100f
        // Resting near 110f snaps to tab 1
        assertEquals(1, DockPhysics.projectSnapIndex(110f, 0f, slotW, tabCount = 4))
        // High positive velocity projects 110 + 1200*0.075 = 200 -> tab 2
        assertEquals(2, DockPhysics.projectSnapIndex(110f, 1200f, slotW, tabCount = 4))
        // Clamps safely at extremes
        assertEquals(0, DockPhysics.projectSnapIndex(10f, -5000f, slotW, tabCount = 4))
        assertEquals(3, DockPhysics.projectSnapIndex(290f, 5000f, slotW, tabCount = 4))
    }

    @Test
    fun hoveredIndexTracksBoundaryCrossingsAndClamps() {
        val slotW = 100f
        assertEquals(0, DockPhysics.hoveredIndexForOffset(-20f, slotW, 4))
        assertEquals(0, DockPhysics.hoveredIndexForOffset(49f, slotW, 4))
        assertEquals(1, DockPhysics.hoveredIndexForOffset(51f, slotW, 4))
        assertEquals(2, DockPhysics.hoveredIndexForOffset(210f, slotW, 4))
        assertEquals(3, DockPhysics.hoveredIndexForOffset(320f, slotW, 4))
    }

    @Test
    fun tabProximityInterpolatesSmoothlyBetweenAdjacentSlots() {
        val slotW = 100f
        // Capsule centered squarely over tab 1 (centerX = 150)
        assertEquals(0f, DockPhysics.tabProximity(150f, 0, slotW), 0.001f)
        assertEquals(1f, DockPhysics.tabProximity(150f, 1, slotW), 0.001f)
        assertEquals(0f, DockPhysics.tabProximity(150f, 2, slotW), 0.001f)

        // Halfway between tab 1 (150) and tab 2 (250) -> centerX = 200 -> 0.5 each
        assertEquals(0.5f, DockPhysics.tabProximity(200f, 1, slotW), 0.001f)
        assertEquals(0.5f, DockPhysics.tabProximity(200f, 2, slotW), 0.001f)
    }
}
