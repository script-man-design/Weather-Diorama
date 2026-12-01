package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.SimpleTimeZone
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt

data class SolarInfo(
    val sunriseDisplay: String,
    val sunsetDisplay: String,
    val dayLengthDisplay: String,
    val countdownDisplay: String,
    val progressFraction: Float,
    val isDay: Boolean,
    val nextEventLabel: String = if (isDay) "Next Sunset" else "Next Sunrise",
    val countdownHours: Long = 0L,
    val countdownMinutes: Long = 0L,
    val countdownSeconds: Long = 0L,
    val formattedClockCountdown: String = "00:00:00",
    val remainingMillis: Long = 0L,
    val nextEventTimeDisplay: String = if (isDay) sunsetDisplay else sunriseDisplay,
    val coordinatesLabel: String = ""
)

private enum class SolarEventType {
    SUNRISE,
    SUNSET
}

private data class SolarEvent(
    val utcMillis: Long,
    val type: SolarEventType
)

object SolarTimeHelper {

    private const val MILLIS_PER_DAY = 86_400_000.0
    private const val J2000_UTC_NOON_MILLIS = 946_728_000_000L // 2000-01-01T12:00:00Z

    /**
     * Legacy helper preserved for compatibility when only raw sunrise/sunset strings are provided.
     */
    fun calculateSolarInfo(
        sunriseRaw: String?,
        sunsetRaw: String?,
        isDayGiven: Boolean = true
    ): SolarInfo {
        val sunriseDate = parseTime(sunriseRaw)
        val sunsetDate = parseTime(sunsetRaw)

        val sunriseStr = sunriseDate?.let { formatTimeOnly(it) } ?: "06:15 AM"
        val sunsetStr = sunsetDate?.let { formatTimeOnly(it) } ?: "07:30 PM"

        val dayLength = if (sunriseDate != null && sunsetDate != null) {
            val diffMs = (sunsetDate.time - sunriseDate.time).coerceAtLeast(0L)
            val hours = TimeUnit.MILLISECONDS.toHours(diffMs)
            val minutes = TimeUnit.MILLISECONDS.toMinutes(diffMs) % 60
            "${hours}h ${minutes}m"
        } else {
            "12h 15m"
        }

        val nowCal = Calendar.getInstance()
        val riseCal = Calendar.getInstance().apply {
            if (sunriseDate != null) time = sunriseDate
            set(Calendar.YEAR, nowCal.get(Calendar.YEAR))
            set(Calendar.DAY_OF_YEAR, nowCal.get(Calendar.DAY_OF_YEAR))
        }
        val setCal = Calendar.getInstance().apply {
            if (sunsetDate != null) time = sunsetDate
            set(Calendar.YEAR, nowCal.get(Calendar.YEAR))
            set(Calendar.DAY_OF_YEAR, nowCal.get(Calendar.DAY_OF_YEAR))
        }

        val isDay = if (sunriseDate != null && sunsetDate != null) {
            nowCal.after(riseCal) && nowCal.before(setCal)
        } else {
            isDayGiven
        }

        val remainingMs: Long
        val nextLabel: String
        val nextTimeStr: String
        val countdownStr: String

        if (isDay) {
            remainingMs = (setCal.timeInMillis - nowCal.timeInMillis).coerceAtLeast(0L)
            nextLabel = "Next Sunset"
            nextTimeStr = sunsetStr
            val hours = TimeUnit.MILLISECONDS.toHours(remainingMs)
            val minutes = TimeUnit.MILLISECONDS.toMinutes(remainingMs) % 60
            countdownStr = if (hours > 0) "Sunset in ${hours}h ${minutes}m" else "Sunset in ${minutes}m"
        } else {
            val nextRiseCal = (riseCal.clone() as Calendar).apply {
                if (nowCal.after(this)) add(Calendar.DAY_OF_YEAR, 1)
            }
            remainingMs = (nextRiseCal.timeInMillis - nowCal.timeInMillis).coerceAtLeast(0L)
            nextLabel = "Next Sunrise"
            nextTimeStr = sunriseStr
            val hours = TimeUnit.MILLISECONDS.toHours(remainingMs)
            val minutes = TimeUnit.MILLISECONDS.toMinutes(remainingMs) % 60
            countdownStr = if (hours > 0) "Sunrise in ${hours}h ${minutes}m" else "Sunrise in ${minutes}m"
        }

        val totalHours = TimeUnit.MILLISECONDS.toHours(remainingMs)
        val remMinutes = TimeUnit.MILLISECONDS.toMinutes(remainingMs) % 60
        val remSeconds = TimeUnit.MILLISECONDS.toSeconds(remainingMs) % 60
        val clockStr = String.format(Locale.US, "%02d:%02d:%02d", totalHours, remMinutes, remSeconds)

        val progress = if (isDay && setCal.timeInMillis > riseCal.timeInMillis) {
            val totalDayMs = setCal.timeInMillis - riseCal.timeInMillis
            val elapsedMs = (nowCal.timeInMillis - riseCal.timeInMillis).coerceAtLeast(0L)
            (elapsedMs.toFloat() / totalDayMs.toFloat()).coerceIn(0.05f, 0.95f)
        } else {
            0.0f
        }

        return SolarInfo(
            sunriseDisplay = sunriseStr,
            sunsetDisplay = sunsetStr,
            dayLengthDisplay = dayLength,
            countdownDisplay = countdownStr,
            progressFraction = progress,
            isDay = isDay,
            nextEventLabel = nextLabel,
            countdownHours = totalHours,
            countdownMinutes = remMinutes,
            countdownSeconds = remSeconds,
            formattedClockCountdown = clockStr,
            remainingMillis = remainingMs,
            nextEventTimeDisplay = nextTimeStr
        )
    }

