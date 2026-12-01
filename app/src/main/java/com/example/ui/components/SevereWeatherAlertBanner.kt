package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Storm
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AlertSeverity
import com.example.data.model.SevereWeatherAlert
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SunAmber
import com.example.ui.theme.SunOrange
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Real-time notification banner for displaying severe weather alerts fetched
 * from the OpenWeatherMap API. Supports multi-alert cycling, live pulsing beacon,
 * expandable official advisory text, manual alert re-sync, and dismissal.
 */
@Composable
fun SevereWeatherAlertBanner(
    alerts: List<SevereWeatherAlert>,
    isRefreshing: Boolean,
    onRefreshAlerts: () -> Unit,
    onDismissAlert: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeIndex by remember(alerts.size) { mutableIntStateOf(0) }
    var isExpanded by remember { mutableStateOf(false) }

    val safeIndex = if (alerts.isNotEmpty()) activeIndex.coerceIn(0, alerts.lastIndex) else 0
    val currentAlert = alerts.getOrNull(safeIndex)

    AnimatedVisibility(
        visible = currentAlert != null,
        enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier
    ) {
        if (currentAlert != null) {
            val palette = alertPaletteFor(currentAlert.severity)

            val pulseTransition = rememberInfiniteTransition(label = "alertBeacon")
            val beaconAlpha by pulseTransition.animateFloat(
                initialValue = 0.35f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "beaconAlpha"
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(palette.containerStart, palette.containerEnd)
                        )
                    )
                    .border(1.2.dp, palette.accent.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                    .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
                    .clickable { isExpanded = !isExpanded }
                    .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 12.dp)
                    .testTag("severe_weather_alert_banner")
            ) {
                // Top Live Status Strip + Action Icons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        // Pulsing live beacon
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(palette.accent.copy(alpha = beaconAlpha))
                        )

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.accent.copy(alpha = 0.22f))
                                .border(0.5.dp, palette.accent.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = palette.badgeLabel,
                                color = palette.accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp
                            )
                        }

                        if (alerts.size > 1) {
                            Text(
                                text = "${safeIndex + 1}/${alerts.size} Active",
                                color = TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (alerts.size > 1) {
                            IconButton(
                                onClick = { activeIndex = (safeIndex + 1) % alerts.size },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("alert_banner_next_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.NavigateNext,
                                    contentDescription = "Next severe weather alert",
                                    tint = palette.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = onRefreshAlerts,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("alert_banner_refresh_button")
                        ) {
                            if (isRefreshing) {
                                CircularProgressIndicator(
                                    color = palette.accent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Refresh severe weather alerts",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = { isExpanded = !isExpanded },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("alert_banner_expand_button")
                        ) {
                            Icon(
                                imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (isExpanded) "Collapse alert details" else "Expand alert details",
                                tint = TextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(
                            onClick = { onDismissAlert(currentAlert.id) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("alert_banner_dismiss_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss alert notification",
                                tint = TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Alert Headline + Issuer + Time Window
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.accent.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = palette.icon,
                            contentDescription = currentAlert.event,
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = currentAlert.event,
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("alert_banner_title")
                        )
                        Text(
                            text = "${currentAlert.senderName} • ${currentAlert.timeWindowDisplay}",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            maxLines = if (isExpanded) 3 else 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Description Preview / Full Official Text
                Text(
                    text = currentAlert.description,
                    color = TextPrimary.copy(alpha = 0.9f),
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    maxLines = if (isExpanded) 12 else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .testTag("alert_banner_description")
                )

                if (currentAlert.tags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        currentAlert.tags.forEach { tag ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0x330F172A))
                                    .border(0.5.dp, palette.accent.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = tag,
                                    color = palette.accent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class AlertBannerPalette(
    val accent: Color,
    val containerStart: Color,
    val containerEnd: Color,
    val badgeLabel: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

private fun alertPaletteFor(severity: AlertSeverity): AlertBannerPalette {
    return when (severity) {
        AlertSeverity.EXTREME -> AlertBannerPalette(
            accent = ErrorRed,
            containerStart = Color(0xE63D0C14),
            containerEnd = Color(0xD9240B14),
            badgeLabel = "EXTREME ALERT",
            icon = Icons.Default.ReportProblem
        )
        AlertSeverity.WARNING -> AlertBannerPalette(
            accent = SunOrange,
            containerStart = Color(0xE6381A09),
            containerEnd = Color(0xD91E1418),
            badgeLabel = "SEVERE WARNING",
            icon = Icons.Default.Warning
        )
        AlertSeverity.WATCH -> AlertBannerPalette(
            accent = SunAmber,
            containerStart = Color(0xE62E2208),
            containerEnd = Color(0xD9181B29),
            badgeLabel = "WEATHER WATCH",
            icon = Icons.Default.Storm
        )
        AlertSeverity.ADVISORY -> AlertBannerPalette(
            accent = SkyCyan,
            containerStart = Color(0xE60D2438),
            containerEnd = Color(0xD9131B2B),
            badgeLabel = "OWM ADVISORY",
            icon = Icons.Default.Warning
        )
    }
}
