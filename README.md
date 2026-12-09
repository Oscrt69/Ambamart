# Ambamart - Dokumentasi Teknis Menyeluruh Projek Aplikasi Mobile

Aplikasi mobile Android berbasis **Android Studio**, **Kotlin**, dan **Jetpack Compose** dengan desain visual modern terinspirasi oleh **Alfamart / Alfagift** (Putih bersih dengan aksen Merah khas Alfamart, serta aksen Kuning & Biru). Projek ini mengintegrasikan **5 Sensor Perangkat Keras Android**, **Peta Interaktif In-App (*Free Vector Map*)**, serta **Arsitektur Repository Reactive (*StateFlow*)**.

---

## 🗺️ Penjelasan Lengkap Sektor Peta & Lokasi (Maps & GPS)

### 1. API & Pendekatan yang Digunakan
Projek **Ambamart** tidak menggunakan kunci API Google Maps berbayar (*Paid Google Maps SDK*), melainkan menggunakan kombinasi pendekatan efisien dan gratis:
* **Google Play Services Fused Location Provider Client (`com.google.android.gms.location`)**: Digunakan untuk meminta izin lokasi perangkat (`ACCESS_FINE_LOCATION`) dan mengambil titik koordinat lintang (*latitude*) serta bujur (*longitude*) pengguna secara akurat.
* **Custom In-App Vector Map (`InAppStoreMapView.kt`)**: Peta interaktif vektor berbasis Jetpack Compose `Canvas` yang merender grid jalan dan pin posisi gerai secara visual di dalam aplikasi.
* **Android Intent Geo URI & Browser Fallback**: Berfungsi untuk membuka aplikasi peta eksternal (seperti Google Maps / aplikasi navigasi bawaan) saat pengguna ingin melihat rute perjalanan secara detail dari titik mereka ke gerai toko.

