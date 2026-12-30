package com.splitandmerge.mkvslice.domain.smooth

import com.splitandmerge.mkvslice.engine.FormatInfo
import com.splitandmerge.mkvslice.engine.ProbeResult
import com.splitandmerge.mkvslice.engine.StreamInfo
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChipEncoderTest {

    private val asked = mutableListOf<String>()
    private val encoder = ChipEncoder(mockk()).apply { decoderFor = { mimeType, _ -> asked += mimeType; "c2.test.decoder" } }

    private val video = StreamInfo(
        0, "video", "av1", width = 1920, height = 1080, frameRate = 24.0, measuredFrameRate = 24.0, pixelFormat = "yuv420p", startTime = 0.0
    )

    private fun canTake(video: StreamInfo) = encoder.canTake(
        ProbeResult(streams = listOf(video), format = FormatInfo("in.mkv", 1, "matroska", durationSeconds = 60.0, sizeBytes = 1, bitRate = 1))
    )

    @Test
    fun theUsualFormatsGoToTheChip() {
        listOf("av1", "hevc", "h264", "vp9").forEach { assertTrue(it, canTake(video.copy(codecName = it))) }
        assertEquals(listOf("video/av01", "video/hevc", "video/avc", "video/x-vnd.on2.vp9"), asked)
    }

    @Test
    fun whatItCannotCarryOverGoesTheOtherWay() {
        assertFalse("format", canTake(video.copy(codecName = "mpeg4")))
        assertFalse("colours", canTake(video.copy(pixelFormat = "yuvj420p")))
        assertFalse("turned", canTake(video.copy(rotation = 90)))
        assertFalse("no start", canTake(video.copy(startTime = null)))
        assertFalse("early start", canTake(video.copy(startTime = -0.1)))
        assertFalse("no frame rate", canTake(video.copy(measuredFrameRate = null)))
        encoder.decoderFor = { _, _ -> null }
        assertFalse("no chip", canTake(video))
    }
}
