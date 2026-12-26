package com.splitandmerge.mkvslice.domain.splitter

import com.splitandmerge.mkvslice.domain.model.SplitMode
import kotlin.math.ceil

object PartEstimate {
    /**
     * About how many parts a video of [sizeBytes] gives. 0 while the size limit isn't filled in.
     * With a size limit it can be a part or so more, since the video can only be cut at a keyframe.
     */
    fun count(mode: SplitMode, parts: Int, capGb: Float, sizeBytes: Long): Int {
        if (mode == SplitMode.EXACT_PARTS) return parts
        if (capGb <= 0f) return 0
        val sizeGb = (sizeBytes.toFloat() / (1024f * 1024f * 1024f)).takeIf { it > 0f } ?: 0.1f
        val fromCap = ceil(sizeGb / (capGb * SIZE_LIMIT_SHARE)).toInt().coerceAtLeast(1)
        return if (mode == SplitMode.SIZE_CAP_ONLY) fromCap else maxOf(parts, fromCap)
    }
}
