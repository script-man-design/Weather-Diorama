package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class OwmWeatherResponse(
    val id: Long? = null,
    val name: String? = null,
    val coord: OwmCoord? = null,
    val weather: List<OwmWeatherDescription>? = null,
    val main: OwmMainMetrics? = null,
    val visibility: Int? = null,
    val wind: OwmWindMetrics? = null,
    val clouds: OwmCloudMetrics? = null,
    val sys: OwmSysMetrics? = null,
    val timezone: Int? = null,
    val dt: Long = 0L
)

@JsonClass(generateAdapter = true)
data class OwmCoord(
    val lon: Double = 0.0,
    val lat: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class OwmWeatherDescription(
    val id: Int = 800,
    val main: String = "",
    val description: String = "",
    val icon: String = ""
)

@JsonClass(generateAdapter = true)
data class OwmMainMetrics(
    val temp: Double = 0.0,
    @Json(name = "feels_like") val feelsLike: Double = 0.0,
    @Json(name = "temp_min") val tempMin: Double = 0.0,
    @Json(name = "temp_max") val tempMax: Double = 0.0,
    val pressure: Double = 1013.25,
    val humidity: Int = 50
)

@JsonClass(generateAdapter = true)
data class OwmWindMetrics(
    val speed: Double = 0.0,
    val deg: Double? = 0.0
)

@JsonClass(generateAdapter = true)
data class OwmCloudMetrics(
    val all: Int? = 0
)

@JsonClass(generateAdapter = true)
data class OwmSysMetrics(
    val country: String? = null,
    val sunrise: Long? = null,
    val sunset: Long? = null
)

@JsonClass(generateAdapter = true)
data class OwmForecastResponse(
    val list: List<OwmForecastItem>? = null,
    val city: OwmCityInfo? = null
)

@JsonClass(generateAdapter = true)
data class OwmForecastItem(
    val dt: Long = 0L,
    val main: OwmMainMetrics? = null,
    val weather: List<OwmWeatherDescription>? = null,
    val wind: OwmWindMetrics? = null,
    val pop: Double? = 0.0,
    @Json(name = "dt_txt") val dtTxt: String = ""
)

@JsonClass(generateAdapter = true)
data class OwmCityInfo(
    val id: Long? = null,
    val name: String = "",
    val country: String? = null,
    val sunrise: Long? = null,
    val sunset: Long? = null
)

@JsonClass(generateAdapter = true)
data class OwmGeoItem(
    val name: String = "",
    val lat: Double = 0.0,
    val lon: Double = 0.0,
    val country: String? = null,
    val state: String? = null
)

@JsonClass(generateAdapter = true)
data class OwmAirPollutionResponse(
    val coord: OwmCoord? = null,
    val list: List<OwmAirPollutionItem>? = null
)

@JsonClass(generateAdapter = true)
data class OwmAirPollutionItem(
    val main: OwmAqiIndex? = null,
    val components: Map<String, Double>? = null,
    val dt: Long = 0L
)

@JsonClass(generateAdapter = true)
data class OwmAqiIndex(
    val aqi: Int = 1
)

@JsonClass(generateAdapter = true)
data class OwmOneCallResponse(
    val lat: Double = 0.0,
    val lon: Double = 0.0,
    val timezone: String? = null,
    @Json(name = "timezone_offset") val timezoneOffset: Int? = null,
    val alerts: List<OwmWeatherAlert>? = null
)

@JsonClass(generateAdapter = true)
data class OwmWeatherAlert(
    @Json(name = "sender_name") val senderName: String = "",
    val event: String = "",
    val start: Long = 0L,
    val end: Long = 0L,
    val description: String = "",
    val tags: List<String>? = null
)

