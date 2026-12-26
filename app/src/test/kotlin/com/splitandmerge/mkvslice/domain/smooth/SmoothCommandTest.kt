package com.splitandmerge.mkvslice.domain.smooth

import com.splitandmerge.mkvslice.engine.StreamInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmoothCommandTest {

    private val video = StreamInfo(0, "video", "hevc", frameRate = 24000.0 / 1001)
    private val audio = StreamInfo(1, "audio", "ac3")
    private val text = StreamInfo(2, "subtitle", "mov_text")
    private val cover = StreamInfo(3, "video", "mjpeg", disposition = mapOf("attached_pic" to 1))

    private fun build(
        streams: List<StreamInfo> = listOf(video, audio), decoder: String? = null, profile: String? = null
    ) = SmoothCommand.build("in.mp4", "out.mkv", streams, SmoothCodec.HEVC, 4_000_000, decoder, profile)

    private fun List<String>.after(name: String) = this[indexOf(name) + 1]

    @Test
    fun onlyThePictureIsEncoded() {
        val command = build()
        assertEquals("copy", command.after("-c"))
        assertEquals("hevc_mediacodec", command.after("-c:v"))
        assertEquals("4000000", command.after("-b:v"))
        assertTrue(command.indexOf("-c") < command.indexOf("-c:v"))
        assertFalse(command.contains("-c:a"))
    }

    @Test
    fun aKeyframeComesEverySecond() {
        assertEquals("24", build().after("-g"))
        assertEquals("30", build(listOf(video.copy(frameRate = null))).after("-g"))
    }

    @Test
    fun everyTrackIsKeptAndCoversAreNotEncoded() {
        val command = build(listOf(video, audio, text, cover))
        assertEquals("0", command.after("-map"))
        assertTrue(command.contains("-0:3"))
        assertEquals("subrip", command.after("-c:s:0"))
    }

    @Test
    fun thePhonesDecoderBelongsToTheSource() {
        val command = build(decoder = "hevc_mediacodec")
        assertEquals("hevc_mediacodec", command.after("-c:v:0"))
        assertTrue(command.indexOf("-c:v:0") < command.indexOf("-i"))
        assertFalse(build().contains("-c:v:0"))
    }

    @Test
    fun picturesKeepTheirOwnTimes() {
        assertEquals("passthrough", build().after("-fps_mode"))
        assertEquals("demux", build().after("-enc_time_base"))
        assertEquals("0", build().after("-bf"))
    }
}
