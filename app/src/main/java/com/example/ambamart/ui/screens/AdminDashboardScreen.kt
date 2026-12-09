package com.example.ambamart.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ambamart.data.model.*
import com.example.ambamart.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    stores: List<Store>,
    ownerNames: Map<String, String>,
    tokopayConfig: TokopayConfig,
    onAddOwnerClick: () -> Unit,
    onSaveTokopayConfig: (String, String, String, Boolean) -> Unit,
    tierConfigs: Map<MemberTier, TierConfig> = getDefaultTierConfigs(),
    onSaveTierConfigs: (Map<MemberTier, TierConfig>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf(0) }
    var showSaveConfigSuccess by remember { mutableStateOf(false) }
    var editedTierConfigs by remember(tierConfigs) { mutableStateOf(tierConfigs) }
    var showSaveTierSuccess by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when (selectedTab) {
                            1 -> "Konfigurasi QRIS Tokopay"
                            2 -> "Pengaturan Tier Member"
                            else -> "Panel Admin Ambamart"
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = CleanWhite
                    )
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
                listOf("Toko & Owner (${stores.size})", "API Tokopay", "Tier Member").forEachIndexed { index, label ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = {
                            Text(
                                text = label,
                                fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 12.sp
                            )
                        }
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    // TAB 0: TOKO & OWNER (owner baru dibuat admin bersama lokasi tokonya)
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = CleanWhite),
                                shape = RoundedCornerShape(14.dp),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.AddBusiness, contentDescription = null, tint = AlfaRed)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Owner & Lokasi Toko Baru", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Pemilik toko hanya bisa didaftarkan oleh Admin. Buat akun owner sekaligus titik lokasi gerainya.",
                                        fontSize = 12.sp,
                                        color = TextSecondary
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Button(
                                        onClick = onAddOwnerClick,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(44.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = AlfaRed),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Tambah Owner & Lokasi Baru", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                }
                            }
                        }

                        item {
                            Text("Daftar Toko Terdaftar", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextPrimary)
                        }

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
                                        val owner = s.ownerUserId?.let { ownerNames[it] }
                                        Text(
                                            text = if (owner != null) "Owner: @$owner" else "Belum ada owner",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (owner != null) AlfaBlue else TextMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // TAB 1: PENGATURAN QRIS TOKOPAY (API & SECRET KEY)
                    var merchantId by remember(tokopayConfig) { mutableStateOf(tokopayConfig.merchantId) }
                    var apiKey by remember(tokopayConfig) { mutableStateOf(tokopayConfig.apiKey) }
                    var secretKey by remember(tokopayConfig) { mutableStateOf(tokopayConfig.secretKey) }
                    var isSandbox by remember(tokopayConfig) { mutableStateOf(tokopayConfig.isSandbox) }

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
                    // TAB 2: PENGATURAN DISKON & BENEFIT TIER MEMBER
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
}
