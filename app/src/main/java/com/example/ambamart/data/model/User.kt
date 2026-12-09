package com.example.ambamart.data.model

import android.graphics.Bitmap

enum class UserRole {
    GUEST,
    MEMBER,
    STORE_OWNER,
    ADMIN
}

enum class MemberType {
    UJI_COBA, // Member untuk uji coba poin (bisa skip bayar / fake money)
    BIASA     // Member reguler biasa
}

enum class MemberTier(
    val title: String,
    val minPoints: Int,
    val maxPoints: Int,
    val benefitDescription: String
) {
    BRONZE("Bronze", 0, 100, "Diskon 5% Produk Makanan & Minuman"),
    SILVER("Silver", 101, 300, "Diskon 8% Produk Makanan & Minuman"),
    GOLD("Gold", 301, 500, "Diskon 10% Produk Makanan & Minuman + Elektronik"),
    DIAMOND("Diamond", 501, Int.MAX_VALUE, "Diskon 10% Semua Produk")
}

data class TierConfig(
    val tier: MemberTier,
    val foodBeverageDiscountPercent: Double,
    val electronicsDiscountPercent: Double,
    val householdDiscountPercent: Double,
    val personalCareDiscountPercent: Double,
    val otherDiscountPercent: Double,
    val benefitDescription: String
) {
    fun getDiscountRate(category: ProductCategory): Double {
        val pct = when (category) {
            ProductCategory.MAKANAN_MINUMAN -> foodBeverageDiscountPercent
            ProductCategory.ELEKTRONIK -> electronicsDiscountPercent
            ProductCategory.KEBUTUHAN_RUMAH -> householdDiscountPercent
            ProductCategory.PERAWATAN_DIRI -> personalCareDiscountPercent
            ProductCategory.LAINNYA -> otherDiscountPercent
        }
        return (pct / 100.0).coerceIn(0.0, 1.0)
    }
}

fun getDefaultTierConfigs(): Map<MemberTier, TierConfig> {
    return mapOf(
        MemberTier.BRONZE to TierConfig(
            tier = MemberTier.BRONZE,
            foodBeverageDiscountPercent = 5.0,
            electronicsDiscountPercent = 0.0,
            householdDiscountPercent = 0.0,
            personalCareDiscountPercent = 0.0,
            otherDiscountPercent = 0.0,
            benefitDescription = "Diskon 5% Produk Makanan & Minuman"
        ),
        MemberTier.SILVER to TierConfig(
            tier = MemberTier.SILVER,
            foodBeverageDiscountPercent = 8.0,
            electronicsDiscountPercent = 0.0,
            householdDiscountPercent = 0.0,
            personalCareDiscountPercent = 0.0,
            otherDiscountPercent = 0.0,
            benefitDescription = "Diskon 8% Produk Makanan & Minuman"
        ),
        MemberTier.GOLD to TierConfig(
            tier = MemberTier.GOLD,
            foodBeverageDiscountPercent = 10.0,
            electronicsDiscountPercent = 10.0,
            householdDiscountPercent = 0.0,
            personalCareDiscountPercent = 0.0,
            otherDiscountPercent = 0.0,
            benefitDescription = "Diskon 10% Produk Makanan & Minuman + Elektronik"
        ),
        MemberTier.DIAMOND to TierConfig(
            tier = MemberTier.DIAMOND,
            foodBeverageDiscountPercent = 10.0,
            electronicsDiscountPercent = 10.0,
            householdDiscountPercent = 10.0,
            personalCareDiscountPercent = 10.0,
            otherDiscountPercent = 10.0,
            benefitDescription = "Diskon 10% Semua Produk"
        )
    )
}

fun getMemberTier(points: Int): MemberTier {
    return when {
        points <= 100 -> MemberTier.BRONZE
        points <= 300 -> MemberTier.SILVER
        points <= 500 -> MemberTier.GOLD
        else -> MemberTier.DIAMOND
    }
}

fun calculateTierDiscountRate(
    tier: MemberTier,
    category: ProductCategory,
    tierConfigs: Map<MemberTier, TierConfig> = getDefaultTierConfigs()
): Double {
    return tierConfigs[tier]?.getDiscountRate(category) ?: 0.0
}

// 10% poin dari harga beli (gaboleh koma)
fun calculatePointsEarned(totalPaid: Long): Int {
    if (totalPaid <= 0) return 0
    return kotlin.math.floor(totalPaid * 0.10).toInt()
}

data class User(
    val id: String,
    val username: String,
    val password: String = "123",
    val email: String,
    val phone: String,
    val role: UserRole = UserRole.MEMBER,
    val memberType: MemberType = MemberType.UJI_COBA,
    val points: Int = 120, // default starts at Silver tier for friendly demo, can be tested
    val fakeMoneyBalance: Long = 500_000L,
    val profilePhotoBitmap: Bitmap? = null,
    val dummyAvatarKey: String = "avatar_1",
    val associatedStoreId: String? = null
)

enum class ApplicationStatus {
    PENDING,
    APPROVED,
    REJECTED
}

data class StoreOwnerApplication(
    val id: String,
    val userId: String,
    val username: String,
    val fullName: String,
    val nik: String,
    val storeName: String,
    val storeAddress: String,
    val storePhone: String,
    val latitude: Double = -6.2088,
    val longitude: Double = 106.8456,
    val ktpPhotoBitmap: Bitmap? = null,
    val submissionDate: String,
    val status: ApplicationStatus = ApplicationStatus.PENDING,
    val rejectionReason: String? = null
)
