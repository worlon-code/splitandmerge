package com.splitandmerge.mkvslice.util.format

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SizeInputTest {

    @Test
    fun readsWhatPeopleType() {
        assertEquals(1.5f, parseSizeInput("1.5"))
        assertEquals(1.5f, parseSizeInput(" 1,5 "))
        assertEquals(2f, parseSizeInput("2."))
        assertEquals(0.5f, parseSizeInput(".5"))
    }

    @Test
    fun refusesWhatIsNoSize() {
        for (text in listOf("", ".", "0", "0.0", "-1", "abc", "1.2.3", "1e5", "NaN", "9".repeat(60))) {
            assertNull(text, parseSizeInput(text))
        }
    }

    @Test
    fun showsAWholeNumberWithoutDecimals() {
        assertEquals("9", sizeInputText(9f))
        assertEquals("1.5", sizeInputText(1.5f))
        assertEquals("", sizeInputText(0f))
    }
}
