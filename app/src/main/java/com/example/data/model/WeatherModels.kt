package com.example.data.model

import android.graphics.Bitmap
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class GeocodingResponse(
    val results: List<GeocodingResult>? = null
)

@JsonClass(generateAdapter = true)
data class GeocodingResult(
    val id: Long,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val country: String? = null,
    val admin1: String? = null
)

@JsonClass(generateAdapter = true)
data class OpenMeteoResponse(
    val latitude: Double,
    val longitude: Double,
    val current: CurrentUnitsAndData? = null,
    val hourly: HourlyData? = null,
    val daily: DailyData? = null
)

@JsonClass(generateAdapter = true)
data class CurrentUnitsAndData(
    val time: String? = null,
    @Json(name = "temperature_2m") val temperature2m: Double = 0.0,
    @Json(name = "relative_humidity_2m") val relativeHumidity2m: Double = 0.0,
    @Json(name = "apparent_temperature") val apparentTemperature: Double = 0.0,
    @Json(name = "is_day") val isDay: Int = 1,
    val precipitation: Double = 0.0,
    @Json(name = "weather_code") val weatherCode: Int = 0,
    @Json(name = "cloud_cover") val cloudCover: Double = 0.0,
    @Json(name = "surface_pressure") val surfacePressure: Double = 1013.25,
    @Json(name = "wind_speed_10m") val windSpeed10m: Double = 0.0,
    @Json(name = "wind_direction_10m") val windDirection10m: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class HourlyData(
    val time: List<String> = emptyList(),
    @Json(name = "temperature_2m") val temperature2m: List<Double> = emptyList(),
    @Json(name = "weather_code") val weatherCode: List<Int> = emptyList(),
    @Json(name = "precipitation_probability") val precipitationProbability: List<Int> = emptyList()
)

@JsonClass(generateAdapter = true)
data class DailyData(
    val time: List<String> = emptyList(),
    @Json(name = "weather_code") val weatherCode: List<Int> = emptyList(),
    @Json(name = "temperature_2m_max") val temperature2mMax: List<Double> = emptyList(),
    @Json(name = "temperature_2m_min") val temperature2mMin: List<Double> = emptyList(),
    val sunrise: List<String> = emptyList(),
    val sunset: List<String> = emptyList(),
    @Json(name = "uv_index_max") val uvIndexMax: List<Double> = emptyList()
)

data class CityLocation(
    val id: String,
    val name: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
    val defaultDrawableRes: Int? = null,
    val iconicLandmarks: List<String> = emptyList()
)

enum class AlertSeverity {
    ADVISORY,
    WATCH,
    WARNING,
    EXTREME
}

data class SevereWeatherAlert(
    val id: String,
    val event: String,
    val senderName: String,
    val description: String,
    val startEpochSec: Long,
    val endEpochSec: Long,
    val timeWindowDisplay: String,
    val tags: List<String> = emptyList(),
    val severity: AlertSeverity = AlertSeverity.WARNING,
    val isFromOneCallApi: Boolean = true
)

data class WeatherInfo(
    val location: CityLocation,
    val temperature: Double,
    val feelsLike: Double,
    val weatherCode: Int,
    val conditionDescription: String,
    val isDay: Boolean,
    val humidity: Int,
    val windSpeed: Double,
    val windDirection: Double,
    val precipitation: Double,
    val cloudCover: Int,
    val pressure: Double,
    val uvIndex: Double,
    val sunrise: String,
    val sunset: String,
    val hourlyForecast: List<HourlyItem>,
    val dailyForecast: List<DailyItem>,
    val weatherSource: String = "OpenWeatherMap",
    val isOwmLive: Boolean = true,
    val timezoneOffsetSeconds: Int? = null,
    val severeAlerts: List<SevereWeatherAlert> = emptyList()
)

data class HourlyItem(
    val timeIso: String,
    val displayHour: String,
    val temperature: Double,
    val weatherCode: Int,
    val conditionDescription: String,
    val precipitationProb: Int
)

data class DailyItem(
    val dateIso: String,
    val displayDay: String,
    val weatherCode: Int,
    val conditionDescription: String,
    val maxTemp: Double,
    val minTemp: Double,
    val uvIndex: Double
)

sealed interface DioramaUiState {
    data object Idle : DioramaUiState
    data class Generating(val prompt: String, val cityName: String) : DioramaUiState
    data class Success(
        val bitmap: Bitmap?,
        val fallbackDrawableRes: Int?,
        val cityName: String,
        val prompt: String,
        val landmarks: List<String>,
        val isAiGenerated: Boolean
    ) : DioramaUiState
    data class Error(val message: String, val prompt: String, val cityName: String) : DioramaUiState
}

data class ArchitectureInsight(
    val cityName: String,
    val landmarksSummary: String,
    val miniatureStyling: String,
    val weatherVibe: String,
    val funFact: String
)