    /**
     * Calculates exact astronomical sunrise/sunset UTC timestamps and live remaining countdown
     * directly from the location's geographical coordinates (latitude, longitude).
     */
    fun calculateSolarInfoForCoordinates(
        latitude: Double,
        longitude: Double,
        nowMillis: Long = System.currentTimeMillis(),
        timezoneOffsetSeconds: Int? = null,
        sunriseFallback: String? = null,
        sunsetFallback: String? = null
    ): SolarInfo {
        val coordLabel = formatCoordinates(latitude, longitude)

        // If coordinates are invalid/uninitialized (0, 0) fall back to string parser
        if (latitude == 0.0 && longitude == 0.0) {
            return calculateSolarInfo(sunriseFallback, sunsetFallback, true)
                .copy(coordinatesLabel = coordLabel)
        }

        val offsetMillis = if (timezoneOffsetSeconds != null) {
            timezoneOffsetSeconds * 1000
        } else {
            // Estimate solar timezone offset from longitude (15° per hour)
            ((longitude / 15.0).roundToInt().coerceIn(-12, 14) * 3_600_000)
        }
        val locationTimeZone = SimpleTimeZone(offsetMillis, "LOC")

        // Compute sunrise & sunset UTC events across yesterday, today, and tomorrow in UTC
        val events = mutableListOf<SolarEvent>()
        var todayRiseUtc: Long? = null
        var todaySetUtc: Long? = null
        var isPolarDay = false
        var isPolarNight = false

        val utcToday = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        for (dayOffset in -1..1) {
            val dayUtcMillis = utcToday.timeInMillis + dayOffset * 86_400_000L
            val solarDay = computeSolarDayEvents(dayUtcMillis, latitude, longitude)
            when (solarDay) {
                is SolarDayResult.Normal -> {
                    events.add(SolarEvent(solarDay.sunriseUtcMillis, SolarEventType.SUNRISE))
                    events.add(SolarEvent(solarDay.sunsetUtcMillis, SolarEventType.SUNSET))
                    if (dayOffset == 0) {
                        todayRiseUtc = solarDay.sunriseUtcMillis
                        todaySetUtc = solarDay.sunsetUtcMillis
                    }
                }
                SolarDayResult.PolarDay -> if (dayOffset == 0) isPolarDay = true
                SolarDayResult.PolarNight -> if (dayOffset == 0) isPolarNight = true
            }
        }

        events.sortBy { it.utcMillis }

        if (events.isEmpty()) {
            val polarLabel = if (isPolarDay) "Midnight Sun" else "Polar Night"
            return SolarInfo(
                sunriseDisplay = if (isPolarDay) "24h Light" else "--:--",
                sunsetDisplay = if (isPolarNight) "24h Dark" else "--:--",
                dayLengthDisplay = if (isPolarDay) "24h 0m" else "0h 0m",
                countdownDisplay = polarLabel,
                progressFraction = if (isPolarDay) 0.5f else 0f,
                isDay = isPolarDay,
                nextEventLabel = polarLabel,
                countdownHours = 0L,
                countdownMinutes = 0L,
                countdownSeconds = 0L,
                formattedClockCountdown = "00:00:00",
                remainingMillis = 0L,
                nextEventTimeDisplay = "--:--",
                coordinatesLabel = coordLabel
            )
        }

        val nextEvent = events.firstOrNull { it.utcMillis > nowMillis } ?: events.last()
        val prevEvent = events.lastOrNull { it.utcMillis <= nowMillis } ?: events.first()

        val isCurrentlyDay = nextEvent.type == SolarEventType.SUNSET
        val remainingMs = (nextEvent.utcMillis - nowMillis).coerceAtLeast(0L)

        // Pick display sunrise/sunset closest to the active cycle
        val displayRiseUtc = when {
            nextEvent.type == SolarEventType.SUNRISE -> nextEvent.utcMillis
            prevEvent.type == SolarEventType.SUNRISE -> prevEvent.utcMillis
            else -> todayRiseUtc ?: nextEvent.utcMillis
        }
        val displaySetUtc = when {
            nextEvent.type == SolarEventType.SUNSET -> nextEvent.utcMillis
            prevEvent.type == SolarEventType.SUNSET -> prevEvent.utcMillis
            else -> todaySetUtc ?: nextEvent.utcMillis
        }

        val sunriseStr = sunriseFallback?.takeIf { timezoneOffsetSeconds != null && it.isNotBlank() }
            ?: formatTimeInZone(displayRiseUtc, locationTimeZone)
        val sunsetStr = sunsetFallback?.takeIf { timezoneOffsetSeconds != null && it.isNotBlank() }
            ?: formatTimeInZone(displaySetUtc, locationTimeZone)

        val nextEventTimeStr = formatTimeInZone(nextEvent.utcMillis, locationTimeZone)

        val dayLengthMs = if (todayRiseUtc != null && todaySetUtc != null && todaySetUtc > todayRiseUtc) {
            todaySetUtc - todayRiseUtc
        } else {
            abs(displaySetUtc - displayRiseUtc).coerceIn(0L, 86_400_000L)
        }
        val dlHours = TimeUnit.MILLISECONDS.toHours(dayLengthMs)
        val dlMinutes = TimeUnit.MILLISECONDS.toMinutes(dayLengthMs) % 60
        val dayLengthStr = "${dlHours}h ${dlMinutes}m"

        val totalHours = TimeUnit.MILLISECONDS.toHours(remainingMs)
        val remMinutes = TimeUnit.MILLISECONDS.toMinutes(remainingMs) % 60
        val remSeconds = TimeUnit.MILLISECONDS.toSeconds(remainingMs) % 60
        val clockStr = String.format(Locale.US, "%02d:%02d:%02d", totalHours, remMinutes, remSeconds)

        val nextLabel = if (isCurrentlyDay) "Next Sunset" else "Next Sunrise"
        val shortEvent = if (isCurrentlyDay) "Sunset" else "Sunrise"
        val countdownStr = if (totalHours > 0) {
            "$shortEvent in ${totalHours}h ${remMinutes}m"
        } else {
            "$shortEvent in ${remMinutes}m ${remSeconds}s"
        }

        val cycleSpan = (nextEvent.utcMillis - prevEvent.utcMillis).coerceAtLeast(1L)
        val elapsedSpan = (nowMillis - prevEvent.utcMillis).coerceIn(0L, cycleSpan)
        val progress = (elapsedSpan.toFloat() / cycleSpan.toFloat()).coerceIn(0.03f, 0.97f)

        return SolarInfo(
            sunriseDisplay = sunriseStr,
            sunsetDisplay = sunsetStr,
            dayLengthDisplay = dayLengthStr,
            countdownDisplay = countdownStr,
            progressFraction = progress,
            isDay = isCurrentlyDay,
            nextEventLabel = nextLabel,
            countdownHours = totalHours,
            countdownMinutes = remMinutes,
            countdownSeconds = remSeconds,
            formattedClockCountdown = clockStr,
            remainingMillis = remainingMs,
            nextEventTimeDisplay = nextEventTimeStr,
            coordinatesLabel = coordLabel
        )
    }

