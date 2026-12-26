package com.splitandmerge.mkvslice.domain.merger

import java.io.File
import java.util.Locale

object MergeListWriter {
    private const val SAF_PREFIX = "saf:"

    /**
     * Writes the concat demuxer list file.
     *
     * SAF paths must NOT be quoted (e.g. `file saf:18.mkv`). Real paths must be, because a space or
     * an apostrophe in a folder or file name otherwise ends the path early.
     *
     * [offsetsToNext] says how long after each file the next one starts, in seconds, where known.
     */
    fun writeSafList(outputFile: File, safPaths: List<String>, offsetsToNext: List<Double?> = emptyList()) {
        val content = safPaths.withIndex().joinToString("\n") { (i, path) ->
            val file = if (path.startsWith(SAF_PREFIX)) "file $path" else "file ${quote(path)}"
            val offset = offsetsToNext.getOrNull(i) ?: return@joinToString file
            "$file\nduration ${String.format(Locale.US, "%.6f", offset)}"
        }
        outputFile.writeText(content)
    }

    /** Inside quotes nothing is special, so an apostrophe has to close, escape and reopen them. */
    private fun quote(path: String): String = "'" + path.replace("'", "'\\''") + "'"
}
