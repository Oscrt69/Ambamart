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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ambamart.data.model.ApplicationStatus
import com.example.ambamart.data.model.MemberType
import com.example.ambamart.data.model.StoreOwnerApplication
import com.example.ambamart.data.model.User
import com.example.ambamart.data.repository.AmbamartRepository
import com.example.ambamart.ui.components.StoreLocationPickerMapDialog
import com.example.ambamart.ui.theme.*
import com.example.ambamart.utils.ImageHelper
import com.example.ambamart.utils.LocationHelper
import androidx.core.content.ContextCompat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoreOwnerRegisterScreen(
    user: User?,
    applications: List<StoreOwnerApplication>,
    onBackClick: () -> Unit,
    onSuccessSubmitted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var fullName by remember { mutableStateOf("") }
    var nik by remember { mutableStateOf("") }
    var storeName by remember { mutableStateOf("") }
    var storeAddress by remember { mutableStateOf("") }
    var storePhone by remember { mutableStateOf("") }
    var storeLatitude by remember { mutableDoubleStateOf(-6.2088) }
    var storeLongitude by remember { mutableDoubleStateOf(106.8456) }
    var showMapPicker by remember { mutableStateOf(false) }
    var ktpBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSubmittedSuccess by remember { mutableStateOf(false) }
    var isEditingRejected by remember { mutableStateOf(false) }

    // Check if user already has an active application
    val existingApp = remember(applications, user) {
        applications.find { it.userId == user?.id }
    }

    // Camera launcher for KTP photo
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        if (bitmap != null) {
            ktpBitmap = bitmap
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
                errorMessage = "Aplikasi kamera tidak ditemukan di perangkat ini. Silakan gunakan Galeri atau Foto Dummy."
            } catch (e: Exception) {
                errorMessage = "Gagal membuka kamera: ${e.localizedMessage ?: "Terjadi kesalahan"}"
            }
        } else {
            errorMessage = "Izin kamera diperlukan untuk mengambil foto KTP."
        }
    }

    // Location permission launcher
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.any { it }) {
            LocationHelper.getCurrentLocation(
                context = context,
                onSuccess = { lat, lng ->
                    storeLatitude = lat
                    storeLongitude = lng
                    Toast.makeText(context, "GPS Berhasil Diambil!", Toast.LENGTH_SHORT).show()
                },
                onError = { msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            )
        } else {
            Toast.makeText(context, "Izin lokasi diperlukan untuk mengambil GPS", Toast.LENGTH_SHORT).show()
        }
    }

    // Gallery launcher
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val bmp = ImageHelper.loadScaledBitmapFromUri(context, uri)
            if (bmp != null) {
                ktpBitmap = bmp
            } else {
                errorMessage = "Gagal memuat foto KTP dari galeri."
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
                errorMessage = "Aplikasi kamera tidak ditemukan di perangkat/emulator ini. Silakan gunakan Galeri atau Foto Dummy."
            } catch (e: Exception) {
                errorMessage = "Gagal membuka kamera: ${e.localizedMessage ?: "Terjadi kesalahan"}"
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
                        text = "Daftar Pemilik Toko",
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // If already applied, show current application status card (unless user chooses to edit/re-apply after rejection)
            if (existingApp != null && !isEditingRejected) {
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
                        val (icon, color, text) = when (existingApp.status) {
                            ApplicationStatus.PENDING -> Triple(Icons.Default.HourglassTop, AlfaYellowDark, "Menunggu Persetujuan Admin")
                            ApplicationStatus.APPROVED -> Triple(Icons.Default.CheckCircle, SuccessGreen, "Pendaftaran Disetujui! Anda Sekarang Pemilik Toko")
                            ApplicationStatus.REJECTED -> Triple(Icons.Default.Cancel, AlfaRed, "Pendaftaran Ditolak")
                        }

                        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(48.dp))
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = color
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Toko: ${existingApp.storeName}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Diajukan pada: ${existingApp.submissionDate}",
                            fontSize = 11.sp,
                            color = TextSecondary
                        )

                        if (existingApp.status == ApplicationStatus.PENDING) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = AlfaYellowLight
                            ) {
                                Text(
                                    text = "💡 Tips: Anda dapat beralih ke Mode Admin melalui menu bar di atas untuk langsung menyetujui (ACC) pengajuan ini.",
                                    fontSize = 11.sp,
                                    color = AlfaYellowDark,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        // Catatan Alasan jika DITOLAK Admin & Tombol Perbaiki
                        if (existingApp.status == ApplicationStatus.REJECTED) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = AlfaRedLight,
                                border = BorderStroke(1.dp, AlfaRed.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Default.ErrorOutline,
                                            contentDescription = null,
                                            tint = AlfaRed,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Catatan Alasan Penolakan dari Admin:",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = AlfaRed
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = if (!existingApp.rejectionReason.isNullOrBlank()) {
                                            existingApp.rejectionReason
                                        } else {
                                            "Admin belum mencantumkan rincian alasan penolakan."
                                        },
                                        fontSize = 13.sp,
                                        color = TextPrimary,
                                        lineHeight = 18.sp
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Anda dapat memperbaiki berkas atau data pendaftaran dan mengajukan verifikasi ulang.",
                                fontSize = 12.sp,
                                color = TextSecondary,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    fullName = existingApp.fullName
                                    nik = existingApp.nik
                                    storeName = existingApp.storeName
                                    storeAddress = existingApp.storeAddress
                                    storePhone = existingApp.storePhone
                                    storeLatitude = existingApp.latitude
                                    storeLongitude = existingApp.longitude
                                    ktpBitmap = existingApp.ktpPhotoBitmap
                                    isEditingRejected = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AlfaRed),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Perbaiki Berkas & Ajukan Ulang", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                // Banner Informasi Perbaikan jika sedang mengedit pengajuan yang ditolak
                if (isEditingRejected && existingApp != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = AlfaRedLight),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, AlfaRed.copy(alpha = 0.35f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.EditNote, contentDescription = null, tint = AlfaRed, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Mode Perbaikan Pendaftaran Toko",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = AlfaRed
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Catatan Admin Sebelumnya: \"${existingApp.rejectionReason ?: "-"}\"",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Silakan perbaiki data di formulir ini atau unggah ulang foto KTP jika diperlukan, lalu ajukan kembali.",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }
                    }
                }
                // Header Banner
                Card(
                    colors = CardDefaults.cardColors(containerColor = CleanWhite),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Storefront, contentDescription = null, tint = AlfaRed)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Buka Gerai Toko Ambamart Anda!",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = TextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Daftarkan toko fisik/gerai Anda untuk menjual produk di aplikasi Ambamart. Data akan ditinjau oleh Admin Aplikasi.",
                            fontSize = 12.sp,
                            color = TextSecondary,
                            lineHeight = 18.sp
                        )

                        if (user?.memberType == MemberType.UJI_COBA) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = AlfaYellowLight
                            ) {
                                Text(
                                    text = "Catatan: Akun Uji Coba Anda dapat mendaftar untuk pengujian demo tugas kuliah.",
                                    fontSize = 11.sp,
                                    color = AlfaYellowDark,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                    }
                }

                // Error Message
                if (errorMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = AlfaRedLight,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage!!,
                            color = AlfaRedDark,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                // Form Registration Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = CleanWhite),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("1. Data Diri Sesuai KTP", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AlfaRed)

                        // Foto KTP (Kamera)
                        Column {
                            Text("Foto KTP Asli", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
                            Spacer(modifier = Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(SurfaceGray)
                                    .border(1.dp, BorderGray, RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (ktpBitmap != null) {
                                    Image(
                                        bitmap = ktpBitmap!!.asImageBitmap(),
                                        contentDescription = "Foto KTP",
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(Icons.Default.Badge, contentDescription = null, tint = TextMuted, modifier = Modifier.size(40.dp))
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text("Belum ada foto KTP", fontSize = 11.sp, color = TextMuted)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Button(
                                    onClick = { openCameraSafely() },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = AlfaRed),
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Kamera", fontSize = 10.sp)
                                }

                                OutlinedButton(
                                    onClick = {
                                        try {
                                            galleryLauncher.launch("image/*")
                                        } catch (e: Exception) {
                                            errorMessage = "Gagal membuka galeri: ${e.localizedMessage}"
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(14.dp), tint = TextPrimary)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Galeri", fontSize = 10.sp, color = TextPrimary)
                                }

                                OutlinedButton(
                                    onClick = {
                                        // Generate a dummy KTP bitmap for instant testing without physical camera
                                        val dummy = Bitmap.createBitmap(320, 200, Bitmap.Config.RGB_565)
                                        val canvas = android.graphics.Canvas(dummy)
                                        val paint = android.graphics.Paint().apply {
                                            color = android.graphics.Color.DKGRAY
                                            textSize = 24f
                                        }
                                        canvas.drawColor(android.graphics.Color.LTGRAY)
                                        canvas.drawText("DUMMY KTP AMBAMART", 30f, 60f, paint)
                                        canvas.drawText("NIK: 3171002901920001", 30f, 110f, paint)
                                        canvas.drawText("TERVERIFIKASI SISTEM", 30f, 150f, paint)
                                        ktpBitmap = dummy
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                                ) {
                                    Text("Dummy", fontSize = 10.sp, color = TextPrimary)
                                }
                            }
                        }

                        // Nama Sesuai KTP
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it },
                            label = { Text("Nama Sesuai KTP") },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // NIK Sesuai KTP
                        OutlinedTextField(
                            value = nik,
                            onValueChange = { if (it.length <= 16) nik = it },
                            label = { Text("NIK (16 Digit)") },
                            leadingIcon = { Icon(Icons.Default.Numbers, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Divider(color = DividerGray, modifier = Modifier.padding(vertical = 4.dp))

                        Text("2. Informasi Gerai / Toko", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AlfaRed)

                        // Nama Toko
                        OutlinedTextField(
                            value = storeName,
                            onValueChange = { storeName = it },
                            label = { Text("Nama Toko (contoh: Ambamart Fatmawati)") },
                            leadingIcon = { Icon(Icons.Default.Store, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Alamat Toko
                        OutlinedTextField(
                            value = storeAddress,
                            onValueChange = { storeAddress = it },
                            label = { Text("Alamat Lengkap Toko") },
                            leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                            singleLine = false,
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // MAP PICKER & GPS BUTTONS
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { showMapPicker = true },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = AlfaRedDark),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("📍 Pilih dari Maps", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }

                            OutlinedButton(
                                onClick = {
                                    if (LocationHelper.hasLocationPermission(context)) {
                                        LocationHelper.getCurrentLocation(
                                            context = context,
                                            onSuccess = { lat, lng ->
                                                storeLatitude = lat
                                                storeLongitude = lng
                                                Toast.makeText(context, "GPS Berhasil Diambil!", Toast.LENGTH_SHORT).show()
                                            },
                                            onError = { msg ->
                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            }
                                        )
                                    } else {
                                        locationPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp), tint = AlfaBlue)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("🎯 GPS Saya", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                            }
                        }

                        // Latitude & Longitude Inputs
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = storeLatitude.toString(),
                                onValueChange = {
                                    storeLatitude = it.toDoubleOrNull() ?: storeLatitude
                                },
                                label = { Text("Latitude") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )

                            OutlinedTextField(
                                value = storeLongitude.toString(),
                                onValueChange = {
                                    storeLongitude = it.toDoubleOrNull() ?: storeLongitude
                                },
                                label = { Text("Longitude") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Text(
                            text = "📌 Koordinat Latitude & Longitude menentukan titik lokasi gerai Anda pada peta.",
                            fontSize = 10.sp,
                            color = TextMuted
                        )

                        // Nomor Telepon Toko
                        OutlinedTextField(
                            value = storePhone,
                            onValueChange = { storePhone = it },
                            label = { Text("Nomor Telepon Toko") },
                            leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Submit Button
                        Button(
                            onClick = {
                                if (fullName.isBlank() || nik.isBlank() || storeName.isBlank() || storeAddress.isBlank() || storePhone.isBlank()) {
                                    errorMessage = "Mohon lengkapi semua data formulir!"
                                    return@Button
                                }
                                coroutineScope.launch {
                                    val res = AmbamartRepository.submitStoreOwnerApplication(
                                        fullName = fullName,
                                        nik = nik,
                                        storeName = storeName,
                                        storeAddress = storeAddress,
                                        storePhone = storePhone,
                                        latitude = storeLatitude,
                                        longitude = storeLongitude,
                                        ktpBitmap = ktpBitmap
                                    )
                                    if (res.isSuccess) {
                                        isSubmittedSuccess = true
                                        isEditingRejected = false
                                        onSuccessSubmitted()
                                    } else {
                                        errorMessage = res.exceptionOrNull()?.message ?: "Gagal mengirimkan pengajuan."
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AlfaRed),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (isEditingRejected) "Kirim Ulang Pengajuan Toko" else "Ajukan Jadi Pemilik Toko",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }

                        if (isEditingRejected) {
                            OutlinedButton(
                                onClick = { isEditingRejected = false },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Batal Ubah, Kembali ke Status", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMapPicker) {
        StoreLocationPickerMapDialog(
            initialLatitude = storeLatitude,
            initialLongitude = storeLongitude,
            onLocationPicked = { lat, lng ->
                storeLatitude = lat
                storeLongitude = lng
            },
            onDismiss = { showMapPicker = false }
        )
    }
}
