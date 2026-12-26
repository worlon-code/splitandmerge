package com.splitandmerge.mkvslice.domain.smooth

import com.splitandmerge.mkvslice.engine.ProbeResult

/** Compares a new video with the one it was made of. */
object SmoothResult {

    /** What is wrong with the new video, or null when it can be kept. The times are those of the keyframes. */
    fun problem(before: ProbeResult, oldKeyframes: List<Double>, after: ProbeResult, newKeyframes: List<Double>): String? {
        listOf("audio" to "sound", "subtitle" to "subtitle", "attachment" to "attached").forEach { (type, name) ->
            val had = before.streams.count { it.codecType == type }
            val has = after.streams.count { it.codecType == type }
            // A cover becomes an attached file, and FFmpeg shows it as a picture again
            if (has < had) return "it has $has $name tracks and the original has $had"
        }
        if (newKeyframes.isEmpty()) return "it has no picture"

        val length = before.format.durationSeconds
        // A keyframe of the original is a picture that has to be there. Its length can be that of the sound
        val lastPicture = (oldKeyframes.maxOrNull() ?: 0.0) - (oldKeyframes.minOrNull() ?: 0.0)
        val covered = newKeyframes.max() - newKeyframes.min()
        val newGap = SeekCheck.longestGap(newKeyframes, newKeyframes.max())
        if (covered < lastPicture - maxOf(ALLOWED_MISSING_SECONDS, newGap)) return "a part of the picture is missing at the end"

        val oldGap = SeekCheck.longestGap(oldKeyframes, (oldKeyframes.minOrNull() ?: 0.0) + length)
        if (newGap > SeekCheck.SMOOTH_SECONDS && newGap > oldGap / 2) return "jumping in it would not be any faster"
        return null
    }

    private const val ALLOWED_MISSING_SECONDS = 2.0
}
