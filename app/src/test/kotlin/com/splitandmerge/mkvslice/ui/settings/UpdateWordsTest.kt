package com.splitandmerge.mkvslice.ui.settings

import com.splitandmerge.mkvslice.data.update.UpdateState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateWordsTest {

    private fun words(update: UpdateState) = updateWords(update, "0.0.18").let { it.title to it.text }

    @Test
    fun eachStateSaysWhatHappens() {
        assertEquals("Version 0.0.18" to "You are up to date.", words(UpdateState.UpToDate))
        assertEquals(
            "Version 0.1.0 is ready" to "2.0 MB",
            words(UpdateState.Available(1, "0.1.0", emptyList(), "", "", 2L * 1024 * 1024))
        )
        assertEquals("Downloading · 42%", words(UpdateState.Downloading(0.42f)).first)
        assertEquals("That did not work" to "No internet", words(UpdateState.Error("No internet")))
    }

    @Test
    fun nothingCanBePressedWhileItWorks() {
        assertTrue(UpdateState.Verifying.isBusy)
        assertTrue(UpdateState.Downloading(0f).isBusy)
        assertFalse(UpdateState.ReadyToInstall.isBusy)
    }
}
