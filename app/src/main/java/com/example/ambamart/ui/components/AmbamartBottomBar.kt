package com.example.ambamart.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ambamart.data.model.User
import com.example.ambamart.data.model.UserRole
import com.example.ambamart.ui.theme.AlfaRed
import com.example.ambamart.ui.theme.CleanWhite
import com.example.ambamart.ui.theme.TextMuted

enum class AmbamartTab(val title: String, val icon: ImageVector) {
    HOME("Belanja", Icons.Default.Storefront),
    PROMO("Promo & Poin", Icons.Default.CardGiftcard),
    ORDERS("Pesanan", Icons.Default.ReceiptLong),
    OWNER_DASHBOARD("Toko Saya", Icons.Default.Inventory),
    OWNER_SCAN("Scan QR", Icons.Default.QrCodeScanner),
    ADMIN_PANEL("Admin", Icons.Default.AdminPanelSettings),
    PROFILE("Akun", Icons.Default.Person)
}

/** Each role only reaches its own features: buyers shop, owners run their store, admin manages the system. */
fun tabsFor(role: UserRole?): List<AmbamartTab> = when (role) {
    UserRole.STORE_OWNER -> listOf(AmbamartTab.OWNER_DASHBOARD, AmbamartTab.OWNER_SCAN, AmbamartTab.PROFILE)
    UserRole.ADMIN -> listOf(AmbamartTab.ADMIN_PANEL, AmbamartTab.PROFILE)
    else -> listOf(AmbamartTab.HOME, AmbamartTab.PROMO, AmbamartTab.ORDERS, AmbamartTab.PROFILE)
}

@Composable
fun AmbamartBottomBar(
    currentTab: AmbamartTab,
    onTabSelected: (AmbamartTab) -> Unit,
    user: User?,
    orderCount: Int = 0
) {
    NavigationBar(
        containerColor = CleanWhite,
        tonalElevation = 8.dp
    ) {
        tabsFor(user?.role).forEach { tab ->
            val isSelected = currentTab == tab
            NavigationBarItem(
                selected = isSelected,
                onClick = { onTabSelected(tab) },
                icon = {
                    // Badge = orders waiting for action: the buyer's active orders, or the owner's pickups to scan
                    if ((tab == AmbamartTab.ORDERS || tab == AmbamartTab.OWNER_SCAN) && orderCount > 0) {
                        BadgedBox(
                            badge = {
                                Badge(containerColor = AlfaRed) {
                                    Text("$orderCount", fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.title,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    } else {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.title,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                },
                label = {
                    Text(
                        text = tab.title,
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = AlfaRed,
                    selectedTextColor = AlfaRed,
                    indicatorColor = CleanWhite,
                    unselectedIconColor = TextMuted,
                    unselectedTextColor = TextMuted
                )
            )
        }
    }
}
