package com.splitandmerge.mkvslice.service

import com.splitandmerge.mkvslice.data.db.entity.JobEntity
import com.splitandmerge.mkvslice.domain.model.JobType

internal fun jobNotificationTitle(type: JobType?, progress: Int): String {
    val work = when (type) {
        JobType.SPLIT -> "Splitting"
        JobType.MERGE -> "Merging"
        JobType.SET_DEFAULT_TRACKS -> "Setting default tracks"
        JobType.SMOOTH -> "Smooth seeking"
        null -> "Video Splitter"
    }
    return if (type == null || progress <= 0) work else "$work · $progress%"
}

/** How much of a job that changes [files] one after another is done, while the one at [index] is at [filePct]. */
internal fun percentOfFiles(index: Int, files: Int, filePct: Int): Int =
    if (files <= 0) 0 else (index * 100 + filePct.coerceIn(0, 100)) / files

/** "Sample Movie One · part 2 of 3", or only the name while the number of parts isn't known. */
internal fun jobNotificationText(job: JobEntity, finishedParts: Int): String {
    val total = job.totalParts ?: 0
    if (job.type != JobType.SPLIT || total < 2) return job.outputBaseName
    return "${job.outputBaseName} · part ${(finishedParts + 1).coerceAtMost(total)} of $total"
}
