package com.example.ambamart.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.example.ambamart.data.model.*
import com.example.ambamart.data.repository.AmbamartRepository
import com.example.ambamart.ui.components.*
import com.example.ambamart.ui.screens.*
import com.example.ambamart.ui.theme.CleanWhite
import com.example.ambamart.ui.theme.SurfaceGray

sealed class SubScreen {
    object Main : SubScreen()
    object Cart : SubScreen()
    data class OrderDetail(val order: Order) : SubScreen()
    object RegisterStoreOwner : SubScreen()
    object TokopaySettings : SubScreen()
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
    val ownerApplications by AmbamartRepository.ownerApplications.collectAsState()
    val tokopayConfig by AmbamartRepository.tokopayConfig.collectAsState()
    val tierConfigs by AmbamartRepository.tierConfigs.collectAsState()

    // Navigation & UI States
    var currentTab by remember { mutableStateOf(AmbamartTab.HOME) }
    var currentSubScreen by remember { mutableStateOf<SubScreen>(SubScreen.Main) }
    var searchQuery by remember { mutableStateOf("") }

    // Dialogs
    var showAuthDialog by remember { mutableStateOf(false) }
    var showStorePicker by remember { mutableStateOf(false) }

    // Hardware / System Back Button Handler
    BackHandler(enabled = currentSubScreen !is SubScreen.Main) {
        currentSubScreen = SubScreen.Main
    }

    Scaffold(
        topBar = {
            if (currentSubScreen is SubScreen.Main &&
                currentTab != AmbamartTab.OWNER_DASHBOARD &&
                currentTab != AmbamartTab.ADMIN_PANEL &&
                currentTab != AmbamartTab.PROFILE
            ) {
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
                    currentTab = currentTab,
                    onTabSelected = { tab ->
                        currentTab = tab
                        searchQuery = "" // Reset search when switching tabs
                    },
                    user = user,
                    orderCount = orders.count { it.status == OrderStatus.DALAM_PENGANTARAN || it.status == OrderStatus.SIAP_DIAMBIL }
                )
            }
        },
        containerColor = SurfaceGray
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Crossfade(targetState = currentSubScreen, label = "ScreenTransition") { screen ->
                when (screen) {
                    is SubScreen.Main -> {
                        when (currentTab) {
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
                                    onOpenRegisterOwner = { currentSubScreen = SubScreen.RegisterStoreOwner },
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
                                    user = user,
                                    orders = orders,
                                    onOrderClick = { ord -> currentSubScreen = SubScreen.OrderDetail(ord) },
                                    onStartShoppingClick = { currentTab = AmbamartTab.HOME }
                                )
                            }
                            AmbamartTab.OWNER_DASHBOARD -> {
                                OwnerDashboardScreen(
                                    user = user,
                                    stores = stores,
                                    selectedStore = selectedStore,
                                    products = products,
                                    orders = orders
                                )
                            }
                            AmbamartTab.ADMIN_PANEL -> {
                                AdminDashboardScreen(
                                    applications = ownerApplications,
                                    stores = stores,
                                    tokopayConfig = tokopayConfig,
                                    tierConfigs = tierConfigs,
                                    onApproveApplication = { appId ->
                                        AmbamartRepository.approveStoreOwnerApplication(appId)
                                    },
                                    onRejectApplication = { appId, reason ->
                                        AmbamartRepository.rejectStoreOwnerApplication(appId, reason)
                                    },
                                    onSaveTokopayConfig = { mId, key, sec, sand ->
                                        AmbamartRepository.updateTokopayConfig(mId, key, sec, sand)
                                    },
                                    onSaveTierConfigs = { configs ->
                                        AmbamartRepository.updateTierConfigs(configs)
                                    },
                                    onBackClick = { currentTab = AmbamartTab.HOME }
                                )
                            }
                            AmbamartTab.PROFILE -> {
                                ProfileScreen(
                                    user = user,
                                    onLoginClick = { showAuthDialog = true },
                                    onLogoutClick = { AmbamartRepository.logout() },
                                    onRegisterOwnerClick = { currentSubScreen = SubScreen.RegisterStoreOwner },
                                    onOpenOwnerDashboard = { currentTab = AmbamartTab.OWNER_DASHBOARD },
                                    onOpenAdminPanel = { currentTab = AmbamartTab.ADMIN_PANEL },
                                    onOpenTokopayConfig = { currentSubScreen = SubScreen.TokopaySettings }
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
                            onBackClick = { currentSubScreen = SubScreen.Main },
                            onOpenTokopayConfig = { currentSubScreen = SubScreen.TokopaySettings }
                        )
                    }

                    is SubScreen.OrderDetail -> {
                        // Find latest instance from repository orders list to receive real-time delivery countdown updates
                        val liveOrder = orders.find { it.id == screen.order.id } ?: screen.order
                        OrderDetailScreen(
                            order = liveOrder,
                            onBackClick = { currentSubScreen = SubScreen.Main }
                        )
                    }

                    is SubScreen.RegisterStoreOwner -> {
                        StoreOwnerRegisterScreen(
                            user = user,
                            applications = ownerApplications,
                            onBackClick = { currentSubScreen = SubScreen.Main },
                            onSuccessSubmitted = { /* kept on screen to see pending status */ }
                        )
                    }

                    is SubScreen.TokopaySettings -> {
                        AdminDashboardScreen(
                            applications = ownerApplications,
                            stores = stores,
                            tokopayConfig = tokopayConfig,
                            tierConfigs = tierConfigs,
                            onApproveApplication = { AmbamartRepository.approveStoreOwnerApplication(it) },
                            onRejectApplication = { id, reason -> AmbamartRepository.rejectStoreOwnerApplication(id, reason) },
                            onSaveTokopayConfig = { mId, key, sec, sand ->
                                AmbamartRepository.updateTokopayConfig(mId, key, sec, sand)
                            },
                            onSaveTierConfigs = { configs ->
                                AmbamartRepository.updateTierConfigs(configs)
                            },
                            initialTab = 1, // Langsung fokus ke tab Pengaturan QRIS Tokopay
                            onBackClick = { currentSubScreen = SubScreen.Main }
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
