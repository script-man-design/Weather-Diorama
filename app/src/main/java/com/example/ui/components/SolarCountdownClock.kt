package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SunAmber
import com.example.ui.theme.SunOrange
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.util.SolarTimeHelper
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Visual countdown clock showing the remaining time (HH:MM:SS) until the next
 * sunrise or sunset calculated from the active location's latitude & longitude.
 */
@Composable
fun SolarCountdownClock(
    latitude: Double,
    longitude: Double,
    timezoneOffsetSeconds: Int?,
    sunriseFallback: String?,
    sunsetFallback: String?,
    modifier: Modifier = Modifier,
    fixedNowMillis: Long? = null
) {
    var nowMillis by remember(fixedNowMillis) {
        mutableLongStateOf(fixedNowMillis ?: System.currentTimeMillis())
    }

    LaunchedEffect(latitude, longitude, timezoneOffsetSeconds, fixedNowMillis) {
        if (fixedNowMillis != null) {
            nowMillis = fixedNowMillis
        } else {
            while (true) {
                nowMillis = System.currentTimeMillis()
                delay(1000L)
            }
        }
    }

    val solarInfo = remember(
        latitude,
        longitude,
        nowMillis,
        timezoneOffsetSeconds,
        sunriseFallback,
        sunsetFallback
    ) {
        SolarTimeHelper.calculateSolarInfoForCoordinates(
            latitude = latitude,
            longitude = longitude,
            nowMillis = nowMillis,
            timezoneOffsetSeconds = timezoneOffsetSeconds,
            sunriseFallback = sunriseFallback,
            sunsetFallback = sunsetFallback
        )
    }

    val pulseTransition = rememberInfiniteTransition(label = "solarPulse")
    val glowPulse by pulseTransition.animateFloat(
        initialValue = 0.78f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowPulse"
    )

    val accentColor = if (solarInfo.isDay) SunAmber else SkyCyan
    val secondaryAccent = if (solarInfo.isDay) SunOrange else Color(0xFF818CF8)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(SurfaceCard.copy(alpha = 0.8f))
            .border(1.dp, accentColor.copy(alpha = 0.28f), RoundedCornerShape(20.dp))
            .padding(16.dp)
            .testTag("solar_countdown_clock"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header: Title & Coordinates Badge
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
                    imageVector = if (solarInfo.isDay) Icons.Default.WbSunny else Icons.Default.NightsStay,
                    contentDescription = solarInfo.nextEventLabel,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = "SOLAR HORIZON CLOCK",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp
                    )
                    Text(
                        text = "${solarInfo.nextEventLabel} at ${solarInfo.nextEventTimeDisplay}",
                        color = accentColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (solarInfo.coordinatesLabel.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x440F172A))
                        .border(0.5.dp, Color(0x33CBD5E1), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Public,
                        contentDescription = "Coordinates",
                        tint = SkyCyan,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = solarInfo.coordinatesLabel,
                        color = TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Visual Orbital Arc + Live HH:MM:SS Clock Overlay
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.verticalGradient(
                        colors = if (solarInfo.isDay) {
                            listOf(Color(0x33FBBF24), Color(0x220F172A))
                        } else {
                            listOf(Color(0x3338BDF8), Color(0x220F172A))
                        }
                    )
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
            ) {
                val horizonY = size.height - 16.dp.toPx()
                val centerX = size.width / 2f
                val maxRadiusX = (size.width / 2f) - 20.dp.toPx()
                val maxRadiusY = horizonY - 16.dp.toPx()
                val arcRadius = minOf(maxRadiusX, maxRadiusY).coerceAtLeast(48f)

                val arcTopLeft = Offset(centerX - arcRadius, horizonY - arcRadius)
                val arcSize = Size(arcRadius * 2f, arcRadius * 2f)

                // Horizon baseline
                drawLine(
                    color = Color(0x44CBD5E1),
                    start = Offset(12.dp.toPx(), horizonY),
                    end = Offset(size.width - 12.dp.toPx(), horizonY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                )

                // Subtle clock tick marks along the 180° arc
                for (tick in 0..12) {
                    val deg = 180.0 - tick * 15.0
                    val rad = Math.toRadians(deg)
                    val outerR = arcRadius + 4.dp.toPx()
                    val innerR = arcRadius - if (tick % 3 == 0) 5.dp.toPx() else 2.5.dp.toPx()
                    drawLine(
                        color = Color(0x33CBD5E1),
                        start = Offset(
                            centerX + (cos(rad) * innerR).toFloat(),
                            horizonY - (sin(rad) * innerR).toFloat()
                        ),
                        end = Offset(
                            centerX + (cos(rad) * outerR).toFloat(),
                            horizonY - (sin(rad) * outerR).toFloat()
                        ),
                        strokeWidth = if (tick % 3 == 0) 1.6.dp.toPx() else 1.dp.toPx()
                    )
                }

                // Full orbital track
                drawArc(
                    color = Color(0x28CBD5E1),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )

                // Elapsed cycle arc
                val clampedProgress = solarInfo.progressFraction.coerceIn(0.02f, 0.98f)
                drawArc(
                    brush = Brush.horizontalGradient(
                        colors = listOf(secondaryAccent, accentColor)
                    ),
                    startAngle = 180f,
                    sweepAngle = 180f * clampedProgress,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                )

                // Sun / Moon orb position along the semicircle
                val theta = PI * (1.0 - clampedProgress.toDouble())
                val orbX = centerX + (cos(theta) * arcRadius).toFloat()
                val orbY = horizonY - (sin(theta) * arcRadius).toFloat()
                val orbCenter = Offset(orbX, orbY)

                drawCircle(
                    color = accentColor.copy(alpha = 0.25f * glowPulse),
                    radius = 15.dp.toPx() * glowPulse,
                    center = orbCenter
                )
                drawCircle(
                    color = accentColor.copy(alpha = 0.5f),
                    radius = 9.dp.toPx(),
                    center = orbCenter
                )
                drawCircle(
                    color = Color.White,
                    radius = 5.dp.toPx(),
                    center = orbCenter
                )

                // Horizon endpoint markers
                drawCircle(
                    color = SunAmber.copy(alpha = 0.7f),
                    radius = 3.5.dp.toPx(),
                    center = Offset(centerX - arcRadius, horizonY)
                )
                drawCircle(
                    color = SunOrange.copy(alpha = 0.7f),
                    radius = 3.5.dp.toPx(),
                    center = Offset(centerX + arcRadius, horizonY)
                )
            }

            // Center Countdown Readout
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(bottom = 18.dp)
            ) {
                Text(
                    text = if (solarInfo.isDay) "TIME UNTIL SUNSET" else "TIME UNTIL SUNRISE",
                    color = TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.2.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = solarInfo.formattedClockCountdown,
                    style = TextStyle(
                        color = TextPrimary,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        fontFeatureSettings = "tnum"
                    ),
                    modifier = Modifier.testTag("solar_countdown_digits")
                )
            }
        }

        // Bottom Solar Summary Pills: Sunrise | Daylight | Sunset
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SolarMetricPill(
                icon = Icons.Default.WbSunny,
                label = "Sunrise",
                value = solarInfo.sunriseDisplay,
                tint = SunAmber,
                modifier = Modifier.weight(1f)
            )
            SolarMetricPill(
                icon = Icons.Default.Schedule,
                label = "Daylight",
                value = solarInfo.dayLengthDisplay,
                tint = SkyCyan,
                modifier = Modifier.weight(1f)
            )
            SolarMetricPill(
                icon = Icons.Default.WbTwilight,
                label = "Sunset",
                value = solarInfo.sunsetDisplay,
                tint = SunOrange,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SolarMetricPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x550F172A))
            .border(0.5.dp, Color(0x22CBD5E1), RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = label,
                color = TextTertiary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Text(
            text = value,
            color = TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