### 2. Bagaimana Peta Ini Terhubung (*How It Connects*)
* **Data Koordinat Gerai**: Setiap objek `Store` di dalam model data (`Product.kt`) dilengkapi dengan properti koordinat `latitude` dan `longitude` (mengambil titik pusat area Jakarta/Sudirman/Merdeka).
* **Kalkulasi Jarak (Rumus Haversine)**: Berkas [LocationHelper.kt](file:///C:/Users/USER/AndroidStudioProjects/Ambamart/app/src/main/java/com/example/ambamart/utils/LocationHelper.kt) menerima koordinat GPS perangkat saat ini, lalu menghitung jarak lengkung bumi ke setiap cabang gerai menggunakan rumus matematika **Haversine formula** dalam satuan kilometer (`distanceKm`).
* **Sinkronisasi Otomatis**: Fungsi `updateStoreDistances` di [AmbamartRepository.kt](file:///C:/Users/USER/AndroidStudioProjects/Ambamart/app/src/main/java/com/example/ambamart/data/repository/AmbamartRepository.kt) memperbarui jarak seluruh toko dan mengurutkannya secara otomatis dari yang terdekat.

### 3. Digunakan pada Fungsi Apa Saja?
* **Pencarian Toko Terdekat (*Store Picker*)**: 
  * Saat pengguna mengetuk tombol lokasi di bagian atas aplikasi (*TopBar*), dialog `StorePickerDialog` terbuka.
  * Pengguna dapat menekan tombol **"📍 GPS Terdekat"** untuk mendeteksi posisi GPS dan langsung mengurutkan daftar toko terdekat.
  * Pengguna juga dapat beralih ke tab **"Maps"** untuk melihat posisi mereka pada peta vektor in-app dan mengetuk pin gerai toko mana pun secara interaktif untuk memilihnya.

---

## 🛰️ Penjelasan Mendalam 5 Sensor Perangkat Keras

1. **📸 Sensor Kamera (Image Capture / Media Store)**
   * **API / Library**: `MediaStore.ACTION_IMAGE_CAPTURE` & `ActivityResultContracts.TakePicturePreview()`.
   * **Fungsi**: Memotret langsung dari kamera perangkat untuk **Foto Profil** akun, **Foto KTP** verifikasi calon Pemilik Gerai (*Store Owner*), serta **Foto Produk** saat Owner melakukan CRUD (*Create/Update*) produk di dashboard.

2. **📍 Sensor GPS & Lokasi (Google Play Services + In-App Map)**
   * **API / Library**: `FusedLocationProviderClient` & Custom Compose `Canvas`.
   * **Fungsi**: Melacak koordinat GPS riil, menghitung jarak gerai via rumus *Haversine*, dan merender peta interaktif in-app tanpa memerlukan konfigurasi API key eksternal.

3. **🔐 Sensor Biometrik (`BiometricPrompt`)**
   * **API / Library**: `androidx.biometric:biometric`.
   * **Fungsi**: Menyediakan autentikasi keamanan tingkat perangkat untuk **Login Cepat** (*fingerprint / face unlock*) pada dialog otentikasi serta konfirmasi keamanan saat melakukan *checkout* pembayaran.

4. **🎙️ Sensor Mikrofon / Suara (*Voice Search*)**
   * **API / Library**: Android `RecognizerIntent.ACTION_RECOGNIZE_SPEECH` (*Speech-to-Text*).
   * **Fungsi**: Mengonversi ucapan suara pengguna (bahasa Indonesia) pada bilah pencarian produk (*TopBar*) menjadi teks kata kunci secara instan.

5. **📳 Sensor Getar / Haptic Feedback (`Vibrator` & `VibrationEffect`)**
   * **API / Library**: Android `Vibrator` / `VibrationEffect`.
   * **Fungsi**: Memberikan umpan balik haptik berupa getaran berpola sukses secara otomatis pada perangkat sesaat setelah transaksi pembayaran atau pesanan berhasil diselesaikan.

---

## ⚙️ Penjelasan Detail Logika Program (Core Business Logic)

### 1. Arsitektur Backend & Cara Kerjanya (In-Memory Reactive Repository)
* **Pendekatan Backend Lokal (*Standalone Offline-First*)**: Menggunakan *Repository Pattern* berpusat pada `AmbamartRepository.kt` berbasis **Kotlin `StateFlow`**.
* **Cara Kerja**: Seluruh data aplikasi (produk, gerai, user, keranjang, pesanan) dikelola langsung di dalam memori selama sesi aktif. Setiap ada perubahan aksi, *StateFlow* memancarkan data secara instan (*reactive*) ke seluruh UI. Hal ini membuat aplikasi berjalan sangat cepat tanpa latensi jaringan dan 100% aman dari kendala *server down* saat demo kuliah.

### 2. Logika Pendaftaran & Login Member (`AuthDialog.kt`)
* Pengguna mengisi data akun (username, password, email, telepon, dan foto profil via kamera). Sistem otomatis mendaftarkan akun baru dengan *role* `MEMBER`, tipe `UJI_COBA`, saldo awal *Fake Money* Rp 750.000, serta 20 poin awal.

### 3. Logika Owner Toko & Admin Aplikasi (`StoreOwnerRegisterScreen.kt` & `AdminDashboardScreen.kt`)
* **Owner**: Calon owner mendaftar dengan melampirkan **Foto KTP** via kamera. Setelah disetujui Admin, owner dapat mengelola produk gerainya (*CRUD*) dan memantau omset.
* **Admin**: Meninjau permohonan toko *Pending*. Saat Admin menekan **Setuju (ACC)**, sistem otomatis membuat cabang toko baru dengan koordinat GPS dan menaikkan *role* pengguna menjadi `STORE_OWNER`.

### 4. Logika Penyelesaian Pembayaran, Checkout, & QR Code Pickup (`CartScreen.kt`)
* **Diskon Tier & Poin**: Total harga dipotong otomatis berdasarkan diskon kategori produk dan *tier* member (*Bronze 5%*, *Silver 8%*, *Gold 10%*, *Diamond 10%*), serta cashback **10% poin**.
* **Eksekusi & Sensor Getar**: Saat pembayaran berhasil divalidasi, sistem otomatis memicu **Sensor Getar (`VibrationHelper.vibrateSuccess`)**, mengosongkan keranjang, dan mengarahkan pengguna ke layar detail pesanan (*Pickup QR* atau *Live Timer 3 menit*).
* **Logika QR Code Pickup & Verifikasi Kasir**: Pembeli menunjukkan *Pickup QR* saat mengambil barang di toko. Owner/Kasir memindai QR tersebut melalui Dashboard Owner untuk memverifikasi pesanan dan mengubah statusnya menjadi **"Selesai"**.

---

## 🚀 Cara Menjalankan di Android Studio
1. Buka folder project di **Android Studio**.
2. Biarkan Gradle melakukan sync dependensi.
3. Jalankan aplikasi pada Emulator Android atau perangkat fisik Android (Run `app`).
