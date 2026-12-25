package com.splitandmerge.mkvslice.domain.splitter

import com.splitandmerge.mkvslice.domain.model.SplitMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CutPlannerTest {

    private val planner = CutPlanner()
    private val keyframes = listOf(0.0, 5.0, 10.0, 15.0, 20.0, 25.0, 30.0, 35.0, 40.0)

    @Test
    fun exactParts_producesPartCountMinusOneCuts() {
        val plan = planner.plan(
            mode = SplitMode.EXACT_PARTS,
            requestedParts = 4,
            targetCapBytes = 9_000L,
            ceilingBytes = 9_500L,
            durationSeconds = 40.0,
            totalSizeBytes = 40_000L,
            keyframes = keyframes
        )

        assertEquals(3, plan.cuts.size)
        assertEquals(listOf(10.0, 20.0, 30.0), plan.cuts)
        assertTrue(plan.cuts.all { it in keyframes })
    }

    @Test
    fun sizeCapOnly_snapsToKeyframes() {
        val plan = planner.plan(
            mode = SplitMode.SIZE_CAP_ONLY,
            requestedParts = null,
            targetCapBytes = 10_000L,
            ceilingBytes = 12_000L,
            durationSeconds = 40.0,
            totalSizeBytes = 40_000L,
            keyframes = keyframes
        )

        assertTrue(plan.cuts.isNotEmpty())
        assertTrue(plan.cuts.all { it in keyframes })
    }

    @Test
    fun both_prefersSizeCapWhenEqualPartsWouldExceedTarget() {
        val plan = planner.plan(
            mode = SplitMode.BOTH,
            requestedParts = 2,
            targetCapBytes = 9_000L,
            ceilingBytes = 9_500L,
            durationSeconds = 40.0,
            totalSizeBytes = 40_000L,
            keyframes = keyframes
        )

        assertTrue(plan.cuts.size > 1)
        assertTrue(plan.cuts.all { it in keyframes })
    }

    @Test
    fun exactParts_neverCutsAtTheStartOfTheVideo() {
        // First keyframe at 0.083, as in parts made by this app; the ideal cut falls before 4.0
        val cuts = planner.exactParts(3, 6.0, listOf(0.083, 4.0, 5.0))
        assertEquals(listOf(4.0, 5.0), cuts)
    }

    @Test
    fun exactParts_usesTheNextKeyframeWhenTwoCutsSnapToTheSameOne() {
        val cuts = planner.exactParts(4, 40.0, listOf(0.0, 9.0, 31.0, 35.0))
        assertEquals(listOf(9.0, 31.0, 35.0), cuts)
    }

    @Test
    fun exactParts_explainsWhenThereAreTooFewKeyframes() {
        val error = assertThrows(IllegalArgumentException::class.java) {
            planner.exactParts(4, 40.0, listOf(0.0, 20.0))
        }
        assertTrue(error.message!!.contains("4 parts"))
    }

    @Test
    fun sizeCap_keepsCuttingAfterALongGapBetweenKeyframes() {
        // 1,000 bytes per second and a 10,000 byte cap: about 9.5 s per part, but one gap is 25 s
        val cuts = planner.sizeCap(60.0, 60_000L, 10_000L, listOf(0.0, 25.0, 30.0, 35.0, 40.0, 45.0, 50.0, 55.0))
        assertEquals(25.0, cuts.first(), 0.0)
        val parts = (listOf(0.0) + cuts + 60.0).zipWithNext { a, b -> b - a }
        assertTrue("Only the gap itself may exceed the cap: $parts", parts.drop(1).all { it <= 9.5 })
    }

    @Test
    fun sizeCap_partsStayUnderTheCapAfterSnapping() {
        // Keyframes every 4 s, cap of 9.5 s: snapping loses up to 4 s, which must not be added on
        val cuts = planner.sizeCap(100.0, 100_000L, 10_000L, (0..24).map { it * 4.0 })
        val parts = (listOf(0.0) + cuts + 100.0).zipWithNext { a, b -> b - a }
        assertTrue("$parts", parts.all { it in 0.1..9.5 })
    }
}
