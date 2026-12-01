package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import androidx.core.content.ContextCompat
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

data class UserCoordinates(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float? = null,
    val source: String = "fused"
)

/**
 * LocationManager powered by Google Play Services [FusedLocationProviderClient]
 * to retrieve the user's current coordinates for accurate weather reporting,
 * with graceful fallback to Android platform location providers.
 */
class LocationManager(
    private val context: Context,
    private val fusedLocationClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context.applicationContext)
) {

    fun hasLocationPermission(): Boolean {
        return LocationHelper.hasLocationPermission(context)
    }

    fun hasFineLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Fetches the user's current coordinates using FusedLocationProviderClient
     * (recent lastLocation or fresh getCurrentLocation request), falling back
     * to platform LocationManager if Play Services is unavailable.
     */
    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentCoordinates(timeoutMs: Long = 8_000L): UserCoordinates? {
        if (!hasLocationPermission()) return null

        // 1. Try fresh/recent location via Play Services FusedLocationProviderClient
        val fusedCoords = withTimeoutOrNull(timeoutMs) {
            fetchFromFusedClient()
        }
        if (fusedCoords != null) {
            return fusedCoords
        }

        // 2. Fallback to Android system LocationManager (useful on non-GMS / AOSP targets)
        return LocationHelper.getPlatformCoordinates(context)?.let { (lat, lon) ->
            UserCoordinates(
                latitude = lat,
                longitude = lon,
                accuracyMeters = null,
                source = "platform"
            )
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun fetchFromFusedClient(): UserCoordinates? {
        val lastKnown = runCatching { awaitLastLocation() }.getOrNull()
        val fiveMinutesMs = 5 * 60 * 1000L
        if (lastKnown != null && (System.currentTimeMillis() - lastKnown.time) <= fiveMinutesMs) {
            return lastKnown.toUserCoordinates("fused_last_known")
        }

        val fresh = runCatching { awaitFreshFusedLocation() }.getOrNull()
        if (fresh != null) {
            return fresh.toUserCoordinates("fused_current")
        }

        return lastKnown?.toUserCoordinates("fused_last_known")
    }

    @SuppressLint("MissingPermission")
    private suspend fun awaitLastLocation(): Location? =
        suspendCancellableCoroutine { continuation ->
            fusedLocationClient.lastLocation
                .addOnSuccessListener { location ->
                    if (continuation.isActive) continuation.resume(location)
                }
                .addOnFailureListener {
                    if (continuation.isActive) continuation.resume(null)
                }
                .addOnCanceledListener {
                    if (continuation.isActive) continuation.resume(null)
                }
        }

    @SuppressLint("MissingPermission")
    private suspend fun awaitFreshFusedLocation(): Location? =
        suspendCancellableCoroutine { continuation ->
            val cts = CancellationTokenSource()
            continuation.invokeOnCancellation { cts.cancel() }

            val priority = if (hasFineLocationPermission()) {
                Priority.PRIORITY_HIGH_ACCURACY
            } else {
                Priority.PRIORITY_BALANCED_POWER_ACCURACY
            }

            val request = CurrentLocationRequest.Builder()
                .setPriority(priority)
                .setDurationMillis(6_000L)
                .setMaxUpdateAgeMillis(60_000L)
                .build()

            fusedLocationClient.getCurrentLocation(request, cts.token)
                .addOnSuccessListener { location ->
                    if (continuation.isActive) continuation.resume(location)
                }
                .addOnFailureListener {
                    if (continuation.isActive) continuation.resume(null)
                }
                .addOnCanceledListener {
                    if (continuation.isActive) continuation.resume(null)
                }
        }

    private fun Location.toUserCoordinates(source: String): UserCoordinates =
        UserCoordinates(
            latitude = latitude,
            longitude = longitude,
            accuracyMeters = if (hasAccuracy()) accuracy else null,
            source = source
        )
}
