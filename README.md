# Ambamart - Aplikasi Mobile Belanja Online & Integrasi Sensor Android (Tugas Project Kuliah)

Aplikasi mobile Android berbasis **Android Studio**, **Kotlin**, dan **Jetpack Compose** dengan desain visual modern terinspirasi oleh **Alfamart / Alfagift** (Putih bersih dengan aksen Merah khas Alfamart, aksen Kuning & Biru), serta lengkap dengan integrasi **4 Sensor Perangkat Keras Android**.

---

## 📱 Fitur Utama & Integrasi Sensor Android

### 1. Integrasi Perangkat Keras & Sensor (Hardware Sensors)
1. **Sensor Kamera (Image Capture / Media Store)**:
   - Digunakan untuk mengambil **Foto Profil** saat registrasi/profil member.
   - Digunakan untuk mengambil **Foto KTP** saat pendaftaran calon Owner Toko.
   - Digunakan untuk mengunggah **Foto Produk** pada manajemen CRUD Produk oleh Owner.
2. **Sensor GPS / Lokasi (`FusedLocationProviderClient`)**:
   - Membaca koordinat GPS riil pengguna untuk mendeteksi dan menghitung jarak cabang toko terdekat menggunakan rumus *Haversine*.
   - **Peta Interaktif In-App (`InAppStoreMapView`)**: Peta vektor interaktif di dalam aplikasi untuk memilih cabang gerai toko Ambamart secara visual.
3. **Sensor Biometrik (`BiometricPrompt`)**:
   - **Login Cepat**: Masuk ke aplikasi dengan verifikasi sidik jari (*Fingerprint*) atau pengenalan wajah (*Face ID*).
   - **Checkout Aman**: Konfirmasi biometrik sebelum pembayaran pesanan diproses.
4. **Sensor NFC (Near Field Communication)**:
   - **Cek Saldo & Top-Up E-Money**: Menempelkan kartu NFC fisik (BCA Flazz, Mandiri e-Money, BRI Brizzi, BNI TapCash) di belakang HP untuk membaca nomor kartu dan melakukan top-up instan bersumber dari *Fake Money*.
   - **NFC Tap Payment (Kasir Toko Fisik)**: Melakukan pembayaran pesanan di kasir toko fisik dengan menempelkan kartu e-money via NFC.

---

### 2. Katalog Produk Dummy Bawaan
Aplikasi dilengkapi dengan 5 produk dummy siap beli untuk keperluan demo:
1. **Air mineral kemasan 600ml** (Makanan & Minuman - Rp 4.500) 💧
2. **Frozen nugget ayam 500g** (Makanan & Minuman - Rp 35.000) 🍗
3. **Susu kental manis putih 370g** (Makanan & Minuman - Rp 15.500) 🥛
4. **Smartphone kentang RAM 4GB** (Elektronik - Rp 1.250.000) 📱
5. **Laptop Basing Core i3 Gen 11** (Elektronik - Rp 4.899.000) 💻

---

### 3. Sistem 4 Role Pengguna
1. **Guest (Default)**
   - Dapat melihat katalog produk, mencari produk, melihat promo, dan melihat gerai toko.
   - **Tidak dapat checkout**. Saat menekan tombol beli, sistem otomatis menampilkan modal **Masuk / Registrasi**.
2. **Member (Pelanggan)**
   - **2 Tipe Member**: *Member Uji Coba Poin* (Fake Money & Skip Pembayaran) dan *Member Biasa* (QRIS Tokopay / NFC E-Money).
   - **Tier & Diskon**: Bronze (5%), Silver (8%), Gold (10%), Diamond (10% semua produk).
   - **Cashback Poin**: Mendapatkan 10% poin dari total harga bayar.
3. **Owner Toko (Pemilik Gerai)**
   - Mendaftar via formulir KTP kamera & disetujui Admin.
   - Dashboard omset, riwayat penjualan, dan CRUD produk.
4. **Admin Aplikasi**
   - Verifikasi (ACC/Tolak) owner toko, pengaturan kredensial API Tokopay, dan monitoring gerai.

