package com.splitandmerge.mkvslice.ui

import android.content.ContextWrapper
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.splitandmerge.mkvslice.data.db.FinishedPartCount
import com.splitandmerge.mkvslice.data.db.JobDao
import com.splitandmerge.mkvslice.data.db.entity.JobEntity
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import com.splitandmerge.mkvslice.ui.library.LibraryScreen
import com.splitandmerge.mkvslice.ui.library.LibraryScreenTablet
import com.splitandmerge.mkvslice.ui.library.LibraryViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test

class LibraryScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val mockDao = mockk<JobDao>(relaxed = true)
    private val mockDefaultTrackFileResultDao = mockk<com.splitandmerge.mkvslice.data.db.DefaultTrackFileResultDao>(relaxed = true)
    private val mockFileSystem = mockk<com.splitandmerge.mkvslice.platform.io.FileSystem>(relaxed = true)

    @Test
    fun testFailedJobShowsDetailSheetOnTap() {
        val failedJob = JobEntity(
            id = "failed-1",
            type = JobType.SPLIT,
            createdAt = 1000L,
            updatedAt = 2000L,
            status = JobStatus.FAILED,
            progressPct = 40,
            errorMessage = "Codec error: subtitle not supported",
            sourceUri = "content://source/1",
            outputDirUri = "content://out/1",
            outputBaseName = "TestFailedApp",
            outputContainer = ".mkv",
            totalParts = 5,
            outputUri = "content://folder/1"
        )
        every { mockDao.observeAll() } returns flowOf(listOf(failedJob))
        every { mockDao.observeFinishedParts() } returns flowOf(listOf(FinishedPartCount("failed-1", 3)))
        every { mockDao.observeById("failed-1") } returns flowOf(failedJob)
        coEvery { mockDao.getById("failed-1") } returns failedJob

        // Resume starts the job service, which needs the whole app behind it, so here it is only asked for
        val app = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val context = object : ContextWrapper(app) {
            override fun startForegroundService(service: Intent) = null
            override fun startService(service: Intent) = null
        }
        val viewModel = LibraryViewModel(mockDao, mockDefaultTrackFileResultDao, mockFileSystem, context)

        composeTestRule.setContent {
            LibraryScreen(
                viewModel = viewModel,
                onNavigateToSettings = {},
                onStartSplitFlow = { _, _ -> },
                onStartMergeFlow = {},
                onStartDefaultTracksFlow = {},
                onNavigateToJobDetail = {},
                onNavigateToSplitResult = {},
                onNavigateToMergeResult = {}
            )
        }

        // The list and the sheet both arrive a moment later, from other threads
        fun waitForText(text: String) = composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }

        // Click on the failed job row
        waitForText("TestFailedApp")
        composeTestRule.onNodeWithText("TestFailedApp").assertIsDisplayed()
        composeTestRule.onNodeWithText("TestFailedApp").performClick()

        // Verify that the JobDetailSheet bottom sheet is shown
        waitForText("Error Message")
        composeTestRule.onNodeWithText("Error Message").assertIsDisplayed()
        composeTestRule.onNodeWithText("Codec error: subtitle not supported").assertIsDisplayed()

        // Three parts are there already, so the job can carry on
        composeTestRule.onNodeWithText("3 of 5 parts are finished. Resume makes only the rest.").assertExists()
        composeTestRule.onNodeWithText("Start over").assertExists()
        composeTestRule.onNodeWithText("Resume").performScrollTo().performClick()
        composeTestRule.waitUntil(10_000) {
            runCatching { coVerify { mockDao.requeueJob("failed-1", any(), resume = true) } }.isSuccess
        }
    }

    @Test
    fun aNewJobShowsOnTopOfALongListOnATablet() {
        fun job(name: String, createdAt: Long) = JobEntity(
            id = name,
            type = JobType.SPLIT,
            createdAt = createdAt,
            updatedAt = createdAt,
            status = JobStatus.DONE,
            progressPct = 100,
            sourceUri = "content://source/$name",
            outputDirUri = "content://out",
            outputBaseName = name,
            outputContainer = ".mkv"
        )
        val before = (40 downTo 1).map { job("Job $it", it.toLong()) }
        val stored = MutableStateFlow(before)
        every { mockDao.observeAll() } returns stored
        every { mockDao.observeFinishedParts() } returns flowOf(emptyList())

        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val viewModel = LibraryViewModel(mockDao, mockDefaultTrackFileResultDao, mockFileSystem, context)
        composeTestRule.setContent {
            LibraryScreenTablet(
                viewModel = viewModel,
                onNavigateToSettings = {},
                onStartSplitFlow = { _, _ -> },
                onStartMergeFlow = {},
                onStartDefaultTracksFlow = {},
                onNavigateToJobDetail = {},
                onNavigateToSplitResult = {},
                onNavigateToMergeResult = {}
            )
        }
        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithText("Job 40").fetchSemanticsNodes().isNotEmpty()
        }

        stored.value = listOf(job("The new job", 41L)) + before

        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithText("The new job").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("The new job").assertIsDisplayed()
    }
}
