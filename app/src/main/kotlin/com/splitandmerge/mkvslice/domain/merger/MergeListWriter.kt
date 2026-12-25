package com.splitandmerge.mkvslice.domain.merger

import java.io.File

object MergeListWriter {
    private const val SAF_PREFIX = "saf:"

    /**
     * Writes the concat demuxer list file.
     *
     * SAF paths must NOT be quoted (e.g. `file saf:18.mkv`). Real paths must be, because a space or
     * an apostrophe in a folder or file name otherwise ends the path early.
     */
    fun writeSafList(outputFile: File, safPaths: List<String>) {
        val content = safPaths.joinToString("\n") { path ->
            if (path.startsWith(SAF_PREFIX)) "file $path" else "file ${quote(path)}"
        }
        outputFile.writeText(content)
    }

    /** Inside quotes nothing is special, so an apostrophe has to close, escape and reopen them. */
    private fun quote(path: String): String = "'" + path.replace("'", "'\\''") + "'"
}
