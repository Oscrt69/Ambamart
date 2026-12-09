package com.example.ambamart.ui.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ambamart.data.model.Store
import com.example.ambamart.data.repository.AmbamartRepository
import com.example.ambamart.ui.theme.*
import com.example.ambamart.utils.LocationHelper

@Composable
fun StorePickerDialog(
    stores: List<Store>,
    selectedStore: Store?,
    onStoreSelected: (Store) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val userLocation by AmbamartRepository.userLocation.collectAsState()
    val storesUseFallback by AmbamartRepository.storesUseFallback.collectAsState()
    var isLocating by remember { mutableStateOf(false) }
    var viewMode by remember { mutableStateOf(0) } // 0: List, 1: In-App Map

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.any { it }) {
            isLocating = true
            LocationHelper.getCurrentLocation(
                context = context,
                onSuccess = { lat, lng ->
                    AmbamartRepository.updateStoreDistances(lat, lng)
                    isLocating = false
                },
                onError = { msg ->
                    isLocating = false
                    android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                }
            )
        } else {
            android.widget.Toast.makeText(context, "Izin lokasi diperlukan untuk mencari gerai terdekat", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    fun triggerGpsLocation() {
        isLocating = true
        if (LocationHelper.hasLocationPermission(context)) {
            LocationHelper.getCurrentLocation(
                context = context,
                onSuccess = { lat, lng ->
                    AmbamartRepository.updateStoreDistances(lat, lng)
                    isLocating = false
                },
                onError = { msg ->
                    isLocating = false
                    android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                }
            )
        } else {
            isLocating = false
            locationPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }

    LaunchedEffect(Unit) {
        if (userLocation == null && LocationHelper.hasLocationPermission(context)) {
            triggerGpsLocation()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Store, contentDescription = null, tint = AlfaRed)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Pilih Gerai Ambamart", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextPrimary)
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Top Action Row: GPS Button & Tab Toggle (List vs Map)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { triggerGpsLocation() },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AlfaRed),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                    ) {
                        if (isLocating) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), color = AlfaRed, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Mencari GPS...", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("📍 GPS Terdekat", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Toggle Button List / Map
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.height(38.dp)) {
                        SegmentedButton(
                            selected = viewMode == 0,
                            onClick = { viewMode = 0 },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            icon = {},
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = AlfaRed,
                                activeContentColor = CleanWhite
                            )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.List, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("List", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        SegmentedButton(
                            selected = viewMode == 1,
                            onClick = { viewMode = 1 },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            icon = {},
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = AlfaRed,
                                activeContentColor = CleanWhite
                            )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("Maps", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (storesUseFallback) {
                    Text(
                        text = "⚠️ Lokasi Indomaret terdekat tidak dapat dimuat atau tidak cukup. Gerai bertanda \"Sekitar lokasi Anda\" memakai lokasi perkiraan. Tekan GPS Terdekat untuk mencoba lagi.",
                        fontSize = 11.sp,
                        color = WarningOrange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .background(AlfaYellowLight, RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    )
                }

                if (stores.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("🏬", fontSize = 40.sp)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Belum Ada Cabang Toko",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Toko baru akan muncul setelah Calon Owner mendaftar dan disetujui (ACC) oleh Admin.",
                                fontSize = 12.sp,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    if (viewMode == 1) {
                        // IN-APP MAP VIEW
                        InAppStoreMapView(
                            stores = stores,
                            selectedStore = selectedStore,
                            userLocation = userLocation,
                            onStoreSelected = { s ->
                                onStoreSelected(s)
                                onDismiss()
                            }
                        )
                    } else {
                        // LIST VIEW
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 350.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(stores, key = { it.id }) { s ->
                                val isSelected = s.id == selectedStore?.id
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isSelected) AlfaRedLight else CleanWhite
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) AlfaRed else BorderGray,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable {
                                            onStoreSelected(s)
                                            onDismiss()
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(if (isSelected) AlfaRed else SurfaceGray),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.LocationOn,
                                                contentDescription = null,
                                                tint = if (isSelected) CleanWhite else AlfaRed,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = s.name,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = if (isSelected) AlfaRedDark else TextPrimary
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = "${s.distanceKm} km • ${s.address}",
                                                fontSize = 11.sp,
                                                color = TextSecondary,
                                                maxLines = 1
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Buka: ${s.openingHours}",
                                                    fontSize = 10.sp,
                                                    color = TextMuted,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "⭐ ${s.rating}",
                                                    fontSize = 10.sp,
                                                    color = GoldTier,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        if (isSelected) {
                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape)
                                                    .background(AlfaRed),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = CleanWhite,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup", color = AlfaRed, fontWeight = FontWeight.Bold)
            }
        }
    )
}
