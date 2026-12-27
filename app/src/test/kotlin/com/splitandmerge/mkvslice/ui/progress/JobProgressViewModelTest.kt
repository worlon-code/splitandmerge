package com.splitandmerge.mkvslice.ui.progress

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import com.splitandmerge.mkvslice.data.db.JobDao
import com.splitandmerge.mkvslice.domain.model.PartStatus
import com.splitandmerge.mkvslice.data.db.entity.PartEntity
import com.splitandmerge.mkvslice.data.db.entity.JobEntity
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import com.splitandmerge.mkvslice.domain.progress.JobPhaseHint
import com.splitandmerge.mkvslice.domain.progress.JobProgressTracker
import kotlinx.coroutines.flow.flowOf
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class JobProgressViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val mockDao = mockk<JobDao>(relaxed = true)
    private val mockContext = mockk<Context>(relaxed = true)
    private val jobProgressTracker = JobProgressTracker()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { mockDao.observeAll() } returns flowOf(emptyList())
        coEvery { mockDao.getById(any()) } returns null
        coEvery { mockDao.getPartsForJob(any()) } returns emptyList()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `when phaseHint is Analyzing and jobType is SPLIT and status is RUNNING, state phaseHint is Analyzing and statusMessage matches`() = runTest {
        val jobId = "job_split"
        val jobEntity = JobEntity(
            id = jobId,
            type = JobType.SPLIT,
            createdAt = 1000L,
            updatedAt = 1000L,
            status = JobStatus.RUNNING,
            outputBaseName = "test_split",
            outputContainer = ".mkv",
            sourceUri = "content://source",
            outputDirUri = "content://out",
            progressPct = 10
        )
        every { mockDao.observeById(jobId) } returns MutableStateFlow(jobEntity)
        
        jobProgressTracker.setPhaseHint(jobId, JobPhaseHint.Analyzing)
        
        val viewModel = JobProgressViewModel(
            savedStateHandle = SavedStateHandle(mapOf("jobId" to jobId)),
            jobDao = mockDao,
            jobProgressTracker = jobProgressTracker,
            partModeDetector = mockk(relaxed = true),
            context = mockContext
        )
        
        val state = viewModel.state.first { it.jobId == jobId }
        assertEquals(JobPhaseHint.Analyzing, state.phaseHint)
        assertEquals("Finding where to cut…", state.phaseLabel)
    }

    @Test
    fun `when phaseHint is Analyzing and jobType is MERGE, state phaseHint is null`() = runTest {
        val jobId = "job_merge"
        val jobEntity = JobEntity(
            id = jobId,
            type = JobType.MERGE,
            createdAt = 1000L,
            updatedAt = 1000L,
            status = JobStatus.RUNNING,
            outputBaseName = "test_merge",
            outputContainer = ".mkv",
            sourceUri = "content://source",
            outputDirUri = "content://out",
            progressPct = 10
        )
        every { mockDao.observeById(jobId) } returns MutableStateFlow(jobEntity)
        
        jobProgressTracker.setPhaseHint(jobId, JobPhaseHint.Analyzing)
        
        val viewModel = JobProgressViewModel(
            savedStateHandle = SavedStateHandle(mapOf("jobId" to jobId)),
            jobDao = mockDao,
            jobProgressTracker = jobProgressTracker,
            partModeDetector = mockk(relaxed = true),
            context = mockContext
        )
        
        // The parts are looked at on another thread, so the state is not there at once
        val state = viewModel.state.first { it.jobId == jobId }
        assertNull(state.phaseHint)
    }

    @Test
    fun `when phaseHint is null, state phaseHint is null`() = runTest {
        val jobId = "job_null_hint"
        val jobEntity = JobEntity(
            id = jobId,
            type = JobType.SPLIT,
            createdAt = 1000L,
            updatedAt = 1000L,
            status = JobStatus.RUNNING,
            outputBaseName = "test_split_null",
            outputContainer = ".mkv",
            sourceUri = "content://source",
            outputDirUri = "content://out",
            progressPct = 10
        )
        every { mockDao.observeById(jobId) } returns MutableStateFlow(jobEntity)
        
        jobProgressTracker.setPhaseHint(jobId, null)
        
        val viewModel = JobProgressViewModel(
            savedStateHandle = SavedStateHandle(mapOf("jobId" to jobId)),
            jobDao = mockDao,
            jobProgressTracker = jobProgressTracker,
            partModeDetector = mockk(relaxed = true),
            context = mockContext
        )
        
        val state = viewModel.state.first { it.jobId == jobId }
        assertNull(state.phaseHint)
    }

    private fun part(index: Int, status: PartStatus) = PartEntity(
        id = "$index", jobId = "job", index = index, name = "$index.mkv", startSec = 0.0, endSec = 1.0, status = status
    )

    @Test
    fun `the label names the part that is being made`() {
        assertEquals(1, currentPart(emptyList(), 3))
        assertEquals(2, currentPart(listOf(part(1, PartStatus.DONE), part(2, PartStatus.RUNNING)), 3))
        assertEquals(3, currentPart(listOf(part(1, PartStatus.DONE), part(2, PartStatus.DONE)), 3))
        assertEquals(3, currentPart((1..3).map { part(it, PartStatus.DONE) }, 3))
    }

    @Test
    fun `the label of a merge goes with its percentage`() {
        assertEquals("Step 1 of 3 · Copying part 1 of 3", mergeLabel(0, 3, false))
        assertEquals("Step 1 of 3 · Copying part 3 of 3", mergeLabel(32, 3, false))
        assertEquals("Step 2 of 3 · Joining the parts", mergeLabel(33, 3, false))
        assertEquals("Step 3 of 3 · Saving the new file", mergeLabel(66, 3, false))
        // Exact parts are put together in one go
        assertEquals("Part 1 of 3", mergeLabel(0, 3, true))
        assertEquals("Part 2 of 3", mergeLabel(50, 3, true))
        assertEquals("Part 3 of 3", mergeLabel(100, 3, true))
    }

    @Test
    fun `a smooth seeking job says which of its steps it is at`() = runTest {
        every { mockDao.observeById("job_smooth") } returns MutableStateFlow(
            JobEntity(
                id = "job_smooth", type = JobType.SMOOTH, createdAt = 1000L, updatedAt = 1000L, status = JobStatus.RUNNING,
                outputBaseName = "Film (smooth)", outputContainer = ".mkv", sourceUri = "content://source",
                outputDirUri = "content://out", progressPct = 10
            )
        )
        fun label(hint: JobPhaseHint?) {
            jobProgressTracker.setPhaseHint("job_smooth", hint)
        }
        val viewModel = JobProgressViewModel(
            savedStateHandle = SavedStateHandle(mapOf("jobId" to "job_smooth")),
            jobDao = mockDao,
            jobProgressTracker = jobProgressTracker,
            partModeDetector = mockk(relaxed = true),
            context = mockContext
        )
        for ((hint, text) in listOf(
            JobPhaseHint.Analyzing to "Looking at the video",
            null to "Re-encoding the picture",
            JobPhaseHint.Finalizing to "Putting the tracks together"
        )) {
            label(hint)
            assertEquals(text, viewModel.state.first { it.jobId == "job_smooth" && it.phaseLabel == text }.phaseLabel)
        }
    }
}
