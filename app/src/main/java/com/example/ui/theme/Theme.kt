package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = SkyCyan,
    onPrimary = DeepNight,
    primaryContainer = MidnightSlate,
    onPrimaryContainer = TextPrimary,
    secondary = SunAmber,
    onSecondary = DeepNight,
    secondaryContainer = MidnightSlate,
    onSecondaryContainer = TextPrimary,
    tertiary = MistTeal,
    onTertiary = DeepNight,
    background = DeepNight,
    onBackground = TextPrimary,
    surface = DarkNavy,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceCard,
    onSurfaceVariant = TextSecondary,
    error = ErrorRed,
    onError = Color.White
)

private val LightColorScheme = DarkColorScheme // Diorama weather visualizer looks best with deep atmospheric theme

@Composable
fun WeatherDioramaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography,
        content = content
    )
}
