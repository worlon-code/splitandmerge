package com.splitandmerge.mkvslice.service

import com.splitandmerge.mkvslice.data.db.entity.JobEntity
import com.splitandmerge.mkvslice.domain.model.JobType

internal fun jobNotificationTitle(type: JobType?): String = when (type) {
    JobType.SPLIT -> "Splitting"
    JobType.MERGE -> "Merging"
    JobType.SET_DEFAULT_TRACKS -> "Setting default tracks"
    JobType.SMOOTH -> "Smooth seeking"
    null -> "Video Splitter"
}

/** "Sample Movie One · part 2 of 3", or only the name while the number of parts isn't known. */
internal fun jobNotificationText(job: JobEntity, finishedParts: Int): String {
    val total = job.totalParts ?: 0
    if (job.type != JobType.SPLIT || total < 2) return job.outputBaseName
    return "${job.outputBaseName} · part ${(finishedParts + 1).coerceAtMost(total)} of $total"
}
