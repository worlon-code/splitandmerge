package com.splitandmerge.mkvslice.ui.smooth

import com.splitandmerge.mkvslice.data.db.entity.JobEntity
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmoothWindowTest {

    private fun job(name: String, status: JobStatus, type: JobType = JobType.SMOOTH, pct: Int = 0, eta: Int? = null, updatedAt: Long = 0) = JobEntity(
        id = name, type = type, createdAt = 0, updatedAt = updatedAt, status = status, progressPct = pct, sourceUri = "content://in",
        outputDirUri = "content://out", outputBaseName = name, outputContainer = ".mkv", etaSeconds = eta
    )

    @Test
    fun `only a running smooth seeking job asks for the window`() {
        assertTrue(wantsSmallWindow(listOf(job("a", JobStatus.DONE), job("b", JobStatus.RUNNING))))
        assertFalse(wantsSmallWindow(listOf(job("a", JobStatus.RUNNING, JobType.SPLIT), job("b", JobStatus.QUEUED))))
        assertFalse(wantsSmallWindow(emptyList()))
    }

    @Test
    fun `it shows the running video, the time left and how many wait`() {
        val state = smoothWindowState(
            listOf(job("next", JobStatus.QUEUED), job("film", JobStatus.RUNNING, pct = 42, eta = 125), job("split", JobStatus.QUEUED, JobType.SPLIT))
        )
        assertEquals(SmoothWindowState("42%", "film", 42, "2m 5s left · 1 more waiting"), state)
    }

    @Test
    fun `it tells how the last video ended`() {
        val old = job("old", JobStatus.DONE, updatedAt = 1)
        assertEquals("Next video…", smoothWindowState(listOf(old, job("next", JobStatus.QUEUED))).headline)
        assertEquals("Done", smoothWindowState(listOf(old)).headline)
        assertEquals("Failed", smoothWindowState(listOf(old, job("new", JobStatus.FAILED, updatedAt = 2))).headline)
        assertEquals("Cancelled", smoothWindowState(listOf(job("new", JobStatus.CANCELLED, updatedAt = 2), old)).headline)
    }
}
