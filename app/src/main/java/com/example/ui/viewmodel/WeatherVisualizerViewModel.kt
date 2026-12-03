package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ArchitectureInsight
import com.example.data.model.CityLocation
import com.example.data.model.DioramaUiState
import com.example.data.model.SevereWeatherAlert
import com.example.data.model.WeatherInfo
import com.example.data.repository.GeminiDioramaRepository
import com.example.data.repository.WeatherRepository
import com.example.util.AmbientSoundscapeEngine
import com.example.util.AppUpdateCoordinator
import com.example.util.AppUpdateUiState
import com.example.util.SoundscapeProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "WeatherViewModel"

data class WeatherScreenState(
    val currentCity: CityLocation,
    val weatherInfo: WeatherInfo? = null,
    val isWeatherLoading: Boolean = false,
    val weatherErrorMessage: String? = null,
    val dioramaState: DioramaUiState = DioramaUiState.Idle,
    val activeDioramaBitmap: Bitmap? = null,
    val activeDrawableRes: Int? = null,
    val architecturalInsight: ArchitectureInsight? = null,
    val isInsightLoading: Boolean = false,
    val isSearchOpen: Boolean = false,
    val searchQuery: String = "",
    val searchResults: List<CityLocation> = emptyList(),
    val isSearching: Boolean = false,
    val isCelsius: Boolean = true,
    val showWeatherParticles: Boolean = true,
    val activeTab: Int = 0, // 0: Overview, 1: 24h Hourly, 2: 7-Day, 3: Diorama Landmarks
    val selectedLandmarkIndex: Int = -1,
    val targetDioramaAngleY: Float? = null,
    val severeAlerts: List<SevereWeatherAlert> = emptyList(),
    val dismissedAlertIds: Set<String> = emptySet(),
    val lastAlertSyncMillis: Long? = null,
    val isRefreshingAlerts: Boolean = false,
    val isSoundscapePlaying: Boolean = false,
    val soundscapeVolume: Float = 0.65f,
    val soundscapeProfile: SoundscapeProfile = AmbientSoundscapeEngine.resolveSoundscapeProfile(
        weatherCode = 0,
        isDay = true,
        windSpeedKmh = 8.0,
        humidity = 50
    ),
    val hasLocationPermission: Boolean = false,
    val isLocatingUser: Boolean = false,
    val locationStatusMessage: String? = null,
    val isOfflineAccessUnlocked: Boolean = false,
    val isOfflineModeEnabled: Boolean = false,
    val isOfflineAccessDialogOpen: Boolean = false,
    val offlineAccessError: String? = null,
    val appUpdateState: AppUpdateUiState = AppUpdateUiState()
)

