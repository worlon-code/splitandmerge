package com.splitandmerge.mkvslice.domain.splitter

import com.splitandmerge.mkvslice.domain.model.SplitMode
import com.splitandmerge.mkvslice.engine.Keyframe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CutPlannerTest {

    private val planner = CutPlanner()
    private val keyframes = listOf(0.0, 5.0, 10.0, 15.0, 20.0, 25.0, 30.0, 35.0, 40.0)

    private fun at(times: List<Double>) = times.map { Keyframe(it) }

    @Test
    fun exactParts_producesPartCountMinusOneCuts() {
        val plan = planner.plan(
            mode = SplitMode.EXACT_PARTS,
            requestedParts = 4,
            targetCapBytes = 9_000L,
            durationSeconds = 40.0,
            totalSizeBytes = 40_000L,
            keyframes = at(keyframes)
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
            durationSeconds = 40.0,
            totalSizeBytes = 40_000L,
            keyframes = at(keyframes)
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
            durationSeconds = 40.0,
            totalSizeBytes = 40_000L,
            keyframes = at(keyframes)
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
        val cuts = planner.sizeCap(
            PartSizes(60.0, 60_000L, at(listOf(0.0, 25.0, 30.0, 35.0, 40.0, 45.0, 50.0, 55.0))), 10_000L
        )
        assertEquals(25.0, cuts.first(), 0.0)
        val parts = (listOf(0.0) + cuts + 60.0).zipWithNext { a, b -> b - a }
        assertTrue("Only the gap itself may exceed the cap: $parts", parts.drop(1).all { it <= 9.5 })
    }

    @Test
    fun sizeCap_partsStayUnderTheCapAfterSnapping() {
        // Keyframes every 4 s, cap of 9.5 s: snapping loses up to 4 s, which must not be added on
        val cuts = planner.sizeCap(PartSizes(100.0, 100_000L, at((0..24).map { it * 4.0 })), 10_000L)
        val parts = (listOf(0.0) + cuts + 100.0).zipWithNext { a, b -> b - a }
        assertTrue("$parts", parts.all { it in 0.1..9.5 })
    }

    /** 60 calm seconds of 1,000 bytes, then 60 busy ones of 9,000 bytes, with a keyframe every 2 seconds. */
    private val calmThenBusy = (0 until 60).map {
        val time = it * 2.0
        Keyframe(time, (if (time <= 60) time * 1_000 else 60_000 + (time - 60) * 9_000).toLong())
    }

    private fun planFor(mode: SplitMode, parts: Int?, cap: Long) =
        planner.plan(mode, parts, cap, durationSeconds = 120.0, totalSizeBytes = 600_000L, keyframes = calmThenBusy)

    @Test
    fun sizeCap_countsTheRealBytesOfBusyScenes() {
        val plan = planFor(SplitMode.SIZE_CAP_ONLY, null, 300_000L)

        assertTrue("${plan.partBytes}", plan.partBytes.all { it <= 300_000L })
        assertEquals(600_000L, plan.partBytes.sum())
        assertEquals(3, plan.partBytes.size)
    }

    @Test
    fun both_doesNotKeepEqualPartsWhenABusyOneIsOverTheLimit() {
        val plan = planFor(SplitMode.BOTH, 3, 250_000L)

        assertTrue("${plan.partBytes}", plan.partBytes.all { it <= 250_000L })
        assertTrue(plan.partBytes.size >= 3)
    }

    @Test
    fun both_givesAtLeastTheNumberOfPartsThatWasAskedFor() {
        // Equal parts are over the limit, and two or three parts would be enough for the limit alone
        val plan = planFor(SplitMode.BOTH, 4, 240_000L)

        assertTrue("${plan.partBytes}", plan.partBytes.size >= 4 && plan.partBytes.all { it <= 240_000L })
    }

    @Test
    fun both_keepsEqualPartsThatFit() {
        assertEquals(listOf(40.0, 80.0), planFor(SplitMode.BOTH, 3, 400_000L).cuts)
    }

    @Test
    fun aLimitAboveTheDefaultWorks() {
        val gb = 1024L * 1024 * 1024
        val plan = planner.plan(SplitMode.SIZE_CAP_ONLY, null, 12 * gb, 40.0, 20 * gb, at(keyframes))

        assertEquals(1, plan.cuts.size)
    }

    @Test
    fun positionsThatMakeNoSenseAreNotUsed() {
        val mixedUp = listOf(Keyframe(0.0, 5_000L), Keyframe(10.0, 100L), Keyframe(20.0, 9_000L))

        assertEquals(listOf(5_000L, 5_000L), PartSizes(20.0, 10_000L, mixedUp).ofParts(listOf(10.0)))
    }
}
