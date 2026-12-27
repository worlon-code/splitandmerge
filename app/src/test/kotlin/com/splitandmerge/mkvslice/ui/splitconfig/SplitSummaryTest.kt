package com.splitandmerge.mkvslice.ui.splitconfig

import com.splitandmerge.mkvslice.domain.model.SplitMode
import com.splitandmerge.mkvslice.domain.tracks.TrackOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SplitSummaryTest {
    @Test
    fun `a video that fits in one part is not said to be split`() {
        assertEquals("1 part, the whole video", splitTitle(1, 2.1f))
        assertEquals("The video isn't split. Pick a smaller size or more parts to split it.", splitHint(1, isByteExact = false))
        assertEquals("1 file", filesText(1))
        assertEquals("Start split · 1 part", startSplitText(1, isGuess = true))
    }

    @Test
    fun `several parts are counted with their size`() {
        assertEquals("3 parts · about 1.50 GB each", splitTitle(3, 1.5f))
        assertEquals("3 files", filesText(3))
        assertEquals("Start split · 3 parts", startSplitText(3, isGuess = false))
    }

    @Test
    fun `with a size limit the number is a guess, and is called one`() {
        assertEquals("About 13 parts · 1.50 GB each", splitTitle(13, 1.5f, isGuess = true))
        assertEquals("About 13 files", filesText(13, isGuess = true))
        assertEquals("1 file", filesText(1, isGuess = true))
        assertEquals("Start split · about 13 parts", startSplitText(13, isGuess = true))
    }

    @Test
    fun `settings that can't work say why`() {
        assertEquals("These are too many parts. At most 65535 are possible.", splitHint(65536, isByteExact = true))
        assertEquals("Fill in the settings to see the parts.", splitHint(0, isByteExact = false))
        assertEquals("Start split", startSplitText(0, isGuess = false))
        assertNull(missingText(emptyList()))
        assertEquals("Choose a folder", missingText(listOf("choose a folder")))
        assertEquals("Enter a size, enter a name and choose a folder", missingText(listOf("enter a size", "enter a name", "choose a folder")))
    }

    @Test
    fun `many parts are cut short in the preview`() {
        assertEquals(listOf(1, 2, 3), partNumbers(3))
        assertEquals((1..8).toList(), partNumbers(8))
        assertEquals(listOf(1, 2, 3, 4, 5, 6, null, 50), partNumbers(50))
    }

    @Test
    fun `the last look before the start has every choice`() {
        val state = SplitConfigState(
            baseName = "Film", mode = SplitMode.BOTH, partsCount = 3, sizeCapGb = 9f, predictedPartCount = 3, predictedPartSizeGb = 1.5f,
            tracks = listOf(TrackOption(1, true, "English", "AAC"), TrackOption(2, true, "Hindi", "AAC"), TrackOption(3, false, "English", "Text")),
            leftOut = setOf(2)
        )
        val rows = reviewRows(state).toMap()
        assertEquals("Film", rows["Name"])
        assertEquals("Into 3 parts or more, at most 9 GB each", rows["How"])
        assertEquals("About 3 files", rows["Result"])
        assertEquals("About 1.50 GB", rows["Each part"])
        assertEquals("1 of 2 kept", rows["Audio"])
        assertEquals("Kept", rows["Subtitles"])

        val exact = reviewRows(state.copy(isByteSplit = true, mode = SplitMode.SIZE_CAP_ONLY, byteSizeCapInput = "700", byteSplitSizeUnit = SizeUnit.MB)).toMap()
        assertEquals("Exact byte copy", exact["Kind"])
        assertEquals("By size, at most 700 MB each", exact["How"])
        assertEquals("All 2 kept", exact["Audio"])
        assertTrue("Kind" !in rows)
    }
}