class WeatherVisualizerViewModel(
    private val weatherRepository: WeatherRepository = WeatherRepository(),
    private val geminiRepository: GeminiDioramaRepository = GeminiDioramaRepository(),
    private val soundscapeEngine: AmbientSoundscapeEngine = AmbientSoundscapeEngine(),
    enableInitialLoad: Boolean = true,
    enableAlertPolling: Boolean = true
) : ViewModel() {

    private val initialCity = weatherRepository.defaultCities.first()

    private val _uiState = MutableStateFlow(
        WeatherScreenState(
            currentCity = initialCity,
            activeDrawableRes = initialCity.defaultDrawableRes
        )
    )
    val uiState: StateFlow<WeatherScreenState> = _uiState.asStateFlow()

    val quickCities: List<CityLocation> = weatherRepository.defaultCities

    private var imageGenJob: Job? = null
    private var searchJob: Job? = null
    private var alertPollingJob: Job? = null
    private var weatherLoadJob: Job? = null
    private var appUpdateCoordinator: AppUpdateCoordinator? = null

    init {
        if (enableInitialLoad) {
            loadCityData(initialCity)
        }
        if (enableAlertPolling) {
            startRealtimeAlertPolling()
        }
    }

    fun selectCity(city: CityLocation, triggerGeminiWorkflow: Boolean = false) {
        _uiState.update {
            it.copy(
                currentCity = city,
                isSearchOpen = false,
                searchQuery = "",
                searchResults = emptyList(),
                activeDioramaBitmap = if (triggerGeminiWorkflow) null else it.activeDioramaBitmap,
                selectedLandmarkIndex = -1,
                targetDioramaAngleY = 0f,
                severeAlerts = emptyList(),
                dismissedAlertIds = emptySet()
            )
        }
        loadCityData(city, forceGeminiGeneration = triggerGeminiWorkflow)
    }

    fun selectLandmark(index: Int) {
        _uiState.update {
            it.copy(
                selectedLandmarkIndex = index,
                targetDioramaAngleY = (index * 90f) % 360f
            )
        }
    }

    fun searchAndSubmitCity(cityName: String) {
        val trimmed = cityName.trim()
        if (trimmed.isBlank()) return

        viewModelScope.launch {
            val isOffline = _uiState.value.isOfflineModeEnabled
            _uiState.update { it.copy(isSearching = true) }
            try {
                // 1. Resolve geographic location (local cache/presets when offline, OWM/Open-Meteo when online)
                val results = weatherRepository.searchCities(trimmed, offlineMode = isOffline)
                val targetCity = results.firstOrNull() ?: CityLocation(
                    id = "custom_${trimmed.lowercase()}",
                    name = trimmed.replaceFirstChar { it.uppercase() },
                    country = "Destination",
                    latitude = 0.0,
                    longitude = 0.0,
                    defaultDrawableRes = null,
                    iconicLandmarks = weatherRepository.inferLandmarksForCity(trimmed)
                )

                _uiState.update {
                    it.copy(
                        currentCity = targetCity,
                        searchQuery = "",
                        searchResults = emptyList(),
                        isSearching = false,
                        activeDioramaBitmap = null // Clear to sculpt new diorama
                    )
                }

                // 2. Fetch weather (local/cached when offline, live API when online)
                _uiState.update { it.copy(isWeatherLoading = true, weatherErrorMessage = null) }
                val weather = try {
                    weatherRepository.fetchWeather(targetCity, offlineMode = _uiState.value.isOfflineModeEnabled)
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to fetch weather for searched city", e)
                    null
                }

                val profile = weather?.let {
                    AmbientSoundscapeEngine.resolveSoundscapeProfile(
                        weatherCode = it.weatherCode,
                        isDay = it.isDay,
                        windSpeedKmh = it.windSpeed,
                        humidity = it.humidity
                    )
                } ?: _uiState.value.soundscapeProfile
                soundscapeEngine.updateWeatherProfile(profile)

                _uiState.update {
                    it.copy(
                        weatherInfo = weather,
                        isWeatherLoading = false,
                        severeAlerts = weather?.severeAlerts.orEmpty(),
                        dismissedAlertIds = emptySet(),
                        lastAlertSyncMillis = System.currentTimeMillis(),
                        soundscapeProfile = profile
                    )
                }

                // 3. Immediately trigger Gemini 3D miniature landmark generation workflow
                generateGeminiDiorama(targetCity, weather)

                if (weather != null) {
                    loadArchitectureInsight(targetCity, weather)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Search & submit workflow failed", e)
                _uiState.update { it.copy(isSearching = false) }
            }
        }
    }

    private fun loadCityData(
        city: CityLocation,
        forceGeminiGeneration: Boolean = false,
        autoRetryAttempted: Boolean = false
    ) {
        weatherLoadJob?.cancel()
        weatherLoadJob = viewModelScope.launch {
            _uiState.update { state ->
                val presetDioramaState = if (!forceGeminiGeneration && city.defaultDrawableRes != null && state.activeDioramaBitmap == null) {
                    DioramaUiState.Success(
                        bitmap = null,
                        fallbackDrawableRes = city.defaultDrawableRes,
                        cityName = city.name,
                        prompt = "Pre-rendered 3D miniature diorama cluster",
                        landmarks = city.iconicLandmarks,
                        isAiGenerated = false
                    )
                } else {
                    state.dioramaState
                }
                state.copy(
                    isWeatherLoading = true,
                    weatherErrorMessage = null,
                    activeDrawableRes = city.defaultDrawableRes ?: state.activeDrawableRes,
                    dioramaState = presetDioramaState
                )
            }
            try {
                val isOffline = _uiState.value.isOfflineModeEnabled
                val weather = weatherRepository.fetchWeather(city, offlineMode = isOffline)
                val profile = AmbientSoundscapeEngine.resolveSoundscapeProfile(
                    weatherCode = weather.weatherCode,
                    isDay = weather.isDay,
                    windSpeedKmh = weather.windSpeed,
                    humidity = weather.humidity
                )
                soundscapeEngine.updateWeatherProfile(profile)

                _uiState.update {
                    it.copy(
                        weatherInfo = weather,
                        isWeatherLoading = false,
                        weatherErrorMessage = null,
                        severeAlerts = weather.severeAlerts,
                        lastAlertSyncMillis = System.currentTimeMillis(),
                        soundscapeProfile = profile
                    )
                }

                if (forceGeminiGeneration) {
                    generateGeminiDiorama(city, weather)
                } else if (city.defaultDrawableRes == null && _uiState.value.activeDioramaBitmap == null) {
                    // Non-preset city: trigger Gemini 3D miniature generation automatically!
                    generateGeminiDiorama(city, weather)
                }

                loadArchitectureInsight(city, weather)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Weather fetch interrupted for ${city.name}: ${e.javaClass.simpleName} - ${e.message}")
                val isCurrentCity = _uiState.value.currentCity.id == city.id
                if (isCurrentCity) {
                    _uiState.update {
                        it.copy(
                            isWeatherLoading = false,
                            weatherErrorMessage = if (!autoRetryAttempted) {
                                "Weather connection timed out. Retrying automatically..."
                            } else {
                                "Unable to reach weather servers (${e.javaClass.simpleName}). Tap to retry."
                            }
                        )
                    }
                    if (!autoRetryAttempted) {
                        delay(3_500L)
                        if (_uiState.value.currentCity.id == city.id && _uiState.value.weatherInfo == null) {
                            loadCityData(city, forceGeminiGeneration = forceGeminiGeneration, autoRetryAttempted = true)
                        }
                    }
                }
            }
        }
    }

    fun triggerGeminiGeneration() {
        val city = _uiState.value.currentCity
        val weather = _uiState.value.weatherInfo
        generateGeminiDiorama(city, weather)
    }

    private fun generateGeminiDiorama(city: CityLocation, weather: WeatherInfo?) {
        imageGenJob?.cancel()
        if (_uiState.value.isOfflineModeEnabled) {
            _uiState.update {
                it.copy(
                    dioramaState = DioramaUiState.Success(
                        bitmap = null,
                        fallbackDrawableRes = city.defaultDrawableRes,
                        cityName = city.name,
                        prompt = "Offline 3D diorama cluster for ${city.name}",
                        landmarks = city.iconicLandmarks,
                        isAiGenerated = false
                    )
                )
            }
            return
        }
        imageGenJob = viewModelScope.launch {
            val weatherDesc = weather?.conditionDescription ?: "Sunny & Clear"
            val isDay = weather?.isDay ?: true
            val temp = weather?.temperature ?: 22.0

            val prompt = geminiRepository.buildPrompt(
                cityName = city.name,
                country = city.country,
                landmarks = city.iconicLandmarks,
                weatherCondition = weatherDesc,
                isDay = isDay,
                tempC = temp
            )

            _uiState.update {
                it.copy(
                    dioramaState = DioramaUiState.Generating(prompt, city.name)
                )
            }

            try {
                val bitmap = geminiRepository.generateDioramaImage(prompt)
                _uiState.update {
                    it.copy(
                        activeDioramaBitmap = bitmap,
                        activeDrawableRes = null,
                        dioramaState = DioramaUiState.Success(
                            bitmap = bitmap,
                            fallbackDrawableRes = null,
                            cityName = city.name,
                            prompt = prompt,
                            landmarks = city.iconicLandmarks,
                            isAiGenerated = true
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini miniature generation failed", e)
                _uiState.update {
                    it.copy(
                        dioramaState = DioramaUiState.Error(
                            message = e.localizedMessage ?: "Failed to generate miniature diorama.",
                            prompt = prompt,
                            cityName = city.name
                        )
                    )
                }
            }
        }
    }

    private fun loadArchitectureInsight(city: CityLocation, weather: WeatherInfo) {
        if (_uiState.value.isOfflineModeEnabled) {
            val landmarksStr = city.iconicLandmarks.joinToString(", ")
            _uiState.update {
                it.copy(
                    isInsightLoading = false,
                    architecturalInsight = ArchitectureInsight(
                        cityName = city.name,
                        landmarksSummary = "Featuring $landmarksStr rendered in an offline 3D miniature cluster.",
                        miniatureStyling = "Isometric OpenGL ES miniature architecture on a floating pedestal platform.",
                        weatherVibe = "${weather.conditionDescription} (${weather.temperature.toInt()}°C) rendered locally.",
                        funFact = "${city.name} combines iconic heritage architecture with distinctive skyline landmarks."
                    )
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isInsightLoading = true) }
            val insight = geminiRepository.generateArchitectureInsight(
                cityName = city.name,
                country = city.country,
                landmarks = city.iconicLandmarks,
                weatherCondition = weather.conditionDescription,
                temperatureC = weather.temperature
            )
            _uiState.update {
                it.copy(
                    architecturalInsight = insight,
                    isInsightLoading = false
                )
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        if (query.trim().length < 2) {
            _uiState.update { it.copy(searchResults = emptyList(), isSearching = false) }
            return
        }

        searchJob = viewModelScope.launch {
            delay(350) // Debounce
            _uiState.update { it.copy(isSearching = true) }
            try {
                val results = weatherRepository.searchCities(
                    query = query,
                    offlineMode = _uiState.value.isOfflineModeEnabled
                )
                _uiState.update { it.copy(searchResults = results, isSearching = false) }
            } catch (e: Exception) {
                Log.e(TAG, "Search error", e)
                _uiState.update { it.copy(isSearching = false) }
            }
        }
    }

    fun openSearch() {
        _uiState.update { it.copy(isSearchOpen = true) }
    }

    fun closeSearch() {
        _uiState.update { it.copy(isSearchOpen = false, searchQuery = "", searchResults = emptyList()) }
    }

    fun toggleTempUnit() {
        _uiState.update { it.copy(isCelsius = !it.isCelsius) }
    }

    fun toggleParticles() {
        _uiState.update { it.copy(showWeatherParticles = !it.showWeatherParticles) }
    }

    fun setActiveTab(index: Int) {
        _uiState.update { it.copy(activeTab = index) }
    }

    fun refreshWeather() {
        loadCityData(_uiState.value.currentCity)
    }

    fun dismissAlert(alertId: String) {
        _uiState.update { it.copy(dismissedAlertIds = it.dismissedAlertIds + alertId) }
    }

    fun refreshSevereAlerts() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingAlerts = true) }
            try {
                val city = _uiState.value.currentCity
                val tzOffset = _uiState.value.weatherInfo?.timezoneOffsetSeconds
                val latestAlerts = weatherRepository.fetchSevereWeatherAlerts(
                    location = city,
                    timezoneOffsetSeconds = tzOffset,
                    offlineMode = _uiState.value.isOfflineModeEnabled
                )
                _uiState.update {
                    it.copy(
                        severeAlerts = latestAlerts,
                        lastAlertSyncMillis = System.currentTimeMillis(),
                        isRefreshingAlerts = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed to refresh severe weather alerts", e)
                _uiState.update { it.copy(isRefreshingAlerts = false) }
            }
        }
    }

    fun onOfflineModeControlClicked() {
        val current = _uiState.value
        if (!current.isOfflineAccessUnlocked) {
            _uiState.update {
                it.copy(
                    isOfflineAccessDialogOpen = true,
                    offlineAccessError = null
                )
            }
        } else {
            val nextEnabled = !current.isOfflineModeEnabled
            _uiState.update {
                it.copy(
                    isOfflineModeEnabled = nextEnabled,
                    weatherErrorMessage = null
                )
            }
            loadCityData(current.currentCity, forceGeminiGeneration = false)
        }
    }

    fun dismissOfflineAccessDialog() {
        _uiState.update {
            it.copy(
                isOfflineAccessDialogOpen = false,
                offlineAccessError = null
            )
        }
    }

    fun submitOfflineAccessCode(rawCode: String): Boolean {
        return if (rawCode.trim() == OFFLINE_ACCESS_CODE) {
            _uiState.update {
                it.copy(
                    isOfflineAccessUnlocked = true,
                    isOfflineModeEnabled = true,
                    isOfflineAccessDialogOpen = false,
                    offlineAccessError = null,
                    weatherErrorMessage = null
                )
            }
            loadCityData(_uiState.value.currentCity, forceGeminiGeneration = false)
            true
        } else {
            _uiState.update {
                it.copy(
                    offlineAccessError = "Invalid access code. Please check and try again."
                )
            }
            false
        }
    }

    fun setOfflineModeEnabled(enabled: Boolean) {
        val current = _uiState.value
        if (enabled && !current.isOfflineAccessUnlocked) {
            _uiState.update {
                it.copy(
                    isOfflineAccessDialogOpen = true,
                    offlineAccessError = null
                )
            }
            return
        }
        if (current.isOfflineModeEnabled != enabled) {
            _uiState.update {
                it.copy(
                    isOfflineModeEnabled = enabled,
                    weatherErrorMessage = null
                )
            }
            loadCityData(current.currentCity, forceGeminiGeneration = false)
        }
    }

    fun lockOfflineMode() {
        val wasOffline = _uiState.value.isOfflineModeEnabled
        _uiState.update {
            it.copy(
                isOfflineAccessUnlocked = false,
                isOfflineModeEnabled = false,
                isOfflineAccessDialogOpen = false,
                offlineAccessError = null,
                weatherErrorMessage = null
            )
        }
        if (wasOffline) {
            loadCityData(_uiState.value.currentCity, forceGeminiGeneration = false)
        }
    }

    fun toggleSoundscape() {
        val nextPlaying = !_uiState.value.isSoundscapePlaying
        if (nextPlaying) {
            soundscapeEngine.updateWeatherProfile(_uiState.value.soundscapeProfile)
            soundscapeEngine.setVolume(_uiState.value.soundscapeVolume)
            soundscapeEngine.start()
        } else {
            soundscapeEngine.stop()
        }
        _uiState.update { it.copy(isSoundscapePlaying = nextPlaying) }
    }

    fun setSoundscapeVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        soundscapeEngine.setVolume(clamped)
        _uiState.update { it.copy(soundscapeVolume = clamped) }
    }

    fun updateLocationPermissionStatus(granted: Boolean) {
        _uiState.update {
            it.copy(
                hasLocationPermission = granted,
                locationStatusMessage = if (granted) null else it.locationStatusMessage
            )
        }
    }

    fun setLocatingState(isLocating: Boolean, statusMessage: String? = null) {
        _uiState.update {
            it.copy(
                isLocatingUser = isLocating,
                locationStatusMessage = statusMessage
            )
        }
    }

    fun fetchWeatherForCoordinates(latitude: Double, longitude: Double) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLocatingUser = true,
                    locationStatusMessage = null,
                    activeDioramaBitmap = null
                )
            }
            try {
                val resolvedCity = weatherRepository.resolveCityFromCoordinates(
                    latitude = latitude,
                    longitude = longitude,
                    offlineMode = _uiState.value.isOfflineModeEnabled
                )
                _uiState.update {
                    it.copy(
                        currentCity = resolvedCity,
                        isLocatingUser = false,
                        selectedLandmarkIndex = -1,
                        targetDioramaAngleY = 0f,
                        severeAlerts = emptyList(),
                        dismissedAlertIds = emptySet()
                    )
                }
                loadCityData(resolvedCity, forceGeminiGeneration = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to resolve GPS city weather", e)
                _uiState.update {
                    it.copy(
                        isLocatingUser = false,
                        locationStatusMessage = "Unable to resolve weather for current GPS location."
                    )
                }
            }
        }
    }

    private fun startRealtimeAlertPolling() {
        alertPollingJob?.cancel()
        alertPollingJob = viewModelScope.launch {
            while (true) {
                delay(60_000L)
                if (_uiState.value.isOfflineModeEnabled) {
                    continue
                }
                val city = _uiState.value.currentCity
                val tzOffset = _uiState.value.weatherInfo?.timezoneOffsetSeconds
                try {
                    val latestAlerts = weatherRepository.fetchSevereWeatherAlerts(
                        location = city,
                        timezoneOffsetSeconds = tzOffset,
                        offlineMode = false
                    )
                    _uiState.update {
                        it.copy(
                            severeAlerts = latestAlerts,
                            lastAlertSyncMillis = System.currentTimeMillis()
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.d(TAG, "Background alert poll skipped: ${e.message}")
                }
            }
        }
    }

    fun attachUpdateCoordinator(coordinator: AppUpdateCoordinator) {
        if (appUpdateCoordinator != null) return
        appUpdateCoordinator = coordinator
        val initialUpdateState = coordinator.buildInitialUiState()
        _uiState.update { it.copy(appUpdateState = initialUpdateState) }
        checkForAppUpdate(silent = true)
    }

    fun updateNotificationPermissionStatus(granted: Boolean) {
        _uiState.update { state ->
            state.copy(
                appUpdateState = state.appUpdateState.copy(
                    hasNotificationPermission = granted,
                    statusMessage = if (granted) {
                        "Update notifications enabled for this installed app."
                    } else {
                        "Notification permission denied. Enable notifications in system settings to receive new version alerts."
                    }
                )
            )
        }
    }

    fun setUpdateNotificationsEnabled(enabled: Boolean) {
        val coordinator = appUpdateCoordinator
        if (coordinator != null) {
            val refreshed = coordinator.setUpdateNotificationsEnabled(enabled)
            _uiState.update { state ->
                state.copy(
                    appUpdateState = state.appUpdateState.copy(
                        updateNotificationsEnabled = refreshed.updateNotificationsEnabled,
                        hasNotificationPermission = refreshed.hasNotificationPermission,
                        statusMessage = if (enabled) {
                            "You will be notified on this device when a new Weather Diorama version is released."
                        } else {
                            "New version notifications paused."
                        }
                    )
                )
            }
        } else {
            _uiState.update { state ->
                state.copy(
                    appUpdateState = state.appUpdateState.copy(
                        updateNotificationsEnabled = enabled
                    )
                )
            }
        }
    }

    fun checkForAppUpdate(silent: Boolean = false) {
        val coordinator = appUpdateCoordinator ?: return
        val isOffline = _uiState.value.isOfflineModeEnabled
        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    appUpdateState = state.appUpdateState.copy(
                        isCheckingForUpdate = true,
                        statusMessage = if (silent) state.appUpdateState.statusMessage else "Checking for compatible app updates..."
                    )
                )
            }
            val result = coordinator.checkForUpdates(offlineMode = isOffline)
            result.onSuccess { manifest ->
                _uiState.update { state ->
                    val current = state.appUpdateState
                    state.copy(
                        appUpdateState = current.copy(
                            availableUpdate = manifest,
                            isCheckingForUpdate = false,
                            isBannerDismissed = false,
                            lastCheckedMillis = System.currentTimeMillis(),
                            statusMessage = when {
                                manifest != null ->
                                    "Update ready: v${manifest.versionCode} (${manifest.versionName})."
                                silent -> current.statusMessage
                                current.isFeedConfigured ->
                                    "You are running the latest version (v${current.currentVersionCode})."
                                else ->
                                    "Running v${current.currentVersionCode} (${current.currentVersionName}). Set APP_UPDATE_FEED_URL in Secrets to auto-notify installed users of new APKs, or tap Get Latest APK."
                            }
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update { state ->
                    state.copy(
                        appUpdateState = state.appUpdateState.copy(
                            isCheckingForUpdate = false,
                            statusMessage = if (silent) {
                                state.appUpdateState.statusMessage
                            } else {
                                err.message ?: "Unable to check for updates right now."
                            }
                        )
                    )
                }
            }
        }
    }

    fun dismissUpdateBanner() {
        _uiState.update { state ->
            state.copy(
                appUpdateState = state.appUpdateState.copy(isBannerDismissed = true)
            )
        }
    }

    fun dismissUpgradeConfirmation() {
        _uiState.update { state ->
            state.copy(
                appUpdateState = state.appUpdateState.copy(upgradedFromVersionCode = null)
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        soundscapeEngine.release()
    }

    companion object {
        const val OFFLINE_ACCESS_CODE = "adminbro"
    }
}
