package com.splitandmerge.mkvslice.domain.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SafeNameTest {

    @Test
    fun `an ordinary name stays as it is`() {
        listOf("My Show S01E01", "Mr. & Mrs. Smith (2005)", "బాహుబలి", "Amélie [1080p]").forEach {
            assertEquals(it, SafeName.of(it, "Video"))
        }
    }

    @Test
    fun `characters that Android replaces are replaced before the job starts`() {
        assertEquals("AC_DC_ Live_", SafeName.of("AC/DC: Live?", "Video"))
        assertEquals("one_two", SafeName.of("one\ntwo", "Video"))
    }

    @Test
    fun `a name never hides the folder and never is empty`() {
        assertEquals("And Justice for All", SafeName.of("...And Justice for All.", "Video"))
        assertEquals("Video", SafeName.of(" . ", "Video"))
        assertEquals("Video", SafeName.of("", "Video"))
    }

    @Test
    fun `the longest names of the app still fit after a long title`() {
        // 255 bytes is the most that Android takes, and a source file can use all of them
        listOf("a".repeat(251), "తెలుగు ".repeat(13), "😀".repeat(62), "e\u0301".repeat(84)).forEach { title ->
            val base = SafeName.of(title, "Video")

            assertTrue(title.startsWith(base))
            assertTrue(base.toByteArray().size in 180..SafeName.MAX_BYTES)
            val longest = PartName.ofBytePart("$base (999)", 1000, 1000, 4) + ".tmp"
            assertTrue(longest.toByteArray().size <= 255)
        }
    }

    @Test
    fun `a long name is cut between two letters`() {
        // An e with its accent as a character of its own: the accent never goes missing
        assertTrue(SafeName.of("e\u0301".repeat(84), "Video").endsWith("e\u0301"))
        assertTrue(SafeName.of("😀".repeat(62), "Video").endsWith("😀"))
    }
}
