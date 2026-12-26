package com.splitandmerge.mkvslice.domain.smooth

import com.splitandmerge.mkvslice.engine.ProbeResult

/** Guesses how long the phone needs. The time goes with the number of pixels in all the pictures. */
object SmoothTime {

    /** A Galaxy S21 FE makes this many pixels a second. It counts until the phone has made a video itself. */
    const val USUAL_PIXELS_PER_SECOND = 100_000_000L

    fun pixels(probe: ProbeResult): Double {
        val video = SmoothCommand.mainVideo(probe.streams)
        val rate = (video.frameRate ?: video.measuredFrameRate)?.takeIf { it in 1.0..240.0 } ?: 30.0
        return (video.width ?: 0).toDouble() * (video.height ?: 0) * rate * probe.format.durationSeconds
    }

    fun seconds(probe: ProbeResult, pixelsPerSecond: Long): Long =
        (pixels(probe) / (pixelsPerSecond.takeIf { it > 0 } ?: USUAL_PIXELS_PER_SECOND)).toLong()

    /** For the screen. It is a guess, so it has no seconds. */
    fun text(seconds: Long): String {
        val minutes = (seconds + 59) / 60
        return when {
            seconds < 60 -> "less than a minute"
            minutes == 1L -> "about 1 minute"
            minutes < 60 -> "about $minutes minutes"
            else -> "about ${minutes / 60} h ${minutes % 60} min"
        }
    }
}
