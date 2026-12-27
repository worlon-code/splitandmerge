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

    @Test
    fun onlyLargeAndLongVideosAreLookedAtInPieces() {
        assertEquals(0, SeekCheck.spansToLookAt(100_000_000, 0.0, 7200.0).size)
        assertEquals(0, SeekCheck.spansToLookAt(4_000_000_000, 0.0, 300.0).size)
        assertEquals(
            listOf(5.0..65.0, 2885.0..2945.0, 5765.0..5825.0),
            SeekCheck.spansToLookAt(4_000_000_000, 5.0, 7200.0)
        )
    }

    @Test
    fun aGapIsMeasuredWithinEachPieceAndNotBetweenThem() {
        val spans = listOf(0.0..60.0, 1000.0..1060.0)
        val closeTogether = (0..60).map { it.toDouble() } + (0..60).map { 1000.0 + it }
        assertEquals(1.0, SeekCheck.longestGapWithin(spans, closeTogether), 0.0)
        // FFmpeg starts reading at the keyframe before the piece
        assertEquals(25.0, SeekCheck.longestGapWithin(spans, (0..60).map { it.toDouble() } + listOf(990.0, 1010.0, 1035.0)), 0.0)
        assertEquals(60.0, SeekCheck.longestGapWithin(spans, (0..60).map { it.toDouble() }), 0.0)
    }
}
