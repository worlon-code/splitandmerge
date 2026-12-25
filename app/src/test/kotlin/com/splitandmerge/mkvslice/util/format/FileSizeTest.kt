package com.splitandmerge.mkvslice.util.format

import org.junit.Assert.assertEquals
import org.junit.Test

class FileSizeTest {
    @Test
    fun `each size is shown in a unit that says something`() {
        assertEquals("0 bytes", formatFileSize(0))
        assertEquals("900 bytes", formatFileSize(900))
        assertEquals("12 KB", formatFileSize(12L * 1024))
        assertEquals("1.5 MB", formatFileSize(1536L * 1024))
        assertEquals("2.10 GB", formatFileSize((2.1 * 1024 * 1024 * 1024).toLong()))
    }
}