    private sealed interface SolarDayResult {
        data class Normal(val sunriseUtcMillis: Long, val sunsetUtcMillis: Long) : SolarDayResult
        data object PolarDay : SolarDayResult
        data object PolarNight : SolarDayResult
    }

    /**
     * NOAA / Meeus solar transit & sunrise/sunset hour angle equation in UTC.
     */
    private fun computeSolarDayEvents(
        utcMidnightMillis: Long,
        latitude: Double,
        longitude: Double
    ): SolarDayResult {
        val utcNoonMillis = utcMidnightMillis + 43_200_000L
        val n = (utcNoonMillis - J2000_UTC_NOON_MILLIS).toDouble() / MILLIS_PER_DAY
        val jStar = n - (longitude / 360.0)

        val mDeg = normalizeDegrees(357.5291 + 0.98560028 * jStar)
        val mRad = Math.toRadians(mDeg)
        val cDeg = 1.9148 * sin(mRad) + 0.0200 * sin(2.0 * mRad) + 0.0003 * sin(3.0 * mRad)

        val lambdaDeg = normalizeDegrees(mDeg + cDeg + 180.0 + 102.9372)
        val lambdaRad = Math.toRadians(lambdaDeg)

        val jTransit = jStar + 0.0053 * sin(mRad) - 0.0069 * sin(2.0 * lambdaRad)

        val sinDelta = sin(lambdaRad) * sin(Math.toRadians(23.4397))
        val cosDelta = sqrt((1.0 - sinDelta * sinDelta).coerceAtLeast(0.0))

        val latRad = Math.toRadians(latitude.coerceIn(-89.9, 89.9))
        val cosOmega = (sin(Math.toRadians(-0.8333)) - sin(latRad) * sinDelta) /
            (cos(latRad) * cosDelta).coerceAtLeast(1e-9)

        if (cosOmega < -1.0) return SolarDayResult.PolarDay
        if (cosOmega > 1.0) return SolarDayResult.PolarNight

        val omegaDeg = Math.toDegrees(acos(cosOmega))
        val jRiseDays = jTransit - (omegaDeg / 360.0)
        val jSetDays = jTransit + (omegaDeg / 360.0)

        val riseUtc = J2000_UTC_NOON_MILLIS + (jRiseDays * MILLIS_PER_DAY).roundToLong()
        val setUtc = J2000_UTC_NOON_MILLIS + (jSetDays * MILLIS_PER_DAY).roundToLong()
        return SolarDayResult.Normal(riseUtc, setUtc)
    }

