package com.splitandmerge.mkvslice.domain.tracks

import com.splitandmerge.mkvslice.engine.StreamInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleTracksTest {

    private fun subtitle(codec: String) = StreamInfo(1, "subtitle", codec)

    @Test
    fun `formats that Matroska holds, and MP4 text, are accepted`() {
        SubtitleTracks.requireSupported(
            listOf("subrip", "ass", "hdmv_pgs_subtitle", "dvd_subtitle", "webvtt", "mov_text").map(::subtitle)
        )
    }

    @Test
    fun `another format stops the job before it starts and points to byte split`() {
        val error = assertThrows(UnsupportedSubtitleException::class.java) {
            SubtitleTracks.requireSupported(listOf(subtitle("subrip"), subtitle("eia_608")))
        }
        assertTrue(error.message!!.contains("eia_608"))
        assertTrue(error.message!!.contains("Byte split"))
    }

    @Test
    fun `only MP4 text is converted, counted among the subtitles alone`() {
        val streams = listOf(StreamInfo(0, "video", "h264"), subtitle("ass"), subtitle("mov_text"))
        assertEquals(listOf("-c:s:1", "subrip"), SubtitleTracks.conversionArguments(streams))
    }
}
