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
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CityLocation
import com.example.data.model.WeatherInfo
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SunAmber
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceGlass
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun WeatherHeroHeader(
    location: CityLocation,
    weatherInfo: WeatherInfo?,
    isCelsius: Boolean,
    showParticles: Boolean,
    onSearchClicked: () -> Unit,
    onToggleUnit: () -> Unit,
    onToggleParticles: () -> Unit,
    onRefreshClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tempDisplay = weatherInfo?.let {
        val t = if (isCelsius) it.temperature else (it.temperature * 9 / 5 + 32)
        "${t.toInt()}°"
    } ?: "--°"

    val feelsLikeDisplay = weatherInfo?.let {
        val f = if (isCelsius) it.feelsLike else (it.feelsLike * 9 / 5 + 32)
        "Feels like ${f.toInt()}°"
    } ?: "Loading..."

    val highLowDisplay = weatherInfo?.dailyForecast?.firstOrNull()?.let {
        val max = if (isCelsius) it.maxTemp else (it.maxTemp * 9 / 5 + 32)
        val min = if (isCelsius) it.minTemp else (it.minTemp * 9 / 5 + 32)
        "H: ${max.toInt()}°  L: ${min.toInt()}°"
    } ?: ""

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("weather_hero_header"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Location Selector Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // City Pill (tappable to open search)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(SurfaceGlass)
                    .border(1.dp, Color(0x33CBD5E1), RoundedCornerShape(24.dp))
                    .clickable(onClick = onSearchClicked)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .testTag("city_selector_pill")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = "Search location",
                        tint = SkyCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = location.name,
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "• ${location.country}",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search icon",
                        tint = TextTertiary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            // Quick Actions: Unit Toggle & Particle Toggle & Refresh
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                // Celsius / Fahrenheit Switcher
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(SurfaceGlass)
                        .border(1.dp, Color(0x33CBD5E1), CircleShape)
                        .clickable(onClick = onToggleUnit)
                        .testTag("temp_unit_toggle"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isCelsius) "°C" else "°F",
                        color = SunAmber,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Weather Particle Toggle
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (showParticles) SkyCyan.copy(alpha = 0.2f) else SurfaceGlass)
                        .border(
                            1.dp,
                            if (showParticles) SkyCyan.copy(alpha = 0.5f) else Color(0x33CBD5E1),
                            CircleShape
                        )
                        .clickable(onClick = onToggleParticles)
                        .testTag("particle_toggle"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Grain,
                        contentDescription = "Toggle weather particles",
                        tint = if (showParticles) SkyCyan else TextTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Refresh button
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(SurfaceGlass)
                        .border(1.dp, Color(0x33CBD5E1), CircleShape)
                        .clickable(onClick = onRefreshClicked)
                        .testTag("refresh_weather_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh weather",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Large Temperature and Condition
        AnimatedContent(
            targetState = tempDisplay,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "tempAnim"
        ) { targetTemp ->
            Text(
                text = targetTemp,
                fontSize = 72.sp,
                fontWeight = FontWeight.Light,
                color = TextPrimary,
                letterSpacing = (-2).sp
            )
        }

        // Condition Badge
        weatherInfo?.conditionDescription?.let { condition ->
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x331E293B))
                    .border(1.dp, Color(0x22CBD5E1), RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = condition,
                    color = SkyCyan,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // High / Low & Feels like
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = feelsLikeDisplay,
                color = TextSecondary,
                fontSize = 13.sp
            )
            if (highLowDisplay.isNotBlank()) {
                Text(
                    text = "•",
                    color = TextTertiary,
                    fontSize = 13.sp
                )
                Text(
                    text = highLowDisplay,
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            }
        }

        weatherInfo?.weatherSource?.let { source ->
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (weatherInfo.isOwmLive) Color(0x33F97316) else Color(0x221E293B))
                    .border(
                        0.5.dp,
                        if (weatherInfo.isOwmLive) Color(0x88F97316) else Color(0x22CBD5E1),
                        RoundedCornerShape(8.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = if (weatherInfo.isOwmLive) "⚡ $source" else source,
                    color = if (weatherInfo.isOwmLive) Color(0xFFFFBA7A) else TextTertiary,
                    fontSize = 11.sp,
                    fontWeight = if (weatherInfo.isOwmLive) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}
