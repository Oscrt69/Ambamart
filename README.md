# Ambamart - Aplikasi Mobile Belanja Online (Tugas Project Kuliah)

Aplikasi mobile Android berbasis **Android Studio**, **Kotlin**, dan **Jetpack Compose** dengan desain visual modern terinspirasi oleh **Alfamart / Alfagift** (Putih bersih dengan aksen Merah khas Alfamart, aksen Kuning & Biru).

---

## 📱 Fitur Utama & Kebutuhan Sistem

### 1. Sistem 4 Role Pengguna
1. **Guest (Default)**
   - Dapat melihat katalog produk, mencari produk, melihat promo, dan melihat gerai toko yang terdaftar.
   - **Tidak dapat melakukan pembelian/checkout**. Saat menekan tombol beli atau keranjang, sistem akan otomatis menampilkan modal **Masuk / Registrasi Member**.
2. **Member (Pelanggan)**
   - **2 Tipe Member:**
     - *Member Uji Coba Poin* (Default saat pertama mendaftar): dapat menggunakan **Fake Money** yang saldonya dapat diatur bebas, serta opsi **Skip Pembayaran** untuk kemudahan testing demo.
     - *Member Biasa*: akun reguler dengan pembayaran QRIS.
   - **Tingkatan (Tier) & Keuntungan Diskon:**
     - **Bronze (0 - 100 Poin)**: Diskon 5% untuk produk *Makanan & Minuman*.
     - **Silver (101 - 300 Poin)**: Diskon 8% untuk produk *Makanan & Minuman*.
     - **Gold (301 - 500 Poin)**: Diskon 10% untuk produk *Makanan & Minuman* + *Elektronik*.
     - **Diamond (> 500 Poin)**: Diskon 10% untuk *Semua Produk* tanpa pengecualian.
   - **Cashback Poin:**
     - Mendapatkan **10% poin dari total harga bayar**.
     - Poin dihitung bulat tanpa desimal (*poin tidak boleh koma*).
3. **Owner Toko (Pemilik Gerai)**
   - Mendaftar melalui formulir verifikasi KTP dan disetujui oleh Admin.
   - **Dashboard Khusus Pemilik Toko:**
     - **Data Penghasilan**: Total omset/pendapatan, jumlah pesanan masuk, dan riwayat penjualan gerai.
     - **Manajemen Produk (CRUD)**: Menambah produk baru (dengan foto kamera atau emoji), mengubah harga/stok, dan menghapus produk.
4. **Admin Aplikasi**
   - **Verifikasi Calon Owner**: Meninjau foto KTP, Nama, NIK, alamat gerai, dan menyetujui (ACC) atau menolak permohonan.
   - **Pengaturan QRIS Tokopay**: Menyediakan form untuk mengisi **Merchant ID**, **API Key**, dan **Secret Key** Tokopay.
   - **Monitoring Toko**: Melihat seluruh gerai Ambamart yang terdaftar di sistem.

---

## 🛒 Alur Pembelian (User Flow Member)
1. **Login / Registrasi**:
   - Registrasi dilengkapi pemilihan **Foto Profil via Kamera** atau pilihan avatar dummy.
   - Email & Nomor Telepon tanpa verifikasi rumit.
   - Akun baru otomatis menjadi **Member Uji Coba**.
2. **Pilih Gerai Toko**:
   - Memilih toko cabang Ambamart terdekat (misal: Ambamart Sudirman, Ambamart Diponegoro, dll).
3. **Pilih Barang & Keranjang Belanja**:
   - Diskon otomatis dihitung sesuai tingkatan (Tier) member saat ini.
4. **Metode Pengambilan & Pembayaran**:
   - **Ambil di Toko**:
     - Menghasilkan **QR Code Pengambilan** di kasir toko.
     - Tersedia tombol simulasi scanner kasir yang menampilkan teks: *Nama Toko*, *Daftar Barang Pesanan*, dan *Total Harga*.
   - **Anter ke Rumah**:
     - Simulasi pengantaran kurir dengan **Live Timer Countdown 3 Menit** (`03:00` hingga `00:00`) hingga pesanan tiba di rumah.
   - **Metode Pembayaran**:
     - **QRIS Tokopay**: Tampilan kode QRIS dinamis yang terhubung dengan kredensial API Tokopay.
     - **Fake Money (Uji Coba)**: Memotong saldo demo yang bisa diisi ulang kapan saja.
     - **Skip Pembayaran (Instan)**: Langsung lunas untuk keperluan demo cepat.

---

## 📂 Struktur Arsitektur Kode
```
app/src/main/java/com/example/ambamart/
├── MainActivity.kt                      # Entry point aktivitas
├── data/
│   ├── model/
│   │   ├── User.kt                      # Role, MemberTier, MemberType, StoreOwnerApplication
│   │   ├── Product.kt                   # ProductCategory, Product, Store, CartItem
│   │   └── Order.kt                     # Order, OrderItem, FulfillmentType, PaymentMethod, TokopayConfig
│   └── repository/
│       └── AmbamartRepository.kt        # StateFlow repository terpusat dengan data seed & countdown coroutine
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
    │   ├── QrCodeImage.kt               # Generator QR Code tajam berbasis ZXing
    │   └── StorePickerDialog.kt         # Dialog pemilihan gerai toko
    └── screens/
        ├── HomeScreen.kt                # Beranda, banner promo, filter kategori & grid produk
        ├── CartScreen.kt                # Keranjang belanja, kalkulasi diskon, fulfillment & QRIS modal
        ├── OrderDetailScreen.kt         # Tampilan QR ambil toko & timer 3 menit anter rumah
        ├── OrderHistoryScreen.kt        # Riwayat seluruh pesanan
        ├── PromoScreen.kt               # Rincian keuntungan tingkatan member & voucher
        ├── StoreOwnerRegisterScreen.kt  # Form pendaftaran owner toko dengan foto KTP kamera
        ├── OwnerDashboardScreen.kt      # Dashboard pendapatan & kelola produk (CRUD)
        ├── AdminDashboardScreen.kt      # Panel verifikasi (ACC) owner toko & setting API Tokopay
        ├── ProfileScreen.kt             # Profil akun, ganti foto kamera, simulator tier & fake money
        └── AuthDialog.kt                # Dialog login & registrasi member
```

---

## 🚀 Cara Menjalankan di Android Studio
1. Buka folder project `d:\Ambamart` di **Android Studio**.
2. Biarkan Gradle melakukan sync dependensi (Material Icons Extended & ZXing Core).
3. Jalankan aplikasi pada Emulator Android atau perangkat fisik Android (Run `app`).
4. **Tips Presentasi Demo Kuliah**:
   - Di bagian atas TopBar terdapat tombol **Mode: Guest / Member / Owner / Admin** untuk beralih role secara instan tanpa perlu repot logout saat demonstrasi di depan dosen/penguji!
   - Di halaman **Akun (Profil)** terdapat tombol simulasi **+50 Poin**, **Silver**, **Gold**, **Diamond** untuk memperlihatkan perubahan badge dan diskon harga secara langsung.
