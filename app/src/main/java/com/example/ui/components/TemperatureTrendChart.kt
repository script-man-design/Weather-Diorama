package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.HourlyItem
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SunAmber
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLabelComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.common.fill
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.core.cartesian.data.lineSeries
import com.patrykandpatrick.vico.core.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.core.common.shader.ShaderProvider
import kotlin.math.roundToInt

/**
 * 24-hour temperature trend line chart powered by Vico Compose M3.
 */
@Composable
fun TemperatureTrendChart(
    hourlyList: List<HourlyItem>,
    isCelsius: Boolean,
    modifier: Modifier = Modifier
) {
    val convertedPoints = remember(hourlyList, isCelsius) {
        hourlyList.map { item ->
            val t = if (isCelsius) item.temperature else (item.temperature * 9.0 / 5.0 + 32.0)
            t
        }
    }

    val minTemp = remember(convertedPoints) {
        convertedPoints.minOrNull()?.roundToInt()
    }
    val maxTemp = remember(convertedPoints) {
        convertedPoints.maxOrNull()?.roundToInt()
    }
    val unitSuffix = if (isCelsius) "°C" else "°F"

    val modelProducer = remember { CartesianChartModelProducer() }

    LaunchedEffect(convertedPoints) {
        if (convertedPoints.isNotEmpty()) {
            val seriesValues = if (convertedPoints.size == 1) {
                listOf(convertedPoints.first(), convertedPoints.first())
            } else {
                convertedPoints
            }
            modelProducer.runTransaction {
                lineSeries {
                    series(seriesValues)
                }
            }
        }
    }

    val bottomAxisFormatter = remember(hourlyList) {
        CartesianValueFormatter { _, value, _ ->
            hourlyList.getOrNull(value.toInt())?.displayHour ?: ""
        }
    }

    val startAxisFormatter = remember {
        CartesianValueFormatter { _, value, _ ->
            "${value.roundToInt()}°"
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(SurfaceCard.copy(alpha = 0.8f))
            .border(1.dp, SkyCyan.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
            .padding(16.dp)
            .testTag("temperature_trend_chart"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header with High / Low Summary Chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ShowChart,
                    contentDescription = "24-hour temperature trend",
                    tint = SkyCyan,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = "24-HOUR TEMPERATURE TREND",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp
                    )
                    Text(
                        text = "Live thermal curve ($unitSuffix)",
                        color = TextTertiary,
                        fontSize = 11.sp
                    )
                }
            }

            if (minTemp != null && maxTemp != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TrendStatChip(
                        label = "L $minTemp°",
                        color = SkyCyan
                    )
                    TrendStatChip(
                        label = "H $maxTemp°",
                        color = SunAmber
                    )
                }
            }
        }

        if (convertedPoints.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Awaiting 24h temperature points...",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }
        } else {
            val axisLabel = rememberAxisLabelComponent(
                color = TextSecondary,
                textSize = 10.sp
            )

            val chart = rememberCartesianChart(
                rememberLineCartesianLayer(
                    lineProvider = LineCartesianLayer.LineProvider.series(
                        LineCartesianLayer.rememberLine(
                            fill = LineCartesianLayer.LineFill.single(fill(SkyCyan)),
                            areaFill = LineCartesianLayer.AreaFill.single(
                                fill(
                                    ShaderProvider.verticalGradient(
                                        intArrayOf(
                                            android.graphics.Color.argb(120, 56, 189, 248),
                                            android.graphics.Color.argb(12, 56, 189, 248)
                                        )
                                    )
                                )
                            ),
                            pointConnector = LineCartesianLayer.PointConnector.cubic(curvature = 0.45f)
                        )
                    )
                ),
                startAxis = VerticalAxis.rememberStart(
                    label = axisLabel,
                    valueFormatter = startAxisFormatter
                ),
                bottomAxis = HorizontalAxis.rememberBottom(
                    label = axisLabel,
                    valueFormatter = bottomAxisFormatter
                )
            )

            CartesianChartHost(
                chart = chart,
                modelProducer = modelProducer,
                scrollState = rememberVicoScrollState(scrollEnabled = false),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
            )
        }
    }
}

@Composable
private fun TrendStatChip(
    label: String,
    color: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.16f))
            .border(0.5.dp, color.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
