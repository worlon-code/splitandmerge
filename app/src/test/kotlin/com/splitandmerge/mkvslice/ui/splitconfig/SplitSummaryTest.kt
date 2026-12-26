package com.splitandmerge.mkvslice.ui.splitconfig

import org.junit.Assert.assertEquals
import org.junit.Test

class SplitSummaryTest {
    @Test
    fun `a video that fits in one part is not said to be split`() {
        assertEquals(
            "This gives one part with the whole video in it. To split the video, pick a smaller size or more parts.",
            splitSummary(1, 2.1f, isValid = true)
        )
        assertEquals("1 file", filesText(1))
    }

    @Test
    fun `several parts are counted with their size`() {
        assertEquals(
            "This will split the video into 3 parts, with each part averaging approximately 1.50 GB.",
            splitSummary(3, 1.5f, isValid = true)
        )
        assertEquals("3 files", filesText(3))
    }

    @Test
    fun `with a size limit the number is a guess, and is called one`() {
        assertEquals(
            "This will split the video into about 13 parts, with each part averaging approximately 1.50 GB.",
            splitSummary(13, 1.5f, isValid = true, isGuess = true)
        )
        assertEquals("About 13 files", filesText(13, isGuess = true))
        assertEquals("1 file", filesText(1, isGuess = true))
    }

    @Test
    fun `settings that can't work say why`() {
        assertEquals("This makes too many parts. At most 65535 are possible.", splitSummary(65536, 0f, isValid = false))
        assertEquals("Invalid or incomplete split configuration.", splitSummary(0, 0f, isValid = false))
    }
}
