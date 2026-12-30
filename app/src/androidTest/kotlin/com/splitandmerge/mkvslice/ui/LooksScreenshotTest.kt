package com.splitandmerge.mkvslice.ui

import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.splitandmerge.mkvslice.data.db.entity.CleanupPatternEntity
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.data.settings.SettingsState as StoredSettings
import com.splitandmerge.mkvslice.data.update.UpdateState
import com.splitandmerge.mkvslice.domain.cleanup.DEFAULT_CLEANUP_PATTERNS
import com.splitandmerge.mkvslice.domain.defaulttracks.model.EditSpec
import com.splitandmerge.mkvslice.domain.defaulttracks.model.TrackInfo
import com.splitandmerge.mkvslice.domain.model.Job
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import com.splitandmerge.mkvslice.domain.model.SplitMode
import com.splitandmerge.mkvslice.domain.progress.JobPhaseHint
import com.splitandmerge.mkvslice.domain.rename.RenameBatchResult
import com.splitandmerge.mkvslice.domain.rename.RenameDecision
import com.splitandmerge.mkvslice.domain.rename.RenameResult
import com.splitandmerge.mkvslice.domain.rename.RenameStatus
import com.splitandmerge.mkvslice.domain.smooth.SmoothSize
import com.splitandmerge.mkvslice.domain.tracks.TrackOption
import com.splitandmerge.mkvslice.engine.StreamInfo
import com.splitandmerge.mkvslice.theme.AppColor
import com.splitandmerge.mkvslice.theme.LocalAppLook
import com.splitandmerge.mkvslice.theme.VideoSplitterTheme
import com.splitandmerge.mkvslice.ui.cleanup.CleanupPatternsScreen
import com.splitandmerge.mkvslice.ui.cleanup.CleanupPatternsViewModel
import com.splitandmerge.mkvslice.ui.cleanup.CleanupState
import com.splitandmerge.mkvslice.ui.cleanup.TestPart
import com.splitandmerge.mkvslice.ui.cleanup.nameSteps
import com.splitandmerge.mkvslice.ui.defaulttracks.DefaultTracksFlowScreen
import com.splitandmerge.mkvslice.ui.defaulttracks.DefaultTracksUiState
import com.splitandmerge.mkvslice.ui.defaulttracks.DefaultTracksViewModel
import com.splitandmerge.mkvslice.ui.defaulttracks.FileRowState
import com.splitandmerge.mkvslice.ui.filedetails.FileDetails
import com.splitandmerge.mkvslice.ui.filedetails.FileDetailsScreen
import com.splitandmerge.mkvslice.ui.filedetails.FileDetailsUiState
import com.splitandmerge.mkvslice.ui.filedetails.FileDetailsViewModel
import com.splitandmerge.mkvslice.ui.filedetails.trackOf
import com.splitandmerge.mkvslice.ui.help.HelpScreen
import com.splitandmerge.mkvslice.ui.library.JobActions
import com.splitandmerge.mkvslice.ui.library.JobDetails
import com.splitandmerge.mkvslice.ui.library.JobsScreen
import com.splitandmerge.mkvslice.ui.library.LibraryScreen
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
import com.splitandmerge.mkvslice.ui.progress.Piece
import com.splitandmerge.mkvslice.ui.progress.PieceState
import com.splitandmerge.mkvslice.ui.progress.ProgressState
import com.splitandmerge.mkvslice.ui.progress.WaitingLine
import com.splitandmerge.mkvslice.ui.rename.InlineCreateState
import com.splitandmerge.mkvslice.ui.rename.NameFields
import com.splitandmerge.mkvslice.ui.rename.RenameFileRowState
import com.splitandmerge.mkvslice.ui.rename.RenameVideosScreen
import com.splitandmerge.mkvslice.ui.rename.RenameVideosUiState
import com.splitandmerge.mkvslice.ui.rename.RenameVideosViewModel
import com.splitandmerge.mkvslice.ui.rename.RuleForm
import com.splitandmerge.mkvslice.ui.rename.RulesPart
import com.splitandmerge.mkvslice.ui.rename.StepsPart
import com.splitandmerge.mkvslice.ui.result.MergeResultScreen
import com.splitandmerge.mkvslice.ui.result.MergeResultUiState
import com.splitandmerge.mkvslice.ui.result.MergeResultViewModel
import com.splitandmerge.mkvslice.ui.result.OutputFile
import com.splitandmerge.mkvslice.ui.result.SplitResultScreen
import com.splitandmerge.mkvslice.ui.result.SplitResultUiState
import com.splitandmerge.mkvslice.ui.result.SplitResultViewModel
import com.splitandmerge.mkvslice.ui.settings.DeveloperCards
import com.splitandmerge.mkvslice.ui.settings.SettingsLinks
import com.splitandmerge.mkvslice.ui.settings.SettingsScreen
import com.splitandmerge.mkvslice.ui.settings.SettingsState
import com.splitandmerge.mkvslice.ui.settings.SettingsViewModel
import com.splitandmerge.mkvslice.ui.settings.UpdatesScreen
import com.splitandmerge.mkvslice.ui.star.StarDialog
import com.splitandmerge.mkvslice.ui.tour.TourScreen
import com.splitandmerge.mkvslice.ui.smooth.SmoothNeed
import com.splitandmerge.mkvslice.ui.smooth.SmoothScreen
import com.splitandmerge.mkvslice.ui.smooth.SmoothState
import com.splitandmerge.mkvslice.ui.smooth.SmoothViewModel
import com.splitandmerge.mkvslice.ui.smooth.SmoothWindow
import com.splitandmerge.mkvslice.ui.smooth.SmoothWindowState
import com.splitandmerge.mkvslice.ui.smooth.VideoToSmooth
import com.splitandmerge.mkvslice.ui.splitconfig.SizeUnit
import com.splitandmerge.mkvslice.ui.splitconfig.SplitConfigScreen
import com.splitandmerge.mkvslice.ui.splitconfig.SplitConfigState
import com.splitandmerge.mkvslice.ui.splitconfig.SplitConfigViewModel
import com.splitandmerge.mkvslice.ui.splitconfig.SplitReview
import com.splitandmerge.mkvslice.ui.splitconfig.TrackList
import com.splitandmerge.mkvslice.ui.splitmany.SplitManyScreen
import com.splitandmerge.mkvslice.ui.splitmany.SplitManyState
import com.splitandmerge.mkvslice.ui.splitmany.SplitManyViewModel
import com.splitandmerge.mkvslice.ui.splitmany.VideoCheck
import com.splitandmerge.mkvslice.ui.splitmany.VideoToSplit
import io.mockk.every
import io.mockk.mockk
import java.io.File
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Rule
import org.junit.Test

