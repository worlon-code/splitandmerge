package com.splitandmerge.mkvslice.ui.smooth

import android.content.Context
import android.net.Uri
import com.splitandmerge.mkvslice.data.db.JobDao
import com.splitandmerge.mkvslice.data.db.entity.JobEntity
import com.splitandmerge.mkvslice.data.settings.SettingsRepository
import com.splitandmerge.mkvslice.data.settings.SettingsState
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import com.splitandmerge.mkvslice.domain.smooth.PhoneEncoder
import com.splitandmerge.mkvslice.domain.smooth.SmoothCodec
import com.splitandmerge.mkvslice.domain.smooth.SmoothSize
import com.splitandmerge.mkvslice.domain.storage.OutputFolderValidation
import com.splitandmerge.mkvslice.domain.storage.OutputFolderValidator
import com.splitandmerge.mkvslice.engine.FfprobeEngine
import com.splitandmerge.mkvslice.engine.FormatInfo
import com.splitandmerge.mkvslice.engine.Keyframe
import com.splitandmerge.mkvslice.engine.ProbeResult
import com.splitandmerge.mkvslice.engine.StreamInfo
import com.splitandmerge.mkvslice.ui.library.displayNameOf
import com.splitandmerge.mkvslice.ui.library.keepReadAccess
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class SmoothViewModelTest {

    private val saved = mutableListOf<JobEntity>()
    private val jobDao = mockk<JobDao>(relaxed = true)
    private val settingsRepository = mockk<SettingsRepository>(relaxed = true)
    private val validator = mockk<OutputFolderValidator>()
    private val ffprobeEngine = mockk<FfprobeEngine>()
    private val context = mockk<Context>(relaxed = true)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } answers { uriOf(firstArg()) }
        mockkStatic("com.splitandmerge.mkvslice.ui.library.LibrarySharedKt")
        every { keepReadAccess(any(), any()) } returns Unit
        every { displayNameOf(any(), any()) } returns "Film: one.mp4"
        mockkObject(PhoneEncoder.Companion)
        every { PhoneEncoder.all() } returns listOf(PhoneEncoder(SmoothCodec.H264, 100_000_000) { _, _ -> true })
        every { settingsRepository.settingsFlow } returns
            flowOf(SettingsState(defaultOutputFolderUri = "content://out", defaultCapGb = 2.0))
        every { validator.validate(any(), any(), any()) } returns OutputFolderValidation.Ok
        every { context.cacheDir } returns File(System.getProperty("java.io.tmpdir")!!)
        every { context.registerReceiver(null, any()) } returns null
        coEvery { ffprobeEngine.probeForEncoding(any()) } returns probe
        coEvery { ffprobeEngine.keyframes(any()) } returns keyframesEvery(20)
        coEvery { ffprobeEngine.keyframes("content://quick") } returns keyframesEvery(1)
        coEvery { jobDao.upsert(capture(saved)) } returns Unit
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkAll()
    }

    private val video = StreamInfo(0, "video", "h264", width = 1920, height = 1080, pixelFormat = "yuv420p", frameRate = 25.0)

    /** 100 seconds in 1 MB, so that every computer has room for it. */
    private val probe = ProbeResult(FormatInfo("film.mkv", 1, "matroska", 100.0, 1_000_000, 80_000), listOf(video))

    private fun keyframesEvery(seconds: Int) = (0..100 step seconds).map { Keyframe(it.toDouble()) }

    private fun uriOf(text: String) = mockk<Uri>(relaxed = true) { every { this@mockk.toString() } returns text }

    private fun viewModel(vararg uris: String) =
        SmoothViewModel(jobDao, settingsRepository, validator, ffprobeEngine, context).also { viewModel ->
            viewModel.addVideos(uris.map(::uriOf))
            viewModel.waitUntilLookedAt()
        }

    private fun SmoothViewModel.waitUntilLookedAt() = runBlocking { withTimeout(10_000) { state.first { !it.isLooking } } }

    private val SmoothViewModel.videos get() = state.value.videos

    @Test
    fun `only videos that need it are chosen at first`() {
        val viewModel = viewModel("content://slow", "content://quick")

        assertEquals(listOf(SmoothNeed.NEEDED, SmoothNeed.SMOOTH), viewModel.videos.map { it.need })
        assertEquals(listOf(20.0, 1.0), viewModel.videos.map { it.gapSeconds })
        assertEquals(listOf("content://slow"), viewModel.state.value.chosen.map { it.uri })

        viewModel.choose("content://quick", true)
        assertEquals(2, viewModel.state.value.chosen.size)
    }

    @Test
    fun `each chosen video becomes a job, in the order of the list`() {
        val viewModel = viewModel("content://1", "content://quick", "content://2")
        viewModel.updateSize(SmoothSize.SMALLER)
        viewModel.start()

        assertEquals(listOf("content://1", "content://2"), saved.map { it.sourceUri })
        assertTrue(saved.all { it.type == JobType.SMOOTH && it.status == JobStatus.QUEUED && it.outputDirUri == "content://out" })
        assertTrue(saved.all { it.smoothSize == "SMALLER" && it.outputBaseName.startsWith("Film") && it.outputBaseName.endsWith(" (smooth)") && it.outputContainer == ".mkv" })
        assertEquals(2, saved.map { it.createdAt }.distinct().size)
        assertEquals(saved.sortedBy { it.createdAt }, saved)
        assertTrue(viewModel.state.value.isStarted)
        verify(exactly = 1) { context.startForegroundService(any()) }
    }

    @Test
    fun `a video that can't be done says why and can't be chosen`() {
        coEvery { ffprobeEngine.probeForEncoding("content://hdr") } returns probe.copy(streams = listOf(video.copy(colorTransfer = "smpte2084")))
        coEvery { ffprobeEngine.probeForEncoding("content://text") } throws IllegalStateException("not a video")
        val viewModel = viewModel("content://hdr", "content://text", "content://1")
        viewModel.choose("content://hdr", true)

        assertEquals(listOf(SmoothNeed.IMPOSSIBLE, SmoothNeed.IMPOSSIBLE, SmoothNeed.NEEDED), viewModel.videos.map { it.need })
        assertTrue(viewModel.videos[0].problem.contains("HDR"))
        assertEquals("This file can't be read.", viewModel.videos[1].problem)
        assertEquals(listOf("content://1"), viewModel.state.value.chosen.map { it.uri })
    }

    @Test
    fun `it can't start while a video is being looked at, nor without one`() {
        val look = CompletableDeferred<ProbeResult>()
        coEvery { ffprobeEngine.probeForEncoding(any()) } coAnswers { look.await() }
        val viewModel = SmoothViewModel(jobDao, settingsRepository, validator, ffprobeEngine, context)
        assertFalse(viewModel.state.value.canStart)
        viewModel.addVideos(listOf(uriOf("content://1")))
        assertFalse(viewModel.state.value.canStart)
        viewModel.start()
        assertTrue(saved.isEmpty())

        look.complete(probe)
        viewModel.waitUntilLookedAt()
        assertTrue(viewModel.state.value.canStart)
        viewModel.remove("content://1")
        assertFalse(viewModel.state.value.canStart)
    }

    @Test
    fun `the same video is not added twice`() {
        val viewModel = viewModel("content://1", "content://1")
        viewModel.addVideos(listOf(uriOf("content://1"), uriOf("content://2")))
        viewModel.waitUntilLookedAt()

        assertEquals(listOf("content://1", "content://2"), viewModel.videos.map { it.uri })
    }

    @Test
    fun `too little space asks first`() {
        every { validator.validate(any(), any(), any()) } returns OutputFolderValidation.InsufficientSpace(2_000_000, 1_000)
        val viewModel = viewModel("content://1")
        viewModel.start()

        assertEquals(1, viewModel.state.value.warnings.size)
        assertTrue(saved.isEmpty())

        viewModel.start(anyway = true)
        assertEquals(1, saved.size)
        assertTrue(viewModel.state.value.warnings.isEmpty())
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
    fun `the texts say what is going on`() {
        val slow = VideoToSmooth("1", "Film.mkv", SmoothNeed.NEEDED, isChosen = true, gapSeconds = 20.02, sizeBytes = 1_000, workSeconds = 100)
        fun button(vararg videos: VideoToSmooth) = startButtonText(SmoothState(videos = videos.toList()))

        assertEquals("Start", button())
        assertEquals("Start 1 video", button(slow))
        assertEquals("Start 2 videos", button(slow, slow))
        assertEquals("No video chosen", button(slow.copy(isChosen = false)))
        assertEquals("Looking at the videos… 1 of 2", button(slow, VideoToSmooth("2", "B.mkv")))
        assertTrue(videoText(slow).startsWith("Jumps up to 20 s apart"))
        assertTrue(videoText(slow.copy(need = SmoothNeed.SMOOTH, gapSeconds = 1.0)).startsWith("Jumps at most"))
        assertEquals(listOf(0.0, 20.0, 40.0, 60.0), jumpPlaces(20.0))
        assertEquals(listOf(0.0), jumpPlaces(90.0))
        assertEquals("It is in 3D.", videoText(VideoToSmooth("3", "C.mkv", SmoothNeed.IMPOSSIBLE, problem = "It is in 3D.")))
        assertTrue(workText(SmoothState(videos = listOf(slow, slow))).startsWith("This phone needs about 4 minutes for this, and the new files"))
    }
}
