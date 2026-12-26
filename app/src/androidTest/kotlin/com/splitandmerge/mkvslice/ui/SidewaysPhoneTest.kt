package com.splitandmerge.mkvslice.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.domain.model.JobStatus
import com.splitandmerge.mkvslice.ui.progress.JobProgressScreen
import com.splitandmerge.mkvslice.ui.progress.JobProgressViewModel
import com.splitandmerge.mkvslice.ui.progress.ProgressState
import com.splitandmerge.mkvslice.ui.result.MergeResultScreen
import com.splitandmerge.mkvslice.ui.result.MergeResultUiState
import com.splitandmerge.mkvslice.ui.result.MergeResultViewModel
import com.splitandmerge.mkvslice.ui.result.OutputFile
import com.splitandmerge.mkvslice.ui.result.SplitResultScreen
import com.splitandmerge.mkvslice.ui.result.SplitResultUiState
import com.splitandmerge.mkvslice.ui.result.SplitResultViewModel
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test

/** A phone held sideways has about 340 dp of height. Everything must still be within reach. */
class SidewaysPhoneTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun show(screen: @Composable () -> Unit) = composeTestRule.setContent {
        Box(Modifier.fillMaxWidth().height(340.dp)) { screen() }
    }

    @Test
    fun aMergeResultShowsItsDetailsAndButtons() {
        val viewModel = mockk<MergeResultViewModel>(relaxed = true)
        every { viewModel.uiState } returns
            MutableStateFlow(MergeResultUiState(isLoading = false, outputFilename = "Film.mkv", timeTakenMs = 61_000L))
        show { MergeResultScreen(viewModel = viewModel, onNavigateHome = {}) }

        composeTestRule.onNodeWithText("Film.mkv").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("1m 1s").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Back to Library").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aSplitResultShowsItsPartsAndButtons() {
        val viewModel = mockk<SplitResultViewModel>(relaxed = true)
        val parts = (1..6).map { OutputFile("Film.part00$it.mkv", 1_000_000L, "content://part/$it") }
        every { viewModel.uiState } returns
            MutableStateFlow(SplitResultUiState(isLoading = false, partCount = parts.size, outputs = parts))
        show {
            SplitResultScreen(jobId = "job", onMergePartsShortcut = {}, onNavigateHome = {}, viewModel = viewModel)
        }

        for (text in listOf("Film.part001.mkv", "Film.part006.mkv", "Merge these parts back", "Back to Library")) {
            composeTestRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))
            composeTestRule.onNodeWithText(text).performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun aRunningJobCanBeCancelled() {
        val viewModel = mockk<JobProgressViewModel>(relaxed = true)
        every { viewModel.state } returns
            MutableStateFlow(ProgressState(jobId = "job", fileName = "Film.mkv", status = JobStatus.RUNNING, pct = 40))
        show {
            JobProgressScreen(viewModel = viewModel, jobId = "job", onNavigateToResult = {}, onCancelOrBack = {})
        }

        composeTestRule.onNodeWithText("Cancel Job").performScrollTo().assertIsDisplayed()
    }
}
