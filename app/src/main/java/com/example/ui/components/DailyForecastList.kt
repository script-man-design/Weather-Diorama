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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.data.model.DailyItem
import com.example.ui.theme.RainBlue
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SunAmber
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun DailyForecastList(
    dailyList: List<DailyItem>,
    isCelsius: Boolean,
    modifier: Modifier = Modifier
) {
    val globalMin = dailyList.minOfOrNull { it.minTemp } ?: 0.0
    val globalMax = dailyList.maxOfOrNull { it.maxTemp } ?: 30.0
    val range = (globalMax - globalMin).coerceAtLeast(1.0)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("daily_forecast_list")
    ) {
        Text(
            text = "7-DAY OUTLOOK",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = TextSecondary,
            letterSpacing = 1.2.sp,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(SurfaceCard.copy(alpha = 0.65f))
                .border(1.dp, Color(0x22CBD5E1), RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            dailyList.forEachIndexed { index, item ->
                val minT = if (isCelsius) item.minTemp else (item.minTemp * 9 / 5 + 32)
                val maxT = if (isCelsius) item.maxTemp else (item.maxTemp * 9 / 5 + 32)
                val isToday = index == 0

                val icon = getWeatherIcon(item.weatherCode)
                val iconTint = getWeatherIconColor(item.weatherCode)

                // Relative fraction for min and max on the bar
                val startFraction = ((item.minTemp - globalMin) / range).coerceIn(0.0, 0.8).toFloat()
                val endFraction = ((item.maxTemp - globalMin) / range).coerceIn(startFraction.toDouble() + 0.1, 1.0).toFloat()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Day of week
                    Text(
                        text = item.displayDay,
                        color = if (isToday) SkyCyan else TextPrimary,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 14.sp,
                        modifier = Modifier.width(60.dp)
                    )

                    // Weather Icon
                    Icon(
                        imageVector = icon,
                        contentDescription = item.conditionDescription,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    // Min Temp
                    Text(
                        text = "${minT.toInt()}°",
                        color = TextSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.width(32.dp)
                    )

                    // Temperature gradient bar
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0x33CBD5E1))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(endFraction)
                                .height(6.dp)
                                .padding(start = (startFraction * 120).dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(RainBlue, SkyCyan, SunAmber)
                                    )
                                )
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    // Max Temp
                    Text(
                        text = "${maxT.toInt()}°",
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        modifier = Modifier.width(32.dp)
                    )
                }

                if (index < dailyList.size - 1) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(0.5.dp)
                            .background(Color(0x15CBD5E1))
                    )
                }
            }
        }
    }
}
