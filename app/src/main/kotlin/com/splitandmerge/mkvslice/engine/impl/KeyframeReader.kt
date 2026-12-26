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
        if (fields.size < 3) return
        val time = fields[0].toDoubleOrNull()
        if (fields[2].startsWith("K")) {
            if (time != null) found += Keyframe(time, fields[1].toLongOrNull(), isNeededBefore = false)
            return
        }
        // Pictures are stored in the order in which they are decoded. One that is stored after a
        // keyframe and shown before it can need it. Without a time, nobody can tell.
        val last = found.lastOrNull() ?: return
        if (!last.isNeededBefore && (time == null || time < last.time)) {
            found[found.lastIndex] = last.copy(isNeededBefore = true)
        }
    }
}
