package com.example.ambamart.data.repository

import android.graphics.Bitmap
import com.example.ambamart.data.model.*
import com.example.ambamart.utils.LocationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

object AmbamartRepository {

    private val scope = CoroutineScope(Dispatchers.Default + Job())

    // ----------------------------------------------------
    // STORES
    // ----------------------------------------------------
    private val defaultStores = listOf(
        Store(
            id = "store_sudirman",
            name = "Ambamart Rusdi",
            address = "Jl. Jend. Sudirman No. 45, Jakarta Pusat",
            phone = "021-5550101",
            rating = 4.9,
            distanceKm = 0.5,
            openingHours = "24 Jam",
            latitude = -6.2088,
            longitude = 106.8456
        ),
        Store(
            id = "store_diponegoro",
            name = "Ambamart Nasir",
            address = "Jl. Diponegoro No. 12, Jakarta Pusat",
            phone = "021-5550102",
            rating = 4.8,
            distanceKm = 1.2,
            openingHours = "07.00 - 22.00",
            latitude = -6.1985,
            longitude = 106.8523
        ),
        Store(
            id = "store_merdeka",
            name = "Ambamart Rizman",
            address = "Jl. Medan Merdeka Barat No. 8, Jakarta Pusat",
            phone = "021-5550103",
            rating = 4.7,
            distanceKm = 2.8,
            openingHours = "06.00 - 23.00",
            latitude = -6.1754,
            longitude = 106.8272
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

    // True when some stores fell back to fixed offsets: shown as a notice, and the next GPS update retries the lookup
    private val _storesUseFallback = MutableStateFlow(false)
    val storesUseFallback: StateFlow<Boolean> = _storesUseFallback.asStateFlow()

    fun updateStoreDistances(userLat: Double, userLng: Double) {
        _userLocation.value = Pair(userLat, userLng)

        // Check if default stores are too far (user is testing outside Jakarta)
        val isFarAway = _stores.value.none { s ->
            LocationHelper.calculateDistanceKm(userLat, userLng, s.latitude, s.longitude) < 30.0
        }
        if (!isFarAway && !_storesUseFallback.value) {
            refreshStoreDistances(userLat, userLng)
            return
        }

        scope.launch(Dispatchers.IO) {
            // Place stores near real Indomaret; fall back to fixed offsets if none found/offline
            val minimarkets = LocationHelper.fetchNearbyMinimarkets(userLat, userLng)
            var usedFallback = false
            _stores.update { currentStores ->
                currentStores.mapIndexed { index, s ->
                    if (!s.id.startsWith("store_")) return@mapIndexed s
                    val poi = minimarkets.getOrNull(index)
                    if (poi != null) {
                        s.copy(
                            latitude = poi.second + 0.0005,
                            longitude = poi.third + 0.0003,
                            address = "Dekat ${poi.first}"
                        )
                    } else {
                        usedFallback = true
                        s.copy(
                            address = "Sekitar lokasi Anda",
                            latitude = userLat + when (index % 3) { 0 -> -0.004; 1 -> 0.006; else -> 0.012 },
                            longitude = userLng + when (index % 3) { 0 -> -0.003; 1 -> 0.007; else -> -0.008 }
                        )
                    }
                }
            }
            _storesUseFallback.value = usedFallback
            refreshStoreDistances(userLat, userLng)
        }
    }

    private fun refreshStoreDistances(userLat: Double, userLng: Double) {
        _stores.update { currentStores ->
            currentStores.map { s ->
                s.copy(distanceKm = LocationHelper.calculateDistanceKm(userLat, userLng, s.latitude, s.longitude))
            }.sortedBy { it.distanceKm }
        }

        val currentSelected = _selectedStore.value
        if (currentSelected != null) {
            val updated = _stores.value.find { it.id == currentSelected.id }
            if (updated != null) {
                _selectedStore.value = updated
            }
        }
    }

    // ----------------------------------------------------
    // USERS & CURRENT SESSION
    // Default: Guest (Belum ada akun owner toko sebelum daftar & di-ACC)
    // ----------------------------------------------------
    private val adminUser = User(
        id = "user_admin",
        username = "admin",
        password = "123",
        email = "admin@ambamart.com",
        phone = "081299990001",
        role = UserRole.ADMIN,
        memberType = MemberType.BIASA,
        points = 0,
        fakeMoneyBalance = 10_000_000L,
        dummyAvatarKey = "avatar_1"
    )

    private val memberTrialUser = User(
        id = "user_member_trial",
        username = "member_trial",
        password = "123",
        email = "trial@ambamart.com",
        phone = "081299990003",
        role = UserRole.MEMBER,
        memberType = MemberType.UJI_COBA,
        points = 150,
        fakeMoneyBalance = 1_000_000L,
        dummyAvatarKey = "avatar_3"
    )

    private val _users = MutableStateFlow(
        mutableListOf(adminUser, memberTrialUser)
    )
    val registeredUsers: StateFlow<List<User>> = _users.asStateFlow()

    // Default awal aplikasi: GUEST (null)
    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    fun login(username: String, pass: String): Result<User> {
        val uName = username.trim()
        if (uName.isBlank()) return Result.failure(Exception("Username tidak boleh kosong!"))
        
        val existing = _users.value.find { it.username.equals(uName, ignoreCase = true) }
            ?: return Result.failure(Exception("Akun '$uName' tidak ditemukan. Silakan registrasi terlebih dahulu!"))

        if (existing.password != pass.trim()) {
            return Result.failure(Exception("Password salah untuk akun '$uName'!"))
        }

        _currentUser.value = existing
        return Result.success(existing)
    }

    fun register(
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
        
        if (_users.value.any { it.username.equals(uName, ignoreCase = true) }) {
            return Result.failure(Exception("Username '$uName' sudah terdaftar! Gunakan username lain."))
        }

        val newUser = User(
            id = "user_" + UUID.randomUUID().toString().take(6),
            username = uName,
            password = pass.trim(),
            email = if (email.isBlank()) "$uName@ambamart.com" else email.trim(),
            phone = if (phone.isBlank()) "08123456789" else phone.trim(),
            role = UserRole.MEMBER,
            memberType = MemberType.UJI_COBA, // Default akun baru otomatis member uji coba
            points = 20,
            fakeMoneyBalance = 750_000L,
            profilePhotoBitmap = profileBitmap,
            dummyAvatarKey = dummyAvatarKey
        )
        _users.update { (it + newUser).toMutableList() }
        _currentUser.value = newUser
        return Result.success(newUser)
    }

    fun logout() {
        _currentUser.value = null // Kembali ke mode GUEST
    }

    fun setMemberType(type: MemberType) {
        _currentUser.update { it?.copy(memberType = type) }
    }

    fun updateFakeMoneyBalance(newBalance: Long) {
        _currentUser.update { it?.copy(fakeMoneyBalance = newBalance) }
    }

    fun updateProfilePhoto(bitmap: Bitmap) {
        _currentUser.update { it?.copy(profilePhotoBitmap = bitmap) }
    }

    fun updateProfileAvatar(avatarKey: String) {
        _currentUser.update { it?.copy(dummyAvatarKey = avatarKey, profilePhotoBitmap = null) }
    }

    fun setPoints(newPoints: Int) {
        _currentUser.update { it?.copy(points = newPoints) }
    }

    fun addPoints(amount: Int) {
        _currentUser.update { it?.copy(points = (it.points + amount).coerceAtLeast(0)) }
    }

    // ----------------------------------------------------
    // PRODUCTS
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
    }

    fun updateProduct(product: Product) {
        _products.update { list ->
            list.map { if (it.id == product.id) product else it }
        }
    }

    fun deleteProduct(productId: String) {
        _products.update { list -> list.filterNot { it.id == productId } }
    }

    // ----------------------------------------------------
    // CART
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
    // TOKOPAY QRIS CONFIG
    // ----------------------------------------------------
    private val _tokopayConfig = MutableStateFlow(TokopayConfig())
    val tokopayConfig: StateFlow<TokopayConfig> = _tokopayConfig.asStateFlow()

    fun updateTokopayConfig(merchantId: String, apiKey: String, secretKey: String, isSandbox: Boolean) {
        _tokopayConfig.value = TokopayConfig(
            merchantId = merchantId.trim(),
            apiKey = apiKey.trim(),
            secretKey = secretKey.trim(),
            isSandbox = isSandbox
        )
    }

    // ----------------------------------------------------
    // TIER CONFIGS & DISCOUNTS
    // ----------------------------------------------------
    private val _tierConfigs = MutableStateFlow<Map<MemberTier, TierConfig>>(getDefaultTierConfigs())
    val tierConfigs: StateFlow<Map<MemberTier, TierConfig>> = _tierConfigs.asStateFlow()

    fun updateTierConfigs(configs: Map<MemberTier, TierConfig>) {
        _tierConfigs.value = configs
    }

    // ----------------------------------------------------
    // ORDERS & CHECKOUT
    // ----------------------------------------------------
    private val _orders = MutableStateFlow<List<Order>>(emptyList())
    val orders: StateFlow<List<Order>> = _orders.asStateFlow()

    fun checkout(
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
        if (paymentMethod == PaymentMethod.FAKE_MONEY) {
            if (user.fakeMoneyBalance < totalAmount) {
                return Result.failure(Exception("Saldo Fake Money tidak mencukupi (Rp ${user.fakeMoneyBalance}). Silakan tambah saldo di Pengaturan."))
            }
            // Deduct fake money
            _currentUser.update { it?.copy(fakeMoneyBalance = it.fakeMoneyBalance - totalAmount) }
        }

        // Poin: 10% dari harga bayar (tanpa koma)
        val pointsEarned = calculatePointsEarned(totalAmount)

        // Generate Pickup QR plain-text content
        val orderId = "AMBA-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.getDefault()).format(Date())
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
            deliveryCountdownSeconds = 180 // 3 menit
        )

        // Award points to user
        _currentUser.update { it?.copy(points = it.points + pointsEarned) }

        // Save order & clear cart
        _orders.update { listOf(newOrder) + it }
        clearCart()

        // If delivery: start live 3-minute ticker in coroutine
        if (fulfillmentType == FulfillmentType.ANTER_KE_RUMAH) {
            startDeliveryCountdown(orderId)
        }

        return Result.success(newOrder)
    }

