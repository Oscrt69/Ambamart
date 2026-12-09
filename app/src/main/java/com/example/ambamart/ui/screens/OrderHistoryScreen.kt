package com.example.ambamart.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ambamart.data.model.FulfillmentType
import com.example.ambamart.data.model.Order
import com.example.ambamart.data.model.OrderStatus
import com.example.ambamart.ui.theme.*
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Order list used twice: active orders (Pesanan tab, with a Riwayat button) and the finished-order history (with back). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderHistoryScreen(
    title: String,
    orders: List<Order>,
    emptyTitle: String,
    emptySubtitle: String,
    onOrderClick: (Order) -> Unit,
    onStartShoppingClick: () -> Unit,
    onOpenHistory: (() -> Unit)? = null,
    onBackClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val fmt = remember { NumberFormat.getNumberInstance(Locale("id", "ID")) }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = CleanWhite
                    )
                },
                navigationIcon = {
                    if (onBackClick != null) {
                        IconButton(onClick = onBackClick) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Kembali", tint = CleanWhite)
                        }
                    }
                },
                actions = {
                    if (onOpenHistory != null) {
                        TextButton(onClick = onOpenHistory) {
                            Icon(Icons.Default.History, contentDescription = null, tint = CleanWhite, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Riwayat", color = CleanWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AlfaRed)
            )
        }
    ) { innerPadding ->
        if (orders.isEmpty()) {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(SurfaceGray),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 32.dp)
                ) {
                    Text("📦", fontSize = 52.sp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = emptyTitle,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = TextPrimary
                    )
                    Text(
                        text = emptySubtitle,
                        fontSize = 12.sp,
                        color = TextSecondary,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onStartShoppingClick,
                        colors = ButtonDefaults.buttonColors(containerColor = AlfaRed),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Belanja Sekarang")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(SurfaceGray),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(orders, key = { it.id }) { order ->
                    val statusColor = when (order.status) {
                        OrderStatus.SELESAI -> SuccessGreen
                        OrderStatus.SIAP_DIAMBIL -> AlfaBlue
                        OrderStatus.DALAM_PENGANTARAN -> AlfaYellowDark
                        OrderStatus.DIBATALKAN -> AlfaRed
                        else -> TextPrimary
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = CleanWhite),
                        shape = RoundedCornerShape(12.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOrderClick(order) }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            // Header: Store & Status
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (order.fulfillmentType == FulfillmentType.AMBIL_DI_TOKO) {
                                        Icon(Icons.Default.QrCode, contentDescription = null, tint = AlfaRed, modifier = Modifier.size(16.dp))
                                    } else {
                                        Icon(Icons.Default.DeliveryDining, contentDescription = null, tint = AlfaRed, modifier = Modifier.size(16.dp))
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = order.storeName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = TextPrimary
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = statusColor.copy(alpha = 0.1f)
                                ) {
                                    Text(
                                        text = order.status.title,
                                        color = statusColor,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tanggal: ${dateFmt.format(Date(order.createdAt))}",
                                fontSize = 11.sp,
                                color = TextMuted
                            )

                            Divider(modifier = Modifier.padding(vertical = 8.dp), color = DividerGray)

                            // Item preview
                            val firstItem = order.items.firstOrNull()
                            if (firstItem != null) {
                                val otherCount = order.items.size - 1
                                Text(
                                    text = if (otherCount > 0) "${firstItem.productName} (x${firstItem.quantity}) + $otherCount barang lainnya"
                                    else "${firstItem.productName} (x${firstItem.quantity})",
                                    fontSize = 12.sp,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Total Pembayaran", fontSize = 10.sp, color = TextSecondary)
                                    Text(
                                        "Rp ${fmt.format(order.totalAmount)}",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 14.sp,
                                        color = AlfaRed
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = when {
                                            order.status.isFinished -> "Detail"
                                            order.fulfillmentType == FulfillmentType.AMBIL_DI_TOKO -> "Buka QR"
                                            else -> "Lacak"
                                        },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AlfaRed
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = null,
                                        tint = AlfaRed,
                                        modifier = Modifier.size(16.dp)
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
