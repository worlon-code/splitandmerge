package com.splitandmerge.mkvslice.domain.smooth

import com.splitandmerge.mkvslice.engine.StreamInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class SmoothDetailsTest {

    private val video = StreamInfo(0, "video", "av1", width = 1920, height = 1080, frameRate = 30.0)
    private val way = SmoothWay(SmoothCodec.HEVC, 4_199_651)

    @Test
    fun aTrialShowsBothTimes() {
        val choice = DecoderChoice(Av1Decoder.DAV1D, DecoderChoice.Reason.TRIAL, 2744, 3600)
        assertEquals(
            listOf(
                "Video" to "AV1 · 1920x1080 · 30 fps",
                "Read with" to "dav1d (software)",
                "Why" to "Trial: dav1d 2.7 s, chip 3.6 s",
                "Written with" to "HEVC, the phone's encoder · 4.2 Mbit/s",
                "Time taken" to "3 min 55 s"
            ),
            SmoothDetails.rows(SmoothDetails.of(video, choice, way, 235.2))
        )
    }

    @Test
    fun everyReasonIsSaid() {
        val why = DecoderChoice.Reason.entries.map { reason ->
            SmoothDetails.rows(SmoothDetails.of(video, DecoderChoice(Av1Decoder.DAV1D, reason), way)).toMap()["Why"]
        }
        assertEquals(
            listOf(
                "Trial: dav1d failed, chip failed", "Remembered from an earlier trial", "Short video, so no trial",
                "This phone has no AV1 chip for this size", "The chip failed during the job"
            ),
            why
        )
    }

    @Test
    fun anotherFormatHasNoReason() {
        val rows = SmoothDetails.rows(
            SmoothDetails.of(video.copy(codecName = "h264", frameRate = 24000.0 / 1001), DecoderChoice(null), way)
        ).toMap()
        assertEquals("H.264 · 1920x1080 · 23.98 fps", rows["Video"])
        assertEquals("FFmpeg's own choice", rows["Read with"])
        assertEquals(null, rows["Why"])
        assertEquals(null, rows["Time taken"])
    }

    @Test
    fun theChipAloneIsNamed() {
        val rows = SmoothDetails.rows(SmoothDetails.of(video, DecoderChoice(DecoderChoice.CHIP_ALONE), way)).toMap()
        assertEquals("The phone's video chip, straight to its encoder", rows["Read with"])
        assertEquals(null, rows["Why"])
    }

    @Test
    fun aJobWithoutANoteHasNoRows() {
        assertEquals(emptyList<Pair<String, String>>(), SmoothDetails.rows(null))
        assertEquals("45 s", SmoothDetails.duration(45.0))
        assertEquals("1 h 2 min", SmoothDetails.duration(3725.0))
    }
}
