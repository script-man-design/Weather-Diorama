package com.example

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.FilterDrama
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.example.ui.components.DioramaShimmerOverlay
import com.example.ui.components.WeatherConditionBadge
import com.example.ui.components.WeatherConditionIcon
import com.example.ui.components.WeatherSectionShimmerSkeleton
import com.example.ui.components.resolveWeatherIconSpec
import com.example.ui.theme.MistTeal
import com.example.ui.theme.RainBlue
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SnowWhite
import com.example.ui.theme.StormPurple
import com.example.ui.theme.SunAmber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WeatherIconAndShimmerTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun resolveWeatherIconSpec_mapsAllConditionsToMaterial3IconsAndColors() {
        val sunny = resolveWeatherIconSpec(weatherCode = 0, isDay = true, conditionDescription = "Sunny & Clear")
        assertEquals(Icons.Rounded.WbSunny, sunny.icon)
        assertEquals(SunAmber, sunny.tint)
        assertEquals("Sunny & Clear", sunny.contentDescription)

        val clearNight = resolveWeatherIconSpec(weatherCode = 0, isDay = false, conditionDescription = "Clear Night")
        assertEquals(Icons.Rounded.NightsStay, clearNight.icon)
        assertEquals(SkyCyan, clearNight.tint)

        val partlyCloudy = resolveWeatherIconSpec(weatherCode = 2, isDay = true, conditionDescription = "Partly Cloudy")
        assertEquals(Icons.Rounded.WbCloudy, partlyCloudy.icon)

        val overcast = resolveWeatherIconSpec(weatherCode = 3, isDay = true, conditionDescription = "Overcast")
        assertEquals(Icons.Rounded.Cloud, overcast.icon)

        val foggy = resolveWeatherIconSpec(weatherCode = 45, isDay = true, conditionDescription = "Dense Fog")
        assertEquals(Icons.Rounded.FilterDrama, foggy.icon)
        assertEquals(MistTeal, foggy.tint)

        val drizzle = resolveWeatherIconSpec(weatherCode = 53, isDay = true, conditionDescription = "Light Drizzle")
        assertEquals(Icons.Rounded.Grain, drizzle.icon)
        assertEquals(SkyCyan, drizzle.tint)

        val rainy = resolveWeatherIconSpec(weatherCode = 63, isDay = true, conditionDescription = "Moderate Rain")
        assertEquals(Icons.Rounded.WaterDrop, rainy.icon)
        assertEquals(RainBlue, rainy.tint)

        val snowy = resolveWeatherIconSpec(weatherCode = 73, isDay = true, conditionDescription = "Moderate Snow")
        assertEquals(Icons.Rounded.AcUnit, snowy.icon)
        assertEquals(SnowWhite, snowy.tint)

        val storm = resolveWeatherIconSpec(weatherCode = 95, isDay = true, conditionDescription = "Thunderstorm")
        assertEquals(Icons.Rounded.Thunderstorm, storm.icon)
        assertEquals(StormPurple, storm.tint)

        // Unknown code falls back to textual description hints
        val textRainFallback = resolveWeatherIconSpec(weatherCode = 999, isDay = true, conditionDescription = "Light Rain")
        assertEquals(Icons.Rounded.WaterDrop, textRainFallback.icon)
        assertTrue(textRainFallback.contentDescription.isNotBlank())
    }

    @Test
    fun weatherConditionIconAndBadge_renderAndUpdateWithCondition() {
        var weatherCode by mutableStateOf(0)
        var isDay by mutableStateOf(true)
        var description by mutableStateOf("Sunny & Clear")

        composeRule.setContent {
            WeatherConditionIcon(
                weatherCode = weatherCode,
                isDay = isDay,
                conditionDescription = description,
                animatePulse = false
            )
            WeatherConditionBadge(
                weatherCode = weatherCode,
                isDay = isDay,
                conditionDescription = description
            )
        }

        composeRule.onNodeWithTag("weather_condition_badge").assertIsDisplayed()
        composeRule.onNodeWithText("Sunny & Clear", useUnmergedTree = true).assertIsDisplayed()

        // Switch to Rainy weather
        weatherCode = 63
        isDay = false
        description = "Moderate Rain"
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Moderate Rain", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun dioramaShimmerOverlay_displaysGpsAndWeatherStatusAndHidesWhenDone() {
        var isLocating by mutableStateOf(true)
        var isFetchingWeather by mutableStateOf(false)
        var isSearching by mutableStateOf(false)

        composeRule.setContent {
            DioramaShimmerOverlay(
                isLocating = isLocating,
                isFetchingWeather = isFetchingWeather,
                isSearching = isSearching
            )
            WeatherSectionShimmerSkeleton(
                visible = isLocating || isFetchingWeather || isSearching,
                isLocating = isLocating
            )
        }

        // Phase 1: GPS coordinates fetch
        composeRule.onNodeWithTag("weather_loading_shimmer_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("weather_shimmer_status_text", useUnmergedTree = true)
            .assertTextContains("Acquiring GPS location...")
        composeRule.onNodeWithTag("weather_section_shimmer_skeleton").assertIsDisplayed()
        composeRule.onNodeWithText("LOCATING...", useUnmergedTree = true).assertIsDisplayed()

        // Phase 2: Weather API fetch after GPS coordinates resolve
        isLocating = false
        isFetchingWeather = true
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("weather_shimmer_status_text", useUnmergedTree = true)
            .assertTextContains("Fetching live weather data...")
        composeRule.onNodeWithText("SYNCING...", useUnmergedTree = true).assertIsDisplayed()

        // Phase 3: Search location lookup
        isFetchingWeather = false
        isSearching = true
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("weather_shimmer_status_text", useUnmergedTree = true)
            .assertTextContains("Searching location...")

        // Phase 4: Completed -> shimmer overlays fade out and unmount
        isSearching = false
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("weather_loading_shimmer_overlay").assertDoesNotExist()
        composeRule.onNodeWithTag("weather_section_shimmer_skeleton").assertDoesNotExist()
    }
}
