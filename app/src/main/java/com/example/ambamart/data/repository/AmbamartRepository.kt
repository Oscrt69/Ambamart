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
import io.github.jan.supabase.postgrest.query.Columns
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
 * in the background, except login/register/checkout/application which wait for the server.
 */
object AmbamartRepository {

    private const val TAG = "Ambamart"
    private const val DELIVERY_SECONDS = 180 // 3 menit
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
        _ownerApplications.value = emptyList()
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
    private val defaultProducts = listOf(
        Product(
            id = "prod_01",
            storeId = "store_sudirman",
            name = "Air Mineral Kemasan 600ml",
            category = ProductCategory.MAKANAN_MINUMAN,
            price = 4500L,
            originalPrice = 5000L,
            stock = 120,
            description = "Air mineral pegunungan segar berkualitas tinggi.",
            isPromo = true,
            dummyEmoji = "💧"
        ),
        Product(
            id = "prod_02",
            storeId = "store_sudirman",
            name = "Frozen Nugget Ayam 500g",
            category = ProductCategory.MAKANAN_MINUMAN,
            price = 35000L,
            originalPrice = 42000L,
            stock = 45,
            description = "Nugget ayam renyah dan gurih, praktis untuk digoreng.",
            isPromo = false,
            dummyEmoji = "🍗"
        ),
        Product(
            id = "prod_03",
            storeId = "store_diponegoro",
            name = "Susu Kental Manis Putih 370g",
            category = ProductCategory.MAKANAN_MINUMAN,
            price = 15500L,
            originalPrice = 17000L,
            stock = 80,
            description = "Susu kental manis lezat untuk campuran minuman dan kue.",
            isPromo = true,
            dummyEmoji = "🥛"
        ),
        Product(
            id = "prod_04",
            storeId = "store_merdeka",
            name = "Smartphone Kentang RAM 4GB",
            category = ProductCategory.ELEKTRONIK,
            price = 1250000L,
            originalPrice = 1499000L,
            stock = 15,
            description = "Smartphone ekonomis untuk kebutuhan harian dan sosmed.",
            isPromo = false,
            dummyEmoji = "📱"
        ),
        Product(
            id = "prod_05",
            storeId = "store_sudirman",
            name = "Laptop Basing Core i3 Gen 11",
            category = ProductCategory.ELEKTRONIK,
            price = 4899000L,
            originalPrice = 5500000L,
            stock = 8,
            description = "Laptop andal untuk kuliah, kerja kantoran, dan multimedia ringan.",
            isPromo = true,
            dummyEmoji = "💻"
        )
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

    private fun deliverySecondsLeft(createdAt: Long): Int =
        (DELIVERY_SECONDS - ((System.currentTimeMillis() - createdAt) / 1000)).toInt().coerceIn(0, DELIVERY_SECONDS)

    private suspend fun loadOrders() {
        val rows = SupabaseClient.db.from("orders").select {
            order("created_at", io.github.jan.supabase.postgrest.query.Order.DESCENDING)
        }.decodeList<OrderRow>()
        _orders.value = rows.map { row ->
            val order = row.toModel()
            if (order.status == OrderStatus.DALAM_PENGANTARAN) order.copy(deliveryCountdownSeconds = deliverySecondsLeft(order.createdAt)) else order
        }
    }

    suspend fun checkout(
        fulfillmentType: FulfillmentType,
        deliveryAddress: String?,
        paymentMethod: PaymentMethod
    ): Result<Order> {
        val user = _currentUser.value ?: return Result.failure(Exception("Harus login sebagai Member untuk memesan."))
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
            status = if (fulfillmentType == FulfillmentType.AMBIL_DI_TOKO) OrderStatus.SIAP_DIAMBIL else OrderStatus.DALAM_PENGANTARAN,
            deliveryCountdownSeconds = DELIVERY_SECONDS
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

        // Save order & clear cart (delivery countdown runs in the ticker started in init)
        _orders.update { listOf(newOrder) + it }
        clearCart()

        return Result.success(newOrder)
    }

    /** Counts down deliveries from their creation time; the buyer's device marks them finished. */
    private fun tickDeliveries() {
        val uid = _currentUser.value?.id
        val finished = mutableListOf<String>()
        val updated = _orders.value.map { ord ->
            if (ord.status != OrderStatus.DALAM_PENGANTARAN) return@map ord
            val left = deliverySecondsLeft(ord.createdAt)
            if (left == 0 && ord.userId == uid) {
                finished += ord.id
                ord.copy(deliveryCountdownSeconds = 0, status = OrderStatus.SELESAI)
            } else ord.copy(deliveryCountdownSeconds = left)
        }
        _orders.value = updated
        finished.forEach { saveOrderStatus(it, OrderStatus.SELESAI) }
    }

    fun completeOrder(orderId: String) {
        val matched = _orders.value.filter { ord -> ord.id == orderId || ord.pickupQrContent?.contains(orderId) == true }
        _orders.update { ordersList ->
            ordersList.map { ord ->
                if (ord in matched) ord.copy(status = OrderStatus.SELESAI, deliveryCountdownSeconds = 0) else ord
            }
        }
        matched.forEach { saveOrderStatus(it.id, OrderStatus.SELESAI) }
    }

    private fun saveOrderStatus(orderId: String, status: OrderStatus) {
        launchSync("update order status", onFailure = { loadOrders() }) {
            SupabaseClient.db.from("orders").update({ set("status", status.name) }) { filter { eq("id", orderId) } }
        }
    }

    // ----------------------------------------------------
    // STORE OWNER REGISTRATION & APPROVAL (ADMIN)
    // RLS returns the user's own application, or all of them for admin.
    // ----------------------------------------------------
    private val _ownerApplications = MutableStateFlow<List<StoreOwnerApplication>>(emptyList())
    val ownerApplications: StateFlow<List<StoreOwnerApplication>> = _ownerApplications.asStateFlow()

    private suspend fun loadOwnerApplications() {
        val rows = SupabaseClient.db.from("owner_applications").select().decodeList<OwnerApplicationRow>()
        _ownerApplications.value = rows.map { row ->
            row.toModel().copy(ktpPhotoBitmap = row.ktpPath?.let { downloadImage(BUCKET_KTP, it, isPublic = false) })
        }
    }

    suspend fun submitStoreOwnerApplication(
        fullName: String,
        nik: String,
        storeName: String,
        storeAddress: String,
        storePhone: String,
        latitude: Double = -6.2088,
        longitude: Double = 106.8456,
        ktpBitmap: Bitmap?
    ): Result<StoreOwnerApplication> {
        val user = _currentUser.value ?: return Result.failure(Exception("Harus login untuk mendaftar pemilik toko."))
        val dateStr = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date())
        val app = StoreOwnerApplication(
            id = "app_" + UUID.randomUUID().toString().take(6),
            userId = user.id,
            username = user.username,
            fullName = fullName.trim(),
            nik = nik.trim(),
            storeName = storeName.trim(),
            storeAddress = storeAddress.trim(),
            storePhone = storePhone.trim(),
            latitude = latitude,
            longitude = longitude,
            ktpPhotoBitmap = ktpBitmap,
            submissionDate = dateStr,
            status = ApplicationStatus.PENDING,
            rejectionReason = null
        )
        return try {
            val ktpPath = ktpBitmap?.let { uploadImage(BUCKET_KTP, "${user.id}/ktp-${System.currentTimeMillis()}.jpg", it) }
            // Re-application cleanly replaces any previous application from this user
            SupabaseClient.db.from("owner_applications").delete { filter { eq("user_id", user.id) } }
            SupabaseClient.db.from("owner_applications").insert(OwnerApplicationRow.from(app, ktpPath))
            _ownerApplications.update { list -> listOf(app) + list.filterNot { it.userId == user.id } }
            Result.success(app)
        } catch (e: Exception) {
            Log.w(TAG, "submit application failed", e)
            Result.failure(friendlyError(e, "Gagal mengirimkan pengajuan."))
        }
    }

