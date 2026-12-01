package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import com.example.data.repository.WeatherRepository
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class DioramaParticleKind {
    CLEAR_DAY,
    CLEAR_NIGHT,
    RAIN,
    THUNDERSTORM,
    SNOW,
    FOG,
    CLOUDY
}

internal fun resolveParticleKind(weatherCode: Int, isDay: Boolean): DioramaParticleKind {
    return when (WeatherRepository.getWeatherCategory(weatherCode)) {
        "rain" -> DioramaParticleKind.RAIN
        "thunderstorm" -> DioramaParticleKind.THUNDERSTORM
        "snow" -> DioramaParticleKind.SNOW
        "fog" -> DioramaParticleKind.FOG
        "cloudy" -> DioramaParticleKind.CLOUDY
        else -> if (isDay) DioramaParticleKind.CLEAR_DAY else DioramaParticleKind.CLEAR_NIGHT
    }
}

/**
 * Converts meteorological wind speed (km/h) and wind direction (degrees FROM which wind blows)
 * into a subtle normalized horizontal screen drift factor in [-1.5f, 1.5f].
 */
internal fun computeWindHorizontalBias(windSpeedKmh: Double, windDirectionDeg: Double): Float {
    val rad = Math.toRadians(windDirectionDeg)
    val towardsX = -sin(rad).toFloat()
    val magnitude = (windSpeedKmh / 24.0).toFloat().coerceIn(0.05f, 1.5f)
    return (towardsX * magnitude).coerceIn(-1.5f, 1.5f)
}

internal fun wrapUnit(value: Float): Float {
    val mod = value % 1f
    return if (mod < 0f) mod + 1f else mod
}

internal fun smoothVerticalEdgeAlpha(yNorm: Float): Float {
    val topFade = (yNorm / 0.14f).coerceIn(0f, 1f)
    val bottomFade = ((1f - yNorm) / 0.22f).coerceIn(0f, 1f)
    return topFade * bottomFade
}

/**
 * Subtle Compose-animated weather particle overlay placed directly over the 3D OpenGL diorama.
 * Uses Compose animation APIs ([AnimatedVisibility], [animateFloatAsState],
 * [rememberInfiniteTransition], and [withInfiniteAnimationFrameMillis]) without blocking touch
 * gestures to the underlying 3D stage.
 */
