package com.splitandmerge.mkvslice.ui.star

import com.splitandmerge.mkvslice.data.settings.SettingsState
import com.splitandmerge.mkvslice.domain.model.JobStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AsksForStarTest {

    private fun asks(asked: Int, version: Int = 21, isFirstRun: Boolean = false, jobs: List<JobStatus> = emptyList()) =
        asksForStar(SettingsState(starAskedVersionCode = asked), version, isFirstRun, jobs)

    @Test
    fun `asks once after each update`() {
        assertTrue("an update from a version that never asked", asks(asked = 0))
        assertFalse("already asked in this version", asks(asked = 21))
        assertTrue("the next update", asks(asked = 21, version = 22))
        assertFalse("an older version put back", asks(asked = 22))
    }

    @Test
    fun `leaves a new installation to the tour`() = assertFalse(asks(asked = 0, isFirstRun = true))

    @Test
    fun `waits while a job runs or waits`() {
        assertFalse(asks(asked = 0, jobs = listOf(JobStatus.DONE, JobStatus.RUNNING)))
        assertFalse(asks(asked = 0, jobs = listOf(JobStatus.QUEUED)))
        assertTrue(asks(asked = 0, jobs = listOf(JobStatus.DONE, JobStatus.FAILED)))
    }
}
