package com.splitandmerge.mkvslice.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.splitandmerge.mkvslice.data.db.entity.DefaultTrackFileResultEntity
import com.splitandmerge.mkvslice.data.db.entity.JobEntity
import com.splitandmerge.mkvslice.data.db.entity.PartEntity
import com.splitandmerge.mkvslice.data.db.entity.queuedAgain
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import kotlinx.coroutines.flow.Flow

data class FinishedPartCount(val jobId: String, val parts: Int)

/** How many files a job has, and their size where all of it is known. */
data class JobFiles(val jobId: String, val files: Int, val bytes: Long?)

@Dao
interface JobDao {
    @Query("SELECT * FROM jobs ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<JobEntity>>

    @Query("SELECT * FROM jobs WHERE id = :id")
    suspend fun getById(id: String): JobEntity?

    @Query("SELECT * FROM jobs WHERE id = :id")
    fun observeById(id: String): Flow<JobEntity?>

    @Query("SELECT * FROM parts WHERE jobId = :jobId ORDER BY `index` ASC")
    suspend fun getPartsForJob(jobId: String): List<PartEntity>

    @Query("SELECT * FROM jobs WHERE status = :status ORDER BY createdAt ASC LIMIT 1")
    suspend fun nextQueued(status: JobStatus = JobStatus.QUEUED): JobEntity?

    /**
     * Must update an existing row in place. REPLACE deletes the row first, and the foreign keys then
     * delete the job's parts and results with it.
     */
    @Upsert
    suspend fun upsert(job: JobEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPart(part: PartEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertParts(parts: List<PartEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDefaultTrackResults(results: List<DefaultTrackFileResultEntity>)

    /**
     * Saves a new job together with its list of files. The service starts a job as soon as it sees
     * the row, so a job saved ahead of its files could run with an empty or half-saved list.
     */
    @Transaction
    suspend fun insertJobWithFiles(
        job: JobEntity,
        parts: List<PartEntity> = emptyList(),
        defaultTrackResults: List<DefaultTrackFileResultEntity> = emptyList()
    ) {
        upsert(job)
        insertParts(parts)
        insertDefaultTrackResults(defaultTrackResults)
    }

    @Query("DELETE FROM parts WHERE id IN (:ids)")
    suspend fun deleteParts(ids: List<String>)

    /** How many parts each job has finished. Jobs without any are left out. */
    @Query("SELECT jobId, COUNT(*) AS parts FROM parts WHERE status = 'DONE' GROUP BY jobId")
    fun observeFinishedParts(): Flow<List<FinishedPartCount>>

    /** The files of each job: the parts of a split or merge, or the videos whose default tracks it changes. */
    @Query(
        "SELECT jobId, COUNT(*) AS files, CASE WHEN COUNT(sizeBytes) = COUNT(*) THEN SUM(sizeBytes) END AS bytes " +
            "FROM parts GROUP BY jobId " +
            "UNION ALL SELECT jobId, COUNT(*) AS files, NULL AS bytes FROM default_track_file_results GROUP BY jobId"
    )
    fun observeJobFiles(): Flow<List<JobFiles>>

    @Query("DELETE FROM parts WHERE jobId = :jobId")
    suspend fun deletePartsForJob(jobId: String)

    @Query("UPDATE parts SET status = 'PENDING' WHERE jobId = :jobId")
    suspend fun resetPartsForJob(jobId: String)

    /** Files that were changed already, or needed no change, are left alone the next time. */
    @Query(
        "UPDATE default_track_file_results SET status = 'PENDING', reason = '' " +
            "WHERE jobId = :jobId AND status NOT IN ('DONE', 'UNCHANGED')"
    )
    suspend fun resetDefaultTrackResultsForJob(jobId: String)

    /**
     * Puts a job that failed or was cancelled back in the queue. It is one step, because the service
     * starts a job as soon as it sees the row. With [resume], a split carries on in the same folder
     * after the parts that are finished. Without, it starts over.
     */
    @Transaction
    suspend fun requeueJob(id: String, now: Long, resume: Boolean = false) {
        val job = getById(id) ?: return
        if (job.status != JobStatus.FAILED && job.status != JobStatus.CANCELLED) return
        when (job.type) {
            // A split that starts over writes its list of parts anew
            JobType.SPLIT -> if (!resume) deletePartsForJob(id)
            JobType.MERGE -> resetPartsForJob(id)
            JobType.SET_DEFAULT_TRACKS -> resetDefaultTrackResultsForJob(id)
            // It has no parts, and it starts from the beginning
            JobType.SMOOTH -> Unit
        }
        upsert(job.queuedAgain(now, resume = resume && job.type == JobType.SPLIT))
    }

    @Query("UPDATE jobs SET outputUri = :outputUri WHERE id = :id")
    suspend fun setOutputUri(id: String, outputUri: String?)

    @Query("UPDATE jobs SET jobDetails = :details WHERE id = :id")
    suspend fun setDetails(id: String, details: String?)

    @Query("UPDATE jobs SET status = :status, progressPct = :pct, speedMbs = :speed, etaSeconds = :eta, totalParts = :parts, updatedAt = :now WHERE id = :id")
    suspend fun updateProgress(id: String, status: JobStatus, pct: Int, speed: Double?, eta: Int?, parts: Int?, now: Long)

    @Query("DELETE FROM jobs WHERE id = :id")
    suspend fun deleteById(id: String)

    /** Takes these jobs off the list. One that runs or waits stays, because the service still works with it. */
    @Query("DELETE FROM jobs WHERE id IN (:ids) AND status NOT IN ('QUEUED', 'RUNNING')")
    suspend fun deleteEnded(ids: List<String>)

    /** Takes the jobs that ended well off the list. Failed and cancelled ones can still be retried, so they stay. */
    @Query("DELETE FROM jobs WHERE status = 'DONE'")
    suspend fun deleteFinished()

    /**
     * Startup recovery: any job still RUNNING after a process kill is marked FAILED.
     * Safe to call on a clean install (no rows matched → no-op).
     */
    @Query("UPDATE jobs SET status = 'FAILED', errorMessage = 'The app was closed before this job was done' WHERE status = 'RUNNING'")
    suspend fun recoverStuckJobs()

    /**
     * Paired with [recoverStuckJobs]: marks RUNNING parts as FAILED (A5).
     */
    @Query("UPDATE parts SET status = 'FAILED' WHERE status = 'RUNNING'")
    suspend fun recoverStuckParts()

    /**
     * The files that a job may still read: those of every job that is not done, because it can be
     * retried, and those whose default tracks were changed, because that can be rolled back.
     */
    @Query(
        "SELECT sourceUri FROM jobs WHERE status != 'DONE' " +
            "UNION SELECT parts.sourceUri FROM parts JOIN jobs ON jobs.id = parts.jobId " +
            "WHERE jobs.status != 'DONE' AND parts.sourceUri IS NOT NULL " +
            "UNION SELECT uri FROM default_track_file_results"
    )
    suspend fun filesStillNeeded(): List<String>
}
