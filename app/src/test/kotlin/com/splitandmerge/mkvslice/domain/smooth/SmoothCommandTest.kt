package com.splitandmerge.mkvslice.domain.smooth

import com.splitandmerge.mkvslice.engine.StreamInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmoothCommandTest {

    private val video = StreamInfo(0, "video", "hevc", frameRate = 24000.0 / 1001, measuredFrameRate = 24000.0 / 1001)
    private val audio = StreamInfo(1, "audio", "ac3")
    private val text = StreamInfo(2, "subtitle", "mov_text")
    private val cover = StreamInfo(3, "video", "mjpeg", disposition = mapOf("attached_pic" to 1))

    private fun encode(
        streams: List<StreamInfo> = listOf(video, audio), decoder: String? = null
    ) = SmoothCommand.encodePicture("in.mp4", "p.ts", streams, SmoothCodec.HEVC, 4_000_000, decoder)

    private fun List<String>.after(name: String) = this[indexOf(name) + 1]

    @Test
    fun onlyThePictureIsEncoded() {
        val command = encode(listOf(audio.copy(index = 0), video.copy(index = 1)))
        assertEquals(1, command.count { it == "-map" })
        assertEquals("0:1", command.after("-map"))
        assertEquals("hevc_mediacodec", command.after("-c:v"))
        assertEquals("4000000", command.after("-b:v"))
        // Into an MKV file, Android's encoder can hang
        assertEquals("mpegts", command.after("-f"))
    }

    @Test
    fun aKeyframeComesEverySecond() {
        assertEquals("24", encode().after("-g"))
        assertFalse(encode().contains("-vf"))
    }

    @Test
    fun aWrongRateInTheFileDoesNotMoveTheKeyframesApart() {
        val command = encode(listOf(video.copy(frameRate = 30_000.0, measuredFrameRate = 24.0)))
        assertEquals("24", command.after("-g"))
        assertFalse(command.contains("-vf"))
    }

    @Test
    fun aRateThatCannotBeTrueIsNotToldToTheEncoder() {
        fun rates(stored: Double?, measured: Double?) = encode(listOf(video.copy(frameRate = stored, measuredFrameRate = measured)))
        listOf(rates(null, null), rates(24.0, 1000.0), rates(29.97, 120.0), rates(30_000.0, 90_000.0), rates(24.0, null)).forEach {
            assertEquals("30", it.after("-g"))
            assertEquals("setpts=PTS:strip_fps=1", it.after("-vf"))
        }
        assertEquals("60", rates(59.94, 60.0).after("-g"))
    }

    @Test
    fun aNamedDecoderBelongsToThePictureOfTheSource() {
        val command = encode(listOf(audio.copy(index = 0), video.copy(index = 1)), "libdav1d")
        assertEquals("libdav1d", command.after("-c:1"))
        assertTrue(command.indexOf("-c:1") < command.indexOf("-i"))
        assertFalse(encode().any { it.startsWith("-c:") && it != "-c:v" })
    }

    @Test
    fun aPartOfTheVideoCanBeEncodedForATrial() {
        val command = SmoothCommand.encodePicture(
            "in.mp4", "p.ts", listOf(video), SmoothCodec.HEVC, 4_000_000, part = SmoothCommand.Part(300.0, 10)
        )
        assertEquals("300.000", command.after("-ss"))
        assertEquals("10", command.after("-t"))
        assertTrue(command.indexOf("-t") < command.indexOf("-i"))
        assertFalse(command.contains("-copyts"))
        assertTrue(encode().contains("-copyts"))
    }

    @Test
    fun everyTrackKeepsItsLanguageAndName() {
        fun join(video: StreamInfo) = SmoothCommand.join("p.ts", "in.mkv", "out.mkv", listOf(video, audio))
        val named = join(video.copy(language = "jpn", title = "Main", disposition = mapOf("default" to 1)))
        assertTrue(named.windowed(2).containsAll(listOf(
            listOf("-metadata:s:v:0", "language=jpn"), listOf("-metadata:s:v:0", "title=Main"), listOf("-disposition:v:0", "default")
        )))
        val plain = join(video)
        assertFalse(plain.any { it.startsWith("-metadata") || it.startsWith("-disposition") })
        // With this for one track, FFmpeg leaves out the languages of all the others
        assertFalse((named + plain).any { it.startsWith("-map_metadata:") })
    }

    @Test
    fun picturesKeepTheirOwnTimes() {
        assertEquals("passthrough", encode().after("-fps_mode"))
        assertEquals("-1", encode().after("-enc_time_base"))
        assertEquals("0", encode().after("-bf"))
    }

    @Test
    fun thePictureIsReplacedAndTheRestIsCopied() {
        val streams = listOf(audio.copy(index = 0), video.copy(index = 1), text, cover)
        val join = SmoothCommand.join("p.ts", "in.mp4", "out.mkv", streams)
        val maps = join.indices.filter { join[it] == "-map" }.map { join[it + 1] }
        assertEquals(listOf("0:v:0", "1", "-1:d?", "-1:3", "-1:1"), maps)
        assertEquals("copy", join.after("-c"))
        assertEquals("1", join.after("-map_chapters"))
        assertEquals("subrip", join.after("-c:s:0"))
        assertFalse(join.contains("-c:v"))
        // The picture's times are those of the source, in both steps
        assertTrue(encode().contains("-copyts") && join.contains("-copyts"))
    }

    @Test
    fun aStretchedPictureKeepsItsShape() {
        fun shape(rotation: Int) = SmoothCommand.join(
            "p.ts", "in.mpg", "out.mkv", listOf(video.copy(displayAspect = "16:9", rotation = rotation), audio)
        ).after("-aspect:v:0")
        assertEquals("16:9", shape(0))
        // FFmpeg turns the picture for good
        assertEquals("9:16", shape(-90))
        assertFalse(SmoothCommand.join("p.ts", "in.mp4", "out.mkv", listOf(video, audio)).contains("-aspect:v:0"))
    }

    @Test
    fun aRecordingThatStartsHoursInStartsAtZero() {
        fun join(start: Double) =
            SmoothCommand.join("p.ts", "in.ts", "out.mkv", listOf(video.copy(startTime = start + 0.2), audio.copy(startTime = start)))
        assertEquals("-36000.500", join(36000.5).after("-output_ts_offset"))
        assertFalse(join(0.0).contains("-output_ts_offset"))
    }

    @Test
    fun theOtherTracksAreTriedWithoutThePicture() {
        val command = SmoothCommand.tryTheOtherTracks("in.mp4", "try.mkv", listOf(video, audio, text))
        assertEquals(listOf("0", "-0:v?", "-0:d?"), command.indices.filter { command[it] == "-map" }.map { command[it + 1] })
        assertEquals("copy", command.after("-c"))
        assertEquals("subrip", command.after("-c:s:0"))
        assertEquals("1", command.after("-t"))
    }

    @Test
    fun aCoverIsNotTheVideo() {
        assertEquals(1, SmoothCommand.mainVideo(listOf(cover.copy(index = 0), video.copy(index = 1))).index)
    }
}