    private fun normalizeDegrees(deg: Double): Double {
        val m = deg % 360.0
        return if (m < 0.0) m + 360.0 else m
    }

    private fun formatCoordinates(lat: Double, lon: Double): String {
        val latDir = if (lat >= 0) "N" else "S"
        val lonDir = if (lon >= 0) "E" else "W"
        return String.format(Locale.US, "%.2f° %s, %.2f° %s", abs(lat), latDir, abs(lon), lonDir)
    }

    private fun formatTimeInZone(utcMillis: Long, tz: TimeZone): String {
        val formatter = SimpleDateFormat("hh:mm a", Locale.US).apply {
            timeZone = tz
        }
        return formatter.format(Date(utcMillis))
    }

    private fun parseTime(raw: String?): Date? {
        if (raw.isNullOrBlank()) return null
        raw.toLongOrNull()?.let { seconds ->
            return Date(seconds * 1000L)
        }
        val formats = listOf(
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US),
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US),
            SimpleDateFormat("hh:mm a", Locale.US),
            SimpleDateFormat("HH:mm", Locale.US)
        )
        for (fmt in formats) {
            try {
                val d = fmt.parse(raw)
                if (d != null) return d
            } catch (_: Exception) {}
        }
        return null
    }

    private fun formatTimeOnly(date: Date): String {
        val formatter = SimpleDateFormat("hh:mm a", Locale.US)
        return formatter.format(date)
    }
}
