package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.MistTeal
import com.example.ui.theme.RainBlue
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SnowWhite
import com.example.ui.theme.StormPurple
import com.example.ui.theme.SunAmber
import com.example.ui.theme.SunOrange
import com.example.ui.theme.TextSecondary

data class WeatherIconSpec(
    val icon: ImageVector,
    val tint: Color,
    val haloColor: Color,
    val contentDescription: String,
    val categoryLabel: String
)

/**
 * Maps unified WMO weather codes (and optional textual condition hints) to
 * descriptive Material 3 rounded icons, semantic colors, and accessibility labels.
 */
fun resolveWeatherIconSpec(
    weatherCode: Int,
    isDay: Boolean = true,
    conditionDescription: String? = null
): WeatherIconSpec {
    val normalizedDesc = conditionDescription?.trim().orEmpty()
    val baseSpec = when (weatherCode) {
        0, 1 -> if (isDay) {
            WeatherIconSpec(
                icon = Icons.Rounded.WbSunny,
                tint = SunAmber,
                haloColor = SunOrange,
                contentDescription = "Sunny and clear weather",
                categoryLabel = "Sunny"
            )
        } else {
            WeatherIconSpec(
                icon = Icons.Rounded.NightsStay,
                tint = SkyCyan,
                haloColor = Color(0xFF6366F1),
                contentDescription = "Clear night sky",
                categoryLabel = "Clear Night"
            )
        }

        2 -> if (isDay) {
            WeatherIconSpec(
                icon = Icons.Rounded.WbCloudy,
                tint = SunAmber,
                haloColor = SkyCyan,
                contentDescription = "Partly cloudy sky",
                categoryLabel = "Partly Cloudy"
            )
        } else {
            WeatherIconSpec(
                icon = Icons.Rounded.Cloud,
                tint = TextSecondary,
                haloColor = SkyCyan,
                contentDescription = "Partly cloudy night",
                categoryLabel = "Cloudy Night"
            )
        }

        3 -> WeatherIconSpec(
            icon = Icons.Rounded.Cloud,
            tint = Color(0xFFCBD5E1),
            haloColor = TextSecondary,
            contentDescription = "Overcast clouds",
            categoryLabel = "Cloudy"
        )

        45, 48 -> WeatherIconSpec(
            icon = Icons.Rounded.FilterDrama,
            tint = MistTeal,
            haloColor = MistTeal,
            contentDescription = "Fog and mist",
            categoryLabel = "Foggy"
        )

        51, 53, 55, 56, 57 -> WeatherIconSpec(
            icon = Icons.Rounded.Grain,
            tint = SkyCyan,
            haloColor = RainBlue,
            contentDescription = "Light drizzle",
            categoryLabel = "Drizzle"
        )

        61, 63, 65, 66, 67, 80, 81, 82 -> WeatherIconSpec(
            icon = Icons.Rounded.WaterDrop,
            tint = RainBlue,
            haloColor = SkyCyan,
            contentDescription = "Rainy weather",
            categoryLabel = "Rainy"
        )

        71, 73, 75, 77, 85, 86 -> WeatherIconSpec(
            icon = Icons.Rounded.AcUnit,
            tint = SnowWhite,
            haloColor = SkyCyan,
            contentDescription = "Snowfall",
            categoryLabel = "Snowy"
        )

        95, 96, 99 -> WeatherIconSpec(
            icon = Icons.Rounded.Thunderstorm,
            tint = StormPurple,
            haloColor = StormPurple,
            contentDescription = "Thunderstorm",
            categoryLabel = "Stormy"
        )

        else -> {
            val lower = normalizedDesc.lowercase()
            when {
                "thunder" in lower || "storm" in lower -> WeatherIconSpec(
                    icon = Icons.Rounded.Thunderstorm,
                    tint = StormPurple,
                    haloColor = StormPurple,
                    contentDescription = "Thunderstorm",
                    categoryLabel = "Stormy"
                )
                "snow" in lower || "blizzard" in lower || "sleet" in lower -> WeatherIconSpec(
                    icon = Icons.Rounded.AcUnit,
                    tint = SnowWhite,
                    haloColor = SkyCyan,
                    contentDescription = "Snowfall",
                    categoryLabel = "Snowy"
                )
                "rain" in lower || "shower" in lower -> WeatherIconSpec(
                    icon = Icons.Rounded.WaterDrop,
                    tint = RainBlue,
                    haloColor = SkyCyan,
                    contentDescription = "Rainy weather",
                    categoryLabel = "Rainy"
                )
                "drizzle" in lower -> WeatherIconSpec(
                    icon = Icons.Rounded.Grain,
                    tint = SkyCyan,
                    haloColor = RainBlue,
                    contentDescription = "Light drizzle",
                    categoryLabel = "Drizzle"
                )
                "fog" in lower || "mist" in lower || "haze" in lower -> WeatherIconSpec(
                    icon = Icons.Rounded.FilterDrama,
                    tint = MistTeal,
                    haloColor = MistTeal,
                    contentDescription = "Fog and mist",
                    categoryLabel = "Foggy"
                )
                "cloud" in lower || "overcast" in lower -> WeatherIconSpec(
                    icon = Icons.Rounded.Cloud,
                    tint = Color(0xFFCBD5E1),
                    haloColor = TextSecondary,
                    contentDescription = "Cloudy weather",
                    categoryLabel = "Cloudy"
                )
                !isDay -> WeatherIconSpec(
                    icon = Icons.Rounded.NightsStay,
                    tint = SkyCyan,
                    haloColor = Color(0xFF6366F1),
                    contentDescription = "Clear night sky",
                    categoryLabel = "Clear Night"
                )
                else -> WeatherIconSpec(
                    icon = Icons.Rounded.WbSunny,
                    tint = SunAmber,
                    haloColor = SunOrange,
                    contentDescription = "Sunny weather",
                    categoryLabel = "Sunny"
                )
            }
        }
    }

    return if (normalizedDesc.isNotBlank() && normalizedDesc != "Loading weather...") {
        baseSpec.copy(contentDescription = normalizedDesc)
    } else {
        baseSpec
    }
}

