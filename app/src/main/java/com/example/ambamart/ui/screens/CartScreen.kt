package com.example.ambamart.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.example.ambamart.data.model.*
import com.example.ambamart.data.repository.AmbamartRepository
import com.example.ambamart.ui.components.NfcTapPaymentDialog
import com.example.ambamart.ui.components.QrCodeView
import com.example.ambamart.ui.theme.*
import com.example.ambamart.utils.BiometricHelper
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartScreen(
    user: User?,
    selectedStore: Store?,
    cartItems: List<CartItem>,
    tokopayConfig: TokopayConfig,
    onUpdateQuantity: (Product, Int) -> Unit,
    onRemoveItem: (Product) -> Unit,
    onClearCart: () -> Unit,
    onCheckoutSuccess: (Order) -> Unit,
    onBackClick: () -> Unit,
    onOpenTokopayConfig: () -> Unit,
    tierConfigs: Map<MemberTier, TierConfig> = getDefaultTierConfigs(),
    modifier: Modifier = Modifier
) {
    val fmt = remember { NumberFormat.getNumberInstance(Locale("id", "ID")) }
    val tier = user?.let { getMemberTier(it.points) } ?: MemberTier.BRONZE

    var fulfillmentType by remember { mutableStateOf(FulfillmentType.AMBIL_DI_TOKO) }
    var deliveryAddress by remember { mutableStateOf("Jl. Melati No. 10, RT 02/05, Jakarta") }
    var selectedPaymentMethod by remember {
        mutableStateOf(
            if (user?.memberType == MemberType.UJI_COBA) PaymentMethod.FAKE_MONEY else PaymentMethod.QRIS_TOKOPAY
        )
    }

    var isCheckingOut by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showQrisModal by remember { mutableStateOf(false) }
    var showNfcPaymentDialog by remember { mutableStateOf(false) }
    var pendingOrderAmount by remember { mutableStateOf(0L) }

    // Pricing calculation
    val itemsWithDiscount = remember(cartItems, tier, tierConfigs) {
        cartItems.map { item ->
            val p = item.product
            val rate = calculateTierDiscountRate(tier, p.category, tierConfigs)
            val disc = (p.price * rate).toLong()
            val finalPrice = p.price - disc
            Triple(item, disc, finalPrice)
        }
    }

    val subtotal = remember(itemsWithDiscount) {
        itemsWithDiscount.sumOf { (item, _, _) -> item.product.price * item.quantity }
    }
    val totalDiscount = remember(itemsWithDiscount) {
        itemsWithDiscount.sumOf { (item, disc, _) -> disc * item.quantity }
    }
    val deliveryFee = if (fulfillmentType == FulfillmentType.ANTER_KE_RUMAH) 10_000L else 0L
    val totalAmount = subtotal - totalDiscount + deliveryFee
    val pointsEarned = calculatePointsEarned(totalAmount)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Keranjang Belanja",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = CleanWhite
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Kembali",
                            tint = CleanWhite
                        )
                    }
                },
                actions = {
                    if (cartItems.isNotEmpty()) {
                        TextButton(onClick = onClearCart) {
                            Text("Kosongkan", color = AlfaYellow, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AlfaRed)
            )
        },
        bottomBar = {
            if (cartItems.isNotEmpty()) {
                Surface(
                    color = CleanWhite,
                    shadowElevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Total Pembayaran",
                                    fontSize = 12.sp,
                                    color = TextSecondary
                                )
                                Text(
                                    text = "Rp ${fmt.format(totalAmount)}",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Black,
                                    color = AlfaRed
                                )
                            }

                            val context = LocalContext.current

                            fun executeCheckout() {
                                if (selectedPaymentMethod == PaymentMethod.QRIS_TOKOPAY) {
                                    pendingOrderAmount = totalAmount
                                    showQrisModal = true
                                } else {
                                    // Fake Money / Skip Payment
                                    val res = AmbamartRepository.checkout(
                                        fulfillmentType = fulfillmentType,
                                        deliveryAddress = if (fulfillmentType == FulfillmentType.ANTER_KE_RUMAH) deliveryAddress else null,
                                        paymentMethod = selectedPaymentMethod
                                    )
                                    if (res.isSuccess) {
                                        onCheckoutSuccess(res.getOrThrow())
                                    } else {
                                        errorMessage = res.exceptionOrNull()?.message ?: "Gagal checkout."
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    if (selectedPaymentMethod == PaymentMethod.NFC_TAP_EMONEY) {
                                        showNfcPaymentDialog = true
                                    } else {
                                        val activity = context as? FragmentActivity
                                        if (activity != null && BiometricHelper.isBiometricAvailable(context)) {
                                            BiometricHelper.showBiometricPrompt(
                                                activity = activity,
                                                title = "Konfirmasi Pembayaran Biometrik",
                                                subtitle = "Tempelkan sidik jari untuk mengonfirmasi pembayaran Rp ${fmt.format(totalAmount)}",
                                                onSuccess = {
                                                    executeCheckout()
                                                },
                                                onError = { err ->
                                                    errorMessage = "Autentikasi biometrik: $err"
                                                }
                                            )
                                        } else {
                                            executeCheckout()
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AlfaRed),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .height(44.dp)
                                    .padding(start = 16.dp)
                            ) {
                                Text(
                                    text = "Bayar Sekarang",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        if (cartItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🛒", fontSize = 56.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Keranjang Anda Kosong",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = TextPrimary
                    )
                    Text(
                        text = "Pilih barang-barang favorit Anda di Ambamart",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onBackClick,
                        colors = ButtonDefaults.buttonColors(containerColor = AlfaRed),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Mulai Belanja")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(SurfaceGray),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Store Info Header
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CleanWhite),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(AlfaRedLight),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Store,
                                    contentDescription = null,
                                    tint = AlfaRed,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = selectedStore?.name ?: "Belum Memilih Gerai",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = TextPrimary
                                )
                                Text(
                                    text = selectedStore?.address ?: "Pilih cabang gerai terlebih dahulu",
                                    fontSize = 11.sp,
                                    color = TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Error message if any
                if (errorMessage != null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = AlfaRedLight,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage!!,
                                color = AlfaRedDark,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }

                // Cart Items
                items(cartItems, key = { it.product.id }) { item ->
                    val p = item.product
                    val rate = calculateTierDiscountRate(tier, p.category, tierConfigs)
                    val disc = (p.price * rate).toLong()
                    val finalPrice = p.price - disc

                    Card(
                        colors = CardDefaults.cardColors(containerColor = CleanWhite),
                        shape = RoundedCornerShape(10.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Emoji / Image
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(SurfaceGray),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(p.dummyEmoji, fontSize = 24.sp)
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = p.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = TextPrimary,
                                    maxLines = 1
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Rp ${fmt.format(finalPrice)}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = AlfaRed
                                    )
                                    if (disc > 0) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "(Hemat Rp ${fmt.format(disc)})",
                                            fontSize = 10.sp,
                                            color = SuccessGreen,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                            // Stepper controls
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(SurfaceGray)
                            ) {
                                IconButton(
                                    onClick = { onUpdateQuantity(p, item.quantity - 1) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(14.dp))
                                }
                                Text(
                                    text = "${item.quantity}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                                IconButton(
                                    onClick = { onUpdateQuantity(p, item.quantity + 1) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }

                // Fulfillment Method (Ambil di Toko / Anter ke Rumah)
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CleanWhite),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Metode Pengambilan",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(10.dp))

                            // Option 1: Ambil di Toko
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(
                                        width = if (fulfillmentType == FulfillmentType.AMBIL_DI_TOKO) 2.dp else 1.dp,
                                        color = if (fulfillmentType == FulfillmentType.AMBIL_DI_TOKO) AlfaRed else BorderGray,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { fulfillmentType = FulfillmentType.AMBIL_DI_TOKO }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = fulfillmentType == FulfillmentType.AMBIL_DI_TOKO,
                                    onClick = { fulfillmentType = FulfillmentType.AMBIL_DI_TOKO },
                                    colors = RadioButtonDefaults.colors(selectedColor = AlfaRed)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Ambil di Toko", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(shape = RoundedCornerShape(4.dp), color = SuccessLight) {
                                            Text(
                                                "GRATIS",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Black,
                                                color = SuccessGreen,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        "Tunjukkan QR Code saat ambil pesanan di kasir toko",
                                        fontSize = 11.sp,
                                        color = TextSecondary
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Option 2: Anter ke Rumah
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(
                                        width = if (fulfillmentType == FulfillmentType.ANTER_KE_RUMAH) 2.dp else 1.dp,
                                        color = if (fulfillmentType == FulfillmentType.ANTER_KE_RUMAH) AlfaRed else BorderGray,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { fulfillmentType = FulfillmentType.ANTER_KE_RUMAH }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = fulfillmentType == FulfillmentType.ANTER_KE_RUMAH,
                                    onClick = { fulfillmentType = FulfillmentType.ANTER_KE_RUMAH },
                                    colors = RadioButtonDefaults.colors(selectedColor = AlfaRed)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Anter ke Rumah", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(shape = RoundedCornerShape(4.dp), color = AlfaYellowLight) {
                                            Text(
                                                "Estimasi 3 Menit",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = AlfaYellowDark,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        "Kurir Ambamart mengantar ke alamat Anda (Rp 10.000)",
                                        fontSize = 11.sp,
                                        color = TextSecondary
                                    )
                                }
                            }

                            // Address input if Anter ke Rumah
                            AnimatedVisibility(visible = fulfillmentType == FulfillmentType.ANTER_KE_RUMAH) {
                                Column(modifier = Modifier.padding(top = 10.dp)) {
                                    Text(
                                        "Alamat Pengantaran:",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextSecondary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    OutlinedTextField(
                                        value = deliveryAddress,
                                        onValueChange = { deliveryAddress = it },
                                        placeholder = { Text("Masukkan alamat lengkap rumah...") },
                                        singleLine = false,
                                        maxLines = 2,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }

                // Payment Method Selector
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CleanWhite),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Metode Pembayaran",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = TextPrimary
                                )

                                TextButton(onClick = onOpenTokopayConfig) {
                                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(14.dp), tint = AlfaRed)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("API Tokopay", fontSize = 11.sp, color = AlfaRed, fontWeight = FontWeight.Bold)
                                }
                            }

                            // 1. QRIS Tokopay
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(
                                        width = if (selectedPaymentMethod == PaymentMethod.QRIS_TOKOPAY) 2.dp else 1.dp,
                                        color = if (selectedPaymentMethod == PaymentMethod.QRIS_TOKOPAY) AlfaRed else BorderGray,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { selectedPaymentMethod = PaymentMethod.QRIS_TOKOPAY }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedPaymentMethod == PaymentMethod.QRIS_TOKOPAY,
                                    onClick = { selectedPaymentMethod = PaymentMethod.QRIS_TOKOPAY },
                                    colors = RadioButtonDefaults.colors(selectedColor = AlfaRed)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column {
                                    Text("QRIS Tokopay (Merchant API)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text("Scan QRIS otomatis terhubung Tokopay", fontSize = 10.sp, color = TextSecondary)
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // NFC Tap E-Money Option
                            val activeEMoney by AmbamartRepository.activeEMoneyCard.collectAsState()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(
                                        width = if (selectedPaymentMethod == PaymentMethod.NFC_TAP_EMONEY) 2.dp else 1.dp,
                                        color = if (selectedPaymentMethod == PaymentMethod.NFC_TAP_EMONEY) AlfaRed else BorderGray,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { selectedPaymentMethod = PaymentMethod.NFC_TAP_EMONEY }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedPaymentMethod == PaymentMethod.NFC_TAP_EMONEY,
                                    onClick = { selectedPaymentMethod = PaymentMethod.NFC_TAP_EMONEY },
                                    colors = RadioButtonDefaults.colors(selectedColor = AlfaRed)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Nfc, contentDescription = null, modifier = Modifier.size(14.dp), tint = AlfaRed)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("NFC Tap E-Money / Flazz (Kasir Fisik)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                    Text(
                                        text = if (activeEMoney != null) "${activeEMoney!!.cardType.displayName} • Saldo: Rp ${fmt.format(activeEMoney!!.balance)}" else "Belum ada kartu e-money terhubung",
                                        fontSize = 10.sp,
                                        color = if (activeEMoney != null) SuccessGreen else AlfaRed,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // 2. Fake Money (For Member Uji Coba)
                            if (user?.memberType == MemberType.UJI_COBA) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(
                                            width = if (selectedPaymentMethod == PaymentMethod.FAKE_MONEY) 2.dp else 1.dp,
                                            color = if (selectedPaymentMethod == PaymentMethod.FAKE_MONEY) AlfaRed else BorderGray,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable { selectedPaymentMethod = PaymentMethod.FAKE_MONEY }
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = selectedPaymentMethod == PaymentMethod.FAKE_MONEY,
                                        onClick = { selectedPaymentMethod = PaymentMethod.FAKE_MONEY },
                                        colors = RadioButtonDefaults.colors(selectedColor = AlfaRed)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Column {
                                        Text("Fake Money (Saldo Uji Coba)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text("Sisa Saldo: Rp ${fmt.format(user.fakeMoneyBalance)}", fontSize = 10.sp, color = SuccessGreen, fontWeight = FontWeight.Bold)
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                // 3. Skip Pembayaran (For Member Uji Coba)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(
                                            width = if (selectedPaymentMethod == PaymentMethod.SKIP_PAYMENT) 2.dp else 1.dp,
                                            color = if (selectedPaymentMethod == PaymentMethod.SKIP_PAYMENT) AlfaRed else BorderGray,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable { selectedPaymentMethod = PaymentMethod.SKIP_PAYMENT }
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = selectedPaymentMethod == PaymentMethod.SKIP_PAYMENT,
                                        onClick = { selectedPaymentMethod = PaymentMethod.SKIP_PAYMENT },
                                        colors = RadioButtonDefaults.colors(selectedColor = AlfaRed)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Column {
                                        Text("Skip Pembayaran (Instan Lunas)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text("Mode pengujian cepat tanpa memotong saldo", fontSize = 10.sp, color = TextSecondary)
                                    }
                                }
                            }
                        }
                    }
                }

                // Summary Calculation Card
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CleanWhite),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Rincian Pembayaran",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Subtotal Produk", fontSize = 12.sp, color = TextSecondary)
                                Text("Rp ${fmt.format(subtotal)}", fontSize = 12.sp, color = TextPrimary)
                            }

                            if (totalDiscount > 0) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Diskon Member (${tier.title})", fontSize = 12.sp, color = SuccessGreen, fontWeight = FontWeight.SemiBold)
                                    Text("- Rp ${fmt.format(totalDiscount)}", fontSize = 12.sp, color = SuccessGreen, fontWeight = FontWeight.SemiBold)
                                }
                            }

                            if (deliveryFee > 0) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Ongkos Kirim (3 Menit)", fontSize = 12.sp, color = TextSecondary)
                                    Text("Rp ${fmt.format(deliveryFee)}", fontSize = 12.sp, color = TextPrimary)
                                }
                            }

                            Divider(modifier = Modifier.padding(vertical = 8.dp), color = DividerGray)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Total Akhir", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("Rp ${fmt.format(totalAmount)}", fontWeight = FontWeight.Black, fontSize = 16.sp, color = AlfaRed)
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Points Cashback Indicator (10% no decimals)
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = AlfaYellowLight,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Stars,
                                        contentDescription = null,
                                        tint = AlfaYellowDark,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Kamu akan dapat +$pointsEarned Poin Ambamart (10%)!",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AlfaYellowDark
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // NFC TAP PAYMENT DIALOG
    if (showNfcPaymentDialog) {
        NfcTapPaymentDialog(
            amount = totalAmount,
            onSuccess = {
                showNfcPaymentDialog = false
                val res = AmbamartRepository.checkout(
                    fulfillmentType = fulfillmentType,
                    deliveryAddress = if (fulfillmentType == FulfillmentType.ANTER_KE_RUMAH) deliveryAddress else null,
                    paymentMethod = PaymentMethod.NFC_TAP_EMONEY
                )
                if (res.isSuccess) {
                    onCheckoutSuccess(res.getOrThrow())
                } else {
                    errorMessage = res.exceptionOrNull()?.message ?: "Gagal checkout."
                }
            },
            onDismiss = { showNfcPaymentDialog = false }
        )
    }

    // QRIS TOKOPAY MODAL / DIALOG
    if (showQrisModal) {
        val qrisPayload = "${tokopayConfig.qrCodePayloadPrefix}.${tokopayConfig.merchantId}.AMOUNT.$pendingOrderAmount"
        AlertDialog(
            onDismissRequest = { showQrisModal = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = AlfaRed)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("QRIS Tokopay", fontWeight = FontWeight.Bold, color = TextPrimary)
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Scan QRIS di bawah ini dengan aplikasi mobile banking atau e-wallet apa saja",
                        fontSize = 12.sp,
                        color = TextSecondary,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    QrCodeView(
                        content = qrisPayload,
                        size = 180.dp
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Total: Rp ${fmt.format(pendingOrderAmount)}",
                        fontWeight = FontWeight.Black,
                        fontSize = 16.sp,
                        color = AlfaRed
                    )
                    Text(
                        text = "Merchant: ${tokopayConfig.merchantId}",
                        fontSize = 10.sp,
                        color = TextMuted
                    )
                    Text(
                        text = "API Key: ${tokopayConfig.apiKey.take(8)}... | Secret: ${tokopayConfig.secretKey.take(8)}...",
                        fontSize = 9.sp,
                        color = TextMuted
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showQrisModal = false
                        val res = com.example.ambamart.data.repository.AmbamartRepository.checkout(
                            fulfillmentType = fulfillmentType,
                            deliveryAddress = if (fulfillmentType == FulfillmentType.ANTER_KE_RUMAH) deliveryAddress else null,
                            paymentMethod = PaymentMethod.QRIS_TOKOPAY
                        )
                        if (res.isSuccess) {
                            onCheckoutSuccess(res.getOrThrow())
                        } else {
                            errorMessage = res.exceptionOrNull()?.message ?: "Gagal checkout."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlfaRed)
                ) {
                    Text("Simulasi Bayar Berhasil (Tokopay)")
                }
            },
            dismissButton = {
                TextButton(onClick = { showQrisModal = false }) {
                    Text("Batal", color = TextSecondary)
                }
            }
        )
    }
}
