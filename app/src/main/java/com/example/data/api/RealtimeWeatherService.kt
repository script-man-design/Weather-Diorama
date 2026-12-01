package com.example.data.api

import com.example.data.model.OwmAirPollutionResponse
import com.example.data.model.OwmForecastResponse
import com.example.data.model.OwmGeoItem
import com.example.data.model.OwmOneCallResponse
import com.example.data.model.OwmWeatherResponse
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.net.Inet4Address
import java.net.InetAddress
import java.util.concurrent.TimeUnit

/**
 * Retrofit service interface defining HTTP endpoints for fetching real-time weather,
 * atmospheric metrics, forecast data, air quality, and reverse geocoding based on user location.
 */
interface RealtimeWeatherService {

    /**
     * Fetches current real-time weather data for user's geographical coordinates (latitude and longitude).
     */
    @GET("data/2.5/weather")
    suspend fun getCurrentWeatherByCoordinates(
        @Query("lat") latitude: Double,
        @Query("lon") longitude: Double,
        @Query("units") units: String = "metric",
        @Query("lang") language: String = "en",
        @Query("appid") apiKey: String
    ): OwmWeatherResponse

    /**
     * Fetches current real-time weather data for a named city location (e.g. "London,UK" or "Tokyo").
     */
    @GET("data/2.5/weather")
    suspend fun getCurrentWeatherByCity(
        @Query("q") cityName: String,
        @Query("units") units: String = "metric",
        @Query("lang") language: String = "en",
        @Query("appid") apiKey: String
    ): OwmWeatherResponse

    /**
     * Fetches current real-time weather data by postal / ZIP code and country code (e.g. "94040,US").
     */
    @GET("data/2.5/weather")
    suspend fun getCurrentWeatherByZip(
        @Query("zip") zipCode: String,
        @Query("units") units: String = "metric",
        @Query("lang") language: String = "en",
        @Query("appid") apiKey: String
    ): OwmWeatherResponse

    /**
     * Fetches 5-day / 3-hour detailed weather forecast for user's geographical coordinates.
     */
    @GET("data/2.5/forecast")
    suspend fun getForecastByCoordinates(
        @Query("lat") latitude: Double,
        @Query("lon") longitude: Double,
        @Query("units") units: String = "metric",
        @Query("cnt") timestampsCount: Int? = null,
        @Query("appid") apiKey: String
    ): OwmForecastResponse

    /**
     * Fetches real-time Air Quality Index (AQI) and atmospheric pollutants (PM2.5, PM10, O3, NO2, SO2, CO)
     * based on user's geographical coordinates.
     */
    @GET("data/2.5/air_pollution")
    suspend fun getAirPollutionByCoordinates(
        @Query("lat") latitude: Double,
        @Query("lon") longitude: Double,
        @Query("appid") apiKey: String
    ): OwmAirPollutionResponse

    /**
     * Reverse-geocodes user's GPS coordinates into city name, state, and country.
     */
    @GET("geo/1.0/reverse")
    suspend fun reverseGeocodeLocation(
        @Query("lat") latitude: Double,
        @Query("lon") longitude: Double,
        @Query("limit") limit: Int = 5,
        @Query("appid") apiKey: String
    ): List<OwmGeoItem>

    /**
     * Searches geographical locations matching a city or place query string.
     */
    @GET("geo/1.0/direct")
    suspend fun searchLocationsByName(
        @Query("q") query: String,
        @Query("limit") limit: Int = 5,
        @Query("appid") apiKey: String
    ): List<OwmGeoItem>

    /**
     * Fetches real-time national/government severe weather alerts from OpenWeatherMap One Call 3.0.
     */
    @GET("data/3.0/onecall")
    suspend fun getOneCallAlerts(
        @Query("lat") latitude: Double,
        @Query("lon") longitude: Double,
        @Query("exclude") exclude: String = "minutely,hourly,daily",
        @Query("units") units: String = "metric",
        @Query("appid") apiKey: String
    ): OwmOneCallResponse

    /**
     * Legacy fallback endpoint for OpenWeatherMap One Call 2.5 severe weather alerts.
     */
    @GET("data/2.5/onecall")
    suspend fun getOneCallAlertsLegacy(
        @Query("lat") latitude: Double,
        @Query("lon") longitude: Double,
        @Query("exclude") exclude: String = "minutely,hourly,daily",
        @Query("units") units: String = "metric",
        @Query("appid") apiKey: String
    ): OwmOneCallResponse

    companion object {
        private const val DEFAULT_BASE_URL = "https://api.openweathermap.org/"

        fun create(
            baseUrl: String = DEFAULT_BASE_URL,
            customOkHttpClient: OkHttpClient? = null
        ): RealtimeWeatherService {
            val moshi = Moshi.Builder()
                .addLast(KotlinJsonAdapterFactory())
                .build()

            val ipv4Dns = object : Dns {
                override fun lookup(hostname: String): List<InetAddress> {
                    return Dns.SYSTEM.lookup(hostname).sortedBy { it !is Inet4Address }
                }
            }

            val client = customOkHttpClient ?: OkHttpClient.Builder()
                .dns(ipv4Dns)
                .connectTimeout(25, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .writeTimeout(25, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .addInterceptor(HttpLoggingInterceptor().apply {
                    level = HttpLoggingInterceptor.Level.BASIC
                })
                .build()

            return Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(RealtimeWeatherService::class.java)
        }
    }
}
