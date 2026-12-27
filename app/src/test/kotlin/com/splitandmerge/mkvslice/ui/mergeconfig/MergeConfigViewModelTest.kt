package com.splitandmerge.mkvslice.ui.mergeconfig

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.OpenableColumns
import com.splitandmerge.mkvslice.data.db.JobDao
import com.splitandmerge.mkvslice.data.settings.SettingsRepository
import com.splitandmerge.mkvslice.data.settings.SettingsState
import com.splitandmerge.mkvslice.domain.cleanup.TitleCleaner
import com.splitandmerge.mkvslice.domain.storage.OutputFolderValidation
import com.splitandmerge.mkvslice.domain.storage.OutputFolderValidator
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class MergeConfigViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val jobDao = mockk<JobDao>(relaxed = true)
    private val titleCleaner = mockk<TitleCleaner>(relaxed = true)
    private val settingsRepository = mockk<SettingsRepository>(relaxed = true)
    private val outputFolderValidator = mockk<OutputFolderValidator>()
    private val context = mockk<Context>(relaxed = true)
    private val contentResolver = mockk<ContentResolver>(relaxed = true)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { context.contentResolver } returns contentResolver
        every { titleCleaner.cleanTitle(any()) } returns "test_merged"
        every { settingsRepository.settingsFlow } returns flowOf(SettingsState())
        every { outputFolderValidator.validate(any(), any(), any()) } returns OutputFolderValidation.Ok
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

        val viewModel = MergeConfigViewModel(
            jobDao, context, titleCleaner, settingsRepository, outputFolderValidator
        )

        assertEquals("content://default_folder", viewModel.state.value.outputFolder)
    }

    @Test
    fun onFolderPicked_validUri_callsValidator_persistsToDataStore_andClearsDialog() = runTest {
        val folder = "content://valid_folder"
        val needed = 2500000000L // 1.0 GB + 1.5 GB
        every {
            outputFolderValidator.validate(folder, needed, assumePermissionPersisted = false)
        } returns OutputFolderValidation.Ok

        val cursor1 = mockk<Cursor>(relaxed = true)
        every { cursor1.moveToFirst() } returns true
        every { cursor1.getColumnIndex(OpenableColumns.SIZE) } returns 0
        every { cursor1.getLong(0) } returns 1000000000L
        every { contentResolver.query(Uri.parse("content://part1"), any(), any(), any(), any()) } returns cursor1

        val cursor2 = mockk<Cursor>(relaxed = true)
        every { cursor2.moveToFirst() } returns true
        every { cursor2.getColumnIndex(OpenableColumns.SIZE) } returns 0
        every { cursor2.getLong(0) } returns 1500000000L
        every { contentResolver.query(Uri.parse("content://part2"), any(), any(), any(), any()) } returns cursor2

        val viewModel = MergeConfigViewModel(
            jobDao, context, titleCleaner, settingsRepository, outputFolderValidator
        )
        viewModel.initMock("content://part1,content://part2")
        viewModel.updateOutputFolder(folder)

        coVerify { settingsRepository.setDefaultOutputFolderUri(folder) }
        assertNull(viewModel.validationResult.value)
        assertEquals(folder, viewModel.state.value.outputFolder)
    }

    @Test
    fun onFolderPicked_notReachable_setsValidationResult_doesNotPersist() = runTest {
        val folder = "content://invalid"
        val needed = 2500000000L // 1.0 GB + 1.5 GB
        every {
            outputFolderValidator.validate(folder, needed, assumePermissionPersisted = false)
        } returns OutputFolderValidation.NotReachable

        val cursor1 = mockk<Cursor>(relaxed = true)
        every { cursor1.moveToFirst() } returns true
        every { cursor1.getColumnIndex(OpenableColumns.SIZE) } returns 0
        every { cursor1.getLong(0) } returns 1000000000L
        every { contentResolver.query(Uri.parse("content://part1"), any(), any(), any(), any()) } returns cursor1

        val cursor2 = mockk<Cursor>(relaxed = true)
        every { cursor2.moveToFirst() } returns true
        every { cursor2.getColumnIndex(OpenableColumns.SIZE) } returns 0
        every { cursor2.getLong(0) } returns 1500000000L
        every { contentResolver.query(Uri.parse("content://part2"), any(), any(), any(), any()) } returns cursor2

        val viewModel = MergeConfigViewModel(
            jobDao, context, titleCleaner, settingsRepository, outputFolderValidator
        )
        viewModel.initMock("content://part1,content://part2")
        viewModel.updateOutputFolder(folder)

        coVerify(exactly = 0) { settingsRepository.setDefaultOutputFolderUri(any()) }
        assertEquals(OutputFolderValidation.NotReachable, viewModel.validationResult.value)
        assertEquals("", viewModel.state.value.outputFolder)
    }

    @Test
    fun onFolderPicked_insufficientSpace_setsValidationResult_doesNotPersist() = runTest {
        val folder = "content://low_space"
        val needed = 2500000000L // 1.0 GB + 1.5 GB
        val validation = OutputFolderValidation.InsufficientSpace(needed, 500L)
        every {
            outputFolderValidator.validate(folder, needed, assumePermissionPersisted = false)
        } returns validation

        val cursor1 = mockk<Cursor>(relaxed = true)
        every { cursor1.moveToFirst() } returns true
        every { cursor1.getColumnIndex(OpenableColumns.SIZE) } returns 0
        every { cursor1.getLong(0) } returns 1000000000L
        every { contentResolver.query(Uri.parse("content://part1"), any(), any(), any(), any()) } returns cursor1

        val cursor2 = mockk<Cursor>(relaxed = true)
        every { cursor2.moveToFirst() } returns true
        every { cursor2.getColumnIndex(OpenableColumns.SIZE) } returns 0
        every { cursor2.getLong(0) } returns 1500000000L
        every { contentResolver.query(Uri.parse("content://part2"), any(), any(), any(), any()) } returns cursor2

        val viewModel = MergeConfigViewModel(
            jobDao, context, titleCleaner, settingsRepository, outputFolderValidator
        )
        viewModel.initMock("content://part1,content://part2")
        viewModel.updateOutputFolder(folder)

        coVerify(exactly = 0) { settingsRepository.setDefaultOutputFolderUri(any()) }
        assertEquals(validation, viewModel.validationResult.value)
        assertEquals("", viewModel.state.value.outputFolder)
    }

    @Test
    fun onPickFolderAgain_clearsValidationResult() = runTest {
        val folder = "content://invalid"
        val needed = 0L
        every {
            outputFolderValidator.validate(folder, needed, assumePermissionPersisted = false)
        } returns OutputFolderValidation.NotReachable

        val viewModel = MergeConfigViewModel(
            jobDao, context, titleCleaner, settingsRepository, outputFolderValidator
        )
        viewModel.updateOutputFolder(folder)

        assertEquals(OutputFolderValidation.NotReachable, viewModel.validationResult.value)
        viewModel.onPickFolderAgain()
        assertNull(viewModel.validationResult.value)
    }

    @Test
    fun turningThePhone_keepsTheTypedName() = runTest {
        val viewModel = MergeConfigViewModel(
            jobDao, context, titleCleaner, settingsRepository, outputFolderValidator
        )
        viewModel.initMock("content://part1,content://part2")
        viewModel.updateBaseName("My film")
        viewModel.initMock("content://part1,content://part2")

        assertEquals("My film", viewModel.state.value.outputBaseName)
    }

    @Test
    fun startPressedTwice_makesOneJob() = runTest {
        val viewModel = MergeConfigViewModel(
            jobDao, context, titleCleaner, settingsRepository, outputFolderValidator
        )
        viewModel.initMock("content://part1,content://part2")
        viewModel.submitMergeJob {}
        viewModel.submitMergeJob {}

        coVerify(exactly = 1) { jobDao.insertJobWithFiles(any(), any(), any()) }
    }

    @Test
    fun aNameThatAndroidDoesNotTake_isChangedBeforeTheJobStarts() = runTest {
        val viewModel = MergeConfigViewModel(
            jobDao, context, titleCleaner, settingsRepository, outputFolderValidator
        )
        viewModel.initMock("content://part1,content://part2")
        viewModel.updateBaseName("AC/DC: Live")
        viewModel.submitMergeJob {}

        coVerify { jobDao.insertJobWithFiles(match { it.outputBaseName == "AC_DC_ Live" }, any(), any()) }
    }

    @Test
    fun aFolderThatIsGone_isSaidBeforeAJobIsMade() = runTest {
        every { settingsRepository.settingsFlow } returns flowOf(SettingsState(defaultOutputFolderUri = "content://gone"))
        every { outputFolderValidator.validate("content://gone", any(), any()) } returns OutputFolderValidation.NotReachable
        val viewModel = MergeConfigViewModel(
            jobDao, context, titleCleaner, settingsRepository, outputFolderValidator
        )
        viewModel.initMock("content://part1,content://part2")
        viewModel.submitMergeJob {}

        assertEquals(OutputFolderValidation.NotReachable, viewModel.validationResult.value)
        coVerify(exactly = 0) { jobDao.insertJobWithFiles(any(), any(), any()) }

        // The card is back in the phone
        every { outputFolderValidator.validate("content://gone", any(), any()) } returns OutputFolderValidation.Ok
        viewModel.dismissValidation()
        viewModel.submitMergeJob {}
        coVerify(exactly = 1) { jobDao.insertJobWithFiles(any(), any(), any()) }
    }

    @Test
    fun aFolderTooSmallForAllParts_isToldBeforeAJobIsMade() = runTest {
        for ((part, size) in mapOf("content://part1" to 1_000_000_000L, "content://part2" to 1_500_000_000L)) {
            val cursor = mockk<Cursor>(relaxed = true)
            every { cursor.moveToFirst() } returns true
            every { cursor.getColumnIndex(OpenableColumns.SIZE) } returns 0
            every { cursor.getLong(0) } returns size
            every { contentResolver.query(Uri.parse(part), any(), any(), any(), any()) } returns cursor
        }
        every { settingsRepository.settingsFlow } returns flowOf(SettingsState(defaultOutputFolderUri = "content://small"))
        val tooSmall = OutputFolderValidation.InsufficientSpace(2_500_000_000L, 2_000_000_000L)
        every { outputFolderValidator.validate("content://small", 2_500_000_000L, any()) } returns tooSmall
        val viewModel = MergeConfigViewModel(jobDao, context, titleCleaner, settingsRepository, outputFolderValidator)
        viewModel.initMock("content://part1,content://part2")

        viewModel.submitMergeJob { throw AssertionError("a job was made") }

        assertEquals(tooSmall, viewModel.validationResult.value)
        coVerify(exactly = 0) { jobDao.insertJobWithFiles(any(), parts = any()) }
    }
}
