package com.splitandmerge.mkvslice.domain.splitter

import java.io.File

/**
 * FFmpeg can end without an error and still have written no more than the header of a part. Such a
 * part must not pass for a good one: its stretch of the video would be missing.
 */
object PartCheck {
    /** What every block of sound and pictures in a Matroska file starts with. */
    private val CLUSTER = byteArrayOf(0x1F, 0x43, 0xB6.toByte(), 0x75)

    /** False when the Matroska file [part] has a header and nothing else. */
    fun hasContent(part: File): Boolean = part.inputStream().buffered(BUFFER).use { input ->
        // A header is short, unless fonts or a cover are attached, so this ends early in a good part
        var matched = 0
        while (matched < CLUSTER.size) {
            val byte = input.read()
            if (byte < 0) return@use false
            // The first byte is not in the rest, so a failed match can only start over here
            matched = if (byte.toByte() == CLUSTER[matched]) matched + 1 else if (byte.toByte() == CLUSTER[0]) 1 else 0
        }
        true
    }

    private const val BUFFER = 256 * 1024
}
