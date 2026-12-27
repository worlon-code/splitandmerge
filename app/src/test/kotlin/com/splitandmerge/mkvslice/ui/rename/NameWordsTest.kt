package com.splitandmerge.mkvslice.ui.rename

import com.splitandmerge.mkvslice.data.db.entity.CleanupPatternEntity
import com.splitandmerge.mkvslice.domain.rename.RenameDecision
import com.splitandmerge.mkvslice.domain.rename.RenameStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NameWordsTest {

    private fun row(decision: RenameDecision, name: String = "Film (2021)", target: String = "Film (2021).mkv", isChecked: Boolean = true) = RenameFileRowState(
        id = name, uri = "uri", displayName = "Film.2021.1080p.mkv", sizeBytes = 1L, parentKey = "p", parentKnown = true, supportsRename = true,
        existingNamesInParent = emptyList(), isChecked = isChecked, originalBaseName = "Film.2021.1080p", extension = ".mkv",
        newBaseName = name, decision = decision, targetName = target
    )

    private fun rule(order: Int, regex: String, replacement: String, label: String = "") =
        CleanupPatternEntity("$order", regex, replacement, enabled = true, isBuiltIn = false, orderIndex = order, label = label, createdAt = 0L)

    @Test
    fun `a file that gets its new name says so, and tells when a number is added`() {
        val plain = wordsOf(row(RenameDecision.RENAME))
        assertEquals("Film (2021).mkv", plain.title)
        assertEquals("", plain.note)
        assertEquals("The name was taken, so a number is added", wordsOf(row(RenameDecision.RENAME, target = "Film (2021) (1).mkv")).note)
    }

    @Test
    fun `a file that keeps its name says why`() {
        assertEquals("No change", wordsOf(row(RenameDecision.NO_CHANGE)).state)
        val taken = wordsOf(row(RenameDecision.SKIP_COLLISION, target = "Film.2021.1080p.mkv"))
        assertEquals("Film (2021).mkv", taken.title)
        assertEquals("Name taken", taken.state)
        assertTrue(taken.needsALook)
        assertEquals("Nothing is left after cleanup", wordsOf(row(RenameDecision.EXCLUDED_INVALID, name = "")).note)
        assertEquals("A file can't have this name", wordsOf(row(RenameDecision.EXCLUDED_INVALID, name = "a?b")).note)
        assertEquals("Locked", wordsOf(row(RenameDecision.EXCLUDED_UNRENAMABLE)).state)
        assertEquals("Can't check", wordsOf(row(RenameDecision.EXCLUDED_UNVERIFIABLE)).state)
    }

    @Test
    fun `the count leaves out what isn't ticked`() {
        val files = listOf(row(RenameDecision.RENAME), row(RenameDecision.NO_CHANGE), row(RenameDecision.NO_CHANGE, isChecked = false))
        assertEquals("1 of 3 will change · 1 not ticked", countText(files))
        assertEquals("1 of 2 will change", countText(files.take(2)))
    }

    @Test
    fun `the result says in plain words what went wrong`() {
        assertNull(problemOf(RenameStatus.Success))
        assertEquals("Skipped: another file has this name", problemOf(RenameStatus.Skipped("Collision detected in preview")))
        assertEquals("Left out: this storage does not allow renaming", problemOf(RenameStatus.Excluded("Document does not support rename (TOCTOU)")))
        assertEquals("Failed: no free name was found (busy)", problemOf(RenameStatus.Failed("Max retries exceeded / busy")))
        assertEquals("Failed: The name did not change", problemOf(RenameStatus.Failed("The name did not change")))
    }

    @Test
    fun `the steps follow the ticked rules in their order and skip a broken one`() {
        val rules = listOf(rule(3, "\\.", " "), rule(1, "\\.1080p", "", "Resolution"), rule(2, "(", ""), rule(4, "2021", "2022"))
        val steps = getRegexChainSteps("Film.2021.1080p", rules, setOf("1", "2", "3"))
        assertEquals(listOf("Resolution", "\\."), steps.map { it.label })
        assertEquals("Film 2021", steps.last().outputAfter)
        assertTrue(steps.all { it.didModify })
        assertFalse(getRegexChainSteps("Film", rules, setOf("1")).single().didModify)
    }
}
