package com.splitandmerge.mkvslice.domain.splitter

import com.splitandmerge.mkvslice.domain.model.SplitMode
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
        assertEquals(5, PartEstimate.count(SplitMode.BOTH, 4, 1f, fiveGb))
    }

    @Test
    fun `an empty size limit gives no number`() {
        assertEquals(0, PartEstimate.count(SplitMode.SIZE_CAP_ONLY, 4, 0f, fiveGb))
        assertEquals(0, PartEstimate.count(SplitMode.BOTH, 4, 0f, fiveGb))
    }
}
