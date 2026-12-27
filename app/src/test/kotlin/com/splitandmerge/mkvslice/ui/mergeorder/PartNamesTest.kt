package com.splitandmerge.mkvslice.ui.mergeorder

import com.splitandmerge.mkvslice.ui.mergeconfig.withoutPartNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PartNamesTest {

    @Test
    fun `the word that says which part it is is found`() {
        val name = "Show.S01E01.part001.mkv"
        assertEquals("part001", name.substring(partWordIn(name)!!))
        assertEquals("Part 2", "Film Part 2.mkv".let { it.substring(partWordIn(it)!!) })
        assertNull(partWordIn("Film.mkv"))
    }

    @Test
    fun `a long name keeps its start and its end`() {
        assertEquals("Film.mkv", shortMiddle("Film.mkv"))
        val short = shortMiddle("A".repeat(80) + ".part003.mkv")
        assertTrue(short, short.startsWith("AAA") && short.endsWith(".part003.mkv") && short.length <= 60)
    }

    @Test
    fun `the totals leave out a length that isn't known`() {
        val film = MergePart("1", 0, "a.mkv", "a", 1_000_000, 60.0, audioTracks = 2, subtitleTracks = 1)
        val exact = film.copy(id = "2", durationSec = 0.0, audioTracks = null, subtitleTracks = null)
        assertTrue(totalText(listOf(film, film)).startsWith("2 parts · "))
        assertEquals(120.0, lengthOf(listOf(film, film))!!, 0.0)
        assertNull(lengthOf(listOf(film, exact)))
        assertEquals("2 audio · 1 subtitle", tracksText(listOf(film)))
        assertNull(tracksText(listOf(exact)))
    }

    @Test
    fun `what is wrong is said in plain words`() {
        assertEquals("Part 3 doesn't match", problemTitle("Stream 0 codec mismatch. Part 1 uses 'hevc', Part 3 uses 'h264'.", isExact = false))
        assertEquals("These parts can't be joined", problemTitle(null, isExact = false))
        assertEquals("The last part is missing", problemTitle("cannot reconstruct — last part missing", isExact = true))
        assertEquals("A part is missing", problemTitle("missing part(s)", isExact = true))
        assertEquals("A part is here twice", problemTitle("duplicate part", isExact = true))
        assertEquals("A part is damaged or not complete", problemTitle("truncated / corrupt part", isExact = true))
    }

    @Test
    fun `the new video is not called after its first part`() {
        assertEquals("Show.S01E01.mkv", withoutPartNumber("Show.S01E01.part001.mkv"))
        assertEquals("Dune Part 2.mkv", withoutPartNumber("Dune Part 2.mkv"))
        assertEquals("Film.mkv", withoutPartNumber("Film.mkv"))
    }
}
