package com.example.ambamart.data.repository

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.example.ambamart.data.model.*
import com.example.ambamart.data.remote.*
import com.example.ambamart.utils.LocationHelper
import io.github.jan.supabase.auth.exception.AuthErrorCode
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.exceptions.RestException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Single source of app data, backed by Supabase (see supabase/schema.sql).
 * StateFlows hold what the UI shows; writes update them immediately and are saved to Supabase
 * in the background, except login/register/checkout and the owner/admin actions which wait for the server.
 */
object AmbamartRepository {

    private const val TAG = "Ambamart"
    private val scope = CoroutineScope(Dispatchers.IO + Job())

    // ----------------------------------------------------
    // STORES (offline fallback until Supabase answers; keep in sync with the seed in supabase/schema.sql)
    // Placed ~60 m from real Indomaret stores around ITS Surabaya (OpenStreetMap)
    // ----------------------------------------------------
    private val defaultStores = listOf(
        Store(
            id = "store_sudirman",
            name = "Ambamart Rusdi",
            address = "Dekat Indomaret Jl. Raya Mulyosari, Kalisari, Mulyorejo, Surabaya",
            phone = "031-5990101",
            rating = 4.9,
            distanceKm = 1.6,
            openingHours = "24 Jam",
            latitude = -7.2675699,
            longitude = 112.7968152
        ),
        Store(
            id = "store_diponegoro",
            name = "Ambamart Nasir",
            address = "Dekat Indomaret Jl. Kaliwaron, Mojo, Gubeng, Surabaya",
            phone = "031-5990102",
            rating = 4.8,
            distanceKm = 3.2,
            openingHours = "07.00 - 22.00",
            latitude = -7.2635066,
            longitude = 112.7724564
        ),
        Store(
            id = "store_merdeka",
            name = "Ambamart Rizman",
            address = "Dekat Indomaret Jl. Karang Menjangan, Airlangga, Gubeng, Surabaya",
            phone = "031-5990103",
            rating = 4.7,
            distanceKm = 3.7,
            openingHours = "06.00 - 23.00",
            latitude = -7.2739317,
            longitude = 112.7625105
        )
    )

    private val _stores = MutableStateFlow<List<Store>>(defaultStores)
    val stores: StateFlow<List<Store>> = _stores.asStateFlow()

    private val _selectedStore = MutableStateFlow<Store?>(defaultStores.firstOrNull())
    val selectedStore: StateFlow<Store?> = _selectedStore.asStateFlow()

    private val _userLocation = MutableStateFlow<Pair<Double, Double>?>(null)
    val userLocation: StateFlow<Pair<Double, Double>?> = _userLocation.asStateFlow()

    fun selectStore(store: Store?) {
        _selectedStore.value = store
    }

    fun updateStoreDistances(userLat: Double, userLng: Double) {
        _userLocation.value = Pair(userLat, userLng)
        refreshStoreDistances(userLat, userLng)
    }

    private fun refreshStoreDistances(userLat: Double, userLng: Double) {
        _stores.update { currentStores ->
            currentStores.map { s ->
                s.copy(distanceKm = LocationHelper.calculateDistanceKm(userLat, userLng, s.latitude, s.longitude))
            }.sortedBy { it.distanceKm }
        }
        syncSelectedStore()
    }

    private fun syncSelectedStore() {
        val currentSelected = _selectedStore.value
        _selectedStore.value = _stores.value.find { it.id == currentSelected?.id } ?: _stores.value.firstOrNull()
    }

    private suspend fun loadStores() {
        val rows = SupabaseClient.db.from("stores").select().decodeList<StoreRow>()
        _stores.value = rows.map { it.toModel() }
        syncSelectedStore()
        // Distances depend on GPS, so recompute them for the freshly loaded stores
        _userLocation.value?.let { (lat, lng) -> refreshStoreDistances(lat, lng) }
    }

    // ----------------------------------------------------
    // USERS & CURRENT SESSION (Supabase Auth + "profiles" table)
    // Default: Guest (null) until signed in; Supabase keeps the session between app launches.
    // ----------------------------------------------------
    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    private fun usernameToEmail(username: String) =
        "${username.trim().lowercase()}@${SupabaseClient.USERNAME_EMAIL_DOMAIN}"

