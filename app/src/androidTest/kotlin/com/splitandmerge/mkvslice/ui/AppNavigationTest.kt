package com.splitandmerge.mkvslice.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.splitandmerge.mkvslice.HiltTestActivity
import com.splitandmerge.mkvslice.ui.nav.AppNav
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@HiltAndroidTest
class AppNavigationTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<HiltTestActivity>()

    @Before
    fun setUp() = hiltRule.inject()

    @Test
    fun fromHomeToMergeAndSettings() {
        // 1. Home comes first
        composeTestRule.setContent { AppNav() }
        waitForText("Recent")

        // 2. Merge, and back to the library
        composeTestRule.onNodeWithText("Merge").performClick()
        waitForText("Merge parts")
        composeTestRule.onNodeWithText("Add parts").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Back").performClick()
        waitForText("Recent")

        // 3. Settings, with the parts of it that come from the view model
        composeTestRule.onNodeWithText("Settings").performClick()
        waitForText("Cleanup rules")
        composeTestRule.onNodeWithText("Home").performClick()
        waitForText("Recent")
    }

    private fun waitForText(text: String) {
        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
