package com.budscompanion.app.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import com.budscompanion.app.bluetooth.PermissionHelper
import com.budscompanion.app.data.LastKnownLocation
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Captures the phone's best available location and reverse-geocodes a readable street address
 * using Android's native LocationManager + Geocoder (zero API key or Play Services required).
 */
class LocationTracker(private val context: Context) {

    private val locationManager = context.getSystemService(LocationManager::class.java)

    @SuppressLint("MissingPermission")
    suspend fun captureCurrentLocation(deviceName: String): LastKnownLocation? {
        if (!PermissionHelper.hasLocation(context)) return null
        val lm = locationManager ?: return null

        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )

        var bestLocation: Location? = null
        for (provider in providers) {
            val candidate = runCatching { lm.getLastKnownLocation(provider) }.getOrNull() ?: continue
            if (bestLocation == null || candidate.time > bestLocation.time ||
                (candidate.accuracy < bestLocation.accuracy && (bestLocation.time - candidate.time) < 60_000L)
            ) {
                bestLocation = candidate
            }
        }

        val loc = bestLocation ?: return null
        val addressText = reverseGeocode(loc.latitude, loc.longitude)
            ?: String.format(Locale.US, "%.5f, %.5f", loc.latitude, loc.longitude)

        return LastKnownLocation(
            latitude = loc.latitude,
            longitude = loc.longitude,
            address = addressText,
            accuracyMeters = loc.accuracy,
            timestampMillis = System.currentTimeMillis(),
            deviceName = deviceName
        )
    }

    private suspend fun reverseGeocode(lat: Double, lon: Double): String? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { cont ->
                runCatching {
                    geocoder.getFromLocation(lat, lon, 1) { addresses ->
                        if (cont.isActive) {
                            cont.resume(addresses.firstOrNull()?.toReadableString())
                        }
                    }
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            }
        } else {
            runCatching {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()?.toReadableString()
            }.getOrNull()
        }
    }

    private fun Address.toReadableString(): String {
        val fullLine = getAddressLine(0)
        if (!fullLine.isNullOrBlank()) return fullLine
        return listOfNotNull(featureName, subLocality, locality, adminArea)
            .distinct()
            .joinToString(", ")
            .ifBlank { String.format(Locale.US, "%.5f, %.5f", latitude, longitude) }
    }
}