@Composable
fun DioramaParticleOverlay(
    weatherCode: Int,
    isDay: Boolean,
    windSpeed: Double,
    windDirection: Double,
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    val particleKind = remember(weatherCode, isDay) {
        resolveParticleKind(weatherCode = weatherCode, isDay = isDay)
    }

    val targetWindBias = remember(windSpeed, windDirection) {
        computeWindHorizontalBias(windSpeedKmh = windSpeed, windDirectionDeg = windDirection)
    }

    val animatedWindBias by animateFloatAsState(
        targetValue = targetWindBias,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "dioramaWindBias"
    )

    val targetDensityAlpha = remember(particleKind) {
        when (particleKind) {
            DioramaParticleKind.RAIN -> 0.85f
            DioramaParticleKind.THUNDERSTORM -> 0.95f
            DioramaParticleKind.SNOW -> 0.90f
            DioramaParticleKind.FOG -> 0.75f
            DioramaParticleKind.CLOUDY -> 0.50f
            DioramaParticleKind.CLEAR_DAY, DioramaParticleKind.CLEAR_NIGHT -> 0.65f
        }
    }

    val animatedOverlayAlpha by animateFloatAsState(
        targetValue = targetDensityAlpha,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "dioramaOverlayAlpha"
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing)),
        exit = fadeOut(animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing)),
        modifier = modifier.testTag("diorama_particle_overlay_visibility")
    ) {
        val infiniteTransition = rememberInfiniteTransition(label = "dioramaAmbientTransition")

        val ambientPulse by infiniteTransition.animateFloat(
            initialValue = 0.65f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ambientPulse"
        )

        val lightningPulse by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = keyframes {
                    durationMillis = 5200
                    0f at 0 using LinearEasing
                    0f at 3600 using LinearEasing
                    0.16f at 3690 using LinearEasing
                    0.02f at 3800 using LinearEasing
                    0.12f at 3910 using LinearEasing
                    0f at 4250 using FastOutSlowInEasing
                    0f at 5200 using LinearEasing
                },
                repeatMode = RepeatMode.Restart
            ),
            label = "lightningPulse"
        )

        var elapsedSeconds by remember { mutableFloatStateOf(0f) }

        LaunchedEffect(particleKind) {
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

        val count = when (particleKind) {
            DioramaParticleKind.RAIN -> 48
            DioramaParticleKind.THUNDERSTORM -> 62
            DioramaParticleKind.SNOW -> 42
            DioramaParticleKind.FOG -> 9
            DioramaParticleKind.CLOUDY -> 6
            DioramaParticleKind.CLEAR_DAY, DioramaParticleKind.CLEAR_NIGHT -> 24
        }

        val particles = remember(particleKind, count) {
            val seededRandom = Random(particleKind.ordinal * 997 + count)
            List(count) { idx ->
                OverlayParticleSeed(
                    xNorm = seededRandom.nextFloat(),
                    yNorm = seededRandom.nextFloat(),
                    speed = 0.72f + seededRandom.nextFloat() * 0.68f,
                    size = 0.7f + seededRandom.nextFloat() * 1.15f,
                    alpha = 0.35f + seededRandom.nextFloat() * 0.55f,
                    phase = seededRandom.nextFloat() * (2f * PI.toFloat()),
                    depthLayer = if (idx % 3 == 0) 1.0f else 0.65f
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("diorama_particle_overlay")
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val width = size.width
                val height = size.height
                if (width <= 0f || height <= 0f) return@Canvas

                val globalAlpha = animatedOverlayAlpha

                when (particleKind) {
                    DioramaParticleKind.RAIN, DioramaParticleKind.THUNDERSTORM -> {
                        // Subtle top-of-stage lightning glow during thunderstorms
                        if (particleKind == DioramaParticleKind.THUNDERSTORM && lightningPulse > 0.005f) {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0.0f to Color(0xFFE0F2FE).copy(alpha = lightningPulse),
                                    0.55f to Color(0xFF7DD3FC).copy(alpha = lightningPulse * 0.35f),
                                    1.0f to Color.Transparent
                                )
                            )
                        }

                        val streakBaseColor = if (particleKind == DioramaParticleKind.THUNDERSTORM) {
                            Color(0xFFBAE6FD)
                        } else {
                            Color(0xFF93C5FD)
                        }

                        val fallVelocity = if (particleKind == DioramaParticleKind.THUNDERSTORM) 1.25f else 0.95f
                        val slantDx = animatedWindBias * 18f

                        particles.forEach { seed ->
                            val yNorm = wrapUnit(seed.yNorm + elapsedSeconds * seed.speed * fallVelocity * seed.depthLayer)
                            val xNorm = wrapUnit(seed.xNorm + elapsedSeconds * animatedWindBias * 0.28f * seed.speed)
                            val edgeAlpha = smoothVerticalEdgeAlpha(yNorm)
                            val alpha = (seed.alpha * 0.45f * edgeAlpha * globalAlpha * seed.depthLayer).coerceIn(0f, 1f)
                            if (alpha <= 0.01f) return@forEach

                            val startX = xNorm * width
                            val startY = yNorm * height
                            val streakLength = (11f + seed.size * 9f) * seed.depthLayer

                            drawLine(
                                color = streakBaseColor.copy(alpha = alpha),
                                start = Offset(startX, startY),
                                end = Offset(startX + slantDx * seed.depthLayer, startY + streakLength),
                                strokeWidth = (1.1f + seed.size * 0.55f) * seed.depthLayer,
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    DioramaParticleKind.SNOW -> {
                        val snowCoreColor = Color(0xFFF8FAFC)
                        val snowHaloColor = Color(0xFFBAE6FD)

                        particles.forEach { seed ->
                            val yNorm = wrapUnit(seed.yNorm + elapsedSeconds * seed.speed * 0.16f * seed.depthLayer)
                            val swayPx = sin(elapsedSeconds * (1.3f + seed.speed * 0.4f) + seed.phase) * 14f * seed.depthLayer
                            val xNorm = wrapUnit(seed.xNorm + elapsedSeconds * animatedWindBias * 0.10f)
                            val edgeAlpha = smoothVerticalEdgeAlpha(yNorm)
                            val twinkle = 0.85f + 0.15f * sin(elapsedSeconds * 2.2f + seed.phase)
                            val alpha = (seed.alpha * 0.65f * edgeAlpha * twinkle * globalAlpha).coerceIn(0f, 1f)
                            if (alpha <= 0.01f) return@forEach

                            val cx = (xNorm * width + swayPx).let { px ->
                                ((px % width) + width) % width
                            }
                            val cy = yNorm * height
                            val radius = (1.8f + seed.size * 1.9f) * seed.depthLayer

                            // Soft outer halo
                            drawCircle(
                                color = snowHaloColor.copy(alpha = alpha * 0.28f),
                                radius = radius * 2.1f,
                                center = Offset(cx, cy)
                            )
                            // Crisp snow core
                            drawCircle(
                                color = snowCoreColor.copy(alpha = alpha),
                                radius = radius,
                                center = Offset(cx, cy)
                            )
                        }
                    }

                    DioramaParticleKind.FOG, DioramaParticleKind.CLOUDY -> {
                        val wispColor = if (particleKind == DioramaParticleKind.FOG) {
                            Color(0xFFE2E8F0)
                        } else {
                            Color(0xFFCBD5E1)
                        }
                        val baseWispAlpha = if (particleKind == DioramaParticleKind.FOG) 0.16f else 0.09f
                        val driftSpeed = if (particleKind == DioramaParticleKind.FOG) 0.045f else 0.03f
                        val windDirSign = if (animatedWindBias >= 0f) 1f else -1f

                        particles.forEachIndexed { idx, seed ->
                            val xNorm = wrapUnit(
                                seed.xNorm + elapsedSeconds * (driftSpeed + absMinBias(animatedWindBias) * 0.03f) * windDirSign * seed.speed
                            )
                            val yNorm = (0.14f + (idx % 4) * 0.14f) + sin(elapsedSeconds * 0.5f + seed.phase) * 0.025f
                            val cx = xNorm * width
                            val cy = yNorm * height
                            val radius = width * (0.22f + seed.size * 0.09f)
                            val wispAlpha = (baseWispAlpha * seed.alpha * ambientPulse * globalAlpha).coerceIn(0f, 0.28f)

                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        wispColor.copy(alpha = wispAlpha),
                                        wispColor.copy(alpha = wispAlpha * 0.35f),
                                        Color.Transparent
                                    ),
                                    center = Offset(cx, cy),
                                    radius = radius
                                ),
                                radius = radius,
                                center = Offset(cx, cy)
                            )
                        }
                    }

                    DioramaParticleKind.CLEAR_DAY, DioramaParticleKind.CLEAR_NIGHT -> {
                        val moteColor = if (particleKind == DioramaParticleKind.CLEAR_DAY) {
                            Color(0xFFFDE68A)
                        } else {
                            Color(0xFFBAE6FD)
                        }

                        particles.forEach { seed ->
                            val yNorm = wrapUnit(seed.yNorm - elapsedSeconds * seed.speed * 0.045f)
                            val driftX = cos(elapsedSeconds * 0.7f + seed.phase) * 10f
                            val xNorm = wrapUnit(seed.xNorm + elapsedSeconds * animatedWindBias * 0.02f)
                            val edgeAlpha = smoothVerticalEdgeAlpha(yNorm)
                            val shimmer = 0.45f + 0.55f * (0.5f + 0.5f * sin(elapsedSeconds * 2.4f + seed.phase))
                            val alpha = (seed.alpha * 0.48f * edgeAlpha * shimmer * ambientPulse * globalAlpha).coerceIn(0f, 0.75f)
                            if (alpha <= 0.01f) return@forEach

                            val cx = ((xNorm * width + driftX) % width + width) % width
                            val cy = yNorm * height
                            val radius = (1.4f + seed.size * 1.25f) * seed.depthLayer

                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        moteColor.copy(alpha = alpha),
                                        moteColor.copy(alpha = alpha * 0.25f),
                                        Color.Transparent
                                    ),
                                    center = Offset(cx, cy),
                                    radius = radius * 2.4f
                                ),
                                radius = radius * 2.4f,
                                center = Offset(cx, cy)
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = alpha * 0.75f),
                                radius = radius * 0.55f,
                                center = Offset(cx, cy)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun absMinBias(bias: Float): Float = kotlin.math.abs(bias).coerceAtLeast(0.15f)

private data class OverlayParticleSeed(
    val xNorm: Float,
    val yNorm: Float,
    val speed: Float,
    val size: Float,
    val alpha: Float,
    val phase: Float,
    val depthLayer: Float
)
