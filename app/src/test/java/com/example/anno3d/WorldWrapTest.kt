package com.example.anno3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class WorldWrapTest {

    @Test
    fun wrapWorldX_wrapsRightEdgeToLeftAndLeftEdgeToRightAcrossAllModes() {
        for (mode in WorldMapMode.entries) {
            val w = WorldGeography.worldWidthFor(mode).toDouble()
            val hw = w * 0.5

            // Center stays at 0
            assertEquals(0.0, WorldGeography.wrapWorldX(0.0, w), 1e-6)

            // Moving past right edge (+hw + 500) seamlessly lands on left side (-hw + 500)
            assertEquals(-hw + 500.0, WorldGeography.wrapWorldX(hw + 500.0, w), 1e-6)
            // Exact right seam (+hw) wraps to -hw
            assertEquals(-hw, WorldGeography.wrapWorldX(hw, w), 1e-6)

            // Moving past left edge (-hw - 750) seamlessly lands on right side (+hw - 750)
            assertEquals(hw - 750.0, WorldGeography.wrapWorldX(-hw - 750.0, w), 1e-6)

            // Multiple full circumnavigations remain strictly inside [-hw, +hw)
            val multiRight = WorldGeography.wrapWorldX(hw * 5.0 + 1234.5, w)
            assertEquals(-hw + 1234.5, multiRight, 1e-5)
            assertTrue(multiRight >= -hw && multiRight < hw)

            val multiLeft = WorldGeography.wrapWorldX(-hw * 5.0 - 987.25, w)
            assertEquals(hw - 987.25, multiLeft, 1e-5)
            assertTrue(multiLeft >= -hw && multiLeft < hw)
        }
    }

    @Test
    fun shortestWrappedDeltaX_crossesSeamInShortestDirection() {
        val w = 60000.0
        val hw = w * 0.5

        // Crossing from right edge (+29500) to left edge (-29500) should travel +1000 East (NOT -59000 West!)
        assertEquals(1000.0, WorldGeography.shortestWrappedDeltaX(hw - 500.0, -hw + 500.0, w), 1e-6)

        // Crossing from left edge (-29500) to right edge (+29500) should travel -1000 West (NOT +59000 East!)
        assertEquals(-1000.0, WorldGeography.shortestWrappedDeltaX(-hw + 500.0, hw - 500.0, w), 1e-6)

        // Ordinary inland displacement stays direct
        assertEquals(4200.0, WorldGeography.shortestWrappedDeltaX(-1000.0, 3200.0, w), 1e-6)
        assertEquals(-4200.0, WorldGeography.shortestWrappedDeltaX(3200.0, -1000.0, w), 1e-6)
    }

    @Test
    fun computeWrapPassPlan_partitionsStrictlyOneMapWidthWithZeroDuplication() {
        for (mode in WorldMapMode.entries) {
            val w = WorldGeography.worldWidthFor(mode).toDouble()
            val hw = w * 0.5

            // 1. Center of map: single canonical pass, no wrap needed
            val centerPlan = WorldGeography.computeWrapPassPlan(0.0, w)
            assertFalse("Center of $mode should not require wrap pass", centerPlan.hasWrapPass)

            // 2. Near right edge (+hw - 1500): Pass 1 shifts the LEFT side of the map (+W) right past +hw!
            val eastTarget = hw - 1500.0
            val eastPlan = WorldGeography.computeWrapPassPlan(eastTarget, w)
            assertTrue(eastPlan.hasWrapPass)
            assertEquals(w, eastPlan.wrapShiftX, 1e-6)
            val eastAnti = (eastTarget - hw).toFloat()
            assertEquals(eastAnti, eastPlan.pass0MinX, 1e-3f)
            assertEquals(eastAnti, eastPlan.pass1MaxX, 1e-3f)

            // Verify rendered span of Pass 0 + Pass 1 is EXACTLY 1.0 * w with zero overlap and zero gap!
            val p0SpanEast = hw - eastPlan.pass0MinX.toDouble()
            val p1SpanEast = eastPlan.pass1MaxX.toDouble() - (-hw)
            assertEquals(w, p0SpanEast + p1SpanEast, 1e-2)
            // Verify left-side point (-hw + 400) renders in Pass 1 at (+hw + 400), NOT in Pass 0!
            val leftEdgeSample = (-hw + 400.0).toFloat()
            assertTrue(leftEdgeSample <= eastPlan.pass1MaxX)
            assertTrue(leftEdgeSample < eastPlan.pass0MinX)
            assertEquals(hw + 400.0, leftEdgeSample + eastPlan.wrapShiftX, 1e-2)

            // 3. Near left edge (-hw + 1500): Pass 1 shifts the RIGHT side of the map (-W) left past -hw!
            val westTarget = -hw + 1500.0
            val westPlan = WorldGeography.computeWrapPassPlan(westTarget, w)
            assertTrue(westPlan.hasWrapPass)
            assertEquals(-w, westPlan.wrapShiftX, 1e-6)
            val westAnti = (westTarget + hw).toFloat()
            assertEquals(westAnti, westPlan.pass0MaxX, 1e-3f)
            assertEquals(westAnti, westPlan.pass1MinX, 1e-3f)

            val p0SpanWest = westPlan.pass0MaxX.toDouble() - (-hw)
            val p1SpanWest = hw - westPlan.pass1MinX.toDouble()
            assertEquals(w, p0SpanWest + p1SpanWest, 1e-2)
            // Verify right-side point (+hw - 400) renders in Pass 1 at (-hw - 400), NOT in Pass 0!
            val rightEdgeSample = (hw - 400.0).toFloat()
            assertTrue(rightEdgeSample >= westPlan.pass1MinX)
            assertTrue(rightEdgeSample > westPlan.pass0MaxX)
            assertEquals(-hw - 400.0, rightEdgeSample + westPlan.wrapShiftX, 1e-2)
        }
    }

    @Test
    fun computeWrapPassPlan_everyCanonicalPointBelongsToExactlyOnePass() {
        val w = 60000.0
        val hw = w * 0.5
        val targets = listOf(-28000.0, -14000.0, -100.0, 100.0, 14000.0, 28000.0)
        for (tx in targets) {
            val plan = WorldGeography.computeWrapPassPlan(tx, w)
            assertTrue(plan.hasWrapPass)
            var x = -hw + 50.0
            while (x < hw) {
                val xf = x.toFloat()
                // Skip exact antipode boundary epsilon
                val inP0 = xf >= plan.pass0MinX && xf <= plan.pass0MaxX
                val inP1 = xf >= plan.pass1MinX && xf <= plan.pass1MaxX
                val onBoundary = abs(xf - plan.pass0MinX) < 1e-3f || abs(xf - plan.pass0MaxX) < 1e-3f
                if (!onBoundary) {
                    assertTrue(
                        "Point x=$xf at tx=$tx must belong to strictly ONE pass (inP0=$inP0, inP1=$inP1)",
                        inP0 xor inP1
                    )
                }
                x += 333.0
            }
        }
    }
}
