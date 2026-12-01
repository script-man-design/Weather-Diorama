package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.FilterDrama
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.HourlyItem
import com.example.data.repository.WeatherRepository
import com.example.ui.theme.RainBlue
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SnowWhite
import com.example.ui.theme.StormPurple
import com.example.ui.theme.SunAmber
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun HourlyForecastBar(
    hourlyList: List<HourlyItem>,
    isCelsius: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("hourly_forecast_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "24-HOUR FORECAST",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = TextSecondary,
                letterSpacing = 1.2.sp
            )
            Text(
                text = "Next 24h",
                fontSize = 11.sp,
                color = SkyCyan
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp)
        ) {
            itemsIndexed(hourlyList) { index, item ->
                val temp = if (isCelsius) item.temperature else (item.temperature * 9 / 5 + 32)
                val isNow = index == 0
                val icon = getWeatherIcon(item.weatherCode)
                val iconTint = getWeatherIconColor(item.weatherCode)

                Box(
                    modifier = Modifier
                        .width(68.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isNow) SkyCyan.copy(alpha = 0.15f) else SurfaceCard.copy(alpha = 0.6f))
                        .border(
                            1.dp,
                            if (isNow) SkyCyan.copy(alpha = 0.5f) else Color(0x22CBD5E1),
                            RoundedCornerShape(16.dp)
                        )
                        .padding(vertical = 12.dp, horizontal = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.displayHour,
                            color = if (isNow) SkyCyan else TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (isNow) FontWeight.Bold else FontWeight.Normal
                        )

                        Icon(
                            imageVector = icon,
                            contentDescription = item.conditionDescription,
                            tint = iconTint,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )

                        Text(
                            text = "${temp.toInt()}°",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )

                        if (item.precipitationProb > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WaterDrop,
                                    contentDescription = null,
                                    tint = RainBlue,
                                    modifier = Modifier.height(10.dp)
                                )
                                Text(
                                    text = "${item.precipitationProb}%",
                                    color = RainBlue,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    }
                }
            }
        }
    }
}

fun getWeatherIcon(code: Int): ImageVector = resolveWeatherIconSpec(code).icon

fun getWeatherIconColor(code: Int): Color = resolveWeatherIconSpec(code).tint
