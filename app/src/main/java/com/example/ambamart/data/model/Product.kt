package com.example.ambamart.data.model

import android.graphics.Bitmap

enum class ProductCategory(val displayName: String, val badgeColorHex: Long) {
    MAKANAN_MINUMAN("Makanan & Minuman", 0xFFE11922),
    ELEKTRONIK("Elektronik", 0xFF005BAC),
    KEBUTUHAN_RUMAH("Kebutuhan Rumah", 0xFF059669),
    PERAWATAN_DIRI("Perawatan Diri", 0xFFD97706),
    LAINNYA("Lainnya", 0xFF6B7280)
}

data class Product(
    val id: String,
    val storeId: String,
    val name: String,
    val category: ProductCategory,
    val price: Long,
    val originalPrice: Long? = null,
    val stock: Int = 50,
    val description: String = "",
    val isPromo: Boolean = false,
    val dummyEmoji: String = "🛒",
    val customBitmap: Bitmap? = null
)

data class Store(
    val id: String,
    val name: String,
    val address: String,
    val phone: String,
    val ownerUserId: String? = null,
    val rating: Double = 4.8,
    val distanceKm: Double = 0.8,
    val openingHours: String = "07.00 - 22.00",
    val latitude: Double = -6.2088,
    val longitude: Double = 106.8456
)

data class CartItem(
    val product: Product,
    val quantity: Int = 1
)

enum class EMoneyType(val displayName: String, val cardColorHex: Long) {
    MANDIRI_EMONEY("Mandiri e-Money", 0xFF003D79),
    BCA_FLAZZ("BCA Flazz", 0xFF005BAC),
    BRI_BRIZZI("BRI Brizzi", 0xFF002B49),
    BNI_TAPCASH("BNI TapCash", 0xFFED1C24)
}

data class EMoneyCard(
    val id: String,
    val cardType: EMoneyType,
    val cardNumber: String,
    val balance: Long = 150_000L,
    val holderName: String = "Member Ambamart"
)
