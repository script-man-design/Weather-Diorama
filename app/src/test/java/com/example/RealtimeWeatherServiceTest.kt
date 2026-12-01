package com.example

import com.example.data.api.ApiClient
import com.example.data.api.RealtimeWeatherService
import org.junit.Assert.assertNotNull
import org.junit.Test
import retrofit2.http.GET
import retrofit2.http.Query
import kotlin.reflect.full.findAnnotation
import kotlin.reflect.full.functions

class RealtimeWeatherServiceTest {

    @Test
    fun verifyEndpointsDeclaredOnInterface() {
        val methods = RealtimeWeatherService::class.java.methods

        val methodNames = methods.map { it.name }
        assert(methodNames.contains("getCurrentWeatherByCoordinates")) {
            "Missing getCurrentWeatherByCoordinates"
        }
        assert(methodNames.contains("getCurrentWeatherByCity")) {
            "Missing getCurrentWeatherByCity"
        }
        assert(methodNames.contains("getCurrentWeatherByZip")) {
            "Missing getCurrentWeatherByZip"
        }
        assert(methodNames.contains("getForecastByCoordinates")) {
            "Missing getForecastByCoordinates"
        }
        assert(methodNames.contains("getAirPollutionByCoordinates")) {
            "Missing getAirPollutionByCoordinates"
        }
        assert(methodNames.contains("reverseGeocodeLocation")) {
            "Missing reverseGeocodeLocation"
        }
        assert(methodNames.contains("searchLocationsByName")) {
            "Missing searchLocationsByName"
        }
        assert(methodNames.contains("getOneCallAlerts")) {
            "Missing getOneCallAlerts"
        }
        assert(methodNames.contains("getOneCallAlertsLegacy")) {
            "Missing getOneCallAlertsLegacy"
        }
    }

    @Test
    fun verifyEndpointHttpAnnotations() {
        val currentWeatherCoordMethod = RealtimeWeatherService::class.java.methods
            .first { it.name == "getCurrentWeatherByCoordinates" }
        val getAnnotation = requireNotNull(currentWeatherCoordMethod.getAnnotation(GET::class.java)) {
            "getCurrentWeatherByCoordinates must have @GET annotation"
        }
        assert(getAnnotation.value == "data/2.5/weather") {
            "Expected @GET(\"data/2.5/weather\"), but was @GET(\"${getAnnotation.value}\")"
        }

        val forecastMethod = RealtimeWeatherService::class.java.methods
            .first { it.name == "getForecastByCoordinates" }
        val forecastGet = requireNotNull(forecastMethod.getAnnotation(GET::class.java)) {
            "getForecastByCoordinates must have @GET annotation"
        }
        assert(forecastGet.value == "data/2.5/forecast")

        val airPollutionMethod = RealtimeWeatherService::class.java.methods
            .first { it.name == "getAirPollutionByCoordinates" }
        val aqiGet = requireNotNull(airPollutionMethod.getAnnotation(GET::class.java)) {
            "getAirPollutionByCoordinates must have @GET annotation"
        }
        assert(aqiGet.value == "data/2.5/air_pollution")

        val reverseGeoMethod = RealtimeWeatherService::class.java.methods
            .first { it.name == "reverseGeocodeLocation" }
        val revGeoGet = requireNotNull(reverseGeoMethod.getAnnotation(GET::class.java)) {
            "reverseGeocodeLocation must have @GET annotation"
        }
        assert(revGeoGet.value == "geo/1.0/reverse")

        val oneCallMethod = RealtimeWeatherService::class.java.methods
            .first { it.name == "getOneCallAlerts" }
        val oneCallGet = requireNotNull(oneCallMethod.getAnnotation(GET::class.java)) {
            "getOneCallAlerts must have @GET annotation"
        }
        assert(oneCallGet.value == "data/3.0/onecall")

        val oneCallLegacyMethod = RealtimeWeatherService::class.java.methods
            .first { it.name == "getOneCallAlertsLegacy" }
        val oneCallLegacyGet = requireNotNull(oneCallLegacyMethod.getAnnotation(GET::class.java)) {
            "getOneCallAlertsLegacy must have @GET annotation"
        }
        assert(oneCallLegacyGet.value == "data/2.5/onecall")
    }

    @Test
    fun verifyFactoryAndApiClientAvailability() {
        val serviceInstance = RealtimeWeatherService.create()
        assertNotNull("RealtimeWeatherService.create() should instantiate service", serviceInstance)

        val apiService = ApiClient.realtimeWeatherService
        assertNotNull("ApiClient.realtimeWeatherService should be initialized", apiService)
    }
}
