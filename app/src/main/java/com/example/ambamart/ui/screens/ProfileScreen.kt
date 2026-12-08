package com.example.ambamart.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ambamart.data.model.MemberTier
import com.example.ambamart.data.model.MemberType
import com.example.ambamart.data.model.User
import com.example.ambamart.data.model.UserRole
import com.example.ambamart.data.model.getMemberTier
import com.example.ambamart.data.repository.AmbamartRepository
import com.example.ambamart.ui.theme.*
import com.example.ambamart.utils.ImageHelper
import androidx.core.content.ContextCompat
import com.example.ambamart.ui.components.EMoneyTopUpDialog
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    user: User?,
    onLoginClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onRegisterOwnerClick: () -> Unit,
    onOpenOwnerDashboard: () -> Unit,
    onOpenAdminPanel: () -> Unit,
    onOpenTokopayConfig: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val fmt = remember { NumberFormat.getNumberInstance(Locale("id", "ID")) }
    var showFakeMoneyDialog by remember { mutableStateOf(false) }
    var showAvatarPicker by remember { mutableStateOf(false) }

    // Camera launcher for profile photo
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bmp: Bitmap? ->
        if (bmp != null) {
            AmbamartRepository.updateProfilePhoto(bmp)
            Toast.makeText(context, "Foto profil berhasil diperbarui", Toast.LENGTH_SHORT).show()
        }
    }

    // Permission launcher for Camera
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            try {
                cameraLauncher.launch(null)
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(context, "Aplikasi kamera tidak ditemukan di perangkat ini", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Gagal membuka kamera: ${e.localizedMessage ?: "Terjadi kesalahan"}", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "Izin kamera diperlukan untuk mengambil foto profil", Toast.LENGTH_SHORT).show()
        }
    }

    // Gallery launcher
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val bmp = ImageHelper.loadScaledBitmapFromUri(context, uri)
            if (bmp != null) {
                AmbamartRepository.updateProfilePhoto(bmp)
                Toast.makeText(context, "Foto profil berhasil diperbarui dari galeri", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Gagal memuat foto dari galeri", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun openCameraSafely() {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        if (hasPermission) {
            try {
                cameraLauncher.launch(null)
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(context, "Aplikasi kamera tidak ditemukan di perangkat/emulator ini", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Gagal membuka kamera: ${e.localizedMessage ?: "Terjadi kesalahan"}", Toast.LENGTH_SHORT).show()
            }
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Profil Pengguna",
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
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Profile Card
            Card(
                colors = CardDefaults.cardColors(containerColor = CleanWhite),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                if (user == null) {
                    // Guest state
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(70.dp)
                                .clip(CircleShape)
                                .background(SurfaceGray),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Person, contentDescription = null, tint = TextMuted, modifier = Modifier.size(40.dp))
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Tamu (Guest)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = "Silakan login atau daftar untuk mengakses fitur belanja dan poin",
                            fontSize = 12.sp,
                            color = TextSecondary,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onLoginClick,
                            colors = ButtonDefaults.buttonColors(containerColor = AlfaRed),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Masuk / Registrasi Member", fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    // Logged in user profile
                    val tier = getMemberTier(user.points)
                    val tierColor = when (tier) {
                        MemberTier.BRONZE -> BronzeTier
                        MemberTier.SILVER -> SilverTier
                        MemberTier.GOLD -> GoldTier
                        MemberTier.DIAMOND -> DiamondTier
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // Avatar Box
                            Box(
                                modifier = Modifier
                                    .size(70.dp)
                                    .clip(CircleShape)
                                    .border(2.dp, AlfaRed, CircleShape)
                                    .background(SurfaceGray)
                                    .clickable { showAvatarPicker = true },
                                contentAlignment = Alignment.Center
                            ) {
                                if (user.profilePhotoBitmap != null) {
                                    Image(
                                        bitmap = user.profilePhotoBitmap.asImageBitmap(),
                                        contentDescription = "Foto Profil",
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    val emoji = when (user.dummyAvatarKey) {
                                        "avatar_2" -> "👩‍💼"
                                        "avatar_3" -> "👨‍🎓"
                                        "avatar_4" -> "🧕"
                                        else -> "👨‍💼"
                                    }
                                    Text(emoji, fontSize = 34.sp)
                                }
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = user.username,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = TextPrimary
                                )
                                Text(
                                    text = user.email,
                                    fontSize = 12.sp,
                                    color = TextSecondary
                                )
                                Text(
                                    text = "Telp: ${user.phone}",
                                    fontSize = 11.sp,
                                    color = TextMuted
                                )

                                Spacer(modifier = Modifier.height(4.dp))

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = tierColor.copy(alpha = 0.15f)
                                    ) {
                                        Text(
                                            text = "Tier ${tier.title}",
                                            color = tierColor,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = if (user.memberType == MemberType.UJI_COBA) AlfaYellowLight else AlfaBlueLight
                                    ) {
                                        Text(
                                            text = if (user.memberType == MemberType.UJI_COBA) "Uji Coba" else "Member Biasa",
                                            color = if (user.memberType == MemberType.UJI_COBA) AlfaYellowDark else AlfaBlue,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = { openCameraSafely() },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(14.dp), tint = AlfaRed)
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("Kamera", fontSize = 10.sp, color = AlfaRed)
                            }

                            OutlinedButton(
                                onClick = {
                                    try {
                                        galleryLauncher.launch("image/*")
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "Gagal membuka galeri", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(14.dp), tint = TextPrimary)
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("Galeri", fontSize = 10.sp, color = TextPrimary)
                            }

                            OutlinedButton(
                                onClick = { showAvatarPicker = true },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
                            ) {
                                Text("Avatar", fontSize = 10.sp, color = TextPrimary)
                            }
                        }
                    }
                }
            }

            // MEMBER UJI COBA CONFIGURATION SECTION
            if (user != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CleanWhite),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Pengaturan Akun Uji Coba",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextPrimary
                            )

                            // Toggle Member Type
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (user.memberType == MemberType.UJI_COBA) "Mode Uji Coba: ON" else "OFF",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (user.memberType == MemberType.UJI_COBA) SuccessGreen else TextMuted
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Switch(
                                    checked = user.memberType == MemberType.UJI_COBA,
                                    onCheckedChange = { isChecked ->
                                        AmbamartRepository.setMemberType(
                                            if (isChecked) MemberType.UJI_COBA else MemberType.BIASA
                                        )
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = AlfaRed)
                                )
                            }
                        }

                        if (user.memberType == MemberType.UJI_COBA) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(AlfaYellowLight)
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Saldo Fake Money:", fontSize = 11.sp, color = TextSecondary)
                                    Text(
                                        "Rp ${fmt.format(user.fakeMoneyBalance)}",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 16.sp,
                                        color = AlfaYellowDark
                                    )
                                }

                                Button(
                                    onClick = { showFakeMoneyDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = AlfaYellowDark),
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Text("Atur Saldo", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // E-MONEY & NFC TOP-UP CARD
                            var showEMoneyDialog by remember { mutableStateOf(false) }
                            val activeEMoney by AmbamartRepository.activeEMoneyCard.collectAsState()

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(AlfaBlueLight)
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Nfc, contentDescription = null, tint = AlfaBlue)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text("E-Money & NFC (Flazz/e-Money)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                                        Text(
                                            text = if (activeEMoney != null) "${activeEMoney!!.cardType.displayName} • Rp ${fmt.format(activeEMoney!!.balance)}" else "Belum ada kartu",
                                            fontSize = 11.sp,
                                            color = TextSecondary
                                        )
                                    }
                                }

                                Button(
                                    onClick = { showEMoneyDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = AlfaBlue),
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Text("Cek & Top-Up", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            if (showEMoneyDialog) {
                                EMoneyTopUpDialog(onDismiss = { showEMoneyDialog = false })
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Simulasi Poin Demo Button
                            Text("Simulasi Poin Demo (Uji Naik Tier):", fontSize = 11.sp, color = TextSecondary)
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { AmbamartRepository.addPoints(50) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(4.dp)
                                ) {
                                    Text("+50 Poin", fontSize = 10.sp)
                                }
                                OutlinedButton(
                                    onClick = { AmbamartRepository.setPoints(150) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(4.dp)
                                ) {
                                    Text("Silver", fontSize = 10.sp)
                                }
                                OutlinedButton(
                                    onClick = { AmbamartRepository.setPoints(350) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(4.dp)
                                ) {
                                    Text("Gold", fontSize = 10.sp)
                                }
                                OutlinedButton(
                                    onClick = { AmbamartRepository.setPoints(600) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(4.dp)
                                ) {
                                    Text("Diamond", fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
            }

            // ROLE & STORE OWNER ACTION MENU
            Card(
                colors = CardDefaults.cardColors(containerColor = CleanWhite),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Menu Khusus & Navigasi Role", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextPrimary)
                    Spacer(modifier = Modifier.height(10.dp))

                    // 1. Daftar Jadi Owner Toko (If Member)
                    if (user?.role == UserRole.MEMBER) {
                        ProfileMenuItem(
                            icon = Icons.Default.Storefront,
                            iconColor = AlfaRed,
                            title = "Daftar Jadi Pemilik Toko (Owner)",
                            subtitle = "Kirim foto KTP & data gerai untuk diverifikasi Admin",
                            onClick = onRegisterOwnerClick
                        )
                        Divider(color = DividerGray, modifier = Modifier.padding(vertical = 4.dp))
                    }

                    // 2. Dashboard Pemilik Toko (If Owner)
                    if (user?.role == UserRole.STORE_OWNER) {
                        ProfileMenuItem(
                            icon = Icons.Default.Inventory,
                            iconColor = AlfaBlue,
                            title = "Dashboard Pemilik Toko",
                            subtitle = "Kelola produk gerai dan pantau data penghasilan",
                            onClick = onOpenOwnerDashboard
                        )
                        Divider(color = DividerGray, modifier = Modifier.padding(vertical = 4.dp))
                    }

                    // 3. Panel Admin (If Admin)
                    if (user?.role == UserRole.ADMIN) {
                        ProfileMenuItem(
                            icon = Icons.Default.AdminPanelSettings,
                            iconColor = AlfaYellowDark,
                            title = "Panel Admin Ambamart",
                            subtitle = "Verifikasi calon owner toko & kelola sistem",
                            onClick = onOpenAdminPanel
                        )
                        Divider(color = DividerGray, modifier = Modifier.padding(vertical = 4.dp))
                    }

                    // 4. Kredensial API Tokopay
                    ProfileMenuItem(
                        icon = Icons.Default.VpnKey,
                        iconColor = SuccessGreen,
                        title = "Konfigurasi QRIS Tokopay",
                        subtitle = "Pengaturan Merchant ID, API Key, dan Secret Key",
                        onClick = onOpenTokopayConfig
                    )

                    Divider(color = DividerGray, modifier = Modifier.padding(vertical = 4.dp))

                    // Info Ganti Role via Logout & Login
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = AlfaYellowLight,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Info, contentDescription = null, tint = AlfaYellowDark, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Ingin Beralih Role?",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = AlfaYellowDark
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Untuk beralih peran (Admin, Pemilik Toko, atau Member), silakan tekan tombol 'Keluar (Logout)' di bawah, lalu masuk kembali dengan akun yang bersangkutan.",
                                fontSize = 11.sp,
                                color = TextPrimary,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
            }

            // Logout Button
            if (user != null) {
                OutlinedButton(
                    onClick = onLogoutClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AlfaRed)
                ) {
                    Icon(Icons.Default.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Keluar (Logout)", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // DIALOG SET FAKE MONEY
    if (showFakeMoneyDialog && user != null) {
        var inputBalance by remember { mutableStateOf(user.fakeMoneyBalance.toString()) }
        AlertDialog(
            onDismissRequest = { showFakeMoneyDialog = false },
            title = { Text("Atur Saldo Fake Money", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        "Masukkan jumlah saldo uji coba yang diinginkan untuk belanja demo:",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = inputBalance,
                        onValueChange = { inputBalance = it },
                        label = { Text("Nominal Saldo (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { inputBalance = "500000" }) { Text("500rb", fontSize = 11.sp) }
                        TextButton(onClick = { inputBalance = "1000000" }) { Text("1 Juta", fontSize = 11.sp) }
                        TextButton(onClick = { inputBalance = "5000000" }) { Text("5 Juta", fontSize = 11.sp) }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amount = inputBalance.toLongOrNull() ?: 500_000L
                        AmbamartRepository.updateFakeMoneyBalance(amount)
                        showFakeMoneyDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlfaRed)
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFakeMoneyDialog = false }) { Text("Batal") }
            }
        )
    }

    // DIALOG DUMMY AVATAR SELECTOR
    if (showAvatarPicker) {
        AlertDialog(
            onDismissRequest = { showAvatarPicker = false },
            title = { Text("Pilih Foto Dummy Profil", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val avatars = listOf(
                        "avatar_1" to "👨‍💼 Avatar Pria Eksekutif",
                        "avatar_2" to "👩‍💼 Avatar Wanita Profesional",
                        "avatar_3" to "👨‍🎓 Avatar Mahasiswa Kuliah",
                        "avatar_4" to "🧕 Avatar Wanita Hijab"
                    )
                    avatars.forEach { (key, label) ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = SurfaceGray),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    AmbamartRepository.updateProfileAvatar(key)
                                    showAvatarPicker = false
                                }
                        ) {
                            Text(label, modifier = Modifier.padding(12.dp), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAvatarPicker = false }) { Text("Tutup") }
            }
        )
    }
}

@Composable
fun ProfileMenuItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconColor: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(iconColor.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TextPrimary)
            Text(subtitle, fontSize = 11.sp, color = TextSecondary)
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TextMuted, modifier = Modifier.size(20.dp))
    }
}


