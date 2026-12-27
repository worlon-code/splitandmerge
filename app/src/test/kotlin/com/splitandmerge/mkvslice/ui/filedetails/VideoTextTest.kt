package com.splitandmerge.mkvslice.ui.filedetails

import com.splitandmerge.mkvslice.engine.FormatInfo
import com.splitandmerge.mkvslice.engine.ProbeResult
import com.splitandmerge.mkvslice.engine.StreamInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoTextTest {
    private val cover = StreamInfo(5, "video", "mjpeg", width = 600, height = 900, disposition = mapOf("attached_pic" to 1))

    private fun video(size: Long, seconds: Double, vararg streams: StreamInfo) =
        ProbeResult(FormatInfo("film.mkv", streams.size, "matroska", seconds, size, 1000L), streams.toList())

    @Test
    fun `the line about a video has its size, length, picture and tracks`() {
        val line = videoLine(
            video(
                2L shl 30, 7864.0, cover,
                StreamInfo(0, "video", "hevc", width = 1920, height = 800),
                StreamInfo(1, "audio", "eac3"), StreamInfo(2, "audio", "aac"), StreamInfo(3, "subtitle", "subrip")
            )
        )
        assertTrue(line, line.endsWith(" · 2:11:04 · 1080p HEVC · 2 audio · 1 subtitle"))
        assertEquals("1 audio", videoLine(video(0, 0.0, StreamInfo(0, "audio", "aac"))))
    }

    @Test
    fun `lengths, heights and file types are said in short words`() {
        assertEquals(listOf("0:07", "1:05", "1:00:00"), listOf(7.9, 65.0, 3600.0).map(::clock))
        assertEquals(
            listOf("4K", "4K", "1440p", "1080p", "1080p", "720p", "480p"),
            listOf(3840 to 2160, 2160 to 3840, 2560 to 1440, 1920 to 1080, 1440 to 1080, 1280 to 534, 720 to 480)
                .map { (w, h) -> heightName(w, h) }
        )
        assertNull(heightName(null, 1080))
        assertEquals("MKV", containerWord("matroska,webm", "film.mkv"))
        assertEquals("WebM", containerWord("matroska,webm", "film.webm"))
        assertEquals("MP4", containerWord("mov,mp4,m4a,3gp,3g2,mj2", "film.mp4"))
        assertEquals("AVI", containerWord("avi", "film.avi"))
    }

    @Test
    fun `every track keeps its number, codec, channels, profile and flags`() {
        val audio = trackOf(
            StreamInfo(2, "audio", "eac3", channels = 6, language = "eng", title = "Commentary", profile = "LC", disposition = mapOf("default" to 1))
        )
        assertEquals("English · Commentary", audio.name)
        assertTrue(audio.details, audio.details.startsWith("E-AC3 · ") && audio.details.endsWith(" · LC · track 2"))
        assertTrue(audio.isDefault && !audio.isForced)

        val subtitle = trackOf(StreamInfo(4, "subtitle", "hdmv_pgs_subtitle", language = "und", disposition = mapOf("forced" to 1)))
        assertEquals("Unknown language", subtitle.name)
        assertEquals("Pictures (PGS) · track 4", subtitle.details)
        assertTrue(subtitle.isForced)

        assertEquals("H.264 · 1920×1080", trackOf(StreamInfo(0, "video", "h264", width = 1920, height = 1080)).name)
        assertEquals("Cover picture", trackOf(cover).name)
    }
}
