package com.example.ambamart.ui.components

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ambamart.data.model.Store
import com.example.ambamart.ui.theme.*
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

// ESRI World Street Map (100% Free, NO API KEY Required, Fast, No Block)
val EsriWorldStreetMapTileSource = object : OnlineTileSourceBase(
    "EsriWorldStreetMap",
    0, 19, 256, ".png",
    arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/")
) {
    override fun getTileURLString(pMapTileIndex: Long): String {
        return baseUrl + MapTileIndex.getZoom(pMapTileIndex) + "/" +
                MapTileIndex.getY(pMapTileIndex) + "/" +
                MapTileIndex.getX(pMapTileIndex)
    }
}

@Composable
fun InAppStoreMapView(
    stores: List<Store>,
    selectedStore: Store?,
    userLocation: Pair<Double, Double>? = null,
    onStoreSelected: (Store) -> Unit
) {
    var activeStore by remember { mutableStateOf(selectedStore ?: stores.firstOrNull()) }
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }

    // Keep the card in sync after GPS relocates stores / recalculates distances
    LaunchedEffect(stores) {
        activeStore = stores.find { it.id == activeStore?.id } ?: activeStore
    }

    val userGeoPoint = remember(userLocation, stores) {
        val lat = userLocation?.first ?: (stores.firstOrNull()?.latitude ?: -6.2088)
        val lng = userLocation?.second ?: (stores.firstOrNull()?.longitude ?: 106.8456)
        GeoPoint(lat, lng)
    }

    // GPS fix / relocated stores usually arrive after the map is created, so follow them
    LaunchedEffect(userGeoPoint, mapViewRef) {
        mapViewRef?.controller?.animateTo(userGeoPoint)
    }

    DisposableEffect(Unit) {
        Configuration.getInstance().userAgentValue = "AmbamartApp/1.0 (Android; Mobile)"
        onDispose {
            mapViewRef?.onDetach()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(350.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, BorderGray, RoundedCornerShape(16.dp))
    ) {
        // ESRI / OPENSTREETMAP REAL-TIME TILE MAP (NO API KEY REQUIRED)
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                MapView(ctx).apply {
                    setTileSource(EsriWorldStreetMapTileSource)
                    setMultiTouchControls(true)
                    controller.setZoom(15.0)
                    controller.setCenter(userGeoPoint)
                    mapViewRef = this
                }
            },
            update = { mapView ->
                mapView.overlays.clear()

                // 1. User Location Marker
                val userMarker = Marker(mapView).apply {
                    position = userGeoPoint
                    title = "📍 Posisi Anda"
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                }
                mapView.overlays.add(userMarker)

                // 2. Store Pins
                stores.forEach { store ->
                    val storeGeoPoint = GeoPoint(store.latitude, store.longitude)

                    val storeMarker = Marker(mapView).apply {
                        position = storeGeoPoint
                        title = "${store.name} (${store.distanceKm} km)"
                        snippet = store.address
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        setOnMarkerClickListener { _, _ ->
                            activeStore = store
                            mapView.controller.animateTo(storeGeoPoint)
                            true
                        }
                    }
                    mapView.overlays.add(storeMarker)
                }

                mapView.invalidate()
            }
        )

        // MAP CONTROLS OVERLAY (ZOOM IN / ZOOM OUT / RE-CENTER)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = if (activeStore != null) 95.dp else 12.dp, end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = { mapViewRef?.controller?.zoomIn() },
                shape = CircleShape,
                color = CleanWhite,
                shadowElevation = 4.dp,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Add, contentDescription = "Zoom In", tint = TextPrimary, modifier = Modifier.size(18.dp))
                }
            }

            Surface(
                onClick = { mapViewRef?.controller?.zoomOut() },
                shape = CircleShape,
                color = CleanWhite,
                shadowElevation = 4.dp,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Remove, contentDescription = "Zoom Out", tint = TextPrimary, modifier = Modifier.size(18.dp))
                }
            }

            Surface(
                onClick = {
                    mapViewRef?.controller?.animateTo(userGeoPoint)
                    mapViewRef?.controller?.setZoom(16.0)
                },
                shape = CircleShape,
                color = CleanWhite,
                shadowElevation = 4.dp,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.MyLocation, contentDescription = "Re-center", tint = AlfaBlue, modifier = Modifier.size(18.dp))
                }
            }
        }

        // MAP BRANDING / INFO
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(bottom = if (activeStore != null) 95.dp else 12.dp, start = 12.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(CleanWhite.copy(alpha = 0.9f))
                .padding(horizontal = 6.dp, vertical = 3.dp)
        ) {
            Text("© Esri Street Maps", fontSize = 9.sp, color = TextSecondary, fontWeight = FontWeight.Bold)
        }

        // FLOATING SELECTED STORE CARD AT BOTTOM
        activeStore?.let { store ->
            val isCurrentlySelected = store.id == selectedStore?.id
            Card(
                colors = CardDefaults.cardColors(containerColor = CleanWhite),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(AlfaRedLight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = AlfaRed, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = store.name,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${store.distanceKm} km • ${store.address}",
                            fontSize = 10.sp,
                            color = TextSecondary,
                            maxLines = 1
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("⭐ ${store.rating}", fontSize = 10.sp, color = GoldTier, fontWeight = FontWeight.Bold)
                            Text("• ${store.openingHours}", fontSize = 10.sp, color = TextMuted)
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onStoreSelected(store) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isCurrentlySelected) SuccessGreen else AlfaRed
                        ),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        if (isCurrentlySelected) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("Terpilih", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        } else {
                            Text("Pilih", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
