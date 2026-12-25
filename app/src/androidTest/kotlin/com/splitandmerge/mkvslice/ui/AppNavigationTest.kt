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
import org.junit.Assert.assertTrue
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
    fun testOnboardingToLibraryMergeAndSettings() {
        var onboardingFinished = false
        composeTestRule.setContent {
            AppNav(onOnboardingFinished = { onboardingFinished = true })
        }

        // 1. The first screen leads to the library
        composeTestRule.onNodeWithText("Get Started").assertIsDisplayed()
        composeTestRule.onNodeWithText("Get Started").performClick()
        waitForText("Recent Jobs")
        assertTrue(onboardingFinished)

        // 2. Merge, and back to the library
        composeTestRule.onNodeWithText("Merge").performClick()
        waitForText("Merge Order")
        composeTestRule.onNodeWithText("Add Part").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Back").performClick()
        waitForText("Recent Jobs")

        // 3. Settings, with the parts of it that come from the view model
        composeTestRule.onNodeWithContentDescription("Settings").performClick()
        waitForText("Title Cleanup Patterns")
        composeTestRule.onNodeWithContentDescription("Back").performClick()
        waitForText("Recent Jobs")
    }

    private fun waitForText(text: String) {
        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
