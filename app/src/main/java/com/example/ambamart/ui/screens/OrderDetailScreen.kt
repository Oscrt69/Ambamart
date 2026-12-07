package com.example.ambamart.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ambamart.data.model.FulfillmentType
import com.example.ambamart.data.model.Order
import com.example.ambamart.data.model.OrderStatus
import com.example.ambamart.ui.components.QrCodeView
import com.example.ambamart.ui.theme.*
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderDetailScreen(
    order: Order,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fmt = remember { NumberFormat.getNumberInstance(Locale("id", "ID")) }
    var showScanResultDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Detail Pesanan",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = CleanWhite
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Kembali", tint = CleanWhite)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AlfaRed)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(SurfaceGray)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Status Card
            Card(
                colors = CardDefaults.cardColors(containerColor = CleanWhite),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val statusColor = when (order.status) {
                        OrderStatus.SELESAI -> SuccessGreen
                        OrderStatus.SIAP_DIAMBIL -> AlfaBlue
                        OrderStatus.DALAM_PENGANTARAN -> AlfaYellowDark
                        else -> TextPrimary
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = statusColor.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = order.status.title.uppercase(),
                            color = statusColor,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "ID Pesanan: ${order.id}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextSecondary
                    )

                    Text(
                        text = "Toko: ${order.storeName}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                }
            }

            // 1. JIKA AMBIL DI TOKO: TAMPILKAN QR CODE PENGAMBILAN DENGAN DECODER TEKS
            if (order.fulfillmentType == FulfillmentType.AMBIL_DI_TOKO) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CleanWhite),
                    shape = RoundedCornerShape(14.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.QrCode, contentDescription = null, tint = AlfaRed)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "QR Code Pengambilan di Toko",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = TextPrimary
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Tunjukkan QR ini kepada kasir saat mengambil barang",
                            fontSize = 12.sp,
                            color = TextSecondary,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // QR CODE GENERATOR
                        val qrContent = order.pickupQrContent ?: "Ambamart Order: ${order.id}"
                        QrCodeView(
                            content = qrContent,
                            size = 210.dp
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Tombol simulasi scan kasir
                        Button(
                            onClick = { showScanResultDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = AlfaBlue),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Simulasikan Scan QR (Cek Teks Kasir)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 2. JIKA ANTER KE RUMAH: TAMPILKAN LIVE COUNTDOWN 3 MENIT
            if (order.fulfillmentType == FulfillmentType.ANTER_KE_RUMAH) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CleanWhite),
                    shape = RoundedCornerShape(14.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.DeliveryDining, contentDescription = null, tint = AlfaRed, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Pengantaran ke Rumah",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = TextPrimary
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        if (order.deliveryCountdownSeconds > 0) {
                            val minutes = order.deliveryCountdownSeconds / 60
                            val seconds = order.deliveryCountdownSeconds % 60
                            val timeFormatted = String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)

                            Box(
                                modifier = Modifier
                                    .size(110.dp)
                                    .clip(CircleShape)
                                    .background(AlfaRedLight)
                                    .border(3.dp, AlfaRed, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.Timer, contentDescription = null, tint = AlfaRed, modifier = Modifier.size(26.dp))
                                    Text(
                                        text = timeFormatted,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 22.sp,
                                        color = AlfaRed
                                    )
                                    Text("tersisa", fontSize = 10.sp, color = TextSecondary)
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Kurir sedang meluncur mengantar barang Anda...",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = TextPrimary
                            )
                            Text(
                                text = "Alamat: ${order.deliveryAddress ?: "Alamat Utama"}",
                                fontSize = 12.sp,
                                color = TextSecondary
                            )
                        } else {
                            // Delivered state
                            Box(
                                modifier = Modifier
                                    .size(90.dp)
                                    .clip(CircleShape)
                                    .background(SuccessLight),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(54.dp))
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Barang Sudah Sampai di Rumah!",
                                fontWeight = FontWeight.Black,
                                fontSize = 16.sp,
                                color = SuccessGreen
                            )
                            Text(
                                text = "Terima kasih telah berbelanja di Ambamart.",
                                fontSize = 12.sp,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            // Rincian Barang
            Card(
                colors = CardDefaults.cardColors(containerColor = CleanWhite),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Barang yang Dipesan",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = TextPrimary
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    order.items.forEach { itm ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(itm.productName, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text("${itm.quantity} x Rp ${fmt.format(itm.finalPrice)}", fontSize = 11.sp, color = TextSecondary)
                            }
                            Text(
                                text = "Rp ${fmt.format(itm.finalPrice * itm.quantity)}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = TextPrimary
                            )
                        }
                    }

                    Divider(modifier = Modifier.padding(vertical = 10.dp), color = DividerGray)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Metode Pembayaran", fontSize = 12.sp, color = TextSecondary)
                        Text(order.paymentMethod.title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Total Pembayaran", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("Rp ${fmt.format(order.totalAmount)}", fontSize = 14.sp, fontWeight = FontWeight.Black, color = AlfaRed)
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = AlfaYellowLight,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Stars, contentDescription = null, tint = AlfaYellowDark, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "+${order.pointsEarned} Poin Ambamart telah ditambahkan ke akunmu!",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = AlfaYellowDark
                            )
                        }
                    }
                }
            }
        }
    }

    // Modal / Dialog hasil scan kasir (menampilkan plain text QR)
    if (showScanResultDialog) {
        AlertDialog(
            onDismissRequest = { showScanResultDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreen)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Hasil Scan QR di Kasir Toko", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(SurfaceGray)
                        .border(1.dp, BorderGray, RoundedCornerShape(8.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = order.pickupQrContent ?: "Tidak ada konten QR.",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = TextPrimary
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { showScanResultDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = AlfaRed)
                ) {
                    Text("Tutup")
                }
            }
        )
    }
}
