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
    ADMIN_PANEL("Admin", Icons.Default.AdminPanelSettings),
    PROFILE("Akun", Icons.Default.Person)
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
        // Base tabs
        val tabs = mutableListOf(
            AmbamartTab.HOME,
            AmbamartTab.PROMO,
            AmbamartTab.ORDERS
        )

        // Contextual tabs depending on role
        if (user?.role == UserRole.STORE_OWNER) {
            tabs.add(AmbamartTab.OWNER_DASHBOARD)
        } else if (user?.role == UserRole.ADMIN) {
            tabs.add(AmbamartTab.ADMIN_PANEL)
        }

        tabs.add(AmbamartTab.PROFILE)

        tabs.forEach { tab ->
            val isSelected = currentTab == tab
            NavigationBarItem(
                selected = isSelected,
                onClick = { onTabSelected(tab) },
                icon = {
                    if (tab == AmbamartTab.ORDERS && orderCount > 0) {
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