    private fun startDeliveryCountdown(orderId: String) {
        scope.launch {
            for (sec in 179 downTo 0) {
                delay(1000L)
                _orders.update { ordersList ->
                    ordersList.map { ord ->
                        if (ord.id == orderId) {
                            if (sec == 0) {
                                ord.copy(deliveryCountdownSeconds = 0, status = OrderStatus.SELESAI)
                            } else {
                                ord.copy(deliveryCountdownSeconds = sec)
                            }
                        } else ord
                    }
                }
            }
        }
    }

    fun completeOrder(orderId: String) {
        _orders.update { ordersList ->
            ordersList.map { ord ->
                if (ord.id == orderId || ord.pickupQrContent?.contains(orderId) == true) {
                    ord.copy(status = OrderStatus.SELESAI, deliveryCountdownSeconds = 0)
                } else ord
            }
        }
    }

    // ----------------------------------------------------
    // STORE OWNER REGISTRATION & APPROVAL (ADMIN)
    // ----------------------------------------------------
    private val _ownerApplications = MutableStateFlow<List<StoreOwnerApplication>>(emptyList())
    val ownerApplications: StateFlow<List<StoreOwnerApplication>> = _ownerApplications.asStateFlow()

    fun submitStoreOwnerApplication(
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
        // Filter out any previous application from this user so re-application cleanly replaces it
        _ownerApplications.update { list -> listOf(app) + list.filterNot { it.userId == user.id } }
        return Result.success(app)
    }

