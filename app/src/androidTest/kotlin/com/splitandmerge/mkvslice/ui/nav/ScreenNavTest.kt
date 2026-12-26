package com.splitandmerge.mkvslice.ui.nav

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Two quick presses, the second one while the screen is still closing. */
class ScreenNavTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var controller: NavHostController

    private fun shown(): List<String?> = composeTestRule.runOnIdle {
        listOf(controller.previousBackStackEntry, controller.currentBackStackEntry).map { it?.destination?.route }
    }

    private fun entry(): NavBackStackEntry = composeTestRule.runOnIdle { controller.currentBackStackEntry!! }

    private fun open() = composeTestRule.setContent {
        controller = rememberNavController()
        NavHost(controller, startDestination = "library") {
            composable("library") { Text("library") }
            composable("settings") { Text("settings") }
        }
    }

    @Test
    fun aSecondPressOnBack_leavesTheScreenBehindIt() {
        open()
        val library = ScreenNav(controller, entry())
        composeTestRule.runOnUiThread { library.navigate("settings") }
        val settings = ScreenNav(controller, entry())
        assertEquals(listOf("library", "settings"), shown())

        composeTestRule.runOnUiThread {
            settings.popBackStack()
            settings.popBackStack()
        }
        assertEquals(listOf(null, "library"), shown())
    }

    @Test
    fun aSecondPressOnAButton_opensTheScreenOnce() {
        open()
        val library = ScreenNav(controller, entry())
        composeTestRule.runOnUiThread {
            library.navigate("settings")
            library.navigate("settings")
        }
        assertEquals(listOf("library", "settings"), shown())
    }
}
