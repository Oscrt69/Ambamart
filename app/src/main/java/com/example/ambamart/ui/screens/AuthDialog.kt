package com.example.ambamart.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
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
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.ambamart.data.repository.AmbamartRepository
import com.example.ambamart.ui.theme.*
import com.example.ambamart.utils.BiometricHelper
import com.example.ambamart.utils.ImageHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthDialog(
    onDismiss: () -> Unit,
    onSuccess: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var selectedTab by remember { mutableStateOf(0) } // 0: Masuk, 1: Daftar Member
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Login state
    var loginUsername by remember { mutableStateOf("") }
    var loginPassword by remember { mutableStateOf("") }

    // Register state
    var regUsername by remember { mutableStateOf("") }
    var regPassword by remember { mutableStateOf("") }
    var regEmail by remember { mutableStateOf("") }
    var regPhone by remember { mutableStateOf("") }
    var regPhotoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var regDummyAvatarKey by remember { mutableStateOf("avatar_1") }

    // Camera launcher
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bmp: Bitmap? ->
        if (bmp != null) {
            regPhotoBitmap = bmp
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
                errorMessage = "Aplikasi kamera tidak ditemukan di perangkat ini. Silakan gunakan Galeri atau Avatar."
            } catch (e: Exception) {
                errorMessage = "Gagal membuka kamera: ${e.localizedMessage ?: "Terjadi kesalahan"}"
            }
        } else {
            errorMessage = "Izin kamera diperlukan untuk mengambil foto profil."
        }
    }

    // Gallery launcher
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val bmp = ImageHelper.loadScaledBitmapFromUri(context, uri)
            if (bmp != null) {
                regPhotoBitmap = bmp
            } else {
                errorMessage = "Gagal memuat gambar dari galeri."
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
                errorMessage = "Aplikasi kamera tidak ditemukan di perangkat/emulator ini. Silakan gunakan Galeri atau Avatar."
            } catch (e: Exception) {
                errorMessage = "Gagal membuka kamera: ${e.localizedMessage ?: "Terjadi kesalahan"}"
            }
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight()
                .clip(RoundedCornerShape(20.dp)),
            color = CleanWhite,
            shadowElevation = 10.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Header Alfamart Red
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AlfaRed)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("amba", color = CleanWhite, fontWeight = FontWeight.Black, fontSize = 20.sp)
                            Text("mart", color = AlfaYellow, fontWeight = FontWeight.Black, fontSize = 20.sp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Member", color = CleanWhite, fontSize = 14.sp)
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Tutup", tint = CleanWhite)
                        }
                    }
                }

                // Tabs: Masuk / Daftar
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = CleanWhite,
                    contentColor = AlfaRed
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = {
                            selectedTab = 0
                            errorMessage = null
                        },
                        text = {
                            Text("Masuk", fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal)
                        }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = {
                            selectedTab = 1
                            errorMessage = null
                        },
                        text = {
                            Text("Daftar Member", fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal)
                        }
                    )
                }

                // Content
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Error message
                    if (errorMessage != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = AlfaRedLight,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage!!,
                                color = AlfaRedDark,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    if (selectedTab == 0) {
                        // TAB MASUK (LOGIN)
                        Text(
                            text = "Silakan masukkan username dan kata sandi Anda",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )

                        OutlinedTextField(
                            value = loginUsername,
                            onValueChange = { loginUsername = it },
                            label = { Text("Username") },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = loginPassword,
                            onValueChange = { loginPassword = it },
                            label = { Text("Password") },
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Button(
                            onClick = {
                                if (loginUsername.isBlank()) {
                                    errorMessage = "Username tidak boleh kosong!"
                                    return@Button
                                }
                                coroutineScope.launch {
                                    val res = AmbamartRepository.login(loginUsername, loginPassword)
                                    if (res.isSuccess) {
                                        onSuccess()
                                    } else {
                                        errorMessage = res.exceptionOrNull()?.message ?: "Gagal login."
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AlfaRed),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                        ) {
                            Text("Masuk Sekarang", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Biometric Login Button
                        OutlinedButton(
                            onClick = {
                                val activity = context as? FragmentActivity
                                if (activity != null) {
                                    BiometricHelper.showBiometricPrompt(
                                        activity = activity,
                                        title = "Login Biometrik Ambamart",
                                        subtitle = "Tempelkan sidik jari Anda untuk masuk",
                                        onSuccess = {
                                            coroutineScope.launch {
                                                val res = AmbamartRepository.login("member_trial", "123")
                                                if (res.isSuccess) {
                                                    onSuccess()
                                                } else {
                                                    errorMessage = "Gagal login biometrik."
                                                }
                                            }
                                        },
                                        onError = { err ->
                                            errorMessage = "Autentikasi biometrik: $err"
                                        }
                                    )
                                } else {
                                    errorMessage = "Perangkat tidak mendukung biometrik."
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AlfaRed)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fingerprint,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Login dengan Fingerprint / Biometrik", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }

                        // Contoh Akun Terdaftar untuk Login Tiap Role
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Pilih akun role terdaftar untuk login (Password: 123):",
                            fontSize = 11.sp,
                            color = TextSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    loginUsername = "admin"
                                    loginPassword = "123"
                                    errorMessage = null
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(4.dp)
                            ) {
                                Text("Admin", fontSize = 10.sp, color = TextPrimary)
                            }
                            OutlinedButton(
                                onClick = {
                                    loginUsername = "owner"
                                    loginPassword = "123"
                                    errorMessage = null
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(4.dp)
                            ) {
                                Text("Owner", fontSize = 10.sp, color = TextPrimary)
                            }
                            OutlinedButton(
                                onClick = {
                                    loginUsername = "member_trial"
                                    loginPassword = "123"
                                    errorMessage = null
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(4.dp)
                            ) {
                                Text("Uji Coba", fontSize = 10.sp, color = TextPrimary)
                            }
                            OutlinedButton(
                                onClick = {
                                    loginUsername = "member_biasa"
                                    loginPassword = "123"
                                    errorMessage = null
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(4.dp)
                            ) {
                                Text("Biasa", fontSize = 10.sp, color = TextPrimary)
                            }
                        }
                    } else {
                        // TAB DAFTAR MEMBER (REGISTRATION)
                        Text(
                            text = "Daftar untuk menikmati diskon bertingkat & 10% poin",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )

                        // Foto Profil (Kamera / Dummy)
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .border(2.dp, AlfaRed, CircleShape)
                                    .background(SurfaceGray),
                                contentAlignment = Alignment.Center
                            ) {
                                if (regPhotoBitmap != null) {
                                    Image(
                                        bitmap = regPhotoBitmap!!.asImageBitmap(),
                                        contentDescription = "Foto Profil",
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    val emoji = when (regDummyAvatarKey) {
                                        "avatar_2" -> "👩‍💼"
                                        "avatar_3" -> "👨‍🎓"
                                        "avatar_4" -> "🧕"
                                        else -> "👨‍💼"
                                    }
                                    Text(emoji, fontSize = 36.sp)
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = { openCameraSafely() },
                                    colors = ButtonDefaults.buttonColors(containerColor = AlfaRedLight),
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.height(32.dp)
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
                                            errorMessage = "Gagal membuka galeri: ${e.localizedMessage}"
                                        }
                                    },
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Galeri", fontSize = 11.sp, color = TextPrimary)
                                }

                                // Toggle dummy avatar
                                OutlinedButton(
                                    onClick = {
                                        val nextKey = when (regDummyAvatarKey) {
                                            "avatar_1" -> "avatar_2"
                                            "avatar_2" -> "avatar_3"
                                            "avatar_3" -> "avatar_4"
                                            else -> "avatar_1"
                                        }
                                        regDummyAvatarKey = nextKey
                                        regPhotoBitmap = null
                                    },
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Text("Avatar", fontSize = 11.sp, color = TextPrimary)
                                }
                            }
                        }

                        // Username
                        OutlinedTextField(
                            value = regUsername,
                            onValueChange = { regUsername = it },
                            label = { Text("Username") },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Password
                        OutlinedTextField(
                            value = regPassword,
                            onValueChange = { regPassword = it },
                            label = { Text("Password") },
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Email (tanpa verif)
                        OutlinedTextField(
                            value = regEmail,
                            onValueChange = { regEmail = it },
                            label = { Text("Email (tanpa verifikasi)") },
                            leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Nomor Telepon (tanpa verif)
                        OutlinedTextField(
                            value = regPhone,
                            onValueChange = { regPhone = it },
                            label = { Text("Nomor Telepon (tanpa verifikasi)") },
                            leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Info Member Uji Coba Default
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = AlfaYellowLight,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Akun baru otomatis menjadi 'Member Uji Coba' sehingga Anda dapat mencoba Fake Money dan fitur Skip Pembayaran.",
                                fontSize = 11.sp,
                                color = AlfaYellowDark,
                                modifier = Modifier.padding(10.dp),
                                lineHeight = 16.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Button(
                            onClick = {
                                if (regUsername.isBlank() || regPassword.isBlank()) {
                                    errorMessage = "Username dan Password wajib diisi!"
                                    return@Button
                                }
                                val emailToUse = if (regEmail.isBlank()) "${regUsername.trim()}@ambamart.com" else regEmail
                                val phoneToUse = if (regPhone.isBlank()) "08123456789" else regPhone

                                coroutineScope.launch {
                                    val res = AmbamartRepository.register(
                                        username = regUsername,
                                        pass = regPassword,
                                        email = emailToUse,
                                        phone = phoneToUse,
                                        profileBitmap = regPhotoBitmap,
                                        dummyAvatarKey = regDummyAvatarKey
                                    )
                                    if (res.isSuccess) {
                                        onSuccess()
                                    } else {
                                        errorMessage = res.exceptionOrNull()?.message ?: "Gagal registrasi."
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AlfaRed),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                        ) {
                            Text("Daftar Member Ambamart", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}
