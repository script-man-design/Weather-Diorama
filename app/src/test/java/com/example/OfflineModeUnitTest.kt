package com.example

import com.example.data.model.CityLocation
import com.example.data.repository.WeatherRepository
import com.example.ui.viewmodel.WeatherVisualizerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OfflineModeUnitTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun offlineRepository_fetchesLocalWeatherSearchesAndResolvesCoordinatesOffline() = runTest(testDispatcher) {
        val repo = WeatherRepository()
        val tokyo = repo.defaultCities.first { it.id == "tokyo" }

        val weather = repo.fetchWeather(tokyo, offlineMode = true)
        assertEquals("Tokyo", weather.location.name)
        assertFalse(weather.isOwmLive)
        assertTrue(weather.weatherSource.contains("Offline"))
        assertEquals(24, weather.hourlyForecast.size)
        assertEquals(7, weather.dailyForecast.size)

        // Second call hits cache cleanly
        val cachedWeather = repo.fetchWeather(tokyo, offlineMode = true)
        assertTrue(cachedWeather.weatherSource.contains("Offline Cache"))

        // Offline search works without network
        val searchResults = repo.searchCities("Paris", offlineMode = true)
        assertTrue(searchResults.any { it.id == "paris" })

        // Offline coordinate resolution matches nearby preset or returns coordinate label
        val nearTokyo = repo.resolveCityFromCoordinates(35.68, 139.65, offlineMode = true)
        assertEquals("tokyo", nearTokyo.id)

        val remoteOcean = repo.resolveCityFromCoordinates(10.25, -45.50, offlineMode = true)
        assertEquals("Offline Location", remoteOcean.name)

        val alerts = repo.fetchSevereWeatherAlerts(tokyo, offlineMode = true)
        assertTrue(alerts.isEmpty())
    }

    @Test
    fun viewModel_requiresAdminbroAccessCodeToUnlockAndEnableOfflineMode() = runTest(testDispatcher) {
        assertEquals("adminbro", WeatherVisualizerViewModel.OFFLINE_ACCESS_CODE)

        val viewModel = WeatherVisualizerViewModel(
            enableInitialLoad = false,
            enableAlertPolling = false
        )

        // Initially locked & disabled
        assertFalse(viewModel.uiState.value.isOfflineAccessUnlocked)
        assertFalse(viewModel.uiState.value.isOfflineModeEnabled)
        assertFalse(viewModel.uiState.value.isOfflineAccessDialogOpen)

        // Direct enable attempt while locked opens access code dialog
        viewModel.setOfflineModeEnabled(true)
        assertTrue(viewModel.uiState.value.isOfflineAccessDialogOpen)
        assertFalse(viewModel.uiState.value.isOfflineModeEnabled)

        // Wrong code fails and keeps offline mode locked
        val rejected = viewModel.submitOfflineAccessCode("wrongcode")
        assertFalse(rejected)
        assertFalse(viewModel.uiState.value.isOfflineAccessUnlocked)
        assertFalse(viewModel.uiState.value.isOfflineModeEnabled)
        assertNotNull(viewModel.uiState.value.offlineAccessError)

        // Correct code ("adminbro") unlocks and enables offline mode
        val accepted = viewModel.submitOfflineAccessCode(" adminbro ")
        assertTrue(accepted)
        assertTrue(viewModel.uiState.value.isOfflineAccessUnlocked)
        assertTrue(viewModel.uiState.value.isOfflineModeEnabled)
        assertFalse(viewModel.uiState.value.isOfflineAccessDialogOpen)
        assertNull(viewModel.uiState.value.offlineAccessError)

        advanceUntilIdle()
        val offlineWeather = viewModel.uiState.value.weatherInfo
        assertNotNull(offlineWeather)
        assertTrue(offlineWeather!!.weatherSource.contains("Offline"))

        // While unlocked, toggling off works without re-entering code
        viewModel.setOfflineModeEnabled(false)
        assertFalse(viewModel.uiState.value.isOfflineModeEnabled)
        assertTrue(viewModel.uiState.value.isOfflineAccessUnlocked)

        // Re-enabling works directly while unlocked
        viewModel.setOfflineModeEnabled(true)
        assertTrue(viewModel.uiState.value.isOfflineModeEnabled)
        advanceUntilIdle()

        // Locking resets unlock state & disables offline mode
        viewModel.lockOfflineMode()
        assertFalse(viewModel.uiState.value.isOfflineAccessUnlocked)
        assertFalse(viewModel.uiState.value.isOfflineModeEnabled)
    }

    @Test
    fun offlineRepository_buildsSnapshotForCustomCity() = runTest(testDispatcher) {
        val repo = WeatherRepository()
        val customCity = CityLocation(
            id = "custom_reykjavik",
            name = "Reykjavik",
            country = "Iceland",
            latitude = 64.1466,
            longitude = -21.9426
        )
        val snapshot = repo.fetchWeather(customCity, offlineMode = true)
        assertEquals("Reykjavik", snapshot.location.name)
        assertEquals(24, snapshot.hourlyForecast.size)
        assertEquals(7, snapshot.dailyForecast.size)
        assertTrue(snapshot.weatherSource.contains("Offline"))
    }
}
