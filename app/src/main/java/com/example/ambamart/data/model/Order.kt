package com.example.ambamart.data.model

enum class FulfillmentType(val title: String) {
    AMBIL_DI_TOKO("Ambil di Toko"),
    ANTER_KE_RUMAH("Anter ke Rumah")
}

enum class PaymentMethod(val title: String) {
    QRIS_TOKOPAY("QRIS Tokopay"),
    FAKE_MONEY("Fake Money (Uji Coba)"),
    SKIP_PAYMENT("Skip Pembayaran (Instan)")
}

enum class OrderStatus(val title: String) {
    MENUNGGU_PEMBAYARAN("Menunggu Pembayaran"),
    DIPROSES("Sedang Diproses Toko"),
    SIAP_DIAMBIL("Siap Diambil di Toko"),
    DALAM_PENGANTARAN("Kurir Sedang Mengantar"),
    SELESAI("Selesai"),
    DIBATALKAN("Gagal");

    /** Finished orders (done or failed) move from the active list to the order history. */
    val isFinished: Boolean get() = this == SELESAI || this == DIBATALKAN
}

data class OrderItem(
    val productId: String,
    val productName: String,
    val category: ProductCategory,
    val basePrice: Long,
    val discountAmount: Long,
    val finalPrice: Long,
    val quantity: Int
)

data class Order(
    val id: String,
    val userId: String,
    val username: String,
    val storeId: String,
    val storeName: String,
    val items: List<OrderItem>,
    val subtotal: Long,
    val discountTotal: Long,
    val deliveryFee: Long,
    val totalAmount: Long,
    val pointsEarned: Int, // 10% dari harga bayar (tanpa koma)
    val fulfillmentType: FulfillmentType,
    val deliveryAddress: String? = null,
    val pickupQrContent: String? = null, // plain text format untuk scan
    val paymentMethod: PaymentMethod,
    val status: OrderStatus,
    val createdAt: Long = System.currentTimeMillis()
)

data class TokopayConfig(
    val merchantId: String = "AMBA-TOKOPAY-2026",
    val apiKey: String = "tokopay_live_api_8849bf10ac",
    val secretKey: String = "tokopay_sec_41029193beacde",
    val isSandbox: Boolean = true,
    val qrCodePayloadPrefix: String = "00020101021226580016ID.CO.TOKOPAY.WWW"
)