---

## 🛒 Alur Pembelian & Sensor (User Flow)
1. **Login / Registrasi & Biometrik**:
   - Pendaftaran foto profil via kamera atau opsi login instan via **Sensor Biometrik**.
2. **Pilih Gerai Toko & Peta In-App**:
   - Memilih gerai via daftar berjarak GPS atau **Peta Interaktif In-App**.
3. **Pilih Barang & Keranjang Belanja**:
   - Diskon otomatis dihitung sesuai tier member.
4. **Metode Pembayaran (QRIS, Fake Money, & NFC Tap)**:
   - **NFC Tap E-Money**: Tempelkan kartu e-money/Flazz di belakang HP untuk membayar di kasir fisik.
   - **QRIS Tokopay** & **Fake Money**.

---

## 📂 Struktur Arsitektur Kode
```
app/src/main/java/com/example/ambamart/
├── MainActivity.kt                      # Entry point (NFC Foreground Dispatch & AppCompatActivity)
├── data/
│   ├── model/
│   │   ├── User.kt                      # Role, MemberTier, MemberType, StoreOwnerApplication
│   │   ├── Product.kt                   # ProductCategory, Product, Store, CartItem, EMoneyCard
│   │   └── Order.kt                     # Order, OrderItem, FulfillmentType, PaymentMethod, TokopayConfig
│   └── repository/
│       └── AmbamartRepository.kt        # StateFlow repository terpusat dengan data seed & E-Money
└── ui/
    ├── AmbamartApp.kt                   # Root navigation & state manager
    ├── theme/
    │   ├── Color.kt                     # Alfamart Red (#ED1C24), Yellow, Blue & Neutral palette
    │   └── Theme.kt                     # Ambamart Material3 Theme
    ├── components/
    │   ├── AmbamartTopBar.kt            # Header merah, logo, pencarian, pemilih toko & role switcher
    │   ├── AmbamartBottomBar.kt         # Navigasi tab responsif role
    │   ├── MemberCardView.kt            # Kartu digital member Alfagift dengan barcode & poin
    │   ├── ProductCard.kt               # Kartu produk dengan badge diskon tier
    │   ├── QrCodeImage.kt               # Generator QR Code berbasis ZXing
    │   ├── StorePickerDialog.kt         # Dialog gerai dengan toggle List vs Peta In-App
    │   ├── InAppStoreMapView.kt         # Peta interaktif vektor in-app gerai toko & GPS user
    │   ├── EMoneyTopUpDialog.kt         # Dialog top-up e-money via sensor NFC & Fake Money
    │   └── NfcTapPaymentDialog.kt       # Dialog pembayaran tap NFC kasir fisik
    └── screens/
        ├── HomeScreen.kt                # Beranda, banner promo, filter kategori & grid produk
        ├── CartScreen.kt                # Keranjang belanja, kalkulasi diskon, fulfillment & pembayaran NFC
        ├── OrderDetailScreen.kt         # Tampilan QR ambil toko & timer 3 menit anter rumah
        ├── OrderHistoryScreen.kt        # Riwayat seluruh pesanan
        ├── PromoScreen.kt               # Rincian keuntungan tingkatan member & voucher
        ├── StoreOwnerRegisterScreen.kt  # Form pendaftaran owner toko dengan foto KTP kamera
        ├── OwnerDashboardScreen.kt      # Dashboard pendapatan & kelola produk (CRUD)
        ├── AdminDashboardScreen.kt      # Panel verifikasi (ACC) owner toko & setting API Tokopay
        ├── ProfileScreen.kt             # Profil akun, ganti foto kamera, widget e-money & fake money
        └── AuthDialog.kt                # Dialog login (password & biometrik) & registrasi member
```

---

## 🚀 Cara Menjalankan di Android Studio
1. Buka folder project di **Android Studio**.
2. Biarkan Gradle melakukan sync dependensi (Material Icons Extended, ZXing Core, Play Services Location, & AndroidX Biometric).
3. Jalankan aplikasi pada Emulator Android atau perangkat fisik Android (Run `app`).
