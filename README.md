# Ambamart - Aplikasi Mobile Belanja Online & Integrasi Sensor Android

Aplikasi mobile Android berbasis **Android Studio**, **Kotlin**, dan **Jetpack Compose** dengan desain visual modern terinspirasi oleh **Alfamart / Alfagift** (Putih bersih dengan aksen Merah khas Alfamart, serta aksen Kuning & Biru). Projek ini mengintegrasikan **5 Sensor Perangkat Keras Android**, **Peta Interaktif OSMdroid (Esri Street Maps)**, serta **Arsitektur Repository Reactive (*StateFlow*)** dengan backend **Supabase** (Auth, Postgres + RLS, Storage).

---

## 🗺️ Penjelasan Peta & Lokasi (OSMdroid + Esri Street Maps)

1. **Pustaka & Teknologi Peta**:
   * Menggunakan **OSMdroid (`org.osmdroid:osmdroid-android`)** sebagai mesin *rendering* peta di dalam aplikasi (*In-App Map*).
   * Menggunakan tile peta **Esri World Street Map** (`Esri Street Maps`) yang 100% gratis dan tidak memerlukan *API Key* Google Cloud.
   * Menggunakan **Google Play Services Location (`FusedLocationProviderClient`)** untuk mendeteksi koordinat GPS perangkat secara akurat.
2. **Cara Kerja & Kalkulasi Jarak**:
   * Setiap gerai toko memiliki titik koordinat *latitude* dan *longitude*.
   * Menggunakan rumus matematika **Haversine formula** (`LocationHelper.kt`) untuk menghitung jarak lengkung bumi dari posisi GPS pengguna ke setiap cabang toko dalam satuan kilometer (`distanceKm`), lalu mengurutkannya secara otomatis dari yang terdekat.
3. **Digunakan Pada**:
   * Dialog Pilih Gerai Toko (`StorePickerDialog.kt`) yang menyediakan tombol **"GPS Terdekat"** serta tab **"Maps"** (peta interaktif OSMdroid Esri Street Maps) untuk memilih cabang gerai secara visual.

---

## 🛰️ Penjelasan 5 Sensor Perangkat Keras yang Digunakan (Implementasi Nyata)