    private fun friendlyError(e: Throwable, fallback: String): Exception = Exception(
        when {
            e is AuthRestException && e.errorCode == AuthErrorCode.InvalidCredentials -> "Username atau password salah!"
            e is AuthRestException && e.errorCode == AuthErrorCode.UserAlreadyExists -> "Username sudah terdaftar! Gunakan username lain."
            e is AuthRestException && e.errorCode == AuthErrorCode.WeakPassword -> "Password terlalu lemah, minimal 6 karakter."
            e is AuthRestException && e.errorCode == AuthErrorCode.EmailNotConfirmed ->
                "Akun belum dikonfirmasi. Matikan 'Confirm email' di pengaturan Supabase Auth."
            e is java.io.IOException || e.cause is java.io.IOException -> "Tidak dapat terhubung ke server. Periksa koneksi internet."
            // Server functions raise readable Indonesian messages; e.message would add URL and headers
            e is RestException -> e.error
            else -> e.message ?: fallback
        }
    )

    suspend fun login(username: String, pass: String): Result<User> {
        val uName = username.trim()
        if (uName.isBlank()) return Result.failure(Exception("Username tidak boleh kosong!"))
        return try {
            SupabaseClient.auth.signInWith(Email) {
                email = usernameToEmail(uName)
                password = pass.trim()
            }
            onSignedIn()
            _currentUser.value?.let { Result.success(it) } ?: Result.failure(Exception("Profil akun tidak ditemukan."))
        } catch (e: Exception) {
            Log.w(TAG, "login failed", e)
            Result.failure(friendlyError(e, "Gagal login."))
        }
    }

    suspend fun register(
        username: String,
        pass: String,
        email: String,
        phone: String,
        profileBitmap: Bitmap?,
        dummyAvatarKey: String
    ): Result<User> {
        val uName = username.trim()
        if (uName.isBlank()) return Result.failure(Exception("Username tidak boleh kosong!"))
        if (pass.isBlank()) return Result.failure(Exception("Password tidak boleh kosong!"))
        // Username becomes part of the internal auth email, so keep it to safe characters
        if (!uName.matches(Regex("^[A-Za-z0-9_.]{3,30}$"))) {
            return Result.failure(Exception("Username 3-30 karakter, hanya huruf, angka, titik, dan garis bawah."))
        }
        if (pass.trim().length < 6) return Result.failure(Exception("Password minimal 6 karakter!"))

        return try {
            SupabaseClient.auth.signUpWith(Email) {
                this.email = usernameToEmail(uName)
                password = pass.trim()
                data = buildJsonObject {
                    put("username", uName)
                    put("contact_email", if (email.isBlank()) "$uName@ambamart.com" else email.trim())
                    put("phone", if (phone.isBlank()) "08123456789" else phone.trim())
                    put("avatar_key", dummyAvatarKey)
                }
            }
            val uid = SupabaseClient.auth.currentSessionOrNull()?.user?.id
                ?: return Result.failure(Exception("Akun dibuat tetapi belum aktif: matikan 'Confirm email' di pengaturan Supabase Auth."))
            if (profileBitmap != null) {
                val path = uploadImage(BUCKET_IMAGES, "$uid/avatar-${System.currentTimeMillis()}.jpg", profileBitmap)
                SupabaseClient.db.from("profiles").update({ set("photo_path", path) }) { filter { eq("id", uid) } }
            }
            onSignedIn()
            _currentUser.value?.let { Result.success(it) } ?: Result.failure(Exception("Profil akun tidak ditemukan."))
        } catch (e: Exception) {
            Log.w(TAG, "register failed", e)
            Result.failure(friendlyError(e, "Gagal registrasi."))
        }
    }

    fun logout() {
        _currentUser.value = null // Kembali ke mode GUEST
        clearUserData()
        scope.launch { runCatching { SupabaseClient.auth.signOut() }.onFailure { Log.w(TAG, "signOut failed", it) } }
    }

    private suspend fun loadCurrentUser(): User? {
        val uid = SupabaseClient.auth.currentSessionOrNull()?.user?.id ?: return null
        val row = SupabaseClient.db.from("profiles").select { filter { eq("id", uid) } }.decodeSingleOrNull<ProfileRow>()
            ?: return null
        return row.toModel().copy(profilePhotoBitmap = row.photoPath?.let { downloadImage(BUCKET_IMAGES, it) })
    }

    private suspend fun onSignedIn() {
        _currentUser.value = loadCurrentUser()
        refreshUserData()
    }

    private fun clearUserData() {
        _orders.value = emptyList()
        _ownerNames.value = emptyMap()
        _tokopayConfig.update { it.copy(apiKey = "", secretKey = "") }
    }

    /** Saves the user-editable profile columns of the current user in the background. */
    private fun saveProfile() {
        val user = _currentUser.value ?: return
        launchSync("save profile") {
            SupabaseClient.db.from("profiles").update(ProfileUpdate.from(user)) { filter { eq("id", user.id) } }
        }
    }

