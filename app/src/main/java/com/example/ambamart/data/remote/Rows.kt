package com.example.ambamart.data.remote

import com.example.ambamart.data.model.*
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Row shapes of the Supabase tables (see supabase/schema.sql) and their mapping to app models.
// Bitmaps are not stored in rows: only storage paths; the repository downloads them separately.

@Serializable
data class StoreRow(
    val id: String,
    val name: String,
    val address: String,
    val phone: String = "",
    @SerialName("owner_user_id") val ownerUserId: String? = null,
    val rating: Double = 4.8,
    @SerialName("opening_hours") val openingHours: String = "07.00 - 22.00",
    val latitude: Double,
    val longitude: Double
) {
    fun toModel() = Store(
        id = id, name = name, address = address, phone = phone, ownerUserId = ownerUserId,
        rating = rating, openingHours = openingHours, latitude = latitude, longitude = longitude
    )
}

@Serializable
data class ProfileRow(
    val id: String,
    val username: String,
    val email: String,
    val phone: String = "",
    val role: String = "MEMBER",
    @SerialName("member_type") val memberType: String = "UJI_COBA",
    val points: Int = 0,
    @SerialName("fake_money_balance") val fakeMoneyBalance: Long = 0,
    @SerialName("avatar_key") val avatarKey: String = "avatar_1",
    @SerialName("photo_path") val photoPath: String? = null,
    @SerialName("associated_store_id") val associatedStoreId: String? = null
) {
    fun toModel() = User(
        id = id, username = username, password = "", email = email, phone = phone,
        role = UserRole.valueOf(role), memberType = MemberType.valueOf(memberType),
        points = points, fakeMoneyBalance = fakeMoneyBalance, dummyAvatarKey = avatarKey,
        associatedStoreId = associatedStoreId
    )
}

/** Columns a user may change on their own profile (matches the column grants in schema.sql). */
@Serializable
data class ProfileUpdate(
    val email: String,
    val phone: String,
    @SerialName("member_type") val memberType: String,
    val points: Int,
    @SerialName("fake_money_balance") val fakeMoneyBalance: Long,
    @SerialName("avatar_key") val avatarKey: String
) {
    companion object {
        fun from(u: User) = ProfileUpdate(u.email, u.phone, u.memberType.name, u.points, u.fakeMoneyBalance, u.dummyAvatarKey)
    }
}

@Serializable
data class ProductRow(
    val id: String,
    @SerialName("store_id") val storeId: String,
    val name: String,
    val category: String,
    val price: Long,
    @SerialName("original_price") val originalPrice: Long? = null,
    val stock: Int = 50,
    val description: String = "",
    @SerialName("is_promo") val isPromo: Boolean = false,
    @SerialName("dummy_emoji") val dummyEmoji: String = "🛒",
    @SerialName("image_path") val imagePath: String? = null
) {
    fun toModel() = Product(
        id = id, storeId = storeId, name = name, category = ProductCategory.valueOf(category),
        price = price, originalPrice = originalPrice, stock = stock, description = description,
        isPromo = isPromo, dummyEmoji = dummyEmoji
    )

    companion object {
        fun from(p: Product, imagePath: String?) = ProductRow(
            id = p.id, storeId = p.storeId, name = p.name, category = p.category.name, price = p.price,
            originalPrice = p.originalPrice, stock = p.stock, description = p.description,
            isPromo = p.isPromo, dummyEmoji = p.dummyEmoji, imagePath = imagePath
        )
    }
}

@Serializable
data class OrderItemRow(
    val productId: String,
    val productName: String,
    val category: String,
    val basePrice: Long,
    val discountAmount: Long,
    val finalPrice: Long,
    val quantity: Int
)