/** Draws screens in both looks, light and dark, at the size of a phone and of a tablet. */
class LooksScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private class Size(val name: String, val width: Int, val height: Int) {
        val isTablet get() = width >= 600
    }

    private val phone = Size("phone", 392, 760)
    private val tablet = Size("tablet", 1280, 800)
    private val uprightTablet = Size("upright", 800, 1280)

    /** Pictures of [screen], one for each look, light and dark. A tablet is held sideways and upright. */
    private fun draw(name: String, size: Size, color: Int? = null, before: () -> Unit = {}, screen: @Composable () -> Unit) {
        var look by mutableStateOf(AppLook.CLASSIC)
        var isDark by mutableStateOf(false)
        var page by mutableStateOf(size)
        composeTestRule.setContent {
            val pixels = LocalConfiguration.current.screenWidthDp * LocalDensity.current.density
            val config = Configuration(LocalConfiguration.current).apply {
                screenWidthDp = page.width
                screenHeightDp = page.height
            }
            CompositionLocalProvider(
                LocalConfiguration provides config,
                LocalDensity provides Density(pixels / page.width, 1f)
            ) {
                VideoSplitterTheme(darkTheme = isDark, look = look, color = color) {
                    Box(Modifier.requiredSize(page.width.dp, page.height.dp).testTag("page"), contentAlignment = Alignment.TopStart) {
                        key(look, isDark, page) { screen() }
                    }
                }
            }
        }
        val folder = File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "screenshots")
        folder.mkdirs()
        for (nextPage in if (size.isTablet) listOf(size, uprightTablet) else listOf(size)) for (nextLook in AppLook.entries) for (dark in listOf(false, true)) {
            page = nextPage
            look = nextLook
            isDark = dark
            composeTestRule.waitForIdle()
            before()
            composeTestRule.waitForIdle()
            val picture = composeTestRule.onNodeWithTag("page").captureToImage().asAndroidBitmap()
            File(folder, "look_${name}_${nextPage.name}_${nextLook.name.lowercase()}_${if (dark) "dark" else "light"}.png")
                .outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    // ---------------------------------------------------------------- Home and Jobs

    private fun library(): LibraryViewModel {
        val now = System.currentTimeMillis()
        val hour = 3_600_000L
        fun job(id: String, name: String, type: JobType, status: JobStatus, age: Long) = Job(
            id = id, type = type, status = status, createdAt = now - age, updatedAt = now - age + 60_000,
            inputPathUri = "", outputPathUri = "", outputBaseName = name
        )
        val jobs = listOf(
            job("q", "Sample Show S01E03", JobType.SMOOTH, JobStatus.QUEUED, 60_000),
            job("r", "Sample Movie One (2024)", JobType.SPLIT, JobStatus.RUNNING, 5 * 60_000)
                .copy(progress = 0.45f, totalParts = 3, finishedParts = 1, etaSeconds = 240),
            job("f", "Sample Movie Two (2025) with a long name", JobType.SPLIT, JobStatus.FAILED, hour)
                .copy(totalParts = 4, finishedParts = 2, errorDetails = "Not enough space on this phone"),
            job("d", "Sample Clip Three", JobType.SPLIT, JobStatus.DONE, 26 * hour)
                .copy(totalParts = 4, files = 4, bytes = 9_200_000_000L),
            job("m", "Sample Movie Four", JobType.MERGE, JobStatus.DONE, 27 * hour).copy(files = 3),
            job("c", "Season 1", JobType.SET_DEFAULT_TRACKS, JobStatus.CANCELLED, 50 * hour).copy(files = 12)
        )
        return mockk(relaxed = true) {
            every { state } returns MutableStateFlow(LibraryState(jobs, isInitialLoad = false))
            every { orphanJournals } returns MutableStateFlow(emptyList())
            every { navigationEvents } returns emptyFlow()
            every { rollbackMessages } returns emptyFlow()
        }
    }

    @Test
    fun homeOnAPhone() {
        val viewModel = library()
        draw("home", phone) { LibraryScreen(viewModel, {}, { _, _ -> }, {}, {}, {}, {}, {}) }
    }

    @Test
    fun homeOnATablet() {
        val viewModel = library()
        draw("home", tablet) { LibraryScreenTablet(viewModel, {}, { _, _ -> }, {}, {}, {}, {}, {}) }
    }

    @Test
    fun jobsOnAPhone() {
        val viewModel = library()
        draw("jobs", phone) { JobsScreen(viewModel, isTablet = false, {}, {}, {}, {}) }
    }

    @Test
    fun jobDetailsOnAPhone() {
        val job = library().state.value.jobs.first { it.status == JobStatus.FAILED }
        draw("job_details", phone) {
            Surface { JobDetails(job, JobActions({}, {}, {}, {}), Modifier.padding(20.dp)) }
        }
    }

    @Test
    fun jobsOnATablet() {
        val viewModel = library()
        draw("jobs", tablet, before = { composeTestRule.onNodeWithText("Sample Movie Two", substring = true).performClick() }) { JobsScreen(viewModel, isTablet = true, {}, {}, {}, {}) }
    }

    private fun selectThree() {
        listOf("Sample Movie One", "Sample Show S01E03", "Sample Clip Three").forEachIndexed { index, name ->
            val row = composeTestRule.onNodeWithText(name, substring = true)
            if (index == 0) row.performTouchInput { longClick() } else row.performClick()
            composeTestRule.waitForIdle()
        }
    }

    @Test
    fun selectedJobsOnAPhone() {
        val viewModel = library()
        draw("jobs_selected", phone, before = ::selectThree) { JobsScreen(viewModel, isTablet = false, {}, {}, {}, {}) }
    }

    @Test
    fun selectedJobsOnATablet() {
        val viewModel = library()
        draw("jobs_selected", tablet, before = ::selectThree) { JobsScreen(viewModel, isTablet = true, {}, {}, {}, {}) }
    }

    // ---------------------------------------------------------------- Split

    private val tracks = listOf(
        TrackOption(1, true, "English", "E-AC3, 5.1"), TrackOption(2, true, "Hindi", "AAC, stereo"),
        TrackOption(3, false, "English", "Text (SRT)"), TrackOption(4, false, "Spanish", "Text (SRT), forced")
    )

    private val split = SplitConfigState(
        uri = "content://film", filename = "Sample Movie One (2024) 1080p.mkv", baseName = "Sample Movie One (2024)",
        fileSizeBytes = 15_246_000_000L, fileDurationSec = 7864.0, predictedPartCount = 3, predictedPartSizeGb = 4.7f,
        isReading = false, videoLine = "14.20 GB · 2:11:04 · 1080p HEVC · 2 audio · 2 subtitles", tracks = tracks,
        outputFolder = "content://com.android.externalstorage.documents/tree/primary%3AMovies"
    )

    private fun splitScreen(name: String, size: Size, state: SplitConfigState, color: Int? = null, before: () -> Unit = {}) {
        val viewModel = mockk<SplitConfigViewModel>(relaxed = true) {
            every { this@mockk.state } returns MutableStateFlow(state)
            every { validationResult } returns MutableStateFlow(null)
            every { isConfigValid() } returns true
            every { whatIsMissing() } returns null
            every { getByteSizeCapError() } returns null
        }
        draw(name, size, color, before) {
            SplitConfigScreen(viewModel, size.isTablet, {}, {}, { _, _ -> }, {}, {})
        }
    }

    @Test
    fun splitOnAPhone() = splitScreen("split", phone, split)

    @Test
    fun splitOnATablet() = splitScreen("split", tablet, split.copy(leftOut = setOf(2)))

    @Test
    fun tracksOnATablet() = splitScreen("split_tracks", tablet, split.copy(leftOut = setOf(2)), before = {
        composeTestRule.onNodeWithText("Audio and subtitles").performClick()
    })

    @Test
    fun byteSplitOnAPhone() = splitScreen(
        "split_exact", phone,
        split.copy(isByteSplit = true, mode = SplitMode.SIZE_CAP_ONLY, byteSizeCapInput = "700", byteSplitSizeUnit = SizeUnit.MB, predictedPartCount = 21, predictedPartSizeGb = 0.68f)
    )

    @Test
    fun aVideoThatCantBeReadOnAPhone() =
        splitScreen("split_unreadable", phone, split.copy(videoLine = "", readError = "Invalid data found when processing input"))

    @Test
    fun splitReviewOnAPhone() = draw("split_review", phone) { Surface { SplitReview(split.copy(leftOut = setOf(2)), {}, {}) } }

    @Test
    fun tracksOnAPhone() = draw("split_tracks", phone) {
        Surface { TrackList(split.copy(leftOut = setOf(2)), { _, _ -> }, {}, Modifier.padding(20.dp)) }
    }

    private fun videoDetails(size: Size) {
        val streams = listOf(
            StreamInfo(0, "video", "hevc", width = 1920, height = 1080, frameRate = 23.976, profile = "Main 10"),
            StreamInfo(1, "audio", "eac3", channels = 6, language = "eng", disposition = mapOf("default" to 1)),
            StreamInfo(2, "audio", "aac", channels = 2, language = "hin", title = "Commentary"),
            StreamInfo(3, "subtitle", "subrip", language = "eng"),
            StreamInfo(4, "subtitle", "hdmv_pgs_subtitle", language = "und", disposition = mapOf("forced" to 1)),
            StreamInfo(5, "attachment", "ttf", attachmentName = "Sample Font.ttf", attachmentMimeType = "font/ttf")
        )
        val details = FileDetails("content://film", split.filename, split.fileSizeBytes, 7864.0, "1920x1080", "matroska,webm", streams.map(::trackOf))
        val viewModel = mockk<FileDetailsViewModel>(relaxed = true) {
            every { uiState } returns MutableStateFlow(FileDetailsUiState(isLoading = false, details = details))
        }
        draw("video_details", size) { FileDetailsScreen(viewModel, {}, {}) }
    }

    @Test
    fun videoDetailsOnAPhone() = videoDetails(phone)

    @Test
    fun videoDetailsOnATablet() = videoDetails(tablet)

    private fun splitMany(size: Size) {
        val viewModel = mockk<SplitManyViewModel>(relaxed = true) {
            every { state } returns MutableStateFlow(
                SplitManyState(
                    videos = listOf(
                        VideoToSplit("content://1", "Sample Show S01E01.mkv", "Sample Show S01E01", VideoCheck.READY, 15_246_000_000L),
                        VideoToSplit("content://2", "Sample Show S01E02.mkv", "Sample Show S01E02", VideoCheck.READING),
                        VideoToSplit("content://3", "notes.mkv", "notes", VideoCheck.UNREADABLE)
                    ),
                    outputFolder = ""
                )
            )
        }
        draw("split_several", size) { SplitManyScreen(viewModel, size.isTablet, {}, {}) }
    }

    @Test
    fun splitSeveralOnAPhone() = splitMany(phone)

    @Test
    fun splitSeveralOnATablet() = splitMany(tablet)

    private val threeParts = listOf(
        Piece("1", "Part 1", "0:00 to 43:12 · 4.70 GB · done", PieceState.DONE),
        Piece("2", "Part 2", "writing", PieceState.RUNNING),
        Piece("3", "Part 3", "waiting", PieceState.WAITING)
    )
    private val splitting = ProgressState(
        jobId = "job", fileName = "Sample Movie One", status = JobStatus.RUNNING, pct = 60, phaseLabel = "Part 2 of 3",
        speed = "118 MB/s", secondsLeft = 240, pieces = threeParts
    )

    private fun progress(name: String, size: Size, state: ProgressState, color: Int? = null) {
        val viewModel = mockk<JobProgressViewModel>(relaxed = true) { every { this@mockk.state } returns MutableStateFlow(state) }
        draw(name, size, color) { JobProgressScreen(viewModel, "job", {}, {}, size.isTablet) }
    }

    @Test
    fun progressOnAPhone() = progress("progress", phone, splitting)

    @Test
    fun progressOnATablet() = progress("progress", tablet, splitting)

    private val reading = splitting.copy(
        pct = 0, phaseLabel = "Finding where to cut…", speed = null, secondsLeft = null, phaseHint = JobPhaseHint.Analyzing,
        pieces = emptyList(), sourceBytes = 15_246_000_000L
    )

    @Test
    fun progressReadingOnAPhone() = progress("progress_reading", phone, reading)

    @Test
    fun progressReadingOnATablet() = progress("progress_reading", tablet, reading)

    private val waiting = splitting.copy(
        fileName = "Sample Movie Two", status = JobStatus.QUEUED, pct = 0, phaseLabel = "Waiting", speed = null, secondsLeft = null,
        pieces = threeParts.map { it.copy(note = "waiting", state = PieceState.WAITING) },
        line = WaitingLine(2, "Sample Movie One", JobType.SPLIT, 60, isNextRunning = true)
    )

    @Test
    fun progressWaitingOnAPhone() = progress("progress_waiting", phone, waiting)

    @Test
    fun progressWaitingOnATablet() = progress("progress_waiting", tablet, waiting)

    private val failed = splitting.copy(
        status = JobStatus.FAILED, phaseLabel = "Failed", speed = null, secondsLeft = null, error = "Not enough space on this phone",
        pieces = threeParts.map { if (it.label == "2") it.copy(note = "not finished", state = PieceState.FAILED) else it }
    )

    @Test
    fun progressFailedOnAPhone() = progress("progress_failed", phone, failed)

    @Test
    fun progressFailedOnATablet() = progress("progress_failed", tablet, failed)

    private val smoothing = ProgressState(
        jobId = "job", fileName = "Sample Clip Three (smooth)", jobType = JobType.SMOOTH, status = JobStatus.RUNNING, pct = 35,
        phaseLabel = "Re-encoding the picture", speed = "1.5x", secondsLeft = 800,
        pieces = listOf(
            Piece("Look", "Looking at the video", "done", PieceState.DONE),
            Piece("Check", "Checking the fastest way on this phone", "done", PieceState.DONE),
            Piece("Picture", "Re-encoding the picture", "now", PieceState.RUNNING),
            Piece("Tracks", "Putting the tracks together", "waiting", PieceState.WAITING)
        ),
        details = listOf("Picture" to "1920 x 1080 HEVC", "Reading" to "This phone's own decoder")
    )

    @Test
    fun progressSmoothOnAPhone() = progress("progress_smooth", phone, smoothing)

    @Test
    fun progressSmoothOnATablet() = progress("progress_smooth", tablet, smoothing)

    /** The same job further on, for the moving picture in the README. */
    private fun demo(pct: Int) = progress("demo_$pct", phone, smoothing.copy(pct = pct, speed = "8.0x", secondsLeft = 225 * (100 - pct) / 100))

    @Test
    fun demoAt8() = demo(8)

    @Test
    fun demoAt31() = demo(31)

    @Test
    fun demoAt57() = demo(57)

    @Test
    fun demoAt83() = demo(83)

    @Test
    fun smallWindowOverAnotherApp() = draw("small_window", Size("phone", 240, 135)) {
        SmoothWindow(SmoothWindowState("57%", "Sample Clip Three (smooth)", 57, "1 min left"))
    }

    private fun splitResult(size: Size) {
        val folder = "content://com.android.externalstorage.documents/tree/primary%3AMovies/document/primary%3AMovies%2FSample%20Movie%20One"
        val parts = (1..3).map {
            OutputFile("Sample Movie One.part00$it.mkv", 5_046_000_000L, "content://part/$it", (it - 1) * 2592.0, it * 2592.0)
        }
        val viewModel = mockk<SplitResultViewModel>(relaxed = true) {
            every { uiState } returns MutableStateFlow(SplitResultUiState(false, "Sample Movie One", 3, parts, folder))
        }
        draw("split_result", size) { SplitResultScreen("job", {}, {}, viewModel, size.isTablet) }
    }

    @Test
    fun splitResultOnAPhone() = splitResult(phone)

    @Test
    fun splitResultOnATablet() = splitResult(tablet)

    private val merged = MergeResultUiState(
        isLoading = false, partCount = 3, outputFilename = "Sample Show S01E01.mkv",
        outputUri = "content://com.android.externalstorage.documents/tree/primary%3AMovies/document/primary%3AMovies%2FMerged%2FSample.mkv",
        outputSizeBytes = 2_254_000_000L, durationSeconds = 2736.0, audioTracks = 2, subtitleTracks = 2, chapterCount = 6, timeTakenMs = 74_000L
    )

    private fun newVideo(name: String, size: Size, state: MergeResultUiState) {
        val viewModel = mockk<MergeResultViewModel>(relaxed = true) { every { uiState } returns MutableStateFlow(state) }
        draw(name, size) { MergeResultScreen(viewModel, {}, size.isTablet) }
    }

    @Test
    fun mergeResultOnAPhone() = newVideo("merge_result", phone, merged)

    @Test
    fun mergeResultOnATablet() = newVideo("merge_result", tablet, merged)

    private val smooth = merged.copy(
        isSmooth = true, longestJumpSeconds = 1.0, outputFilename = "Sample Clip Three (smooth).mkv", chapterCount = 0, details = smoothing.details
    )

    @Test
    fun smoothResultOnAPhone() = newVideo("smooth_result", phone, smooth)

    @Test
    fun smoothResultOnATablet() = newVideo("smooth_result", tablet, smooth)

    private val movies = "content://com.android.externalstorage.documents/tree/primary%3AMovies"

    private val mergeParts = listOf(
        MergePart("1", 0, "Sample.Show.S01E01.part001.mkv", "content://a/1", 565_000_000L, 724.0, audioTracks = 2, subtitleTracks = 2),
        MergePart("2", 1, "Sample.Show.S01E01.part002.mkv", "content://a/2", 702_000_000L, 910.0, audioTracks = 2, subtitleTracks = 2),
        MergePart("3", 2, "Sample.Show.S01E01.part003.mkv", "content://a/3", 850_000_000L, 1102.0, audioTracks = 2, subtitleTracks = 2)
    )

    private fun mergeOrder(name: String, size: Size, state: MergeOrderState) {
        val viewModel = mockk<MergeOrderViewModel>(relaxed = true) { every { this@mockk.state } returns MutableStateFlow(state) }
        draw(name, size) { MergeOrderScreen(viewModel, {}, {}, size.isTablet) }
    }

    @Test
    fun mergePartsOnAPhone() = mergeOrder("merge_parts", phone, MergeOrderState(parts = mergeParts))

    @Test
    fun mergePartsOnATablet() = mergeOrder("merge_parts", tablet, MergeOrderState(parts = mergeParts))

    private val exactParts = MergeOrderState(
        parts = mergeParts.mapIndexed { i, part -> part.copy(name = "Sample Movie.part00${i + 1}.mkv", durationSec = 0.0, audioTracks = null) },
        isByteMerge = true
    )

    @Test
    fun mergeExactPartsOnAPhone() = mergeOrder("merge_exact", phone, exactParts)

    private val wrongPart = MergeOrderState(
        parts = mergeParts.map { if (it.id == "2") it.copy(name = "Another sample.mkv", errorDetails = "Not like part 1") else it },
        isCompatible = false,
        compatibilityError = "Track 0 (video) is HEVC in Part 1 and H264 in Part 2."
    )

    @Test
    fun mergeWrongPartOnAPhone() = mergeOrder("merge_wrong", phone, wrongPart)

    @Test
    fun mergeEmptyOnAPhone() = mergeOrder("merge_empty", phone, MergeOrderState())

    private fun mergeName(size: Size) {
        val viewModel = mockk<MergeConfigViewModel>(relaxed = true) {
            every { state } returns MutableStateFlow(MergeConfigState(partsUris = "a,b,c", outputBaseName = "Sample Show S01E01", outputFolder = movies))
            every { validationResult } returns MutableStateFlow(null)
        }
        draw("merge_name", size) { MergeConfigScreen(viewModel, {}, {}, size.isTablet, mergeParts) }
    }

    @Test
    fun mergeNameOnAPhone() = mergeName(phone)

    @Test
    fun mergeNameOnATablet() = mergeName(tablet)

    private val smoothVideos = SmoothState(
        videos = listOf(
            VideoToSmooth("1", "Sample Trip.mkv", SmoothNeed.NEEDED, true, 30.0, sizeBytes = 3_000_000_000L, workSeconds = 1700, resultBytes = mapOf(SmoothSize.SAME to 3_000_000_000L)),
            VideoToSmooth("2", "Sample Walk.mp4", SmoothNeed.NEEDED, true, 20.0, sizeBytes = 1_200_000_000L, workSeconds = 800, resultBytes = mapOf(SmoothSize.SAME to 1_200_000_000L)),
            VideoToSmooth("3", "Sample Nature.mkv", SmoothNeed.SMOOTH, gapSeconds = 1.0, sizeBytes = 900_000_000L),
            VideoToSmooth("4", "Sample broken file.mkv", SmoothNeed.IMPOSSIBLE, problem = "This file can't be read.")
        ),
        outputFolder = movies
    )

    private fun smoothSeeking(name: String, size: Size, state: SmoothState) {
        val viewModel = mockk<SmoothViewModel>(relaxed = true) { every { this@mockk.state } returns MutableStateFlow(state) }
        draw(name, size) { SmoothScreen(viewModel, {}, {}, size.isTablet) }
    }

    @Test
    fun smoothSeekingOnAPhone() = smoothSeeking("smooth", phone, smoothVideos)

    @Test
    fun smoothSeekingOnATablet() = smoothSeeking("smooth", tablet, smoothVideos)

    @Test
    fun smoothSeekingEmptyOnAPhone() = smoothSeeking("smooth_empty", phone, SmoothState())

    private fun sound(number: Long, language: String, isDefault: Boolean, title: String? = null) =
        TrackInfo(number, 2, language, if (isDefault) 1 else 0, 0, title, "A_AAC", 0L, null, null, 0L, emptyList())

    private fun text(number: Long, language: String, isForced: Boolean) =
        TrackInfo(number, 17, language, 0, if (isForced) 1 else 0, null, "S_TEXT/UTF8", 0L, null, null, 0L, emptyList())

    private fun trackFile(id: Int, name: String, status: String) = FileRowState(
        "$id", name, 800_000_000L, true, status = status,
        audioTracks = listOf(sound(1, "jpn", true), sound(2, "eng", false), sound(3, "eng", false, "Commentary")),
        subtitleTracks = listOf(text(4, "eng", false), text(5, "eng", true)),
        currentSpec = EditSpec(1, 4, false), chosenSpec = EditSpec(2, 4, false)
    )

    private val trackFiles = listOf(
        trackFile(1, "Sample.Show.S01E01.mkv", "WILL_CHANGE"),
        trackFile(2, "Sample.Show.S01E02.mkv", "WILL_CHANGE"),
        trackFile(3, "Sample.Show.S01E03.mkv", "UNCHANGED").copy(chosenSpec = EditSpec(1, 4, false)),
        FileRowState("4", "notes.txt", 2_000L, false, isChecked = false, status = "SKIPPED", reason = "not-mkv")
    )

    private fun defaultTracks(name: String, size: Size, state: DefaultTracksUiState, files: List<FileRowState> = trackFiles) {
        val viewModel = mockk<DefaultTracksViewModel>(relaxed = true) {
            every { uiState } returns MutableStateFlow(state)
            every { filesList } returns MutableStateFlow(files)
            every { drafts } returns MutableStateFlow(emptyMap())
            every { lastEditedUri } returns MutableStateFlow(null)
            every { applyHint } returns MutableStateFlow(null)
            every { scanNotice } returns null
        }
        draw(name, size) { DefaultTracksFlowScreen(viewModel, {}) }
    }

    @Test
    fun defaultTracksStartOnAPhone() = defaultTracks("tracks_start", phone, DefaultTracksUiState.Idle, emptyList())

    @Test
    fun defaultTracksReadingOnAPhone() =
        defaultTracks("tracks_reading", phone, DefaultTracksUiState.Analyzing("Sample.Show.S01E02.mkv", 1, 3), emptyList())

    @Test
    fun defaultTracksListOnAPhone() = defaultTracks("tracks_list", phone, DefaultTracksUiState.ReadyList())

    @Test
    fun defaultTracksListOnATablet() = defaultTracks("tracks_list", tablet, DefaultTracksUiState.ReadyList("1"))

    @Test
    fun defaultTracksEditorOnAPhone() = defaultTracks("tracks_editor", phone, DefaultTracksUiState.ReadyList("1"))

    private val halfDone = trackFiles.mapIndexed { i, file ->
        when (i) {
            0 -> file.copy(status = "DONE")
            1 -> file.copy(status = "PENDING", applyProgress = 40)
            2 -> file.copy(status = "PENDING")
            else -> file
        }
    }

    @Test
    fun defaultTracksChangingOnAPhone() = defaultTracks("tracks_changing", phone, DefaultTracksUiState.Applying("job", 0.47f), halfDone)

    @Test
    fun defaultTracksChangingOnATablet() = defaultTracks("tracks_changing", tablet, DefaultTracksUiState.Applying("job", 0.47f), halfDone)

    private val allDone = trackFiles.mapIndexed { i, file ->
        when (i) {
            0 -> file.copy(status = "DONE")
            1 -> file.copy(status = "FAILED", reason = "The file can't be changed here.")
            else -> file
        }
    }

    @Test
    fun defaultTracksResultOnAPhone() = defaultTracks("tracks_result", phone, DefaultTracksUiState.Results("job"), allDone)

    @Test
    fun defaultTracksResultOnATablet() = defaultTracks("tracks_result", tablet, DefaultTracksUiState.Results("job"), allDone)

    private fun nameRow(id: Int, old: String, new: String, decision: RenameDecision, target: String = "$new.mkv", isChecked: Boolean = true) = RenameFileRowState(
        id = "$id", uri = "uri$id", displayName = "$old.mkv", sizeBytes = 1L, parentKey = "p", parentKnown = true, supportsRename = true,
        existingNamesInParent = emptyList(), isChecked = isChecked, originalBaseName = old, extension = ".mkv", newBaseName = new,
        decision = decision, targetName = target
    )

    private val names = listOf(
        nameRow(1, "One.Movie.2021.1080p.BluRay.x264", "One Movie (2021)", RenameDecision.RENAME),
        nameRow(2, "Two.Movie.2022.720p.WEBRip.x265", "Two Movie (2022)", RenameDecision.RENAME, "Two Movie (2022) (1).mkv"),
        nameRow(3, "Six Movie (2026)", "Six Movie (2026)", RenameDecision.NO_CHANGE, isChecked = false)
    )

    private val hardNames = names.take(1) + listOf(
        nameRow(4, "Two.Movie.2022.1080p", "Two Movie (2022)", RenameDecision.SKIP_COLLISION, "Two.Movie.2022.1080p.mkv"),
        nameRow(5, "1080p", "", RenameDecision.EXCLUDED_INVALID, "1080p.mkv"),
        nameRow(6, "Cloud clip", "Cloud clip", RenameDecision.EXCLUDED_UNRENAMABLE)
    )

    private val nameRules = listOf(
        "Site names" to "^www\\S+ - ", "Resolution" to "\\.?(1080p|720p).*", "Video codec" to "x26[45]", "Audio" to "DDP?5\\.1",
        "Source" to "BluRay|WEB-?DL", "HDR words" to "HDR10?", "Dots to spaces" to "\\."
    ).mapIndexed { i, (label, regex) -> CleanupPatternEntity("$i", regex, if (i == 6) " " else "", true, true, i, label, 0L) }

    private fun renaming(name: String, size: Size, state: RenameVideosUiState, files: List<RenameFileRowState> = emptyList()) {
        val viewModel = mockk<RenameVideosViewModel>(relaxed = true) {
            every { uiState } returns MutableStateFlow(state)
            every { filesList } returns MutableStateFlow(files)
            every { scanNotice } returns MutableStateFlow(null)
            every { keepScreenOn } returns MutableStateFlow(false)
            every { perRowAutoSuffix } returns MutableStateFlow(setOf("2"))
            every { cleanupPatterns } returns MutableStateFlow(nameRules)
            every { selectedPatternIds } returns MutableStateFlow(nameRules.map { it.id }.toSet() - "2")
            every { inlineCreateState } returns MutableStateFlow(InlineCreateState())
        }
        draw(name, size) { RenameVideosScreen(viewModel, {}) }
    }

    @Test
    fun renameStartOnAPhone() = renaming("rename_start", phone, RenameVideosUiState.Idle)

    @Test
    fun renameLookingOnAPhone() = renaming("rename_looking", phone, RenameVideosUiState.Scanning(128))

    @Test
    fun renameNothingFoundOnAPhone() = renaming("rename_none", phone, RenameVideosUiState.ReadyList())

    @Test
    fun renameNamesOnAPhone() = renaming("rename_names", phone, RenameVideosUiState.ReadyList(), names)

    @Test
    fun renameNamesOnATablet() = renaming("rename_names", tablet, RenameVideosUiState.ReadyList("1"), names)

    @Test
    fun renameHardNamesOnAPhone() = renaming("rename_hard", phone, RenameVideosUiState.ReadyList(), hardNames)

    private val renamed = listOf(
        RenameResult("1", "One.Movie.2021.1080p.mkv", "One Movie (2021).mkv", RenameStatus.Success),
        RenameResult("2", "Two.Movie.2022.720p.mkv", "Two Movie (2022).mkv", RenameStatus.Success)
    )

    @Test
    fun renameRunningOnAPhone() = renaming("rename_running", phone, RenameVideosUiState.Processing(12, 40, renamed), names)

    @Test
    fun renameDoneOnAPhone() = renaming("rename_done", phone, RenameVideosUiState.Results(RenameBatchResult(renamed, 2, 0, 0, 0)))

    @Test
    fun renameDoneOnATablet() = renaming(
        "rename_done", tablet,
        RenameVideosUiState.Results(
            RenameBatchResult(renamed + RenameResult("3", "Six.Movie.2026.mkv", "Six Movie (2026).mkv", RenameStatus.Failed("The storage refused")), 2, 1, 0, 0)
        )
    )

    private val nameEditing = mockk<RenameVideosViewModel>(relaxed = true) {
        every { inlineCreateState } returns MutableStateFlow(InlineCreateState())
        every { selectedPatternIds } returns MutableStateFlow(nameRules.map { it.id }.toSet())
    }

    /** What stands in the dialog and the sheets, without the page behind them. */
    @Test
    fun renameSheetsOnAPhone() = draw("rename_sheets", phone) {
        Surface {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                NameFields(names[0], false, {}, {}) { StepsPart(names[0], nameRules, nameRules.map { it.id }.toSet()) }
                RuleForm(nameEditing) {}
                RulesPart(nameEditing, nameRules)
            }
        }
    }

    // ---------------------------------------------------------------- Settings and its pages

    private val newVersion = UpdateState.Available(
        99, "0.1.0", listOf("Two designs to choose from", "Progress has its own look in both"), "https://example.com/app.apk", "0", 48_000_000L
    )

    private fun settings(update: UpdateState = UpdateState.Idle, color: Int? = null, look: AppLook = AppLook.CLASSIC) = mockk<SettingsViewModel>(relaxed = true) {
        every { state } returns MutableStateFlow(SettingsState(currentVersion = "0.0.18", color = color, look = look))
        every { updateState } returns MutableStateFlow(update)
        every { isIgnoringBatteryOptimizations } returns MutableStateFlow(false)
        every { validationResult } returns MutableStateFlow(null)
    }

    @Test
    fun settingsOnAPhone() = draw("settings", phone) { SettingsScreen(settings(look = LocalAppLook.current), SettingsLinks()) {} }

    @Test
    fun settingsOnATablet() = draw("settings", tablet) { SettingsScreen(settings(look = LocalAppLook.current), SettingsLinks()) {} }

    @Test
    fun developerCards() = draw("developer", phone) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { DeveloperCards() }
        }
    }

    // ---------------------------------------------------------------- Colours

    private val blue = AppColor.BLUE.seed

    @Test
    fun blueHome() {
        val viewModel = library()
        draw("home_blue", phone, blue) { LibraryScreen(viewModel, {}, { _, _ -> }, {}, {}, {}, {}, {}) }
    }

    @Test
    fun blueHomeOnATablet() {
        val viewModel = library()
        draw("home_blue", tablet, blue) { LibraryScreenTablet(viewModel, {}, { _, _ -> }, {}, {}, {}, {}, {}) }
    }

    @Test
    fun blueSplit() = splitScreen("split_blue", phone, split, blue)

    @Test
    fun blueSplitOnATablet() = splitScreen("split_blue", tablet, split, blue)

    @Test
    fun blueProgress() = progress("progress_blue", phone, splitting, blue)

    @Test
    fun blueProgressOnATablet() = progress("progress_blue", tablet, splitting, blue)

    @Test
    fun blueSettings() = draw("settings_blue", phone, blue) { SettingsScreen(settings(color = blue, look = LocalAppLook.current), SettingsLinks()) {} }

    @Test
    fun blueSettingsOnATablet() = draw("settings_blue", tablet, blue) { SettingsScreen(settings(color = blue, look = LocalAppLook.current), SettingsLinks()) {} }

    // Hard to get right: a bright yellow, and the red of an error. The list has a failed job in it.
    @Test
    fun brightYellow() {
        val viewModel = library()
        draw("jobs_yellow", phone, 0xFFFFE600.toInt()) { JobsScreen(viewModel, isTablet = false, {}, {}, {}, {}) }
    }

    @Test
    fun redLikeAnError() {
        val viewModel = library()
        draw("jobs_red", phone, 0xFFD01010.toInt()) { JobsScreen(viewModel, isTablet = false, {}, {}, {}, {}) }
    }

    @Test
    fun mixingAColour() {
        composeTestRule.setContent {
            VideoSplitterTheme(darkTheme = false, color = blue) { SettingsScreen(settings(color = blue), SettingsLinks()) {} }
        }
        composeTestRule.onNodeWithContentDescription("Mix your own colour").performScrollTo().performClick()
        saveDialog("mix_phone_classic_light")
    }

    @Test
    fun askForAStar() {
        var look by mutableStateOf(AppLook.CLASSIC)
        var isDark by mutableStateOf(false)
        composeTestRule.setContent {
            VideoSplitterTheme(darkTheme = isDark, look = look) { StarDialog {} }
        }
        for (nextLook in AppLook.entries) for (dark in listOf(false, true)) {
            look = nextLook
            isDark = dark
            saveDialog("star_phone_${nextLook.name.lowercase()}_${if (dark) "dark" else "light"}")
        }
    }

    private fun saveDialog(name: String) {
        composeTestRule.waitForIdle()
        val picture = composeTestRule.onNode(isDialog()).captureToImage().asAndroidBitmap()
        File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "screenshots/look_$name.png")
            .apply { parentFile?.mkdirs() }.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    // ---------------------------------------------------------------- Tour

    private fun tour(size: Size, page: Int) = draw("tour_${page + 1}", size, before = {
        repeat(page) { composeTestRule.onNodeWithText("Next").performClick() }
    }) { Surface { TourScreen(StoredSettings(look = LocalAppLook.current), {}, {}, {}, {}) } }

    @Test
    fun tourWhatItDoes() = tour(phone, 0)

    @Test
    fun tourHowJobsRun() = tour(phone, 1)

    @Test
    fun tourHowItLooks() = tour(phone, 2)

    @Test
    fun tourOnATablet() = tour(tablet, 2)

    // ---------------------------------------------------------------- Updates

    @Test
    fun updateReadyOnAPhone() = draw("update", phone) { UpdatesScreen(settings(newVersion)) {} }

    @Test
    fun updateLoadingOnAPhone() = draw("update_loading", phone) { UpdatesScreen(settings(UpdateState.Downloading(0.42f))) {} }

    @Test
    fun updateReadyOnATablet() = draw("update", tablet) { UpdatesScreen(settings(newVersion)) {} }

    private val sampleName = "www.example.site - Sample Film (2025) 1080p.mkv"

    private fun cleanup() = mockk<CleanupPatternsViewModel>(relaxed = true) {
        val ownRule = CleanupPatternEntity(
            id = "own", label = "Team name", regex = "\\bsample team\\b", replacement = "",
            enabled = true, isBuiltIn = false, orderIndex = 99, createdAt = 0L
        )
        every { state } returns MutableStateFlow(
            CleanupState(DEFAULT_CLEANUP_PATTERNS + ownRule, sampleName, cleanName(sampleName))
        )
    }

    private fun cleanName(name: String) =
        nameSteps(name, DEFAULT_CLEANUP_PATTERNS).last().name

    @Test
    fun cleanupRulesOnAPhone() = draw("rules", phone) { CleanupPatternsScreen(cleanup()) {} }

    @Test
    fun cleanupRulesOnATablet() = draw("rules", tablet) { CleanupPatternsScreen(cleanup()) {} }

    @Test
    fun cleanupTestOnAPhone() = draw("rules_test", phone) {
        Surface {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                TestPart(cleanup(), cleanup().state.value)
            }
        }
    }

    private fun logs(isLong: Boolean, isEmpty: Boolean = false): LogViewerViewModel {
        val files = listOf(
            LogFile("today.txt", if (isLong) 2_200_000 else 527, System.currentTimeMillis()),
            LogFile("yesterday.txt", 341, System.currentTimeMillis() - 24 * 3_600_000L)
        )
        val lines = listOf("App started", "Cache cleared, 2 files", "Split started, 3 parts", "Split done").mapIndexed { index, text ->
            LogLine(index + 1, "2026-01-05T20:14:0$index.120+01:00  I/Jobs: $text")
        }
        return mockk(relaxed = true) {
            every { state } returns MutableStateFlow(
                if (isEmpty) LogViewerState() else LogViewerState(files, files[0], lines, truncated = isLong)
            )
            every { shareEvents } returns MutableSharedFlow()
        }
    }

    @Test
    fun logsOnAPhone() = draw("logs", phone) { LogViewerScreen(logs(isLong = false)) {} }

    @Test
    fun longLogOnAPhone() = draw("logs_long", phone) { LogViewerScreen(logs(isLong = true)) {} }

    @Test
    fun noLogsOnAPhone() = draw("logs_none", phone) { LogViewerScreen(logs(isLong = false, isEmpty = true)) {} }

    @Test
    fun logsOnATablet() = draw("logs", tablet) { LogViewerScreen(logs(isLong = false)) {} }

    private val notices = listOf(
        LicenseNotice("Jetpack Compose", "Google", "Apache-2.0", "https://example.com"),
        LicenseNotice("FFmpegKit", "ARTHENICA", "LGPL-3.0-or-later", "https://example.com"),
        LicenseNotice("Timber", "Jake Wharton", "Apache-2.0", "https://example.com")
    )

    @Test
    fun licencesOnAPhone() = draw("licences", phone) { OssNoticesPage(OssNoticesUiState(false, notices), {}, {}, {}) }

    @Test
    fun licencesFailedOnAPhone() =
        draw("licences_failed", phone) { OssNoticesPage(OssNoticesUiState(false, error = "The file is missing"), {}, {}, {}) }

    @Test
    fun licencesOnATablet() = draw("licences", tablet) { OssNoticesPage(OssNoticesUiState(false, notices), {}, {}, {}) }

    @Test
    fun helpOnAPhone() = draw("help", phone) { HelpScreen {} }

    @Test
    fun helpOnATablet() = draw("help", tablet) { HelpScreen {} }
}