    fun setMemberType(type: MemberType) {
        _currentUser.update { it?.copy(memberType = type) }
        saveProfile()
    }

    fun updateFakeMoneyBalance(newBalance: Long) {
        _currentUser.update { it?.copy(fakeMoneyBalance = newBalance) }
        saveProfile()
    }

    fun updateProfilePhoto(bitmap: Bitmap) {
        _currentUser.update { it?.copy(profilePhotoBitmap = bitmap) }
        val uid = _currentUser.value?.id ?: return
        launchSync("upload profile photo") {
            val path = uploadImage(BUCKET_IMAGES, "$uid/avatar-${System.currentTimeMillis()}.jpg", bitmap)
            SupabaseClient.db.from("profiles").update({ set("photo_path", path) }) { filter { eq("id", uid) } }
        }
    }

    fun updateProfileAvatar(avatarKey: String) {
        _currentUser.update { it?.copy(dummyAvatarKey = avatarKey, profilePhotoBitmap = null) }
        val uid = _currentUser.value?.id ?: return
        launchSync("update avatar") {
            SupabaseClient.db.from("profiles").update({
                set("avatar_key", avatarKey)
                setToNull("photo_path")
            }) { filter { eq("id", uid) } }
        }
    }

    fun setPoints(newPoints: Int) {
        _currentUser.update { it?.copy(points = newPoints) }
        saveProfile()
    }

    fun addPoints(amount: Int) {
        _currentUser.update { it?.copy(points = (it.points + amount).coerceAtLeast(0)) }
        saveProfile()
    }

