package com.splitandmerge.mkvslice.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.splitandmerge.mkvslice.data.db.entity.JobEntity
import com.splitandmerge.mkvslice.data.db.entity.PartEntity
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import com.splitandmerge.mkvslice.domain.model.PartStatus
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
        // Retry copies these rows into the new job, so they must survive
        assertEquals(listOf("part"), dao.getPartsForJob("job").map { it.id })
    }
}
