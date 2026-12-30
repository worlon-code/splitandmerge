package com.splitandmerge.mkvslice.ui

import android.app.Activity
import android.content.ContextWrapper
import android.content.Intent
import android.content.res.Configuration
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.data.db.entity.CleanupPatternEntity
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.data.settings.SettingsState as StoredSettings
import com.splitandmerge.mkvslice.data.settings.ThemeMode
import com.splitandmerge.mkvslice.data.update.UpdateState
import com.splitandmerge.mkvslice.domain.defaulttracks.model.EditSpec
import com.splitandmerge.mkvslice.domain.defaulttracks.model.TrackInfo
import com.splitandmerge.mkvslice.domain.model.Job
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import com.splitandmerge.mkvslice.domain.model.SplitMode
import com.splitandmerge.mkvslice.domain.rename.RenameDecision
import com.splitandmerge.mkvslice.domain.smooth.SmoothSize
import com.splitandmerge.mkvslice.domain.storage.OutputFolderValidation
import com.splitandmerge.mkvslice.domain.tracks.TrackOption
import com.splitandmerge.mkvslice.theme.AppColor
import com.splitandmerge.mkvslice.theme.VideoSplitterTheme
import com.splitandmerge.mkvslice.ui.cleanup.CleanupPatternsScreen
import com.splitandmerge.mkvslice.ui.cleanup.CleanupPatternsViewModel
import com.splitandmerge.mkvslice.ui.cleanup.CleanupState
import com.splitandmerge.mkvslice.ui.components.FolderValidationDialog
import com.splitandmerge.mkvslice.ui.defaulttracks.DefaultTracksFlowScreen
import com.splitandmerge.mkvslice.ui.defaulttracks.DefaultTracksUiState
import com.splitandmerge.mkvslice.ui.defaulttracks.DefaultTracksViewModel
import com.splitandmerge.mkvslice.ui.defaulttracks.FileRowState
import com.splitandmerge.mkvslice.ui.library.JobActions
import com.splitandmerge.mkvslice.ui.library.JobDetails
import com.splitandmerge.mkvslice.ui.library.JobsScreen
import com.splitandmerge.mkvslice.ui.library.LibraryIntent
import com.splitandmerge.mkvslice.ui.library.LibraryScreenTablet
import com.splitandmerge.mkvslice.ui.library.LibraryState
import com.splitandmerge.mkvslice.ui.library.LibraryViewModel
import com.splitandmerge.mkvslice.ui.logs.LogFile
import com.splitandmerge.mkvslice.ui.logs.LogLine
import com.splitandmerge.mkvslice.ui.logs.LogViewerScreen
import com.splitandmerge.mkvslice.ui.logs.LogViewerState
import com.splitandmerge.mkvslice.ui.logs.LogViewerViewModel
import com.splitandmerge.mkvslice.ui.mergeconfig.MergeConfigScreen
import com.splitandmerge.mkvslice.ui.mergeconfig.MergeConfigState
import com.splitandmerge.mkvslice.ui.mergeconfig.MergeConfigViewModel
import com.splitandmerge.mkvslice.ui.mergeorder.MergeOrderScreen
import com.splitandmerge.mkvslice.ui.mergeorder.MergeOrderState
import com.splitandmerge.mkvslice.ui.mergeorder.MergeOrderViewModel
import com.splitandmerge.mkvslice.ui.mergeorder.MergePart
import com.splitandmerge.mkvslice.ui.oss.LicenseNotice
import com.splitandmerge.mkvslice.ui.oss.OssNoticesPage
import com.splitandmerge.mkvslice.ui.oss.OssNoticesUiState
import com.splitandmerge.mkvslice.ui.progress.JobProgressScreen
import com.splitandmerge.mkvslice.ui.progress.JobProgressViewModel
import com.splitandmerge.mkvslice.ui.progress.ProgressState
import com.splitandmerge.mkvslice.ui.rename.InlineCreateState
import com.splitandmerge.mkvslice.ui.rename.RenameFileRowState
import com.splitandmerge.mkvslice.ui.rename.RenameVideosScreen
import com.splitandmerge.mkvslice.ui.rename.RenameVideosUiState
import com.splitandmerge.mkvslice.ui.rename.RenameVideosViewModel
import com.splitandmerge.mkvslice.ui.settings.SettingsLinks
import com.splitandmerge.mkvslice.ui.settings.SettingsScreen
import com.splitandmerge.mkvslice.ui.settings.SettingsState
import com.splitandmerge.mkvslice.ui.settings.SettingsViewModel
import com.splitandmerge.mkvslice.ui.settings.UpdatesScreen
import com.splitandmerge.mkvslice.ui.smooth.SmoothNeed
import com.splitandmerge.mkvslice.ui.smooth.SmoothScreen
import com.splitandmerge.mkvslice.ui.smooth.SmoothState
import com.splitandmerge.mkvslice.ui.smooth.SmoothViewModel
import com.splitandmerge.mkvslice.ui.smooth.VideoToSmooth
import com.splitandmerge.mkvslice.ui.splitconfig.SizeUnit
import com.splitandmerge.mkvslice.ui.splitconfig.SplitConfigScreen
import com.splitandmerge.mkvslice.ui.splitconfig.SplitConfigState
import com.splitandmerge.mkvslice.ui.splitconfig.SplitConfigViewModel
import com.splitandmerge.mkvslice.ui.splitmany.SplitManyScreen
import com.splitandmerge.mkvslice.ui.splitmany.SplitManyState
import com.splitandmerge.mkvslice.ui.splitmany.SplitManyViewModel
import com.splitandmerge.mkvslice.ui.splitmany.VideoCheck
import com.splitandmerge.mkvslice.ui.splitmany.VideoToSplit
import com.splitandmerge.mkvslice.ui.star.StarDialog
import com.splitandmerge.mkvslice.ui.tour.TourScreen
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.io.File
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * Presses the buttons of each screen in both looks, and checks that each one still does its work.
 * The numbers of `verify` are the two looks: a button that is missing in one of them fails the test.
 */
class EveryButtonTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    /** Shows [screen] in one look after the other, on a phone unless it is given another [width], and does [actions] in each. */
    private fun inBothLooks(screen: @Composable () -> Unit, width: Int = WIDTH, actions: (AppLook) -> Unit) {
        var look by mutableStateOf(AppLook.CLASSIC)
        composeTestRule.setContent {
            val pixels = LocalConfiguration.current.screenWidthDp * LocalDensity.current.density
            val config = Configuration(LocalConfiguration.current).apply {
                screenWidthDp = width
                screenHeightDp = HEIGHT
            }
            CompositionLocalProvider(LocalConfiguration provides config, LocalDensity provides Density(pixels / width, 1f)) {
                VideoSplitterTheme(darkTheme = false, look = look) {
                    Box(Modifier.requiredSize(width.dp, HEIGHT.dp)) { key(look) { screen() } }
                }
            }
        }
        for (next in AppLook.entries) {
            look = next
            composeTestRule.waitForIdle()
            actions(next)
            composeTestRule.waitForIdle()
        }
    }

    /** The first thing that fits [matcher], brought into view. */
    private fun find(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        composeTestRule.waitForIdle()
        if (composeTestRule.onAllNodes(matcher).fetchSemanticsNodes().isEmpty()) {
            val lists = composeTestRule.onAllNodes(hasScrollToNodeAction())
            for (i in lists.fetchSemanticsNodes().indices) runCatching { lists[i].performScrollToNode(matcher) }
        }
        val node = composeTestRule.onAllNodes(matcher).onFirst()
        node.assertExists()
        // What stands still can't be scrolled to
        runCatching { node.performScrollTo() }
        return node
    }

    private fun named(name: String) = hasText(name, substring = true) or hasContentDescription(name, substring = true)

    /** Presses what is called [name], or else what has it in its name. */
    private fun tap(name: String) {
        val exact = (hasText(name) or hasContentDescription(name)) and hasClickAction()
        val isThere = runCatching { find(exact) }.isSuccess
        (if (isThere) find(exact) else find(named(name) and hasClickAction())).performClick()
        composeTestRule.waitForIdle()
    }

    private fun sees(vararg texts: String) = texts.forEach { find(named(it)) }

    private fun doesNotSee(text: String) = composeTestRule.onAllNodesWithText(text, substring = true).assertCountEquals(0)

    private fun type(field: String, text: String) {
        find(hasText(field) and hasSetTextAction()).performTextReplacement(text)
        composeTestRule.waitForIdle()
    }

    // ---------------------------------------------------------------- Jobs

    private fun job(name: String, type: JobType, status: JobStatus) = Job(
        id = name, type = type, status = status, createdAt = 1_000_000_000_000L, updatedAt = 1_000_000_060_000L,
        inputPathUri = "", outputPathUri = "", outputBaseName = name
    )

    private val failedSplit = job("Sample Four", JobType.SPLIT, JobStatus.FAILED)
        .copy(totalParts = 4, finishedParts = 2, errorDetails = "Not enough space on this phone")

    @Test
    fun jobsAreFilteredAndCleared() {
        val jobs = listOf(
            job("Sample One", JobType.SPLIT, JobStatus.RUNNING), job("Sample Two", JobType.MERGE, JobStatus.QUEUED),
            job("Sample Three", JobType.SMOOTH, JobStatus.DONE), failedSplit, job("Sample Five", JobType.SET_DEFAULT_TRACKS, JobStatus.CANCELLED)
        )
        val viewModel = mockk<LibraryViewModel>(relaxed = true) {
            every { state } returns MutableStateFlow(LibraryState(jobs, isInitialLoad = false))
            every { orphanJournals } returns MutableStateFlow(emptyList())
            every { navigationEvents } returns emptyFlow()
            every { rollbackMessages } returns emptyFlow()
        }
        inBothLooks({ JobsScreen(viewModel, isTablet = false, {}, {}, {}, {}) }) {
            tap("Failed")
            sees("Sample Four")
            doesNotSee("Sample Three")
            tap("Done")
            sees("Sample Three")
            doesNotSee("Sample Four")
            tap("Cancelled")
            sees("Sample Five")
            tap("Running")
            sees("Sample One", "Sample Two")
            tap("All")
            tap("Sample One")
            tap("More")
            tap("Clear finished")
            sees("Clear 1 finished job?", "Your videos stay where they are")
            tap("Clear")
        }
        verify(exactly = 2) { viewModel.handleIntent(LibraryIntent.RowTapped("Sample One")) }
        verify(exactly = 2) { viewModel.handleIntent(LibraryIntent.ClearFinished) }
    }

    @Test
    fun anInterruptedChangeCanBeLeftAsItIs() {
        val orphans = listOf("Sample One.mkv", "Sample Two.mkv").mapIndexed { i, name -> LibraryViewModel.OrphanJournal(File("$i"), "job", i, name, "content://$i") }
        val asked = MutableStateFlow(orphans)
        val viewModel = mockk<LibraryViewModel>(relaxed = true) {
            every { state } returns MutableStateFlow(LibraryState(emptyList(), isInitialLoad = false))
            every { orphanJournals } returns asked
            every { navigationEvents } returns emptyFlow()
            every { rollbackMessages } returns emptyFlow()
            every { dismissOrphanDialog(any()) } answers { asked.value = asked.value - firstArg<LibraryViewModel.OrphanJournal>() }
        }
        inBothLooks({ JobsScreen(viewModel, isTablet = false, {}, {}, {}, {}) }) {
            asked.value = orphans
            sees("Interrupted Change Detected", "Sample One.mkv")
            doesNotSee("Sample Two.mkv")
            tap("Dismiss")
            sees("Sample Two.mkv")
            doesNotSee("Sample One.mkv")
            tap("Dismiss")
            doesNotSee("Interrupted Change Detected")
        }
        verify(exactly = 0) { viewModel.performRollback(any()) }
    }

    @Test
    fun homeInTheSideBarOfATabletClosesTheChosenJob() {
        val viewModel = mockk<LibraryViewModel>(relaxed = true) {
            every { state } returns MutableStateFlow(LibraryState(listOf(failedSplit), isInitialLoad = false))
            every { orphanJournals } returns MutableStateFlow(emptyList())
            every { navigationEvents } returns emptyFlow()
            every { rollbackMessages } returns emptyFlow()
        }
        inBothLooks({ LibraryScreenTablet(viewModel, {}, { _, _ -> }, {}, {}, {}, {}, {}) }, width = 1024) {
            sees("Select a job from the list to view details")
            tap("Sample Four")
            sees("Not enough space on this phone")
            doesNotSee("Select a job from the list")
            find(hasText("Home") and hasClickAction()).performClick()
            sees("Select a job from the list to view details")
        }
    }

    @Test
    fun severalJobsAreCancelledOrDeletedTogether() {
        val jobs = listOf(
            job("Sample One", JobType.SPLIT, JobStatus.RUNNING), job("Sample Two", JobType.MERGE, JobStatus.QUEUED),
            job("Sample Three", JobType.SMOOTH, JobStatus.DONE), failedSplit
        )
        val viewModel = mockk<LibraryViewModel>(relaxed = true) {
            every { state } returns MutableStateFlow(LibraryState(jobs, isInitialLoad = false))
            every { orphanJournals } returns MutableStateFlow(emptyList())
            every { navigationEvents } returns emptyFlow()
            every { rollbackMessages } returns emptyFlow()
        }
        inBothLooks({ JobsScreen(viewModel, isTablet = false, {}, {}, {}, {}) }) {
            // Press and hold, then tap the others
            find(named("Sample One") and hasClickAction()).performTouchInput { longClick() }
            sees("1 selected")
            tap("Sample Two")
            tap("Sample Three")
            sees("3 selected")
            tap("Cancel 2 jobs")
            sees("Cancel 2 jobs?", "Your videos and finished parts stay where they are")
            tap("Keep")
            sees("3 selected")
            tap("Cancel 2 jobs")
            tap("Cancel jobs")
            doesNotSee("selected")

            tap("More")
            tap("Select jobs")
            tap("Select all")
            sees("4 selected")
            tap("Delete 2 jobs")
            sees("Delete 2 jobs from the list?", "2 selected jobs still run or wait")
            tap("Delete")
            doesNotSee("selected")

            // Only what the list shows is chosen, and Close leaves everything as it is
            tap("More")
            tap("Select jobs")
            tap("Select all")
            tap("Failed")
            sees("1 selected")
            tap("Select none")
            tap("Close")
            tap("All")
        }
        verify(exactly = 2) { viewModel.handleIntent(LibraryIntent.CancelJobs(listOf("Sample One", "Sample Two"))) }
        verify(exactly = 2) { viewModel.handleIntent(LibraryIntent.DeleteJobs(listOf("Sample Three", "Sample Four"))) }
        verify(exactly = 0) { viewModel.handleIntent(match { it is LibraryIntent.RowTapped }) }
    }

    @Test
    fun aFailedSplitCanBeResumedStartedOverAndDeleted() {
        val pressed = mutableListOf<String>()
        val actions = JobActions({ pressed += "open" }, { pressed += "retry" }, { pressed += "resume" }, { pressed += "delete" })
        inBothLooks({ Page { JobDetails(failedSplit, actions, Modifier) } }) {
            sees("Not enough space on this phone", "2 of 4 parts are finished. Resume makes only the rest.", "Added", "Ended")
            tap("Show technical details")
            sees("SPLIT Sample Four")
            tap("Hide technical details")
            tap("Resume")
            tap("Start over")
            tap("Delete from list")
        }
        assertEquals(listOf("resume", "retry", "delete", "resume", "retry", "delete"), pressed)
    }

    @Test
    fun otherJobsHaveTheirOwnButtons() {
        var shown by mutableStateOf(job("Sample One", JobType.MERGE, JobStatus.FAILED))
        val pressed = mutableListOf<String>()
        val actions = JobActions({ pressed += "open" }, { pressed += "retry" }, { pressed += "resume" }, { pressed += "delete" })
        inBothLooks({ Page { key(shown) { JobDetails(shown, actions, Modifier) } } }) {
            shown = job("Sample One", JobType.MERGE, JobStatus.FAILED)
            composeTestRule.waitForIdle()
            doesNotSee("Resume")
            tap("Retry")
            shown = job("Sample Two", JobType.SPLIT, JobStatus.RUNNING)
            composeTestRule.waitForIdle()
            tap("Open progress")
            shown = job("Sample Three", JobType.SPLIT, JobStatus.DONE)
            composeTestRule.waitForIdle()
            tap("Open result")
        }
        assertEquals(listOf("retry", "open", "open", "retry", "open", "open"), pressed)
    }

    // ---------------------------------------------------------------- Split

    private val split = SplitConfigState(
        uri = "content://film", filename = "Sample Movie One.mkv", baseName = "Sample Movie One",
        fileSizeBytes = 15_246_000_000L, fileDurationSec = 7864.0, predictedPartCount = 3, predictedPartSizeGb = 4.7f,
        isReading = false, videoLine = "14.20 GB · 2:11:04 · 1080p HEVC",
        tracks = listOf(TrackOption(1, true, "English", "E-AC3, 5.1"), TrackOption(2, true, "Hindi", "AAC, stereo"), TrackOption(3, false, "English", "Text (SRT)")),
        mode = SplitMode.EXACT_PARTS, partsCount = 3
    )

    private fun splitViewModel(state: SplitConfigState, sizeError: String? = null) = mockk<SplitConfigViewModel>(relaxed = true) {
        every { this@mockk.state } returns MutableStateFlow(state)
        every { validationResult } returns MutableStateFlow(null)
        every { isConfigValid() } returns (sizeError == null)
        every { isFolderReady() } returns true
        every { whatIsMissing() } returns sizeError
        every { getByteSizeCapError() } returns sizeError
        every { startSplitJob(any()) } returns "job"
    }

    @Test
    fun everyChoiceOfASplit() {
        val viewModel = splitViewModel(split)
        var details = 0
        val started = mutableListOf<String>()
        inBothLooks({ SplitConfigScreen(viewModel, false, {}, { details++ }, { _, _ -> }, {}, { started += it }) }) {
            tap("Sample Movie One.mkv")
            tap("By size")
            tap("More parts")
            tap("Fewer parts")
            tap("Also keep each part under")
            tap("Exact byte copy")
            tap("Audio and subtitles")
            sees("Tracks to keep", "E-AC3, 5.1", "Text (SRT)")
            tap("Hindi")
            tap("Done")
            type("Name", "Another name")
            tap("Start split · about 3 parts".takeIf { split.isPartCountAGuess } ?: "Start split · 3 parts")
            sees("Ready to split", "Into 3 parts")
            tap("Start")
        }
        assertEquals(2, details)
        assertEquals(listOf("job", "job"), started)
        verify(exactly = 2) { viewModel.splitByNumber(false) }
        verify(exactly = 2) { viewModel.updatePartsCount(4) }
        verify(exactly = 2) { viewModel.updatePartsCount(2) }
        verify(exactly = 2) { viewModel.keepUnderCap(false) }
        verify(exactly = 2) { viewModel.updateByteSplit(true) }
        verify(exactly = 2) { viewModel.keepTrack(2, false) }
        verify(exactly = 2) { viewModel.updateBaseName("Another name") }
        verify(exactly = 2) { viewModel.startSplitJob(any()) }
    }

    @Test
    fun everyChoiceOfAnExactByteCopy() {
        val viewModel = splitViewModel(
            split.copy(isByteSplit = true, mode = SplitMode.SIZE_CAP_ONLY, byteSizeCapInput = "1e5", byteSplitSizeUnit = SizeUnit.MB),
            sizeError = "Type a plain number"
        )
        inBothLooks({ SplitConfigScreen(viewModel, false, {}, {}, { _, _ -> }, {}, {}) }) {
            sees("These parts will not play on their own", "Type a plain number")
            doesNotSee("Audio and subtitles")
            doesNotSee("Also keep each part under")
            tap("GB")
            tap("By number")
            find(hasText("Start split", substring = true) and hasClickAction()).assertIsNotEnabled()
        }
        verify(exactly = 2) { viewModel.updateByteSplitSizeUnit(SizeUnit.GB) }
        verify(exactly = 2) { viewModel.splitByNumber(true) }
    }

    @Test
    fun aVideoThatCantBeReadCanBeTriedAgain() {
        val viewModel = splitViewModel(split.copy(videoLine = "", readError = "Invalid data"))
        inBothLooks({ SplitConfigScreen(viewModel, false, {}, {}, { _, _ -> }, {}, {}) }) { tap("Try again") }
        verify(exactly = 2) { viewModel.readVideo() }
    }

    @Test
    fun severalVideosAreNamedAndRemovedOneByOne() {
        val viewModel = mockk<SplitManyViewModel>(relaxed = true) {
            every { state } returns MutableStateFlow(
                SplitManyState(
                    videos = listOf(
                        VideoToSplit("1", "Sample One.mkv", "Sample One", VideoCheck.READY, 15_246_000_000L),
                        VideoToSplit("2", "Sample Two.mkv", "", VideoCheck.READY, 15_246_000_000L),
                        VideoToSplit("3", "notes.mkv", "notes", VideoCheck.UNREADABLE)
                    ),
                    outputFolder = "content://folder", mode = SplitMode.EXACT_PARTS
                )
            )
        }
        inBothLooks({ SplitManyScreen(viewModel, false, {}, {}) }) {
            sees("This file can't be read, so it is skipped.", "Split 3 videos")
            type("Sample One", "New one")
            tap("Remove Sample Two.mkv")
            tap("By size")
            tap("More parts")
            tap("Also keep each part under")
        }
        verify(exactly = 2) { viewModel.rename("1", "New one") }
        verify(exactly = 2) { viewModel.remove("2") }
        verify(exactly = 2) { viewModel.splitByNumber(false) }
        verify(exactly = 2) { viewModel.updatePartsCount(any()) }
        verify(exactly = 2) { viewModel.keepUnderCap(any()) }
    }

    // ---------------------------------------------------------------- Progress

    @Test
    fun aRunningAndAWaitingJobCanBeStopped() {
        val running = ProgressState(
            jobId = "job", fileName = "Sample Movie One", jobType = JobType.SPLIT, status = JobStatus.RUNNING, pct = 45,
            phaseLabel = "Splitting part 2 of 3", speed = "118 MB/s", secondsLeft = 240
        )
        val shown = MutableStateFlow(running)
        val viewModel = mockk<JobProgressViewModel>(relaxed = true) { every { state } returns shown }
        inBothLooks({ JobProgressScreen(viewModel, "job", {}, {}) }) {
            shown.value = running
            sees("Sample Movie One", "Splitting part 2 of 3", "45", "118", "You can leave this screen")
            shown.value = running.copy(status = JobStatus.QUEUED, phaseLabel = "Waiting", pct = 0)
            tap("Remove from queue")
        }
        verify(exactly = 2) { viewModel.cancelJob() }
    }

    @Test
    fun aJobThatWontStopIsToldAfterSomeSeconds() {
        val running = ProgressState(jobId = "job", fileName = "Sample Movie One", jobType = JobType.SPLIT, status = JobStatus.RUNNING, pct = 45)
        val viewModel = mockk<JobProgressViewModel>(relaxed = true) { every { state } returns MutableStateFlow(running) }
        inBothLooks({ JobProgressScreen(viewModel, "job", {}, {}) }) {
            tap("Cancel job")
            find(hasText("Cancel job") and hasClickAction()).assertIsNotEnabled()
            composeTestRule.waitUntil(8_000) { composeTestRule.onAllNodesWithText("Force-stop requested").fetchSemanticsNodes().isNotEmpty() }
        }
        verify(exactly = 2) { viewModel.cancelJob() }
    }

    @Test
    fun aStoppedJobSaysWhyAndGoesBack() {
        val stopped = ProgressState(
            jobId = "job", fileName = "Sample Movie One", jobType = JobType.SPLIT, status = JobStatus.FAILED, pct = 45, error = "Not enough space on this phone"
        )
        val viewModel = mockk<JobProgressViewModel>(relaxed = true) { every { state } returns MutableStateFlow(stopped) }
        var back = 0
        inBothLooks({ JobProgressScreen(viewModel, "job", {}, { back++ }) }) {
            sees("Not enough space on this phone. You can try again from Jobs.")
            tap("Back")
        }
        assertEquals(2, back)
    }

    // ---------------------------------------------------------------- Merge

    private val parts = (1..3).map { MergePart("$it", it - 1, "Sample.part00$it.mkv", "content://$it", 565_000_000L, 724.0, audioTracks = 2, subtitleTracks = 2) }

    @Test
    fun partsAreMovedSortedAndRemoved() {
        val viewModel = mockk<MergeOrderViewModel>(relaxed = true) {
            every { state } returns MutableStateFlow(MergeOrderState(parts = parts.reversed().mapIndexed { i, part -> part.copy(index = i) }))
        }
        var next = 0
        inBothLooks({ MergeOrderScreen(viewModel, {}, { next++ }, false) }) {
            sees("Add parts", "12:04")
            tap("Sort by name")
            tap("Move Sample.part003.mkv")
            tap("Move down")
            tap("Move Sample.part001.mkv")
            tap("Move up")
            tap("Remove Sample.part002.mkv")
            tap("Next")
        }
        assertEquals(2, next)
        verify(exactly = 2) { viewModel.sortByName() }
        verify(exactly = 2) { viewModel.reorderParts(0, 1) }
        verify(exactly = 2) { viewModel.reorderParts(2, 1) }
        verify(exactly = 2) { viewModel.removePart("2") }
    }

    @Test
    fun partsThatDontFitStopTheMerge() {
        val viewModel = mockk<MergeOrderViewModel>(relaxed = true) {
            every { state } returns MutableStateFlow(
                MergeOrderState(
                    parts = parts.map { if (it.id == "2") it.copy(errorDetails = "Not like part 1") else it },
                    isCompatible = false, compatibilityError = "The codecs differ."
                )
            )
        }
        inBothLooks({ MergeOrderScreen(viewModel, {}, {}, false) }) {
            sees("The codecs differ.", "Remove it to continue.", "Not like part 1")
            find(hasText("Next") and hasClickAction()).assertIsNotEnabled()
        }
    }

    @Test
    fun aMergeIsNamedAndStarted() {
        val viewModel = mockk<MergeConfigViewModel>(relaxed = true) {
            every { state } returns MutableStateFlow(MergeConfigState(partsUris = "a,b,c", outputBaseName = "Sample", outputFolder = "content://folder"))
            every { validationResult } returns MutableStateFlow(null)
        }
        inBothLooks({ MergeConfigScreen(viewModel, {}, {}, false, parts) }) { look ->
            type("Name", "New name")
            tap(if (look == AppLook.BLOCKS) "Join 3 parts" else "Start merge")
        }
        verify(exactly = 2) { viewModel.updateBaseName("New name") }
        verify(exactly = 2) { viewModel.submitMergeJob(any()) }
    }

    // ---------------------------------------------------------------- Smooth seeking

    @Test
    fun smoothSeekingHasEveryChoice() {
        val viewModel = mockk<SmoothViewModel>(relaxed = true) {
            every { state } returns MutableStateFlow(
                SmoothState(
                    videos = listOf(
                        VideoToSmooth("1", "Sample Trip.mkv", SmoothNeed.NEEDED, true, 30.0, sizeBytes = 3_000_000_000L, workSeconds = 1700),
                        VideoToSmooth("2", "Sample Nature.mkv", SmoothNeed.SMOOTH, gapSeconds = 1.0, sizeBytes = 900_000_000L),
                        VideoToSmooth("3", "Sample broken.mkv", SmoothNeed.IMPOSSIBLE, problem = "This file can't be read.")
                    ),
                    outputFolder = "content://folder"
                )
            )
        }
        inBothLooks({ SmoothScreen(viewModel, {}, {}, false) }) {
            sees("Needs it", "Already smooth", "Left out", "This file can't be read.", "Jumps up to 30 s apart")
            tap("Remove Sample Nature.mkv")
            tap("Smaller")
            tap("Better")
            tap("Start 1 video")
        }
        verify(exactly = 2) { viewModel.remove("2") }
        verify(exactly = 2) { viewModel.updateSize(SmoothSize.SMALLER) }
        verify(exactly = 2) { viewModel.updateSize(SmoothSize.BETTER) }
        verify(exactly = 2) { viewModel.start() }
    }

    // ---------------------------------------------------------------- Default tracks

    private fun track(number: Long, type: Int, language: String, isDefault: Boolean = false) =
        TrackInfo(number, type, language, if (isDefault) 1 else 0, 0, null, if (type == 2) "A_AAC" else "S_TEXT/UTF8", 0L, null, null, 0L, emptyList())

    private val trackFile = FileRowState(
        "1", "Sample E01.mkv", 800_000_000L, true, status = "WILL_CHANGE",
        audioTracks = listOf(track(1, 2, "jpn", true), track(2, 2, "eng")), subtitleTracks = listOf(track(4, 17, "eng")),
        currentSpec = EditSpec(1, 4, false), chosenSpec = EditSpec(2, 4, false)
    )

    private fun tracksViewModel(state: DefaultTracksUiState) = mockk<DefaultTracksViewModel>(relaxed = true) {
        every { uiState } returns MutableStateFlow(state)
        every { filesList } returns MutableStateFlow(listOf(trackFile, trackFile.copy(uri = "2", displayName = "Sample E02.mkv", isChecked = false)))
        every { drafts } returns MutableStateFlow(emptyMap())
        every { lastEditedUri } returns MutableStateFlow("1")
        every { applyHint } returns MutableStateFlow(null)
        every { scanNotice } returns null
    }

    @Test
    fun defaultTracksAreChosenForManyFiles() {
        val viewModel = tracksViewModel(DefaultTracksUiState.ReadyList())
        inBothLooks({ DefaultTracksFlowScreen(viewModel, {}) }) {
            sees("Will change")
            tap("Select all")
            tap("Select none")
            tap("Sample E02.mkv")
            tap("Use for similar files")
            tap("Apply to 1 file")
        }
        verify(exactly = 2) { viewModel.selectAll() }
        verify(exactly = 2) { viewModel.selectNone() }
        verify(exactly = 2) { viewModel.openEditor("2") }
        verify(exactly = 2) { viewModel.applyToSimilar("1") }
        verify(exactly = 2) { viewModel.applyChanges() }
    }

    @Test
    fun theTracksOfOneFileAreChosen() {
        val viewModel = tracksViewModel(DefaultTracksUiState.ReadyList("1"))
        inBothLooks({ DefaultTracksFlowScreen(viewModel, {}) }) { look ->
            sees("Audio that plays first", "Japanese · AAC", "Keep as it is")
            tap("Japanese")
            tap("Off")
            sees("Choose a subtitle track first.")
            tap(if (look == AppLook.BLOCKS) "Save" else "Save choice")
            tap("Cancel")
        }
        verify(exactly = 2) { viewModel.confirmEditor("1", any(), any(), false) }
        verify(exactly = 2) { viewModel.discardDraft("1") }
    }

    // ---------------------------------------------------------------- Rename

    @Test
    fun namesAreEditedChosenAndCleaned() {
        fun row(id: String, old: String, new: String, decision: RenameDecision) = RenameFileRowState(
            id = id, uri = "uri$id", displayName = "$old.mkv", sizeBytes = 1L, parentKey = "p", parentKnown = true, supportsRename = true,
            existingNamesInParent = emptyList(), isChecked = true, originalBaseName = old, extension = ".mkv", newBaseName = new,
            decision = decision, targetName = "$new.mkv"
        )
        val rules = listOf("Resolution" to "1080p", "Dots" to "\\.").mapIndexed { i, (label, regex) ->
            CleanupPatternEntity("rule$i", regex, "", true, true, i, label, 0L)
        }
        val viewModel = mockk<RenameVideosViewModel>(relaxed = true) {
            every { uiState } returns MutableStateFlow(RenameVideosUiState.ReadyList())
            every { filesList } returns MutableStateFlow(
                listOf(row("1", "Sample.One.1080p", "Sample One", RenameDecision.RENAME), row("2", "Sample.Two", "Sample Two", RenameDecision.SKIP_COLLISION))
            )
            every { scanNotice } returns MutableStateFlow(null)
            every { keepScreenOn } returns MutableStateFlow(false)
            every { perRowAutoSuffix } returns MutableStateFlow(emptySet())
            every { cleanupPatterns } returns MutableStateFlow(rules)
            every { selectedPatternIds } returns MutableStateFlow(setOf("rule0"))
            every { inlineCreateState } returns MutableStateFlow(InlineCreateState())
        }
        inBothLooks({ RenameVideosScreen(viewModel, {}) }) {
            sees("Another file has this name")
            tap("Select all")
            tap("Select none")
            tap("Add a number")
            tap("Edit name")
            sees("New name", "Final name")
            type("New name", "Typed name")
            tap("How this name was made")
            sees("Starts as", "Resolution")
            tap("Save")
            sees("Rename 1")
            tap("Cancel")
        }
        verify(exactly = 2) { viewModel.selectAll() }
        verify(exactly = 2) { viewModel.selectNone() }
        verify(exactly = 2) { viewModel.toggleAutoSuffix("2") }
        verify(exactly = 2) { viewModel.updateManualName("1", "Typed name") }
        verify(exactly = 2) { viewModel.cancelToIdle() }
    }

    // ---------------------------------------------------------------- Settings and its pages

    private fun settings(update: UpdateState = UpdateState.Idle) = mockk<SettingsViewModel>(relaxed = true) {
        every { state } returns MutableStateFlow(SettingsState(currentVersion = "0.0.18"))
        every { updateState } returns MutableStateFlow(update)
        every { isIgnoringBatteryOptimizations } returns MutableStateFlow(false)
        every { validationResult } returns MutableStateFlow(null)
    }

    @Test
    fun theScreenStaysOnOnlyWhileVideosAreRenamed() {
        val page = MutableStateFlow<RenameVideosUiState>(RenameVideosUiState.ReadyList())
        val isWanted = MutableStateFlow(true)
        val viewModel = mockk<RenameVideosViewModel>(relaxed = true) {
            every { uiState } returns page
            every { filesList } returns MutableStateFlow(emptyList())
            every { scanNotice } returns MutableStateFlow(null)
            every { keepScreenOn } returns isWanted
            every { perRowAutoSuffix } returns MutableStateFlow(emptySet())
            every { cleanupPatterns } returns MutableStateFlow(emptyList())
            every { selectedPatternIds } returns MutableStateFlow(emptySet())
            every { inlineCreateState } returns MutableStateFlow(InlineCreateState())
        }
        lateinit var activity: Activity
        fun isKeptOn(): Boolean {
            composeTestRule.waitForIdle()
            return activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON != 0
        }
        inBothLooks({
            activity = LocalView.current.context as Activity
            RenameVideosScreen(viewModel, {})
        }) {
            assertEquals(false, isKeptOn())
            page.value = RenameVideosUiState.Processing(0, 3)
            assertEquals(true, isKeptOn())
            isWanted.value = false
            assertEquals(false, isKeptOn())
            isWanted.value = true
            page.value = RenameVideosUiState.ReadyList()
            assertEquals(false, isKeptOn())
        }
    }

    /** Notes the web pages that [content] opens, in place of opening them. */
    @Composable
    private fun NotingPages(pages: MutableList<String>, content: @Composable () -> Unit) {
        val context = LocalContext.current
        val catching = remember(context) {
            object : ContextWrapper(context) {
                override fun startActivity(intent: Intent) {
                    pages += intent.dataString.orEmpty()
                }
            }
        }
        CompositionLocalProvider(LocalContext provides catching, content = content)
    }

    @Test
    fun theAskForAStar() {
        val pages = mutableListOf<String>()
        var closed = 0
        inBothLooks({ NotingPages(pages) { StarDialog { closed++ } } }) {
            sees("Do you like Video Splitter?")
            find(hasText("Not now") and hasClickAction()).performClick()
            find(hasText("Star on GitHub") and hasClickAction()).performClick()
        }
        assertEquals(4, closed)
        assertEquals(List(2) { "https://github.com/worlon-code/splitandmerge" }, pages)
    }

    @Test
    fun everySettingAndLink() {
        val pages = mutableListOf<String>()
        val viewModel = settings()
        val opened = mutableListOf<String>()
        val links = SettingsLinks(
            { opened += "rules" }, { opened += "rename" }, { opened += "help" }, { opened += "logs" }, { opened += "licences" }, { opened += "updates" }
        )
        inBothLooks({ NotingPages(pages) { SettingsScreen(viewModel, links) {} } }) { look ->
            val isBlocks = look == AppLook.BLOCKS
            sees("Not set", "9 GB", "0.0.18", if (isBlocks) "No battery limits" else "Run without battery limits")
            tap(if (isBlocks) "Classic" else "Blocks")
            tap("Blue")
            tap("Mix your own colour")
            type("Colour code", "#12")
            find(hasText("Use this colour") and hasClickAction()).assertIsNotEnabled()
            type("Colour code", "#FFCC00")
            tap("Use this colour")
            tap("Dark")
            tap(if (isBlocks) "Screen stays on" else "Keep screen on while working")
            tap("Copy parts first when merging")
            tap(if (isBlocks) "Size limit per part" else "Largest part size")
            type("Size in GB", "4.5")
            tap("Save")
            tap(if (isBlocks) "Title cleanup rules" else "Cleanup rules")
            tap("Rename videos")
            tap("How to use")
            tap(if (isBlocks) "Logs" else "Diagnostic logs")
            tap(if (isBlocks) "Licences" else "Open source licences")
            tap(if (isBlocks) "Updates" else "Check for updates")
            listOf("worlon-code", "Zip splitter", "HTML Viewer", "PDF Manager").forEach { tap(it) }
        }
        val github = "https://github.com/worlon-code"
        val expected = listOf(github, "$github/ZipSplitter", "$github/HtmlViewer", "$github/passwordpdf-releases")
        assertEquals(expected + expected, pages)
        val all = listOf("rules", "rename", "help", "logs", "licences", "updates")
        assertEquals(all + all, opened)
        verify(exactly = 1) { viewModel.updateLook(AppLook.BLOCKS) }
        verify(exactly = 1) { viewModel.updateLook(AppLook.CLASSIC) }
        verify(exactly = 2) { viewModel.updateColor(AppColor.BLUE.seed) }
        verify(exactly = 2) { viewModel.updateColor(0xFFFFCC00.toInt()) }
        verify(exactly = 2) { viewModel.updateTheme(ThemeMode.DARK) }
        verify(exactly = 2) { viewModel.toggleKeepScreenOn(true) }
        verify(exactly = 2) { viewModel.toggleReliability(false) }
        verify(exactly = 2) { viewModel.updateCapGb(4.5f) }
    }

    @Test
    fun theTourCanBeReadOrSkipped() {
        var settings by mutableStateOf(StoredSettings())
        val chosen = mutableListOf<String>()
        val pages = mutableListOf<String>()
        var done = 0
        inBothLooks({
            NotingPages(pages) {
                TourScreen(settings, { chosen += it.name }, { chosen += AppColor.entries.first { color -> color.seed == it }.label }, { chosen += it.name }, { done++ })
            }
        }) { look ->
            settings = StoredSettings(look = look)
            sees("Welcome to Video Splitter", "1 of 3")
            tap("Like the app? Star it on GitHub")
            tap("Next")
            sees("Start a job and carry on")
            tap("Back")
            sees("Welcome to Video Splitter")
            tap("Skip")
            tap("Next")
            tap("Next")
            sees("Choose how it looks", "3 of 3")
            tap("Blocks")
            tap("Purple")
            tap("Dark")
            tap("Choose where to save")
        }
        assertEquals(4, done)
        assertEquals(List(2) { "https://github.com/worlon-code/splitandmerge" }, pages)
        assertEquals(listOf("BLOCKS", "Purple", "DARK", "BLOCKS", "Purple", "DARK"), chosen)
    }

    @Test
    fun anUpdateIsDownloadedAndInstalled() {
        val ready = UpdateState.Available(99, "0.1.0", listOf("Two designs"), "https://example.com/app.apk", "0", 48_000_000L)
        val viewModel = settings()
        val shown = MutableStateFlow<UpdateState>(ready)
        every { viewModel.updateState } returns shown
        inBothLooks({ UpdatesScreen(viewModel) {} }) {
            shown.value = ready
            sees("0.1.0", "Two designs")
            tap("Download")
            shown.value = UpdateState.Idle
            composeTestRule.waitForIdle()
            tap("Check for updates")
        }
        verify(exactly = 2) { viewModel.downloadUpdate(ready) }
        verify(atLeast = 2) { viewModel.checkForUpdates() }
    }

    @Test
    fun rulesAreSwitchedEditedAndDeleted() {
        val rules = listOf(
            CleanupPatternEntity(id = "own", label = "Team name", regex = "team", replacement = "", enabled = true, isBuiltIn = false, orderIndex = 1, createdAt = 0L)
        )
        val viewModel = mockk<CleanupPatternsViewModel>(relaxed = true) {
            every { state } returns MutableStateFlow(CleanupState(rules, "Sample team.mkv", "Sample"))
        }
        inBothLooks({ CleanupPatternsScreen(viewModel) {} }) { look ->
            tap("Edit Team name")
            type("Pattern (regex)", "(")
            find(hasText("Save") and hasClickAction()).assertIsNotEnabled()
            type("Pattern (regex)", "crew")
            tap("Save")
            tap("Delete Team name")
            tap(if (look == AppLook.BLOCKS) "Add a rule" else "Add your own")
            type("Name", "Resolution")
            type("Pattern (regex)", "1080p")
            tap("Save")
        }
        verify(exactly = 2) { viewModel.updatePattern("own", "crew", "Team name", "") }
        verify(exactly = 2) { viewModel.deletePattern("own") }
        verify(exactly = 2) { viewModel.addPattern("1080p", "Resolution", "") }
    }

    @Test
    fun rulesSayWhatWentWrongAndWhenNothingIsLeft() {
        val shown = MutableStateFlow(CleanupState(emptyList(), "Sample.mkv", ""))
        val viewModel = mockk<CleanupPatternsViewModel>(relaxed = true) {
            every { state } returns shown
            every { clearSnackbarMessage() } answers { shown.value = shown.value.copy(snackbarMessage = null) }
        }
        inBothLooks({ CleanupPatternsScreen(viewModel) {} }) {
            shown.value = shown.value.copy(snackbarMessage = "The rules could not be saved: No space left")
            sees("Nothing is left of this name", "The rules could not be saved: No space left")
            composeTestRule.waitUntil(8_000) { composeTestRule.onAllNodesWithText("could not be saved", substring = true).fetchSemanticsNodes().isEmpty() }
        }
    }

    @Test
    fun aFolderWithoutRoomIsRefusedWithTheReason() {
        var again = 0
        inBothLooks({ FolderValidationDialog(OutputFolderValidation.InsufficientSpace(1L shl 30, 300L shl 20), { again++ }, {}) }) {
            sees("Folder unavailable", "Not enough free space here. Need 1.0 GB, have 0.3 GB free.")
            tap("Pick")
        }
        assertEquals(2, again)
    }

    @Test
    fun logsAreOpenedSharedAndCleared() {
        val files = listOf(LogFile("today.txt", 2_200_000, System.currentTimeMillis()), LogFile("old.txt", 341, 1_000_000_000_000L))
        val shown = LogViewerState(files, files[0], listOf(LogLine(1, "2026-01-05T20:14:00.120+01:00  I/Jobs: App started")), truncated = true)
        val viewModel = mockk<LogViewerViewModel>(relaxed = true) {
            every { state } returns MutableStateFlow(shown)
            every { shareEvents } returns MutableSharedFlow()
        }
        inBothLooks({ LogViewerScreen(viewModel) {} }) {
            sees("App started", "Showing the last 500 KB")
            tap("341")
            tap("Share log")
            tap("More")
            tap("Clear all logs")
        }
        verify(exactly = 2) { viewModel.selectFile("old.txt") }
        verify(exactly = 2) { viewModel.share("today.txt") }
        verify(exactly = 2) { viewModel.setShowClearConfirm(true) }
    }

    @Test
    fun aLicenceOpensAndAFailedListCanBeTriedAgain() {
        var state by mutableStateOf(OssNoticesUiState(false, listOf(LicenseNotice("Timber", "Jake Wharton", "Apache-2.0", "https://example.com"))))
        val opened = mutableListOf<String>()
        var retries = 0
        val shown = state
        inBothLooks({ OssNoticesPage(state, {}, { retries++ }, { opened += "$it" }) }) {
            state = shown
            tap("Timber")
            state = OssNoticesUiState(false, error = "The file is missing")
            tap("Try again")
        }
        assertEquals(2, opened.size)
        assertEquals(2, retries)
    }

    @Composable
    private fun Page(content: @Composable () -> Unit) {
        Surface { Column { content() } }
    }

    private companion object {
        const val WIDTH = 392
        const val HEIGHT = 760
    }
}
