package com.splitandmerge.mkvslice.ui.splitconfig

import com.splitandmerge.mkvslice.domain.tracks.TrackOption
import org.junit.Assert.assertEquals
import org.junit.Test

class KeptTracksTextTest {

    private val audio = listOf(TrackOption(1, true, "Telugu", ""), TrackOption(2, true, "English", ""))
    private val subtitle = TrackOption(3, false, "English", "")

    @Test
    fun `says which tracks go into the parts`() {
        assertEquals("All tracks are kept", keptTracksText(audio + subtitle, emptySet()))
        assertEquals("Kept: 1 of 2 audio, 0 of 1 subtitles", keptTracksText(audio + subtitle, setOf(1, 3)))
        assertEquals("Kept: 1 of 2 audio", keptTracksText(audio, setOf(2)))
    }
}