    // ----------------------------------------------------
    // PRODUCTS (offline fallback until Supabase answers)
    // ----------------------------------------------------
    // Keep in sync with the product seed in supabase/schema.sql
    // Product(id, storeId, name, category, price, originalPrice, stock, description, isPromo, dummyEmoji)
    private val defaultProducts = listOf(
        Product("prod_01", "store_sudirman", "Air Mineral Kemasan 600ml", ProductCategory.MAKANAN_MINUMAN, 4500, 5000, 120, "Air mineral pegunungan segar berkualitas tinggi.", true, "💧"),
        Product("prod_02", "store_sudirman", "Frozen Nugget Ayam 500g", ProductCategory.MAKANAN_MINUMAN, 35000, 42000, 45, "Nugget ayam renyah dan gurih, praktis untuk digoreng.", false, "🍗"),
        Product("prod_03", "store_diponegoro", "Susu Kental Manis Putih 370g", ProductCategory.MAKANAN_MINUMAN, 15500, 17000, 80, "Susu kental manis lezat untuk campuran minuman dan kue.", true, "🥛"),
        Product("prod_04", "store_merdeka", "Smartphone Kentang RAM 4GB", ProductCategory.ELEKTRONIK, 1250000, 1499000, 15, "Smartphone ekonomis untuk kebutuhan harian dan sosmed.", false, "📱"),
        Product("prod_05", "store_sudirman", "Laptop Basing Core i3 Gen 11", ProductCategory.ELEKTRONIK, 4899000, 5500000, 8, "Laptop andal untuk kuliah, kerja kantoran, dan multimedia ringan.", true, "💻"),
        Product("prod_06", "store_sudirman", "Roti Tawar Gandum 400g", ProductCategory.MAKANAN_MINUMAN, 16500, null, 30, "Roti tawar gandum lembut untuk sarapan sehat.", false, "🍞"),
        Product("prod_07", "store_sudirman", "Kopi Susu Gula Aren 250ml", ProductCategory.MAKANAN_MINUMAN, 9900, 12000, 60, "Kopi susu siap minum dengan manis gula aren.", true, "☕"),
        Product("prod_08", "store_sudirman", "Kabel Data USB Type-C 1m", ProductCategory.ELEKTRONIK, 29000, null, 40, "Kabel data dan pengisian cepat untuk perangkat USB Type-C.", false, "🔌"),
        Product("prod_09", "store_sudirman", "Sabun Cuci Piring Jeruk 780ml", ProductCategory.KEBUTUHAN_RUMAH, 14500, 16000, 50, "Ampuh mengangkat lemak dengan wangi jeruk segar.", true, "🧽"),
        Product("prod_10", "store_sudirman", "Shampo Anti Ketombe 170ml", ProductCategory.PERAWATAN_DIRI, 23500, null, 35, "Membersihkan ketombe dan menyegarkan kulit kepala.", false, "🧴"),
        Product("prod_11", "store_sudirman", "Pulpen Gel Hitam (Isi 3)", ProductCategory.LAINNYA, 12000, null, 80, "Pulpen gel tinta hitam yang lancar untuk menulis.", false, "🖊️"),
        Product("prod_12", "store_diponegoro", "Mi Instan Goreng (Isi 5)", ProductCategory.MAKANAN_MINUMAN, 15000, 16500, 100, "Mi goreng instan favorit, praktis untuk stok di rumah.", true, "🍜"),
        Product("prod_13", "store_diponegoro", "Teh Melati Kotak 200ml", ProductCategory.MAKANAN_MINUMAN, 4000, null, 90, "Teh melati manis dalam kemasan kotak.", false, "🧃"),
        Product("prod_14", "store_diponegoro", "Power Bank 10.000 mAh", ProductCategory.ELEKTRONIK, 149000, 179000, 20, "Power bank ringkas dengan dua port USB.", true, "🔋"),
        Product("prod_15", "store_diponegoro", "Deterjen Bubuk 800g", ProductCategory.KEBUTUHAN_RUMAH, 21000, null, 40, "Deterjen bubuk untuk pakaian bersih dan wangi.", false, "🧺"),
        Product("prod_16", "store_diponegoro", "Tisu Wajah 250 Lembar", ProductCategory.KEBUTUHAN_RUMAH, 12500, 14000, 70, "Tisu wajah lembut dua lapis.", true, "🧻"),
        Product("prod_17", "store_diponegoro", "Pasta Gigi Herbal 190g", ProductCategory.PERAWATAN_DIRI, 13000, null, 55, "Pasta gigi herbal untuk napas segar.", false, "🦷"),
        Product("prod_18", "store_diponegoro", "Buku Tulis 38 Lembar (Isi 10)", ProductCategory.LAINNYA, 32000, null, 25, "Buku tulis bergaris untuk sekolah dan kuliah.", false, "📒"),
        Product("prod_19", "store_merdeka", "Beras Premium 5kg", ProductCategory.MAKANAN_MINUMAN, 74000, 79000, 30, "Beras putih pulen kualitas premium.", true, "🍚"),
        Product("prod_20", "store_merdeka", "Minyak Goreng 2L", ProductCategory.MAKANAN_MINUMAN, 36500, null, 40, "Minyak goreng sawit jernih kemasan pouch.", false, "🍳"),
        Product("prod_21", "store_merdeka", "Earphone Bluetooth TWS", ProductCategory.ELEKTRONIK, 99000, 129000, 25, "Earphone nirkabel dengan casing pengisi daya.", true, "🎧"),
        Product("prod_22", "store_merdeka", "Pembersih Lantai Lavender 800ml", ProductCategory.KEBUTUHAN_RUMAH, 17500, null, 35, "Membersihkan lantai dan meninggalkan wangi lavender.", false, "🧹"),
        Product("prod_23", "store_merdeka", "Sabun Mandi Cair 450ml", ProductCategory.PERAWATAN_DIRI, 24900, 27500, 45, "Sabun mandi cair dengan pelembap.", true, "🛁"),
        Product("prod_24", "store_merdeka", "Hand Sanitizer 100ml", ProductCategory.PERAWATAN_DIRI, 11000, null, 60, "Pembersih tangan tanpa bilas, membunuh kuman.", false, "🧼"),
        Product("prod_25", "store_merdeka", "Payung Lipat Polos", ProductCategory.LAINNYA, 45000, null, 15, "Payung lipat ringkas untuk musim hujan.", false, "☂️")
    )

    private val _products = MutableStateFlow<List<Product>>(defaultProducts)
    val products: StateFlow<List<Product>> = _products.asStateFlow()

    // Storage path of each product's image, so an unchanged image is not uploaded again
    private val productImagePaths = mutableMapOf<String, String?>()

    private suspend fun loadProducts() {
        val rows = SupabaseClient.db.from("products").select().decodeList<ProductRow>()
        rows.forEach { productImagePaths[it.id] = it.imagePath }
        _products.value = rows.map { it.toModel() }
        // Images arrive after the list so the catalog shows immediately
        rows.filter { it.imagePath != null }.forEach { row ->
            val bmp = downloadImage(BUCKET_IMAGES, row.imagePath!!) ?: return@forEach
            _products.update { list -> list.map { if (it.id == row.id) it.copy(customBitmap = bmp) else it } }
        }
    }

