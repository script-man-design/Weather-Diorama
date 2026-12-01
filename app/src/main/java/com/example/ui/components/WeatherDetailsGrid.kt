package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.WeatherInfo
import com.example.ui.theme.MistTeal
import com.example.ui.theme.RainBlue
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SunAmber
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun WeatherDetailsGrid(
    weatherInfo: WeatherInfo,
    isCelsius: Boolean,
    modifier: Modifier = Modifier
) {
    val windSpeedDisplay = if (isCelsius) {
        "${weatherInfo.windSpeed.toInt()} km/h"
    } else {
        "${(weatherInfo.windSpeed * 0.621371).toInt()} mph"
    }

    val windDirectionCompass = getWindCardinal(weatherInfo.windDirection)

    val uvLevel = when {
        weatherInfo.uvIndex < 3.0 -> "Low"
        weatherInfo.uvIndex < 6.0 -> "Moderate"
        weatherInfo.uvIndex < 8.0 -> "High"
        weatherInfo.uvIndex < 11.0 -> "Very High"
        else -> "Extreme"
    }

    val humidityComfort = when {
        weatherInfo.humidity < 30 -> "Dry air"
        weatherInfo.humidity <= 60 -> "Comfortable"
        weatherInfo.humidity <= 80 -> "Humid"
        else -> "Very humid"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("weather_details_grid")
    ) {
        Text(
            text = "ATMOSPHERIC CONDITIONS",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = TextSecondary,
            letterSpacing = 1.2.sp,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Wind Card
            DetailMetricCard(
                modifier = Modifier.weight(1f),
                title = "WIND",
                icon = Icons.Default.Air,
                iconTint = SkyCyan,
                value = windSpeedDisplay,
                subtitle = "From $windDirectionCompass",
                extraContent = {
                    Icon(
                        imageVector = Icons.Default.Navigation,
                        contentDescription = null,
                        tint = SkyCyan,
                        modifier = Modifier
                            .size(16.dp)
                            .rotate(weatherInfo.windDirection.toFloat())
                    )
                }
            )

            // Humidity Card
            DetailMetricCard(
                modifier = Modifier.weight(1f),
                title = "HUMIDITY",
                icon = Icons.Default.Speed,
                iconTint = RainBlue,
                value = "${weatherInfo.humidity}%",
                subtitle = humidityComfort
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // UV Index Card
            DetailMetricCard(
                modifier = Modifier.weight(1f),
                title = "UV INDEX",
                icon = Icons.Default.WbSunny,
                iconTint = SunAmber,
                value = String.format("%.1f", weatherInfo.uvIndex),
                subtitle = "$uvLevel level"
            )

            // Pressure Card
            DetailMetricCard(
                modifier = Modifier.weight(1f),
                title = "PRESSURE",
                icon = Icons.Default.Compress,
                iconTint = MistTeal,
                value = "${weatherInfo.pressure.toInt()} hPa",
                subtitle = if (weatherInfo.pressure > 1013) "High barometric" else "Normal barometric"
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Sunrise & Sunset Card
            DetailMetricCard(
                modifier = Modifier.weight(1f),
                title = "SUNSET",
                icon = Icons.Default.WbTwilight,
                iconTint = SunAmber,
                value = weatherInfo.sunset,
                subtitle = "Sunrise: ${weatherInfo.sunrise}"
            )

            // Cloud Cover Card
            DetailMetricCard(
                modifier = Modifier.weight(1f),
                title = "CLOUD COVER",
                icon = Icons.Default.Cloud,
                iconTint = Color(0xFF94A3B8),
                value = "${weatherInfo.cloudCover}%",
                subtitle = if (weatherInfo.cloudCover > 50) "Cloudy skies" else "Clear sky view"
            )
        }
    }
}

@Composable
fun DetailMetricCard(
    title: String,
    icon: ImageVector,
    iconTint: Color,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    extraContent: (@Composable () -> Unit)? = null
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceCard.copy(alpha = 0.65f))
            .border(1.dp, Color(0x22CBD5E1), RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = title,
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                }
                extraContent?.invoke()
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = value,
                color = TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = subtitle,
                color = TextTertiary,
                fontSize = 12.sp
            )
        }
    }
}

fun getWindCardinal(deg: Double): String {
    val directions = listOf("N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW")
    val index = (((deg + 11.25) % 360) / 22.5).toInt()
    return directions.getOrElse(index) { "N" }
}
