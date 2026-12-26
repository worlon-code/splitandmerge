package com.splitandmerge.mkvslice.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class FinishedPartsTextTest {

    @Test
    fun itSaysWhatIsLeftToDo() {
        assertEquals("3 of 5 parts are finished. Resume makes only the rest.", finishedPartsText(3, 5))
        assertEquals("All 5 parts are finished. Only the last step is missing.", finishedPartsText(5, 5))
        assertEquals("1 finished part is kept.", finishedPartsText(1, null))
        assertEquals("2 finished parts are kept.", finishedPartsText(2, null))
    }
}
