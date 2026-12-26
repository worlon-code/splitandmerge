package com.splitandmerge.mkvslice.domain.storage

import com.splitandmerge.mkvslice.domain.storage.FileAccess.Kept
import com.splitandmerge.mkvslice.domain.storage.FileAccess.notNeeded
import org.junit.Assert.assertEquals
import org.junit.Test

class FileAccessTest {

    private fun file(n: Int) = Kept("file$n", isFolder = false, since = n.toLong())
    private val folder = Kept("folder", isFolder = true, since = 0)

    @Test
    fun `nothing is given back while there is room`() {
        assertEquals(emptyList<String>(), notNeeded(listOf(folder) + (1..9).map(::file), emptySet(), room = 10, newest = 2))
    }

    @Test
    fun `the oldest files go first, and the folder stays`() {
        val kept = (1..12).map(::file).shuffled() + folder
        assertEquals(listOf("file1", "file2", "file3"), notNeeded(kept, emptySet(), room = 10, newest = 2))
    }

    @Test
    fun `a file that a job may still read stays`() {
        val kept = listOf(folder) + (1..12).map(::file)
        assertEquals(listOf("file2", "file4", "file5"), notNeeded(kept, setOf("file1", "file3"), room = 10, newest = 2))
    }

    @Test
    fun `the newest files stay, even when there are too many`() {
        val kept = listOf(folder) + (1..12).map(::file)
        assertEquals((1..4).map { "file$it" }, notNeeded(kept, emptySet(), room = 1, newest = 8))
    }
}
