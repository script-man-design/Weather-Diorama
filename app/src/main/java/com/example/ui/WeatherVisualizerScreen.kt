package com.example.ui

import android.Manifest
import android.graphics.BitmapFactory
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.repository.WeatherRepository
import com.example.ui.components.AmbientSoundscapeCard
import com.example.ui.components.AppUpdateBanner
import com.example.ui.components.AppUpdateManagementCard
import com.example.ui.components.DailyForecastList
import com.example.ui.components.DioramaBackground
import com.example.ui.components.DioramaParticleOverlay
import com.example.ui.components.DioramaSearchBar
import com.example.ui.components.DioramaShimmerOverlay
import com.example.ui.components.DioramaTransparentOverlay
import com.example.ui.components.GeminiStatusBanner
import com.example.ui.components.HourlyForecastBar
import com.example.ui.components.LandmarkClusterCard
import com.example.ui.components.LocationSearchDialog
import com.example.ui.components.OfflineAccessCodeDialog
import com.example.ui.components.OfflineModeHeaderChip
import com.example.ui.components.OfflineModeStatusBanner
import com.example.ui.components.SevereWeatherAlertBanner
import com.example.ui.components.SolarCountdownClock
import com.example.ui.components.TemperatureTrendChart
import com.example.ui.components.WeatherDetailsGrid
import com.example.ui.components.WeatherSectionShimmerSkeleton
import com.example.util.AppUpdateCoordinator
import com.example.util.DioramaTextureHelper
import com.example.util.LocationHelper
import com.example.util.LocationManager
import com.example.BuildConfig
import kotlinx.coroutines.launch
import com.example.ui.opengl.DioramaGLSurfaceView
import com.example.ui.theme.DarkNavy
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.viewmodel.WeatherVisualizerViewModel

