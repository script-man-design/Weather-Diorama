package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.example.ui.components.DioramaParticleKind
import com.example.ui.components.DioramaParticleOverlay
import com.example.ui.components.computeWindHorizontalBias
import com.example.ui.components.resolveParticleKind
import com.example.ui.components.smoothVerticalEdgeAlpha
import com.example.ui.components.wrapUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DioramaParticleOverlayTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun resolveParticleKind_mapsWeatherCodesCorrectly() {
        assertEquals(DioramaParticleKind.CLEAR_DAY, resolveParticleKind(0, isDay = true))
        assertEquals(DioramaParticleKind.CLEAR_NIGHT, resolveParticleKind(0, isDay = false))
        assertEquals(DioramaParticleKind.CLOUDY, resolveParticleKind(2, isDay = true))
        assertEquals(DioramaParticleKind.FOG, resolveParticleKind(45, isDay = true))
        assertEquals(DioramaParticleKind.RAIN, resolveParticleKind(61, isDay = true))
        assertEquals(DioramaParticleKind.SNOW, resolveParticleKind(73, isDay = false))
        assertEquals(DioramaParticleKind.THUNDERSTORM, resolveParticleKind(95, isDay = false))
    }

    @Test
    fun computeWindHorizontalBias_respectsMeteorologicalDirection() {
        // Wind FROM East (90 deg) blows toward West (negative X)
        val eastWind = computeWindHorizontalBias(windSpeedKmh = 24.0, windDirectionDeg = 90.0)
        assertTrue("Expected negative horizontal bias for East wind, got $eastWind", eastWind < -0.5f)

        // Wind FROM West (270 deg) blows toward East (positive X)
        val westWind = computeWindHorizontalBias(windSpeedKmh = 24.0, windDirectionDeg = 270.0)
        assertTrue("Expected positive horizontal bias for West wind, got $westWind", westWind > 0.5f)
    }

    @Test
    fun wrapUnit_and_edgeFade_stayWithinBounds() {
        assertEquals(0.25f, wrapUnit(1.25f), 0.001f)
        assertEquals(0.75f, wrapUnit(-0.25f), 0.001f)
        assertEquals(0f, smoothVerticalEdgeAlpha(0f), 0.001f)
        assertEquals(1f, smoothVerticalEdgeAlpha(0.5f), 0.001f)
        assertEquals(0f, smoothVerticalEdgeAlpha(1f), 0.001f)
    }

    @Test
    fun overlay_rendersWhenVisible_andHidesWhenToggledOff() {
        var showParticles by mutableStateOf(true)
        var weatherCode by mutableStateOf(73) // Snow

        composeRule.setContent {
            DioramaParticleOverlay(
                weatherCode = weatherCode,
                isDay = true,
                windSpeed = 14.0,
                windDirection = 220.0,
                visible = showParticles
            )
        }

        composeRule.onNodeWithTag("diorama_particle_overlay").assertIsDisplayed()

        // Switch to rain and verify overlay remains active
        weatherCode = 63
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("diorama_particle_overlay").assertIsDisplayed()

        // Toggle visibility off and verify AnimatedVisibility removes the overlay
        showParticles = false
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("diorama_particle_overlay").assertDoesNotExist()
    }
}