/**
 * Displays a descriptive Material 3 weather icon with an optional glowing halo backdrop.
 */
@Composable
fun WeatherConditionIcon(
    weatherCode: Int,
    isDay: Boolean,
    conditionDescription: String,
    modifier: Modifier = Modifier,
    iconSize: Dp = 24.dp,
    showGlowBackdrop: Boolean = true,
    animatePulse: Boolean = true
) {
    val spec = resolveWeatherIconSpec(weatherCode, isDay, conditionDescription)

    val pulseScale = if (animatePulse && showGlowBackdrop) {
        val transition = rememberInfiniteTransition(label = "weatherIconPulse")
        val scale by transition.animateFloat(
            initialValue = 0.96f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulseScale"
        )
        scale
    } else {
        1f
    }

    Box(
        modifier = modifier
            .then(
                if (showGlowBackdrop) {
                    Modifier
                        .size(iconSize + 14.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    spec.tint.copy(alpha = 0.28f),
                                    spec.haloColor.copy(alpha = 0.08f),
                                    Color.Transparent
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            color = spec.tint.copy(alpha = 0.35f),
                            shape = CircleShape
                        )
                } else {
                    Modifier.size(iconSize)
                }
            )
            .testTag("weather_condition_icon"),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = spec.icon,
            contentDescription = spec.contentDescription,
            tint = spec.tint,
            modifier = Modifier
                .size(iconSize)
                .scale(pulseScale)
        )
    }
}

/**
 * Displays a Material 3 weather condition pill pairing the descriptive weather icon
 * with the live condition text label.
 */
@Composable
fun WeatherConditionBadge(
    weatherCode: Int,
    isDay: Boolean,
    conditionDescription: String,
    modifier: Modifier = Modifier
) {
    val spec = resolveWeatherIconSpec(weatherCode, isDay, conditionDescription)
    val label = conditionDescription.ifBlank { spec.categoryLabel }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x551E293B))
            .border(1.dp, spec.tint.copy(alpha = 0.42f), RoundedCornerShape(10.dp))
            .padding(horizontal = 9.dp, vertical = 4.dp)
            .testTag("weather_condition_badge")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            WeatherConditionIcon(
                weatherCode = weatherCode,
                isDay = isDay,
                conditionDescription = label,
                iconSize = 15.dp,
                showGlowBackdrop = false,
                animatePulse = false
            )
            Text(
                text = label,
                color = spec.tint,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