    fun addProduct(
        name: String,
        category: ProductCategory,
        price: Long,
        stock: Int,
        isPromo: Boolean,
        description: String,
        bitmap: Bitmap?,
        targetStoreId: String? = null
    ) {
        val storeId = targetStoreId
            ?: _currentUser.value?.associatedStoreId
            ?: _stores.value.find { it.ownerUserId == _currentUser.value?.id }?.id
            ?: _selectedStore.value?.id
            ?: ""
        if (storeId.isBlank()) return
        val newProd = Product(
            id = "prod_" + UUID.randomUUID().toString().take(6),
            storeId = storeId,
            name = name.trim(),
            category = category,
            price = price,
            originalPrice = if (isPromo) price + (price * 0.15).toLong() else null,
            stock = stock,
            description = description.trim(),
            isPromo = isPromo,
            dummyEmoji = when (category) {
                ProductCategory.MAKANAN_MINUMAN -> "🥪"
                ProductCategory.ELEKTRONIK -> "💡"
                ProductCategory.KEBUTUHAN_RUMAH -> "🧹"
                ProductCategory.PERAWATAN_DIRI -> "🧴"
                ProductCategory.LAINNYA -> "📦"
            },
            customBitmap = bitmap
        )
        _products.update { it + newProd }
        launchSync("add product", onFailure = { loadProducts() }) {
            val path = bitmap?.let { uploadProductImage(newProd.id, it) }
            productImagePaths[newProd.id] = path
            SupabaseClient.db.from("products").insert(ProductRow.from(newProd, path))
        }
    }

    fun updateProduct(product: Product) {
        val previous = _products.value.find { it.id == product.id }
        _products.update { list ->
            list.map { if (it.id == product.id) product else it }
        }
        launchSync("update product", onFailure = { loadProducts() }) {
            val imageChanged = product.customBitmap != null && product.customBitmap !== previous?.customBitmap
            val path = if (imageChanged) uploadProductImage(product.id, product.customBitmap!!) else productImagePaths[product.id]
            productImagePaths[product.id] = path
            SupabaseClient.db.from("products").update(ProductRow.from(product, path)) { filter { eq("id", product.id) } }
        }
    }

    fun deleteProduct(productId: String) {
        _products.update { list -> list.filterNot { it.id == productId } }
        launchSync("delete product", onFailure = { loadProducts() }) {
            SupabaseClient.db.from("products").delete { filter { eq("id", productId) } }
        }
    }

    private suspend fun uploadProductImage(productId: String, bitmap: Bitmap): String {
        val uid = _currentUser.value?.id ?: error("Harus login untuk mengunggah gambar.")
        return uploadImage(BUCKET_IMAGES, "$uid/products/$productId-${System.currentTimeMillis()}.jpg", bitmap)
    }

    // ----------------------------------------------------
    // CART (per device, not stored in Supabase)
    // ----------------------------------------------------
    private val _cartItems = MutableStateFlow<List<CartItem>>(emptyList())
    val cartItems: StateFlow<List<CartItem>> = _cartItems.asStateFlow()

    fun addToCart(product: Product) {
        _cartItems.update { items ->
            val existing = items.find { it.product.id == product.id }
            if (existing != null) {
                items.map {
                    if (it.product.id == product.id) it.copy(quantity = it.quantity + 1) else it
                }
            } else {
                items + CartItem(product = product, quantity = 1)
            }
        }
    }

    fun updateQuantity(productId: String, qty: Int) {
        _cartItems.update { items ->
            if (qty <= 0) {
                items.filterNot { it.product.id == productId }
            } else {
                items.map {
                    if (it.product.id == productId) it.copy(quantity = qty) else it
                }
            }
        }
    }

    fun removeFromCart(productId: String) {
        _cartItems.update { items -> items.filterNot { it.product.id == productId } }
    }

    fun clearCart() {
        _cartItems.value = emptyList()
    }

    // ----------------------------------------------------
    // TOKOPAY QRIS CONFIG (api/secret key readable by admin only)
    // ----------------------------------------------------
    private val _tokopayConfig = MutableStateFlow(TokopayConfig(apiKey = "", secretKey = ""))
    val tokopayConfig: StateFlow<TokopayConfig> = _tokopayConfig.asStateFlow()

    fun updateTokopayConfig(merchantId: String, apiKey: String, secretKey: String, isSandbox: Boolean) {
        val config = _tokopayConfig.value.copy(
            merchantId = merchantId.trim(),
            apiKey = apiKey.trim(),
            secretKey = secretKey.trim(),
            isSandbox = isSandbox
        )
        _tokopayConfig.value = config
        launchSync("save tokopay config") {
            SupabaseClient.db.from("tokopay_config")
                .upsert(TokopayConfigRow(merchantId = config.merchantId, isSandbox = config.isSandbox, qrCodePayloadPrefix = config.qrCodePayloadPrefix))
            SupabaseClient.db.from("tokopay_secrets").upsert(TokopaySecretsRow(apiKey = config.apiKey, secretKey = config.secretKey))
        }
    }

