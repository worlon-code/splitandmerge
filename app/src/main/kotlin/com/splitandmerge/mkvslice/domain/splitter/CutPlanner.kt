package com.splitandmerge.mkvslice.domain.splitter

import com.splitandmerge.mkvslice.domain.model.SplitMode
import com.splitandmerge.mkvslice.engine.Keyframe
import javax.inject.Inject

data class CutPlan(
    /** Cut points in seconds, one less than there are parts. */
    val cuts: List<Double>,
    /** About how many bytes each part gets. */
    val partBytes: List<Long> = emptyList()
)

class CutPlanner @Inject constructor() {

    /**
     * Plan the set of cut timestamps for a split job.
     *
     * @param mode         Splitting mode: exact parts, size-cap only, or both.
     * @param requestedParts Required for [SplitMode.EXACT_PARTS] and [SplitMode.BOTH].
     * @param targetCapBytes The size limit of a part. Not used for [SplitMode.EXACT_PARTS].
     * @param durationSeconds Total duration of the input file.
     * @param totalSizeBytes  Total file size in bytes.
     * @param keyframes       The places to cut, in order of time.
     */
    fun plan(
        mode: SplitMode,
        requestedParts: Int?,
        targetCapBytes: Long,
        durationSeconds: Double,
        totalSizeBytes: Long,
        keyframes: List<Keyframe>
    ): CutPlan {
        require(durationSeconds > 0) { "Duration must be positive" }
        require(keyframes.isNotEmpty()) { "No place to split was found in this video" }
        require(targetCapBytes > 0) { "targetCapBytes must be positive" }

        val sizes = PartSizes(durationSeconds, totalSizeBytes, keyframes)
        val cuts = when (mode) {
            SplitMode.EXACT_PARTS ->
                exactParts(requireNotNull(requestedParts), durationSeconds, keyframes.map { it.time })
            SplitMode.SIZE_CAP_ONLY -> sizeCap(sizes, targetCapBytes)
            SplitMode.BOTH -> both(requireNotNull(requestedParts), sizes, targetCapBytes)
        }
        return CutPlan(cuts, sizes.ofParts(cuts))
    }

    // ─── Private helpers ─────────────────────────────────────────────────────

    /**
     * Place N-1 cuts by dividing duration evenly, snapping each to the nearest keyframe
     * at-or-before the ideal time. When that keyframe is already used, or is the very start of the
     * video, the next free one is taken, so no part comes out empty.
     *
     * Per spec §3.3.1 — throws if there are not enough keyframes for N parts.
     */
    internal fun exactParts(parts: Int, duration: Double, keyframes: List<Double>): List<Double> {
        require(parts >= 2) { "Must request at least 2 parts" }
        val cuts = mutableListOf<Double>()
        for (i in 1 until parts) {
            val cut = nextCut(i * (duration / parts), cuts.lastOrNull() ?: keyframes.first(), duration, keyframes)
            requireNotNull(cut) {
                "This video can't be cut into $parts parts: it only has enough cut points for ${cuts.size + 1}."
            }
            cuts += cut
        }
        return cuts
    }

    /**
     * Makes each part as long as the limit allows, and measures the next part from that cut. Busy
     * scenes take more bytes a second than calm ones, so the real places in the file are used.
     * Parts are no longer than [maxSeconds].
     *
     * Per spec §3.3.2.
     */
    internal fun sizeCap(sizes: PartSizes, cap: Long, maxSeconds: Double = Double.MAX_VALUE): List<Double> {
        val limit = sizes.limitFor(cap)
        val cuts = mutableListOf<Double>()
        var previous = sizes.times.first()
        fun fits(end: Double) =
            sizes.between(cuts.lastOrNull(), end) <= limit && end - previous <= maxSeconds + ROUNDING
        while (!fits(sizes.duration)) {
            val later = sizes.times.filter { it > previous && it < sizes.duration }
            // Keyframes further apart than the limit make a part too big, but the rest is still cut
            val cut = later.lastOrNull { fits(it) } ?: later.firstOrNull() ?: break
            cuts += cut
            previous = cut
        }
        return cuts
    }

    /** The keyframe at-or-before [ideal], or else the first one after [previous]; null if none is left. */
    private fun nextCut(ideal: Double, previous: Double, duration: Double, keyframes: List<Double>): Double? {
        val snapped = nearestKeyframeAtOrBefore(ideal, keyframes)
        if (snapped > previous) return snapped
        return keyframes.firstOrNull { it > previous }?.takeIf { it < duration }
    }

    /**
     * Equal parts if every one of them stays under the limit. Otherwise the limit wins, and there
     * are still at least as many parts as were asked for.
     *
     * Per spec §3.3.3.
     */
    internal fun both(requestedParts: Int, sizes: PartSizes, cap: Long): List<Double> {
        val limit = sizes.limitFor(cap)
        if (sizes.total / requestedParts <= limit) {
            val equal = exactParts(requestedParts, sizes.duration, sizes.times)
            if (sizes.ofParts(equal).all { it <= limit }) return equal
        }
        val underCap = sizeCap(sizes, cap)
        return if (underCap.size + 1 >= requestedParts) underCap
        else sizeCap(sizes, cap, maxSeconds = sizes.duration / requestedParts)
    }

    /**
     * Binary-search to find the largest keyframe <= [t].
     * Returns keyframes[0] if all keyframes are after [t].
     */
    internal fun nearestKeyframeAtOrBefore(t: Double, kf: List<Double>): Double {
        val idx = kf.binarySearch(t)
        return when {
            idx >= 0 -> kf[idx]
            else -> {
                val insertionPoint = -idx - 1
                kf[(insertionPoint - 1).coerceAtLeast(0)]
            }
        }
    }
}

/** How many bytes there are between two moments of a video. */
internal class PartSizes(val duration: Double, val total: Long, private val keyframes: List<Keyframe>) {

    val times: List<Double> = keyframes.map { it.time }

    /** False when the file doesn't tell. Every second then counts as equally large. */
    private val isKnown = keyframes.all { it.position != null } &&
        keyframes.zipWithNext().all { (a, b) -> a.position!! < b.position!! } &&
        keyframes.last().position!! <= total

    /** Leaves some room, since a cut is not at the same byte for sound and picture. */
    fun limitFor(cap: Long): Double = cap * if (isKnown) SIZE_LIMIT_SHARE else 0.95

    /** Bytes from [start], or the start of the video, to [end]. */
    fun between(start: Double?, end: Double): Long = at(end) - (if (start == null) 0L else at(start))

    fun ofParts(cuts: List<Double>): List<Long> =
        (listOf(null) + cuts).zip(cuts + duration) { start, end -> between(start, end) }

    private fun at(time: Double): Long {
        if (time >= duration) return total
        if (!isKnown) return (total * (time / duration)).toLong()
        val i = times.binarySearch(time)
        return keyframes[if (i >= 0) i else (-i - 2).coerceAtLeast(0)].position!!
    }
}

private const val ROUNDING = 0.001

/** How much of the size limit a part may fill. */
internal const val SIZE_LIMIT_SHARE = 0.97
