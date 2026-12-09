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

## 🛠️ Arsitektur Backend & Cara Kerjanya (In-Memory Reactive Repository)

* **Pendekatan Backend Lokal (*Standalone Offline-First*)**: Ambamart menggunakan pola *Repository Pattern* berpusat pada `AmbamartRepository.kt` yang bertindak sebagai *Local Reactive Backend* berbasis **Kotlin `StateFlow`**.
* **Bagaimana Cara Kerjanya?**:
  * Seluruh data aplikasi (seperti daftar produk, gerai toko, akun pengguna, keranjang belanja, dan riwayat pesanan) disimpan dan dikelola langsung di dalam memori aplikasi selama sesi aktif (*in-memory*).
  * Setiap kali terjadi aksi (misal: penambahan produk oleh *owner*, perubahan saldo, atau pembuatan pesanan baru), *StateFlow* memancarkan pembaruan data secara instan (*reactive*), sehingga seluruh komponen UI memperbarui tampilannya secara *real-time*.
  * **Kelebihan**: Aplikasi berjalan sangat cepat tanpa latensi jaringan, 100% bebas dari gangguan *server down* atau koneksi terputus, serta sangat bersih dan andal untuk keperluan demonstrasi/presentasi tugas kuliah.

---

## ⚙️ Penjelasan Detail Logika Program (Core Business Logic)

### 1. Logika Pendaftaran & Login Member (`AuthDialog.kt`)
* **Pendaftaran (*Register*)**: Pengguna memasukkan *username*, *password*, email, telepon, dan foto profil opsional (via kamera). Sistem secara otomatis mendaftarkan akun baru dengan *role* `MEMBER`, tipe `UJI_COBA`, saldo awal *Fake Money* Rp 750.000, serta 20 poin awal.
* **Login & Biometrik**: Pengguna dapat masuk menggunakan *username* & *password* manual, atau menggunakan **Login Biometrik** (`BiometricHelper`) untuk verifikasi sidik jari/wajah secara instan.

### 2. Logika Owner Toko / Pemilik Gerai (`StoreOwnerRegisterScreen.kt` & `OwnerDashboardScreen.kt`)
* **Pendaftaran Owner**: Calon pemilik gerai mengisi formulir (Nama Gerai, Alamat, NIK, dan **Foto KTP** via kamera) yang dikirim ke sistem dengan status awal *Pending*.
* **Dashboard & Manajemen Produk (CRUD)**: Setelah disetujui (ACC) oleh Admin, *role* pengguna otomatis berubah menjadi `STORE_OWNER` dan terikat pada `associatedStoreId` gerainya. Owner dapat menambah produk baru (dengan foto kamera atau emoji), mengubah harga/stok, menghapus produk, serta memantau omset pendapatan gerai.

### 3. Logika Admin Aplikasi (`AdminDashboardScreen.kt`)
* **Verifikasi Calon Owner**: Admin meninjau permohonan toko berstatus *Pending* beserta foto KTP. Saat Admin menekan **Setuju (ACC)** (`approveStoreOwnerApplication`), sistem secara otomatis membuat cabang toko baru (`Store`) dengan koordinat GPS, menaikkan *role* pengguna menjadi `STORE_OWNER`, dan menautkannya ke gerai tersebut.
* **Pengaturan Tokopay & Tier Diskon**: Admin dapat mengubah kredensial API Tokopay (*Merchant ID*, *API Key*, *Secret Key*) serta mengatur persentase diskon untuk tiap tingkatan member (*Bronze, Silver, Gold, Diamond*).

### 4. Logika Penyelesaian Pembayaran, Checkout, & QR Code Pickup (`CartScreen.kt` & `VibrationHelper.kt`)
* **Kalkulasi Diskon & Poin**: Total harga belanjaan otomatis dipotong berdasarkan diskon kategori produk dan *tier* member saat ini (*Bronze 5%*, *Silver 8%*, *Gold 10%*, *Diamond 10%*). Setiap pembayaran sukses memberikan cashback **10% poin dari total bayar** (dibulatkan tanpa desimal).
* **Eksekusi Pembayaran & Sensor Getar**:
  * Pengguna memilih metode pembayaran (*Fake Money*, *QRIS*, atau *Skip Pembayaran*).
  * Saat pembayaran divalidasi dan berhasil diselesaikan di `AmbamartRepository.checkout`, sistem otomatis **memicu Sensor Getar (*Haptic Feedback*)** melalui `VibrationHelper.vibrateSuccess(context)`.
  * Stok produk gerai dikurangi, keranjang dikosongkan, dan pengguna diarahkan ke layar *OrderDetailScreen* (memunculkan *Pickup QR* untuk ambil di toko atau *Live Timer 3 menit* untuk kurir antar rumah).
* **Logika QR Code Pickup & Verifikasi Kasir (Ambil di Toko)**:
  * *Penerbitan QR (Sisi Pembeli)*: Saat memilih metode *Ambil di Toko*, sistem menyusun data pesanan (ID pesanan, nama toko, item, total harga) menjadi teks terstruktur dan merendernya menjadi gambar QR Code menggunakan pustaka ZXing (`QrCodeImage.kt`).
  * *Pemindaian & Deteksi (Sisi Owner/Kasir)*: Pemilik toko membuka Dashboard Owner (`OwnerDashboardScreen.kt`) yang menampilkan daftar pesanan masuk. Melalui tombol *Scan QR Pickup Pelanggan*, sistem memindai dan mencocokkan string payload QR dengan database pesanan di repositori (`AmbamartRepository.orders`), memverifikasi rincian belanja, lalu menyelesaikan status pesanan (`OrderStatus.SELESAI`).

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
        ├── OrderDetailScreen.kt         # Order QR ambil toko & timer 3 menit anter rumah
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
