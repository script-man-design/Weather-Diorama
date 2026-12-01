package com.example

import com.example.util.SolarTimeHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class SolarTimeHelperTest {

    @Test
    fun calculateSolarInfo_withNulls_returnsSensibleDefaults() {
        val result = SolarTimeHelper.calculateSolarInfo(null, null, isDayGiven = true)
        assertNotNull(result)
        assertEquals("06:15 AM", result.sunriseDisplay)
        assertEquals("07:30 PM", result.sunsetDisplay)
        assertEquals("12h 15m", result.dayLengthDisplay)
        assertTrue(result.countdownDisplay.isNotEmpty())
    }

    @Test
    fun calculateSolarInfo_withUnixTimestamps_calculatesDayLength() {
        val sunrise = "1715000000"
        val sunset = "1715043200"
        val result = SolarTimeHelper.calculateSolarInfo(sunrise, sunset, isDayGiven = true)

        assertNotNull(result)
        assertTrue(result.sunriseDisplay.isNotEmpty())
        assertTrue(result.sunsetDisplay.isNotEmpty())
        assertTrue(result.dayLengthDisplay.contains("h"))
        assertTrue(result.countdownDisplay.isNotEmpty())
    }

    @Test
    fun calculateSolarInfo_withIsoFormat_parsesCorrectly() {
        val sunrise = "2026-05-06T06:00:00"
        val sunset = "2026-05-06T18:30:00"
        val result = SolarTimeHelper.calculateSolarInfo(sunrise, sunset, isDayGiven = true)

        assertNotNull(result)
        assertTrue(result.sunriseDisplay.contains("06:00"))
        assertTrue(result.sunsetDisplay.contains("06:30"))
        assertEquals("12h 30m", result.dayLengthDisplay)
    }

    @Test
    fun calculateSolarInfoForCoordinates_tokyoMidday_showsNextSunsetAndValidClock() {
        // Tokyo: 35.6762° N, 139.6503° E, UTC+9 (32400s).
        // 12:00 PM Tokyo time = 03:00 UTC
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.MAY, 6, 3, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val info = SolarTimeHelper.calculateSolarInfoForCoordinates(
            latitude = 35.6762,
            longitude = 139.6503,
            nowMillis = cal.timeInMillis,
            timezoneOffsetSeconds = 32400
        )

        assertTrue("Expected daytime at Tokyo solar noon", info.isDay)
        assertEquals("Next Sunset", info.nextEventLabel)
        assertTrue(info.remainingMillis > 0L)
        assertTrue(info.countdownHours in 4..8)
        assertTrue(info.formattedClockCountdown.matches(Regex("\\d{2}:\\d{2}:\\d{2}")))
        assertTrue(info.coordinatesLabel.contains("35.68° N"))
        assertTrue(info.coordinatesLabel.contains("139.65° E"))
    }

    @Test
    fun calculateSolarInfoForCoordinates_newYorkNight_showsNextSunrise() {
        // New York: 40.7128° N, -74.0060° W, UTC-4 (-14400s) in May.
        // 02:00 AM EDT = 06:00 UTC
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.MAY, 6, 6, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val info = SolarTimeHelper.calculateSolarInfoForCoordinates(
            latitude = 40.7128,
            longitude = -74.0060,
            nowMillis = cal.timeInMillis,
            timezoneOffsetSeconds = -14400
        )

        assertFalse("Expected night at 2 AM EDT in New York", info.isDay)
        assertEquals("Next Sunrise", info.nextEventLabel)
        assertTrue(info.remainingMillis in 1L..21_600_000L)
        assertTrue(info.formattedClockCountdown.matches(Regex("\\d{2}:\\d{2}:\\d{2}")))
        assertTrue(info.coordinatesLabel.contains("74.01° W"))
    }

    @Test
    fun calculateSolarInfoForCoordinates_londonDaytime_progressBetweenZeroAndOne() {
        // London: 51.5074° N, -0.1278° W, UTC+1 (3600s).
        // 13:00 BST = 12:00 UTC
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.JUNE, 21, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val info = SolarTimeHelper.calculateSolarInfoForCoordinates(
            latitude = 51.5074,
            longitude = -0.1278,
            nowMillis = cal.timeInMillis,
            timezoneOffsetSeconds = 3600
        )

        assertTrue(info.isDay)
        assertTrue(info.progressFraction in 0.03f..0.97f)
        assertTrue(info.dayLengthDisplay.startsWith("16h"))
    }

    @Test
    fun calculateSolarInfoForCoordinates_polarSummer_handlesMidnightSunGracefully() {
        // Svalbard: 78.22° N, 15.63° E in late June -> 24h daylight
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.JUNE, 21, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val info = SolarTimeHelper.calculateSolarInfoForCoordinates(
            latitude = 78.22,
            longitude = 15.63,
            nowMillis = cal.timeInMillis,
            timezoneOffsetSeconds = 7200
        )

        assertTrue(info.isDay)
        assertEquals("Midnight Sun", info.nextEventLabel)
        assertEquals("24h 0m", info.dayLengthDisplay)
    }
}
