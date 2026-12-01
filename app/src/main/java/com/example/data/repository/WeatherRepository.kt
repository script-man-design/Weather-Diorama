package com.example.data.repository

import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.example.data.api.ApiClient
import com.example.data.model.AlertSeverity
import com.example.data.model.CityLocation
import com.example.data.model.DailyItem
import com.example.data.model.HourlyItem
import com.example.data.model.OwmForecastResponse
import com.example.data.model.OwmWeatherAlert
import com.example.data.model.OwmWeatherResponse
import com.example.data.model.SevereWeatherAlert
import com.example.data.model.WeatherInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import java.io.IOException
import java.net.SocketTimeoutException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.SimpleTimeZone
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "WeatherRepository"

class WeatherRepository {

    private val weatherCache = ConcurrentHashMap<String, WeatherInfo>()

    val defaultCities: List<CityLocation> = listOf(
        CityLocation(
            id = "tokyo",
            name = "Tokyo",
            country = "Japan",
            latitude = 35.6762,
            longitude = 139.6503,
            defaultDrawableRes = R.drawable.diorama_tokyo,
            iconicLandmarks = listOf(
                "Tokyo Tower",
                "Senso-ji Pagoda",
                "Shibuya Crossing",
                "Modern High-rises",
                "Cherry Blossom Garden"
            )
        ),
        CityLocation(
            id = "paris",
            name = "Paris",
            country = "France",
            latitude = 48.8566,
            longitude = 2.3522,
            defaultDrawableRes = R.drawable.diorama_paris,
            iconicLandmarks = listOf(
                "Eiffel Tower",
                "Arc de Triomphe",
                "Louvre Pyramid",
                "Seine River & Bridges",
                "Haussmann Mansions"
            )
        ),
        CityLocation(
            id = "newyork",
            name = "New York",
            country = "United States",
            latitude = 40.7128,
            longitude = -74.0060,
            defaultDrawableRes = R.drawable.diorama_newyork,
            iconicLandmarks = listOf(
                "Empire State Building",
                "Chrysler Building",
                "Statue of Liberty",
                "Brooklyn Bridge",
                "Yellow Cabs & Brownstones"
            )
        ),
        CityLocation(
            id = "london",
            name = "London",
            country = "United Kingdom",
            latitude = 51.5074,
            longitude = -0.1278,
            defaultDrawableRes = null,
            iconicLandmarks = listOf(
                "Big Ben & Parliament",
                "Tower Bridge",
                "London Eye",
                "The Shard",
                "Red Double-Decker Buses"
            )
        ),
        CityLocation(
            id = "cairo",
            name = "Cairo",
            country = "Egypt",
            latitude = 30.0444,
            longitude = 31.2357,
            defaultDrawableRes = null,
            iconicLandmarks = listOf(
                "Pyramids of Giza",
                "Cairo Tower",
                "Nile River Feluccas",
                "Saladin Citadel",
                "Historic Minarets"
            )
        ),
        CityLocation(
            id = "sydney",
            name = "Sydney",
            country = "Australia",
            latitude = -33.8688,
            longitude = 151.2093,
            defaultDrawableRes = null,
            iconicLandmarks = listOf(
                "Sydney Opera House",
                "Harbour Bridge",
                "Circular Quay Ferries",
                "Coastal Cliffs",
                "Sydney Tower"
            )
        )
    )

    fun getOwmApiKey(): String {
        return try {
            BuildConfig.OPENWEATHERMAP_API_KEY.trim()
        } catch (e: Throwable) {
            ""
        }
    }

    fun isOwmKeyConfigured(): Boolean {
        val key = getOwmApiKey()
        return key.isNotBlank() &&
                key != "YOUR_OPENWEATHERMAP_API_KEY" &&
                key != "MY_OPENWEATHERMAP_API_KEY" &&
                key != "null"
    }

