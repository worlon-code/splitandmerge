package com.splitandmerge.mkvslice.ui.progress

import com.splitandmerge.mkvslice.data.db.entity.JobEntity
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType

/** The place of a waiting job in the line, and the job that runs now or comes first. */
data class WaitingLine(val place: Int, val nextName: String, val nextType: JobType, val nextPct: Int, val isNextRunning: Boolean)

/** Null when the job isn't waiting, or has nothing in front of it. */
internal fun waitingLine(jobs: List<JobEntity>, jobId: String): WaitingLine? {
    val own = jobs.firstOrNull { it.id == jobId }?.takeIf { it.status == JobStatus.QUEUED } ?: return null
    val ahead = jobs.filter {
        it.id != jobId && (it.status == JobStatus.RUNNING || it.status == JobStatus.QUEUED && it.createdAt < own.createdAt)
    }
    val next = ahead.firstOrNull { it.status == JobStatus.RUNNING } ?: ahead.minByOrNull { it.createdAt } ?: return null
    return WaitingLine(ahead.size + 1, next.outputBaseName, next.type, next.progressPct.coerceIn(0, 100), next.status == JobStatus.RUNNING)
}

/** "2nd", "3rd", "11th". */
internal fun placeWord(place: Int): String {
    val ending = when {
        place % 100 in 11..13 -> "th"
        place % 10 == 1 -> "st"
        place % 10 == 2 -> "nd"
        place % 10 == 3 -> "rd"
        else -> "th"
    }
    return "$place$ending"
}
