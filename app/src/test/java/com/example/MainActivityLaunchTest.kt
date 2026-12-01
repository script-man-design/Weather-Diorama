package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainActivityLaunchTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun mainActivity_launchesAndRendersAllTabsWithoutCrash() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("weather_visualizer_root").assertIsDisplayed()
        composeRule.onNodeWithTag("diorama_search_bar_container").assertIsDisplayed()
        composeRule.onNodeWithTag("opengl_3d_stage_container").assertIsDisplayed()

        // Scroll through Overview cards
        composeRule.onNodeWithTag("ambient_soundscape_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("solar_countdown_clock").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("landmark_cluster_card").performScrollTo().assertIsDisplayed()

        // Switch through all tabs cleanly
        composeRule.onNodeWithTag("tab_button_1").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tab_button_2").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tab_button_3").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("landmark_cluster_card").performScrollTo().assertIsDisplayed()
    }
}