    fun approveStoreOwnerApplication(applicationId: String) {
        _ownerApplications.update { list ->
            list.map { if (it.id == applicationId) it.copy(status = ApplicationStatus.APPROVED) else it }
        }
        // Store creation and role upgrade happen together in a server function (admin-only)
        launchSync("approve application", onFailure = { loadOwnerApplications() }) {
            SupabaseClient.db.rpc("approve_store_owner_application", buildJsonObject { put("application_id", applicationId) })
            loadStores()
            loadOwnerApplications()
        }
    }

    fun rejectStoreOwnerApplication(applicationId: String, reason: String = "") {
        val finalReason = reason.ifBlank { "Data pengajuan belum memenuhi syarat verifikasi." }
        _ownerApplications.update { list ->
            list.map {
                if (it.id == applicationId) {
                    it.copy(status = ApplicationStatus.REJECTED, rejectionReason = finalReason)
                } else it
            }
        }
        launchSync("reject application", onFailure = { loadOwnerApplications() }) {
            SupabaseClient.db.from("owner_applications").update({
                set("status", ApplicationStatus.REJECTED.name)
                set("rejection_reason", finalReason)
            }) { filter { eq("id", applicationId) } }
        }
    }

    // ----------------------------------------------------
    // SYNC HELPERS
    // ----------------------------------------------------
    private const val BUCKET_IMAGES = "images"
    private const val BUCKET_KTP = "ktp"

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

    private suspend fun downloadImage(bucket: String, path: String, isPublic: Boolean = true): Bitmap? {
        imageCache[path]?.let { return it }
        return try {
            val storage = SupabaseClient.storage.from(bucket)
            val bytes = if (isPublic) storage.downloadPublic(path) else storage.downloadAuthenticated(path)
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
        runCatching { loadOwnerApplications() }.onFailure { Log.w(TAG, "load applications failed", it) }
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
                    // Keep the photo already shown; fresh data covers role/points changed by others (e.g. approval)
                    _currentUser.value = fresh.copy(profilePhotoBitmap = fresh.profilePhotoBitmap ?: _currentUser.value?.profilePhotoBitmap)
                }
                refreshUserData()
            }
        }

        scope.launch {
            while (true) {
                delay(1000L)
                tickDeliveries()
            }
        }
    }
}