    private suspend fun loadTokopayConfig() {
        val row = SupabaseClient.db.from("tokopay_config").select().decodeSingleOrNull<TokopayConfigRow>() ?: return
        _tokopayConfig.update { it.copy(merchantId = row.merchantId, isSandbox = row.isSandbox, qrCodePayloadPrefix = row.qrCodePayloadPrefix) }
    }

    private suspend fun loadTokopaySecrets() {
        // RLS returns no row for non-admins
        val row = SupabaseClient.db.from("tokopay_secrets").select().decodeSingleOrNull<TokopaySecretsRow>() ?: return
        _tokopayConfig.update { it.copy(apiKey = row.apiKey, secretKey = row.secretKey) }
    }

    // ----------------------------------------------------
    // TIER CONFIGS & DISCOUNTS
    // ----------------------------------------------------
    private val _tierConfigs = MutableStateFlow<Map<MemberTier, TierConfig>>(getDefaultTierConfigs())
    val tierConfigs: StateFlow<Map<MemberTier, TierConfig>> = _tierConfigs.asStateFlow()

    fun updateTierConfigs(configs: Map<MemberTier, TierConfig>) {
        _tierConfigs.value = configs
        launchSync("save tier configs") {
            SupabaseClient.db.from("tier_configs").upsert(configs.values.map { TierConfigRow.from(it) })
        }
    }

    private suspend fun loadTierConfigs() {
        val rows = SupabaseClient.db.from("tier_configs").select().decodeList<TierConfigRow>()
        if (rows.isNotEmpty()) _tierConfigs.value = getDefaultTierConfigs() + rows.associate { MemberTier.valueOf(it.tier) to it.toModel() }
    }

    // ----------------------------------------------------
    // ORDERS & CHECKOUT
    // RLS returns the buyer's own orders, the orders of an owner's store, or everything for admin.
    // ----------------------------------------------------
    private val _orders = MutableStateFlow<List<Order>>(emptyList())
    val orders: StateFlow<List<Order>> = _orders.asStateFlow()

    private suspend fun loadOrders() {
        val rows = SupabaseClient.db.from("orders").select {
            order("created_at", io.github.jan.supabase.postgrest.query.Order.DESCENDING)
        }.decodeList<OrderRow>()
        _orders.value = rows.map { it.toModel() }
    }

