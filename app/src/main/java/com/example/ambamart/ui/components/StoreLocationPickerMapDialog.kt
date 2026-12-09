package com.example.ambamart.ui.components

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ambamart.ui.theme.*
import com.example.ambamart.utils.LocationHelper
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker

@Composable
fun StoreLocationPickerMapDialog(
    initialLatitude: Double,
    initialLongitude: Double,
    onLocationPicked: (lat: Double, lng: Double) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var pickedLat by remember { mutableDoubleStateOf(initialLatitude) }
    var pickedLng by remember { mutableDoubleStateOf(initialLongitude) }
    var isLocating by remember { mutableStateOf(false) }
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.any { it }) {
            isLocating = true
            LocationHelper.getCurrentLocation(
                context = context,
                onSuccess = { lat, lng ->
                    pickedLat = lat
                    pickedLng = lng
                    mapViewRef?.controller?.animateTo(GeoPoint(lat, lng))
                    mapViewRef?.controller?.setZoom(17.0)
                    isLocating = false
                },
                onError = { msg ->
                    isLocating = false
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            )
        } else {
            Toast.makeText(context, "Izin lokasi diperlukan untuk mengambil GPS saat ini", Toast.LENGTH_SHORT).show()
        }
    }

    fun triggerGps() {
        isLocating = true
        if (LocationHelper.hasLocationPermission(context)) {
            LocationHelper.getCurrentLocation(
                context = context,
                onSuccess = { lat, lng ->
                    pickedLat = lat
                    pickedLng = lng
                    mapViewRef?.controller?.animateTo(GeoPoint(lat, lng))
                    mapViewRef?.controller?.setZoom(17.0)
                    isLocating = false
                },
                onError = { msg ->
                    isLocating = false
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            )
        } else {
            isLocating = false
            locationPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocationOn, contentDescription = null, tint = AlfaRed)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Tentukan Lokasi Gerai Toko", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextPrimary)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Geser peta atau ketuk lokasi toko Anda untuk menaruh pin marker:",
                    fontSize = 11.sp,
                    color = TextSecondary
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, BorderGray, RoundedCornerShape(12.dp))
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            Configuration.getInstance().userAgentValue = "AmbamartApp/1.0 (Android; Mobile)"
                            MapView(ctx).apply {
                                setTileSource(EsriWorldStreetMapTileSource)
                                setMultiTouchControls(true)
                                controller.setZoom(16.0)
                                controller.setCenter(GeoPoint(pickedLat, pickedLng))

                                // Tap Receiver to pick coordinates
                                val eventsReceiver = object : MapEventsReceiver {
                                    override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                                        p?.let {
                                            pickedLat = it.latitude
                                            pickedLng = it.longitude
                                        }
                                        return true
                                    }

                                    override fun longPressHelper(p: GeoPoint?): Boolean {
                                        return false
                                    }
                                }
                                overlays.add(MapEventsOverlay(eventsReceiver))
                                mapViewRef = this
                            }
                        },
                        update = { mapView ->
                            // Remove previous markers (keep MapEventsOverlay at index 0)
                            if (mapView.overlays.size > 1) {
                                mapView.overlays.removeAt(1)
                            }

                            val pinGeoPoint = GeoPoint(pickedLat, pickedLng)
                            val pinMarker = Marker(mapView).apply {
                                position = pinGeoPoint
                                title = "📍 Lokasi Gerai Toko Anda"
                                snippet = "Lat: %.5f, Lng: %.5f".format(pickedLat, pickedLng)
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                            }
                            mapView.overlays.add(pinMarker)
                            mapView.invalidate()
                        }
                    )

                    // Zoom & GPS buttons floating
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            onClick = { triggerGps() },
                            shape = CircleShape,
                            color = CleanWhite,
                            shadowElevation = 4.dp,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isLocating) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), color = AlfaRed, strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.MyLocation, contentDescription = "GPS Saya", tint = AlfaBlue, modifier = Modifier.size(16.dp))
                                }
                            }
                        }

                        Surface(
                            onClick = { mapViewRef?.controller?.zoomIn() },
                            shape = CircleShape,
                            color = CleanWhite,
                            shadowElevation = 4.dp,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Add, contentDescription = "Zoom In", tint = TextPrimary, modifier = Modifier.size(16.dp))
                            }
                        }

                        Surface(
                            onClick = { mapViewRef?.controller?.zoomOut() },
                            shape = CircleShape,
                            color = CleanWhite,
                            shadowElevation = 4.dp,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Remove, contentDescription = "Zoom Out", tint = TextPrimary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                // Selected Coordinates display
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = SurfaceGray,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Koordinat Terpilih:", fontSize = 10.sp, color = TextMuted)
                            Text(
                                text = "Lat: %.5f | Lng: %.5f".format(pickedLat, pickedLng),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        }
                        TextButton(
                            onClick = { triggerGps() },
                            contentPadding = PaddingValues(horizontal = 6.dp)
                        ) {
                            Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(12.dp), tint = AlfaBlue)
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("GPS Saya", fontSize = 10.sp, color = AlfaBlue, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onLocationPicked(pickedLat, pickedLng)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = AlfaRed),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Gunakan Lokasi Ini", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = TextSecondary)
            }
        }
    )
}
