package com.splitandmerge.mkvslice.ui.splitconfig

import com.splitandmerge.mkvslice.domain.transport.TransportSplitter
import com.splitandmerge.mkvslice.util.format.formatSizeGb

/**
 * What the chosen settings will do. A video that is smaller than the size limit isn't split at all.
 * [isGuess] means that there can be a part more or less.
 */
internal fun splitSummary(parts: Int, partSizeGb: Float, isValid: Boolean, isGuess: Boolean = false): String = when {
    parts > TransportSplitter.MAX_PARTS ->
        "This makes too many parts. At most ${TransportSplitter.MAX_PARTS} are possible."
    !isValid || parts <= 0 -> "Invalid or incomplete split configuration."
    parts == 1 -> "This gives one part with the whole video in it. To split the video, pick a smaller size or more parts."
    else -> "This will split the video into ${if (isGuess) "about " else ""}$parts parts, with each part averaging approximately ${formatSizeGb(partSizeGb)}."
}

internal fun filesText(count: Int, isGuess: Boolean = false): String = when {
    count == 1 -> "1 file"
    isGuess -> "About $count files"
    else -> "$count files"
}
