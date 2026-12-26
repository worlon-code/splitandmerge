package com.splitandmerge.mkvslice.domain.tracks

import com.splitandmerge.mkvslice.engine.StreamInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrackChoiceTest {

    private val film = listOf(
        StreamInfo(0, "video", "hevc"),
        StreamInfo(1, "audio", "eac3", channels = 6, language = "tel", title = "Telugu", disposition = mapOf("default" to 1)),
        StreamInfo(2, "audio", "aac", channels = 2, language = "eng", title = "Commentary"),
        StreamInfo(3, "subtitle", "subrip", language = "eng", disposition = mapOf("forced" to 1)),
        StreamInfo(4, "subtitle", "hdmv_pgs_subtitle", language = "ger"),
        StreamInfo(5, "subtitle", "ass"),
        StreamInfo(6, "attachment", "ttf"),
        StreamInfo(7, "video", "mjpeg", disposition = mapOf("attached_pic" to 1))
    )

    @Test
    fun `sound and subtitles can be chosen, by names that people know`() {
        val options = TrackChoice.options(film)
        assertEquals(listOf(1, 2, 3, 4, 5), options.map { it.index })
        assertEquals(
            listOf("Telugu", "English · Commentary", "English", "German", "Subtitle 3"), options.map { it.name }
        )
        assertEquals(
            listOf("E-AC3, 5.1, default", "AAC, stereo", "Text, forced", "Pictures", "Styled text"),
            options.map { it.details }
        )
    }

    @Test
    fun `the choice is saved with the job and read back`() {
        assertNull(TrackChoice.save(emptySet()))
        assertEquals("2,4", TrackChoice.save(setOf(4, 2)))
        assertEquals(setOf(2, 4), TrackChoice.leftOut("2,4", film))
        assertEquals(emptySet<Int>(), TrackChoice.leftOut(null, film))
    }

    @Test
    fun `the picture is never left out, and tracks that aren't there don't matter`() {
        assertEquals(setOf(1), TrackChoice.leftOut("0,1,6,7,30", film))
    }
}
