package com.splitandmerge.mkvslice.ui.progress

import com.splitandmerge.mkvslice.data.db.entity.JobEntity
import com.splitandmerge.mkvslice.data.db.entity.PartEntity
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import com.splitandmerge.mkvslice.domain.model.PartStatus
import com.splitandmerge.mkvslice.domain.progress.JobPhaseHint
import com.splitandmerge.mkvslice.service.jobNotificationText
import com.splitandmerge.mkvslice.service.jobNotificationTitle
import com.splitandmerge.mkvslice.service.percentOfFiles
import com.splitandmerge.mkvslice.ui.progress.PieceState.DONE
import com.splitandmerge.mkvslice.ui.progress.PieceState.FAILED
import com.splitandmerge.mkvslice.ui.progress.PieceState.RUNNING
import com.splitandmerge.mkvslice.ui.progress.PieceState.WAITING
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PiecesTest {

    private fun job(type: JobType, status: JobStatus = JobStatus.RUNNING, pct: Int = 0, parts: Int? = 3, id: String = "job", at: Long = 0) = JobEntity(
        id = id, type = type, createdAt = at, updatedAt = at, status = status, progressPct = pct, sourceUri = "", outputDirUri = "",
        outputBaseName = "Film $id", outputContainer = ".mkv", totalParts = parts
    )

    private fun part(index: Int, status: PartStatus) = PartEntity(
        id = "$index", jobId = "job", index = index, name = "Film.part00$index.mkv", startSec = (index - 1) * 60.0, endSec = index * 60.0,
        sizeBytes = 1_000_000L, status = status
    )

    private fun states(job: JobEntity, parts: List<PartEntity> = emptyList(), hint: JobPhaseHint? = null, exact: Boolean = false) =
        piecesOf(job, parts, hint, exact).map { it.state }

    @Test
    fun `a split shows its parts as they are made`() {
        val parts = listOf(part(1, PartStatus.DONE), part(2, PartStatus.RUNNING))
        val pieces = piecesOf(job(JobType.SPLIT), parts, null, false)
        assertEquals(listOf(DONE, RUNNING, WAITING), pieces.map { it.state })
        assertEquals(listOf("Part 1", "Part 2", "Part 3"), pieces.map { it.name })
        assertTrue(pieces[0].note, pieces[0].note.startsWith("0:00 to 1:00 · ") && pieces[0].note.endsWith(" · done"))
        assertEquals(listOf(DONE, FAILED, WAITING), states(job(JobType.SPLIT, JobStatus.FAILED), parts))
        assertEquals(listOf(WAITING, WAITING, WAITING), states(job(JobType.SPLIT, JobStatus.QUEUED)))
    }

    @Test
    fun `a split has no parts to show before the app knows where to cut`() {
        assertEquals(emptyList<PieceState>(), states(job(JobType.SPLIT), hint = JobPhaseHint.Analyzing))
        assertEquals(emptyList<PieceState>(), states(job(JobType.SPLIT, parts = null)))
        // A split that goes on after a stop has finished parts already
        assertEquals(listOf(DONE, RUNNING, WAITING), states(job(JobType.SPLIT), listOf(part(1, PartStatus.DONE)), JobPhaseHint.Analyzing))
    }

    @Test
    fun `a merge shows its steps, or its parts when they are put together in one go`() {
        assertEquals(listOf(RUNNING, WAITING, WAITING), states(job(JobType.MERGE, pct = 10)))
        assertEquals(listOf(DONE, RUNNING, WAITING), states(job(JobType.MERGE, pct = 40)))
        assertEquals(listOf(DONE, DONE, RUNNING), states(job(JobType.MERGE, pct = 90)))
        val parts = (1..3).map { part(it, PartStatus.PENDING) }
        assertEquals(listOf(DONE, RUNNING, WAITING), states(job(JobType.MERGE, pct = 50), parts, exact = true))
    }

    @Test
    fun `smooth seeking shows its steps`() {
        assertEquals(listOf(DONE, RUNNING, WAITING, WAITING), states(job(JobType.SMOOTH), hint = JobPhaseHint.Checking))
        assertEquals(listOf(DONE, DONE, RUNNING, WAITING), states(job(JobType.SMOOTH)))
        assertEquals(emptyList<PieceState>(), states(job(JobType.SMOOTH, JobStatus.FAILED)))
    }

    @Test
    fun `a waiting job knows its place`() {
        val running = job(JobType.SPLIT, pct = 60, id = "a", at = 5)
        val first = job(JobType.MERGE, JobStatus.QUEUED, id = "b", at = 1)
        val second = job(JobType.SPLIT, JobStatus.QUEUED, id = "c", at = 2)
        val done = job(JobType.SPLIT, JobStatus.DONE, id = "d", at = 0)
        val jobs = listOf(second, first, running, done)
        assertEquals(WaitingLine(2, "Film a", JobType.SPLIT, 60, true), waitingLine(jobs, "b"))
        assertEquals(WaitingLine(3, "Film a", JobType.SPLIT, 60, true), waitingLine(jobs, "c"))
        assertNull(waitingLine(jobs, "a"))
        assertNull(waitingLine(listOf(first, done), "b"))
        assertEquals("Next in line", placeText(null))
        assertEquals("Starts when \"Film a\" is done.", startsText(waitingLine(jobs, "b")))
        assertEquals("2 jobs come before it.", startsText(waitingLine(jobs, "c")))
    }

    @Test
    fun `places have the right ending`() {
        assertEquals(listOf("1st", "2nd", "3rd", "4th", "11th", "12th", "13th", "21st", "22nd"), listOf(1, 2, 3, 4, 11, 12, 13, 21, 22).map(::placeWord))
    }

    @Test
    fun `speed is a figure and its unit`() {
        assertEquals("118" to "MB/s", speedFigure("118 MB/s"))
        assertEquals("1.5x" to "speed", speedFigure("1.5x"))
    }

    @Test
    fun `the notification names the job and the part`() {
        assertEquals("Film job · part 2 of 3", jobNotificationText(job(JobType.SPLIT), 1))
        assertEquals("Film job · part 3 of 3", jobNotificationText(job(JobType.SPLIT), 3))
        assertEquals("Film job", jobNotificationText(job(JobType.SPLIT, parts = null), 0))
        assertEquals("Film job", jobNotificationText(job(JobType.MERGE), 0))
    }

    @Test
    fun `the notification says how much is done, for every kind of job`() {
        assertEquals("Splitting · 45%", jobNotificationTitle(JobType.SPLIT, 45))
        assertEquals("Merging · 1%", jobNotificationTitle(JobType.MERGE, 1))
        assertEquals("Setting default tracks · 50%", jobNotificationTitle(JobType.SET_DEFAULT_TRACKS, 50))
        assertEquals("Smooth seeking · 100%", jobNotificationTitle(JobType.SMOOTH, 100))
        assertEquals("Merging", jobNotificationTitle(JobType.MERGE, 0))
        assertEquals("Video Splitter", jobNotificationTitle(null, 0))
    }

    @Test
    fun `several files count together in the notification`() {
        assertEquals(0, percentOfFiles(0, 4, 0))
        assertEquals(12, percentOfFiles(0, 4, 50))
        assertEquals(50, percentOfFiles(2, 4, 0))
        assertEquals(100, percentOfFiles(3, 4, 100))
        assertEquals(40, percentOfFiles(0, 1, 40))
        assertEquals(0, percentOfFiles(0, 0, 40))
    }
}
