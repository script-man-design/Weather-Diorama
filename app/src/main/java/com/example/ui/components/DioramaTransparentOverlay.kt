package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CityLocation
import com.example.data.model.DioramaUiState
import com.example.data.model.WeatherInfo
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.RainBlue
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SunAmber
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceGlass
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.util.SolarInfo
import com.example.util.SolarTimeHelper

@Composable
fun DioramaTransparentOverlay(
    location: CityLocation,
    weatherInfo: WeatherInfo?,
    dioramaState: DioramaUiState,
    isCelsius: Boolean,
    showParticles: Boolean,
    onToggleUnit: () -> Unit,
    onToggleParticles: () -> Unit,
    onRefresh: () -> Unit,
    onGenerateClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tempDisplay = weatherInfo?.let {
        val t = if (isCelsius) it.temperature else (it.temperature * 9 / 5 + 32)
        "${t.toInt()}°"
    } ?: "--°"

    val feelsLikeDisplay = weatherInfo?.let {
        val f = if (isCelsius) it.feelsLike else (it.feelsLike * 9 / 5 + 32)
        "Feels ${f.toInt()}°"
    } ?: ""

    val humidityDisplay = weatherInfo?.let {
        "${it.humidity}%"
    } ?: "--%"

    val conditionDisplay = weatherInfo?.conditionDescription ?: "Loading weather..."

    val highLowDisplay = weatherInfo?.dailyForecast?.firstOrNull()?.let {
        val max = if (isCelsius) it.maxTemp else (it.maxTemp * 9 / 5 + 32)
        val min = if (isCelsius) it.minTemp else (it.minTemp * 9 / 5 + 32)
        "H: ${max.toInt()}° L: ${min.toInt()}°"
    } ?: ""

    // Calculate solar times and live countdown from city coordinates
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(location.latitude, location.longitude) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val solarInfo: SolarInfo = remember(
        location.latitude,
        location.longitude,
        nowMillis,
        weatherInfo?.timezoneOffsetSeconds,
        weatherInfo?.sunrise,
        weatherInfo?.sunset
    ) {
        SolarTimeHelper.calculateSolarInfoForCoordinates(
            latitude = location.latitude,
            longitude = location.longitude,
            nowMillis = nowMillis,
            timezoneOffsetSeconds = weatherInfo?.timezoneOffsetSeconds,
            sunriseFallback = weatherInfo?.sunrise,
            sunsetFallback = weatherInfo?.sunset
        )
    }

    val windSpeedDisplay = weatherInfo?.let {
        if (isCelsius) "${it.windSpeed.toInt()} km/h" else "${(it.windSpeed * 0.621371).toInt()} mph"
    } ?: "--"
    val windDirCardinal = weatherInfo?.let { getWindCardinal(it.windDirection) } ?: "N"

    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag("diorama_transparent_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0x8C0F172A)) // Frosted glass translucent
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0x55CBD5E1),
                            Color(0x2238BDF8),
                            Color(0x11CBD5E1)
                        )
                    ),
                    shape = RoundedCornerShape(24.dp)
                )
                .padding(16.dp)
        ) {
            // Header Row: City Name, Country & Switchers
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = "Location",
                        tint = SkyCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = location.name,
                        color = TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "• ${location.country}",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }

                // Control Switchers
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Temperature Unit
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(0x441E293B))
                            .border(1.dp, Color(0x33CBD5E1), CircleShape)
                            .clickable(onClick = onToggleUnit)
                            .testTag("overlay_unit_toggle"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isCelsius) "°C" else "°F",
                            color = SunAmber,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Particle Weather FX Toggle
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(if (showParticles) SkyCyan.copy(alpha = 0.2f) else Color(0x441E293B))
                            .border(
                                1.dp,
                                if (showParticles) SkyCyan.copy(alpha = 0.5f) else Color(0x33CBD5E1),
                                CircleShape
                            )
                            .clickable(onClick = onToggleParticles)
                            .testTag("overlay_particle_toggle"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Grain,
                            contentDescription = "Toggle weather particles",
                            tint = if (showParticles) SkyCyan else TextTertiary,
                            modifier = Modifier.size(15.dp)
                        )
                    }

                    // Refresh Button
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(0x441E293B))
                            .border(1.dp, Color(0x33CBD5E1), CircleShape)
                            .clickable(onClick = onRefresh)
                            .testTag("overlay_refresh_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh weather",
                            tint = TextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Main Metrics Section: Weather Icon + Temperature + Condition + Humidity
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Descriptive Weather Icon + Large Temperature
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WeatherConditionIcon(
                        weatherCode = weatherInfo?.weatherCode ?: 0,
                        isDay = weatherInfo?.isDay ?: true,
                        conditionDescription = conditionDisplay,
                        iconSize = 32.dp,
                        showGlowBackdrop = true
                    )

                    AnimatedContent(
                        targetState = tempDisplay,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "tempAnim"
                    ) { temp ->
                        Text(
                            text = temp,
                            fontSize = 54.sp,
                            fontWeight = FontWeight.Light,
                            color = TextPrimary,
                            letterSpacing = (-2).sp
                        )
                    }
                }

                // Weather Condition + Humidity Pills Group
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    // Descriptive Material 3 Condition Icon + Label Badge
                    WeatherConditionBadge(
                        weatherCode = weatherInfo?.weatherCode ?: 0,
                        isDay = weatherInfo?.isDay ?: true,
                        conditionDescription = conditionDisplay
                    )

                    // Humidity Badge
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x441E293B))
                            .border(1.dp, RainBlue.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Opacity,
                                contentDescription = "Humidity",
                                tint = RainBlue,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Humidity: $humidityDisplay",
                                color = TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Sub-metrics Bar: High/Low, Feels like, and Wind Speed/Direction
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (feelsLikeDisplay.isNotBlank()) {
                        Text(text = feelsLikeDisplay, color = TextSecondary, fontSize = 12.sp)
                    }
                    if (highLowDisplay.isNotBlank()) {
                        Text(text = "•", color = TextTertiary, fontSize = 12.sp)
                        Text(text = highLowDisplay, color = TextSecondary, fontSize = 12.sp)
                    }
                }

                // Wind Direction and Speed
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0x331E293B))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Air,
                        contentDescription = null,
                        tint = SkyCyan,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "$windSpeedDisplay $windDirCardinal",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Icon(
                        imageVector = Icons.Default.Navigation,
                        contentDescription = null,
                        tint = SkyCyan,
                        modifier = Modifier
                            .size(10.dp)
                            .rotate(weatherInfo?.windDirection?.toFloat() ?: 0f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Requirement 2: Sunrise & Sunset Solar Helper Display
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x401E293B))
                    .border(0.5.dp, Color(0x22CBD5E1), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Sunrise Time
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.WbSunny,
                            contentDescription = "Sunrise",
                            tint = SunAmber,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Rise: ${solarInfo.sunriseDisplay}",
                            color = TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Solar Event Countdown Pill
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0x40FBBF24))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = solarInfo.countdownDisplay,
                            color = SunAmber,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Sunset Time
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.WbTwilight,
                            contentDescription = "Sunset",
                            tint = Color(0xFFFB923C),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Set: ${solarInfo.sunsetDisplay}",
                            color = TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Footer: 3D Gesture Hint & Data Source
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.TouchApp,
                        contentDescription = null,
                        tint = SkyCyan.copy(alpha = 0.8f),
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "3D Wind FX • Drag to rotate",
                        color = SkyCyan.copy(alpha = 0.8f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                // Data Source Badge
                weatherInfo?.weatherSource?.let { source ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (weatherInfo.isOwmLive) Color(0x33F97316) else Color(0x221E293B))
                            .border(0.5.dp, if (weatherInfo.isOwmLive) Color(0x88F97316) else Color(0x15CBD5E1), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (weatherInfo.isOwmLive) "⚡ $source" else source,
                            color = if (weatherInfo.isOwmLive) Color(0xFFFFBA7A) else TextTertiary,
                            fontSize = 10.sp,
                            fontWeight = if (weatherInfo.isOwmLive) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}
