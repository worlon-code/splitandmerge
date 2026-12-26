package com.splitandmerge.mkvslice.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.splitandmerge.mkvslice.domain.smooth.SmoothSize
import com.splitandmerge.mkvslice.ui.smooth.SmoothNeed
import com.splitandmerge.mkvslice.ui.smooth.SmoothScreen
import com.splitandmerge.mkvslice.ui.smooth.SmoothState
import com.splitandmerge.mkvslice.ui.smooth.SmoothViewModel
import com.splitandmerge.mkvslice.ui.smooth.VideoToSmooth
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SmoothScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val state = MutableStateFlow(
        SmoothState(
            videos = listOf(
                VideoToSmooth("1", "Slow.mkv", SmoothNeed.NEEDED, isChosen = true, gapSeconds = 20.0, sizeBytes = 1_000_000, workSeconds = 300),
                VideoToSmooth("2", "Quick.mp4", SmoothNeed.SMOOTH, gapSeconds = 1.0, sizeBytes = 1_000_000),
                VideoToSmooth("3", "Hdr.mkv", SmoothNeed.IMPOSSIBLE, problem = "It is in HDR, and its colours would be lost.")
            ),
            outputFolder = "content://out"
        )
    )
    private val viewModel = mockk<SmoothViewModel>(relaxed = true) { every { state } returns this@SmoothScreenTest.state }
    private var isStarted = false

    /** Also on a phone held sideways, which has about 340 dp of height. */
    private fun show(height: Int = 340) = composeTestRule.setContent {
        Box(Modifier.fillMaxWidth().height(height.dp)) { SmoothScreen(viewModel, onBack = {}, onStarted = { isStarted = true }) }
    }

    private fun scrollTo(text: String) {
        composeTestRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text, substring = true))
        composeTestRule.onNodeWithText(text, substring = true).assertIsDisplayed()
    }

    @Test
    fun everythingIsWithinReachOnAPhoneHeldSideways() {
        show()
        for (text in listOf("Pick videos", "Slow.mkv", "Already smooth", "It is in HDR", "Same size")) scrollTo(text)
        composeTestRule.onNodeWithText("Start 1 video").assertIsDisplayed().assertIsEnabled().performClick()
        verify(exactly = 1) { viewModel.start(false) }
    }

    @Test
    fun videosAndTheSizeAreChosenWithATap() {
        show()
        scrollTo("Quick.mp4")
        composeTestRule.onNodeWithText("Quick.mp4").performClick()
        verify { viewModel.choose("2", true) }
        scrollTo("Hdr.mkv")
        composeTestRule.onNodeWithContentDescription("Remove Hdr.mkv").performClick()
        verify { viewModel.remove("3") }
        scrollTo("Smaller")
        composeTestRule.onNodeWithText("Smaller").performClick()
        verify { viewModel.updateSize(SmoothSize.SMALLER) }
    }

    @Test
    fun aWarningCanBeOverruledAndTheScreenClosesAfterTheStart() {
        state.value = state.value.copy(warnings = listOf("The battery is at 9 % and the phone isn't charging."))
        show()
        composeTestRule.onNodeWithText("Start anyway").performClick()
        verify { viewModel.start(true) }
        state.value = state.value.copy(warnings = emptyList(), isStarted = true)
        composeTestRule.waitUntil(5_000) { isStarted }
        assertTrue(isStarted)
    }
}