@Serializable
data class OrderRow(
    val id: String,
    @SerialName("user_id") val userId: String,
    val username: String,
    @SerialName("store_id") val storeId: String,
    @SerialName("store_name") val storeName: String,
    val items: List<OrderItemRow>,
    val subtotal: Long,
    @SerialName("discount_total") val discountTotal: Long,
    @SerialName("delivery_fee") val deliveryFee: Long,
    @SerialName("total_amount") val totalAmount: Long,
    @SerialName("points_earned") val pointsEarned: Int,
    @SerialName("fulfillment_type") val fulfillmentType: String,
    @SerialName("delivery_address") val deliveryAddress: String? = null,
    @SerialName("pickup_qr_content") val pickupQrContent: String? = null,
    @SerialName("payment_method") val paymentMethod: String,
    val status: String,
    @SerialName("created_at") val createdAt: Long
) {
    fun toModel() = Order(
        id = id, userId = userId, username = username, storeId = storeId, storeName = storeName,
        items = items.map {
            OrderItem(it.productId, it.productName, ProductCategory.valueOf(it.category), it.basePrice, it.discountAmount, it.finalPrice, it.quantity)
        },
        subtotal = subtotal, discountTotal = discountTotal, deliveryFee = deliveryFee, totalAmount = totalAmount,
        pointsEarned = pointsEarned, fulfillmentType = FulfillmentType.valueOf(fulfillmentType),
        deliveryAddress = deliveryAddress, pickupQrContent = pickupQrContent,
        paymentMethod = PaymentMethod.valueOf(paymentMethod), status = OrderStatus.valueOf(status),
        createdAt = createdAt,
        // Countdown only runs on the buyer's device; others see the remaining time as 0
        deliveryCountdownSeconds = 0
    )

    companion object {
        fun from(o: Order) = OrderRow(
            id = o.id, userId = o.userId, username = o.username, storeId = o.storeId, storeName = o.storeName,
            items = o.items.map {
                OrderItemRow(it.productId, it.productName, it.category.name, it.basePrice, it.discountAmount, it.finalPrice, it.quantity)
            },
            subtotal = o.subtotal, discountTotal = o.discountTotal, deliveryFee = o.deliveryFee, totalAmount = o.totalAmount,
            pointsEarned = o.pointsEarned, fulfillmentType = o.fulfillmentType.name, deliveryAddress = o.deliveryAddress,
            pickupQrContent = o.pickupQrContent, paymentMethod = o.paymentMethod.name, status = o.status.name,
            createdAt = o.createdAt
        )
    }
}

@Serializable
data class OwnerApplicationRow(
    val id: String,
    @SerialName("user_id") val userId: String,
    val username: String,
    @SerialName("full_name") val fullName: String,
    val nik: String,
    @SerialName("store_name") val storeName: String,
    @SerialName("store_address") val storeAddress: String,
    @SerialName("store_phone") val storePhone: String,
    val latitude: Double,
    val longitude: Double,
    @SerialName("ktp_path") val ktpPath: String? = null,
    @SerialName("submission_date") val submissionDate: String,
    val status: String = "PENDING",
    @SerialName("rejection_reason") val rejectionReason: String? = null
) {
    fun toModel() = StoreOwnerApplication(
        id = id, userId = userId, username = username, fullName = fullName, nik = nik,
        storeName = storeName, storeAddress = storeAddress, storePhone = storePhone,
        latitude = latitude, longitude = longitude, submissionDate = submissionDate,
        status = ApplicationStatus.valueOf(status), rejectionReason = rejectionReason
    )

    companion object {
        fun from(a: StoreOwnerApplication, ktpPath: String?) = OwnerApplicationRow(
            id = a.id, userId = a.userId, username = a.username, fullName = a.fullName, nik = a.nik,
            storeName = a.storeName, storeAddress = a.storeAddress, storePhone = a.storePhone,
            latitude = a.latitude, longitude = a.longitude, ktpPath = ktpPath,
            submissionDate = a.submissionDate, status = a.status.name, rejectionReason = a.rejectionReason
        )
    }
}

@Serializable
data class TierConfigRow(
    val tier: String,
    @SerialName("food_beverage_discount_percent") val foodBeverage: Double,
    @SerialName("electronics_discount_percent") val electronics: Double,
    @SerialName("household_discount_percent") val household: Double,
    @SerialName("personal_care_discount_percent") val personalCare: Double,
    @SerialName("other_discount_percent") val other: Double,
    @SerialName("benefit_description") val benefitDescription: String
) {
    fun toModel() = TierConfig(MemberTier.valueOf(tier), foodBeverage, electronics, household, personalCare, other, benefitDescription)

    companion object {
        fun from(c: TierConfig) = TierConfigRow(
            c.tier.name, c.foodBeverageDiscountPercent, c.electronicsDiscountPercent, c.householdDiscountPercent,
            c.personalCareDiscountPercent, c.otherDiscountPercent, c.benefitDescription
        )
    }
}

@Serializable
data class TokopayConfigRow(
    val id: Int = 1,
    @SerialName("merchant_id") val merchantId: String,
    @SerialName("is_sandbox") val isSandbox: Boolean,
    @SerialName("qr_code_payload_prefix") val qrCodePayloadPrefix: String
)

@Serializable
data class TokopaySecretsRow(
    val id: Int = 1,
    @SerialName("api_key") val apiKey: String,
    @SerialName("secret_key") val secretKey: String
)
