package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.example.data.model.HourlyItem
import com.example.ui.components.SolarCountdownClock
import com.example.ui.components.TemperatureTrendChart
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SolarAndChartUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun solarCountdownClock_displaysCoordinateCountdownAndLabels() {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.MAY, 6, 3, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }

        composeRule.setContent {
            SolarCountdownClock(
                latitude = 35.6762,
                longitude = 139.6503,
                timezoneOffsetSeconds = 32400,
                sunriseFallback = null,
                sunsetFallback = null,
                fixedNowMillis = cal.timeInMillis
            )
        }

        composeRule.onNodeWithTag("solar_countdown_clock").assertIsDisplayed()
        composeRule.onNodeWithTag("solar_countdown_digits").assertIsDisplayed()
        composeRule.onNodeWithText("SOLAR HORIZON CLOCK").assertIsDisplayed()
        composeRule.onNodeWithText("Next Sunset", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("35.68° N", substring = true).assertIsDisplayed()
    }

    @Test
    fun temperatureTrendChart_rendersVicoChartAndHighLowSummary() {
        val sampleHours = listOf(
            HourlyItem("2026-05-06T09:00", "Now", 18.0, 0, "Clear", 0),
            HourlyItem("2026-05-06T12:00", "12 PM", 22.0, 0, "Clear", 10),
            HourlyItem("2026-05-06T15:00", "3 PM", 25.0, 1, "Partly cloudy", 15),
            HourlyItem("2026-05-06T18:00", "6 PM", 21.0, 2, "Cloudy", 20),
            HourlyItem("2026-05-06T21:00", "9 PM", 17.0, 61, "Light rain", 60)
        )

        composeRule.setContent {
            TemperatureTrendChart(
                hourlyList = sampleHours,
                isCelsius = true
            )
        }

        composeRule.onNodeWithTag("temperature_trend_chart").assertIsDisplayed()
        composeRule.onNodeWithText("24-HOUR TEMPERATURE TREND").assertIsDisplayed()
        composeRule.onNodeWithText("L 17°").assertIsDisplayed()
        composeRule.onNodeWithText("H 25°").assertIsDisplayed()
    }

    @Test
    fun temperatureTrendChart_convertsToFahrenheitAndHandlesEmpty() {
        composeRule.setContent {
            TemperatureTrendChart(
                hourlyList = emptyList(),
                isCelsius = false
            )
        }

        composeRule.onNodeWithTag("temperature_trend_chart").assertIsDisplayed()
        composeRule.onNodeWithText("Live thermal curve (°F)").assertIsDisplayed()
        composeRule.onNodeWithText("Awaiting 24h temperature points...").assertIsDisplayed()
    }
}
