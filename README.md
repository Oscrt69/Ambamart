# Ambamart - Aplikasi Mobile Belanja Online & Integrasi Sensor Android

Aplikasi mobile Android berbasis **Android Studio**, **Kotlin**, dan **Jetpack Compose** dengan desain visual modern terinspirasi oleh **Alfamart / Alfagift** (Putih bersih dengan aksen Merah khas Alfamart, serta aksen Kuning & Biru). Projek ini juga mengintegrasikan **5 Sensor Perangkat Keras Android** serta **Arsitektur Logika Repository Reactive (*StateFlow*)**.

---

## 🛰️ Penjelasan 5 Sensor Perangkat Keras yang Digunakan

1. **📸 Sensor Kamera (Image Capture / Media Store)**
   * **Implementasi**: Menggunakan `MediaStore.ACTION_IMAGE_CAPTURE` (`ActivityResultContracts.TakePicturePreview()`).
   * **Fungsi di Aplikasi**:
     * Pengambilan **Foto Profil** saat registrasi atau perubahan akun member.
     * Pengambilan **Foto KTP** saat pendaftaran calon Pemilik Gerai Toko (*Store Owner*).
     * Pengambilan **Foto Produk** saat penambahan/pengeditan produk (*CRUD Product*) oleh Owner Toko.

2. **📍 Sensor GPS & Lokasi (`FusedLocationProviderClient` & `InAppStoreMapView`)**
   * **Implementasi**: Menggunakan Google Play Services Location (`FusedLocationProviderClient`) dan rumus *Haversine* untuk kalkulasi jarak.
   * **Fungsi di Aplikasi**:
     * Mendeteksi koordinat lintang (*latitude*) dan bujur (*longitude*) perangkat secara akurat.
     * Menghitung jarak kilometer dari posisi pengguna ke setiap cabang gerai Ambamart secara *real-time*.
     * **Peta Interaktif In-App (`InAppStoreMapView`)**: Menyediakan kanvas peta vektor interaktif di dalam aplikasi lengkap dengan titik posisi GPS pengguna (radar biru) dan pin gerai toko. Pengguna dapat mengetuk pin toko pada peta untuk memilih gerai.

3. **🔐 Sensor Biometrik (`BiometricPrompt`)**
   * **Implementasi**: Menggunakan pustaka `androidx.biometric:biometric` (`BiometricPrompt`).
   * **Fungsi di Aplikasi**:
     * **Login Cepat**: Masuk ke akun member menggunakan verifikasi sidik jari (*Fingerprint*) atau pemindaian wajah (*Face ID*).
     * **Checkout Aman**: Memverifikasi identitas pengguna dengan sidik jari sebelum transaksi pembayaran pesanan diproses.

4. **🎙️ Sensor Mikrofon / Suara (`SpeechRecognizer` / `RecognizerIntent`)**
   * **Implementasi**: Menggunakan Android `RecognizerIntent.ACTION_RECOGNIZE_SPEECH` (*Speech-to-Text*).
   * **Fungsi di Aplikasi**:
     * Fitur **Voice Search** pada kolom pencarian produk di bagian atas aplikasi (*TopBar*).
     * Pengguna dapat mengetuk ikon mikrofon dan mengucapkan nama produk (misal: *"Susu kental manis"* atau *"Laptop"*), dan sistem akan otomatis mengetikkan kata kunci tersebut untuk menyaring katalog produk secara instan.