1. **📸 Sensor Kamera (Image Capture)**
   * **Fungsi / Metode dipanggil**: Memotret foto menggunakan Intent kamera sistem melalui kontrak `ActivityResultContracts.TakePicturePreview()`.
   * **Potongan Kode**:
     ```kotlin
     val cameraLauncher = rememberLauncherForActivityResult(
         contract = ActivityResultContracts.TakePicturePreview()
     ) { bitmap: Bitmap? ->
         if (bitmap != null) { ktpBitmap = bitmap }
     }
     cameraLauncher.launch(null)
     ```
   * **Sumber Kode**: [AuthDialog.kt](file:///D:/Ambamart/app/src/main/java/com/example/ambamart/ui/screens/AuthDialog.kt), [OwnerDashboardScreen.kt](file:///D:/Ambamart/app/src/main/java/com/example/ambamart/ui/screens/OwnerDashboardScreen.kt), dan [ProfileScreen.kt](file:///D:/Ambamart/app/src/main/java/com/example/ambamart/ui/screens/ProfileScreen.kt).

2. **📍 Sensor GPS & Lokasi (Fused Location + OSMdroid)**
   * **Fungsi / Metode dipanggil**: Memanggil `fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)` untuk mendeteksi koordinat GPS riil perangkat serta menghitung jarak gerai menggunakan rumus Haversine.
   * **Potongan Kode**:
     ```kotlin
     val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
     fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
         .addOnSuccessListener { location: Location? ->
             if (location != null) { onSuccess(location.latitude, location.longitude) }
         }
     ```
   * **Sumber Kode**: [LocationHelper.kt](file:///D:/Ambamart/app/src/main/java/com/example/ambamart/utils/LocationHelper.kt).

3. **🔐 Sensor Biometrik (`BiometricPrompt`)**
   * **Fungsi / Metode dipanggil**: Memanggil `BiometricPrompt.authenticate(promptInfo)` untuk autentikasi sidik jari/wajah.
   * **Potongan Kode**:
     ```kotlin
     val biometricPrompt = BiometricPrompt(activity, executor, object : BiometricPrompt.AuthenticationCallback() {
         override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
             onSuccess()
         }
     })
     biometricPrompt.authenticate(promptInfo)
     ```
   * **Sumber Kode**: [BiometricHelper.kt](file:///D:/Ambamart/app/src/main/java/com/example/ambamart/utils/BiometricHelper.kt).

4. **🎙️ Sensor Mikrofon / Suara (*Voice Search*)**
   * **Fungsi / Metode dipanggil**: Memanggil *Speech-to-Text* intent `RecognizerIntent.ACTION_RECOGNIZE_SPEECH` untuk pencarian suara.
   * **Potongan Kode**:
     ```kotlin
     val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
         putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
         putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
         putExtra(RecognizerIntent.EXTRA_PROMPT, "Katakan nama produk yang ingin dicari...")
     }
     speechRecognizerLauncher.launch(intent)
     ```
   * **Sumber Kode**: [AmbamartTopBar.kt](file:///D:/Ambamart/app/src/main/java/com/example/ambamart/ui/components/AmbamartTopBar.kt).

5. **📳 Sensor Getar / Haptic Feedback (`Vibrator` & `VibrationEffect`)**
   * **Fungsi / Metode dipanggil**: Memanggil `Vibrator.vibrate(VibrationEffect.createWaveform(...))` untuk memberikan umpan balik getar sukses (*success haptic feedback*).
   * **Potongan Kode**:
     ```kotlin
     val effect = VibrationEffect.createWaveform(longArrayOf(0, 100, 50, 200), -1)
     vibrator.vibrate(effect)
     ```
   * **Sumber Kode**: [VibrationHelper.kt](file:///D:/Ambamart/app/src/main/java/com/example/ambamart/utils/VibrationHelper.kt).

---

## ⚙️ Penjelasan Logika Program (Core Business Logic)

### 1. Arsitektur Backend (Supabase + `AmbamartRepository.kt`)
* **Supabase**: login memakai Supabase Auth (username dipetakan ke email internal `<username>@ambamart.app`), data di Postgres dengan **Row Level Security**, foto profil & produk di Storage bucket `images`. Skema lengkap, aturan akses, fungsi RPC, dan data demo ada di [`supabase/schema.sql`](supabase/schema.sql).
* **StateFlow Repository**: UI membaca `StateFlow` dari repository; aksi pengguna langsung memperbarui UI (*optimistic update*) lalu disimpan ke Supabase. Data disegarkan otomatis tiap 15 detik.
* **Offline fallback**: daftar gerai & produk demo tetap tampil jika internet tidak tersedia saat demo.
* **Aksi sensitif lewat RPC server**: status pesanan hanya bisa diubah lewat `set_order_status()` (hanya owner toko terkait/admin), dan akun owner baru hanya bisa dibuat lewat `admin_create_store_owner()` (hanya admin).

### 2. Sistem Role Pengguna (setiap akun hanya membuka panel perannya)
* **Guest**: Menjelajahi katalog, mencari produk, promo, dan toko. Tombol pembelian otomatis memicu modal login/registrasi.
* **Member (Pembeli)**: satu-satunya role yang bisa berbelanja.
  * *Member Uji Coba*: Menggunakan *Fake Money* dan *Skip Pembayaran*.
  * *Member Biasa*: Pembayaran QRIS Tokopay.
  * *Tier & Cashback*: Bronze (5%), Silver (8%), Gold (10%), Diamond (10% semua produk), serta cashback **10% poin dari total bayar**.
* **Owner Toko**: hanya dibuat oleh Admin (pembeli tidak bisa mendaftar jadi owner). Menu owner: **Toko Saya** (konfirmasi pengantaran, penjualan & riwayat, CRUD produk), **Scan QR** pembayaran/pengambilan, dan **Akun**.
* **Admin**: hanya **Panel Admin** dan **Akun**. Panel berisi tombol **Tambah Owner & Lokasi Baru** (akun owner + gerai baru dengan titik peta/GPS), pengaturan API Tokopay, dan diskon *tier*.

### 3. Logika Checkout, Pengantaran & QR Code Pickup
* **Fulfillment & Pembayaran**: *Ambil di Toko* menghasilkan QR Code pengambilan pesanan (*Pickup QR*) berbasis ZXing. *Anter ke Rumah* berstatus "Kurir Sedang Mengantar" sampai owner menekan **Sudah Sampai** di dashboard toko. Saat pembayaran sukses, sistem memicu **Sensor Getar (`VibrationHelper`)**.
* **Verifikasi Kasir (*QR Pickup Verification*)**: owner memindai QR pembeli di tab **Scan QR**; pesanan yang cocok langsung `SELESAI`. Owner juga bisa menyelesaikan atau menandai **Gagal** dari daftar pesanan.
* **Pesanan Gagal**: saldo *Fake Money* dikembalikan dan poin dari pesanan itu dibatalkan (dijalankan di server).
* **Riwayat**: tab **Pesanan** menampilkan pesanan aktif; tombol **Riwayat** membuka pesanan yang sudah selesai atau gagal.

### 4. Akun Demo (password semua: `123`)
Tersedia sebagai tombol **Masuk cepat** di dialog login.

| Username | Role | Keterangan |
|---|---|---|
| `admin` | Admin | Panel admin |
| `owner_rusdi` | Owner | Ambamart Rusdi |
| `owner_nasir` | Owner | Ambamart Nasir |
| `owner_rizman` | Owner | Ambamart Rizman |
| `member_trial` | Member Uji Coba | Fake Money Rp 1.000.000 |
| `member_biasa` | Member Biasa | Bayar QRIS Tokopay |

---

## 📂 Struktur Arsitektur Kode
```
app/src/main/java/com/example/ambamart/
├── MainActivity.kt                      # Entry point (Edge-to-edge & AppCompatActivity)
├── data/
│   ├── model/                           # User, Product, Store, CartItem, Order, TokopayConfig
│   ├── remote/                          # SupabaseClient (publishable key) & mapping baris tabel
│   └── repository/
│       └── AmbamartRepository.kt        # StateFlow repository terpusat + sinkronisasi Supabase
└── ui/
    ├── AmbamartApp.kt                   # Root navigation & state manager
    ├── components/
    │   ├── AmbamartTopBar.kt            # Header merah, pencarian + Voice Search (Mic)
    │   ├── StorePickerDialog.kt         # Dialog gerai dengan toggle List vs Peta OSMdroid
    │   ├── InAppStoreMapView.kt         # Peta interaktif OSMdroid (Esri Street Maps) & GPS user
    │   └── QrCodeImage.kt               # Generator QR Code berbasis ZXing
    └── screens/                         # HomeScreen, CartScreen, OrderDetailScreen, OwnerDashboardScreen,
                                         # AdminDashboardScreen, AddStoreOwnerScreen, ProfileScreen, dll.
supabase/schema.sql                      # Skema database, RLS, RPC, dan data demo
```

---

## 🚀 Cara Menjalankan di Android Studio
1. Buka folder project di **Android Studio**.
2. Biarkan Gradle melakukan sync dependensi.
3. Jalankan aplikasi pada Emulator Android atau perangkat fisik Android (Run `app`).

**Menyiapkan project Supabase sendiri (opsional)**: jalankan `supabase/schema.sql` di SQL Editor Supabase, matikan **Authentication → Email → Confirm email**, lalu ganti URL & *publishable key* di `data/remote/SupabaseClient.kt`.
