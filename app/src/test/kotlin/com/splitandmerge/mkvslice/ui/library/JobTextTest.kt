package com.splitandmerge.mkvslice.ui.library

import com.splitandmerge.mkvslice.domain.model.Job
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class JobTextTest {

    private val zone = ZoneOffset.UTC
    private fun at(day: Int, hour: Int, minute: Int = 0) =
        LocalDateTime.of(2026, 12, day, hour, minute).toInstant(zone).toEpochMilli()

    private fun job(type: JobType, status: JobStatus = JobStatus.DONE) = Job(
        id = "j", type = type, status = status, createdAt = 0, updatedAt = 0,
        inputPathUri = "", outputPathUri = "", outputBaseName = "Film"
    )

    @Test
    fun aRowSaysWhatWasDoneWithHowMuchAndWhen() {
        val split = job(JobType.SPLIT).copy(totalParts = 4, bytes = 5L * 1024 * 1024 * 1024)
        assertTrue(jobLine(split, "18:02").startsWith("Split into 4 · 5"))
        assertTrue(jobLine(split, "18:02").endsWith(" · 18:02"))
        assertEquals("Merge of 3 · 18:02", jobLine(job(JobType.MERGE).copy(files = 3), "18:02"))
        assertEquals("Default tracks · 12 files · 18:02", jobLine(job(JobType.SET_DEFAULT_TRACKS).copy(files = 12), "18:02"))
        assertEquals("Smooth seeking · 18:02", jobLine(job(JobType.SMOOTH), "18:02"))
    }

    @Test
    fun aRunningJobSaysWhatItIsAtAndHowLongItTakes() {
        val split = job(JobType.SPLIT, JobStatus.RUNNING).copy(totalParts = 3, finishedParts = 1, etaSeconds = 240)
        assertEquals("Splitting part 2 of 3 · 4 min left", jobLine(split, "18:02"))
        // All parts are there and only the last step is missing, so there is no part 4 of 3
        assertEquals("Splitting part 3 of 3", jobNow(split.copy(finishedParts = 3, etaSeconds = null)))
        assertEquals("Merging", jobNow(job(JobType.MERGE, JobStatus.RUNNING)))
    }

    @Test
    fun theTimeLeftIsOnlyToldWhenItIsKnown() {
        assertNull(timeLeft(0))
        assertNull(timeLeft(-1))
        assertEquals("40 s left", timeLeft(40))
        assertEquals("1 h 5 min left", timeLeft(3900))
    }

    @Test
    fun jobsAreListedByDay() {
        val now = at(27, 21)
        assertEquals("Today", jobDay(at(27, 1), now, zone))
        assertEquals("Yesterday", jobDay(at(26, 23, 59), now, zone))
        assertEquals("20:14", jobTime(at(27, 20, 14), now, zone))
        assertEquals("Yesterday 20:14", jobTime(at(26, 20, 14), now, zone))
        assertEquals("yesterday at 20:14", jobMoment(at(26, 20, 14), now, zone))
        assertEquals("at 20:14", jobMoment(at(27, 20, 14), now, zone))
        assertTrue(jobMoment(at(3, 20, 14), now, zone).startsWith("on 3 "))
    }

    @Test
    fun everyJobIsFoundUnderOneFilterBesidesAll() {
        JobStatus.entries.forEach { status ->
            val job = job(JobType.SPLIT, status)
            assertTrue(JobFilter.ALL.matches(job))
            assertEquals(1, JobFilter.entries.count { it != JobFilter.ALL && it.matches(job) })
        }
        // A waiting job is on its way too
        assertTrue(JobFilter.RUNNING.matches(job(JobType.SPLIT, JobStatus.QUEUED)))
        assertFalse(JobFilter.FAILED.matches(job(JobType.SPLIT, JobStatus.CANCELLED)))
    }
}
