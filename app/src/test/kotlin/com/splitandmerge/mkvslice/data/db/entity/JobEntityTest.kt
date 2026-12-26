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
}
