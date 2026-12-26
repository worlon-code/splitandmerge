package com.splitandmerge.mkvslice.ui.splitconfig

import org.junit.Assert.assertEquals
import org.junit.Test

class SplitSummaryTest {
    @Test
    fun `a video that fits in one part is not said to be split`() {
        assertEquals(
            "This gives one part with the whole video in it. To split the video, pick a smaller size or more parts.",
            splitSummary(1, 2.1f)
        )
        assertEquals("1 file", filesText(1))
    }

    @Test
    fun `several parts are counted with their size`() {
        assertEquals(
            "This will split the video into 3 parts, with each part averaging approximately 1.50 GB.",
            splitSummary(3, 1.5f)
        )
        assertEquals("3 files", filesText(3))
    }
}
