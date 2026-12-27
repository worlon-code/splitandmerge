package com.splitandmerge.mkvslice.ui.splitconfig

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.splitandmerge.mkvslice.data.db.JobDao
import com.splitandmerge.mkvslice.domain.model.SplitMode
import com.splitandmerge.mkvslice.engine.FfprobeEngine
import com.splitandmerge.mkvslice.engine.FormatInfo
import com.splitandmerge.mkvslice.engine.ProbeResult
import com.splitandmerge.mkvslice.engine.StreamInfo
import com.splitandmerge.mkvslice.data.settings.SettingsRepository
import com.splitandmerge.mkvslice.data.settings.SettingsState
import com.splitandmerge.mkvslice.data.db.entity.JobEntity
import com.splitandmerge.mkvslice.domain.cleanup.TitleCleaner
import com.splitandmerge.mkvslice.domain.storage.OutputFolderValidation
import com.splitandmerge.mkvslice.domain.storage.OutputFolderValidator
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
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
class SplitConfigViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val jobDao = mockk<JobDao>(relaxed = true)
    private val titleCleaner = mockk<TitleCleaner>(relaxed = true)
    private val settingsRepository = mockk<SettingsRepository>(relaxed = true)
    private val outputFolderValidator = mockk<OutputFolderValidator>()
    private val ffprobeEngine = mockk<FfprobeEngine>(relaxed = true)
    private val context = mockk<Context>(relaxed = true)
    private val contentResolver = mockk<ContentResolver>(relaxed = true)

    private val savedStateHandle = SavedStateHandle(
        mapOf(
            "uri" to "content://video",
            "filename" to "test.mkv"
        )
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { context.contentResolver } returns contentResolver
        every { titleCleaner.cleanTitle(any()) } returns "test"
        coEvery { ffprobeEngine.probe(any()) } returns probeOf()
        every { settingsRepository.settingsFlow } returns flowOf(SettingsState())
        io.mockk.mockkStatic(Uri::class)
        val uriMap = mutableMapOf<String, Uri>()
        every { Uri.parse(any()) } answers {
            val str = firstArg<String>()
            uriMap.getOrPut(str) {
                val mockUri = mockk<Uri>(relaxed = true)
                every { mockUri.toString() } returns str
                mockUri
            }
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        io.mockk.unmockkAll()
    }

    @Test
    fun `init loads defaultOutputFolderUri from SettingsRepository`() = runTest {
        every { settingsRepository.settingsFlow } returns
                flowOf(SettingsState(defaultOutputFolderUri = "content://default_folder"))

        val viewModel = SplitConfigViewModel(
            savedStateHandle, jobDao, titleCleaner, settingsRepository, outputFolderValidator, ffprobeEngine, context
        )

        assertEquals("content://default_folder", viewModel.state.value.outputFolder)
    }

    @Test
    fun `parts estimate uses the size limit from Settings`() = runTest {
        every { settingsRepository.settingsFlow } returns flowOf(SettingsState(defaultCapGb = 0.5))

        val viewModel = SplitConfigViewModel(
            savedStateHandle, jobDao, titleCleaner, settingsRepository, outputFolderValidator, ffprobeEngine, context
        )
        val shownFirst = viewModel.state.value.predictedPartCount
        viewModel.updateMode(viewModel.state.value.mode)

        assertEquals(viewModel.state.value.predictedPartCount, shownFirst)
        assertEquals(4, shownFirst)
        org.junit.Assert.assertTrue(viewModel.state.value.isPartCountAGuess)
    }

    @Test
    fun `an emptied size field gives no estimate and can't be started`() = runTest {
        every { settingsRepository.settingsFlow } returns flowOf(SettingsState(defaultOutputFolderUri = "content://out"))
        val viewModel = SplitConfigViewModel(
            savedStateHandle, jobDao, titleCleaner, settingsRepository, outputFolderValidator, ffprobeEngine, context
        )
        viewModel.updateMode(com.splitandmerge.mkvslice.domain.model.SplitMode.SIZE_CAP_ONLY)
        viewModel.updateSizeCap(0f)

        assertEquals(0, viewModel.state.value.predictedPartCount)
        org.junit.Assert.assertFalse(viewModel.isConfigValid())

        viewModel.updateSizeCap(1f)
        assertEquals(2, viewModel.state.value.predictedPartCount)
        org.junit.Assert.assertTrue(viewModel.isConfigValid())
    }

    private fun probeOf(vararg streams: StreamInfo, size: Long = 2_000_000_000L) = ProbeResult(
        format = FormatInfo("film.mkv", streams.size, "matroska", 60.0, size, 1000L),
        streams = streams.toList()
    )

    @Test
    fun `tracks that were left out are saved with the job, and a byte-exact split keeps them all`() = runTest {
        every { settingsRepository.settingsFlow } returns flowOf(SettingsState(defaultOutputFolderUri = "content://out"))
        coEvery { ffprobeEngine.probe("content://video") } returns probeOf(
            StreamInfo(0, "video", "hevc"), StreamInfo(1, "audio", "eac3"),
            StreamInfo(2, "audio", "aac"), StreamInfo(3, "subtitle", "subrip")
        )
        val saved = mutableListOf<JobEntity>()
        coEvery { jobDao.upsert(capture(saved)) } returns Unit
        val viewModel = SplitConfigViewModel(
            savedStateHandle, jobDao, titleCleaner, settingsRepository, outputFolderValidator, ffprobeEngine, context
        )
        assertEquals(listOf(1, 2, 3), viewModel.state.value.tracks.map { it.index })

        viewModel.startSplitJob(context)
        viewModel.keepTrack(3, keep = false)
        viewModel.keepTrack(1, keep = false)
        viewModel.startSplitJob(context)
        viewModel.keepTrack(1, keep = true)
        viewModel.startSplitJob(context)
        viewModel.updateByteSplit(true)
        viewModel.startSplitJob(context)

        assertEquals(listOf(null, "1,3", "3", null), saved.map { it.leftOutTracks })
    }

    @Test
    fun `an audio file keeps at least one track`() = runTest {
        every { settingsRepository.settingsFlow } returns flowOf(SettingsState(defaultOutputFolderUri = "content://out"))
        coEvery { ffprobeEngine.probe("content://video") } returns probeOf(StreamInfo(0, "audio", "aac"))
        val viewModel = SplitConfigViewModel(
            savedStateHandle, jobDao, titleCleaner, settingsRepository, outputFolderValidator, ffprobeEngine, context
        )
        viewModel.keepTrack(0, keep = false)
        org.junit.Assert.assertFalse(viewModel.isConfigValid())
        viewModel.keepTrack(0, keep = true)
        org.junit.Assert.assertTrue(viewModel.isConfigValid())
    }

    @Test
    fun `a video that can't be read says why, and can be read again`() = runTest {
        every { settingsRepository.settingsFlow } returns flowOf(SettingsState(defaultOutputFolderUri = "content://out"))
        coEvery { ffprobeEngine.probe(any()) } throws IllegalStateException("no")
        val viewModel = SplitConfigViewModel(
            savedStateHandle, jobDao, titleCleaner, settingsRepository, outputFolderValidator, ffprobeEngine, context
        )
        assertEquals("no", viewModel.state.value.readError)
        org.junit.Assert.assertFalse(viewModel.isConfigValid())

        coEvery { ffprobeEngine.probe(any()) } returns probeOf(StreamInfo(0, "video", "hevc"))
        viewModel.readVideo()
        assertNull(viewModel.state.value.readError)
        org.junit.Assert.assertTrue(viewModel.isConfigValid())
    }

    @Test
    fun `nothing starts while the video is still being read`() = runTest {
        every { settingsRepository.settingsFlow } returns flowOf(SettingsState(defaultOutputFolderUri = "content://out"))
        coEvery { ffprobeEngine.probe(any()) } coAnswers { kotlinx.coroutines.awaitCancellation() }
        val viewModel = SplitConfigViewModel(
            savedStateHandle, jobDao, titleCleaner, settingsRepository, outputFolderValidator, ffprobeEngine, context
        )
        org.junit.Assert.assertTrue(viewModel.state.value.isReading)
        org.junit.Assert.assertFalse(viewModel.isConfigValid())
    }

    @Test
    fun `the size limit is remembered while the way of splitting changes`() = runTest {
        val viewModel = SplitConfigViewModel(
            savedStateHandle, jobDao, titleCleaner, settingsRepository, outputFolderValidator, ffprobeEngine, context
        )
        val modes = mutableListOf(viewModel.state.value.mode)
        fun after(change: () -> Unit) { change(); modes += viewModel.state.value.mode }
        after { viewModel.splitByNumber(false) }
        after { viewModel.splitByNumber(true) }
        after { viewModel.keepUnderCap(false) }
        after { viewModel.splitByNumber(false) }
        after { viewModel.splitByNumber(true) }
        after { viewModel.keepUnderCap(true) }
        after { viewModel.updateByteSplit(true) }
        after { viewModel.updateByteSplit(false) }

        val (exact, size, both) = listOf(SplitMode.EXACT_PARTS, SplitMode.SIZE_CAP_ONLY, SplitMode.BOTH)
        assertEquals(listOf(both, size, both, exact, size, exact, both, exact, both), modes)
    }

    @Test
    fun `what is missing is said`() = runTest {
        val viewModel = SplitConfigViewModel(
            savedStateHandle, jobDao, titleCleaner, settingsRepository, outputFolderValidator, ffprobeEngine, context
        )
        assertEquals("Choose a folder", viewModel.whatIsMissing())
        viewModel.updateSizeCap(0f)
        assertEquals("Enter a size and choose a folder", viewModel.whatIsMissing())
        viewModel.updatePartsCount(0)
        assertEquals(0, viewModel.state.value.predictedPartCount)
    }

    @Test
    fun `split needs a folder and a name`() = runTest {
        val noFolder = SplitConfigViewModel(
            savedStateHandle, jobDao, titleCleaner, settingsRepository, outputFolderValidator, ffprobeEngine, context
        )
        org.junit.Assert.assertFalse(noFolder.isConfigValid())

        every { settingsRepository.settingsFlow } returns flowOf(SettingsState(defaultOutputFolderUri = "content://out"))
        val viewModel = SplitConfigViewModel(
            savedStateHandle, jobDao, titleCleaner, settingsRepository, outputFolderValidator, ffprobeEngine, context
        )
        org.junit.Assert.assertTrue(viewModel.isConfigValid())
        viewModel.updateBaseName("  ")
        org.junit.Assert.assertFalse(viewModel.isConfigValid())
    }

    @Test
    fun aSavedFolderThatIsGone_isSaidBeforeTheSplitGoesOn() = runTest {
        every { settingsRepository.settingsFlow } returns flowOf(SettingsState(defaultOutputFolderUri = "content://gone"))
        every { outputFolderValidator.validate("content://gone", any(), any()) } returns OutputFolderValidation.NotReachable
        val viewModel = SplitConfigViewModel(
            savedStateHandle, jobDao, titleCleaner, settingsRepository, outputFolderValidator, ffprobeEngine, context
        )

        org.junit.Assert.assertFalse(viewModel.isFolderReady())
        assertEquals(OutputFolderValidation.NotReachable, viewModel.validationResult.value)

        // The card is back in the phone
        every { outputFolderValidator.validate("content://gone", any(), any()) } returns OutputFolderValidation.Ok
        org.junit.Assert.assertTrue(viewModel.isFolderReady())
        assertNull(viewModel.validationResult.value)
    }

    @Test
    fun onFolderPicked_validUri_callsValidator_persistsToDataStore_andClearsDialog() = runTest {
        val folder = "content://valid_folder"
        val needed = 2000000000L
        every {
            outputFolderValidator.validate(folder, needed, assumePermissionPersisted = false)
        } returns OutputFolderValidation.Ok

        val viewModel = SplitConfigViewModel(
            savedStateHandle, jobDao, titleCleaner, settingsRepository, outputFolderValidator, ffprobeEngine, context
        )
        viewModel.updateOutputFolder(folder)

        coVerify { settingsRepository.setDefaultOutputFolderUri(folder) }
        assertNull(viewModel.validationResult.value)
        assertEquals(folder, viewModel.state.value.outputFolder)
    }

    @Test
    fun onFolderPicked_notReachable_setsValidationResult_doesNotPersist() = runTest {
        val folder = "content://invalid"
        val needed = 2000000000L
        every {
            outputFolderValidator.validate(folder, needed, assumePermissionPersisted = false)
        } returns OutputFolderValidation.NotReachable

        val viewModel = SplitConfigViewModel(
            savedStateHandle, jobDao, titleCleaner, settingsRepository, outputFolderValidator, ffprobeEngine, context
        )
        viewModel.updateOutputFolder(folder)

        coVerify(exactly = 0) { settingsRepository.setDefaultOutputFolderUri(any()) }
        assertEquals(OutputFolderValidation.NotReachable, viewModel.validationResult.value)
        assertEquals("", viewModel.state.value.outputFolder)
    }

    @Test
    fun onFolderPicked_insufficientSpace_setsValidationResult_doesNotPersist() = runTest {
        val folder = "content://low_space"
        val needed = 2000000000L
        val validation = OutputFolderValidation.InsufficientSpace(needed, 500L)
        every {
            outputFolderValidator.validate(folder, needed, assumePermissionPersisted = false)
        } returns validation

        val viewModel = SplitConfigViewModel(
            savedStateHandle, jobDao, titleCleaner, settingsRepository, outputFolderValidator, ffprobeEngine, context
        )
        viewModel.updateOutputFolder(folder)

        coVerify(exactly = 0) { settingsRepository.setDefaultOutputFolderUri(any()) }
        assertEquals(validation, viewModel.validationResult.value)
        assertEquals("", viewModel.state.value.outputFolder)
    }

    @Test
    fun onPickFolderAgain_clearsValidationResult() = runTest {
        val folder = "content://invalid"
        val needed = 2000000000L
        every {
            outputFolderValidator.validate(folder, needed, assumePermissionPersisted = false)
        } returns OutputFolderValidation.NotReachable

        val viewModel = SplitConfigViewModel(
            savedStateHandle, jobDao, titleCleaner, settingsRepository, outputFolderValidator, ffprobeEngine, context
        )
        viewModel.updateOutputFolder(folder)

        assertEquals(OutputFolderValidation.NotReachable, viewModel.validationResult.value)
        viewModel.onPickFolderAgain()
        assertNull(viewModel.validationResult.value)
    }

    @Test
    fun testDecimalByteSizeCapValidationAndConversion() = runTest {
        every { settingsRepository.settingsFlow } returns flowOf(SettingsState(defaultOutputFolderUri = "content://out"))
        val capturedJobs = mutableListOf<JobEntity>()
        io.mockk.coEvery { jobDao.upsert(capture(capturedJobs)) } returns Unit

        val viewModel = SplitConfigViewModel(
            savedStateHandle, jobDao, titleCleaner, settingsRepository, outputFolderValidator, ffprobeEngine, context
        )

        // 1. Check default state is valid (100 MB)
        viewModel.updateByteSplit(true)
        viewModel.updateMode(com.splitandmerge.mkvslice.domain.model.SplitMode.SIZE_CAP_ONLY)
        org.junit.Assert.assertTrue(viewModel.isConfigValid())
        assertNull(viewModel.getByteSizeCapError())

        // (a) "1.5" + GB -> targetCapBytes == 1610612736
        viewModel.updateByteSplitSizeUnit(SizeUnit.GB)
        viewModel.updateByteSizeCapInput("1.5")
        org.junit.Assert.assertTrue(viewModel.isConfigValid())
        assertNull(viewModel.getByteSizeCapError())
        val started = viewModel.startSplitJob(context)
        assertEquals(1, capturedJobs.size)
        assertEquals(1610612736L, capturedJobs[0].targetCapBytes)

        // A second press of the same button doesn't start it again
        assertEquals(started, viewModel.startSplitJob(context))
        assertEquals(1, capturedJobs.size)

        // (b) "0.5" + MB -> targetCapBytes == 524288
        viewModel.updateByteSplitSizeUnit(SizeUnit.MB)
        viewModel.updateByteSizeCapInput("0.5")
        org.junit.Assert.assertTrue(viewModel.isConfigValid())
        assertNull(viewModel.getByteSizeCapError())
        viewModel.startSplitJob(context)
        assertEquals(2, capturedJobs.size)
        assertEquals(524288L, capturedJobs[1].targetCapBytes)

        // (c) FLOOR DISCRIMINATOR — "0.7" + GB -> targetCapBytes == 751619276
        viewModel.updateByteSplitSizeUnit(SizeUnit.GB)
        viewModel.updateByteSizeCapInput("0.7")
        org.junit.Assert.assertTrue(viewModel.isConfigValid())
        assertNull(viewModel.getByteSizeCapError())
        viewModel.startSplitJob(context)
        assertEquals(3, capturedJobs.size)
        assertEquals(751619276L, capturedJobs[2].targetCapBytes)

        // (d) "2." + GB -> targetCapBytes == 2147483648
        viewModel.updateByteSplitSizeUnit(SizeUnit.GB)
        viewModel.updateByteSizeCapInput("2.")
        org.junit.Assert.assertTrue(viewModel.isConfigValid())
        assertNull(viewModel.getByteSizeCapError())
        viewModel.startSplitJob(context)
        assertEquals(4, capturedJobs.size)
        assertEquals(2147483648L, capturedJobs[3].targetCapBytes)

        // (e) leading-dot ".5" + GB -> targetCapBytes == 536870912
        viewModel.updateByteSplitSizeUnit(SizeUnit.GB)
        viewModel.updateByteSizeCapInput(".5")
        org.junit.Assert.assertTrue(viewModel.isConfigValid())
        assertNull(viewModel.getByteSizeCapError())
        viewModel.startSplitJob(context)
        assertEquals(5, capturedJobs.size)
        assertEquals(536870912L, capturedJobs[4].targetCapBytes)

        // (f) PREVIEW recompute — for "0.3" + GB against source size of 944,162,109 bytes:
        // totalSize = 944,162,109 bytes. 0.3 GB = 322,122,547 bytes.
        // 944,162,109 / 322,122,547 = 2.93 -> CEIL = 3 parts.
        coEvery { ffprobeEngine.probe(any()) } returns probeOf(size = 944_162_109L)
        val vm2 = SplitConfigViewModel(
            savedStateHandle, jobDao, titleCleaner, settingsRepository, outputFolderValidator, ffprobeEngine, context
        )
        vm2.updateByteSplit(true)
        vm2.updateMode(com.splitandmerge.mkvslice.domain.model.SplitMode.SIZE_CAP_ONLY)
        vm2.updateByteSplitSizeUnit(SizeUnit.GB)
        vm2.updateByteSizeCapInput("0.3")
        assertEquals(3, vm2.state.value.predictedPartCount)
        org.junit.Assert.assertFalse(vm2.state.value.isPartCountAGuess)

        // Three times the limit, but each part also holds a few bytes that describe it
        coEvery { ffprobeEngine.probe(any()) } returns probeOf(size = 300L shl 20)
        val exactlyThree = SplitConfigViewModel(
            savedStateHandle, jobDao, titleCleaner, settingsRepository, outputFolderValidator, ffprobeEngine, context
        )
        exactlyThree.updateByteSplit(true)
        exactlyThree.updateMode(com.splitandmerge.mkvslice.domain.model.SplitMode.SIZE_CAP_ONLY)
        exactlyThree.updateByteSplitSizeUnit(SizeUnit.MB)
        exactlyThree.updateByteSizeCapInput("100")
        assertEquals(4, exactlyThree.state.value.predictedPartCount)

        // (g) FLOOR-TO-ZERO — "0.0000001" + MB (floors to 0) -> action DISABLED / invalid, not committed
        viewModel.updateByteSplitSizeUnit(SizeUnit.MB)
        viewModel.updateByteSizeCapInput("0.0000001")
        org.junit.Assert.assertFalse(viewModel.isConfigValid())
        assertEquals("Size must be greater than 0", viewModel.getByteSizeCapError())
        viewModel.startSplitJob(context)
        assertEquals(5, capturedJobs.size) // still 5, not committed

        // (h) OVERFLOW — "99999999999" + GB -> action DISABLED / invalid, not committed
        viewModel.updateByteSplitSizeUnit(SizeUnit.GB)
        viewModel.updateByteSizeCapInput("99999999999")
        org.junit.Assert.assertFalse(viewModel.isConfigValid())
        assertEquals("Value is too large (overflows)", viewModel.getByteSizeCapError())
        viewModel.startSplitJob(context)
        assertEquals(5, capturedJobs.size) // still 5

        // (i) BY-PARTS UNAFFECTED: count field still parses as Int, dot makes it invalid/0
        viewModel.updateByteSplit(true)
        viewModel.updateMode(com.splitandmerge.mkvslice.domain.model.SplitMode.EXACT_PARTS)
        viewModel.updatePartsCount(3)
        org.junit.Assert.assertTrue(viewModel.isConfigValid())
        val partsVal = "3.5".toIntOrNull() ?: 0
        viewModel.updatePartsCount(partsVal)
        org.junit.Assert.assertFalse(viewModel.isConfigValid())

        // Reset mode for invalid checks
        viewModel.updateMode(com.splitandmerge.mkvslice.domain.model.SplitMode.SIZE_CAP_ONLY)

        // (j) INVALID INPUTS — assert EACH of these INDIVIDUALLY: "", ".", "abc", "1.2.3", "1e3", "+1.5", "0", "-1"
        // ""
        viewModel.updateByteSizeCapInput("")
        org.junit.Assert.assertFalse(viewModel.isConfigValid())
        assertEquals("Size cap cannot be empty", viewModel.getByteSizeCapError())

        // "."
        viewModel.updateByteSizeCapInput(".")
        org.junit.Assert.assertFalse(viewModel.isConfigValid())
        assertEquals("Please enter digits", viewModel.getByteSizeCapError())

        // "abc"
        viewModel.updateByteSizeCapInput("abc")
        org.junit.Assert.assertFalse(viewModel.isConfigValid())
        assertEquals("Please enter a valid decimal number", viewModel.getByteSizeCapError())

        // "1.2.3"
        viewModel.updateByteSizeCapInput("1.2.3")
        org.junit.Assert.assertFalse(viewModel.isConfigValid())
        assertEquals("Please enter a valid decimal number", viewModel.getByteSizeCapError())

        // "1e3"
        viewModel.updateByteSizeCapInput("1e3")
        org.junit.Assert.assertFalse(viewModel.isConfigValid())
        assertEquals("Scientific notation is not allowed", viewModel.getByteSizeCapError())

        // "+1.5"
        viewModel.updateByteSizeCapInput("+1.5")
        org.junit.Assert.assertFalse(viewModel.isConfigValid())
        assertEquals("Signs (+ or -) are not allowed", viewModel.getByteSizeCapError())

        // "0"
        viewModel.updateByteSizeCapInput("0")
        org.junit.Assert.assertFalse(viewModel.isConfigValid())
        assertEquals("Size must be greater than 0", viewModel.getByteSizeCapError())

        // "-1"
        viewModel.updateByteSizeCapInput("-1")
        org.junit.Assert.assertFalse(viewModel.isConfigValid())
        assertEquals("Signs (+ or -) are not allowed", viewModel.getByteSizeCapError())
    }

    @Test
    fun aTypedNumberOfPartsThatTheSliderDoesNotHave_isBroughtIntoItsRange() = runTest {
        val viewModel = SplitConfigViewModel(
            savedStateHandle, jobDao, titleCleaner, settingsRepository, outputFolderValidator, ffprobeEngine, context
        )
        fun partsAfterTyping(typed: Int): Int {
            viewModel.updateByteSplit(true)
            viewModel.updatePartsCount(typed)
            viewModel.updateByteSplit(false)
            return viewModel.state.value.partsCount
        }

        assertEquals(50, partsAfterTyping(500))
        assertEquals(2, partsAfterTyping(0))
        assertEquals(7, partsAfterTyping(7))
    }

    @Test
    fun moreBytePartsThanAPartFileCanCount_cantBeStarted() = runTest {
        every { settingsRepository.settingsFlow } returns
                flowOf(SettingsState(defaultOutputFolderUri = "content://default_folder"))
        val viewModel = SplitConfigViewModel(
            savedStateHandle, jobDao, titleCleaner, settingsRepository, outputFolderValidator, ffprobeEngine, context
        )
        viewModel.updateByteSplit(true)
        viewModel.updateMode(com.splitandmerge.mkvslice.domain.model.SplitMode.EXACT_PARTS)

        viewModel.updatePartsCount(65535)
        org.junit.Assert.assertTrue(viewModel.isConfigValid())
        viewModel.updatePartsCount(65536)
        org.junit.Assert.assertFalse(viewModel.isConfigValid())
    }

    @Test
    fun aSplitStartsAlsoWhenItsScreenIsGoneBeforeTheJobIsStored() = runTest {
        every { settingsRepository.settingsFlow } returns
                flowOf(SettingsState(defaultOutputFolderUri = "content://default_folder"))
        val stored = CompletableDeferred<Unit>()
        coEvery { jobDao.upsert(any()) } coAnswers { stored.await() }
        val viewModel = SplitConfigViewModel(
            savedStateHandle, jobDao, titleCleaner, settingsRepository, outputFolderValidator, ffprobeEngine, context
        )

        viewModel.startSplitJob(context)
        viewModel.viewModelScope.cancel()
        stored.complete(Unit)

        verify(exactly = 1) { context.startForegroundService(any()) }
    }
}
