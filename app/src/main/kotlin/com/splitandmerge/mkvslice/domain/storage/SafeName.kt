package com.splitandmerge.mkvslice.domain.storage

import java.text.BreakIterator

/** A name for new files and folders that every folder on Android takes as it is. */
object SafeName {

    /**
     * Android allows 255 bytes for a name. A letter takes 1 byte in English and 3 in Telugu or Hindi.
     * The rest is for what the app adds, such as " (12)", ".part_001_120.mkv" and ".tmp".
     */
    const val MAX_BYTES = 200

    private val NOT_ALLOWED = Regex("""["*/:<>?\\|\p{Cntrl}]""")

    /**
     * [name] with "_" for every character that Android doesn't allow, and cut when it is too long. Dots
     * at the start are left out too, because they would hide the folder. [fallback] is for when nothing
     * is left.
     */
    fun of(name: String, fallback: String): String =
        cut(name.replace(NOT_ALLOWED, "_").trim { it.isWhitespace() || it == '.' })
            .trimEnd { it.isWhitespace() || it == '.' }
            .ifEmpty { fallback }

    /** Cuts between two letters, never inside one that is made of several characters. */
    private fun cut(name: String): String {
        if (name.toByteArray().size <= MAX_BYTES) return name
        val letters = BreakIterator.getCharacterInstance().apply { setText(name) }
        var end = 0
        while (true) {
            val next = letters.next()
            if (next == BreakIterator.DONE || name.substring(0, next).toByteArray().size > MAX_BYTES) break
            end = next
        }
        return name.substring(0, end)
    }
}
