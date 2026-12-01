package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.repository.WeatherRepository
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun DioramaBackground(
    bitmap: Bitmap?,
    drawableRes: Int?,
    weatherCode: Int,
    isDay: Boolean,
    windSpeed: Double,
    showParticles: Boolean,
    modifier: Modifier = Modifier
) {
    // Interactive 3D tilt gesture state
    var tiltX by remember { mutableFloatStateOf(0f) }
    var tiltY by remember { mutableFloatStateOf(0f) }

    val category = WeatherRepository.getWeatherCategory(weatherCode)

    // Ambient lighting gradient based on weather and time of day
    val ambientGradient = remember(category, isDay) {
        when {
            !isDay -> Brush.verticalGradient(
                colors = listOf(
                    Color(0x33090D16),
                    Color(0x660B1220),
                    Color(0xDD0D131F)
                )
            )
            category == "rain" -> Brush.verticalGradient(
                colors = listOf(
                    Color(0x221E3A8A),
                    Color(0x551E293B),
                    Color(0xDD0F172A)
                )
            )
            category == "thunderstorm" -> Brush.verticalGradient(
                colors = listOf(
                    Color(0x33581C87),
                    Color(0x661E1B4B),
                    Color(0xEE090D16)
                )
            )
            category == "snow" -> Brush.verticalGradient(
                colors = listOf(
                    Color(0x2238BDF8),
                    Color(0x44CBD5E1),
                    Color(0xDD0F172A)
                )
            )
            category == "fog" -> Brush.verticalGradient(
                colors = listOf(
                    Color(0x4494A3B8),
                    Color(0x66475569),
                    Color(0xDD0F172A)
                )
            )
            else -> Brush.verticalGradient(
                colors = listOf(
                    Color(0x15F59E0B),
                    Color(0x330284C7),
                    Color(0xD90D131F)
                )
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("diorama_background_container")
            .pointerInput(Unit) {
                detectDragGestures(
                    onDrag = { change, dragAmount ->
                        change.consume()
                        tiltX = (tiltX + dragAmount.x * 0.08f).coerceIn(-30f, 30f)
                        tiltY = (tiltY + dragAmount.y * 0.08f).coerceIn(-30f, 30f)
                    },
                    onDragEnd = {
                        // Soft spring return
                        tiltX = 0f
                        tiltY = 0f
                    }
                )
            }
    ) {
        // Diorama Image Layer with subtle tilt translation
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(tiltX.roundToInt(), tiltY.roundToInt()) }
                .scale(1.05f)
        ) {
            when {
                bitmap != null -> {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Gemini 3D Miniature Diorama",
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("gemini_diorama_image"),
                        contentScale = ContentScale.Crop
                    )
                }
                drawableRes != null -> {
                    Image(
                        painter = painterResource(id = drawableRes),
                        contentDescription = "Miniature Diorama",
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("preset_diorama_image"),
                        contentScale = ContentScale.Crop
                    )
                }
                else -> {
                    // Modern deep atmospheric placeholder gradient
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(Color(0xFF1E293B), Color(0xFF0F172A), Color(0xFF020617))
                                )
                            )
                    )
                }
            }
        }

        // Atmosphere Vignette / Tint Layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ambientGradient)
        )

        // Weather Particle Layer
        AnimatedVisibility(
            visible = showParticles,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            WeatherParticleCanvas(
                category = category,
                windSpeed = windSpeed,
                isDay = isDay,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Bottom Scrim to guarantee legibility of controls & forecast cards
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.45f to Color(0x660D131F),
                        0.75f to Color(0xDD0D131F),
                        1.0f to Color(0xFF0D131F)
                    )
                )
        )
    }
}

@Composable
fun WeatherParticleCanvas(
    category: String,
    windSpeed: Double,
    isDay: Boolean,
    modifier: Modifier = Modifier
) {
    var elapsedSeconds by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(category) {
        var lastFrameMs = -1L
        while (true) {
            withInfiniteAnimationFrameMillis { frameMs ->
                if (lastFrameMs >= 0L) {
                    val dt = ((frameMs - lastFrameMs).coerceIn(0L, 64L)) / 1000f
                    elapsedSeconds += dt
                }
                lastFrameMs = frameMs
            }
        }
    }

    // Pre-seed pseudo-random particles
    val particleCount = when (category) {
        "rain" -> 60
        "snow" -> 42
        "thunderstorm" -> 75
        "clear" -> 18
        "fog" -> 10
        else -> 22
    }

    val seeds = remember(category, particleCount) {
        List(particleCount) {
            ParticleSeed(
                xNorm = Random.nextFloat(),
                yNorm = Random.nextFloat(),
                speed = 0.5f + Random.nextFloat() * 0.9f,
                size = 1f + Random.nextFloat() * 3.0f,
                alpha = 0.15f + Random.nextFloat() * 0.45f,
                phase = Random.nextFloat() * 6.28f
            )
        }
    }

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val windDrift = (windSpeed * 0.12f).toFloat()

        when (category) {
            "rain", "thunderstorm" -> {
                val rainColor = Color(0x6693C5FD)
                seeds.forEach { seed ->
                    val y = wrapUnit(seed.yNorm + elapsedSeconds * seed.speed * 0.85f) * height
                    val x = wrapUnit(seed.xNorm + (y / height) * windDrift * 0.08f) * width
                    val streakLen = seed.size * 8f

                    drawLine(
                        color = rainColor.copy(alpha = seed.alpha),
                        start = Offset(x, y),
                        end = Offset(x + windDrift * 1.8f, y + streakLen),
                        strokeWidth = (seed.size * 0.7f)
                    )
                }
            }
            "snow" -> {
                val snowColor = Color(0xAAF1F5F9)
                seeds.forEach { seed ->
                    val y = wrapUnit(seed.yNorm + elapsedSeconds * seed.speed * 0.18f) * height
                    val wobble = sin(elapsedSeconds * 1.5f + seed.phase) * 10f
                    val x = ((seed.xNorm * width + wobble + windDrift * 10f) % width + width) % width

                    drawCircle(
                        color = snowColor.copy(alpha = seed.alpha),
                        radius = seed.size * 1.35f,
                        center = Offset(x, y)
                    )
                }
            }
            "clear" -> {
                val moteColor = if (isDay) Color(0x77FDE68A) else Color(0x55BAE6FD)
                seeds.forEach { seed ->
                    val y = wrapUnit(seed.yNorm - elapsedSeconds * seed.speed * 0.06f) * height
                    val x = ((seed.xNorm * width + cos(elapsedSeconds * 0.9f + seed.phase) * 12f) % width + width) % width

                    drawCircle(
                        color = moteColor.copy(alpha = seed.alpha * 0.55f),
                        radius = seed.size * 1.15f,
                        center = Offset(x, y)
                    )
                }
            }
            "fog", "cloudy" -> {
                val mistColor = Color(0x1AE2E8F0)
                seeds.take(8).forEachIndexed { i, seed ->
                    val y = (i.toFloat() / 8f) * height * 0.6f + height * 0.1f
                    val x = wrapUnit(seed.xNorm + elapsedSeconds * 0.03f * seed.speed) * width

                    drawCircle(
                        color = mistColor,
                        radius = 75f + seed.size * 25f,
                        center = Offset(x, y)
                    )
                }
            }
        }
    }
}

private data class ParticleSeed(
    val xNorm: Float,
    val yNorm: Float,
    val speed: Float,
    val size: Float,
    val alpha: Float,
    val phase: Float
)
