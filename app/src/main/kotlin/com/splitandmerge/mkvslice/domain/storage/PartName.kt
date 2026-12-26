package com.splitandmerge.mkvslice.domain.storage

import java.util.Locale

/** The names of the files that a split makes. The digits are always 0 to 9, also on a phone set to Marathi or Arabic. */
object PartName {

    fun of(baseName: String, index: Int): String = String.format(Locale.US, "%s.part%03d.mkv", baseName, index)

    /** The name of a byte-exact part, which also tells how many there are. */
    fun ofBytePart(baseName: String, index: Int, total: Int, digits: Int): String =
        String.format(Locale.US, "%s.part_%0${digits}d_%0${digits}d.mkv", baseName, index, total)
}
