package com.splitandmerge.mkvslice.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.splitandmerge.mkvslice.data.db.entity.DefaultTrackFileResultEntity
import com.splitandmerge.mkvslice.data.db.entity.JobEntity
import com.splitandmerge.mkvslice.data.db.entity.PartEntity
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import com.splitandmerge.mkvslice.domain.model.PartStatus
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class JobDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: JobDao

    @Before
    fun setUp() {
        val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        dao = db.jobDao()
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun markingAJobAsFailedKeepsItsParts() = runBlocking {
        val job = JobEntity(
            id = "job",
            type = JobType.MERGE,
            createdAt = 1L,
            updatedAt = 1L,
            status = JobStatus.RUNNING,
            progressPct = 0,
            sourceUri = "content://source",
            outputDirUri = "content://out",
            outputBaseName = "out",
            outputContainer = ".mkv"
        )
        dao.upsert(job)
        dao.upsertPart(
            PartEntity(
                id = "part", jobId = "job", index = 1, name = "part001.mkv", sourceUri = "content://part",
                startSec = 0.0, endSec = 0.0, status = PartStatus.PENDING
            )
        )

        dao.upsert(job.copy(status = JobStatus.FAILED, errorMessage = "no space"))

        assertEquals(JobStatus.FAILED, dao.getById("job")?.status)
        assertEquals("no space", dao.getById("job")?.errorMessage)
        // Retry reads these rows again, so they must survive
        assertEquals(listOf("part"), dao.getPartsForJob("job").map { it.id })
    }

    @Test
    fun aNewJobIsNeverSeenWithoutItsFiles() = runBlocking {
        val job = JobEntity(
            id = "job", type = JobType.MERGE, createdAt = 1L, updatedAt = 1L, status = JobStatus.QUEUED,
            progressPct = 0, sourceUri = "", outputDirUri = "content://out", outputBaseName = "out",
            outputContainer = ".mkv"
        )
        val parts = (1..3).map {
            PartEntity(
                id = "part$it", jobId = "job", index = it, name = "Part $it", sourceUri = "content://part$it",
                startSec = 0.0, endSec = 0.0, status = PartStatus.PENDING
            )
        }

        dao.insertJobWithFiles(job, parts)

        assertEquals("job", dao.nextQueued()?.id)
        assertEquals(listOf("part1", "part2", "part3"), dao.getPartsForJob("job").map { it.id })

        // A row that can't be saved takes the whole job with it, instead of leaving half a job behind
        val orphan = parts[0].copy(id = "orphan", jobId = "no such job")
        try {
            dao.insertJobWithFiles(job.copy(id = "job2"), listOf(orphan))
            org.junit.Assert.fail("the orphan part should have been refused")
        } catch (expected: android.database.sqlite.SQLiteConstraintException) {
        }
        assertEquals(null, dao.getById("job2"))
    }

    private fun failedJob(type: JobType) = JobEntity(
        id = "job", type = type, createdAt = 1L, updatedAt = 1L, status = JobStatus.FAILED, progressPct = 40,
        errorMessage = "no space", sourceUri = "", outputDirUri = "content://out", outputBaseName = "out",
        outputContainer = ".mkv"
    )

    private fun part(id: String) = PartEntity(
        id = id, jobId = "job", index = 1, name = "$id.mkv", sourceUri = "content://$id",
        startSec = 0.0, endSec = 0.0, status = PartStatus.FAILED
    )

    @Test
    fun retryingAMergeKeepsTheSameJobAndItsParts() = runBlocking {
        dao.insertJobWithFiles(failedJob(JobType.MERGE), parts = listOf(part("a")))

        dao.requeueJob("job", now = 5L)

        val job = dao.nextQueued()
        assertEquals("job", job?.id)
        assertEquals(0, job?.progressPct)
        assertEquals(null, job?.errorMessage)
        assertEquals(1, dao.observeAll().first().size)
        assertEquals(listOf(PartStatus.PENDING), dao.getPartsForJob("job").map { it.status })
    }

    @Test
    fun retryingASplitDropsThePartsOfTheLastRun() = runBlocking {
        dao.insertJobWithFiles(failedJob(JobType.SPLIT), parts = listOf(part("a")))

        dao.requeueJob("job", now = 5L)

        assertEquals(JobStatus.QUEUED, dao.getById("job")?.status)
        assertEquals(0, dao.getPartsForJob("job").size)
    }

    @Test
    fun resumingASplitKeepsItsFolderAndParts() = runBlocking {
        val finished = part("a").copy(status = PartStatus.DONE)
        dao.insertJobWithFiles(failedJob(JobType.SPLIT).copy(outputUri = "content://folder"), parts = listOf(finished, part("b")))
        assertEquals(listOf(FinishedPartCount("job", 1)), dao.observeFinishedParts().first())

        dao.requeueJob("job", now = 5L, resume = true)

        assertEquals("content://folder", dao.nextQueued()?.outputUri)
        assertEquals(2, dao.getPartsForJob("job").size)

        dao.deleteParts(listOf("b"))
        assertEquals(listOf(finished), dao.getPartsForJob("job"))
        dao.deleteParts(emptyList())
        assertEquals(1, dao.getPartsForJob("job").size)
    }

    @Test
    fun retryingDefaultTracksLeavesFinishedFilesAlone() = runBlocking {
        fun file(id: String, status: String, at: Long) = DefaultTrackFileResultEntity(
            id = id, jobId = "job", uri = "content://$id", displayName = id, status = status, reason = "r", createdAt = at
        )
        dao.insertJobWithFiles(
            failedJob(JobType.SET_DEFAULT_TRACKS),
            defaultTrackResults = listOf(
                file("a", "DONE", 1), file("b", "SKIPPED", 2), file("c", "UNCHANGED", 3), file("d", "FAILED", 4)
            )
        )

        dao.requeueJob("job", now = 5L)

        val rows = db.defaultTrackFileResultDao().getResultsForJob("job")
        assertEquals(listOf("DONE", "PENDING", "UNCHANGED", "PENDING"), rows.map { it.status })
    }

    @Test
    fun clearingFinishedJobsKeepsTheOnesThatCanStillBeRetried() = runBlocking {
        JobStatus.entries.forEach { dao.upsert(failedJob(JobType.SPLIT).copy(id = it.name, status = it)) }
        dao.deleteFinished()
        assertEquals(
            setOf("QUEUED", "RUNNING", "FAILED", "CANCELLED"),
            dao.observeAll().first().map { it.id }.toSet()
        )
    }

    @Test
    fun deletingSeveralJobsLeavesTheOnesAtWorkAndTheRest() = runBlocking {
        JobStatus.entries.forEach { dao.upsert(failedJob(JobType.SPLIT).copy(id = it.name, status = it)) }
        dao.upsert(failedJob(JobType.SPLIT).copy(id = "other"))
        dao.deleteEnded(JobStatus.entries.map { it.name })
        assertEquals(setOf("QUEUED", "RUNNING", "other"), dao.observeAll().first().map { it.id }.toSet())
    }

    @Test
    fun theFilesOfEachJobAreCounted() = runBlocking {
        val split = failedJob(JobType.SPLIT).copy(id = "split")
        val merge = failedJob(JobType.MERGE).copy(id = "merge")
        val tracks = failedJob(JobType.SET_DEFAULT_TRACKS).copy(id = "tracks")
        fun part(id: String, jobId: String, size: Long?) =
            PartEntity(id = id, jobId = jobId, index = 1, name = id, startSec = 0.0, endSec = 1.0, sizeBytes = size, status = PartStatus.DONE)
        dao.insertJobWithFiles(split, parts = listOf(part("a", "split", 100L), part("b", "split", 50L)))
        dao.insertJobWithFiles(merge, parts = listOf(part("c", "merge", null), part("d", "merge", null)))
        dao.insertJobWithFiles(
            tracks,
            defaultTrackResults = listOf(DefaultTrackFileResultEntity(id = "t", jobId = "tracks", uri = "content://t", displayName = "t", createdAt = 1L))
        )
        assertEquals(
            setOf(JobFiles("split", 2, 150L), JobFiles("merge", 2, null), JobFiles("tracks", 1, null)),
            dao.observeJobFiles().first().toSet()
        )
    }

    @Test
    fun aJobThatIsNotOverCannotBeRetried() = runBlocking {
        dao.upsert(failedJob(JobType.SPLIT).copy(status = JobStatus.RUNNING))

        dao.requeueJob("job", now = 5L)

        assertEquals(JobStatus.RUNNING, dao.getById("job")?.status)
    }

    @Test
    fun filesOfAJobThatIsDoneAreNotNeededAnyMore() = runBlocking {
        val result = DefaultTrackFileResultEntity(
            id = "r", jobId = "tracks", uri = "content://tracks", displayName = "tracks.mkv", createdAt = 1L
        )
        dao.insertJobWithFiles(failedJob(JobType.MERGE), parts = listOf(part("a")))
        dao.insertJobWithFiles(failedJob(JobType.SPLIT).copy(id = "split", sourceUri = "content://film"))
        dao.insertJobWithFiles(
            failedJob(JobType.MERGE).copy(id = "done", status = JobStatus.DONE), parts = listOf(part("b").copy(jobId = "done"))
        )
        // A change of the default tracks can be rolled back after it is done
        dao.insertJobWithFiles(
            failedJob(JobType.SET_DEFAULT_TRACKS).copy(id = "tracks", status = JobStatus.DONE),
            defaultTrackResults = listOf(result)
        )

        assertEquals(
            setOf("content://a", "content://film", "content://tracks"),
            dao.filesStillNeeded().filter { it.isNotEmpty() }.toSet()
        )
    }

    /** Cleaning up after a cancelled job must not wait for an answer from the database. */
    @Test
    fun theDatabaseDoesNotAnswerACancelledJob() = runBlocking {
        dao.upsert(failedJob(JobType.SPLIT))
        var answered = false

        launch {
            currentCoroutineContext().cancel()
            dao.getById("job")
            answered = true
        }.join()

        assertEquals(false, answered)
    }
}
