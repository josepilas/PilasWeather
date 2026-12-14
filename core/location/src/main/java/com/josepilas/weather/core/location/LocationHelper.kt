package com.josepilas.weather.core.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Optional geolocation helper. The permission is requested ONLY when the user
 * taps "Use my location" — never at startup, never as a condition of use.
 * Manual search in feature:locations works with zero permissions granted.
 *
 * Uses the platform LocationManager only (no Play-services dependency) to keep
 * the APK small and the app functional on de-Googled devices — Pilas Weather's
 * privacy audience includes exactly those users.
 */
@Singleton
class LocationHelper @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * One-shot best-effort fix from the platform LocationManager:
     * last-known location across enabled providers. Returns null when
     * permission is missing or no provider has a fix (graceful, no crash).
     */
    suspend fun currentLocation(): LocationFix? = withContext(Dispatchers.IO) {
        if (!hasPermission()) return@withContext null

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return@withContext null
        val providers = runCatching { lm.getProviders(true) }.getOrNull().orEmpty()
        var best: android.location.Location? = null
        for (provider in providers) {
            val loc = runCatching { lm.getLastKnownLocation(provider) }.getOrNull() ?: continue
            if (best == null || loc.time > best.time) best = loc
        }
        best?.let { LocationFix(it.latitude, it.longitude) }
    }

    /** True when at least one location provider is enabled on the device. */
    fun isLocationEnabled(): Boolean {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) || lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }
            .getOrDefault(false)
    }
}

data class LocationFix(val latitude: Double, val longitude: Double)