5. **📳 Sensor Getar / Haptic Feedback (`Vibrator` & `VibrationEffect`)**
   * **Implementasi**: Menggunakan Android `Vibrator` dan `VibrationEffect` melalui [VibrationHelper.kt](file:///C:/Users/USER/AndroidStudioProjects/Ambamart/app/src/main/java/com/example/ambamart/utils/VibrationHelper.kt).
   * **Fungsi di Aplikasi**:
     * Memberikan **umpan balik haptik (*haptic feedback*) berupa getaran berpola sukses** secara otomatis sesaat setelah transaksi pembayaran atau *checkout* pesanan berhasil diselesaikan.

---

## ⚙️ Penjelasan Logika yang Berjalan pada Projek

### 1. Arsitektur Repository & Reactive State Management (`AmbamartRepository.kt`)
* **Pola In-Memory Reactive State**: Projek ini menggunakan *Singleton Repository* (`AmbamartRepository`) yang mengelola seluruh data aplikasi menggunakan **Kotlin `StateFlow`**.
* **Cara Kerja**:
  * Seluruh data (pengguna aktif, daftar produk, cabang toko, keranjang belanja, riwayat pesanan, dan konfigurasi) disimpan dan diproses secara lokal dalam memori (*offline-first*).
  * Setiap kali ada perubahan data (misal: kuantitas keranjang bertambah, saldo fake money berkurang, atau pesanan baru dibuat), *StateFlow* memancarkan pembaruan secara instan (*reactive*), sehingga seluruh UI ter-render ulang secara *real-time* tanpa latensi jaringan.
  * Sangat andal untuk demo kuliah karena selalu bersih, cepat, dan tidak bergantung pada server eksternal.

### 2. Sistem 4 Role Pengguna
* **Guest (Tamu)**: Dapat menjelajahi katalog, mencari produk, melihat promo, dan memilih gerai toko. Tombol beli/keranjang akan otomatis memicu modal login/registrasi.
* **Member (Pelanggan)**: 
  * *Member Uji Coba*: Mendapatkan saldo *Fake Money* yang bisa diatur bebas dan opsi *Skip Pembayaran* untuk pengujian cepat.
  * *Member Biasa*: Pembayaran menggunakan QRIS Tokopay.
  * *Sistem Tier & Cashback*: Bronze (diskon 5% F&B), Silver (8%), Gold (10% F&B + Elektronik), dan Diamond (10% semua produk tanpa terkecuali), serta cashback **10% poin dari total bayar**.
* **Owner Toko (Pemilik Gerai)**: Mengelola manajemen produk (tambah, ubah harga/stok, hapus) khusus untuk gerai tempatnya terdaftar.
* **Admin Aplikasi**: Meninjau pendaftaran calon owner (verifikasi foto KTP), mengatur kredensial API Tokopay, dan memonitor seluruh gerai.

### 3. Logika Alur Pembelian & Pemenuhan Pesanan (`CartScreen.kt` & `OrderDetailScreen.kt`)
* **Metode Fulfillment**:
  * *Ambil di Toko*: Menghasilkan kode QR pengambilan pesanan (*Pickup QR*) dengan rincian teks lengkap untuk kasir.
  * *Anter ke Rumah*: Menjalankan coroutine *Live Timer Countdown* selama **3 menit** (`03:00` hingga `00:00`) untuk simulasi pengantaran kurir.
* **Konfirmasi & Eksekusi Pembayaran**:
  * Pengguna memilih metode pembayaran (QRIS Tokopay, Fake Money, atau Skip Pembayaran).
  * Setelah pembayaran disetujui, sistem memicu **Sensor Getar (`VibrationHelper.vibrateSuccess`)**, mencatat riwayat pesanan, dan mengosongkan keranjang.

---

## 📂 Struktur Arsitektur Kode
```
app/src/main/java/com/example/ambamart/
├── MainActivity.kt                      # Entry point (Edge-to-edge & AppCompatActivity)
├── data/
│   ├── model/
│   │   ├── User.kt                      # Role, MemberTier, MemberType, StoreOwnerApplication
│   │   ├── Product.kt                   # ProductCategory, Product, Store, CartItem
│   │   └── Order.kt                     # Order, OrderItem, FulfillmentType, PaymentMethod, TokopayConfig
│   └── repository/
│       └── AmbamartRepository.kt        # StateFlow repository terpusat dengan data seed & countdown
└── ui/
    ├── AmbamartApp.kt                   # Root navigation & state manager
    ├── theme/
    │   ├── Color.kt                     # Alfamart Red (#ED1C24), Yellow, Blue & Neutral palette
    │   └── Theme.kt                     # Ambamart Material3 Theme
    ├── components/
    │   ├── AmbamartTopBar.kt            # Header merah, logo, pencarian + Voice Search (Mic), pemilih toko
    │   ├── AmbamartBottomBar.kt         # Navigasi tab responsif role
    │   ├── MemberCardView.kt            # Kartu digital member Alfagift dengan barcode & poin
    │   ├── ProductCard.kt               # Kartu produk dengan badge diskon tier
    │   ├── QrCodeImage.kt               # Generator QR Code berbasis ZXing
    │   ├── StorePickerDialog.kt         # Dialog gerai dengan toggle List vs Peta In-App
    │   └── InAppStoreMapView.kt         # Peta interaktif vektor in-app gerai toko & GPS user
    └── screens/
        ├── HomeScreen.kt                # Beranda, banner promo, filter kategori & grid produk
        ├── CartScreen.kt                # Keranjang, kalkulasi diskon, fulfillment & pemicu getar sukses
        ├── OrderDetailScreen.kt         # Tampilan QR ambil toko & timer 3 menit anter rumah
        ├── OrderHistoryScreen.kt        # Riwayat seluruh pesanan
        ├── PromoScreen.kt               # Rincian keuntungan tingkatan member & voucher
        ├── StoreOwnerRegisterScreen.kt  # Form pendaftaran owner toko dengan foto KTP kamera
        ├── OwnerDashboardScreen.kt      # Dashboard pendapatan & kelola produk (CRUD)
        ├── AdminDashboardScreen.kt      # Panel verifikasi (ACC) owner toko & setting API Tokopay
        ├── ProfileScreen.kt             # Profil akun, ganti foto kamera, simulator tier & fake money
        └── AuthDialog.kt                # Dialog login (password & biometrik) & registrasi member
```

---

## 🚀 Cara Menjalankan di Android Studio
1. Buka folder project di **Android Studio**.
2. Biarkan Gradle melakukan sync dependensi.
3. Jalankan aplikasi pada Emulator Android atau perangkat fisik Android (Run `app`).
