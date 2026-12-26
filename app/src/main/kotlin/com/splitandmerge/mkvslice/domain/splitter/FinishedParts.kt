package com.splitandmerge.mkvslice.domain.splitter

import com.splitandmerge.mkvslice.data.db.entity.PartEntity
import com.splitandmerge.mkvslice.domain.model.PartStatus
import kotlin.math.abs

/** Decides which parts of an interrupted split are still good, so that only the rest is made. */
object FinishedParts {

    /**
     * Returns the parts to keep, by number. [sizeOf] gives the size of a part's file, or null when the
     * file is gone.
     *
     * If any finished part starts or ends somewhere else than planned now, the video has changed, and
     * nothing is kept. Parts of two different plans would not fit together.
     */
    fun toKeep(
        saved: List<PartEntity>,
        cuts: List<Double>,
        durationSec: Double,
        sizeOf: (PartEntity) -> Long?
    ): Map<Int, PartEntity> {
        val edges = listOf(0.0) + cuts + durationSec
        val done = saved.filter { it.status == PartStatus.DONE }
        val samePlan = done.all { part ->
            part.index in 1 until edges.size &&
                same(part.startSec, edges[part.index - 1]) && same(part.endSec, edges[part.index])
        }
        if (!samePlan) return emptyMap()
        return done.filter { part -> (part.sizeBytes ?: 0L) > 0L && sizeOf(part) == part.sizeBytes }
            .associateBy { it.index }
    }

    private fun same(a: Double, b: Double) = abs(a - b) < 0.0005
}
