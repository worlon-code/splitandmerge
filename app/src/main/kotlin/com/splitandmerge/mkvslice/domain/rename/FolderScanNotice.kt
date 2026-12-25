package com.splitandmerge.mkvslice.domain.rename

/** The most files that one folder scan lists. */
const val MAX_SCANNED_FILES = 1000

/** The deepest level that a folder scan reads. The picked folder is level 1. */
const val MAX_SCAN_DEPTH = 5

/** Says what a folder scan left out, or null when it read everything. */
fun folderScanNotice(isFull: Boolean, isTooDeep: Boolean, unreadableFolders: Int): String? {
    val reasons = listOfNotNull(
        "The scan stopped at $MAX_SCANNED_FILES files.".takeIf { isFull },
        "Folders deeper than $MAX_SCAN_DEPTH levels were left out.".takeIf { isTooDeep },
        when {
            unreadableFolders <= 0 -> null
            unreadableFolders == 1 -> "1 folder couldn't be read."
            else -> "$unreadableFolders folders couldn't be read."
        }
    )
    if (reasons.isEmpty()) return null
    return reasons.joinToString(" ") + " Some files may be missing from this list."
}
