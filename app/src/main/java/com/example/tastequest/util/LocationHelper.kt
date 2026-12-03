package com.example.tastequest.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import java.util.Locale

object LocationHelper {

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun resolveCurrentPlaceName(context: Context): String? {
        if (!hasLocationPermission(context)) return null
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return null

        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )

        var bestLocation: Location? = null
        for (provider in providers) {
            val enabled = runCatching { locationManager.isProviderEnabled(provider) }.getOrDefault(false)
            if (!enabled) continue
            val loc = runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
            if (loc != null && (bestLocation == null || loc.accuracy < bestLocation.accuracy)) {
                bestLocation = loc
            }
        }

        val target = bestLocation ?: return null

        return try {
            val geocoder = Geocoder(context, Locale.forLanguageTag("id-ID"))
            val addresses = geocoder.getFromLocation(target.latitude, target.longitude, 1)
            val addr = addresses?.firstOrNull()
            if (addr != null) {
                listOfNotNull(
                    addr.featureName?.takeIf { !it.all { ch -> ch.isDigit() } },
                    addr.subLocality ?: addr.thoroughfare,
                    addr.locality ?: addr.subAdminArea
                ).distinct().joinToString(", ").ifBlank {
                    String.format(Locale.US, "%.4f, %.4f", target.latitude, target.longitude)
                }
            } else {
                String.format(Locale.US, "%.4f, %.4f", target.latitude, target.longitude)
            }
        } catch (_: Exception) {
            String.format(Locale.US, "%.4f, %.4f", target.latitude, target.longitude)
        }
    }
}
