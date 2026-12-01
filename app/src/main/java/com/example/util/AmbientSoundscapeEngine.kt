package com.example.util

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.example.data.repository.WeatherRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

private const val TAG = "AmbientSoundscape"

/**
 * Acoustic mix profile dynamically derived from real-time weather conditions.
 */
data class SoundscapeProfile(
    val title: String,
    val subtitle: String,
    val activeLayers: List<String>,
    val rainLevel: Float,
    val windLevel: Float,
    val birdsLevel: Float,
    val cricketsLevel: Float,
    val thunderLevel: Float,
    val snowLevel: Float
)

/**
 * Procedural real-time DSP ambient soundscape synthesizer using Android [AudioTrack].
 * Synthesizes layered rain droplets, wind swells, daytime birdsong, night crickets,
 * snow hush, and distant thunder rumbles with smooth live crossfading.
 */
class AmbientSoundscapeEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var playbackJob: Job? = null

    @Volatile
    private var targetProfile: SoundscapeProfile = resolveSoundscapeProfile(
        weatherCode = 0,
        isDay = true,
        windSpeedKmh = 8.0,
        humidity = 50
    )

    @Volatile
    private var masterVolume: Float = 0.65f

    @Volatile
    private var isPlaying: Boolean = false

    fun updateWeatherProfile(profile: SoundscapeProfile) {
        targetProfile = profile
    }

    fun setVolume(volume: Float) {
        masterVolume = volume.coerceIn(0f, 1f)
    }

    fun start() {
        if (isPlaying) return
        isPlaying = true
        playbackJob?.cancel()
        playbackJob = scope.launch {
            runSynthesisLoop()
        }
    }

    fun stop() {
        isPlaying = false
        playbackJob?.cancel()
        playbackJob = null
    }

    fun release() {
        stop()
        scope.cancel()
    }

    private fun runSynthesisLoop() {
        val sampleRate = 22050
        val minBufBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        val audioTrack = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBufBytes * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (t: Throwable) {
            Log.w(TAG, "AudioTrack unavailable on this device/environment: ${t.message}")
            isPlaying = false
            return
        }

        try {
            audioTrack.play()
        } catch (t: Throwable) {
            Log.w(TAG, "AudioTrack failed to start playback: ${t.message}")
            runCatching { audioTrack.release() }
            isPlaying = false
            return
        }

        val bufferSamples = 1024
        val pcmBuffer = ShortArray(bufferSamples)
        val rng = Random(System.nanoTime())

        // Smoothly interpolated mix levels
        var curRain = 0f
        var curWind = 0f
        var curBirds = 0f
        var curCrickets = 0f
        var curThunder = 0f
        var curSnow = 0f
        var curMaster = 0f

        // DSP filter & oscillator states
        var pinkB0 = 0.0
        var pinkB1 = 0.0
        var pinkB2 = 0.0
        var windLp = 0.0
        var windBp = 0.0
        var windLfoPhase = 0.0
        var dropEnv = 0.0
        var dropPhase = 0.0
        var dropFreq = 900.0

        // Birdsong chirp states
        var birdEnv = 0.0
        var birdPhase = 0.0
        var birdBaseFreq = 2600.0
        var birdSweep = 400.0
        var birdCooldownSamples = sampleRate

        // Night crickets pulse state
        var cricketPhase = 0.0
        var cricketGatePhase = 0.0

        // Thunder rumble state
        var thunderEnv = 0.0
        var thunderLp = 0.0
        var thunderCooldown = sampleRate * 4

        try {
            while (scope.isActive && isPlaying) {
                val target = targetProfile
                val targetVol = masterVolume

                for (i in 0 until bufferSamples) {
                    val lerp = 0.0005f
                    curRain += (target.rainLevel - curRain) * lerp
                    curWind += (target.windLevel - curWind) * lerp
                    curBirds += (target.birdsLevel - curBirds) * lerp
                    curCrickets += (target.cricketsLevel - curCrickets) * lerp
                    curThunder += (target.thunderLevel - curThunder) * lerp
                    curSnow += (target.snowLevel - curSnow) * lerp
                    curMaster += (targetVol - curMaster) * 0.002f

                    val white = rng.nextDouble() * 2.0 - 1.0

                    // 3-pole pink noise approximation (warm natural rain & wind base)
                    pinkB0 = 0.99765 * pinkB0 + white * 0.0990460
                    pinkB1 = 0.96300 * pinkB1 + white * 0.2965164
                    pinkB2 = 0.57000 * pinkB2 + white * 1.0526913
                    val pink = (pinkB0 + pinkB1 + pinkB2 + white * 0.1848) * 0.15

                    var sample = 0.0

                    // 1. Rain layer: filtered pink noise + soft water droplet plinks
                    if (curRain > 0.01f) {
                        if (dropEnv < 0.01 && rng.nextDouble() < (0.00025 + curRain * 0.0012)) {
                            dropEnv = 0.35 + rng.nextDouble() * 0.45
                            dropFreq = 650.0 + rng.nextDouble() * 1100.0
                        }
                        val dropSample = if (dropEnv > 0.001) {
                            dropPhase += 2.0 * PI * dropFreq / sampleRate
                            dropEnv *= 0.992
                            sin(dropPhase) * dropEnv * 0.28
                        } else 0.0
                        sample += (pink * 0.85 + dropSample) * curRain
                    }

                    // 2. Wind layer: slow gust LFO modulating a warm resonant air sweep
                    if (curWind > 0.01f) {
                        windLfoPhase += 2.0 * PI * 0.14 / sampleRate
                        val gust = 0.45 + 0.55 * (0.5 + 0.5 * sin(windLfoPhase) * sin(windLfoPhase * 0.37))
                        val cutoff = 0.03 + gust * 0.08
                        windLp += cutoff * (pink - windLp)
                        windBp += (cutoff * 0.65) * ((windLp - windBp))
                        sample += windBp * 2.1 * gust * curWind
                    }

                    // 3. Birds chirping layer: melodic daytime FM-swept trills
                    if (curBirds > 0.01f) {
                        if (birdCooldownSamples > 0) {
                            birdCooldownSamples--
                        } else if (birdEnv <= 0.001) {
                            birdEnv = 0.6 + rng.nextDouble() * 0.4
                            birdBaseFreq = 2100.0 + rng.nextDouble() * 1400.0
                            birdSweep = (rng.nextDouble() - 0.3) * 900.0
                            birdCooldownSamples = (sampleRate * (0.35 + rng.nextDouble() * 2.1)).toInt()
                        }
                        if (birdEnv > 0.001) {
                            val freq = birdBaseFreq + birdSweep * (1.0 - birdEnv)
                            birdPhase += 2.0 * PI * freq / sampleRate
                            val trill = 0.75 + 0.25 * sin(birdPhase * 0.04)
                            birdEnv *= 0.9985
                            sample += (sin(birdPhase) * 0.7 + sin(birdPhase * 2.0) * 0.2) * birdEnv * trill * 0.24 * curBirds
                        }
                    }

                    // 4. Night crickets layer
                    if (curCrickets > 0.01f) {
                        cricketPhase += 2.0 * PI * 4150.0 / sampleRate
                        cricketGatePhase += 2.0 * PI * 2.4 / sampleRate
                        val gate = if (sin(cricketGatePhase) > 0.25) 1.0 else 0.0
                        val pulse = 0.5 + 0.5 * sin(cricketGatePhase * 12.0)
                        sample += sin(cricketPhase) * gate * pulse * 0.09 * curCrickets
                    }

                    // 5. Distant thunder rumble layer
                    if (curThunder > 0.01f) {
                        if (thunderCooldown > 0) {
                            thunderCooldown--
                        } else if (thunderEnv < 0.01) {
                            thunderEnv = 0.9 + rng.nextDouble() * 0.35
                            thunderCooldown = (sampleRate * (5.0 + rng.nextDouble() * 7.0)).toInt()
                        }
                        if (thunderEnv > 0.002) {
                            thunderLp += 0.015 * (white - thunderLp)
                            thunderEnv *= 0.99975
                            sample += thunderLp * thunderEnv * 2.8 * curThunder
                        }
                    }

                    // 6. Snow hush layer: soft crystalline air shimmer
                    if (curSnow > 0.01f) {
                        windLp += 0.025 * (pink - windLp)
                        sample += (windLp * 0.65 + white * 0.02) * curSnow
                    }

                    val scaled = (sample * curMaster * 0.9).coerceIn(-0.98, 0.98)
                    pcmBuffer[i] = (scaled * Short.MAX_VALUE).toInt().toShort()
                }

                val written = audioTrack.write(pcmBuffer, 0, bufferSamples)
                if (written < 0) break
            }
        } finally {
            runCatching {
                audioTrack.pause()
                audioTrack.flush()
                audioTrack.release()
            }
        }
    }

    companion object {
        /**
         * Maps real-time weather telemetry into acoustic layer mix weights.
         */
        fun resolveSoundscapeProfile(
            weatherCode: Int,
            isDay: Boolean,
            windSpeedKmh: Double,
            humidity: Int
        ): SoundscapeProfile {
            val category = WeatherRepository.getWeatherCategory(weatherCode)
            val windNorm = (windSpeedKmh.toFloat() / 45f).coerceIn(0.08f, 1.0f)

            return when (category) {
                "thunderstorm" -> SoundscapeProfile(
                    title = "Thunderstorm & Rain",
                    subtitle = "Heavy rainfall, gusts & distant thunder",
                    activeLayers = listOf("Heavy Rain", "Thunder Rumble", "Storm Wind"),
                    rainLevel = 0.85f,
                    windLevel = maxOf(0.55f, windNorm),
                    birdsLevel = 0f,
                    cricketsLevel = 0f,
                    thunderLevel = 0.85f,
                    snowLevel = 0f
                )
                "rain" -> {
                    val isHeavy = weatherCode in listOf(65, 81, 82)
                    val rainAmt = if (isHeavy) 0.88f else if (weatherCode in 51..55) 0.45f else 0.68f
                    SoundscapeProfile(
                        title = if (isHeavy) "Pouring Rain & Gusts" else "Gentle Rain Ambience",
                        subtitle = if (isHeavy) "Steady downpour • ${windSpeedKmh.toInt()} km/h wind"
                        else "Soft raindrops • ${humidity}% humidity",
                        activeLayers = buildList {
                            add(if (isHeavy) "Heavy Rain" else "Gentle Rain")
                            if (windNorm > 0.25f) add("Wind Swell")
                        },
                        rainLevel = rainAmt,
                        windLevel = maxOf(0.22f, windNorm * 0.75f),
                        birdsLevel = 0f,
                        cricketsLevel = 0f,
                        thunderLevel = 0f,
                        snowLevel = 0f
                    )
                }
                "snow" -> SoundscapeProfile(
                    title = "Winter Snowfall Hush",
                    subtitle = "Muted winter breeze & soft flurries",
                    activeLayers = listOf("Snow Hush", "Crisp Wind"),
                    rainLevel = 0f,
                    windLevel = maxOf(0.32f, windNorm * 0.85f),
                    birdsLevel = 0f,
                    cricketsLevel = 0f,
                    thunderLevel = 0f,
                    snowLevel = 0.72f
                )
                "fog" -> SoundscapeProfile(
                    title = "Misty Calm & Breeze",
                    subtitle = if (isDay) "Soft mist & distant songbirds" else "Quiet foggy night air",
                    activeLayers = buildList {
                        add("Soft Breeze")
                        if (isDay) add("Distant Birds")
                    },
                    rainLevel = 0f,
                    windLevel = maxOf(0.25f, windNorm * 0.6f),
                    birdsLevel = if (isDay) 0.35f else 0f,
                    cricketsLevel = if (!isDay) 0.25f else 0f,
                    thunderLevel = 0f,
                    snowLevel = 0f
                )
                "cloudy" -> SoundscapeProfile(
                    title = if (windSpeedKmh >= 24.0) "Breezy Overcast Skies" else "Cloudy Breeze & Nature",
                    subtitle = "Rolling wind (${windSpeedKmh.toInt()} km/h)${if (isDay) " • Soft birdsong" else ""}",
                    activeLayers = buildList {
                        add("Wind Swell")
                        if (isDay && windSpeedKmh < 35.0) add("Birds Chirping")
                        if (!isDay) add("Night Air")
                    },
                    rainLevel = 0f,
                    windLevel = maxOf(0.34f, windNorm * 0.9f),
                    birdsLevel = if (isDay && windSpeedKmh < 35.0) 0.45f else 0f,
                    cricketsLevel = if (!isDay) 0.35f else 0f,
                    thunderLevel = 0f,
                    snowLevel = 0f
                )
                else -> { // clear
                    if (isDay) {
                        SoundscapeProfile(
                            title = "Sunny Birds & Gentle Breeze",
                            subtitle = "Melodic birds chirping • ${windSpeedKmh.toInt()} km/h breeze",
                            activeLayers = listOf("Birds Chirping", "Gentle Breeze"),
                            rainLevel = 0f,
                            windLevel = maxOf(0.18f, windNorm * 0.65f),
                            birdsLevel = 0.85f,
                            cricketsLevel = 0f,
                            thunderLevel = 0f,
                            snowLevel = 0f
                        )
                    } else {
                        SoundscapeProfile(
                            title = "Clear Night Crickets",
                            subtitle = "Calm nocturnal crickets & night breeze",
                            activeLayers = listOf("Night Crickets", "Calm Breeze"),
                            rainLevel = 0f,
                            windLevel = maxOf(0.16f, windNorm * 0.55f),
                            birdsLevel = 0f,
                            cricketsLevel = 0.78f,
                            thunderLevel = 0f,
                            snowLevel = 0f
                        )
                    }
                }
            }
        }
    }
}
