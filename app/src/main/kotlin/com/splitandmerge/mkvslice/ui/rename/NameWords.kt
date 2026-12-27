package com.splitandmerge.mkvslice.ui.rename

import com.splitandmerge.mkvslice.data.db.entity.CleanupPatternEntity
import com.splitandmerge.mkvslice.domain.rename.RenameDecision
import com.splitandmerge.mkvslice.domain.rename.RenameStatus
import com.splitandmerge.mkvslice.ui.cleanup.ruleTitle
import com.splitandmerge.mkvslice.ui.components.Tone

/** What a row of the preview says about its file. */
internal data class NameWords(
    /** The new name, or the one it can't get. */
    val title: String,
    val state: String,
    val tone: Tone,
    /** Why it stays as it is, or that a number was added. */
    val note: String = "",
    val needsALook: Boolean = false
)

internal fun wordsOf(row: RenameFileRowState): NameWords = when (row.decision) {
    RenameDecision.RENAME -> NameWords(
        row.targetName, "Will rename", Tone.MAIN,
        note = if (row.targetName != row.newBaseName + row.extension) "The name was taken, so a number is added" else ""
    )
    RenameDecision.NO_CHANGE -> NameWords(row.displayName, "No change", Tone.STRONG)
    RenameDecision.SKIP_COLLISION ->
        NameWords(row.newBaseName + row.extension, "Name taken", Tone.ERROR, "Another file has this name", needsALook = true)
    RenameDecision.EXCLUDED_INVALID -> NameWords(
        row.newBaseName + row.extension, "Invalid name", Tone.ERROR,
        if (row.newBaseName.isBlank()) "Nothing is left after cleanup" else "A file can't have this name",
        needsALook = true
    )
    RenameDecision.EXCLUDED_UNRENAMABLE ->
        NameWords(row.displayName, "Locked", Tone.STRONG, "This storage does not allow renaming", needsALook = true)
    RenameDecision.EXCLUDED_UNVERIFIABLE ->
        NameWords(row.displayName, "Can't check", Tone.STRONG, "The app can't see the folder of this file", needsALook = true)
}

internal fun willChange(files: List<RenameFileRowState>): Int = files.count { it.isChecked && it.decision == RenameDecision.RENAME }

/** "2 of 3 will change · 1 not ticked" */
internal fun countText(files: List<RenameFileRowState>): String {
    val unticked = files.count { !it.isChecked }
    return "${willChange(files)} of ${files.size} will change" + if (unticked > 0) " · $unticked not ticked" else ""
}

/** How a file ended when it wasn't renamed, or null when it was. */
internal fun problemOf(status: RenameStatus): String? = when (status) {
    is RenameStatus.Success -> null
    is RenameStatus.Failed -> "Failed: ${plain(status.reason)}"
    is RenameStatus.Skipped -> "Skipped: ${plain(status.reason)}"
    is RenameStatus.Excluded -> "Left out: ${plain(status.reason)}"
}

private fun plain(reason: String): String = when {
    reason.startsWith("Collision") -> "another file has this name"
    reason.startsWith("Invalid target") -> "a file can't have this name"
    reason.startsWith("Document does not support") -> "this storage does not allow renaming"
    reason.startsWith("Metadata") -> "the app can't see the folder of this file"
    reason.startsWith("Max retries exceeded / ") -> "no free name was found (${reason.removePrefix("Max retries exceeded / ")})"
    else -> reason
}

data class RegexStep(
    val label: String,
    val regex: String,
    val inputBefore: String,
    val outputAfter: String,
    val didModify: Boolean
)

/** What each ticked rule makes of the name, in their order. */
fun getRegexChainSteps(
    originalBase: String,
    patterns: List<CleanupPatternEntity>,
    selectedPatternIds: Set<String> = patterns.filter { it.enabled }.map { it.id }.toSet()
): List<RegexStep> {
    val steps = mutableListOf<RegexStep>()
    var current = originalBase
    for (rule in patterns.filter { it.id in selectedPatternIds }.sortedBy { it.orderIndex }) {
        val next = try {
            current.replace(Regex(rule.regex, RegexOption.IGNORE_CASE), rule.replacement)
        } catch (e: Exception) {
            continue // A rule that isn't a valid pattern does nothing
        }
        steps.add(RegexStep(ruleTitle(rule), rule.regex, current, next, current != next))
        current = next
    }
    return steps
}
