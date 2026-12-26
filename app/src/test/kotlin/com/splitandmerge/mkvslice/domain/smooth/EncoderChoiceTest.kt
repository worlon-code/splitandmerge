package com.splitandmerge.mkvslice.domain.smooth

import com.splitandmerge.mkvslice.engine.FormatInfo
import com.splitandmerge.mkvslice.engine.ProbeResult
import com.splitandmerge.mkvslice.engine.StreamInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EncoderChoiceTest {

    private val h264 = encoder(SmoothCodec.H264)
    private val hevc = encoder(SmoothCodec.HEVC)
    private val both = listOf(h264, hevc)

    private fun encoder(codec: SmoothCodec, most: Long = 100_000_000, fits: (Int, Int) -> Boolean = { _, _ -> true }) =
        PhoneEncoder(codec, most, fits)

    private val picture = StreamInfo(0, "video", "h264", width = 1920, height = 1080, pixelFormat = "yuv420p", frameRate = 25.0)

    /** 100 seconds in 100 MB: 8 million bits per second. */
    private fun probe(video: StreamInfo = picture, vararg others: StreamInfo) =
        ProbeResult(FormatInfo("film.mkv", 1, "matroska", 100.0, 100_000_000, 8_000_000), listOf(video, *others))

    @Test
    fun anOrdinaryVideoBecomesH264AsLargeAsItWas() {
        val ways = EncoderChoice.ways(probe(picture.copy(bitRate = 6_000_000)), SmoothSize.SAME, both)
        assertEquals(listOf(SmoothWay(SmoothCodec.H264, 6_000_000), SmoothWay(SmoothCodec.HEVC, 6_000_000)), ways)
    }

    @Test
    fun anEfficientVideoStaysEfficient() {
        val video = picture.copy(codecName = "hevc", bitRate = 4_000_000)
        val ways = EncoderChoice.ways(probe(video), SmoothSize.SAME, both)
        // H.264 needs more room for the same picture
        assertEquals(listOf(SmoothWay(SmoothCodec.HEVC, 4_000_000), SmoothWay(SmoothCodec.H264, 6_000_000)), ways)
    }

    @Test
    fun theUsersChoiceChangesTheSize() {
        val video = probe(picture.copy(bitRate = 6_000_000))
        assertEquals(SmoothWay(SmoothCodec.HEVC, 4_200_000), EncoderChoice.ways(video, SmoothSize.SMALLER, both).first())
        assertEquals(SmoothWay(SmoothCodec.H264, 9_000_000), EncoderChoice.ways(video, SmoothSize.BETTER, both).first())
    }

    @Test
    fun nothingIsAskedOfAnEncoderThatItCannotDo() {
        val video = probe(picture.copy(bitRate = 6_000_000))
        assertEquals(5_000_000, EncoderChoice.ways(video, SmoothSize.BETTER, listOf(encoder(SmoothCodec.H264, 5_000_000))).single().bitsPerSecond)
        assertTrue(EncoderChoice.ways(video, SmoothSize.SAME, listOf(encoder(SmoothCodec.H264) { width, _ -> width <= 1280 })).isEmpty())
        assertEquals(
            listOf(SmoothCodec.HEVC),
            EncoderChoice.ways(video, SmoothSize.SAME, listOf(encoder(SmoothCodec.H264) { _, _ -> false }, hevc)).map { it.codec }
        )
        // A size that is no multiple of 16 is filled up
        assertEquals(1, EncoderChoice.ways(video, SmoothSize.SAME, listOf(encoder(SmoothCodec.H264) { _, height -> height == 1088 })).size)
        // A phone's upright recording is stored lying down, and is encoded upright
        val upright = probe(picture.copy(rotation = -90))
        assertEquals(1, EncoderChoice.ways(upright, SmoothSize.SAME, listOf(encoder(SmoothCodec.H264) { width, _ -> width == 1080 })).size)
    }

    @Test
    fun thePicturesShareIsGuessedWhenTheFileDoesNotSay() {
        val sound = StreamInfo(1, "audio", "aac", bitRate = 600_000)
        assertEquals(7_000_000L, EncoderChoice.pictureBitsPerSecond(probe(picture, sound)))
        // More than the whole file has: left over from another file
        assertEquals(7_000_000L, EncoderChoice.pictureBitsPerSecond(probe(picture.copy(bitRate = 50_000_000), sound)))
        // Sound that says too much doesn't leave the picture with nothing
        assertEquals(2_000_000L, EncoderChoice.pictureBitsPerSecond(probe(picture, sound.copy(bitRate = 9_000_000))))
    }

    @Test
    fun theNewSizeIsThatOfTheOtherTracksAndTheNewPicture() {
        val video = probe(picture.copy(bitRate = 6_000_000))
        // 25 MB of other tracks, and 100 seconds of 9 million bits
        assertEquals(137_500_000L, EncoderChoice.resultBytes(video, EncoderChoice.ways(video, SmoothSize.BETTER, listOf(h264))))
    }

    @Test
    fun aChoiceThatThisVersionDoesNotKnowIsTheUsualOne() {
        assertEquals(SmoothSize.SMALLER, SmoothSize.of("SMALLER"))
        assertEquals(SmoothSize.SAME, SmoothSize.of(null))
        assertEquals(SmoothSize.SAME, SmoothSize.of("HUGE"))
    }

    @Test
    fun whatWouldBeSpoiledIsLeftAlone() {
        fun problem(video: StreamInfo, vararg others: StreamInfo) = SmoothCheck.problem(probe(video, *others), both)
        assertNull(problem(picture, StreamInfo(1, "audio", "dts"), StreamInfo(2, "subtitle", "mov_text")))
        assertNull(problem(picture.copy(fieldOrder = "progressive")))
        for ((video, word) in listOf(
            picture.copy(isDolbyVision = true) to "Dolby Vision",
            picture.copy(colorTransfer = "smpte2084", pixelFormat = "yuv420p10le") to "HDR",
            picture.copy(colorTransfer = "arib-std-b67") to "HDR",
            picture.copy(pixelFormat = "yuv420p10le") to "10 bit",
            picture.copy(isStereo3d = true) to "3D",
            picture.copy(fieldOrder = "tt") to "interlaced",
            picture.copy(width = 853) to "odd size (853 x 1080)"
        )) {
            assertTrue("$word: ${problem(video)}", problem(video)!!.contains(word))
        }
        assertTrue(problem(picture, StreamInfo(1, "audio", "pcm_bluray"))!!.contains("sound format"))
        assertTrue(problem(StreamInfo(0, "audio", "mp3"))!!.contains("only sound"))
        assertTrue(problem(picture.copy(disposition = mapOf("attached_pic" to 1)))!!.contains("only sound"))
        assertTrue(SmoothCheck.problem(probe(), emptyList())!!.contains("no encoder"))
        assertTrue(SmoothCheck.problem(probe(), listOf(encoder(SmoothCodec.H264) { _, _ -> false }))!!.contains("too large"))
    }

    @Test
    fun anAv1VideoNeedsAPhoneThatCanReadIt() {
        val av1 = probe(picture.copy(codecName = "av1"))
        fun decoder(fits: Boolean) = PhoneDecoder("av1", isSoftware = true) { _, _ -> fits }
        assertNull(SmoothCheck.problem(av1, both, decoder(fits = true)))
        assertTrue(SmoothCheck.problem(av1, both)!!.contains("this phone can't read that"))
        assertTrue(SmoothCheck.problem(av1, both, decoder(fits = false))!!.contains("too large for this phone to read"))
        assertTrue(SmoothCheck.problem(probe(picture.copy(codecName = "evc")), both)!!.contains("can't read (evc)"))
    }
}