    suspend fun searchCities(query: String, offlineMode: Boolean = false): List<CityLocation> {
        val trimmed = query.trim()
        if (trimmed.length < 2) return emptyList()

        if (offlineMode) {
            val lowered = trimmed.lowercase(Locale.ROOT)
            val cachedLocations = weatherCache.values.map { it.location }
            val candidates = (defaultCities + cachedLocations).distinctBy { it.id }
            return candidates.filter { city ->
                city.name.lowercase(Locale.ROOT).contains(lowered) ||
                    city.country.lowercase(Locale.ROOT).contains(lowered) ||
                    city.iconicLandmarks.any { it.lowercase(Locale.ROOT).contains(lowered) }
            }
        }

        if (isOwmKeyConfigured()) {
            try {
                val apiKey = getOwmApiKey()
                val owmResults = ApiClient.openWeatherMapApi.searchLocations(
                    query = trimmed,
                    limit = 6,
                    apiKey = apiKey
                )
                if (owmResults.isNotEmpty()) {
                    return owmResults.map { item ->
                        val stateStr = if (!item.state.isNullOrBlank() && item.state != item.name) ", ${item.state}" else ""
                        val countryStr = item.country ?: ""
                        CityLocation(
                            id = "${item.lat}_${item.lon}",
                            name = item.name,
                            country = if (countryStr.isNotBlank()) "$countryStr$stateStr" else stateStr.trimStart(',', ' '),
                            latitude = item.lat,
                            longitude = item.lon,
                            defaultDrawableRes = null,
                            iconicLandmarks = inferLandmarksForCity(item.name)
                        )
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "OpenWeatherMap geocoding error, falling back to Open-Meteo", e)
            }
        }

        // Fallback / standard geocoding
        val response = ApiClient.geocodingApi.searchLocations(name = trimmed, count = 6)
        val results = response.results ?: return emptyList()
        return results.map { item ->
            val countryStr = item.country ?: ""
            val stateStr = if (!item.admin1.isNullOrBlank() && item.admin1 != item.name) ", ${item.admin1}" else ""
            CityLocation(
                id = "${item.id}",
                name = item.name,
                country = if (countryStr.isNotBlank()) "$countryStr$stateStr" else stateStr.trimStart(',', ' '),
                latitude = item.latitude,
                longitude = item.longitude,
                defaultDrawableRes = null,
                iconicLandmarks = inferLandmarksForCity(item.name)
            )
        }
    }

    suspend fun resolveCityFromCoordinates(
        latitude: Double,
        longitude: Double,
        offlineMode: Boolean = false
    ): CityLocation {
        if (offlineMode) {
            val nearestPreset = defaultCities.minByOrNull { city ->
                val dLat = city.latitude - latitude
                val dLon = city.longitude - longitude
                dLat * dLat + dLon * dLon
            }
            if (nearestPreset != null) {
                val dLat = nearestPreset.latitude - latitude
                val dLon = nearestPreset.longitude - longitude
                if (dLat * dLat + dLon * dLon <= 2.25) {
                    return nearestPreset
                }
            }
            val coordLabel = String.format(Locale.US, "%.2f°, %.2f°", latitude, longitude)
            return CityLocation(
                id = "gps_${latitude}_${longitude}",
                name = "Offline Location",
                country = coordLabel,
                latitude = latitude,
                longitude = longitude,
                defaultDrawableRes = null,
                iconicLandmarks = inferLandmarksForCity("My Location")
            )
        }

        if (isOwmKeyConfigured()) {
            try {
                val apiKey = getOwmApiKey()
                val matches = ApiClient.openWeatherMapApi.reverseGeocodeLocation(
                    latitude = latitude,
                    longitude = longitude,
                    limit = 1,
                    apiKey = apiKey
                )
                val first = matches.firstOrNull()
                if (first != null && first.name.isNotBlank()) {
                    val stateStr = if (!first.state.isNullOrBlank() && first.state != first.name) ", ${first.state}" else ""
                    val countryStr = first.country ?: ""
                    return CityLocation(
                        id = "gps_${latitude}_${longitude}",
                        name = first.name,
                        country = if (countryStr.isNotBlank()) "$countryStr$stateStr" else stateStr.trimStart(',', ' '),
                        latitude = latitude,
                        longitude = longitude,
                        defaultDrawableRes = null,
                        iconicLandmarks = inferLandmarksForCity(first.name)
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "Reverse geocoding failed, using coordinate label", e)
            }
        }

        val coordLabel = String.format(Locale.US, "%.2f°, %.2f°", latitude, longitude)
        return CityLocation(
            id = "gps_${latitude}_${longitude}",
            name = "My Location",
            country = coordLabel,
            latitude = latitude,
            longitude = longitude,
            defaultDrawableRes = null,
            iconicLandmarks = inferLandmarksForCity("My Location")
        )
    }

    suspend fun fetchWeather(location: CityLocation, offlineMode: Boolean = false): WeatherInfo {
        if (offlineMode) {
            weatherCache[location.id]?.let { cached ->
                val cleanSource = cached.weatherSource
                    .removePrefix("Offline Cache (")
                    .removeSuffix(")")
                return cached.copy(
                    weatherSource = "Offline Cache ($cleanSource)",
                    isOwmLive = false
                )
            }
            val localSnapshot = buildOfflineWeatherSnapshot(location)
            weatherCache[location.id] = localSnapshot
            return localSnapshot
        }

        if (isOwmKeyConfigured()) {
            try {
                val owmInfo = retryOnNetworkTimeout {
                    fetchWeatherFromOpenWeatherMap(location)
                }
                weatherCache[location.id] = owmInfo
                return owmInfo
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "OpenWeatherMap request failed (${e.javaClass.simpleName}), falling back to Open-Meteo")
                return try {
                    val fallback = retryOnNetworkTimeout {
                        fetchWeatherFromOpenMeteo(location)
                    }.copy(
                        weatherSource = "Open-Meteo (OpenWeatherMap unavailable)",
                        isOwmLive = false
                    )
                    weatherCache[location.id] = fallback
                    fallback
                } catch (fallbackEx: CancellationException) {
                    throw fallbackEx
                } catch (fallbackEx: Exception) {
                    weatherCache[location.id]?.let { cached ->
                        return cached.copy(weatherSource = "${cached.weatherSource} (Cached)")
                    }
                    throw fallbackEx
                }
            }
        }

        // Key is not yet configured by user in Secrets panel
        return try {
            val fallback = retryOnNetworkTimeout {
                fetchWeatherFromOpenMeteo(location)
            }.copy(
                weatherSource = "Open-Meteo (Configure OPENWEATHERMAP_API_KEY in Secrets panel)",
                isOwmLive = false
            )
            weatherCache[location.id] = fallback
            fallback
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            weatherCache[location.id]?.let { cached ->
                return cached.copy(weatherSource = "${cached.weatherSource} (Cached)")
            }
            throw e
        }
    }

    private suspend fun <T> retryOnNetworkTimeout(
        maxAttempts: Int = 2,
        delayMillis: Long = 600L,
        block: suspend () -> T
    ): T {
        var lastError: Exception? = null
        repeat(maxAttempts) { attempt ->
            try {
                return block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: SocketTimeoutException) {
                lastError = e
                Log.w(TAG, "Network timeout on attempt ${attempt + 1}/$maxAttempts: ${e.message}")
                if (attempt + 1 < maxAttempts) delay(delayMillis * (attempt + 1))
            } catch (e: IOException) {
                lastError = e
                Log.w(TAG, "Transient network IO error on attempt ${attempt + 1}/$maxAttempts: ${e.message}")
                if (attempt + 1 < maxAttempts) delay(delayMillis * (attempt + 1))
            }
        }
        throw lastError ?: IllegalStateException("Weather request failed")
    }

    suspend fun fetchSevereWeatherAlerts(
        location: CityLocation,
        timezoneOffsetSeconds: Int? = null,
        offlineMode: Boolean = false
    ): List<SevereWeatherAlert> {
        if (offlineMode) {
            return weatherCache[location.id]?.severeAlerts.orEmpty()
        }
        if (!isOwmKeyConfigured()) return emptyList()
        val apiKey = getOwmApiKey()

        val oneCallAlerts = fetchOneCallAlertsSafe(
            latitude = location.latitude,
            longitude = location.longitude,
            apiKey = apiKey,
            fallbackTzOffset = timezoneOffsetSeconds
        )
        if (oneCallAlerts.isNotEmpty()) {
            return oneCallAlerts
        }

        // If One Call 3.0/2.5 returned no alerts (or key is 2.5-only), inspect live OWM 2.5 telemetry
        return try {
            val cur = ApiClient.openWeatherMapApi.getCurrentWeather(
                lat = location.latitude,
                lon = location.longitude,
                units = "metric",
                apiKey = apiKey
            )
            evaluateLiveOwmSevereConditions(cur, location.name)
        } catch (e: Exception) {
            Log.w(TAG, "Real-time alert telemetry check failed for ${location.name}", e)
            emptyList()
        }
    }

    private suspend fun fetchOneCallAlertsSafe(
        latitude: Double,
        longitude: Double,
        apiKey: String,
        fallbackTzOffset: Int?
    ): List<SevereWeatherAlert> {
        val response = try {
            ApiClient.openWeatherMapApi.getOneCallAlerts(
                latitude = latitude,
                longitude = longitude,
                apiKey = apiKey
            )
        } catch (e: Exception) {
            Log.d(TAG, "OWM One Call 3.0 alerts unavailable (${e.message}), trying 2.5 one call")
            try {
                ApiClient.openWeatherMapApi.getOneCallAlertsLegacy(
                    latitude = latitude,
                    longitude = longitude,
                    apiKey = apiKey
                )
            } catch (legacyEx: Exception) {
                Log.d(TAG, "OWM One Call 2.5 alerts unavailable (${legacyEx.message})")
                null
            }
        } ?: return emptyList()

        val tzOffset = response.timezoneOffset ?: fallbackTzOffset
        return response.alerts.orEmpty()
            .filter { it.event.isNotBlank() }
            .map { mapOwmAlertToDomain(it, tzOffset) }
            .sortedByDescending { it.severity.ordinal }
    }

    private suspend fun fetchWeatherFromOpenWeatherMap(location: CityLocation): WeatherInfo = coroutineScope {
        val apiKey = getOwmApiKey()
        val curDeferred = async {
            ApiClient.openWeatherMapApi.getCurrentWeather(
                lat = location.latitude,
                lon = location.longitude,
                units = "metric",
                apiKey = apiKey
            )
        }
        val forecastDeferred = async {
            ApiClient.openWeatherMapApi.getForecast(
                lat = location.latitude,
                lon = location.longitude,
                units = "metric",
                apiKey = apiKey
            )
        }
        val alertsDeferred = async {
            fetchOneCallAlertsSafe(
                latitude = location.latitude,
                longitude = location.longitude,
                apiKey = apiKey,
                fallbackTzOffset = null
            )
        }

        val cur = curDeferred.await()
        val forecast = forecastDeferred.await()
        val oneCallAlerts = alertsDeferred.await()

        val firstWeather = cur.weather?.firstOrNull()
        val owmCode = firstWeather?.id ?: 800
        val unifiedCode = mapOwmCodeToUnified(owmCode)
        val isDay = cur.weather?.firstOrNull()?.icon?.endsWith("d") ?: true
        val conditionDesc = firstWeather?.description?.replaceFirstChar { it.uppercase() }
            ?: getWeatherDescription(unifiedCode, isDay)

        val tzOffset = cur.timezone
        val sunrise = cur.sys?.sunrise?.let { formatTimestampTime(it, tzOffset) } ?: "06:00 AM"
        val sunset = cur.sys?.sunset?.let { formatTimestampTime(it, tzOffset) } ?: "07:30 PM"

        // Map hourly forecast from OWM 3-hour forecast slots
        val hourlyItems = mutableListOf<HourlyItem>()
        // First entry: current
        hourlyItems.add(
            HourlyItem(
                timeIso = cur.dt.toString(),
                displayHour = "Now",
                temperature = cur.main?.temp ?: 20.0,
                weatherCode = unifiedCode,
                conditionDescription = conditionDesc,
                precipitationProb = 0
            )
        )

        val forecastList = forecast.list.orEmpty()
        forecastList.take(8).forEach { item ->
            val code = mapOwmCodeToUnified(item.weather?.firstOrNull()?.id ?: 800)
            val desc = item.weather?.firstOrNull()?.description?.replaceFirstChar { it.uppercase() }
                ?: getWeatherDescription(code, true)
            val pop = ((item.pop ?: 0.0) * 100).toInt()

            hourlyItems.add(
                HourlyItem(
                    timeIso = item.dtTxt,
                    displayHour = formatTimestampHour(item.dt, false),
                    temperature = item.main?.temp ?: 20.0,
                    weatherCode = code,
                    conditionDescription = desc,
                    precipitationProb = pop
                )
            )
        }

        // Map daily forecast by grouping forecast entries by date
        val dailyMap = mutableMapOf<String, MutableList<Pair<Double, Int>>>()
        val dateDayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        forecastList.forEach { item ->
            val dateKey = dateDayFormat.format(Date(item.dt * 1000L))
            val list = dailyMap.getOrPut(dateKey) { mutableListOf() }
            list.add(Pair(item.main?.temp ?: 20.0, mapOwmCodeToUnified(item.weather?.firstOrNull()?.id ?: 800)))
        }

        val dailyItems = mutableListOf<DailyItem>()
        // Today from current
        val todayMin = minOf(cur.main?.tempMin ?: 18.0, cur.main?.temp ?: 20.0)
        val todayMax = maxOf(cur.main?.tempMax ?: 24.0, cur.main?.temp ?: 20.0)
        dailyItems.add(
            DailyItem(
                dateIso = dateDayFormat.format(Date(cur.dt * 1000L)),
                displayDay = "Today",
                weatherCode = unifiedCode,
                conditionDescription = conditionDesc,
                maxTemp = todayMax,
                minTemp = todayMin,
                uvIndex = 5.0
            )
        )

        dailyMap.entries.drop(1).take(5).forEachIndexed { idx, entry ->
            val temps = entry.value.map { it.first }
            val codes = entry.value.map { it.second }
            val minT = temps.minOrNull() ?: 15.0
            val maxT = temps.maxOrNull() ?: 25.0
            val code = codes.firstOrNull() ?: 0

            val parsedDate = dateDayFormat.parse(entry.key)
            val dayName = if (parsedDate != null) {
                SimpleDateFormat("EEE", Locale.US).format(parsedDate)
            } else "Day ${idx + 2}"

            dailyItems.add(
                DailyItem(
                    dateIso = entry.key,
                    displayDay = dayName,
                    weatherCode = code,
                    conditionDescription = getWeatherDescription(code, true),
                    maxTemp = maxT,
                    minTemp = minT,
                    uvIndex = 5.0
                )
            )
        }

        val telemetryAlerts = evaluateLiveOwmSevereConditions(cur, location.name)
        val mergedAlerts = (oneCallAlerts + telemetryAlerts)
            .distinctBy { it.event.lowercase(Locale.US) }
            .sortedByDescending { it.severity.ordinal }

        WeatherInfo(
            location = location,
            temperature = cur.main?.temp ?: 20.0,
            feelsLike = cur.main?.feelsLike ?: (cur.main?.temp ?: 20.0),
            weatherCode = unifiedCode,
            conditionDescription = conditionDesc,
            isDay = isDay,
            humidity = cur.main?.humidity ?: 50,
            windSpeed = (cur.wind?.speed ?: 4.0) * 3.6, // convert m/s to km/h
            windDirection = cur.wind?.deg ?: 0.0,
            precipitation = 0.0,
            cloudCover = cur.clouds?.all ?: 20,
            pressure = cur.main?.pressure ?: 1013.25,
            uvIndex = 5.0,
            sunrise = sunrise,
            sunset = sunset,
            hourlyForecast = hourlyItems,
            dailyForecast = dailyItems,
            weatherSource = "OpenWeatherMap API",
            isOwmLive = true,
            timezoneOffsetSeconds = tzOffset,
            severeAlerts = mergedAlerts
        )
    }

    private suspend fun fetchWeatherFromOpenMeteo(location: CityLocation): WeatherInfo {
        val response = ApiClient.weatherApi.getForecast(
            latitude = location.latitude,
            longitude = location.longitude
        )

        val cur = response.current
        val weatherCode = cur?.weatherCode ?: 0
        val isDay = (cur?.isDay ?: 1) == 1
        val condition = getWeatherDescription(weatherCode, isDay)

        val hourlyItems = mutableListOf<HourlyItem>()
        val hourly = response.hourly
        if (hourly != null && hourly.time.isNotEmpty()) {
            val count = minOf(24, hourly.time.size)
            for (i in 0 until count) {
                val timeStr = hourly.time[i]
                val temp = hourly.temperature2m.getOrElse(i) { 0.0 }
                val code = hourly.weatherCode.getOrElse(i) { 0 }
                val pop = hourly.precipitationProbability.getOrElse(i) { 0 }
                hourlyItems.add(
                    HourlyItem(
                        timeIso = timeStr,
                        displayHour = formatHour(timeStr, i == 0),
                        temperature = temp,
                        weatherCode = code,
                        conditionDescription = getWeatherDescription(code, true),
                        precipitationProb = pop
                    )
                )
            }
        }

        val dailyItems = mutableListOf<DailyItem>()
        val daily = response.daily
        if (daily != null && daily.time.isNotEmpty()) {
            val count = minOf(7, daily.time.size)
            for (i in 0 until count) {
                val dateStr = daily.time[i]
                val code = daily.weatherCode.getOrElse(i) { 0 }
                val maxT = daily.temperature2mMax.getOrElse(i) { 0.0 }
                val minT = daily.temperature2mMin.getOrElse(i) { 0.0 }
                val uv = daily.uvIndexMax.getOrElse(i) { 0.0 }
                dailyItems.add(
                    DailyItem(
                        dateIso = dateStr,
                        displayDay = formatDay(dateStr, i == 0),
                        weatherCode = code,
                        conditionDescription = getWeatherDescription(code, true),
                        maxTemp = maxT,
                        minTemp = minT,
                        uvIndex = uv
                    )
                )
            }
        }

        val sunriseStr = daily?.sunrise?.firstOrNull()?.let { formatTimeOnly(it) } ?: "06:15 AM"
        val sunsetStr = daily?.sunset?.firstOrNull()?.let { formatTimeOnly(it) } ?: "07:45 PM"

        return WeatherInfo(
            location = location,
            temperature = cur?.temperature2m ?: 20.0,
            feelsLike = cur?.apparentTemperature ?: (cur?.temperature2m ?: 20.0),
            weatherCode = weatherCode,
            conditionDescription = condition,
            isDay = isDay,
            humidity = (cur?.relativeHumidity2m ?: 50.0).toInt(),
            windSpeed = cur?.windSpeed10m ?: 12.0,
            windDirection = cur?.windDirection10m ?: 0.0,
            precipitation = cur?.precipitation ?: 0.0,
            cloudCover = (cur?.cloudCover ?: 20.0).toInt(),
            pressure = cur?.surfacePressure ?: 1013.25,
            uvIndex = daily?.uvIndexMax?.firstOrNull() ?: 5.0,
            sunrise = sunriseStr,
            sunset = sunsetStr,
            hourlyForecast = hourlyItems,
            dailyForecast = dailyItems,
            weatherSource = "Open-Meteo",
            isOwmLive = false
        )
    }

    private fun mapOwmCodeToUnified(owmId: Int): Int {
        return when (owmId) {
            in 200..232 -> 95 // Thunderstorm
            in 300..321 -> 53 // Drizzle
            500, 501 -> 61 // Slight/Moderate Rain
            502, 503, 504 -> 65 // Heavy Rain
            511 -> 66 // Freezing rain
            in 520..531 -> 80 // Rain showers
            600, 601 -> 71 // Slight/Moderate Snow
            602 -> 75 // Heavy Blizzard
            in 611..622 -> 85 // Snow showers
            in 701..781 -> 45 // Fog / Mist / Atmosphere
            800 -> 0 // Clear
            801 -> 1 // Mainly clear
            802 -> 2 // Partly cloudy
            803, 804 -> 3 // Overcast
            else -> 0
        }
    }

    private fun formatTimestampHour(seconds: Long, isNow: Boolean): String {
        if (isNow) return "Now"
        return try {
            val date = Date(seconds * 1000L)
            val formatter = SimpleDateFormat("ha", Locale.US)
            formatter.format(date).lowercase(Locale.US)
        } catch (e: Exception) {
            "12pm"
        }
    }

    private fun formatTimestampTime(seconds: Long, timezoneOffsetSeconds: Int? = null): String {
        return try {
            val date = Date(seconds * 1000L)
            val formatter = SimpleDateFormat("hh:mm a", Locale.US).apply {
                if (timezoneOffsetSeconds != null) {
                    timeZone = SimpleTimeZone(timezoneOffsetSeconds * 1000, "LOC")
                }
            }
            formatter.format(date)
        } catch (e: Exception) {
            "06:00 AM"
        }
    }

    private fun formatHour(isoString: String, isFirst: Boolean): String {
        if (isFirst) return "Now"
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US)
            val formatter = SimpleDateFormat("ha", Locale.US)
            val date = parser.parse(isoString)
            if (date != null) formatter.format(date).lowercase(Locale.US) else isoString.takeLast(5)
        } catch (e: Exception) {
            isoString.takeLast(5)
        }
    }

    private fun formatDay(isoString: String, isFirst: Boolean): String {
        if (isFirst) return "Today"
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val formatter = SimpleDateFormat("EEE", Locale.US)
            val date = parser.parse(isoString)
            if (date != null) formatter.format(date) else isoString
        } catch (e: Exception) {
            isoString
        }
    }

    private fun formatTimeOnly(isoString: String): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US)
            val formatter = SimpleDateFormat("hh:mm a", Locale.US)
            val date = parser.parse(isoString)
            if (date != null) formatter.format(date) else isoString.takeLast(5)
        } catch (e: Exception) {
            isoString.takeLast(5)
        }
    }

    fun inferLandmarksForCity(cityName: String): List<String> {
        val lower = cityName.lowercase(Locale.ROOT)
        return when {
            lower.contains("tokyo") -> listOf("Tokyo Tower", "Senso-ji Pagoda", "Shibuya Crossing", "Modern High-rises")
            lower.contains("paris") -> listOf("Eiffel Tower", "Arc de Triomphe", "Louvre Pyramid", "Seine River Bridges")
            lower.contains("new york") || lower.contains("nyc") -> listOf("Empire State Building", "Chrysler Building", "Statue of Liberty", "Brooklyn Bridge")
            lower.contains("london") -> listOf("Big Ben Clock Tower", "Tower Bridge", "London Eye", "The Shard")
            lower.contains("cairo") -> listOf("Pyramids of Giza", "Cairo Tower", "Nile Felucca Boats", "Saladin Citadel")
            lower.contains("sydney") -> listOf("Sydney Opera House", "Harbour Bridge", "Bondi Coastal Cliffs")
            lower.contains("rome") -> listOf("Colosseum", "St. Peter's Basilica", "Trevi Fountain", "Roman Forum")
            lower.contains("san francisco") -> listOf("Golden Gate Bridge", "Transamerica Pyramid", "Cable Cars", "Victorian Painted Ladies")
            lower.contains("dubai") -> listOf("Burj Khalifa", "Burj Al Arab", "Dubai Frame", "Marina Skyscrapers")
            lower.contains("singapore") -> listOf("Marina Bay Sands", "Gardens by the Bay Supertrees", "Merlion Fountain")
            lower.contains("rio") -> listOf("Christ the Redeemer", "Sugarloaf Mountain Cable Car", "Copacabana Beachfront")
            lower.contains("amsterdam") -> listOf("Canal Houses & Bridges", "Historic Windmills", "Bicycle Clusters", "Tulip Terraces")
            lower.contains("barcelona") -> listOf("Sagrada Familia", "Park Güell Mosaics", "Casa Batlló", "Gothic Quarter")
            lower.contains("berlin") -> listOf("Brandenburg Gate", "Berlin TV Tower (Fernsehturm)", "Reichstag Dome")
            else -> listOf(
                "Historic City Square",
                "Signature Cathedral & Clock Tower",
                "Grand Civic Hall & Promenades",
                "Iconic Skyline & Bridges"
            )
        }
    }

    fun buildOfflineWeatherSnapshot(location: CityLocation): WeatherInfo {
        val key = location.id.lowercase(Locale.ROOT)
        val nameLower = location.name.lowercase(Locale.ROOT)

        data class OfflinePreset(
            val tempC: Double,
            val code: Int,
            val humidity: Int,
            val windKmh: Double,
            val cloudCover: Int,
            val pressure: Double,
            val tzOffsetSec: Int
        )

        val preset = when {
            key == "tokyo" || nameLower.contains("tokyo") ->
                OfflinePreset(tempC = 19.0, code = 1, humidity = 58, windKmh = 11.0, cloudCover = 20, pressure = 1016.0, tzOffsetSec = 9 * 3600)
            key == "paris" || nameLower.contains("paris") ->
                OfflinePreset(tempC = 15.0, code = 2, humidity = 66, windKmh = 14.0, cloudCover = 45, pressure = 1014.0, tzOffsetSec = 1 * 3600)
            key == "newyork" || nameLower.contains("new york") ->
                OfflinePreset(tempC = 13.0, code = 61, humidity = 76, windKmh = 18.0, cloudCover = 75, pressure = 1009.0, tzOffsetSec = -5 * 3600)
            key == "london" || nameLower.contains("london") ->
                OfflinePreset(tempC = 11.0, code = 3, humidity = 80, windKmh = 16.0, cloudCover = 85, pressure = 1010.0, tzOffsetSec = 0)
            key == "cairo" || nameLower.contains("cairo") ->
                OfflinePreset(tempC = 28.0, code = 0, humidity = 32, windKmh = 13.0, cloudCover = 5, pressure = 1015.0, tzOffsetSec = 2 * 3600)
            key == "sydney" || nameLower.contains("sydney") ->
                OfflinePreset(tempC = 23.0, code = 1, humidity = 62, windKmh = 19.0, cloudCover = 25, pressure = 1018.0, tzOffsetSec = 10 * 3600)
            else -> {
                val latAbs = kotlin.math.abs(location.latitude)
                val baseTemp = (28.0 - latAbs * 0.35).coerceIn(-4.0, 32.0)
                OfflinePreset(
                    tempC = baseTemp,
                    code = if (latAbs > 55.0) 3 else 2,
                    humidity = 60,
                    windKmh = 12.0,
                    cloudCover = 35,
                    pressure = 1013.25,
                    tzOffsetSec = ((location.longitude / 15.0).toInt().coerceIn(-12, 12)) * 3600
                )
            }
        }

        val nowMs = System.currentTimeMillis()
        val solarInfo = com.example.util.SolarTimeHelper.calculateSolarInfoForCoordinates(
            latitude = location.latitude,
            longitude = location.longitude,
            nowMillis = nowMs,
            timezoneOffsetSeconds = preset.tzOffsetSec
        )
        val isDay = solarInfo.isDay
        val conditionDesc = getWeatherDescription(preset.code, isDay)

        val hourlyFormat = SimpleDateFormat("ha", Locale.US)
        val isoHourFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:00", Locale.US)
        val hourlyItems = (0 until 24).map { offset ->
            val slotMs = nowMs + offset * 3_600_000L
            val tempDelta = kotlin.math.sin((offset - 3) * Math.PI / 12.0) * 3.5
            val slotCode = if (offset in 10..14 && preset.code in listOf(2, 3)) 61 else preset.code
            val pop = when (getWeatherCategory(slotCode)) {
                "rain" -> 65
                "thunderstorm" -> 80
                "snow" -> 55
                "cloudy" -> 20
                else -> 5
            }
            HourlyItem(
                timeIso = isoHourFormat.format(Date(slotMs)),
                displayHour = if (offset == 0) "Now" else hourlyFormat.format(Date(slotMs)).lowercase(Locale.US),
                temperature = preset.tempC + tempDelta,
                weatherCode = slotCode,
                conditionDescription = getWeatherDescription(slotCode, isDay),
                precipitationProb = pop
            )
        }

        val dayNameFormat = SimpleDateFormat("EEE", Locale.US)
        val isoDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dailyItems = (0 until 7).map { dayOffset ->
            val dayMs = nowMs + dayOffset * 86_400_000L
            val drift = (dayOffset % 3 - 1) * 1.5
            val dayCode = if (dayOffset == 2 && preset.code == 1) 2 else preset.code
            DailyItem(
                dateIso = isoDateFormat.format(Date(dayMs)),
                displayDay = if (dayOffset == 0) "Today" else dayNameFormat.format(Date(dayMs)),
                weatherCode = dayCode,
                conditionDescription = getWeatherDescription(dayCode, true),
                maxTemp = preset.tempC + 4.0 + drift,
                minTemp = preset.tempC - 4.0 + drift,
                uvIndex = if (dayCode <= 1) 6.0 else 3.0
            )
        }

        return WeatherInfo(
            location = location,
            temperature = preset.tempC,
            feelsLike = preset.tempC - if (preset.windKmh > 15.0) 1.5 else 0.0,
            weatherCode = preset.code,
            conditionDescription = conditionDesc,
            isDay = isDay,
            humidity = preset.humidity,
            windSpeed = preset.windKmh,
            windDirection = 215.0,
            precipitation = if (getWeatherCategory(preset.code) == "rain") 1.8 else 0.0,
            cloudCover = preset.cloudCover,
            pressure = preset.pressure,
            uvIndex = if (isDay && preset.code <= 1) 5.5 else 1.5,
            sunrise = solarInfo.sunriseDisplay,
            sunset = solarInfo.sunsetDisplay,
            hourlyForecast = hourlyItems,
            dailyForecast = dailyItems,
            weatherSource = "Offline Mode (Local Telemetry)",
            isOwmLive = false,
            timezoneOffsetSeconds = preset.tzOffsetSec,
            severeAlerts = emptyList()
        )
    }

    companion object {
        fun mapOwmAlertToDomain(
            alert: OwmWeatherAlert,
            timezoneOffsetSeconds: Int? = null
        ): SevereWeatherAlert {
            val severity = classifyAlertSeverity(alert.event, alert.tags.orEmpty())
            val startStr = formatAlertTimestamp(alert.start, timezoneOffsetSeconds)
            val endStr = formatAlertTimestamp(alert.end, timezoneOffsetSeconds)
            val timeWindow = when {
                alert.start > 0L && alert.end > 0L -> "$startStr – $endStr"
                alert.end > 0L -> "Until $endStr"
                else -> "Active now"
            }
            val id = "${alert.event}_${alert.start}_${alert.senderName}".hashCode().toString()
            return SevereWeatherAlert(
                id = id,
                event = alert.event.trim(),
                senderName = alert.senderName.ifBlank { "OpenWeatherMap Alert Service" },
                description = alert.description.trim().ifBlank { "Severe weather bulletin active in this region." },
                startEpochSec = alert.start,
                endEpochSec = alert.end,
                timeWindowDisplay = timeWindow,
                tags = alert.tags.orEmpty().filter { it.isNotBlank() },
                severity = severity,
                isFromOneCallApi = true
            )
        }

        fun evaluateLiveOwmSevereConditions(
            cur: OwmWeatherResponse,
            cityName: String
        ): List<SevereWeatherAlert> {
            val alerts = mutableListOf<SevereWeatherAlert>()
            val firstWeather = cur.weather?.firstOrNull()
            val owmId = firstWeather?.id ?: 800
            val desc = firstWeather?.description?.replaceFirstChar { it.uppercase() } ?: ""
            val windKmh = (cur.wind?.speed ?: 0.0) * 3.6
            val tempC = cur.main?.temp ?: 20.0
            val visibilityM = cur.visibility ?: 10_000
            val dtSec = if (cur.dt > 0L) cur.dt else (System.currentTimeMillis() / 1000L)
            val endSec = dtSec + 3 * 3600L
            val window = "Live now – ${formatAlertTimestamp(endSec, cur.timezone)}"

            when (owmId) {
                781 -> alerts.add(
                    SevereWeatherAlert(
                        id = "owm_tornado_$dtSec",
                        event = "Tornado & Extreme Vortex Alert",
                        senderName = "OpenWeatherMap Live Telemetry",
                        description = "Active tornado conditions detected near $cityName ($desc). Seek sturdy shelter immediately.",
                        startEpochSec = dtSec,
                        endEpochSec = endSec,
                        timeWindowDisplay = window,
                        tags = listOf("Tornado", "Extreme Wind"),
                        severity = AlertSeverity.EXTREME,
                        isFromOneCallApi = false
                    )
                )
                771 -> alerts.add(
                    SevereWeatherAlert(
                        id = "owm_squall_$dtSec",
                        event = "Severe Squall Warning",
                        senderName = "OpenWeatherMap Live Telemetry",
                        description = "Violent squall gusts detected over $cityName ($desc).",
                        startEpochSec = dtSec,
                        endEpochSec = endSec,
                        timeWindowDisplay = window,
                        tags = listOf("Squall", "Wind"),
                        severity = AlertSeverity.WARNING,
                        isFromOneCallApi = false
                    )
                )
                in 200..232 -> {
                    val isHeavy = owmId in listOf(202, 212, 221, 232)
                    alerts.add(
                        SevereWeatherAlert(
                            id = "owm_thunder_$dtSec",
                            event = if (isHeavy) "Severe Thunderstorm Warning" else "Thunderstorm Advisory",
                            senderName = "OpenWeatherMap Live Telemetry",
                            description = "Active electrical storm ($desc) observed in $cityName. Expect lightning and gusty outflow.",
                            startEpochSec = dtSec,
                            endEpochSec = endSec,
                            timeWindowDisplay = window,
                            tags = listOf("Thunderstorm", "Lightning"),
                            severity = if (isHeavy) AlertSeverity.WARNING else AlertSeverity.WATCH,
                            isFromOneCallApi = false
                        )
                    )
                }
                502, 503, 504, 511, 522 -> alerts.add(
                    SevereWeatherAlert(
                        id = "owm_rain_$dtSec",
                        event = if (owmId == 511) "Freezing Rain & Ice Warning" else "Heavy Rainfall Warning",
                        senderName = "OpenWeatherMap Live Telemetry",
                        description = "Intense precipitation ($desc) reported for $cityName. Local flooding or slick roads possible.",
                        startEpochSec = dtSec,
                        endEpochSec = endSec,
                        timeWindowDisplay = window,
                        tags = listOf("Rain", if (owmId == 511) "Ice" else "Flood Risk"),
                        severity = AlertSeverity.WARNING,
                        isFromOneCallApi = false
                    )
                )
                602, 622 -> alerts.add(
                    SevereWeatherAlert(
                        id = "owm_snow_$dtSec",
                        event = "Heavy Snowstorm Warning",
                        senderName = "OpenWeatherMap Live Telemetry",
                        description = "Heavy snowfall ($desc) active in $cityName with reduced visibility.",
                        startEpochSec = dtSec,
                        endEpochSec = endSec,
                        timeWindowDisplay = window,
                        tags = listOf("Snow", "Blizzard"),
                        severity = AlertSeverity.WARNING,
                        isFromOneCallApi = false
                    )
                )
            }

            if (windKmh >= 55.0) {
                alerts.add(
                    SevereWeatherAlert(
                        id = "owm_wind_$dtSec",
                        event = if (windKmh >= 85.0) "Hurricane-Force Wind Warning" else "High Wind & Gale Warning",
                        senderName = "OpenWeatherMap Live Telemetry",
                        description = "Sustained winds of ${windKmh.toInt()} km/h measured in $cityName.",
                        startEpochSec = dtSec,
                        endEpochSec = endSec,
                        timeWindowDisplay = window,
                        tags = listOf("Wind", "${windKmh.toInt()} km/h"),
                        severity = if (windKmh >= 85.0) AlertSeverity.EXTREME else AlertSeverity.WARNING,
                        isFromOneCallApi = false
                    )
                )
            }

            if (tempC >= 38.0) {
                alerts.add(
                    SevereWeatherAlert(
                        id = "owm_heat_$dtSec",
                        event = "Extreme Heat Advisory",
                        senderName = "OpenWeatherMap Live Telemetry",
                        description = "Dangerously high surface temperature (${tempC.toInt()}°C) observed in $cityName.",
                        startEpochSec = dtSec,
                        endEpochSec = endSec,
                        timeWindowDisplay = window,
                        tags = listOf("Extreme Heat"),
                        severity = AlertSeverity.WARNING,
                        isFromOneCallApi = false
                    )
                )
            } else if (tempC <= -15.0) {
                alerts.add(
                    SevereWeatherAlert(
                        id = "owm_cold_$dtSec",
                        event = "Extreme Cold Advisory",
                        senderName = "OpenWeatherMap Live Telemetry",
                        description = "Severe freezing temperature (${tempC.toInt()}°C) observed in $cityName.",
                        startEpochSec = dtSec,
                        endEpochSec = endSec,
                        timeWindowDisplay = window,
                        tags = listOf("Extreme Cold"),
                        severity = AlertSeverity.WARNING,
                        isFromOneCallApi = false
                    )
                )
            }

            if (visibilityM in 1..300) {
                alerts.add(
                    SevereWeatherAlert(
                        id = "owm_fog_$dtSec",
                        event = "Dense Fog & Low Visibility Advisory",
                        senderName = "OpenWeatherMap Live Telemetry",
                        description = "Visibility dropped to ${visibilityM}m in $cityName. Exercise caution while traveling.",
                        startEpochSec = dtSec,
                        endEpochSec = endSec,
                        timeWindowDisplay = window,
                        tags = listOf("Fog", "${visibilityM}m Vis"),
                        severity = AlertSeverity.ADVISORY,
                        isFromOneCallApi = false
                    )
                )
            }

            return alerts
        }

        fun classifyAlertSeverity(event: String, tags: List<String> = emptyList()): AlertSeverity {
            val combined = (event + " " + tags.joinToString(" ")).lowercase(Locale.US)
            return when {
                combined.contains("tornado") ||
                    combined.contains("hurricane") ||
                    combined.contains("typhoon") ||
                    combined.contains("tsunami") ||
                    combined.contains("extreme") ||
                    combined.contains("emergency") ||
                    combined.contains("blizzard") -> AlertSeverity.EXTREME
                combined.contains("warning") ||
                    combined.contains("severe") ||
                    combined.contains("thunderstorm") ||
                    combined.contains("flood") ||
                    combined.contains("gale") -> AlertSeverity.WARNING
                combined.contains("watch") -> AlertSeverity.WATCH
                else -> AlertSeverity.ADVISORY
            }
        }

        private fun formatAlertTimestamp(epochSeconds: Long, timezoneOffsetSeconds: Int?): String {
            if (epochSeconds <= 0L) return "Now"
            return try {
                val formatter = SimpleDateFormat("MMM d, h:mm a", Locale.US).apply {
                    if (timezoneOffsetSeconds != null) {
                        timeZone = SimpleTimeZone(timezoneOffsetSeconds * 1000, "LOC")
                    }
                }
                formatter.format(Date(epochSeconds * 1000L))
            } catch (_: Exception) {
                "Active"
            }
        }

        fun getWeatherDescription(code: Int, isDay: Boolean): String {
            return when (code) {
                0 -> if (isDay) "Sunny & Clear" else "Clear Night"
                1 -> if (isDay) "Mostly Sunny" else "Mostly Clear"
                2 -> "Partly Cloudy"
                3 -> "Overcast"
                45, 48 -> "Dense Fog"
                51, 53, 55 -> "Light Drizzle"
                56, 57 -> "Freezing Drizzle"
                61 -> "Slight Rain"
                63 -> "Moderate Rain"
                65 -> "Heavy Rain"
                66, 67 -> "Freezing Rain"
                71 -> "Slight Snow"
                73 -> "Moderate Snow"
                75 -> "Heavy Blizzard"
                77 -> "Snow Grains"
                80, 81 -> "Scattered Showers"
                82 -> "Violent Rainstorm"
                85, 86 -> "Snow Showers"
                95 -> "Thunderstorm"
                96, 99 -> "Severe Thunderstorm & Hail"
                else -> "Fair Weather"
            }
        }

        fun getWeatherCategory(code: Int): String {
            return when (code) {
                0, 1 -> "clear"
                2, 3 -> "cloudy"
                45, 48 -> "fog"
                51, 53, 55, 61, 63, 65, 80, 81, 82 -> "rain"
                71, 73, 75, 77, 85, 86 -> "snow"
                95, 96, 99 -> "thunderstorm"
                else -> "clear"
            }
        }
    }
}
