package com.splitandmerge.mkvslice.ui.library

import com.splitandmerge.mkvslice.domain.model.Job
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import com.splitandmerge.mkvslice.util.format.formatFileSize
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// How a job is put into words, on Home, on the Jobs tab and in its details

/** What a job does, "Split". */
internal val JobType.word: String
    get() = when (this) {
        JobType.SPLIT -> "Split"
        JobType.MERGE -> "Merge"
        JobType.SET_DEFAULT_TRACKS -> "Default tracks"
        JobType.SMOOTH -> "Smooth seeking"
    }

internal val JobStatus.word: String
    get() = when (this) {
        JobStatus.QUEUED -> "Waiting"
        JobStatus.RUNNING -> "Running"
        JobStatus.DONE -> "Done"
        JobStatus.FAILED -> "Failed"
        JobStatus.CANCELLED -> "Cancelled"
    }

/** What a job does and with how much, "Split into 4". */
internal fun jobKind(job: Job): String {
    val parts = job.totalParts ?: job.requestedParts ?: 0
    return when (job.type) {
        JobType.SPLIT -> if (parts > 1) "Split into $parts" else "Split"
        JobType.MERGE -> if (job.files > 1) "Merge of ${job.files}" else "Merge"
        JobType.SET_DEFAULT_TRACKS -> if (job.files > 1) "Default tracks · ${job.files} files" else "Default tracks"
        JobType.SMOOTH -> "Smooth seeking"
    }
}

/** What a running job is at, "Splitting part 2 of 3 · 4 min left". */
internal fun jobNow(job: Job): String {
    val total = job.totalParts ?: 0
    val doing = when (job.type) {
        JobType.SPLIT -> if (total > 1) "Splitting part ${(job.finishedParts + 1).coerceAtMost(total)} of $total" else "Splitting"
        JobType.MERGE -> "Merging"
        JobType.SET_DEFAULT_TRACKS -> "Changing default tracks"
        JobType.SMOOTH -> "Smooth seeking"
    }
    return listOfNotNull(doing, job.etaSeconds?.let(::timeLeft)).joinToString(" · ")
}

/** "4 min left". Nothing while it isn't known. */
internal fun timeLeft(seconds: Int): String? = when {
    seconds <= 0 -> null
    seconds < 60 -> "$seconds s left"
    seconds < 3600 -> "${(seconds + 30) / 60} min left"
    else -> "${seconds / 3600} h ${seconds % 3600 / 60} min left"
}

/** The smaller line of a job in a list. */
internal fun jobLine(job: Job, time: String): String = when (job.status) {
    JobStatus.RUNNING -> jobNow(job)
    JobStatus.DONE -> listOfNotNull(jobKind(job), job.bytes?.takeIf { it > 0 }?.let(::formatFileSize), time).joinToString(" · ")
    else -> "${jobKind(job)} · $time"
}

private fun dayOf(millis: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

/** The day a job is listed under: "Today", "Yesterday" or a date. */
internal fun jobDay(millis: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val day = dayOf(millis, zone)
    val today = dayOf(now, zone)
    return when {
        day == today -> "Today"
        day == today.minusDays(1) -> "Yesterday"
        day.year == today.year -> day.format(DateTimeFormatter.ofPattern("d MMMM", Locale.getDefault()))
        else -> day.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.getDefault()))
    }
}

/** When a job was added, as short as it can be: "20:14" today, "Yesterday 20:14" or "26 December 20:14". */
internal fun jobTime(millis: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val time = Instant.ofEpochMilli(millis).atZone(zone).format(DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()))
    val day = jobDay(millis, now, zone)
    return if (day == "Today") time else "$day $time"
}

/** The same in a sentence: "at 20:14", "yesterday at 20:14" or "on 26 December at 20:14". */
internal fun jobMoment(millis: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val time = jobTime(millis, millis, zone)
    return when (val day = jobDay(millis, now, zone)) {
        "Today" -> "at $time"
        "Yesterday" -> "yesterday at $time"
        else -> "on $day at $time"
    }
}

/** Which jobs the Jobs tab lists. */
enum class JobFilter(val label: String, private vararg val statuses: JobStatus) {
    ALL("All", *JobStatus.entries.toTypedArray()),
    RUNNING("Running", JobStatus.RUNNING, JobStatus.QUEUED),
    DONE("Done", JobStatus.DONE),
    FAILED("Failed", JobStatus.FAILED),
    CANCELLED("Cancelled", JobStatus.CANCELLED);

    fun matches(job: Job): Boolean = job.status in statuses

    /** What to say when there are none. */
    val emptyText: String
        get() = when (this) {
            ALL -> "No jobs yet."
            RUNNING -> "Nothing is running or waiting."
            DONE -> "No finished jobs."
            FAILED -> "No failed jobs."
            CANCELLED -> "No cancelled jobs."
        }
}
