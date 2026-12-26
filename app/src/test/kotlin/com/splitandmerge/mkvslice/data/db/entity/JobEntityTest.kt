package com.splitandmerge.mkvslice.data.db.entity

import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JobEntityTest {

    private val failed = JobEntity(
        id = "job", type = JobType.MERGE, createdAt = 1L, updatedAt = 2L, status = JobStatus.FAILED, progressPct = 60,
        errorMessage = "no space", sourceUri = "content://source", outputDirUri = "content://out",
        outputBaseName = "film", outputContainer = ".mkv", speedMbs = 3.0, etaSeconds = 9, totalParts = 4,
        splitFormat = "BYTE", outputUri = "content://old"
    )

    @Test
    fun `a job in the queue again keeps its settings and nothing of the last run`() {
        val again = failed.queuedAgain(now = 50L)

        assertEquals(
            failed.copy(
                status = JobStatus.QUEUED, progressPct = 0, errorMessage = null, createdAt = 50L, updatedAt = 50L,
                speedMbs = null, etaSeconds = null, outputUri = null
            ),
            again
        )
    }

    @Test
    fun `a job that carries on keeps the folder with its finished parts`() {
        assertEquals("content://old", failed.queuedAgain(now = 50L, resume = true).outputUri)
    }

    @Test
    fun `a job that Android stopped can be retried and says why it stopped`() {
        val stopped = failed.copy(status = JobStatus.CANCELLED, errorMessage = null).stoppedByTimeLimit(now = 50L)

        assertEquals(JobStatus.FAILED, stopped.status)
        assertTrue(stopped.errorMessage!!.contains("6 hours"))
        assertNull(stopped.etaSeconds)
    }

    @Test
    fun `a job whose work is over never stays running or waiting`() {
        val error = IllegalStateException("no list of parts")
        val waiting = failed.copy(status = JobStatus.QUEUED, errorMessage = null)
        val running = waiting.copy(status = JobStatus.RUNNING)

        // Without an end, the service would take the same job from the queue for ever
        assertEquals(JobStatus.FAILED, waiting.failedIfNotEnded(error, now = 50L)?.status)
        assertEquals("no list of parts", waiting.failedIfNotEnded(error, now = 50L)?.errorMessage)
        assertEquals("The job stopped unexpectedly", running.failedIfNotEnded(null, now = 50L)?.errorMessage)
    }

    @Test
    fun `a job that has an end, or was put in the queue again, is left alone`() {
        val ended = listOf(JobStatus.DONE, JobStatus.FAILED, JobStatus.CANCELLED).map { failed.copy(status = it) }

        ended.forEach { assertNull(it.failedIfNotEnded(IllegalStateException("late"), now = 50L)) }
        assertNull(failed.copy(status = JobStatus.QUEUED).failedIfNotEnded(null, now = 50L))
    }

    @Test
    fun `only a job that waits or runs can be cancelled`() {
        // A second tap on Cancel would otherwise stop the job that comes next
        val open = JobStatus.entries.filter { failed.copy(status = it).canBeCancelled() }

        assertEquals(listOf(JobStatus.QUEUED, JobStatus.RUNNING), open)
    }
}
