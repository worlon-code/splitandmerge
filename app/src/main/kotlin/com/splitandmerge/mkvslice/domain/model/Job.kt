package com.splitandmerge.mkvslice.domain.model

enum class JobType {
    SPLIT,
    MERGE,
    SET_DEFAULT_TRACKS,
    /** Re-encodes the picture, so that a player can jump anywhere at once. */
    SMOOTH
}

enum class JobStatus {
    QUEUED,
    RUNNING,
    DONE,
    FAILED,
    CANCELLED
}

data class Job(
    val id: String,
    val type: JobType,
    val status: JobStatus,
    val createdAt: Long,
    val updatedAt: Long,
    val inputPathUri: String,
    val outputPathUri: String,
    val outputBaseName: String,
    val mode: SplitMode? = null,
    val requestedParts: Int? = null,
    val maxPartBytes: Long? = null,
    val manifestPath: String? = null,
    val errorDetails: String? = null,
    val progress: Float = 0f,
    val totalParts: Int? = null,
    /** Parts of an interrupted split that don't have to be made again. */
    val finishedParts: Int = 0,
    /** How a smooth seeking job was done, as SmoothDetails writes it. */
    val details: String? = null,
    val etaSeconds: Int? = null,
    /** How many files belong to it: the parts of a split or merge, or the videos whose tracks it changes. */
    val files: Int = 0,
    /** The size of what a split made. Not known for other jobs. */
    val bytes: Long? = null
) {
    /** Whether it still runs or waits for its turn. */
    val isActive: Boolean get() = status == JobStatus.RUNNING || status == JobStatus.QUEUED
}
