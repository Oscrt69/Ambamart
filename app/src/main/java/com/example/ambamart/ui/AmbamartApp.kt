package com.example.ambamart.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.example.ambamart.data.model.*
import com.example.ambamart.data.repository.AmbamartRepository
import com.example.ambamart.ui.components.*
import com.example.ambamart.ui.screens.*
import com.example.ambamart.ui.theme.SurfaceGray

sealed class SubScreen {
    object Main : SubScreen()
    object Cart : SubScreen()
    data class OrderDetail(val order: Order, val back: SubScreen = Main) : SubScreen()
    object OrderHistory : SubScreen()
    object AddStoreOwner : SubScreen()
}

@Composable
fun AmbamartApp() {
    // Repository States
    val user by AmbamartRepository.currentUser.collectAsState()
    val stores by AmbamartRepository.stores.collectAsState()
    val selectedStore by AmbamartRepository.selectedStore.collectAsState()
    val products by AmbamartRepository.products.collectAsState()
    val cartItems by AmbamartRepository.cartItems.collectAsState()
    val orders by AmbamartRepository.orders.collectAsState()
    val ownerNames by AmbamartRepository.ownerNames.collectAsState()
    val tokopayConfig by AmbamartRepository.tokopayConfig.collectAsState()
    val tierConfigs by AmbamartRepository.tierConfigs.collectAsState()

    // Navigation & UI States
    var currentTab by remember { mutableStateOf(AmbamartTab.HOME) }
    var currentSubScreen by remember { mutableStateOf<SubScreen>(SubScreen.Main) }
    var searchQuery by remember { mutableStateOf("") }

    // Dialogs
    var showAuthDialog by remember { mutableStateOf(false) }
    var showStorePicker by remember { mutableStateOf(false) }

    // Login / logout lands on the first tab of the new role (admin -> Admin, owner -> Toko Saya, buyer -> Belanja)
    val roleTabs = tabsFor(user?.role)
    LaunchedEffect(user?.role) {
        currentTab = roleTabs.first()
        currentSubScreen = SubScreen.Main
    }
    // Never render a tab of another role, even for the frame before the effect above runs
    val activeTab = if (currentTab in roleTabs) currentTab else roleTabs.first()

    val (finishedOrders, activeOrders) = orders.partition { it.status.isFinished }
    val ownedStore = stores.find { it.ownerUserId == user?.id || it.id == user?.associatedStoreId }

    fun goBack() {
        currentSubScreen = (currentSubScreen as? SubScreen.OrderDetail)?.back ?: SubScreen.Main
    }

    // Hardware / System Back Button Handler
    BackHandler(enabled = currentSubScreen !is SubScreen.Main) { goBack() }

    Scaffold(
        topBar = {
            if (currentSubScreen is SubScreen.Main && activeTab == AmbamartTab.HOME) {
                AmbamartTopBar(
                    selectedStore = selectedStore,
                    cartItemCount = cartItems.sumOf { it.quantity },
                    searchQuery = searchQuery,
                    onSearchChange = { searchQuery = it },
                    onStoreClick = { showStorePicker = true },
                    onCartClick = { currentSubScreen = SubScreen.Cart }
                )
            }
        },
        bottomBar = {
            if (currentSubScreen is SubScreen.Main) {
                AmbamartBottomBar(
                    currentTab = activeTab,
                    onTabSelected = { tab ->
                        currentTab = tab
                        searchQuery = "" // Reset search when switching tabs
                    },
                    user = user,
                    // Owner: pickups waiting to be scanned; buyer: orders still in progress
                    orderCount = if (user?.role == UserRole.STORE_OWNER) activeOrders.count { it.status == OrderStatus.SIAP_DIAMBIL }
                    else activeOrders.size
                )
            }
        },
        // Each screen's own top bar draws behind the status bar; only the bars above are applied here
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = SurfaceGray
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
        ) {
            Crossfade(targetState = currentSubScreen, label = "ScreenTransition") { screen ->
                when (screen) {
                    is SubScreen.Main -> {
                        when (activeTab) {
                            AmbamartTab.HOME -> {
                                HomeScreen(
                                    user = user,
                                    stores = stores,
                                    selectedStore = selectedStore,
                                    products = products,
                                    cartItems = cartItems,
                                    searchQuery = searchQuery,
                                    onSelectStore = { s -> AmbamartRepository.selectStore(s) },
                                    onChangeStoreClick = { showStorePicker = true },
                                    onAddToCart = { prod -> AmbamartRepository.addToCart(prod) },
                                    onUpdateQuantity = { prod, qty -> AmbamartRepository.updateQuantity(prod.id, qty) },
                                    onRequireLogin = { showAuthDialog = true },
                                    onAdjustFakeMoneyClick = { currentTab = AmbamartTab.PROFILE },
                                    onBannerPromoClick = { currentTab = AmbamartTab.PROMO },
                                    tierConfigs = tierConfigs
                                )
                            }
                            AmbamartTab.PROMO -> {
                                PromoScreen(
                                    user = user,
                                    onRequireLogin = { showAuthDialog = true },
                                    tierConfigs = tierConfigs
                                )
                            }
                            AmbamartTab.ORDERS -> {
                                OrderHistoryScreen(
                                    title = "Pesanan Saya",
                                    orders = activeOrders,
                                    emptyTitle = if (user == null) "Belum Masuk" else "Tidak Ada Pesanan Aktif",
                                    emptySubtitle = if (user == null) "Masuk sebagai pembeli untuk melihat pesanan Anda"
                                    else "Pesanan yang sedang diproses akan muncul di sini",
                                    onOrderClick = { ord -> currentSubScreen = SubScreen.OrderDetail(ord) },
                                    onStartShoppingClick = { currentTab = AmbamartTab.HOME },
                                    onOpenHistory = if (user != null) {
                                        { currentSubScreen = SubScreen.OrderHistory }
                                    } else null
                                )
                            }
                            AmbamartTab.OWNER_DASHBOARD -> {
                                OwnerDashboardScreen(
                                    ownedStore = ownedStore,
                                    products = products,
                                    orders = orders
                                )
                            }
                            AmbamartTab.OWNER_SCAN -> {
                                OwnerScanScreen(
                                    ownedStore = ownedStore,
                                    orders = orders
                                )
                            }
                            AmbamartTab.ADMIN_PANEL -> {
                                AdminDashboardScreen(
                                    stores = stores,
                                    ownerNames = ownerNames,
                                    tokopayConfig = tokopayConfig,
                                    tierConfigs = tierConfigs,
                                    onAddOwnerClick = { currentSubScreen = SubScreen.AddStoreOwner },
                                    onSaveTokopayConfig = { mId, key, sec, sand ->
                                        AmbamartRepository.updateTokopayConfig(mId, key, sec, sand)
                                    },
                                    onSaveTierConfigs = { configs ->
                                        AmbamartRepository.updateTierConfigs(configs)
                                    }
                                )
                            }
                            AmbamartTab.PROFILE -> {
                                ProfileScreen(
                                    user = user,
                                    ownedStore = ownedStore,
                                    onLoginClick = { showAuthDialog = true },
                                    onLogoutClick = { AmbamartRepository.logout() }
                                )
                            }
                        }
                    }

                    is SubScreen.Cart -> {
                        CartScreen(
                            user = user,
                            selectedStore = selectedStore,
                            cartItems = cartItems,
                            tokopayConfig = tokopayConfig,
                            tierConfigs = tierConfigs,
                            onUpdateQuantity = { prod, qty -> AmbamartRepository.updateQuantity(prod.id, qty) },
                            onRemoveItem = { prod -> AmbamartRepository.removeFromCart(prod.id) },
                            onClearCart = { AmbamartRepository.clearCart() },
                            onCheckoutSuccess = { completedOrder ->
                                currentSubScreen = SubScreen.OrderDetail(completedOrder)
                            },
                            onBackClick = { goBack() }
                        )
                    }

                    is SubScreen.OrderDetail -> {
                        // Latest instance from the repository, so a status set by the store owner shows up
                        val liveOrder = orders.find { it.id == screen.order.id } ?: screen.order
                        OrderDetailScreen(
                            order = liveOrder,
                            onBackClick = { goBack() }
                        )
                    }

                    is SubScreen.OrderHistory -> {
                        OrderHistoryScreen(
                            title = "Riwayat Pesanan",
                            orders = finishedOrders,
                            emptyTitle = "Belum Ada Riwayat",
                            emptySubtitle = "Pesanan yang selesai atau gagal akan muncul di sini",
                            onOrderClick = { ord -> currentSubScreen = SubScreen.OrderDetail(ord, back = SubScreen.OrderHistory) },
                            onStartShoppingClick = {
                                currentTab = AmbamartTab.HOME
                                currentSubScreen = SubScreen.Main
                            },
                            onBackClick = { goBack() }
                        )
                    }

                    is SubScreen.AddStoreOwner -> {
                        AddStoreOwnerScreen(
                            onBackClick = { goBack() },
                            onCreated = { goBack() }
                        )
                    }
                }
            }
        }
    }

    // Modal: Auth Login & Register
    if (showAuthDialog) {
        AuthDialog(
            onDismiss = { showAuthDialog = false },
            onSuccess = { showAuthDialog = false }
        )
    }

    // Modal: Pilih Toko Ambamart
    if (showStorePicker) {
        StorePickerDialog(
            stores = stores,
            selectedStore = selectedStore,
            onStoreSelected = { s -> AmbamartRepository.selectStore(s) },
            onDismiss = { showStorePicker = false }
        )
    }
}
