package com.splitandmerge.mkvslice.ui.splitmany

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.splitandmerge.mkvslice.data.db.JobDao
import com.splitandmerge.mkvslice.data.db.entity.JobEntity
import com.splitandmerge.mkvslice.data.settings.SettingsRepository
import com.splitandmerge.mkvslice.data.settings.SettingsState
import com.splitandmerge.mkvslice.domain.cleanup.TitleCleaner
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.SplitMode
import com.splitandmerge.mkvslice.domain.storage.OutputFolderValidation
import com.splitandmerge.mkvslice.domain.storage.OutputFolderValidator
import com.splitandmerge.mkvslice.engine.FfprobeEngine
import com.splitandmerge.mkvslice.engine.FormatInfo
import com.splitandmerge.mkvslice.engine.ProbeResult
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SplitManyViewModelTest {

    private val saved = mutableListOf<JobEntity>()
    private val jobDao = mockk<JobDao>(relaxed = true)
    private val titleCleaner = mockk<TitleCleaner>()
    private val settingsRepository = mockk<SettingsRepository>(relaxed = true)
    private val validator = mockk<OutputFolderValidator>()
    private val ffprobeEngine = mockk<FfprobeEngine>()
    private val context = mockk<Context>(relaxed = true)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } answers { mockk(relaxed = true) }
        every { titleCleaner.cleanTitle(any()) } returnsMany listOf("One", "Two", "Three")
        every { settingsRepository.settingsFlow } returns
            flowOf(SettingsState(defaultOutputFolderUri = "content://out", defaultCapGb = 2.0))
        every { validator.validate(any(), any(), any()) } returns OutputFolderValidation.Ok
        coEvery { ffprobeEngine.probe(any()) } returns probeOf(5L * GB)
        coEvery { jobDao.upsert(capture(saved)) } returns Unit
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkAll()
    }

    private fun probeOf(bytes: Long) = ProbeResult(FormatInfo("film.mkv", 0, "matroska", 60.0, bytes, 1000L), emptyList())

    private fun viewModel(vararg uris: String) = SplitManyViewModel(
        SavedStateHandle(mapOf("uris" to uris.joinToString("\n"))),
        jobDao, titleCleaner, settingsRepository, validator, ffprobeEngine, context
    )

    @Test
    fun `each video becomes a job, in the order of the list`() {
        val viewModel = viewModel("content://1", "content://2", "content://3")
        viewModel.updateMode(SplitMode.SIZE_CAP_ONLY)
        viewModel.rename("content://2", " Second ")
        viewModel.start()

        assertEquals(listOf("content://1", "content://2", "content://3"), saved.map { it.sourceUri })
        assertEquals(listOf("One", "Second", "Three"), saved.map { it.outputBaseName })
        assertEquals(saved.sortedBy { it.createdAt }, saved)
        assertEquals(3, saved.map { it.createdAt }.distinct().size)
        assertTrue(saved.all { it.status == JobStatus.QUEUED && it.outputDirUri == "content://out" })
        assertTrue(saved.all { it.targetCapBytes == 2L * GB && it.requestedParts == null && it.leftOutTracks == null })
        assertTrue(viewModel.state.value.isStarted)
        verify(exactly = 1) { context.startForegroundService(any()) }
    }

    @Test
    fun `the whole list starts when the screen closes before the first video is stored`() {
        val stored = CompletableDeferred<Unit>()
        coEvery { jobDao.upsert(capture(saved)) } coAnswers { stored.await() }
        val viewModel = viewModel("content://1", "content://2")
        viewModel.start()
        viewModel.viewModelScope.cancel()
        stored.complete(Unit)

        assertEquals(listOf("content://1", "content://2"), saved.map { it.sourceUri })
        verify(exactly = 1) { context.startForegroundService(any()) }
    }

    @Test
    fun `a file that can't be read is skipped`() {
        coEvery { ffprobeEngine.probe("content://2") } throws IllegalStateException("not a video")
        val viewModel = viewModel("content://1", "content://2")

        assertEquals(VideoCheck.UNREADABLE, viewModel.state.value.videos[1].check)
        assertTrue(viewModel.state.value.canStart)
        viewModel.start()

        assertEquals(listOf("content://1"), saved.map { it.sourceUri })
    }

    @Test
    fun `a video that was taken off the list is not split`() {
        val viewModel = viewModel("content://1", "content://2")
        viewModel.remove("content://1")
        viewModel.start()

        assertEquals(listOf("content://2"), saved.map { it.sourceUri })
    }

    @Test
    fun `too little space for all of them asks first`() {
        every { validator.validate(any(), 10L * GB, any()) } returns OutputFolderValidation.InsufficientSpace(10L * GB, GB)
        val viewModel = viewModel("content://1", "content://2")
        viewModel.start()

        assertEquals(10L * GB, viewModel.state.value.notEnoughSpace?.needed)
        assertTrue(saved.isEmpty())

        viewModel.start(anyway = true)

        assertEquals(2, saved.size)
        assertNull(viewModel.state.value.notEnoughSpace)
    }

    @Test
    fun `a folder that is gone stops the start`() {
        every { validator.validate(any(), any(), any()) } returns OutputFolderValidation.NotReachable
        val viewModel = viewModel("content://1")
        viewModel.start(anyway = true)

        assertEquals(OutputFolderValidation.NotReachable, viewModel.state.value.folderProblem)
        assertTrue(saved.isEmpty())
    }

    @Test
    fun `pressing the button twice adds the videos once`() {
        val viewModel = viewModel("content://1", "content://2")
        viewModel.start()
        viewModel.start()

        assertEquals(2, saved.size)
    }

    @Test
    fun `it can't start without a name, a size, a folder, or while files are being read`() {
        val probe = CompletableDeferred<ProbeResult>()
        coEvery { ffprobeEngine.probe(any()) } coAnswers { probe.await() }
        val viewModel = viewModel("content://1")
        assertFalse(viewModel.state.value.canStart)
        probe.complete(probeOf(GB))
        assertTrue(viewModel.state.value.canStart)

        viewModel.rename("content://1", " ")
        assertFalse(viewModel.state.value.canStart)
        viewModel.rename("content://1", "One")

        viewModel.updateSizeCap(0f)
        assertFalse(viewModel.state.value.canStart)
        viewModel.updateMode(SplitMode.EXACT_PARTS)
        assertTrue(viewModel.state.value.canStart)
        assertFalse(viewModel.state.value.copy(outputFolder = "").canStart)
    }

    @Test
    fun `the texts say what will happen`() {
        val video = VideoToSplit("content://1", "one.mkv", "One")
        assertEquals("Reading the video…", videoText(video, 3))
        assertEquals("This file can't be read, so it is skipped.", videoText(video.copy(check = VideoCheck.UNREADABLE), 3))
        val ready = video.copy(check = VideoCheck.READY, sizeBytes = 5L * GB)
        assertTrue(videoText(ready, 3).endsWith(" · about 3 parts"))
        assertTrue(videoText(ready, 1).endsWith(" · stays in 1 part"))

        assertEquals("Reading the videos…", startButtonText(SplitManyState(listOf(video, ready))))
        assertEquals("Split 1 video", startButtonText(SplitManyState(listOf(ready))))
        assertEquals("Split 2 videos", startButtonText(SplitManyState(listOf(ready, ready.copy(uri = "content://2")))))
    }

    private companion object {
        const val GB = 1024L * 1024 * 1024
    }
}