@Composable
fun WeatherVisualizerScreen(
    viewModel: WeatherVisualizerViewModel
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val locationManager = remember(context) { LocationManager(context) }
    val appUpdateCoordinator = remember(context) { AppUpdateCoordinator(context) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.updateNotificationPermissionStatus(granted)
        if (granted) {
            viewModel.setUpdateNotificationsEnabled(true)
            viewModel.checkForAppUpdate(silent = false)
        } else {
            viewModel.setUpdateNotificationsEnabled(false)
        }
    }

    val resolveAndFetchGps: () -> Unit = {
        coroutineScope.launch {
            viewModel.setLocatingState(isLocating = true, statusMessage = null)
            val coords = locationManager.fetchCurrentCoordinates()
            if (coords != null) {
                viewModel.fetchWeatherForCoordinates(coords.latitude, coords.longitude)
            } else {
                viewModel.setLocatingState(
                    isLocating = false,
                    statusMessage = "Unable to acquire GPS fix. Ensure Location Services are enabled."
                )
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants.values.any { it } || LocationHelper.hasLocationPermission(context)
        viewModel.updateLocationPermissionStatus(granted)
        if (granted) {
            resolveAndFetchGps()
        } else {
            viewModel.setLocatingState(
                isLocating = false,
                statusMessage = "Location permission denied. Use city search or grant location access in settings."
            )
        }
    }

    LaunchedEffect(Unit) {
        viewModel.updateLocationPermissionStatus(LocationHelper.hasLocationPermission(context))
        viewModel.attachUpdateCoordinator(appUpdateCoordinator)
    }

    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    // Resolve active bitmap for OpenGL 3D surface
    val currentDioramaBitmap = remember(state.activeDioramaBitmap, state.activeDrawableRes, state.currentCity.name, state.weatherInfo?.isDay) {
        state.activeDioramaBitmap ?: state.activeDrawableRes?.let { resId ->
            try {
                BitmapFactory.decodeResource(context.resources, resId)
            } catch (e: Exception) {
                null
            }
        } ?: DioramaTextureHelper.createCityGroundBitmap(state.currentCity.name, state.weatherInfo?.isDay ?: true)
    }

    val weatherCategory = remember(state.weatherInfo?.weatherCode) {
        WeatherRepository.getWeatherCategory(state.weatherInfo?.weatherCode ?: 0)
    }

    Scaffold(
        containerColor = DarkNavy,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { _ ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("weather_visualizer_root")
        ) {
            // Ambient Backdrop with subtle particle effects
            DioramaBackground(
                bitmap = null, // Backdrop provides color gradient scrims & weather particles
                drawableRes = null,
                weatherCode = state.weatherInfo?.weatherCode ?: 0,
                isDay = state.weatherInfo?.isDay ?: true,
                windSpeed = state.weatherInfo?.windSpeed ?: 10.0,
                showParticles = state.showWeatherParticles,
                modifier = Modifier.fillMaxSize()
            )

            // Foreground Scrollable Content
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(top = topInset + 12.dp, bottom = bottomInset + 32.dp)
                    .padding(horizontal = 16.dp)
                    .widthIn(max = 600.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // App Title & Version Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                        .testTag("app_version_header"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(SkyCyan)
                        )
                        Text(
                            text = "Weather Diorama",
                            color = TextPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OfflineModeHeaderChip(
                            isOfflineEnabled = state.isOfflineModeEnabled,
                            isUnlocked = state.isOfflineAccessUnlocked,
                            onClick = { viewModel.onOfflineModeControlClicked() }
                        )

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0x1A38BDF8),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x3338BDF8))
                        ) {
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
                                color = SkyCyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Active Offline Mode Status Banner
                OfflineModeStatusBanner(
                    visible = state.isOfflineModeEnabled,
                    onGoOnline = { viewModel.setOfflineModeEnabled(false) },
                    onLockAccess = { viewModel.lockOfflineMode() }
                )

                // Installed-App Update Notification & In-Place Upgrade Banners
                AppUpdateBanner(
                    state = state.appUpdateState,
                    onInstallUpdate = { customUrl ->
                        AppUpdateCoordinator.openInstallDestination(context, customUrl)
                    },
                    onDismissUpdateBanner = { viewModel.dismissUpdateBanner() },
                    onDismissUpgradeNotice = { viewModel.dismissUpgradeConfirmation() }
                )

                // Real-time OpenWeatherMap Severe Weather Alert Notification Banner
                val activeAlerts = remember(state.severeAlerts, state.dismissedAlertIds) {
                    state.severeAlerts.filter { it.id !in state.dismissedAlertIds }
                }
                SevereWeatherAlertBanner(
                    alerts = activeAlerts,
                    isRefreshing = state.isRefreshingAlerts,
                    onRefreshAlerts = { viewModel.refreshSevereAlerts() },
                    onDismissAlert = { alertId -> viewModel.dismissAlert(alertId) }
                )

                // Requirement 2: SearchBar Component in Compose
                // Inputs city name and triggers OpenWeatherMap API & Gemini landmark generation workflows
                DioramaSearchBar(
                    query = state.searchQuery,
                    onQueryChanged = { viewModel.onSearchQueryChanged(it) },
                    onSearchSubmitted = { cityName ->
                        viewModel.searchAndSubmitCity(cityName)
                    },
                    isSearching = state.isSearching,
                    suggestions = state.searchResults,
                    quickCities = viewModel.quickCities,
                    currentCityId = state.currentCity.id,
                    onQuickCitySelected = { city ->
                        viewModel.selectCity(city, triggerGeminiWorkflow = true)
                    },
                    onUseCurrentLocation = {
                        if (LocationHelper.hasLocationPermission(context)) {
                            viewModel.updateLocationPermissionStatus(true)
                            resolveAndFetchGps()
                        } else {
                            locationPermissionLauncher.launch(LocationHelper.REQUIRED_LOCATION_PERMISSIONS)
                        }
                    },
                    isLocatingUser = state.isLocatingUser
                )

                state.locationStatusMessage?.let { locMsg ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x991E293B))
                            .border(1.dp, SkyCyan.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .clickable { viewModel.setLocatingState(false, null) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("location_status_banner")
                    ) {
                        Text(
                            text = locMsg,
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }

                // Requirement 3: OpenGL 3D Diorama Stage
                // Renders the 3D diorama in OpenGL ES 2.0 with interactive touch rotation
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xFF090E17))
                        .border(1.dp, Color(0x33CBD5E1), RoundedCornerShape(24.dp))
                        .testTag("opengl_3d_stage_container")
                ) {
                    AndroidView(
                        factory = { ctx ->
                            DioramaGLSurfaceView(ctx).apply {
                                setCityAndLandmarks(state.currentCity.name, state.currentCity.iconicLandmarks)
                                updateDioramaBitmap(currentDioramaBitmap)
                                state.weatherInfo?.let { w ->
                                    setWeatherCondition(
                                        weatherCode = w.weatherCode,
                                        isDay = w.isDay,
                                        windSpeed = w.windSpeed,
                                        windDeg = w.windDirection
                                    )
                                }
                            }
                        },
                        update = { glView ->
                            glView.setCityAndLandmarks(state.currentCity.name, state.currentCity.iconicLandmarks)
                            glView.updateDioramaBitmap(currentDioramaBitmap)
                            state.targetDioramaAngleY?.let { targetYaw ->
                                glView.rotateToAngle(targetYaw)
                            }
                            state.weatherInfo?.let { w ->
                                glView.setWeatherCondition(
                                    weatherCode = w.weatherCode,
                                    isDay = w.isDay,
                                    windSpeed = w.windSpeed,
                                    windDeg = w.windDirection
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Compose-animated subtle weather particles overlaying the 3D diorama
                    DioramaParticleOverlay(
                        weatherCode = state.weatherInfo?.weatherCode ?: 0,
                        isDay = state.weatherInfo?.isDay ?: true,
                        windSpeed = state.weatherInfo?.windSpeed ?: 8.0,
                        windDirection = state.weatherInfo?.windDirection ?: 0.0,
                        visible = state.showWeatherParticles,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Requirement 1: Transparent Overlay
                    // Displays current temperature, weather conditions, and humidity on top of the 3D diorama
                    DioramaTransparentOverlay(
                        location = state.currentCity,
                        weatherInfo = state.weatherInfo,
                        dioramaState = state.dioramaState,
                        isCelsius = state.isCelsius,
                        showParticles = state.showWeatherParticles,
                        onToggleUnit = { viewModel.toggleTempUnit() },
                        onToggleParticles = { viewModel.toggleParticles() },
                        onRefresh = { viewModel.refreshWeather() },
                        onGenerateClicked = { viewModel.triggerGeminiGeneration() },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(10.dp)
                    )

                    // Shimmer loading overlay while acquiring GPS coordinates or live weather telemetry
                    DioramaShimmerOverlay(
                        isLocating = state.isLocatingUser,
                        isFetchingWeather = state.isWeatherLoading,
                        isSearching = state.isSearching,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Gemini 3D Miniature Status & Control Banner
                GeminiStatusBanner(
                    dioramaState = state.dioramaState,
                    cityName = state.currentCity.name,
                    onGenerateClicked = { viewModel.triggerGeminiGeneration() }
                )

                // Error Notice if Weather API fails
                state.weatherErrorMessage?.let { errMsg ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xDD3A1218))
                            .clickable { viewModel.refreshWeather() }
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = errMsg,
                            color = Color(0xFFFFD1D1),
                            fontSize = 12.sp
                        )
                    }
                }

                // Shimmer Loading Skeleton before initial weather payload arrives
                WeatherSectionShimmerSkeleton(
                    visible = (state.isWeatherLoading || state.isLocatingUser || state.isSearching) && state.weatherInfo == null,
                    isLocating = state.isLocatingUser
                )

                // Navigation Tabs (Overview, Hourly 24h, 7-Day, Landmark Tour)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MidnightSlate.copy(alpha = 0.7f))
                        .border(1.dp, Color(0x22CBD5E1), RoundedCornerShape(16.dp))
                        .padding(4.dp)
                ) {
                    val tabs = listOf("Overview", "Hourly 24h", "7-Day", "Landmarks")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        tabs.forEachIndexed { index, tabTitle ->
                            val isSelected = state.activeTab == index
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) SkyCyan else Color.Transparent)
                                    .clickable { viewModel.setActiveTab(index) }
                                    .padding(vertical = 8.dp)
                                    .testTag("tab_button_$index"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tabTitle,
                                    color = if (isSelected) Color.Black else TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                // Dynamic Tab Content
                when (state.activeTab) {
                    0 -> {
                        // Overview: Ambient Soundscape + Coordinate Solar Countdown Clock + 24h Trend Chart + Forecast + Landmark cluster
                        AmbientSoundscapeCard(
                            profile = state.soundscapeProfile,
                            isPlaying = state.isSoundscapePlaying,
                            volume = state.soundscapeVolume,
                            onTogglePlay = { viewModel.toggleSoundscape() },
                            onVolumeChange = { viewModel.setSoundscapeVolume(it) }
                        )

                        SolarCountdownClock(
                            latitude = state.currentCity.latitude,
                            longitude = state.currentCity.longitude,
                            timezoneOffsetSeconds = state.weatherInfo?.timezoneOffsetSeconds,
                            sunriseFallback = state.weatherInfo?.sunrise,
                            sunsetFallback = state.weatherInfo?.sunset
                        )

                        state.weatherInfo?.let { weather ->
                            TemperatureTrendChart(
                                hourlyList = weather.hourlyForecast,
                                isCelsius = state.isCelsius
                            )

                            HourlyForecastBar(
                                hourlyList = weather.hourlyForecast,
                                isCelsius = state.isCelsius
                            )
                        }

                        LandmarkClusterCard(
                            cityName = state.currentCity.name,
                            landmarks = state.currentCity.iconicLandmarks,
                            insight = state.architecturalInsight,
                            isInsightLoading = state.isInsightLoading,
                            selectedLandmarkIndex = state.selectedLandmarkIndex,
                            onLandmarkClick = { _, idx -> viewModel.selectLandmark(idx) }
                        )

                        state.weatherInfo?.let { weather ->
                            WeatherDetailsGrid(
                                weatherInfo = weather,
                                isCelsius = state.isCelsius
                            )
                        }
                    }

                    1 -> {
                        // Full Hourly 24h View
                        state.weatherInfo?.let { weather ->
                            TemperatureTrendChart(
                                hourlyList = weather.hourlyForecast,
                                isCelsius = state.isCelsius
                            )

                            HourlyForecastBar(
                                hourlyList = weather.hourlyForecast,
                                isCelsius = state.isCelsius
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            WeatherDetailsGrid(
                                weatherInfo = weather,
                                isCelsius = state.isCelsius
                            )
                        }
                    }

                    2 -> {
                        // 7-Day Outlook
                        state.weatherInfo?.let { weather ->
                            DailyForecastList(
                                dailyList = weather.dailyForecast,
                                isCelsius = state.isCelsius
                            )
                        }
                    }

                    3 -> {
                        // Landmark Cluster & Architecture Inspector
                        LandmarkClusterCard(
                            cityName = state.currentCity.name,
                            landmarks = state.currentCity.iconicLandmarks,
                            insight = state.architecturalInsight,
                            isInsightLoading = state.isInsightLoading,
                            selectedLandmarkIndex = state.selectedLandmarkIndex,
                            onLandmarkClick = { _, idx -> viewModel.selectLandmark(idx) }
                        )

                        // 3D OpenGL Navigation Hint
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(SurfaceCard.copy(alpha = 0.5f))
                                .border(1.dp, Color(0x15CBD5E1), RoundedCornerShape(14.dp))
                                .padding(14.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "🎮 OpenGL ES 2.0 3D Stage",
                                    color = SkyCyan,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "The 3D diorama above is rendered using hardware-accelerated OpenGL with depth buffering. Drag your finger across the stage to rotate the miniature pedestal in real 3D.",
                                    color = TextSecondary,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                }

                // Installed App Update Notifications & In-Place Upgrade Card
                AppUpdateManagementCard(
                    state = state.appUpdateState,
                    onToggleUpdateNotifications = { enabled ->
                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !appUpdateCoordinator.hasNotificationPermission()) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            viewModel.setUpdateNotificationsEnabled(enabled)
                        }
                    },
                    onCheckForUpdate = { viewModel.checkForAppUpdate(silent = false) },
                    onOpenStoreListing = {
                        AppUpdateCoordinator.openInstallDestination(
                            context = context,
                            customUpdateUrl = state.appUpdateState.availableUpdate?.updateUrl
                        )
                    }
                )

                // App Version Footer
                Text(
                    text = "Weather Diorama • ${BuildConfig.VERSION_NAME}",
                    color = TextTertiary,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .padding(top = 8.dp, bottom = 4.dp)
                        .testTag("app_version_footer")
                )
            }

            // Location Search Bottom Sheet (also available via suggestions)
            LocationSearchDialog(
                isOpen = state.isSearchOpen,
                searchQuery = state.searchQuery,
                searchResults = state.searchResults,
                isSearching = state.isSearching,
                quickCities = viewModel.quickCities,
                currentCityId = state.currentCity.id,
                onQueryChanged = { viewModel.onSearchQueryChanged(it) },
                onCitySelected = { viewModel.selectCity(it, triggerGeminiWorkflow = true) },
                onDismiss = { viewModel.closeSearch() }
            )

            // Access-Code-Gated Offline Mode Unlock Dialog
            OfflineAccessCodeDialog(
                isOpen = state.isOfflineAccessDialogOpen,
                errorMessage = state.offlineAccessError,
                onDismiss = { viewModel.dismissOfflineAccessDialog() },
                onSubmitCode = { code -> viewModel.submitOfflineAccessCode(code) }
            )
        }
    }
}
