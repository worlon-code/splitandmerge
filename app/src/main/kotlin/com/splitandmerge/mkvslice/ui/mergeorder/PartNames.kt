package com.splitandmerge.mkvslice.ui.mergeorder

import com.splitandmerge.mkvslice.ui.filedetails.clock
import com.splitandmerge.mkvslice.util.format.formatFileSize

// "part001" as this app writes it, and "Part 2" as others do
private val PART_WORD = Regex("part[\\s._-]*\\d+", RegexOption.IGNORE_CASE)

/** Where a file's name says which part it is. */
internal fun partWordIn(name: String): IntRange? = PART_WORD.findAll(name).lastOrNull()?.range

/** Leaves out the middle of a long name, because parts of one video differ only at the end. */
internal fun shortMiddle(name: String, max: Int = 60): String {
    if (name.length <= max) return name
    val end = max / 2
    return name.take(max - end - 1).trimEnd() + "…" + name.takeLast(end).trimStart()
}

internal fun partFacts(part: MergePart): String = listOfNotNull(
    formatFileSize(part.sizeBytes),
    part.durationSec.takeIf { it > 0 }?.let(::clock)
).joinToString(" · ")

/** "3 parts · 45:36 · 2.1 GB" */
internal fun totalText(parts: List<MergePart>): String = listOfNotNull(
    if (parts.size == 1) "1 part" else "${parts.size} parts",
    lengthOf(parts)?.let(::clock),
    formatFileSize(parts.sumOf { it.sizeBytes })
).joinToString(" · ")

/** Exact-byte parts don't tell their length. */
internal fun lengthOf(parts: List<MergePart>): Double? =
    parts.sumOf { it.durationSec }.takeIf { it > 0 && parts.all { part -> part.durationSec > 0 } }

/** "2 audio · 2 subtitle". Null when the parts don't tell. */
internal fun tracksText(parts: List<MergePart>): String? {
    val first = parts.firstOrNull { it.audioTracks != null } ?: return null
    return "${first.audioTracks} audio · ${first.subtitleTracks ?: 0} subtitle"
}

/** What is wrong, in a few plain words, for the title above the check's own words. */
internal fun problemTitle(reason: String?, isExact: Boolean): String {
    if (!isExact) return wrongPartIn(reason)?.let { "Part $it doesn't match" } ?: "These parts can't be joined"
    val text = reason.orEmpty()
    return when {
        "last part" in text -> "The last part is missing"
        "missing" in text -> "A part is missing"
        "duplicate" in text -> "A part is here twice"
        "mixed" in text -> "Exact-byte parts and ordinary videos can't be joined"
        "unrecognized" in text -> "One file is no exact-byte part"
        "sessions" in text -> "These parts come from different splits"
        "truncated" in text -> "A part is damaged or not complete"
        "version" in text -> "These parts were made by a newer version of the app"
        else -> "These parts can't be joined"
    }
}

/** The check compares every part with the first, and its words end with the one that is different. */
internal fun wrongPartIn(reason: String?): Int? =
    reason?.let { text -> Regex("Part (\\d+)").findAll(text).lastOrNull()?.groupValues?.get(1)?.toIntOrNull() }?.takeIf { it > 1 }
