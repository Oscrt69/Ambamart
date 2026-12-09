# Ambamart - Aplikasi Mobile Belanja Online & Integrasi Sensor Android

Aplikasi mobile Android berbasis **Android Studio**, **Kotlin**, dan **Jetpack Compose** dengan desain visual modern terinspirasi oleh **Alfamart / Alfagift** (Putih bersih dengan aksen Merah khas Alfamart, serta aksen Kuning & Biru). Projek ini mengintegrasikan **5 Sensor Perangkat Keras Android**, **Peta Interaktif OSMdroid (Esri Street Maps)**, serta **Arsitektur Repository Reactive (*StateFlow*)**.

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
   * **Implementasi**: Menggunakan Intent `MediaStore.ACTION_IMAGE_CAPTURE` (`ActivityResultContracts.TakePicturePreview()`).
   * **Fungsi**: Memotret foto profil akun member, foto KTP pendaftaran *Store Owner*, dan foto produk pada manajemen CRUD produk oleh *Owner*.

2. **📍 Sensor GPS & Lokasi (Fused Location + OSMdroid)**
   * **Implementasi**: `FusedLocationProviderClient` + `osmdroid-android` (Esri Street Maps).
   * **Fungsi**: Melacak posisi GPS riil, menghitung jarak gerai via rumus *Haversine*, dan menampilkan peta jalan raya interaktif langsung di dalam aplikasi.

3. **🔐 Sensor Biometrik (`BiometricPrompt`)**
   * **Implementasi**: Pustaka `androidx.biometric:biometric`.
   * **Fungsi**: Memberikan keamanan login cepat (*fingerprint / face unlock*) dan konfirmasi keamanan saat melakukan *checkout* pembayaran.

4. **🎙️ Sensor Mikrofon / Suara (*Voice Search*)**
   * **Implementasi**: `RecognizerIntent.ACTION_RECOGNIZE_SPEECH` (*Speech-to-Text*).
   * **Fungsi**: Pencarian produk berbasis suara pada bilah pencarian (*TopBar*). Pengguna dapat mengucapkan nama barang (misal: *"Susu kental manis"*), dan sistem otomatis mengisi kata kunci pencarian.

5. **📳 Sensor Getar / Haptic Feedback (`Vibrator` & `VibrationEffect`)**
   * **Implementasi**: Android `Vibrator` / `VibrationEffect` melalui [VibrationHelper.kt](file:///C:/Users/USER/AndroidStudioProjects/Ambamart/app/src/main/java/com/example/ambamart/utils/VibrationHelper.kt).
   * **Fungsi**: Memberikan umpan balik haptik berupa getaran sukses (*success vibration pattern*) secara otomatis sesaat setelah pesanan atau pembayaran berhasil diselesaikan.

---

## ⚙️ Penjelasan Logika Program (Core Business Logic)

### 1. Arsitektur Backend Lokal (`AmbamartRepository.kt`)
* **StateFlow Repository (Offline-First)**: Seluruh data (produk, gerai toko, akun, keranjang, pesanan) dikelola secara lokal dalam memori menggunakan Kotlin **`StateFlow`**. Setiap kali ada aksi, data diperbarui secara *reactive* dan UI langsung ter-render ulang secara *real-time* tanpa latensi jaringan.

### 2. Sistem 4 Role Pengguna
* **Guest**: Menjelajahi katalog, mencari produk, promo, dan toko. Tombol pembelian otomatis memicu modal login/registrasi.
* **Member**: 
  * *Member Uji Coba*: Menggunakan *Fake Money* dan *Skip Pembayaran*.
  * *Member Biasa*: Pembayaran QRIS Tokopay.
  * *Tier & Cashback*: Bronze (5%), Silver (8%), Gold (10%), Diamond (10% semua produk), serta cashback **10% poin dari total bayar**.
* **Owner Toko**: Mendaftar via foto KTP kamera. Setelah disetujui Admin, owner dapat mengelola produk gerainya (*CRUD*) dan memantau pendapatan.
* **Admin**: Meninjau pengajuan toko (*Pending*), menyetujui (ACC) toko baru, serta mengatur kredensial API Tokopay & diskon *tier*.

### 3. Logika Checkout & QR Code Pickup
* **Fulfillment & Pembayaran**: Pilihan *Ambil di Toko* menghasilkan QR Code pengambilan pesanan (*Pickup QR*) berbasis ZXing, sedangkan *Anter ke Rumah* menjalankan *Live Timer Countdown* 3 menit. Saat pembayaran sukses, sistem memicu **Sensor Getar (`VibrationHelper`)**.
* **Verifikasi Kasir (*QR Pickup Verification*)**: Pemilik toko memindai QR Code pembeli di Dashboard Owner untuk mencocokkan pesanan dan menyelesaikan transaksi (`OrderStatus.SELESAI`).

---

## 📂 Struktur Arsitektur Kode
```
app/src/main/java/com/example/ambamart/
├── MainActivity.kt                      # Entry point (Edge-to-edge & AppCompatActivity)
├── data/
│   ├── model/                           # User, Product, Store, CartItem, Order, TokopayConfig
│   └── repository/
│       └── AmbamartRepository.kt        # StateFlow repository terpusat dengan data seed
└── ui/
    ├── AmbamartApp.kt                   # Root navigation & state manager
    ├── components/
    │   ├── AmbamartTopBar.kt            # Header merah, pencarian + Voice Search (Mic)
    │   ├── StorePickerDialog.kt         # Dialog gerai dengan toggle List vs Peta OSMdroid
    │   ├── InAppStoreMapView.kt         # Peta interaktif OSMdroid (Esri Street Maps) & GPS user
    │   └── QrCodeImage.kt               # Generator QR Code berbasis ZXing
    └── screens/                         # HomeScreen, CartScreen, OrderDetailScreen, ProfileScreen, dll.
```

---

## 🚀 Cara Menjalankan di Android Studio
1. Buka folder project di **Android Studio**.
2. Biarkan Gradle melakukan sync dependensi.
3. Jalankan aplikasi pada Emulator Android atau perangkat fisik Android (Run `app`).
