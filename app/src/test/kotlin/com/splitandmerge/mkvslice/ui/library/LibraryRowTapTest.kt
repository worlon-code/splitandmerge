package com.splitandmerge.mkvslice.ui.library

import android.content.Context
import com.splitandmerge.mkvslice.data.db.DefaultTrackFileResultDao
import com.splitandmerge.mkvslice.data.db.JobDao
import com.splitandmerge.mkvslice.data.db.entity.JobEntity
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import com.splitandmerge.mkvslice.platform.io.FileSystem
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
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
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryRowTapTest {

    private val jobDao = mockk<JobDao>(relaxed = true)
    private val context = mockk<Context>(relaxed = true)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        every { jobDao.observeAll() } returns flowOf(emptyList())
        every { context.cacheDir } returns File(System.getProperty("java.io.tmpdir")!!)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun commandFor(status: JobStatus): LibraryViewModel.NavCommand {
        coEvery { jobDao.getById("j") } returns JobEntity(
            id = "j", type = JobType.SPLIT, createdAt = 0, updatedAt = 0, status = status, progressPct = 0,
            sourceUri = "content://a", outputDirUri = "content://b", outputBaseName = "a", outputContainer = ".mkv"
        )
        val viewModel = LibraryViewModel(jobDao, mockk<DefaultTrackFileResultDao>(relaxed = true), mockk<FileSystem>(relaxed = true), context)
        viewModel.handleIntent(LibraryIntent.RowTapped("j"))
        return viewModel.navigationEvents.first()
    }

    @Test
    fun waitingJobOpensSoThatItCanBeCancelled() = runTest {
        assertEquals(LibraryViewModel.NavCommand.ToProgress("j"), commandFor(JobStatus.QUEUED))
    }

    @Test
    fun failedAndCancelledJobsOpenTheirDetails() = runTest {
        for (status in listOf(JobStatus.FAILED, JobStatus.CANCELLED)) {
            assertEquals(LibraryViewModel.NavCommand.ToDetailSheet("j", status), commandFor(status))
        }
    }
}
