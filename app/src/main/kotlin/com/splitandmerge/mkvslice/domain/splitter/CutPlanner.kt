package com.splitandmerge.mkvslice.domain.splitter

import com.splitandmerge.mkvslice.domain.model.SplitMode
import javax.inject.Inject

data class CutPlan(
    val cuts: List<Double>,          // Cut points in seconds (N-1 for N parts)
    val estimatedParts: Int,
    val mode: SplitMode,
    val requestedParts: Int?,
    val targetCapBytes: Long,
    val ceilingBytes: Long
)

class CutPlanner @Inject constructor() {

    /**
     * Plan the set of cut timestamps for a split job.
     *
     * @param mode         Splitting mode: exact parts, size-cap only, or both.
     * @param requestedParts Required for [SplitMode.EXACT_PARTS] and [SplitMode.BOTH].
     * @param targetCapBytes Soft cap (default 9 GB). Used as the target; actual limit is [ceilingBytes].
     * @param ceilingBytes   Hard cap (default 9.5 GB). A part exceeding this triggers re-split.
     * @param durationSeconds Total duration of the input file.
     * @param totalSizeBytes  Total file size in bytes (for bitrate estimation).
     * @param keyframes       Sorted ascending list of keyframe timestamps (seconds).
     */
    fun plan(
        mode: SplitMode,
        requestedParts: Int?,
        targetCapBytes: Long,
        ceilingBytes: Long,
        durationSeconds: Double,
        totalSizeBytes: Long,
        keyframes: List<Double>
    ): CutPlan {
        require(durationSeconds > 0) { "Duration must be positive" }
        require(keyframes.isNotEmpty()) { "Keyframe list cannot be empty" }
        require(targetCapBytes > 0) { "targetCapBytes must be positive" }
        require(ceilingBytes >= targetCapBytes) { "ceiling must be >= target" }

        val cuts = when (mode) {
            SplitMode.EXACT_PARTS -> exactParts(requireNotNull(requestedParts), durationSeconds, keyframes)
            SplitMode.SIZE_CAP_ONLY -> sizeCap(durationSeconds, totalSizeBytes, targetCapBytes, keyframes)
            SplitMode.BOTH -> both(requireNotNull(requestedParts), durationSeconds, totalSizeBytes, targetCapBytes, keyframes)
        }

        return CutPlan(
            cuts = cuts,
            estimatedParts = cuts.size + 1,
            mode = mode,
            requestedParts = requestedParts,
            targetCapBytes = targetCapBytes,
            ceilingBytes = ceilingBytes
        )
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
     * Walk through time in steps of ~95% of cap size (estimated by avg bitrate).
     * Snap each step to the keyframe at-or-before, and measure the next step from that cut, so the
     * distance lost by snapping is not added to the next part.
     *
     * Per spec §3.3.2.
     */
    internal fun sizeCap(
        duration: Double,
        totalSize: Long,
        cap: Long,
        keyframes: List<Double>
    ): List<Double> {
        val avgBytesPerSec = totalSize.toDouble() / duration
        val capSecondsApprox = (cap * 0.95) / avgBytesPerSec
        val cuts = mutableListOf<Double>()
        var previous = keyframes.first()
        while (previous + capSecondsApprox < duration) {
            // Keyframes further apart than the cap make a part too big, but the rest is still cut.
            val cut = nextCut(previous + capSecondsApprox, previous, duration, keyframes) ?: break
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
     * Attempt exactParts first; if the proportional part size exceeds cap use sizeCap.
     *
     * Per spec §3.3.3 — the cap wins.
     */
    internal fun both(
        requestedParts: Int,
        duration: Double,
        totalSize: Long,
        cap: Long,
        keyframes: List<Double>
    ): List<Double> {
        val approxPartSize = totalSize / requestedParts
        return if (approxPartSize <= cap * 0.95) {
            exactParts(requestedParts, duration, keyframes)
        } else {
            sizeCap(duration, totalSize, cap, keyframes)
        }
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
