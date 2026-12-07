package com.example.ambamart.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ambamart.data.model.*
import com.example.ambamart.ui.components.MemberCardView
import com.example.ambamart.ui.components.ProductCard
import com.example.ambamart.ui.theme.*

@Composable
fun HomeScreen(
    user: User?,
    stores: List<Store>,
    selectedStore: Store?,
    products: List<Product>,
    cartItems: List<CartItem>,
    searchQuery: String,
    onSelectStore: (Store) -> Unit,
    onChangeStoreClick: () -> Unit,
    onAddToCart: (Product) -> Unit,
    onUpdateQuantity: (Product, Int) -> Unit,
    onRequireLogin: () -> Unit,
    onOpenRegisterOwner: () -> Unit,
    onAdjustFakeMoneyClick: () -> Unit,
    onBannerPromoClick: () -> Unit,
    tierConfigs: Map<MemberTier, TierConfig> = getDefaultTierConfigs(),
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf<ProductCategory?>(null) }

    // Filter produk secara ketat HANYA untuk toko yang sedang dipilih
    val storeProducts = remember(products, selectedStore) {
        if (selectedStore == null) emptyList()
        else products.filter { it.storeId == selectedStore.id }
    }

    val filteredProducts = remember(storeProducts, selectedCategory, searchQuery) {
        storeProducts.filter { p ->
            val matchCategory = selectedCategory == null || p.category == selectedCategory
            val matchSearch = searchQuery.isBlank() ||
                    p.name.contains(searchQuery, ignoreCase = true) ||
                    p.category.displayName.contains(searchQuery, ignoreCase = true)
            matchCategory && matchSearch
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier
            .fillMaxSize()
            .background(SurfaceGray),
        contentPadding = PaddingValues(bottom = 90.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Digital Member Card
        item(span = { GridItemSpan(2) }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                MemberCardView(
                    user = user,
                    onLoginClick = onRequireLogin,
                    onAdjustFakeMoneyClick = onAdjustFakeMoneyClick,
                    tierConfigs = tierConfigs
                )
            }
        }

        // 2. KONDISI 1: JIKA BELUM ADA TOKO SAMA SEKALI (BELUM ADA OWNER DI-ACC ADMIN)
        if (stores.isEmpty()) {
            item(span = { GridItemSpan(2) }) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CleanWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(70.dp)
                                .clip(CircleShape)
                                .background(AlfaRedLight),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Storefront,
                                contentDescription = null,
                                tint = AlfaRed,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Belum Ada Cabang Toko Ambamart",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Karena akun Pemilik Toko belum terdaftar, belum ada gerai toko yang beroperasi. Silakan mendaftar jadi Pemilik Toko dan ajukan verifikasi ke Admin.",
                            fontSize = 12.sp,
                            color = TextSecondary,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            lineHeight = 18.sp
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        Button(
                            onClick = {
                                if (user == null) onRequireLogin()
                                else onOpenRegisterOwner()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AlfaRed),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.AddBusiness, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Daftar Jadi Pemilik Toko", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
        // 3. KONDISI 2: SUDAH ADA TOKO, TETAPI USER BELUM MEMILIH CABANG TOKO
        else if (selectedStore == null) {
            item(span = { GridItemSpan(2) }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Pilih Cabang Toko untuk Belanja",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = TextPrimary
                    )
                    Text(
                        text = "Barang yang tampil akan disesuaikan dengan stok gerai yang Anda pilih.",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }

            items(stores, key = { it.id }, span = { GridItemSpan(2) }) { s ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp)
                        .clickable { onSelectStore(s) },
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = CleanWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(AlfaRedLight),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Store,
                                contentDescription = null,
                                tint = AlfaRed,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextPrimary
                            )
                            Text(
                                text = s.address,
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                            Text(
                                text = "Buka: ${s.openingHours} • Telp: ${s.phone}",
                                fontSize = 10.sp,
                                color = TextMuted
                            )
                        }

                        Button(
                            onClick = { onSelectStore(s) },
                            colors = ButtonDefaults.buttonColors(containerColor = AlfaRed),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text("Belanja", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        // 4. KONDISI 3: TOKO TELAH DIPILIH -> TAMPILKAN BANNER TOKO DAN PRODUK DARI TOKO INI
        else {
            // Banner Gerai Toko Aktif
            item(span = { GridItemSpan(2) }) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = CleanWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(AlfaRed),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Store, contentDescription = null, tint = CleanWhite, modifier = Modifier.size(20.dp))
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Gerai: ${selectedStore.name}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = TextPrimary
                                )
                                Text(
                                    text = selectedStore.address,
                                    fontSize = 11.sp,
                                    color = TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onChangeStoreClick,
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Ganti Cabang", fontSize = 11.sp, color = AlfaRed, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Promo Banner Carousel
            item(span = { GridItemSpan(2) }) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .clickable { onBannerPromoClick() }
                        .clip(RoundedCornerShape(14.dp)),
                    colors = CardDefaults.cardColors(containerColor = CleanWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(AlfaRed, AlfaYellowDark)
                                )
                            )
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = CleanWhite
                                ) {
                                    Text(
                                        text = "PROGRAM LOYALTI AMBAMART",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Black,
                                        color = AlfaRed,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Kumpulkan Poin 10% Setiap Belanja!",
                                    color = CleanWhite,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Tingkatkan tier ke Silver, Gold, Diamond untuk diskon hingga 10% semua produk.",
                                    color = CleanWhite.copy(alpha = 0.9f),
                                    fontSize = 11.sp
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = CleanWhite,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
            }

            // Kategori Chips
            item(span = { GridItemSpan(2) }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                ) {
                    Text(
                        text = "Kategori Produk",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = TextPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
                    )

                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = selectedCategory == null,
                                onClick = { selectedCategory = null },
                                label = { Text("Semua", fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AlfaRed,
                                    selectedLabelColor = CleanWhite
                                )
                            )
                        }
                        items(ProductCategory.values()) { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                                label = { Text(cat.displayName, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AlfaRed,
                                    selectedLabelColor = CleanWhite
                                )
                            )
                        }
                    }
                }
            }

            // Product Count Header
            item(span = { GridItemSpan(2) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (selectedCategory != null) selectedCategory!!.displayName else "Katalog Produk Toko Ini",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = TextPrimary
                    )
                    Text(
                        text = "${filteredProducts.size} Produk",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                }
            }

            // Product Grid or Empty State
            if (filteredProducts.isEmpty()) {
                item(span = { GridItemSpan(2) }) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = CleanWhite)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(30.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("📦", fontSize = 42.sp)
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Belum Ada Produk di Toko Ini",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = TextPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Pemilik toko (${selectedStore.name}) belum menambahkan produk dagangan. Silakan tambahkan produk di dashboard 'Toko Saya' pada akun Pemilik Toko.",
                                    fontSize = 12.sp,
                                    color = TextSecondary,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                }
            } else {
                items(filteredProducts, key = { it.id }) { product ->
                    val cartItem = cartItems.find { it.product.id == product.id }
                    val quantity = cartItem?.quantity ?: 0

                    Box(modifier = Modifier.padding(horizontal = 4.dp)) {
                        ProductCard(
                            product = product,
                            user = user,
                            cartQuantity = quantity,
                            tierConfigs = tierConfigs,
                            onAddToCart = { prod ->
                                if (user == null) {
                                    onRequireLogin()
                                } else {
                                    onAddToCart(prod)
                                }
                            },
                            onUpdateQuantity = { prod, qty ->
                                if (user == null) {
                                    onRequireLogin()
                                } else {
                                    onUpdateQuantity(prod, qty)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
