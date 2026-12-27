package com.splitandmerge.mkvslice.ui

import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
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
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.splitandmerge.mkvslice.data.settings.AppLook
import com.splitandmerge.mkvslice.domain.model.Job
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.domain.model.JobType
import com.splitandmerge.mkvslice.theme.VideoSplitterTheme
import com.splitandmerge.mkvslice.ui.library.JobActions
import com.splitandmerge.mkvslice.ui.library.JobDetails
import com.splitandmerge.mkvslice.ui.library.JobsScreen
import com.splitandmerge.mkvslice.ui.library.LibraryScreen
import com.splitandmerge.mkvslice.ui.library.LibraryScreenTablet
import com.splitandmerge.mkvslice.ui.library.LibraryState
import com.splitandmerge.mkvslice.ui.library.LibraryViewModel
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Rule
import org.junit.Test
import java.io.File

/** Draws screens in both looks, light and dark, at the size of a phone and of a tablet. */
class LooksScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private class Size(val name: String, val width: Int, val height: Int) {
        val isTablet get() = width >= 600
    }

    private val phone = Size("phone", 392, 850)
    private val tablet = Size("tablet", 1280, 800)

    /** Pictures of [screen], one for each look, light and dark. */
    private fun draw(name: String, size: Size, before: () -> Unit = {}, screen: @Composable () -> Unit) {
        var look by mutableStateOf(AppLook.TEAL)
        var isDark by mutableStateOf(false)
        composeTestRule.setContent {
            val pixels = LocalConfiguration.current.screenWidthDp * LocalDensity.current.density
            val config = Configuration(LocalConfiguration.current).apply {
                screenWidthDp = size.width
                screenHeightDp = size.height
            }
            CompositionLocalProvider(
                LocalConfiguration provides config,
                LocalDensity provides Density(pixels / size.width, 1f)
            ) {
                VideoSplitterTheme(darkTheme = isDark, look = look) {
                    Box(Modifier.requiredSize(size.width.dp, size.height.dp).testTag("page"), contentAlignment = Alignment.TopStart) {
                        key(look, isDark) { screen() }
                    }
                }
            }
        }
        val folder = InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir("screenshots")!!
        folder.mkdirs()
        for (nextLook in AppLook.entries) for (dark in listOf(false, true)) {
            look = nextLook
            isDark = dark
            composeTestRule.waitForIdle()
            before()
            composeTestRule.waitForIdle()
            val picture = composeTestRule.onNodeWithTag("page").captureToImage().asAndroidBitmap()
            File(folder, "look_${name}_${size.name}_${nextLook.name.lowercase()}_${if (dark) "dark" else "light"}.png")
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
}
