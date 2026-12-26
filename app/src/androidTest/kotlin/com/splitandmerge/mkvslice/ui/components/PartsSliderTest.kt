package com.splitandmerge.mkvslice.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PartsSliderTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun everyNumberOfPartsCanBePicked() {
        var parts by mutableIntStateOf(3)
        composeTestRule.setContent { PartsSlider(parts, onPartsChange = { parts = it }) }
        val slider = composeTestRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))

        val picked = (2..50).map { wanted ->
            slider.performSemanticsAction(SemanticsActions.SetProgress) { it(wanted.toFloat()) }
            composeTestRule.waitForIdle()
            parts
        }

        assertEquals((2..50).toList(), picked)
        composeTestRule.onNodeWithText("Number of Parts: 50").assertIsDisplayed()
    }
}
