package com.splitandmerge.mkvslice.domain.smooth

import org.junit.Assert.assertEquals
import org.junit.Test

class SeekCheckTest {

    @Test
    fun theLongestGapCanBeAnywhere() {
        assertEquals(12.0, SeekCheck.longestGap(listOf(0.0, 12.0, 14.0), 15.0), 0.0)
        assertEquals(20.0, SeekCheck.longestGap(listOf(0.0, 1.0), 21.0), 0.0)
        assertEquals(5.0, SeekCheck.longestGap(listOf(6.0, 0.0, 1.0), 6.5), 0.0)
    }

    @Test
    fun aVideoWithoutKeyframesIsOneLongGap() {
        assertEquals(30.0, SeekCheck.longestGap(emptyList(), 30.0), 0.0)
    }

    @Test
    fun aLengthThatFallsShortOfTheLastKeyframeIsIgnored() {
        assertEquals(2.0, SeekCheck.longestGap(listOf(0.0, 2.0), 1.9), 0.0)
    }
}
