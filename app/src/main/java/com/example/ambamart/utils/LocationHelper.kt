package com.example.ambamart.utils

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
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

    /**
     * Finds the nearest Indomaret from OpenStreetMap as (name, lat, lng), sorted by distance.
     * Tries Overpass first, then Nominatim (public Overpass servers are often overloaded).
     * Blocking network calls: run off the main thread. Empty list if both fail.
     */
    fun fetchNearbyMinimarkets(lat: Double, lng: Double): List<Triple<String, Double, Double>> {
        val results = try {
            fetchFromOverpass(lat, lng).ifEmpty { fetchFromNominatim(lat, lng) }
        } catch (e: Exception) {
            Log.w("Ambamart", "Overpass failed, trying Nominatim: ${e.message}")
            try {
                fetchFromNominatim(lat, lng)
            } catch (e: Exception) {
                Log.w("Ambamart", "Nominatim failed: ${e.message}")
                emptyList()
            }
        }
        return results.sortedBy { calculateDistanceKm(lat, lng, it.second, it.third) }
    }

    private fun fetchFromOverpass(lat: Double, lng: Double): List<Triple<String, Double, Double>> {
        val query = "[out:json][timeout:10];" +
                "nwr(around:3000,$lat,$lng)[\"shop\"=\"convenience\"][\"name\"~\"Indomaret\",i];" +
                "out center 20;"
        val conn = openConnection("https://overpass-api.de/api/interpreter")
        conn.requestMethod = "POST"
        conn.doOutput = true
        conn.outputStream.use { it.write(("data=" + URLEncoder.encode(query, "UTF-8")).toByteArray()) }
        val elements = JSONObject(readBody(conn)).getJSONArray("elements")
        return (0 until elements.length()).mapNotNull { i ->
            val e = elements.getJSONObject(i)
            val point = e.optJSONObject("center") ?: e
            if (!point.has("lat")) return@mapNotNull null
            val name = e.optJSONObject("tags")?.optString("name").orEmpty().ifBlank { "Indomaret" }
            Triple(name, point.getDouble("lat"), point.getDouble("lon"))
        }
    }

    private fun fetchFromNominatim(lat: Double, lng: Double): List<Triple<String, Double, Double>> {
        val d = 0.027 // ~3 km box around the user
        val conn = openConnection(
            "https://nominatim.openstreetmap.org/search?q=indomaret&format=jsonv2&limit=10&bounded=1" +
                    "&viewbox=${lng - d},${lat + d},${lng + d},${lat - d}"
        )
        val results = JSONArray(readBody(conn))
        return (0 until results.length()).map { i ->
            val e = results.getJSONObject(i)
            Triple(e.optString("name").ifBlank { "Indomaret" }, e.getString("lat").toDouble(), e.getString("lon").toDouble())
        }
    }

    private fun openConnection(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("User-Agent", "AmbamartApp/1.0 (Android; Mobile)")
        }

    private fun readBody(conn: HttpURLConnection): String {
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) error("HTTP ${conn.responseCode}")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
