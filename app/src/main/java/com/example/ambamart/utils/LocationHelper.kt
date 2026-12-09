package com.example.ambamart.utils

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlin.math.*

object LocationHelper {

    fun hasLocationPermission(context: Context): Boolean {
        return try {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        } catch (e: Exception) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun getCurrentLocation(
        context: Context,
        onSuccess: (latitude: Double, longitude: Double) -> Unit,
        onError: (String) -> Unit
    ) {
        try {
            if (!hasLocationPermission(context)) {
                onError("Izin lokasi belum diberikan. Silakan izinkan akses lokasi.")
                return
            }

            val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)

            // Try fresh location fix first with High Accuracy
            fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener { location: Location? ->
                    if (location != null) {
                        onSuccess(location.latitude, location.longitude)
                    } else {
                        // Fallback to lastLocation if getCurrentLocation returns null
                        fusedLocationClient.lastLocation
                            .addOnSuccessListener { lastLoc: Location? ->
                                if (lastLoc != null) {
                                    onSuccess(lastLoc.latitude, lastLoc.longitude)
                                } else {
                                    onError("GPS aktif namun belum dapat mengunci lokasi. Pastikan fitur Lokasi/GPS dinyalakan.")
                                }
                            }
                            .addOnFailureListener {
                                onError("Gagal mendapatkan lokasi GPS.")
                            }
                    }
                }
                .addOnFailureListener {
                    // Fallback to lastLocation on failure
                    fusedLocationClient.lastLocation
                        .addOnSuccessListener { lastLoc: Location? ->
                            if (lastLoc != null) {
                                onSuccess(lastLoc.latitude, lastLoc.longitude)
                            } else {
                                onError("Gagal mendapatkan lokasi GPS.")
                            }
                        }
                        .addOnFailureListener {
                            onError("Gagal mendapatkan lokasi GPS.")
                        }
                }
        } catch (e: Exception) {
            onError("Terjadi kesalahan sistem lokasi: ${e.message}")
        }
    }

    /**
     * Calculates the distance between two coordinates in kilometers using the Haversine formula.
     */
    fun calculateDistanceKm(
        lat1: Double, lon1: Double,
        lat2: Double, lon2: Double
    ): Double {
        return try {
            val r = 6371.0 // Earth radius in km
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2).pow(2.0) +
                    cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                    sin(dLon / 2).pow(2.0)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            val distance = r * c
            (distance * 10).roundToInt() / 10.0
        } catch (e: Exception) {
            1.0
        }
    }
}