    suspend fun checkout(
        fulfillmentType: FulfillmentType,
        deliveryAddress: String?,
        paymentMethod: PaymentMethod
    ): Result<Order> {
        val user = _currentUser.value ?: return Result.failure(Exception("Harus login sebagai Member untuk memesan."))
        if (user.role != UserRole.MEMBER) return Result.failure(Exception("Hanya akun pembeli yang dapat berbelanja."))
        val itemsInCart = _cartItems.value
        if (itemsInCart.isEmpty()) return Result.failure(Exception("Keranjang belanja kosong."))

        val store = _selectedStore.value ?: return Result.failure(Exception("Silakan pilih cabang toko terlebih dahulu sebelum checkout!"))
        val tier = getMemberTier(user.points)

        // Calculate item pricing with tier discounts
        val orderItems = itemsInCart.map { cartItem ->
            val p = cartItem.product
            val discountRate = calculateTierDiscountRate(tier, p.category, _tierConfigs.value)
            val discountPerItem = (p.price * discountRate).toLong()
            val finalPerItem = p.price - discountPerItem
            OrderItem(
                productId = p.id,
                productName = p.name,
                category = p.category,
                basePrice = p.price,
                discountAmount = discountPerItem,
                finalPrice = finalPerItem,
                quantity = cartItem.quantity
            )
        }

        val subtotal = orderItems.sumOf { it.basePrice * it.quantity }
        val discountTotal = orderItems.sumOf { it.discountAmount * it.quantity }
        val deliveryFee = if (fulfillmentType == FulfillmentType.ANTER_KE_RUMAH) 10_000L else 0L
        val totalAmount = subtotal - discountTotal + deliveryFee

        // Check Fake Money Balance if chosen
        if (paymentMethod == PaymentMethod.FAKE_MONEY && user.fakeMoneyBalance < totalAmount) {
            return Result.failure(Exception("Saldo Fake Money tidak mencukupi (Rp ${user.fakeMoneyBalance}). Silakan tambah saldo di Pengaturan."))
        }

        // Poin: 10% dari harga bayar (tanpa koma)
        val pointsEarned = calculatePointsEarned(totalAmount)

        // Generate Pickup QR plain-text content. Random suffix: orders from many users share one table.
        val orderId = "AMBA-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.getDefault()).format(Date()) +
                "-" + UUID.randomUUID().toString().take(4).uppercase()
        val pickupQrContent = if (fulfillmentType == FulfillmentType.AMBIL_DI_TOKO) {
            buildString {
                append("=== BUKTI PENGAMBILAN AMBAMART ===\n")
                append("Nama Toko: ${store.name}\n")
                append("No. Pesanan: $orderId\n")
                append("Pemesan: ${user.username}\n")
                append("---------------------------------\n")
                append("Daftar Barang:\n")
                orderItems.forEachIndexed { idx, itm ->
                    append("${idx + 1}. ${itm.productName} (x${itm.quantity}) - Rp ${itm.finalPrice * itm.quantity}\n")
                }
                append("---------------------------------\n")
                append("Diskon Member (${tier.title}): Rp $discountTotal\n")
                append("Total Bayar: Rp $totalAmount\n")
                append("Poin Didapat: +$pointsEarned Poin\n")
                append("Status: Siap Diambil di Kasir Toko\n")
                append("=================================")
            }
        } else null

        val newOrder = Order(
            id = orderId,
            userId = user.id,
            username = user.username,
            storeId = store.id,
            storeName = store.name,
            items = orderItems,
            subtotal = subtotal,
            discountTotal = discountTotal,
            deliveryFee = deliveryFee,
            totalAmount = totalAmount,
            pointsEarned = pointsEarned,
            fulfillmentType = fulfillmentType,
            deliveryAddress = deliveryAddress,
            pickupQrContent = pickupQrContent,
            paymentMethod = paymentMethod,
            status = if (fulfillmentType == FulfillmentType.AMBIL_DI_TOKO) OrderStatus.SIAP_DIAMBIL else OrderStatus.DALAM_PENGANTARAN
        )

        // Save the order first: nothing is charged locally if the server rejects it
        try {
            SupabaseClient.db.from("orders").insert(OrderRow.from(newOrder))
        } catch (e: Exception) {
            Log.w(TAG, "checkout failed", e)
            return Result.failure(friendlyError(e, "Gagal menyimpan pesanan."))
        }

        // Deduct fake money & award points to user
        _currentUser.update {
            it?.copy(
                fakeMoneyBalance = if (paymentMethod == PaymentMethod.FAKE_MONEY) it.fakeMoneyBalance - totalAmount else it.fakeMoneyBalance,
                points = it.points + pointsEarned
            )
        }
        saveProfile()

        // Save order & clear cart (the store owner later marks it finished or failed)
        _orders.update { listOf(newOrder) + it }
        clearCart()

        return Result.success(newOrder)
    }

    /**
     * Store owner finishes an order (SELESAI: picked up / delivered) or marks it failed (DIBATALKAN).
     * The server checks the store, and a failed order refunds the buyer's Fake Money and points.
     */
    suspend fun closeOrder(orderId: String, status: OrderStatus): Result<Unit> = try {
        SupabaseClient.db.rpc("set_order_status", buildJsonObject {
            put("order_id", orderId)
            put("new_status", status.name)
        })
        _orders.update { list -> list.map { if (it.id == orderId) it.copy(status = status) else it } }
        Result.success(Unit)
    } catch (e: Exception) {
        Log.w(TAG, "close order failed", e)
        Result.failure(friendlyError(e, "Gagal memperbarui status pesanan."))
    }

    // ----------------------------------------------------
    // STORE OWNERS (ADMIN): an owner account and its store are created together on the server
    // ----------------------------------------------------
    // Owner username by user id, for the admin's store list (RLS shows other profiles to admin only)
    private val _ownerNames = MutableStateFlow<Map<String, String>>(emptyMap())
    val ownerNames: StateFlow<Map<String, String>> = _ownerNames.asStateFlow()

    private suspend fun loadOwnerNames() {
        val rows = SupabaseClient.db.from("profiles").select {
            filter { eq("role", UserRole.STORE_OWNER.name) }
        }.decodeList<ProfileRow>()
        _ownerNames.value = rows.associate { it.id to it.username }
    }

