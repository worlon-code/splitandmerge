package com.splitandmerge.mkvslice.ui.library

import android.content.Context
import com.splitandmerge.mkvslice.data.db.DefaultTrackFileResultDao
import com.splitandmerge.mkvslice.data.db.JobDao
import com.splitandmerge.mkvslice.data.db.entity.DefaultTrackFileResultEntity
import com.splitandmerge.mkvslice.data.db.entity.JobEntity
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import com.splitandmerge.mkvslice.platform.io.FileSystem
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The question about a change to a video's tracks that was interrupted half-way. */
@OptIn(ExperimentalCoroutinesApi::class)
class InterruptedChangeTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val jobs = MutableStateFlow(listOf(job(JobStatus.RUNNING)))
    private val jobDao = mockk<JobDao>(relaxed = true)
    private val resultDao = mockk<DefaultTrackFileResultDao>(relaxed = true)
    private val fileSystem = mockk<FileSystem>(relaxed = true)
    private val context = mockk<Context>(relaxed = true)
    private lateinit var journal: File

    private fun job(status: JobStatus) = JobEntity(
        id = "j", type = JobType.SET_DEFAULT_TRACKS, createdAt = 0, updatedAt = 0, status = status, progressPct = 0,
        sourceUri = "", outputDirUri = "", outputBaseName = "a", outputContainer = ".mkv"
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        journal = folder.newFile("defaulttracks_j_0.journal")
        every { jobDao.observeAll() } returns jobs
        every { context.cacheDir } returns folder.root
        coEvery { resultDao.getResultsForJob("j") } returns
            listOf(DefaultTrackFileResultEntity(id = "r", jobId = "j", uri = "content://a", displayName = "a.mkv", createdAt = 0))
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = LibraryViewModel(jobDao, resultDao, fileSystem, context)

    @Test
    fun aJobAtWork_isNotTakenForAnInterruptedOne() = runTest {
        val viewModel = viewModel()
        assertTrue(viewModel.orphanJournals.value.isEmpty())

        jobs.value = listOf(job(JobStatus.FAILED))
        assertEquals(listOf("a.mkv"), viewModel.orphanJournals.value.map { it.displayName })

        // Retry
        jobs.value = listOf(job(JobStatus.RUNNING))
        assertTrue(viewModel.orphanJournals.value.isEmpty())
    }

    @Test
    fun aRollbackThatFails_isTold() = runTest {
        jobs.value = listOf(job(JobStatus.FAILED))
        every { fileSystem.openFileDescriptor("content://a", "rw") } returns null
        val viewModel = viewModel()

        viewModel.performRollback(viewModel.orphanJournals.value.single())

        assertTrue(viewModel.orphanJournals.value.isEmpty())
        assertTrue(viewModel.rollbackMessages.first().startsWith("a.mkv could not be rolled back"))
        assertTrue("the original bytes are kept", journal.exists())
    }

    @Test
    fun theJournalOfADeletedJob_isRemoved() = runTest {
        jobs.value = emptyList()
        coEvery { resultDao.getResultsForJob("j") } returns emptyList()

        assertTrue(viewModel().orphanJournals.value.isEmpty())
        assertFalse(journal.exists())
    }

    @Test
    fun severalChanges_areAskedAboutOneAtATime_andDismissLeavesTheVideoAlone() = runTest {
        val other = folder.newFile("defaulttracks_j_1.journal")
        coEvery { resultDao.getResultsForJob("j") } returns listOf("a", "b").map {
            DefaultTrackFileResultEntity(id = it, jobId = "j", uri = "content://$it", displayName = "$it.mkv", createdAt = 0)
        }
        jobs.value = listOf(job(JobStatus.FAILED))
        val viewModel = viewModel()
        assertEquals(setOf("a.mkv", "b.mkv"), viewModel.orphanJournals.value.map { it.displayName }.toSet())

        // The dialog is about the first of them
        val first = viewModel.orphanJournals.value.first()
        viewModel.dismissOrphanDialog(first)
        val second = viewModel.orphanJournals.value.single()
        assertTrue(second.displayName != first.displayName)
        viewModel.dismissOrphanDialog(second)
        assertTrue(viewModel.orphanJournals.value.isEmpty())

        // It doesn't ask again when the list changes, and nothing was written or thrown away
        jobs.value = listOf(job(JobStatus.CANCELLED))
        assertTrue(viewModel.orphanJournals.value.isEmpty())
        assertTrue(journal.exists() && other.exists())
        verify(exactly = 0) { fileSystem.openFileDescriptor(any(), any()) }
    }
}
