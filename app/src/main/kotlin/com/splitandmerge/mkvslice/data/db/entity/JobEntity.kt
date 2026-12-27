package com.splitandmerge.mkvslice.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import com.splitandmerge.mkvslice.domain.model.SplitMode
import com.splitandmerge.mkvslice.util.log.jobErrorMessage

@Entity(tableName = "jobs")
data class JobEntity(
    @PrimaryKey val id: String,
    val type: JobType,                  // SPLIT | MERGE | SET_DEFAULT_TRACKS | SMOOTH
    val createdAt: Long,                // epoch millis
    val updatedAt: Long,
    val status: JobStatus,              // QUEUED, RUNNING, DONE, FAILED, CANCELLED
    val progressPct: Int,               // 0..100
    val errorMessage: String? = null,
    val sourceUri: String,              // SAF URI
    val outputDirUri: String,           // tree URI
    val outputBaseName: String,
    val outputContainer: String,        // ".mkv" | ".mp4" | …
    val mode: SplitMode? = null,        // null for MERGE
    val requestedParts: Int? = null,
    val targetCapBytes: Long? = null,
    val ceilingCapBytes: Long? = null,
    val manifestPath: String? = null,
    val speedMbs: Double? = null,       // Realtime processing speed in MB/s or 'x'
    val etaSeconds: Int? = null,        // Estimated time remaining
    val totalParts: Int? = null,        // Actual calculated parts by CutPlanner
    @ColumnInfo(defaultValue = "STRUCTURAL") val splitFormat: String = "STRUCTURAL",
    val outputUri: String? = null,      // The merged file, once written, or the folder with a split's parts
    val leftOutTracks: String? = null,  // Tracks that a split leaves out, "2,5". Null keeps them all
    val smoothSize: String? = null,     // For SMOOTH: a SmoothSize, how large the new picture may be
    val jobDetails: String? = null,     // For SMOOTH: how it was done, as SmoothDetails writes it
)

/**
 * The same job, ready to run again. It joins the end of the queue, and nothing of the last run stays
 * on its row. Only a job that is to [resume] keeps the folder with its finished parts.
 */
fun JobEntity.queuedAgain(now: Long, resume: Boolean = false): JobEntity = copy(
    status = JobStatus.QUEUED,
    progressPct = 0,
    errorMessage = null,
    createdAt = now,
    updatedAt = now,
    speedMbs = null,
    etaSeconds = null,
    jobDetails = null,
    outputUri = if (resume) outputUri else null
)

/** Whether Cancel still has something to stop. */
fun JobEntity.canBeCancelled(): Boolean = status == JobStatus.QUEUED || status == JobStatus.RUNNING

/** The same job after Android ended the background work. */
fun JobEntity.stoppedByTimeLimit(now: Long): JobEntity = copy(
    status = JobStatus.FAILED,
    progressPct = 0,
    errorMessage = TIME_LIMIT_MESSAGE,
    updatedAt = now,
    speedMbs = null,
    etaSeconds = null
)

/**
 * The same job as failed, or null when it has an end already. For a job whose work is over although its
 * row still says that it runs or, after an [error], that it waits. The service would start that one
 * again and again.
 */
fun JobEntity.failedIfNotEnded(error: Throwable?, now: Long): JobEntity? {
    val open = status == JobStatus.RUNNING || (status == JobStatus.QUEUED && error != null)
    if (!open) return null
    val fallback = "The job stopped unexpectedly"
    return copy(
        status = JobStatus.FAILED,
        progressPct = 0,
        errorMessage = error?.let { jobErrorMessage(it, fallback) } ?: fallback,
        updatedAt = now,
        speedMbs = null,
        etaSeconds = null
    )
}

/** Android 15 and later give an app 6 hours of this kind of background work a day. */
const val TIME_LIMIT_MESSAGE =
    "Android allows 6 hours of background work a day, and this job reached that limit. " +
        "Keep the app open and start it again from here."
