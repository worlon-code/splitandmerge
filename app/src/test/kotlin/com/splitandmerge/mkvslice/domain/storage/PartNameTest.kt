package com.splitandmerge.mkvslice.domain.storage

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class PartNameTest {

    private val before = Locale.getDefault()

    @After
    fun tearDown() = Locale.setDefault(before)

    @Test
    fun `part names use the digits 0 to 9 in every phone language`() {
        for (language in listOf("en-US", "mr-IN", "bn-IN", "ar-EG")) {
            Locale.setDefault(Locale.forLanguageTag(language))
            assertEquals("Film.part001.mkv", PartName.of("Film", 1))
            assertEquals("Film.part_07_12.mkv", PartName.ofBytePart("Film", 7, 12, digits = 2))
        }
    }
}
