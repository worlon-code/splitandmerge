package com.splitandmerge.mkvslice.domain.smooth

import com.splitandmerge.mkvslice.engine.FormatInfo
import com.splitandmerge.mkvslice.engine.ProbeResult
import com.splitandmerge.mkvslice.engine.StreamInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmoothResultTest {

    private val video = StreamInfo(0, "video", "h264", width = 1920, height = 1080, frameRate = 25.0)
    private val sound = StreamInfo(1, "audio", "aac")
    private val text = StreamInfo(2, "subtitle", "subrip")
    private val every20 = listOf(0.0, 20.0, 40.0, 60.0, 80.0)
    private val every1 = (0..99).map { it.toDouble() }

    private fun probe(vararg streams: StreamInfo) =
        ProbeResult(FormatInfo("film.mkv", streams.size, "matroska", 100.0, 100_000_000, 8_000_000), streams.toList())

    private val before = probe(video, sound, text)

    @Test
    fun aGoodVideoIsKept() {
        assertNull(SmoothResult.problem(before, every20, before, every1))
        // A recording's first time can be anything, and the new one starts at zero
        assertNull(SmoothResult.problem(before, every20.map { it + 36_000 }, before, every1))
    }

    @Test
    fun aLostTrackIsNoticed() {
        assertEquals("it has 0 subtitle tracks and the original has 1", SmoothResult.problem(before, every20, probe(video, sound), every1))
        assertEquals("it has 0 sound tracks and the original has 1", SmoothResult.problem(before, every20, probe(video, text), every1))
    }

    @Test
    fun aPictureThatStopsEarlyIsNoticed() {
        assertTrue(SmoothResult.problem(before, every20, before, every1.take(50))!!.contains("missing at the end"))
        assertEquals("it has no picture", SmoothResult.problem(before, every20, before, emptyList()))
    }

    @Test
    fun aVideoThatIsNoSmootherIsNotKept() {
        assertTrue(SmoothResult.problem(before, every20, before, every20)!!.contains("any faster"))
        // Not every second, as some encoders do it, but much better than before
        assertNull(SmoothResult.problem(before, every20, before, (0..33).map { it * 3.0 }))
        // It was smooth before, and the user wanted it all the same
        assertNull(SmoothResult.problem(before, every1, before, every1))
    }

    @Test
    fun theTimeGoesWithTheNumberOfPixels() {
        // 1920 x 1080 x 25 x 100 seconds
        assertEquals(51L, SmoothTime.seconds(before, 100_000_000))
        assertEquals(51L, SmoothTime.seconds(before, 0))
        assertEquals(25L, SmoothTime.seconds(before, 200_000_000))
        // A rate that can't be true counts as 30
        assertEquals(62L, SmoothTime.seconds(probe(video.copy(frameRate = 30_000.0)), 100_000_000))
    }

    @Test
    fun theTimeIsAGuessSoItHasNoSeconds() {
        assertEquals("less than a minute", SmoothTime.text(12))
        assertEquals("about 1 minute", SmoothTime.text(60))
        assertEquals("about 3 minutes", SmoothTime.text(130))
        assertEquals("about 1 h 0 min", SmoothTime.text(3600))
        assertEquals("about 2 h 10 min", SmoothTime.text(7800))
    }
}
