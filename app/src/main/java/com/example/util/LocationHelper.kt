package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Utility for checking foreground location permissions and obtaining
 * the user's current geographical coordinates cleanly without Play Services lock-in.
 */
object LocationHelper {

    val REQUIRED_LOCATION_PERMISSIONS = arrayOf(
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.ACCESS_FINE_LOCATION
    )

    fun hasLocationPermission(context: Context): Boolean {
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return hasCoarse || hasFine
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentCoordinates(context: Context): Pair<Double, Double>? {
        return LocationManager(context).fetchCurrentCoordinates()?.let {
            it.latitude to it.longitude
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun getPlatformCoordinates(context: Context): Pair<Double, Double>? {
        if (!hasLocationPermission(context)) return null

        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return null

        // 1. Check most accurate recent last-known fix across available providers
        val candidateProviders = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }.filter { provider ->
            runCatching { locationManager.isProviderEnabled(provider) }.getOrDefault(false)
        }

        val bestLastKnown = candidateProviders
            .mapNotNull { provider ->
                runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
            }
            .maxByOrNull { it.time }

        if (bestLastKnown != null) {
            return bestLastKnown.latitude to bestLastKnown.longitude
        }

        // 2. Request a single fresh location fix with a 6-second timeout
        val activeProvider = candidateProviders.firstOrNull() ?: return null
        val freshLocation: Location? = withTimeoutOrNull(6000L) {
            suspendCancellableCoroutine { continuation ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val cancellationSignal = android.os.CancellationSignal()
                    continuation.invokeOnCancellation { cancellationSignal.cancel() }
                    runCatching {
                        locationManager.getCurrentLocation(
                            activeProvider,
                            cancellationSignal,
                            context.mainExecutor
                        ) { loc ->
                            if (continuation.isActive) {
                                continuation.resume(loc)
                            }
                        }
                    }.onFailure {
                        if (continuation.isActive) continuation.resume(null)
                    }
                } else {
                    @Suppress("DEPRECATION")
                    val listener = object : LocationListener {
                        override fun onLocationChanged(location: Location) {
                            locationManager.removeUpdates(this)
                            if (continuation.isActive) continuation.resume(location)
                        }
                        @Deprecated("Deprecated in Java")
                        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                        override fun onProviderEnabled(provider: String) {}
                        override fun onProviderDisabled(provider: String) {}
                    }
                    continuation.invokeOnCancellation {
                        runCatching { locationManager.removeUpdates(listener) }
                    }
                    runCatching {
                        @Suppress("DEPRECATION")
                        locationManager.requestSingleUpdate(activeProvider, listener, Looper.getMainLooper())
                    }.onFailure {
                        if (continuation.isActive) continuation.resume(null)
                    }
                }
            }
        }

        return freshLocation?.let { it.latitude to it.longitude }
    }
}
