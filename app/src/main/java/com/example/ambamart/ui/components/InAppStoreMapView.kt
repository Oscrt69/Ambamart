package com.example.ambamart.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ambamart.data.model.Store
import com.example.ambamart.ui.theme.*

@Composable
fun InAppStoreMapView(
    stores: List<Store>,
    selectedStore: Store?,
    onStoreSelected: (Store) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFE8EEF5))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height

            // Draw grid / map roads background
            val gridStep = 40.dp.toPx()
            var x = 0f
            while (x < width) {
                drawLine(
                    color = Color(0xFFD0DCEB),
                    start = Offset(x, 0f),
                    end = Offset(x, height),
                    strokeWidth = 1.5f
                )
                x += gridStep
            }
            var y = 0f
            while (y < height) {
                drawLine(
                    color = Color(0xFFD0DCEB),
                    start = Offset(0f, y),
                    end = Offset(width, y),
                    strokeWidth = 1.5f
                )
                y += gridStep
            }

            // Draw user GPS location point (Center)
            val userX = width / 2f
            val userY = height / 2f
            drawCircle(
                color = AlfaBlue.copy(alpha = 0.2f),
                radius = 36f,
                center = Offset(userX, userY)
            )
            drawCircle(
                color = AlfaBlue,
                radius = 12f,
                center = Offset(userX, userY)
            )
        }

        // Overlay User Marker Label
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = (-24).dp)
                .clip(RoundedCornerShape(6.dp))
                .background(AlfaBlue)
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text("📍 Posisi Anda", fontSize = 9.sp, color = CleanWhite, fontWeight = FontWeight.Bold)
        }

        // Store Pins placed relative to center
        val offsets = listOf(
            Offset(-90f, -70f),
            Offset(100f, -40f),
            Offset(20f, 80f)
        )

        stores.forEachIndexed { index, store ->
            val offset = offsets.getOrElse(index) { Offset((index * 50).toFloat(), (index * 30).toFloat()) }
            val isSelected = store.id == selectedStore?.id

            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(x = offset.x.dp, y = offset.y.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSelected) AlfaRed else CleanWhite)
                    .border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) AlfaRedDark else BorderGray,
                        shape = RoundedCornerShape(8.dp)
                    )
                    .clickable { onStoreSelected(store) }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = if (isSelected) CleanWhite else AlfaRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Column {
                        Text(
                            text = store.name,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) CleanWhite else TextPrimary
                        )
                        Text(
                            text = "${store.distanceKm} km",
                            fontSize = 9.sp,
                            color = if (isSelected) CleanWhite.copy(alpha = 0.8f) else TextSecondary
                        )
                    }
                }
            }
        }

        // Map Legend / Info
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(CleanWhite.copy(alpha = 0.9f))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text("Ketuk pin toko untuk memilih gerai", fontSize = 9.sp, color = TextSecondary, fontWeight = FontWeight.SemiBold)
        }
    }
}
