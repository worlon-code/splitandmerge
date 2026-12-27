package com.splitandmerge.mkvslice.ui.splitconfig

import com.splitandmerge.mkvslice.domain.transport.TransportSplitter
import com.splitandmerge.mkvslice.util.format.formatSizeGb

// The words for what the chosen settings will do

/** [isGuess] means that there can be a part more or less. */
internal fun splitTitle(parts: Int, partSizeGb: Float, isGuess: Boolean = false): String = when {
    parts <= 0 -> "No parts yet"
    parts == 1 -> "1 part, the whole video"
    isGuess -> "About $parts parts · ${formatSizeGb(partSizeGb)} each"
    else -> "$parts parts · about ${formatSizeGb(partSizeGb)} each"
}

internal fun splitHint(parts: Int, isByteExact: Boolean): String = when {
    parts > TransportSplitter.MAX_PARTS -> "These are too many parts. At most ${TransportSplitter.MAX_PARTS} are possible."
    parts <= 0 -> "Fill in the settings to see the parts."
    parts == 1 -> "The video isn't split. Pick a smaller size or more parts to split it."
    isByteExact -> "All tracks are in the parts. Nothing is changed."
    else -> "Cuts are made at the nearest keyframe, so parts can differ a little. Nothing is re-encoded."
}

/** What is on the button that starts the split. */
internal fun startSplitText(parts: Int, isGuess: Boolean): String = when {
    parts <= 0 -> "Start split"
    parts == 1 -> "Start split · 1 part"
    else -> "Start split · ${if (isGuess) "about " else ""}$parts parts"
}

internal fun filesText(count: Int, isGuess: Boolean = false): String = when {
    count == 1 -> "1 file"
    isGuess -> "About $count files"
    else -> "$count files"
}

/** "Enter a size and choose a folder", or null when nothing is missing. */
internal fun missingText(needs: List<String>): String? {
    if (needs.isEmpty()) return null
    val all = if (needs.size == 1) needs.single() else needs.dropLast(1).joinToString(", ") + " and " + needs.last()
    return all.replaceFirstChar { it.uppercase() }
}

/** The numbers on the blocks of the preview. Many parts are cut short, with a null where some are left out. */
internal fun partNumbers(parts: Int, room: Int = 8): List<Int?> =
    if (parts <= room) (1..parts).toList() else (1..room - 2).toList() + null + parts
