package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import android.location.Location
import android.location.LocationManager as AndroidPlatformLocationManager
import com.example.ui.components.AmbientSoundscapeCard
import com.example.util.AmbientSoundscapeEngine
import com.example.util.LocationHelper
import com.example.util.LocationManager
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SoundscapeAndLocationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun resolveSoundscapeProfile_adaptsToRealTimeWeatherConditions() {
        val clearDay = AmbientSoundscapeEngine.resolveSoundscapeProfile(
            weatherCode = 0,
            isDay = true,
            windSpeedKmh = 10.0,
            humidity = 45
        )
        assertTrue(clearDay.birdsLevel > 0.7f)
        assertEquals(0f, clearDay.rainLevel, 0.01f)
        assertTrue(clearDay.activeLayers.contains("Birds Chirping"))

        val clearNight = AmbientSoundscapeEngine.resolveSoundscapeProfile(
            weatherCode = 0,
            isDay = false,
            windSpeedKmh = 8.0,
            humidity = 55
        )
        assertEquals(0f, clearNight.birdsLevel, 0.01f)
        assertTrue(clearNight.cricketsLevel > 0.6f)
        assertTrue(clearNight.activeLayers.contains("Night Crickets"))

        val rainProfile = AmbientSoundscapeEngine.resolveSoundscapeProfile(
            weatherCode = 61,
            isDay = true,
            windSpeedKmh = 20.0,
            humidity = 88
        )
        assertTrue(rainProfile.rainLevel > 0.6f)
        assertTrue(rainProfile.windLevel > 0.2f)
        assertTrue(rainProfile.activeLayers.contains("Gentle Rain"))

        val stormProfile = AmbientSoundscapeEngine.resolveSoundscapeProfile(
            weatherCode = 95,
            isDay = false,
            windSpeedKmh = 42.0,
            humidity = 92
        )
        assertTrue(stormProfile.rainLevel > 0.7f)
        assertTrue(stormProfile.thunderLevel > 0.7f)
        assertTrue(stormProfile.windLevel > 0.7f)
        assertTrue(stormProfile.activeLayers.contains("Thunder Rumble"))

        val snowProfile = AmbientSoundscapeEngine.resolveSoundscapeProfile(
            weatherCode = 73,
            isDay = true,
            windSpeedKmh = 18.0,
            humidity = 78
        )
        assertTrue(snowProfile.snowLevel > 0.6f)
        assertTrue(snowProfile.activeLayers.contains("Snow Hush"))
    }

    @Test
    fun manifestDeclaresLocationPermissions_andLocationHelperDetectsGrantState() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        @Suppress("DEPRECATION")
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val requestedPermissions = pkgInfo.requestedPermissions?.toList().orEmpty()
        assertTrue(
            "ACCESS_COARSE_LOCATION must be declared in AndroidManifest",
            requestedPermissions.contains(Manifest.permission.ACCESS_COARSE_LOCATION)
        )
        assertTrue(
            "ACCESS_FINE_LOCATION must be declared in AndroidManifest",
            requestedPermissions.contains(Manifest.permission.ACCESS_FINE_LOCATION)
        )
        assertFalse(
            "ACCESS_BACKGROUND_LOCATION must not be declared unnecessarily",
            requestedPermissions.contains(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        )

        val app = context.applicationContext as android.app.Application
        val shadowApp = Shadows.shadowOf(app)
        shadowApp.denyPermissions(
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION
        )
        assertFalse(LocationHelper.hasLocationPermission(context))

        shadowApp.grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        assertTrue(LocationHelper.hasLocationPermission(context))
    }

    @Test
    fun ambientSoundscapeCard_displaysActiveLayersAndTogglesPlayback() {
        var isPlaying by mutableStateOf(false)
        var volume by mutableFloatStateOf(0.65f)
        val profile = AmbientSoundscapeEngine.resolveSoundscapeProfile(
            weatherCode = 61,
            isDay = true,
            windSpeedKmh = 16.0,
            humidity = 85
        )

        composeRule.setContent {
            AmbientSoundscapeCard(
                profile = profile,
                isPlaying = isPlaying,
                volume = volume,
                onTogglePlay = { isPlaying = !isPlaying },
                onVolumeChange = { volume = it }
            )
        }

        composeRule.onNodeWithTag("ambient_soundscape_card").assertIsDisplayed()
        composeRule.onNodeWithText("Gentle Rain Ambience").assertIsDisplayed()
        composeRule.onNodeWithText("MUTED").assertIsDisplayed()
        composeRule.onNodeWithText("Gentle Rain").assertIsDisplayed()

        composeRule.onNodeWithTag("soundscape_toggle_button").performClick()
        composeRule.waitForIdle()
        assertTrue(isPlaying)
        composeRule.onNodeWithText("LIVE MIX").assertIsDisplayed()
    }

    @Test
    fun locationManager_respectsPermissionsAndResolvesLastKnownCoordinates() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = context.applicationContext as android.app.Application
        val shadowApp = Shadows.shadowOf(app)

        // When permissions are denied, fetchCurrentCoordinates returns null
        shadowApp.denyPermissions(
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION
        )
        val manager = LocationManager(context)
        assertFalse(manager.hasLocationPermission())
        assertFalse(manager.hasFineLocationPermission())
        assertNull(manager.fetchCurrentCoordinates(timeoutMs = 500L))

        // Grant fine location and stub a recent platform GPS location for fallback resolution
        shadowApp.grantPermissions(
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION
        )
        assertTrue(manager.hasLocationPermission())
        assertTrue(manager.hasFineLocationPermission())

        val platformMgr = context.getSystemService(Context.LOCATION_SERVICE) as AndroidPlatformLocationManager
        val shadowLocMgr = Shadows.shadowOf(platformMgr)
        shadowLocMgr.setProviderEnabled(AndroidPlatformLocationManager.GPS_PROVIDER, true)
        val mockLocation = Location(AndroidPlatformLocationManager.GPS_PROVIDER).apply {
            latitude = 48.8566
            longitude = 2.3522
            time = System.currentTimeMillis()
        }
        shadowLocMgr.setLastKnownLocation(AndroidPlatformLocationManager.GPS_PROVIDER, mockLocation)

        val resolved = manager.fetchCurrentCoordinates(timeoutMs = 500L)
        assertNotNull("Expected coordinates from LocationManager", resolved)
        assertEquals(48.8566, resolved!!.latitude, 0.001)
        assertEquals(2.3522, resolved.longitude, 0.001)
    }
}
