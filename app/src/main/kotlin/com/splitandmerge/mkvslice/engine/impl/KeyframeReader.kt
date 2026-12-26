package com.splitandmerge.mkvslice.engine.impl

import com.splitandmerge.mkvslice.engine.Keyframe

/**
 * Reads ffprobe's "time,position,flags" lines as they come in and keeps those of keyframes. A line
 * may arrive in two pieces.
 */
internal class KeyframeReader {

    private val line = StringBuilder()
    private val found = mutableListOf<Keyframe>()

    fun accept(bytes: ByteArray, count: Int) {
        for (i in 0 until count) {
            val char = bytes[i].toInt().toChar()
            if (char == '\n') endLine() else line.append(char)
        }
    }

    /** The keyframes so far, in order of time. */
    fun keyframes(): List<Keyframe> {
        endLine()
        return found.sortedBy { it.time }
    }

    private fun endLine() {
        val fields = line.toString().trim().split(",")
        line.clear()
        if (fields.size < 3 || !fields[2].startsWith("K")) return
        val time = fields[0].toDoubleOrNull() ?: return
        found += Keyframe(time, fields[1].toLongOrNull())
    }
}
