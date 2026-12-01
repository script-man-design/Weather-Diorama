package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.model.AlertSeverity
import com.example.data.model.OwmMainMetrics
import com.example.data.model.OwmWeatherAlert
import com.example.data.model.OwmWeatherDescription
import com.example.data.model.OwmWeatherResponse
import com.example.data.model.OwmWindMetrics
import com.example.data.model.SevereWeatherAlert
import com.example.data.repository.WeatherRepository
import com.example.ui.components.SevereWeatherAlertBanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SevereWeatherAlertBannerTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun mapOwmAlertToDomain_classifiesSeverityAndFormatsWindow() {
        val rawAlert = OwmWeatherAlert(
            senderName = "National Weather Service",
            event = "Tornado Warning",
            start = 1715000000L,
            end = 1715014400L,
            description = "Take cover immediately in an interior room.",
            tags = listOf("Tornado", "Severe")
        )

        val domain = WeatherRepository.mapOwmAlertToDomain(rawAlert, timezoneOffsetSeconds = -18000)
        assertEquals("Tornado Warning", domain.event)
        assertEquals("National Weather Service", domain.senderName)
        assertEquals(AlertSeverity.EXTREME, domain.severity)
        assertTrue(domain.isFromOneCallApi)
        assertTrue(domain.timeWindowDisplay.contains("–"))
        assertEquals(listOf("Tornado", "Severe"), domain.tags)
    }

    @Test
    fun evaluateLiveOwmSevereConditions_onlyEmitsForGenuineSevereConditions() {
        val calmWeather = OwmWeatherResponse(
            weather = listOf(OwmWeatherDescription(id = 800, main = "Clear", description = "clear sky")),
            main = OwmMainMetrics(temp = 22.0),
            wind = OwmWindMetrics(speed = 3.0),
            visibility = 10_000,
            dt = 1715000000L
        )
        assertTrue(
            "Calm weather must not generate synthetic alerts",
            WeatherRepository.evaluateLiveOwmSevereConditions(calmWeather, "Tokyo").isEmpty()
        )

        val severeStorm = OwmWeatherResponse(
            weather = listOf(OwmWeatherDescription(id = 212, main = "Thunderstorm", description = "heavy thunderstorm")),
            main = OwmMainMetrics(temp = 26.0),
            wind = OwmWindMetrics(speed = 25.0), // 90 km/h
            visibility = 4000,
            dt = 1715000000L
        )
        val stormAlerts = WeatherRepository.evaluateLiveOwmSevereConditions(severeStorm, "Miami")
        assertTrue(stormAlerts.any { it.event.contains("Thunderstorm") })
        assertTrue(stormAlerts.any { it.event.contains("Wind") && it.severity == AlertSeverity.EXTREME })
    }

    @Test
    fun severeWeatherAlertBanner_displaysCyclesExpandsAndDismissesAlerts() {
        val alert1 = SevereWeatherAlert(
            id = "alert_1",
            event = "Severe Thunderstorm Warning",
            senderName = "NWS / OpenWeatherMap",
            description = "Damaging winds up to 70 mph and quarter-size hail expected.",
            startEpochSec = 1715000000L,
            endEpochSec = 1715014400L,
            timeWindowDisplay = "May 6, 2:00 PM – 6:00 PM",
            tags = listOf("Thunderstorm", "Hail"),
            severity = AlertSeverity.WARNING
        )
        val alert2 = SevereWeatherAlert(
            id = "alert_2",
            event = "Flash Flood Watch",
            senderName = "NWS / OpenWeatherMap",
            description = "Rapid runoff may flood low-lying roadways.",
            startEpochSec = 1715000000L,
            endEpochSec = 1715020000L,
            timeWindowDisplay = "May 6, 2:00 PM – 8:00 PM",
            tags = listOf("Flood"),
            severity = AlertSeverity.WATCH
        )

        var alerts by mutableStateOf(listOf(alert1, alert2))
        var refreshCount = 0

        composeRule.setContent {
            SevereWeatherAlertBanner(
                alerts = alerts,
                isRefreshing = false,
                onRefreshAlerts = { refreshCount++ },
                onDismissAlert = { dismissedId ->
                    alerts = alerts.filterNot { it.id == dismissedId }
                }
            )
        }

        // Verify first alert displays
        composeRule.onNodeWithTag("severe_weather_alert_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("alert_banner_title", useUnmergedTree = true)
            .assertTextContains("Severe Thunderstorm Warning")
        composeRule.onNodeWithText("1/2 Active", useUnmergedTree = true).assertIsDisplayed()

        // Cycle to second alert
        composeRule.onNodeWithTag("alert_banner_next_button", useUnmergedTree = true).performClick()
        composeRule.onNodeWithTag("alert_banner_title", useUnmergedTree = true)
            .assertTextContains("Flash Flood Watch")

        // Trigger refresh button
        composeRule.onNodeWithTag("alert_banner_refresh_button", useUnmergedTree = true).performClick()
        assertEquals(1, refreshCount)

        // Dismiss second alert, leaving alert 1
        composeRule.onNodeWithTag("alert_banner_dismiss_button", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("alert_banner_title", useUnmergedTree = true)
            .assertTextContains("Severe Thunderstorm Warning")

        // Dismiss remaining alert -> banner hides completely
        composeRule.onNodeWithTag("alert_banner_dismiss_button", useUnmergedTree = true).performClick()
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("severe_weather_alert_banner").assertDoesNotExist()
    }
}
