package com.splitandmerge.mkvslice.domain.smooth

import com.splitandmerge.mkvslice.engine.FfprobeEngine
import com.splitandmerge.mkvslice.engine.ProbeResult

/** Tells how well a player can jump around in a video. */
object SeekCheck {

    /** A video with a keyframe at least this often is smooth already. */
    const val SMOOTH_SECONDS = 2.0

    /** The longest time between two keyframes, or between the last one and [endSec]. */
    fun longestGap(keyframes: List<Double>, endSec: Double): Double {
        if (keyframes.isEmpty()) return endSec
        return (keyframes.sorted() + maxOf(endSec, keyframes.max())).zipWithNext { a, b -> b - a }.max()
    }

    /**
     * Where to look in a video of [lengthSec] seconds that starts at [startSec], when reading all of it would
     * take minutes. Three minutes tell enough about how it was made. Empty when reading it all is quick.
     */
    fun spansToLookAt(sizeBytes: Long, startSec: Double, lengthSec: Double): List<ClosedFloatingPointRange<Double>> {
        if (sizeBytes < LARGE_BYTES || lengthSec < 6 * SPAN_SECONDS) return emptyList()
        return listOf(0.0, 0.4, 0.8).map { (startSec + lengthSec * it).let { from -> from..from + SPAN_SECONDS } }
    }

    /** The longest time between two keyframes in any of [spans]. The first keyframe can come before its span. */
    fun longestGapWithin(spans: List<ClosedFloatingPointRange<Double>>, keyframes: List<Double>): Double {
        var from = Double.NEGATIVE_INFINITY
        return spans.maxOfOrNull { span ->
            val inside = keyframes.filter { it > from && it <= span.endInclusive }
            from = span.endInclusive
            if (inside.isEmpty()) span.endInclusive - span.start else longestGap(inside, span.endInclusive)
        } ?: 0.0
    }

    private const val LARGE_BYTES = 300L * 1024 * 1024
    private const val SPAN_SECONDS = 60.0
}

/** The longest time between two places in the video that a player can jump to, as far as a quick look tells. */
suspend fun longestGapOf(engine: FfprobeEngine, uri: String, probe: ProbeResult): Double {
    val start = probe.format.startTime
    val length = probe.format.durationSeconds
    val spans = SeekCheck.spansToLookAt(probe.format.sizeBytes, start, length)
    if (spans.isNotEmpty()) return SeekCheck.longestGapWithin(spans, engine.keyframesWithin(uri, spans).map { it.time })
    val keyframes = engine.keyframes(uri).map { it.time }
    // The sound can go on for long after the last picture, so the end only counts when there is little else
    return SeekCheck.longestGap(keyframes, if (keyframes.size > 2) keyframes.max() else start + length)
}
