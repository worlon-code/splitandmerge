package com.splitandmerge.mkvslice.ui.cleanup

import com.splitandmerge.mkvslice.data.db.entity.CleanupPatternEntity
import com.splitandmerge.mkvslice.domain.cleanup.DEFAULT_CLEANUP_PATTERNS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleWordsTest {

    private fun rule(regex: String, replacement: String = "", label: String = "Mine", isOn: Boolean = true) =
        CleanupPatternEntity(
            id = "own$regex", label = label, regex = regex, replacement = replacement,
            enabled = isOn, isBuiltIn = false, orderIndex = 1, createdAt = 0L
        )

    @Test
    fun everyShippedRuleHasPlainWords() = DEFAULT_CLEANUP_PATTERNS.forEach {
        assertTrue(it.id, ruleTitle(it).isNotEmpty() && ruleTitle(it) != it.regex)
        assertTrue(it.id, ruleHint(it) != patternText(it))
    }

    @Test
    fun aChangedRuleShowsWhatTheUserWrote() {
        val shipped = DEFAULT_CLEANUP_PATTERNS.first { it.id == "resolution" }
        assertEquals("My sizes", ruleTitle(shipped.copy(label = "My sizes")))
        assertEquals("480p", ruleHint(shipped.copy(regex = "480p")))
        assertEquals("a → \"b\"", patternText(rule("a", "b")))
    }

    @Test
    fun aBrokenPatternIsExplained() {
        assertNull(patternError("a+"))
        assertNotNull(patternError("(a"))
    }

    @Test
    fun stepsHoldOnlyWhatChanged() {
        val steps = nameSteps("One.2160P.mkv", listOf(rule("2160p", label = "Size"), rule("nothing"), rule("\\.", " ", "Dots")))
        assertEquals(listOf("One.2160P.mkv", "One.2160P", "One.", "One ", "One"), steps.map { it.name })
        assertEquals(listOf("Start", "Ending set aside", "Size", "Dots", "Spaces at the ends removed"), steps.map { it.what })
    }

    @Test
    fun aRuleThatIsOffFindsNothing() = assertTrue(matchedRules("One 1080p.mkv", listOf(rule("1080p", isOn = false))).isEmpty())

    @Test
    fun theFoundPartIsMarkedInTheName() {
        val rules = listOf(rule("1080p"), rule("(broken"), rule("One", "Two"))
        assertEquals(listOf(4..8), removedRanges("One 1080P.mkv", rules))
    }

    @Test
    fun theEndingStays() {
        assertEquals("One.mkv", withEnding("One", "One.1080p.mkv"))
        assertEquals("", withEnding("", "1080p.mkv"))
    }
}
