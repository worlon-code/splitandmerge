package com.splitandmerge.mkvslice.domain.smooth

/** Tells how well a player can jump around in a video. */
object SeekCheck {

    /** A video with a keyframe at least this often is smooth already. */
    const val SMOOTH_SECONDS = 2.0

    /** The longest time between two keyframes, or between the last one and [endSec]. */
    fun longestGap(keyframes: List<Double>, endSec: Double): Double {
        if (keyframes.isEmpty()) return endSec
        return (keyframes.sorted() + maxOf(endSec, keyframes.max())).zipWithNext { a, b -> b - a }.max()
    }
}
