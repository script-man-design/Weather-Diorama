package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.ui.components.OfflineAccessCodeDialog
import com.example.ui.components.OfflineModeHeaderChip
import com.example.ui.components.OfflineModeStatusBanner
import com.example.ui.viewmodel.WeatherVisualizerViewModel
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OfflineModeUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun offlineAccessCodeDialog_gatesOfflineModeUntilAdminbroEntered() {
        var isUnlocked by mutableStateOf(false)
        var isOfflineEnabled by mutableStateOf(false)
        var isDialogOpen by mutableStateOf(false)
        var errorMsg by mutableStateOf<String?>(null)

        composeRule.setContent {
            OfflineModeHeaderChip(
                isOfflineEnabled = isOfflineEnabled,
                isUnlocked = isUnlocked,
                onClick = {
                    if (!isUnlocked) {
                        isDialogOpen = true
                    } else {
                        isOfflineEnabled = !isOfflineEnabled
                    }
                }
            )
            OfflineModeStatusBanner(
                visible = isOfflineEnabled,
                onGoOnline = { isOfflineEnabled = false },
                onLockAccess = {
                    isOfflineEnabled = false
                    isUnlocked = false
                }
            )
            OfflineAccessCodeDialog(
                isOpen = isDialogOpen,
                errorMessage = errorMsg,
                onDismiss = {
                    isDialogOpen = false
                    errorMsg = null
                },
                onSubmitCode = { code ->
                    if (code.trim() == WeatherVisualizerViewModel.OFFLINE_ACCESS_CODE) {
                        isUnlocked = true
                        isOfflineEnabled = true
                        isDialogOpen = false
                        errorMsg = null
                    } else {
                        errorMsg = "Invalid access code."
                    }
                }
            )
        }

        // Tap locked header chip -> opens access code dialog
        composeRule.onNodeWithTag("offline_mode_button").performClick()
        composeRule.onNodeWithTag("offline_access_dialog").assertIsDisplayed()

        // Enter incorrect code -> shows error
        composeRule.onNodeWithTag("offline_access_code_input").performTextInput("badpass")
        composeRule.onNodeWithTag("offline_access_submit_button").performClick()
        composeRule.onNodeWithTag("offline_access_error").assertIsDisplayed()
            .assertTextContains("Invalid access code.")
        assertFalse(isOfflineEnabled)

        // Cancel & reopen to clear input, then enter "adminbro"
        composeRule.onNodeWithTag("offline_access_cancel_button").performClick()
        composeRule.onNodeWithTag("offline_mode_button").performClick()
        composeRule.onNodeWithTag("offline_access_code_input").performTextInput("adminbro")
        composeRule.onNodeWithTag("offline_access_submit_button").performClick()
        composeRule.waitForIdle()

        assertTrue(isUnlocked)
        assertTrue(isOfflineEnabled)
        composeRule.onNodeWithTag("offline_access_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("offline_mode_banner").assertIsDisplayed()

        // Go online -> banner hides
        composeRule.onNodeWithTag("offline_mode_disable_button").performClick()
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()
        assertFalse(isOfflineEnabled)
    }
}
