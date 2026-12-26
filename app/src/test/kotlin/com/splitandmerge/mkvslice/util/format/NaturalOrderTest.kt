package com.splitandmerge.mkvslice.util.format

import org.junit.Assert.assertEquals
import org.junit.Test

class NaturalOrderTest {

    @Test
    fun part2ComesBeforePart10() {
        val names = listOf("Film_part10.mkv", "Film_part2.mkv", "film_part1.mkv", "Film_part003.mkv")
        assertEquals(
            listOf("film_part1.mkv", "Film_part2.mkv", "Film_part003.mkv", "Film_part10.mkv"),
            names.sortedWith(naturalOrder)
        )
    }

    @Test
    fun hugeNumbersAndEmptyNamesDoNotBreakIt() {
        val huge = "1" + "0".repeat(40)
        assertEquals(listOf("", "9", huge), listOf(huge, "9", "").sortedWith(naturalOrder))
    }
}
