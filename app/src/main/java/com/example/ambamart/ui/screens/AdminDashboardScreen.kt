package com.example.ambamart.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ambamart.data.model.*
import com.example.ambamart.data.repository.AmbamartRepository
import com.example.ambamart.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    applications: List<StoreOwnerApplication>,
    stores: List<Store>,
    tokopayConfig: TokopayConfig,
    onApproveApplication: (String) -> Unit,
    onRejectApplication: (String, String) -> Unit,
    onSaveTokopayConfig: (String, String, String, Boolean) -> Unit,
    tierConfigs: Map<MemberTier, TierConfig> = getDefaultTierConfigs(),
    onSaveTierConfigs: (Map<MemberTier, TierConfig>) -> Unit = {},
    initialTab: Int = 0,
    onBackClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }
    var showSaveConfigSuccess by remember { mutableStateOf(false) }
    var editedTierConfigs by remember(tierConfigs) { mutableStateOf(tierConfigs) }
    var showSaveTierSuccess by remember { mutableStateOf(false) }
    var applicationToReject by remember { mutableStateOf<StoreOwnerApplication?>(null) }
    var rejectionReasonInput by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when (selectedTab) {
                            1 -> "Konfigurasi QRIS Tokopay"
                            3 -> "Pengaturan Tier Member"
                            else -> "Panel Admin Ambamart"
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = CleanWhite
                    )
                },
                navigationIcon = {
                    if (onBackClick != null) {
                        IconButton(onClick = onBackClick) {
                            Icon(
                                imageVector = Icons.Default.ArrowBack,
                                contentDescription = "Kembali",
                                tint = CleanWhite
                            )
                        }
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
            // Admin Tabs
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = CleanWhite,
                contentColor = AlfaRed
            ) {
                val pendingCount = applications.count { it.status == ApplicationStatus.PENDING }
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Text(
                            text = if (pendingCount > 0) "Calon Owner ($pendingCount)" else "Calon Owner",
                            fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 12.sp
                        )
                    }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Text(
                            text = "API Tokopay",
                            fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 12.sp
                        )
                    }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = {
                        Text(
                            text = "Toko (${stores.size})",
                            fontWeight = if (selectedTab == 2) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 12.sp
                        )
                    }
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = {
                        Text(
                            text = "Tier Member",
                            fontWeight = if (selectedTab == 3) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 12.sp
                        )
                    }
                )
            }

            when (selectedTab) {
                0 -> {
                    // TAB 0: VERIFIKASI PENDAFTARAN OWNER TOKO
                    if (applications.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(30.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = TextMuted, modifier = Modifier.size(52.dp))
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("Belum Ada Pengajuan Owner Toko", fontWeight = FontWeight.Bold, color = TextPrimary)
                                Text("Pengajuan dari member akan muncul di sini untuk Anda verifikasi (ACC).", fontSize = 12.sp, color = TextSecondary, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(applications, key = { it.id }) { app ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = CleanWhite),
                                    shape = RoundedCornerShape(12.dp),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        // Header
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(32.dp)
                                                        .clip(CircleShape)
                                                        .background(AlfaRedLight),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(Icons.Default.Storefront, contentDescription = null, tint = AlfaRed, modifier = Modifier.size(18.dp))
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Column {
                                                    Text(app.storeName, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TextPrimary)
                                                    Text("Pemohon: ${app.username}", fontSize = 11.sp, color = TextSecondary)
                                                }
                                            }

                                            val (statusColor, statusText) = when (app.status) {
                                                ApplicationStatus.PENDING -> AlfaYellowDark to "Pending"
                                                ApplicationStatus.APPROVED -> SuccessGreen to "Disetujui (ACC)"
                                                ApplicationStatus.REJECTED -> AlfaRed to "Ditolak"
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = statusColor.copy(alpha = 0.12f)
                                            ) {
                                                Text(
                                                    text = statusText,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = statusColor,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(10.dp))

                                        // KTP Photo Preview
                                        Text("Lampiran Foto KTP:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(120.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(SurfaceGray)
                                                .border(1.dp, BorderGray, RoundedCornerShape(8.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (app.ktpPhotoBitmap != null) {
                                                Image(
                                                    bitmap = app.ktpPhotoBitmap.asImageBitmap(),
                                                    contentDescription = "Foto KTP",
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Icon(Icons.Default.Badge, contentDescription = null, tint = TextMuted)
                                                    Text("Foto KTP Terlampir Digital", fontSize = 11.sp, color = TextMuted)
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(8.dp))

                                        // Details
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(SurfaceGray)
                                                .padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text("Nama Sesuai KTP: ${app.fullName}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                            Text("NIK KTP: ${app.nik}", fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                                            Text("Alamat Toko: ${app.storeAddress}", fontSize = 12.sp)
                                            Text("Telepon Toko: ${app.storePhone}", fontSize = 12.sp)
                                            Text("Waktu Pengajuan: ${app.submissionDate}", fontSize = 10.sp, color = TextMuted)
                                        }

                                        // Actions if PENDING
                                        if (app.status == ApplicationStatus.PENDING) {
                                            Spacer(modifier = Modifier.height(12.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                OutlinedButton(
                                                    onClick = {
                                                        applicationToReject = app
                                                        rejectionReasonInput = ""
                                                    },
                                                    modifier = Modifier.weight(1f),
                                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AlfaRed)
                                                ) {
                                                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Tolak", fontSize = 12.sp)
                                                }

                                                Button(
                                                    onClick = { onApproveApplication(app.id) },
                                                    modifier = Modifier.weight(1f),
                                                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                                                ) {
                                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Setujui (ACC)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }

                                        // Catatan Alasan jika DITOLAK
                                        if (app.status == ApplicationStatus.REJECTED) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = AlfaRedLight,
                                                border = BorderStroke(1.dp, AlfaRed.copy(alpha = 0.3f)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalAlignment = Alignment.Top
                                                ) {
                                                    Icon(
                                                        Icons.Default.ErrorOutline,
                                                        contentDescription = null,
                                                        tint = AlfaRed,
                                                        modifier = Modifier.size(16.dp).padding(top = 1.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Column {
                                                        Text(
                                                            text = "Catatan Alasan Penolakan:",
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = AlfaRed
                                                        )
                                                        Text(
                                                            text = if (!app.rejectionReason.isNullOrBlank()) app.rejectionReason else "Tidak ada catatan alasan yang dicantumkan.",
                                                            fontSize = 11.sp,
                                                            color = TextPrimary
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
                }

                1 -> {
                    // TAB 1: PENGATURAN QRIS TOKOPAY (API & SECRET KEY)
                    var merchantId by remember { mutableStateOf(tokopayConfig.merchantId) }
                    var apiKey by remember { mutableStateOf(tokopayConfig.apiKey) }
                    var secretKey by remember { mutableStateOf(tokopayConfig.secretKey) }
                    var isSandbox by remember { mutableStateOf(tokopayConfig.isSandbox) }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CleanWhite),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.VpnKey, contentDescription = null, tint = AlfaRed)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Kredensial API QRIS Tokopay",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = TextPrimary
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Isi kredensial akun Tokopay Anda di bawah ini untuk mengintegrasikan pembayaran QRIS di Ambamart.",
                                    fontSize = 12.sp,
                                    color = TextSecondary
                                )
                                Spacer(modifier = Modifier.height(14.dp))

                                // Merchant ID
                                OutlinedTextField(
                                    value = merchantId,
                                    onValueChange = { merchantId = it },
                                    label = { Text("Merchant ID Tokopay") },
                                    leadingIcon = { Icon(Icons.Default.Business, contentDescription = null) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(10.dp))

                                // API Key
                                OutlinedTextField(
                                    value = apiKey,
                                    onValueChange = { apiKey = it },
                                    label = { Text("API Key (Tokopay)") },
                                    leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(10.dp))

                                // Secret Key
                                OutlinedTextField(
                                    value = secretKey,
                                    onValueChange = { secretKey = it },
                                    label = { Text("Secret Key (Tokopay)") },
                                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(10.dp))

                                // Sandbox Switch
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("Mode Sandbox (Testing)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                        Text("Aktifkan untuk simulasi tanpa transaksi riil", fontSize = 11.sp, color = TextSecondary)
                                    }
                                    Switch(
                                        checked = isSandbox,
                                        onCheckedChange = { isSandbox = it },
                                        colors = SwitchDefaults.colors(checkedThumbColor = AlfaRed)
                                    )
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                Button(
                                    onClick = {
                                        onSaveTokopayConfig(merchantId, apiKey, secretKey, isSandbox)
                                        showSaveConfigSuccess = true
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = AlfaRed),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("Simpan Konfigurasi QRIS", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }

                                if (onBackClick != null) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedButton(
                                        onClick = onBackClick,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(44.dp),
                                        shape = RoundedCornerShape(8.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AlfaRed)
                                    ) {
                                        Icon(Icons.Default.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp), tint = AlfaRed)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Kembali", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                }
                            }
                        }

                        // Success Alert
                        if (showSaveConfigSuccess) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = SuccessLight,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreen)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Kredensial API & Secret Key Tokopay berhasil disimpan!",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SuccessGreen
                                    )
                                }
                            }
                        }
                    }
                }

                2 -> {
                    // TAB 2: DAFTAR TOKO TERDAFTAR
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(stores, key = { it.id }) { s ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = CleanWhite),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(AlfaRedLight),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Store, contentDescription = null, tint = AlfaRed)
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(s.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text(s.address, fontSize = 11.sp, color = TextSecondary)
                                        Text("Jam Operasional: ${s.openingHours} • Telp: ${s.phone}", fontSize = 10.sp, color = TextMuted)
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    // TAB 3: PENGATURAN DISKON & BENEFIT TIER MEMBER
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CleanWhite),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.CardMembership, contentDescription = null, tint = AlfaRed)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Pengaturan Tier Member & Diskon",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = TextPrimary
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Ubah persentase diskon per kategori produk dan deskripsi benefit untuk masing-masing tier member.",
                                    fontSize = 12.sp,
                                    color = TextSecondary
                                )
                            }
                        }

                        MemberTier.entries.forEach { t ->
                            val cfg = editedTierConfigs[t] ?: getDefaultTierConfigs()[t]!!
                            val tierColor = when (t) {
                                MemberTier.BRONZE -> BronzeTier
                                MemberTier.SILVER -> SilverTier
                                MemberTier.GOLD -> GoldTier
                                MemberTier.DIAMOND -> DiamondTier
                            }
                            val rangeStr = when (t) {
                                MemberTier.BRONZE -> "0 - 100 Poin"
                                MemberTier.SILVER -> "101 - 300 Poin"
                                MemberTier.GOLD -> "301 - 500 Poin"
                                MemberTier.DIAMOND -> "501+ Poin"
                            }

                            Card(
                                colors = CardDefaults.cardColors(containerColor = CleanWhite),
                                shape = RoundedCornerShape(12.dp),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(tierColor)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "TIER ${t.title.uppercase()}",
                                                fontWeight = FontWeight.Black,
                                                fontSize = 14.sp,
                                                color = tierColor
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = SurfaceGray
                                        ) {
                                            Text(
                                                text = rangeStr,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = TextSecondary,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    // Benefit Description
                                    OutlinedTextField(
                                        value = cfg.benefitDescription,
                                        onValueChange = { newDesc ->
                                            editedTierConfigs = editedTierConfigs.toMutableMap().apply {
                                                this[t] = cfg.copy(benefitDescription = newDesc)
                                            }
                                        },
                                        label = { Text("Deskripsi Benefit Tier ${t.title}") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text("Diskon Kategori Produk (%):", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
                                    Spacer(modifier = Modifier.height(6.dp))

                                    // Row 1: Makanan & Minuman, Elektronik
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = if (cfg.foodBeverageDiscountPercent % 1.0 == 0.0) cfg.foodBeverageDiscountPercent.toInt().toString() else cfg.foodBeverageDiscountPercent.toString(),
                                            onValueChange = { val valDouble = it.toDoubleOrNull() ?: 0.0
                                                editedTierConfigs = editedTierConfigs.toMutableMap().apply {
                                                    this[t] = cfg.copy(foodBeverageDiscountPercent = valDouble)
                                                }
                                            },
                                            label = { Text("Mak&Min (%)") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = if (cfg.electronicsDiscountPercent % 1.0 == 0.0) cfg.electronicsDiscountPercent.toInt().toString() else cfg.electronicsDiscountPercent.toString(),
                                            onValueChange = { val valDouble = it.toDoubleOrNull() ?: 0.0
                                                editedTierConfigs = editedTierConfigs.toMutableMap().apply {
                                                    this[t] = cfg.copy(electronicsDiscountPercent = valDouble)
                                                }
                                            },
                                            label = { Text("Elektronik (%)") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))

                                    // Row 2: Household, Personal Care, Other
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = if (cfg.householdDiscountPercent % 1.0 == 0.0) cfg.householdDiscountPercent.toInt().toString() else cfg.householdDiscountPercent.toString(),
                                            onValueChange = { val valDouble = it.toDoubleOrNull() ?: 0.0
                                                editedTierConfigs = editedTierConfigs.toMutableMap().apply {
                                                    this[t] = cfg.copy(householdDiscountPercent = valDouble)
                                                }
                                            },
                                            label = { Text("Rumah (%)") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = if (cfg.personalCareDiscountPercent % 1.0 == 0.0) cfg.personalCareDiscountPercent.toInt().toString() else cfg.personalCareDiscountPercent.toString(),
                                            onValueChange = { val valDouble = it.toDoubleOrNull() ?: 0.0
                                                editedTierConfigs = editedTierConfigs.toMutableMap().apply {
                                                    this[t] = cfg.copy(personalCareDiscountPercent = valDouble)
                                                }
                                            },
                                            label = { Text("Perawatan (%)") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = if (cfg.otherDiscountPercent % 1.0 == 0.0) cfg.otherDiscountPercent.toInt().toString() else cfg.otherDiscountPercent.toString(),
                                            onValueChange = { val valDouble = it.toDoubleOrNull() ?: 0.0
                                                editedTierConfigs = editedTierConfigs.toMutableMap().apply {
                                                    this[t] = cfg.copy(otherDiscountPercent = valDouble)
                                                }
                                            },
                                            label = { Text("Lainnya (%)") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                onSaveTierConfigs(editedTierConfigs)
                                showSaveTierSuccess = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AlfaRed),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Simpan Pengaturan Tier Member", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }

                        if (showSaveTierSuccess) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = SuccessLight,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreen)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Pengaturan diskon & benefit tier member berhasil disimpan!",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SuccessGreen
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Modal dialog form catatan penolakan pendaftaran toko
    if (applicationToReject != null) {
        val app = applicationToReject!!
        val presetReasons = listOf(
            "Foto KTP buram / tidak terbaca",
            "NIK KTP tidak sesuai identitas",
            "Alamat toko tidak lengkap / jelas",
            "Nama toko tidak sesuai ketentuan",
            "Nomor kontak toko tidak dapat dihubungi"
        )

        AlertDialog(
            onDismissRequest = {
                applicationToReject = null
                rejectionReasonInput = ""
            },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(AlfaRedLight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Cancel,
                            contentDescription = null,
                            tint = AlfaRed,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Tolak Pendaftaran Toko",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = TextPrimary
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SurfaceGray,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "Toko: ${app.storeName}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = TextPrimary
                            )
                            Text(
                                text = "Pemohon: ${app.fullName} (@${app.username})",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }
                    }

                    Text(
                        text = "Berikan catatan alasan mengapa pendaftaran ditolak agar pemilik toko mengetahuinya:",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )

                    Text(
                        text = "Pilih Contoh Alasan Cepat:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextMuted
                    )

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(presetReasons) { preset ->
                            val isSelected = rejectionReasonInput == preset
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) AlfaRedLight else SurfaceGray,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) AlfaRed else BorderGray
                                ),
                                modifier = Modifier.clickable {
                                    rejectionReasonInput = preset
                                }
                            ) {
                                Text(
                                    text = preset,
                                    fontSize = 10.sp,
                                    color = if (isSelected) AlfaRed else TextPrimary,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = rejectionReasonInput,
                        onValueChange = { rejectionReasonInput = it },
                        label = { Text("Catatan / Alasan Penolakan") },
                        placeholder = { Text("Contoh: Foto KTP tidak jelas, silakan foto ulang.") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        maxLines = 5,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AlfaRed,
                            focusedLabelColor = AlfaRed,
                            cursorColor = AlfaRed
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val reason = rejectionReasonInput.trim().ifEmpty {
                            "Data pendaftaran toko belum memenuhi syarat verifikasi admin."
                        }
                        onRejectApplication(app.id, reason)
                        applicationToReject = null
                        rejectionReasonInput = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlfaRed),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Konfirmasi Tolak", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        applicationToReject = null
                        rejectionReasonInput = ""
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Batal", fontSize = 12.sp)
                }
            },
            containerColor = CleanWhite,
            shape = RoundedCornerShape(16.dp)
        )
    }
}
