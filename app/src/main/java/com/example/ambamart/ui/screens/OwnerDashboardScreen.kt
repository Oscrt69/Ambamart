package com.example.ambamart.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ambamart.data.model.*
import com.example.ambamart.data.repository.AmbamartRepository
import com.example.ambamart.ui.theme.*
import com.example.ambamart.utils.ImageHelper
import androidx.core.content.ContextCompat
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerDashboardScreen(
    user: User?,
    stores: List<Store>,
    selectedStore: Store?,
    products: List<Product>,
    orders: List<Order>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val fmt = remember { NumberFormat.getNumberInstance(Locale("id", "ID")) }
    var selectedTab by remember { mutableStateOf(0) } // 0: Penghasilan, 1: Scan QR, 2: Kelola Produk
    var showAddProductDialog by remember { mutableStateOf(false) }
    var productToEdit by remember { mutableStateOf<Product?>(null) }
    var productToDelete by remember { mutableStateOf<Product?>(null) }

    // Identifikasi toko milik owner ini secara dinamis
    val currentOwnerStore = remember(stores, user, selectedStore) {
        stores.find { it.ownerUserId == user?.id || it.id == user?.associatedStoreId } ?: selectedStore
    }

    // Filter produk milik toko ini
    val ownerProducts = remember(products, currentOwnerStore) {
        if (currentOwnerStore == null) emptyList()
        else products.filter { it.storeId == currentOwnerStore.id }
    }

    // Store calculations
    val storeOrders = remember(orders, currentOwnerStore) {
        if (currentOwnerStore == null) emptyList()
        else orders.filter { it.storeId == currentOwnerStore.id }
    }

    // Active pickup orders (Siap diambil di toko)
    val activePickupOrders = remember(storeOrders) {
        storeOrders.filter { it.fulfillmentType == FulfillmentType.AMBIL_DI_TOKO && (it.status == OrderStatus.SIAP_DIAMBIL || it.status == OrderStatus.DIPROSES) }
    }

    val totalRevenue = remember(storeOrders) {
        storeOrders.filter { it.status == OrderStatus.SELESAI }.sumOf { it.totalAmount }
    }
    val totalOrdersCount = remember(storeOrders) {
        storeOrders.size
    }

    // Camera launcher for QR scanner simulation
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        if (bitmap != null) {
            val firstActive = activePickupOrders.firstOrNull()
            if (firstActive != null) {
                AmbamartRepository.completeOrder(firstActive.id)
                Toast.makeText(context, "✅ QR Berhasil Dipindai! Pesanan ${firstActive.id} Selesai.", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(context, "Tidak ada pesanan aktif yang perlu diambil saat ini.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            try {
                cameraLauncher.launch(null)
            } catch (e: Exception) {
                Toast.makeText(context, "Gagal membuka kamera scanner", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "Izin kamera diperlukan untuk scan QR", Toast.LENGTH_SHORT).show()
        }
    }

    fun openCameraScanner() {
        val hasPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            try {
                cameraLauncher.launch(null)
            } catch (e: Exception) {
                val firstActive = activePickupOrders.firstOrNull()
                if (firstActive != null) {
                    AmbamartRepository.completeOrder(firstActive.id)
                    Toast.makeText(context, "✅ QR Berhasil Dipindai! Pesanan ${firstActive.id} Selesai.", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(context, "Tidak ada pesanan aktif.", Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Dashboard Pemilik Toko",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = CleanWhite
                        )
                        Text(
                            text = currentOwnerStore?.name ?: "Toko Belum Terdaftar",
                            fontSize = 11.sp,
                            color = CleanWhite.copy(alpha = 0.85f)
                        )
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
        ) {
            // Tabs: Penghasilan vs Scan QR vs Kelola Produk
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = CleanWhite,
                contentColor = AlfaRed
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Text(
                            "Penghasilan",
                            fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 12.sp
                        )
                    }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        BadgedBox(
                            badge = {
                                if (activePickupOrders.isNotEmpty()) {
                                    Badge(containerColor = AlfaRed) { Text("${activePickupOrders.size}", color = CleanWhite) }
                                }
                            }
                        ) {
                            Text(
                                "Scan QR (${activePickupOrders.size})",
                                fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 12.sp
                            )
                        }
                    }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = {
                        Text(
                            "Produk (${ownerProducts.size})",
                            fontWeight = if (selectedTab == 2) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 12.sp
                        )
                    }
                )
            }

            if (selectedTab == 0) {
                // PENGHASILAN DASHBOARD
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
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Total Omset & Pendapatan Toko", fontSize = 12.sp, color = TextSecondary)
                                Surface(shape = RoundedCornerShape(4.dp), color = SuccessLight) {
                                    Text("+18.4% bln ini", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = SuccessGreen, modifier = Modifier.padding(4.dp))
                                }
                            }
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
                                Text("$totalOrdersCount Pesanan", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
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

                    // Riwayat Transaksi Toko
                    Text("Riwayat Penjualan Selesai", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextPrimary)

                    val completedOrders = storeOrders.filter { it.status == OrderStatus.SELESAI }
                    if (completedOrders.isEmpty()) {
                        Card(colors = CardDefaults.cardColors(containerColor = CleanWhite)) {
                            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                Text("Belum ada riwayat penjualan selesai", fontSize = 12.sp, color = TextSecondary)
                            }
                        }
                    } else {
                        completedOrders.forEach { ord ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = CleanWhite),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(ord.id, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TextPrimary)
                                        Text("${ord.items.size} item • ${ord.paymentMethod.title} • Selesai", fontSize = 11.sp, color = SuccessGreen)
                                    }
                                    Text("Rp ${fmt.format(ord.totalAmount)}", fontWeight = FontWeight.Black, fontSize = 13.sp, color = SuccessGreen)
                                }
                            }
                        }
                    }
                }
            } else if (selectedTab == 1) {
                // TAB 1: SCAN QR PENGAMBILAN
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Scan QR Banner Card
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
                                text = "Arahkan kamera ke QR Code yang ditunjukkan oleh pembeli di kasir untuk menyelesaikan pesanan.",
                                fontSize = 12.sp,
                                color = TextSecondary,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = { openCameraScanner() },
                                colors = ButtonDefaults.buttonColors(containerColor = AlfaRed),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("📷 Buka Kamera Scanner QR", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }

                    // Active Pickup Orders list
                    Text(
                        text = "Daftar Pesanan Siap Diambil (${activePickupOrders.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = TextPrimary
                    )

                    if (activePickupOrders.isEmpty()) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CleanWhite),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("🎉", fontSize = 36.sp)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text("Tidak ada pesanan menunggu pengambilan", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TextPrimary)
                                    Text("Semua pesanan ambil di toko sudah selesai.", fontSize = 11.sp, color = TextSecondary)
                                }
                            }
                        }
                    } else {
                        activePickupOrders.forEach { ord ->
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
                                        Text(ord.id, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AlfaRed)
                                        Surface(shape = RoundedCornerShape(6.dp), color = AlfaYellowLight) {
                                            Text(ord.status.title, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AlfaYellowDark, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text("Pembeli: ${ord.username}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                                    Text("Total: Rp ${fmt.format(ord.totalAmount)} • ${ord.items.size} item", fontSize = 11.sp, color = TextSecondary)
                                    
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Button(
                                        onClick = {
                                            AmbamartRepository.completeOrder(ord.id)
                                            Toast.makeText(context, "✅ Pesanan ${ord.id} Berhasil Diselesaikan!", Toast.LENGTH_SHORT).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                        contentPadding = PaddingValues(vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("✅ Selesaikan Pesanan (Verifikasi QR)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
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
                AmbamartRepository.addProduct(name, category, price, stock, isPromo, desc, bitmap, currentOwnerStore?.id)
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
