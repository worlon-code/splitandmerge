package com.splitandmerge.mkvslice.domain.splitter

import com.splitandmerge.mkvslice.domain.model.SplitMode
import com.splitandmerge.mkvslice.engine.Keyframe
import org.junit.Assert.assertEquals
import org.junit.Test

class PartEstimateTest {
    private val fiveGb = 5L * 1024 * 1024 * 1024

    @Test
    fun `a fixed number of parts does not depend on the size`() {
        assertEquals(4, PartEstimate.count(SplitMode.EXACT_PARTS, 4, 0f, fiveGb))
    }

    @Test
    fun `a size limit gives as many parts as are needed`() {
        assertEquals(3, PartEstimate.count(SplitMode.SIZE_CAP_ONLY, 9, 2f, fiveGb))
        assertEquals(1, PartEstimate.count(SplitMode.SIZE_CAP_ONLY, 9, 9f, fiveGb))
    }

    @Test
    fun `with both, the larger number counts`() {
        assertEquals(4, PartEstimate.count(SplitMode.BOTH, 4, 2f, fiveGb))
        assertEquals(6, PartEstimate.count(SplitMode.BOTH, 4, 1f, fiveGb))
    }

    @Test
    fun `the number is the one that the split makes when it can cut anywhere`() {
        // A keyframe every tenth of a second, and every second of the video as large as the others
        val keyframes = (0 until 6000).map { Keyframe(it / 10.0, it * fiveGb / 6000) }
        for (capGb in listOf(0.25f, 0.5f, 1f, 2f, 5f)) {
            val capBytes = (capGb * (1L shl 30)).toLong()
            val plan = CutPlanner().plan(SplitMode.SIZE_CAP_ONLY, null, capBytes, 600.0, fiveGb, keyframes)
            assertEquals("limit $capGb GB", plan.cuts.size + 1, PartEstimate.count(SplitMode.SIZE_CAP_ONLY, 3, capGb, fiveGb))
        }
    }

    @Test
    fun `an empty size limit gives no number`() {
        assertEquals(0, PartEstimate.count(SplitMode.SIZE_CAP_ONLY, 4, 0f, fiveGb))
        assertEquals(0, PartEstimate.count(SplitMode.BOTH, 4, 0f, fiveGb))
    }
}