    fun approveStoreOwnerApplication(applicationId: String) {
        val app = _ownerApplications.value.find { it.id == applicationId } ?: return
        
        // Update application status
        _ownerApplications.update { list ->
            list.map { if (it.id == applicationId) it.copy(status = ApplicationStatus.APPROVED) else it }
        }

        // Create new registered store with location coordinates
        val newStoreId = "store_" + UUID.randomUUID().toString().take(6)
        val newStore = Store(
            id = newStoreId,
            name = app.storeName,
            address = app.storeAddress,
            phone = app.storePhone,
            ownerUserId = app.userId,
            rating = 5.0,
            distanceKm = 1.0,
            openingHours = "07.00 - 22.00",
            latitude = app.latitude,
            longitude = app.longitude
        )
        _stores.update { it + newStore }
        if (_selectedStore.value == null) {
            _selectedStore.value = newStore
        }

        // Upgrade target user role to STORE_OWNER
        _users.update { list ->
            list.map {
                if (it.id == app.userId) {
                    it.copy(role = UserRole.STORE_OWNER, associatedStoreId = newStoreId)
                } else it
            }.toMutableList()
        }

        // If current user is the one approved, update active session
        if (_currentUser.value?.id == app.userId) {
            _currentUser.update { it?.copy(role = UserRole.STORE_OWNER, associatedStoreId = newStoreId) }
        }
    }

    fun rejectStoreOwnerApplication(applicationId: String, reason: String = "") {
        _ownerApplications.update { list ->
            list.map {
                if (it.id == applicationId) {
                    it.copy(
                        status = ApplicationStatus.REJECTED,
                        rejectionReason = reason.ifBlank { "Data pengajuan belum memenuhi syarat verifikasi." }
                    )
                } else it
            }
        }
    }
}
