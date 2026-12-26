package com.splitandmerge.mkvslice.engine.impl

/**
 * Keeps the log useful when FFmpeg says the same thing for every picture of a video. Thousands of such lines
 * would push out everything that was written before them.
 */
internal class RepeatedLines(private val most: Int = 20) {

    private val seen = LinkedHashMap<String, Int>()

    /** False when the log has enough lines like this one, whatever the numbers in them. */
    @Synchronized
    fun isWorthNoting(line: String): Boolean {
        // FFmpeg writes some of its lines in small pieces. Progress is wanted as it is
        if (line.length < SHORTEST || line.startsWith("frame=") || line.startsWith("size=")) return true
        val key = line.replace(NUMBER, "#")
        if (key !in seen && seen.size >= MOST_KINDS) return true
        val count = (seen[key] ?: 0) + 1
        seen[key] = count
        return count <= most
    }

    /** One line for each kind that was cut short. */
    @Synchronized
    fun leftOut(): List<String> = seen.filterValues { it > most }.map { (line, count) -> "${count - most} more like: $line" }

    private companion object {
        const val SHORTEST = 20
        const val MOST_KINDS = 1_000
        val NUMBER = Regex("0x[0-9a-fA-F]+|\\d+")
    }
}
