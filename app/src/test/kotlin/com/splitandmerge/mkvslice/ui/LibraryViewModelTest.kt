package com.splitandmerge.mkvslice.ui

import android.content.Context
import android.content.Intent
import com.splitandmerge.mkvslice.data.db.FinishedPartCount
import com.splitandmerge.mkvslice.data.db.JobDao
import com.splitandmerge.mkvslice.data.db.entity.JobEntity
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import com.splitandmerge.mkvslice.service.JobService
import com.splitandmerge.mkvslice.ui.library.LibraryIntent
import com.splitandmerge.mkvslice.ui.library.LibraryViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.unmockkConstructor
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val mockDao = mockk<JobDao>(relaxed = true)
    private val mockDefaultTrackFileResultDao = mockk<com.splitandmerge.mkvslice.data.db.DefaultTrackFileResultDao>(relaxed = true)
    private val mockFileSystem = mockk<com.splitandmerge.mkvslice.platform.io.FileSystem>(relaxed = true)
    private val mockContext = mockk<Context>(relaxed = true)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { mockContext.cacheDir } returns java.io.File(".")
        every { mockDao.observeFinishedParts() } returns flowOf(emptyList())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun testMockJobsAreLoadedOnInit() = runTest {
        val mockJobs = listOf(
            JobEntity(
                id = "1", type = JobType.SPLIT, 
                createdAt = 1718150400000L, updatedAt = 1718150400000L, 
                status = JobStatus.DONE, 
                progressPct = 100, sourceUri = "", outputDirUri = "", 
                outputBaseName = "Kantara Chapter 1 (2024)", outputContainer = ".mkv"
            )
        )
        every { mockDao.observeAll() } returns flowOf(mockJobs)
        val viewModel = LibraryViewModel(mockDao, mockDefaultTrackFileResultDao, mockFileSystem, mockContext)
        val jobs = viewModel.jobs.first()
        assertNotNull(jobs)
        assertEquals(1, jobs.size)
        assertEquals("Kantara Chapter 1 (2024)", jobs[0].outputBaseName)
    }

    @Test
    fun testRowTappedIntentTransitionsCorrectly() = runTest {
        val runningJob = JobEntity(
            id = "run-1", type = JobType.SPLIT, 
            createdAt = 100L, updatedAt = 100L, 
            status = JobStatus.RUNNING, 
            progressPct = 50, sourceUri = "", outputDirUri = "", 
            outputBaseName = "Test Run", outputContainer = ".mkv"
        )
        val doneMergeJob = JobEntity(
            id = "done-merge", type = JobType.MERGE, 
            createdAt = 100L, updatedAt = 100L, 
            status = JobStatus.DONE, 
            progressPct = 100, sourceUri = "", outputDirUri = "", 
            outputBaseName = "Test Merge", outputContainer = ".mkv"
        )
        val failedJob = JobEntity(
            id = "failed-1", type = JobType.SPLIT, 
            createdAt = 100L, updatedAt = 100L, 
            status = JobStatus.FAILED, 
            progressPct = 10, sourceUri = "", outputDirUri = "", 
            outputBaseName = "Test Fail", outputContainer = ".mkv"
        )

        coEvery { mockDao.getById("run-1") } returns runningJob
        coEvery { mockDao.getById("done-merge") } returns doneMergeJob
        coEvery { mockDao.getById("failed-1") } returns failedJob
        every { mockDao.observeAll() } returns flowOf(emptyList())

        val viewModel = LibraryViewModel(mockDao, mockDefaultTrackFileResultDao, mockFileSystem, mockContext)

        // Test RUNNING -> Progress
        viewModel.handleIntent(LibraryIntent.RowTapped("run-1"))
        val cmd1 = viewModel.navigationEvents.first()
        assertEquals(LibraryViewModel.NavCommand.ToProgress("run-1"), cmd1)

        // Test DONE MERGE -> Merge Result
        viewModel.handleIntent(LibraryIntent.RowTapped("done-merge"))
        val cmd2 = viewModel.navigationEvents.first()
        assertEquals(LibraryViewModel.NavCommand.ToMergeResult("done-merge"), cmd2)

        // Test FAILED -> Detail Sheet
        viewModel.handleIntent(LibraryIntent.RowTapped("failed-1"))
        val cmd3 = viewModel.navigationEvents.first()
        assertEquals(LibraryViewModel.NavCommand.ToDetailSheet("failed-1", JobStatus.FAILED), cmd3)
    }

    @Test
    fun testRetryRunsTheSameJobAgain() = runTest {
        every { mockDao.observeAll() } returns flowOf(emptyList())

        val viewModel = LibraryViewModel(mockDao, mockDefaultTrackFileResultDao, mockFileSystem, mockContext)
        viewModel.handleIntent(LibraryIntent.RetryJob("old-merge"))

        coVerify { mockDao.requeueJob("old-merge", any()) }
        // No second job next to the failed one
        coVerify(exactly = 0) { mockDao.upsert(any()) }
    }

    @Test
    fun testResumeKeepsTheFinishedParts() = runTest {
        every { mockDao.observeAll() } returns flowOf(emptyList())

        val viewModel = LibraryViewModel(mockDao, mockDefaultTrackFileResultDao, mockFileSystem, mockContext)
        viewModel.handleIntent(LibraryIntent.ResumeJob("stopped"))

        coVerify { mockDao.requeueJob("stopped", any(), resume = true) }
    }

    @Test
    fun testOnlySplitsWithAFolderOfTheirOwnCanBeResumed() = runTest {
        fun job(id: String, type: JobType, folder: String?) = JobEntity(
            id = id, type = type, createdAt = 1L, updatedAt = 1L, status = JobStatus.CANCELLED, progressPct = 40,
            sourceUri = "", outputDirUri = "", outputBaseName = id, outputContainer = ".mkv", totalParts = 5,
            outputUri = folder
        )
        every { mockDao.observeAll() } returns flowOf(
            listOf(
                job("split", JobType.SPLIT, "content://folder"),
                job("older split", JobType.SPLIT, null),
                job("merge", JobType.MERGE, "content://file")
            )
        )
        every { mockDao.observeFinishedParts() } returns flowOf(
            listOf("split", "older split", "merge").map { FinishedPartCount(it, 3) }
        )

        val viewModel = LibraryViewModel(mockDao, mockDefaultTrackFileResultDao, mockFileSystem, mockContext)
        val jobs = viewModel.state.first { !it.isInitialLoad }.jobs

        assertEquals(listOf(3, 0, 0), jobs.map { it.finishedParts })
        assertEquals(5, jobs[0].totalParts)
    }

    @Test
    fun testDeleteJobIntentDeletesRow() = runTest {
        every { mockDao.observeAll() } returns flowOf(emptyList())
        val viewModel = LibraryViewModel(mockDao, mockDefaultTrackFileResultDao, mockFileSystem, mockContext)
        viewModel.handleIntent(LibraryIntent.DeleteJob("job-to-delete"))
        coVerify { mockDao.deleteById("job-to-delete") }
    }

    @Test
    fun clearFinishedOnlyTakesFinishedJobsOffTheList() = runTest {
        every { mockDao.observeAll() } returns flowOf(emptyList())
        val viewModel = LibraryViewModel(mockDao, mockDefaultTrackFileResultDao, mockFileSystem, mockContext)
        viewModel.handleIntent(LibraryIntent.ClearFinished)
        coVerify { mockDao.deleteFinished() }
        coVerify(exactly = 0) { mockDao.deleteById(any()) }
        verify(exactly = 0) { mockFileSystem.delete(any()) }
    }

    @Test
    fun severalJobsAreDeletedInOneGoAndNoFileIsTouched() = runTest {
        every { mockDao.observeAll() } returns flowOf(emptyList())
        val viewModel = LibraryViewModel(mockDao, mockDefaultTrackFileResultDao, mockFileSystem, mockContext)
        val ids = List(501) { "job $it" }
        viewModel.handleIntent(LibraryIntent.DeleteJobs(ids))
        coVerify(exactly = 1) { mockDao.deleteEnded(ids.take(500)) }
        coVerify(exactly = 1) { mockDao.deleteEnded(ids.drop(500)) }
        verify(exactly = 0) { mockFileSystem.delete(any()) }
    }

    @Test
    fun severalJobsAreCancelledWithOneRequest() = runTest {
        every { mockDao.observeAll() } returns flowOf(emptyList())
        val viewModel = LibraryViewModel(mockDao, mockDefaultTrackFileResultDao, mockFileSystem, mockContext)
        mockkConstructor(Intent::class)
        try {
            every { anyConstructed<Intent>().setAction(any()) } returns mockk()
            every { anyConstructed<Intent>().putExtra(any<String>(), any<Array<String>>()) } returns mockk()
            viewModel.handleIntent(LibraryIntent.CancelJobs(listOf("a", "b")))
            verify(exactly = 1) {
                anyConstructed<Intent>().putExtra(JobService.EXTRA_JOB_IDS, match<Array<String>> { it.toList() == listOf("a", "b") })
            }
        } finally {
            unmockkConstructor(Intent::class)
        }
        verify(exactly = 1) { mockContext.startService(any()) }
        coVerify(exactly = 0) { mockDao.deleteEnded(any()) }
    }

    @Test
    fun test_init_isInitialLoadTrue() = runTest {
        val flow = kotlinx.coroutines.flow.MutableSharedFlow<List<JobEntity>>()
        every { mockDao.observeAll() } returns flow
        val viewModel = LibraryViewModel(mockDao, mockDefaultTrackFileResultDao, mockFileSystem, mockContext)
        val currentState = viewModel.state.value
        assertEquals(true, currentState.isInitialLoad)
        assertEquals(0, currentState.jobs.size)
    }

    @Test
    fun test_afterFirstEmit_isInitialLoadFalse() = runTest {
        val mockJobs = listOf(
            JobEntity(
                id = "1", type = JobType.SPLIT, 
                createdAt = 1718150400000L, updatedAt = 1718150400000L, 
                status = JobStatus.DONE, 
                progressPct = 100, sourceUri = "", outputDirUri = "", 
                outputBaseName = "Kantara Chapter 1 (2024)", outputContainer = ".mkv"
            )
        )
        every { mockDao.observeAll() } returns flowOf(mockJobs)
        val viewModel = LibraryViewModel(mockDao, mockDefaultTrackFileResultDao, mockFileSystem, mockContext)
        val stateVal = viewModel.state.first()
        assertEquals(false, stateVal.isInitialLoad)
        assertEquals(1, stateVal.jobs.size)
    }

    @Test
    fun test_emptyList_isInitialLoadFalse_emptyState() = runTest {
        every { mockDao.observeAll() } returns flowOf(emptyList())
        val viewModel = LibraryViewModel(mockDao, mockDefaultTrackFileResultDao, mockFileSystem, mockContext)
        val stateVal = viewModel.state.first()
        assertEquals(false, stateVal.isInitialLoad)
        assertEquals(0, stateVal.jobs.size)
    }
}
