package com.splitandmerge.mkvslice.util.log

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class JobErrorMessageTest {
    @Test
    fun `a full disk is explained in plain words, also when another error wraps it`() {
        val error = RuntimeException("copy failed", IOException("write failed: ENOSPC (No space left on device)"))
        assertTrue(jobErrorMessage(error, "Merge failed").startsWith("Insufficient storage"))
    }

    @Test
    fun `file addresses are left out`() {
        val message = jobErrorMessage(IOException("Cannot read content://provider/secret.mkv"), "Merge failed")
        assertTrue(message.startsWith("Cannot read"))
        assertFalse(message.contains("secret"))
    }

    @Test
    fun `an error without words gets the fallback`() {
        assertEquals("Merge failed", jobErrorMessage(IOException(), "Merge failed"))
    }
}
