package com.example.ambamart.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ambamart.data.model.*
import com.example.ambamart.data.repository.AmbamartRepository
import com.example.ambamart.ui.theme.*
import com.example.ambamart.utils.ImageHelper
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

private fun closeOrderWithToast(context: Context, scope: CoroutineScope, order: Order, status: OrderStatus) {
    scope.launch {
        val res = AmbamartRepository.closeOrder(order.id, status)
        val msg = when {
            res.isFailure -> res.exceptionOrNull()?.message ?: "Gagal memperbarui pesanan."
            status == OrderStatus.SELESAI -> "✅ Pesanan ${order.id} selesai."
            else -> "Pesanan ${order.id} ditandai gagal. Dana Fake Money pembeli dikembalikan."
        }
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }
}

/** An order still waiting for the store: finish it, or mark it failed after a confirmation. */
@Composable
private fun OwnerActiveOrderCard(order: Order, finishLabel: String, onClose: (OrderStatus) -> Unit) {
    val fmt = remember { NumberFormat.getNumberInstance(Locale("id", "ID")) }
    var confirmFail by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = CleanWhite),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, AlfaYellowDark.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(order.id, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = AlfaRed, modifier = Modifier.weight(1f))
                Surface(shape = RoundedCornerShape(6.dp), color = AlfaYellowLight) {
                    Text(order.status.title, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AlfaYellowDark, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text("Pembeli: ${order.username}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
            if (order.fulfillmentType == FulfillmentType.ANTER_KE_RUMAH) {
                Text("Alamat: ${order.deliveryAddress ?: "-"}", fontSize = 11.sp, color = TextSecondary)
            }
            Text(
                text = order.items.joinToString { "${it.quantity}x ${it.productName}" },
                fontSize = 11.sp,
                color = TextSecondary,
                maxLines = 2
            )
            Text("Total: Rp ${fmt.format(order.totalAmount)} • ${order.paymentMethod.title}", fontSize = 11.sp, color = TextSecondary)

            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { confirmFail = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AlfaRed),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("Gagal", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Button(
                    onClick = { onClose(OrderStatus.SELESAI) },
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 6.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(finishLabel, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }

    if (confirmFail) {
        AlertDialog(
            onDismissRequest = { confirmFail = false },
            title = { Text("Tandai Pesanan Gagal?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Pesanan ${order.id} dipindahkan ke riwayat sebagai Gagal. " +
                        "Saldo Fake Money pembeli dikembalikan dan poin dari pesanan ini dibatalkan."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmFail = false
                        onClose(OrderStatus.DIBATALKAN)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlfaRed)
                ) {
                    Text("Ya, Gagal")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmFail = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun EmptyStateCard(emoji: String, title: String, subtitle: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CleanWhite),
        shape = RoundedCornerShape(12.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(emoji, fontSize = 36.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TextPrimary, textAlign = TextAlign.Center)
                Text(subtitle, fontSize = 11.sp, color = TextSecondary, textAlign = TextAlign.Center)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OwnerTopBar(title: String, ownedStore: Store?) {
    TopAppBar(
        title = {
            Column {
                Text(text = title, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = CleanWhite)
                Text(
                    text = ownedStore?.name ?: "Toko Belum Terdaftar",
                    fontSize = 11.sp,
                    color = CleanWhite.copy(alpha = 0.85f)
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = AlfaRed)
    )
}

/** "Scan QR" tab of the store owner: verifies the buyer's pickup QR and finishes that order. */
@Composable
fun OwnerScanScreen(
    ownedStore: Store?,
    orders: List<Order>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pickupOrders = orders.filter {
        it.storeId == ownedStore?.id && it.fulfillmentType == FulfillmentType.AMBIL_DI_TOKO && !it.status.isFinished
    }
    // Google code scanner: camera UI from Play services, no camera permission needed
    val scanner = remember(context) {
        GmsBarcodeScanning.getClient(
            context,
            GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        )
    }

    fun startScan() {
        scanner.startScan()
            .addOnSuccessListener { barcode ->
                // The pickup QR is the receipt text, which contains the order id
                val content = barcode.rawValue.orEmpty()
                val match = pickupOrders.find { content.contains(it.id) }
                if (match != null) {
                    closeOrderWithToast(context, scope, match, OrderStatus.SELESAI)
                } else {
                    Toast.makeText(context, "QR tidak cocok dengan pesanan yang menunggu diambil di toko ini.", Toast.LENGTH_LONG).show()
                }
            }
            .addOnFailureListener {
                Toast.makeText(
                    context,
                    "Pemindai QR belum siap (Google Play Services). Coba lagi sebentar, atau selesaikan pesanan dari daftar.",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    Scaffold(topBar = { OwnerTopBar("Scan QR Pembeli", ownedStore) }) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(SurfaceGray)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = CleanWhite),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = AlfaRed, modifier = Modifier.size(54.dp))
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Scan QR Pengambilan Pesanan",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Arahkan kamera ke QR Code yang ditunjukkan pembeli di kasir. Pesanan yang cocok langsung selesai.",
                        fontSize = 12.sp,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = { startScan() },
                        enabled = ownedStore != null,
                        colors = ButtonDefaults.buttonColors(containerColor = AlfaRed),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Buka Kamera Scanner QR", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }

            Text(
                text = "Pesanan Siap Diambil (${pickupOrders.size})",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = TextPrimary
            )

            if (pickupOrders.isEmpty()) {
                EmptyStateCard("🎉", "Tidak ada pesanan menunggu pengambilan", "Pesanan Ambil di Toko yang baru akan muncul di sini.")
            } else {
                pickupOrders.forEach { ord ->
                    key(ord.id) {
                        OwnerActiveOrderCard(ord, finishLabel = "Sudah Diambil") { status ->
                            closeOrderWithToast(context, scope, ord, status)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OwnerDashboardScreen(
    ownedStore: Store?,
    products: List<Product>,
    orders: List<Order>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fmt = remember { NumberFormat.getNumberInstance(Locale("id", "ID")) }
    var selectedTab by remember { mutableStateOf(0) } // 0: Pengantaran, 1: Penjualan, 2: Kelola Produk
    var showAddProductDialog by remember { mutableStateOf(false) }
    var productToEdit by remember { mutableStateOf<Product?>(null) }
    var productToDelete by remember { mutableStateOf<Product?>(null) }

    val ownerProducts = products.filter { it.storeId == ownedStore?.id }
    val storeOrders = orders.filter { it.storeId == ownedStore?.id }
    val activeDeliveries = storeOrders.filter { it.fulfillmentType == FulfillmentType.ANTER_KE_RUMAH && !it.status.isFinished }
    val finishedOrders = storeOrders.filter { it.status.isFinished }
    val totalRevenue = storeOrders.filter { it.status == OrderStatus.SELESAI }.sumOf { it.totalAmount }

    Scaffold(topBar = { OwnerTopBar("Dashboard Pemilik Toko", ownedStore) }) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(SurfaceGray)
        ) {
            // Tabs: Pengantaran vs Penjualan vs Kelola Produk
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = CleanWhite,
                contentColor = AlfaRed
            ) {
                listOf(
                    "Pengantaran (${activeDeliveries.size})",
                    "Penjualan",
                    "Produk (${ownerProducts.size})"
                ).forEachIndexed { index, label ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = {
                            Text(
                                label,
                                fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 12.sp
                            )
                        }
                    )
                }
            }

            if (selectedTab == 0) {
                // TAB 0: PENGANTARAN KE RUMAH, DIKONFIRMASI OWNER SAAT SUDAH SAMPAI
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Tekan \"Sudah Sampai\" setelah kurir menyerahkan pesanan ke pembeli.",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                    if (activeDeliveries.isEmpty()) {
                        EmptyStateCard("🛵", "Tidak ada pesanan yang sedang diantar", "Pesanan Anter ke Rumah yang baru akan muncul di sini.")
                    } else {
                        activeDeliveries.forEach { ord ->
                            key(ord.id) {
                                OwnerActiveOrderCard(ord, finishLabel = "Sudah Sampai") { status ->
                                    closeOrderWithToast(context, scope, ord, status)
                                }
                            }
                        }
                    }
                }
            } else if (selectedTab == 1) {
                // TAB 1: PENJUALAN & RIWAYAT PESANAN TOKO
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Revenue Card
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CleanWhite),
                        shape = RoundedCornerShape(14.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                            Text("Total Omset & Pendapatan Toko", fontSize = 12.sp, color = TextSecondary)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Rp ${fmt.format(totalRevenue)}",
                                fontWeight = FontWeight.Black,
                                fontSize = 24.sp,
                                color = AlfaRed
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Pendapatan dari pesanan yang berstatus Selesai.",
                                fontSize = 11.sp,
                                color = TextMuted
                            )
                        }
                    }

                    // Stats Grid Cards
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Card(
                            modifier = Modifier.weight(1f),
                            colors = CardDefaults.cardColors(containerColor = CleanWhite),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = AlfaBlue)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text("Total Pesanan", fontSize = 11.sp, color = TextSecondary)
                                Text("${storeOrders.size} Pesanan", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
                            }
                        }

                        Card(
                            modifier = Modifier.weight(1f),
                            colors = CardDefaults.cardColors(containerColor = CleanWhite),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Icon(Icons.Default.Inventory, contentDescription = null, tint = AlfaYellowDark)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text("Produk Aktif", fontSize = 11.sp, color = TextSecondary)
                                Text("${ownerProducts.size} Item", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
                            }
                        }
                    }

                    // Riwayat Pesanan Toko (selesai & gagal)
                    Text("Riwayat Pesanan Selesai & Gagal", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextPrimary)

                    if (finishedOrders.isEmpty()) {
                        EmptyStateCard("🧾", "Belum ada riwayat pesanan", "Pesanan yang selesai atau gagal akan muncul di sini.")
                    } else {
                        finishedOrders.forEach { ord ->
                            val failed = ord.status == OrderStatus.DIBATALKAN
                            val color = if (failed) AlfaRed else SuccessGreen
                            Card(
                                colors = CardDefaults.cardColors(containerColor = CleanWhite),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ord.id, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TextPrimary)
                                        Text(
                                            "${ord.username} • ${ord.fulfillmentType.title} • ${ord.status.title}",
                                            fontSize = 11.sp,
                                            color = color
                                        )
                                    }
                                    Text("Rp ${fmt.format(ord.totalAmount)}", fontWeight = FontWeight.Black, fontSize = 13.sp, color = color)
                                }
                            }
                        }
                    }
                }
            } else {
                // TAB 2: KELOLA PRODUK DASHBOARD
                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Daftar Produk Gerai Anda",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = TextPrimary
                                )
                                Button(
                                    onClick = { showAddProductDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = AlfaRed),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Tambah Produk", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        if (ownerProducts.isEmpty()) {
                            item {
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 16.dp),
                                    colors = CardDefaults.cardColors(containerColor = CleanWhite),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(32.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Inventory2,
                                            contentDescription = null,
                                            tint = TextSecondary.copy(alpha = 0.5f),
                                            modifier = Modifier.size(48.dp)
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = "Belum Ada Produk di Gerai Ini",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = TextPrimary
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Klik tombol 'Tambah Produk' di atas untuk mulai memasukkan barang jualan ke gerai toko Anda.",
                                            fontSize = 12.sp,
                                            color = TextSecondary,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                        )
                                    }
                                }
                            }
                        } else {
                            items(ownerProducts, key = { it.id }) { prod ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = CleanWhite),
                                    shape = RoundedCornerShape(12.dp),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Image / Emoji
                                        Box(
                                            modifier = Modifier
                                                .size(54.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(SurfaceGray),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (prod.customBitmap != null) {
                                                Image(
                                                    bitmap = prod.customBitmap.asImageBitmap(),
                                                    contentDescription = prod.name,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Text(prod.dummyEmoji, fontSize = 28.sp)
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(12.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = prod.name,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = TextPrimary,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = prod.category.displayName,
                                                fontSize = 10.sp,
                                                color = TextSecondary
                                            )
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = "Rp ${fmt.format(prod.price)}",
                                                    fontWeight = FontWeight.Black,
                                                    fontSize = 13.sp,
                                                    color = AlfaRed
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "Stok: ${prod.stock}",
                                                    fontSize = 11.sp,
                                                    color = TextMuted
                                                )
                                            }
                                        }

                                        // Action buttons
                                        IconButton(
                                            onClick = { productToEdit = prod },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit", tint = AlfaBlue, modifier = Modifier.size(18.dp))
                                        }

                                        IconButton(
                                            onClick = { productToDelete = prod },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = AlfaRed, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // DIALOG TAMBAH PRODUK BARU
    if (showAddProductDialog) {
        AddProductDialog(
            onDismiss = { showAddProductDialog = false },
            onProductAdded = { name, category, price, stock, isPromo, desc, bitmap ->
                AmbamartRepository.addProduct(name, category, price, stock, isPromo, desc, bitmap, ownedStore?.id)
                showAddProductDialog = false
            }
        )
    }

    // DIALOG EDIT PRODUK
    if (productToEdit != null) {
        val prod = productToEdit!!
        var editName by remember { mutableStateOf(prod.name) }
        var editPrice by remember { mutableStateOf(prod.price.toString()) }
        var editStock by remember { mutableStateOf(prod.stock.toString()) }

        AlertDialog(
            onDismissRequest = { productToEdit = null },
            title = { Text("Edit Produk", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Nama Produk") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editPrice,
                        onValueChange = { editPrice = it },
                        label = { Text("Harga (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editStock,
                        onValueChange = { editStock = it },
                        label = { Text("Stok") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val pPrice = editPrice.toLongOrNull() ?: prod.price
                        val pStock = editStock.toIntOrNull() ?: prod.stock
                        AmbamartRepository.updateProduct(
                            prod.copy(name = editName, price = pPrice, stock = pStock)
                        )
                        productToEdit = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlfaRed)
                ) {
                    Text("Simpan Perubahan")
                }
            },
            dismissButton = {
                TextButton(onClick = { productToEdit = null }) {
                    Text("Batal")
                }
            }
        )
    }

    // DIALOG KONFIRMASI HAPUS
    if (productToDelete != null) {
        AlertDialog(
            onDismissRequest = { productToDelete = null },
            title = { Text("Hapus Produk?") },
            text = { Text("Apakah Anda yakin ingin menghapus '${productToDelete!!.name}' dari gerai ini?") },
            confirmButton = {
                Button(
                    onClick = {
                        AmbamartRepository.deleteProduct(productToDelete!!.id)
                        productToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlfaRed)
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { productToDelete = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddProductDialog(
    onDismiss: () -> Unit,
    onProductAdded: (String, ProductCategory, Long, Int, Boolean, String, Bitmap?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(ProductCategory.MAKANAN_MINUMAN) }
    val context = LocalContext.current
    var categoryDropdownOpen by remember { mutableStateOf(false) }
    var priceStr by remember { mutableStateOf("") }
    var stockStr by remember { mutableStateOf("50") }
    var isPromo by remember { mutableStateOf(false) }
    var desc by remember { mutableStateOf("") }
    var productBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bmp: Bitmap? ->
        if (bmp != null) productBitmap = bmp
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            try {
                cameraLauncher.launch(null)
            } catch (e: Exception) {
                Toast.makeText(context, "Gagal membuka kamera", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "Izin kamera diperlukan", Toast.LENGTH_SHORT).show()
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val bmp = ImageHelper.loadScaledBitmapFromUri(context, uri)
            if (bmp != null) productBitmap = bmp
        }
    }

    fun openCameraSafely() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            try {
                cameraLauncher.launch(null)
            } catch (e: Exception) {
                Toast.makeText(context, "Kamera tidak tersedia", Toast.LENGTH_SHORT).show()
            }
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Produk Baru", fontWeight = FontWeight.Bold, color = TextPrimary) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Camera photo
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(SurfaceGray)
                            .border(1.dp, BorderGray, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (productBitmap != null) {
                            Image(bitmap = productBitmap!!.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize())
                        } else {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, tint = TextMuted)
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = { openCameraSafely() },
                            colors = ButtonDefaults.buttonColors(containerColor = AlfaRedLight),
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, tint = AlfaRed, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Kamera", fontSize = 11.sp, color = AlfaRed, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = {
                                try {
                                    galleryLauncher.launch("image/*")
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Gagal membuka galeri", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Galeri", fontSize = 11.sp, color = TextPrimary)
                        }
                    }
                }

                // Nama
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Produk") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Category selector
                Box {
                    OutlinedTextField(
                        value = selectedCategory.displayName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Kategori") },
                        trailingIcon = {
                            IconButton(onClick = { categoryDropdownOpen = true }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { categoryDropdownOpen = true }
                    )
                    DropdownMenu(
                        expanded = categoryDropdownOpen,
                        onDismissRequest = { categoryDropdownOpen = false }
                    ) {
                        ProductCategory.values().forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.displayName) },
                                onClick = {
                                    selectedCategory = cat
                                    categoryDropdownOpen = false
                                }
                            )
                        }
                    }
                }

                // Price
                OutlinedTextField(
                    value = priceStr,
                    onValueChange = { priceStr = it },
                    label = { Text("Harga (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Stock
                OutlinedTextField(
                    value = stockStr,
                    onValueChange = { stockStr = it },
                    label = { Text("Jumlah Stok") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Promo checkbox
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = isPromo,
                        onCheckedChange = { isPromo = it },
                        colors = CheckboxDefaults.colors(checkedColor = AlfaRed)
                    )
                    Text("Jadikan Produk Promo Diskon", fontSize = 12.sp)
                }

                // Description
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Deskripsi Produk") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val price = priceStr.toLongOrNull() ?: 10_000L
                    val stock = stockStr.toIntOrNull() ?: 50
                    if (name.isNotBlank()) {
                        onProductAdded(name, selectedCategory, price, stock, isPromo, desc, productBitmap)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = AlfaRed)
            ) {
                Text("Simpan Produk")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