    suspend fun createStoreOwner(
        username: String,
        password: String,
        phone: String,
        email: String,
        storeName: String,
        storeAddress: String,
        storePhone: String,
        openingHours: String,
        latitude: Double,
        longitude: Double
    ): Result<Unit> = try {
        // The server validates everything (admin only, unique username, password length, coordinates)
        SupabaseClient.db.rpc("admin_create_store_owner", buildJsonObject {
            put("owner_username", username.trim())
            put("owner_password", password.trim())
            put("owner_phone", phone)
            put("owner_email", email)
            put("store_name", storeName)
            put("store_address", storeAddress)
            put("store_phone", storePhone)
            put("store_hours", openingHours)
            put("store_lat", latitude)
            put("store_lng", longitude)
        })
        loadStores()
        loadOwnerNames()
        Result.success(Unit)
    } catch (e: Exception) {
        Log.w(TAG, "create store owner failed", e)
        Result.failure(friendlyError(e, "Gagal membuat akun owner."))
    }

    // ----------------------------------------------------
    // SYNC HELPERS
    // ----------------------------------------------------
    private const val BUCKET_IMAGES = "images"

    // Downloaded images by storage path; paths are unique per upload, so entries never go stale
    private val imageCache = java.util.concurrent.ConcurrentHashMap<String, Bitmap>()

    private suspend fun uploadImage(bucket: String, path: String, bitmap: Bitmap): String {
        val bytes = ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
            out.toByteArray()
        }
        // shortcut: replaced images stay in storage as orphans; add a cleanup if storage space matters
        SupabaseClient.storage.from(bucket).upload(path, bytes) { upsert = true }
        imageCache[path] = bitmap
        return path
    }

    private suspend fun downloadImage(bucket: String, path: String): Bitmap? {
        imageCache[path]?.let { return it }
        return try {
            val bytes = SupabaseClient.storage.from(bucket).downloadPublic(path)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.also { imageCache[path] = it }
        } catch (e: Exception) {
            Log.w(TAG, "image download failed: $bucket/$path", e)
            null
        }
    }

    /** Runs a background write; on failure logs it and lets the caller reload the server truth. */
    private fun launchSync(what: String, onFailure: suspend () -> Unit = {}, block: suspend () -> Unit) {
        scope.launch {
            try {
                block()
            } catch (e: Exception) {
                Log.w(TAG, "sync failed: $what", e)
                runCatching { onFailure() }
            }
        }
    }

    private suspend fun refreshPublicData() {
        runCatching { loadStores() }.onFailure { Log.w(TAG, "load stores failed", it) }
        runCatching { loadTierConfigs() }.onFailure { Log.w(TAG, "load tiers failed", it) }
        runCatching { loadTokopayConfig() }.onFailure { Log.w(TAG, "load tokopay failed", it) }
        runCatching { loadProducts() }.onFailure { Log.w(TAG, "load products failed", it) }
    }

    private suspend fun refreshUserData() {
        if (SupabaseClient.auth.currentSessionOrNull() == null) return
        runCatching { loadOrders() }.onFailure { Log.w(TAG, "load orders failed", it) }
        if (_currentUser.value?.role == UserRole.ADMIN) {
            runCatching { loadOwnerNames() }.onFailure { Log.w(TAG, "load owner names failed", it) }
        }
        runCatching { loadTokopaySecrets() }.onFailure { Log.w(TAG, "load tokopay secrets failed", it) }
    }

    init {
        scope.launch { refreshPublicData() }

        // Restored or new session -> load that user's data; signed out elsewhere -> back to guest
        scope.launch {
            SupabaseClient.auth.sessionStatus
                .filter { it !is SessionStatus.Initializing }
                .map { (it as? SessionStatus.Authenticated)?.session?.user?.id }
                .distinctUntilChanged()
                .collect { uid ->
                    if (uid == null) {
                        _currentUser.value = null
                        clearUserData()
                    } else if (_currentUser.value?.id != uid) {
                        runCatching { onSignedIn() }.onFailure { Log.w(TAG, "load session user failed", it) }
                    }
                }
        }

        // shortcut: polling instead of Supabase Realtime; switch to realtime-kt if a 15s delay is too slow
        scope.launch {
            while (true) {
                delay(15_000)
                if (_currentUser.value == null) continue
                runCatching { loadCurrentUser() }.getOrNull()?.let { fresh ->
                    // Keep the photo already shown; fresh data covers points/balance changed by others (e.g. failed-order refund)
                    _currentUser.value = fresh.copy(profilePhotoBitmap = fresh.profilePhotoBitmap ?: _currentUser.value?.profilePhotoBitmap)
                }
                refreshUserData()
            }
        }
    }
}
