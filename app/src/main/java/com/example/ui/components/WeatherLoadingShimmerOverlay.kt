package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.TextPrimary

/**
 * Reusable animated linear shimmer brush for skeleton placeholders while fetching
 * location coordinates or live weather data.
 */
@Composable
fun rememberShimmerBrush(
    highlightColor: Color = SkyCyan
): Brush {
    val transition = rememberInfiniteTransition(label = "weatherShimmer")
    val translateAnim by transition.animateFloat(
        initialValue = -350f,
        targetValue = 1150f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerOffset"
    )

    val base = Color(0xFF1E293B).copy(alpha = 0.72f)
    val mid = highlightColor.copy(alpha = 0.24f)
    val peak = Color(0xFF7DD3FC).copy(alpha = 0.34f)

    return Brush.linearGradient(
        colors = listOf(base, mid, peak, mid, base),
        start = Offset(x = translateAnim, y = translateAnim * 0.45f),
        end = Offset(x = translateAnim + 360f, y = translateAnim * 0.45f + 220f)
    )
}

/**
 * Translucent shimmer loading overlay rendered over the 3D diorama stage while
 * GPS coordinates, city search results, or live weather telemetry are being fetched.
 */
@Composable
fun DioramaShimmerOverlay(
    isLocating: Boolean,
    isFetchingWeather: Boolean,
    isSearching: Boolean,
    modifier: Modifier = Modifier
) {
    val isLoading = isLocating || isFetchingWeather || isSearching
    val statusText = when {
        isLocating -> "Acquiring GPS location..."
        isSearching -> "Searching location..."
        else -> "Fetching live weather data..."
    }
    val statusIcon = when {
        isLocating -> Icons.Rounded.MyLocation
        isSearching -> Icons.Rounded.Search
        else -> Icons.Rounded.CloudSync
    }

    AnimatedVisibility(
        visible = isLoading,
        enter = fadeIn(animationSpec = tween(200)),
        exit = fadeOut(animationSpec = tween(260)),
        modifier = modifier
    ) {
        val shimmerBrush = rememberShimmerBrush()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x99090E17))
                .padding(10.dp)
                .testTag("weather_loading_shimmer_overlay")
        ) {
            // Top Status Pill indicating active GPS / Weather fetch phase
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xDD0F172A),
                border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.55f)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = statusText,
                        tint = SkyCyan,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = statusText,
                        color = TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag("weather_shimmer_status_text")
                    )
                    CircularProgressIndicator(
                        color = SkyCyan,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            // Bottom Shimmer Skeleton mirroring the transparent HUD overlay
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xB80F172A))
                    .border(1.dp, SkyCyan.copy(alpha = 0.30f), RoundedCornerShape(24.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header row placeholder (City + Switchers)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .width(136.dp)
                            .height(18.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(shimmerBrush)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(3) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(shimmerBrush)
                            )
                        }
                    }
                }

                // Temperature + Condition/Humidity Pills placeholder
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(shimmerBrush)
                        )
                        Box(
                            modifier = Modifier
                                .width(84.dp)
                                .height(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(shimmerBrush)
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(110.dp)
                                .height(22.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(shimmerBrush)
                        )
                        Box(
                            modifier = Modifier
                                .width(92.dp)
                                .height(20.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(shimmerBrush)
                        )
                    }
                }

                // Sub-metrics bar placeholder
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(shimmerBrush)
                )

                // Solar bar placeholder
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(shimmerBrush)
                )
            }
        }
    }
}

/**
 * Multi-card shimmer skeleton shown below the 3D stage on initial load before
 * weather telemetry arrives, replacing a plain spinner.
 */
@Composable
fun WeatherSectionShimmerSkeleton(
    visible: Boolean,
    isLocating: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(200)),
        exit = fadeOut(animationSpec = tween(240)),
        modifier = modifier
    ) {
        val shimmerBrush = rememberShimmerBrush()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("weather_section_shimmer_skeleton"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card 1: Solar / Ambient Skeleton
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(SurfaceCard.copy(alpha = 0.72f))
                    .border(1.dp, Color(0x22CBD5E1), RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(160.dp)
                            .height(14.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(shimmerBrush)
                    )
                    Text(
                        text = if (isLocating) "LOCATING..." else "SYNCING...",
                        color = SkyCyan.copy(alpha = 0.85f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(shimmerBrush)
                )
            }

            // Card 2: 24-Hour Temperature Chart Skeleton
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(SurfaceCard.copy(alpha = 0.72f))
                    .border(1.dp, Color(0x22CBD5E1), RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(180.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(shimmerBrush)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(shimmerBrush)
                )
            }
        }
    }
}
