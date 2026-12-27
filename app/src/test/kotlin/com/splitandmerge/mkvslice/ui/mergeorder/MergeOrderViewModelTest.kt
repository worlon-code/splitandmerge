package com.splitandmerge.mkvslice.ui.mergeorder

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.SavedStateHandle
import com.splitandmerge.mkvslice.data.db.JobDao
import com.splitandmerge.mkvslice.data.db.entity.PartEntity
import com.splitandmerge.mkvslice.domain.merger.MergeValidator
import com.splitandmerge.mkvslice.engine.FfprobeEngine
import com.splitandmerge.mkvslice.engine.FormatInfo
import com.splitandmerge.mkvslice.engine.ProbeResult
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MergeOrderViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var mockContext: Context
    private lateinit var mockFfprobeEngine: FfprobeEngine
    private lateinit var mockMergeValidator: MergeValidator
    private val mockPartModeDetector = mockk<com.splitandmerge.mkvslice.domain.merger.PartModeDetector>(relaxed = true)
    private val mockJobDao = mockk<JobDao>(relaxed = true)
    private val mockPreFlightEvaluator = mockk<com.splitandmerge.mkvslice.domain.merger.PreFlightEvaluator>(relaxed = true)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        mockContext = mockk(relaxed = true)
        mockFfprobeEngine = mockk()
        mockMergeValidator = mockk(relaxed = true)
        
        every { mockPartModeDetector.detectMode(any()) } returns com.splitandmerge.mkvslice.domain.merger.PartMode.OTHER

        mockkStatic(Uri::class)
        val uriMap = mutableMapOf<String, Uri>()
        every { Uri.parse(any()) } answers {
            val str = firstArg<String>()
            uriMap.getOrPut(str) {
                val mockUri = mockk<Uri>(relaxed = true)
                every { mockUri.toString() } returns str
                mockUri
            }
        }

        mockkStatic(DocumentFile::class)
        every { DocumentFile.fromSingleUri(any(), any()) } answers {
            val mockDoc = mockk<DocumentFile>(relaxed = true)
            // "content://uri1" has no name of its own, "content://x/part2.mkv" is "part2.mkv"
            val address = secondArg<Uri>().toString()
            every { mockDoc.name } returns if (address.startsWith("content://x/")) address.substringAfterLast('/') else "test_part"
            every { mockDoc.length() } returns 50000000L
            mockDoc
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkAll()
    }

    @Test
    fun test_addParts_emitsVerifyingTrue_thenFalse_onSuccess() = runTest {
        val mockProbeResult = ProbeResult(
            format = FormatInfo(
                filename = "test.mkv",
                nbStreams = 2,
                formatName = "matroska",
                durationSeconds = 120.0,
                sizeBytes = 50000000L,
                bitRate = 3000000L
            ),
            streams = emptyList()
        )
        coEvery { mockFfprobeEngine.probe(any()) } coAnswers {
            delay(100)
            mockProbeResult
        }

        val viewModel = MergeOrderViewModel(mockContext, mockFfprobeEngine, mockMergeValidator, mockPartModeDetector, mockPreFlightEvaluator, SavedStateHandle(), mockJobDao)

        // Start addParts
        viewModel.addParts(listOf("content://uri1", "content://uri2"))
        
        assertTrue(viewModel.state.value.verifying)
        assertNull(viewModel.state.value.error)

        // Advance coroutine execution
        testDispatcher.scheduler.advanceUntilIdle()

        // Verify state is successfully updated and verifying = false
        assertFalse(viewModel.state.value.verifying)
        assertNull(viewModel.state.value.error)
        assertEquals(2, viewModel.state.value.parts.size)
        assertEquals(120.0, viewModel.state.value.parts[0].durationSec, 0.0)
    }

    @Test
    fun test_addParts_emitsVerifyingFalse_onException() = runTest {
        coEvery { mockFfprobeEngine.probe(any()) } coAnswers {
            delay(100)
            throw RuntimeException("Probe failed!")
        }

        val viewModel = MergeOrderViewModel(mockContext, mockFfprobeEngine, mockMergeValidator, mockPartModeDetector, mockPreFlightEvaluator, SavedStateHandle(), mockJobDao)

        // Start addParts
        viewModel.addParts(listOf("content://uri1"))
        
        assertTrue(viewModel.state.value.verifying)
        assertNull(viewModel.state.value.error)

        // Advance coroutine execution
        testDispatcher.scheduler.advanceUntilIdle()

        // Verify verifying = false and error state is set
        assertFalse(viewModel.state.value.verifying)
        assertNotNull(viewModel.state.value.error)
        assertEquals("Probe failed!", viewModel.state.value.error)
        assertEquals(0, viewModel.state.value.parts.size)
    }

    private fun probeWorks() {
        coEvery { mockFfprobeEngine.probe(any()) } returns ProbeResult(
            format = FormatInfo("test.mkv", 2, "matroska", 120.0, 50000000L, 3000000L),
            streams = emptyList()
        )
    }

    private fun newViewModel(handle: SavedStateHandle = SavedStateHandle()) = MergeOrderViewModel(
        mockContext, mockFfprobeEngine, mockMergeValidator, mockPartModeDetector, mockPreFlightEvaluator, handle, mockJobDao
    )

    @Test
    fun test_addParts_sortsByNumberAndLeavesOutRepeats() = runTest {
        probeWorks()
        val viewModel = newViewModel()

        viewModel.addParts(listOf("content://x/part10.mkv", "content://x/part2.mkv", "content://x/part1.mkv", "content://x/part2.mkv"))
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(listOf("part1.mkv", "part2.mkv", "part10.mkv"), viewModel.state.value.parts.map { it.name })
        assertEquals(listOf(0, 1, 2), viewModel.state.value.parts.map { it.index })
        assertEquals("1 file was already in the list, so it wasn't added again.", viewModel.state.value.notice)

        viewModel.addParts(listOf("content://x/part1.mkv", "content://x/part11.mkv"))
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(4, viewModel.state.value.parts.size)

        viewModel.addParts(listOf("content://x/part12.mkv"))
        testDispatcher.scheduler.advanceUntilIdle()
        assertNull(viewModel.state.value.notice)
        assertEquals(5, viewModel.state.value.parts.size)
    }

    @Test
    fun test_openedFromASplit_startsWithItsParts() = runTest {
        probeWorks()
        coEvery { mockJobDao.getPartsForJob("j") } returns listOf(part(0, "content://x/part1.mkv"), part(1, "content://x/part2.mkv"))

        val viewModel = newViewModel(SavedStateHandle(mapOf("fromJob" to "j")))
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(listOf("part1.mkv", "part2.mkv"), viewModel.state.value.parts.map { it.name })
    }

    @Test
    fun test_openedFromAnOldSplit_saysHowToAddThem() = runTest {
        coEvery { mockJobDao.getPartsForJob("j") } returns listOf(part(0, ""))

        val viewModel = newViewModel(SavedStateHandle(mapOf("fromJob" to "j")))
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(0, viewModel.state.value.parts.size)
        assertTrue(viewModel.state.value.notice!!.contains("Add parts"))
    }

    @Test
    fun test_sortByName_putsTheNumbersInOrder() = runTest {
        probeWorks()
        val viewModel = newViewModel()
        viewModel.addParts(listOf("content://x/part1.mkv", "content://x/part2.mkv", "content://x/part10.mkv"))
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.reorderParts(2, 0)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals("part10.mkv", viewModel.state.value.parts[0].name)

        viewModel.sortByName()
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(listOf("part1.mkv", "part2.mkv", "part10.mkv"), viewModel.state.value.parts.map { it.name })
    }

    @Test
    fun test_thePartThatDoesNotFit_isMarkedUntilItIsRemoved() = runTest {
        probeWorks()
        coEvery { mockMergeValidator.validate(match { it.size == 3 }) } throws
            IllegalStateException("Stream 0 codec mismatch. Part 1 uses 'hevc', Part 2 uses 'h264'.")
        val viewModel = newViewModel()

        viewModel.addParts(listOf("content://x/part1.mkv", "content://x/part2.mkv", "content://x/part3.mkv"))
        testDispatcher.scheduler.advanceUntilIdle()
        assertFalse(viewModel.state.value.isCompatible)
        assertEquals(listOf(false, true, false), viewModel.state.value.parts.map { it.errorDetails != null })

        viewModel.removePart(viewModel.state.value.parts[1].id)
        testDispatcher.scheduler.advanceUntilIdle()
        assertTrue(viewModel.state.value.isCompatible)
        assertTrue(viewModel.state.value.parts.all { it.errorDetails == null })
    }

    /** Checking the parts takes seconds with large files, and nobody waits for it between two taps. */
    @Test
    fun test_quickChanges_areAllKept() = runTest {
        probeWorks()
        val viewModel = newViewModel()
        viewModel.addParts(listOf("content://x/a.mkv", "content://x/b.mkv", "content://x/c.mkv", "content://x/d.mkv"))
        testDispatcher.scheduler.advanceUntilIdle()
        var check = 0
        coEvery { mockMergeValidator.validate(any()) } coAnswers { delay(if (check++ == 0) 5000 else 100) } // the first one ends last

        val names = { viewModel.state.value.parts.map { it.name } }
        viewModel.removePart(viewModel.state.value.parts[0].id)
        viewModel.reorderParts(2, 1)
        viewModel.reorderParts(1, 0)
        assertEquals(listOf("d.mkv", "b.mkv", "c.mkv"), names())
        assertTrue(viewModel.state.value.checking)

        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(listOf("d.mkv", "b.mkv", "c.mkv"), names())
        assertFalse(viewModel.state.value.checking)
    }

    private fun part(index: Int, uri: String) = mockk<PartEntity>(relaxed = true).also {
        every { it.index } returns index
        every { it.sourceUri } returns uri
    }
}
