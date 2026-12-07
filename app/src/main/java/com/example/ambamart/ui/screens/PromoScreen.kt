package com.example.ambamart.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ambamart.data.model.*
import com.example.ambamart.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PromoScreen(
    user: User?,
    onRequireLogin: () -> Unit,
    tierConfigs: Map<MemberTier, TierConfig> = getDefaultTierConfigs(),
    modifier: Modifier = Modifier
) {
    val currentTier = user?.let { getMemberTier(it.points) } ?: MemberTier.BRONZE

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Keuntungan & Promo Member",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = CleanWhite
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AlfaRed)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(SurfaceGray),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Info Banner
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CleanWhite),
                    shape = RoundedCornerShape(14.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(AlfaRed, AlfaRedDark)
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Stars, contentDescription = null, tint = AlfaYellow, modifier = Modifier.size(24.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Sistem Poin Ambamart",
                                    color = CleanWhite,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 16.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Dapatkan 10% POIN dari setiap transaksi belanja Anda! Poin dihitung bulat tanpa desimal (gaboleh koma).",
                                color = CleanWhite.copy(alpha = 0.95f),
                                fontSize = 12.sp,
                                lineHeight = 18.sp
                            )
                            if (user != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = CleanWhite
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Poin Anda Saat Ini: ",
                                            fontSize = 11.sp,
                                            color = TextSecondary
                                        )
                                        Text(
                                            text = "${user.points} Poin (Tier ${currentTier.title})",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Black,
                                            color = AlfaRed
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Tiers Breakdown
            item {
                Text(
                    text = "Tingkatan Member & Keuntungan",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = TextPrimary
                )
            }

            val tiersList = listOf(
                MemberTier.BRONZE to Triple(BronzeTier, "0 - 100 Poin", tierConfigs[MemberTier.BRONZE]?.benefitDescription ?: "Diskon 5% untuk Produk Makanan & Minuman"),
                MemberTier.SILVER to Triple(SilverTier, "101 - 300 Poin", tierConfigs[MemberTier.SILVER]?.benefitDescription ?: "Diskon 8% untuk Produk Makanan & Minuman"),
                MemberTier.GOLD to Triple(GoldTier, "301 - 500 Poin", tierConfigs[MemberTier.GOLD]?.benefitDescription ?: "Diskon 10% untuk Makanan & Minuman + Elektronik"),
                MemberTier.DIAMOND to Triple(DiamondTier, "500+ Poin", tierConfigs[MemberTier.DIAMOND]?.benefitDescription ?: "Diskon 10% untuk SEMUA PRODUK tanpa kecuali")
            )

            items(tiersList) { (t, info) ->
                val (color, range, benefit) = info
                val isUserCurrentTier = user != null && currentTier == t

                Card(
                    colors = CardDefaults.cardColors(containerColor = CleanWhite),
                    shape = RoundedCornerShape(12.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (isUserCurrentTier) 4.dp else 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isUserCurrentTier) Modifier.border(2.dp, AlfaRed, RoundedCornerShape(12.dp))
                            else Modifier
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(color.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.MilitaryTech,
                                contentDescription = null,
                                tint = color,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = t.title,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 15.sp,
                                        color = color
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "($range)",
                                        fontSize = 11.sp,
                                        color = TextSecondary,
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                if (isUserCurrentTier) {
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = AlfaRed
                                    ) {
                                        Text(
                                            text = "TIER ANDA",
                                            color = CleanWhite,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Black,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = benefit,
                                fontSize = 12.sp,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Voucher Promo List
            item {
                Text(
                    text = "Voucher Spesial Minggu Ini",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = TextPrimary,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            val vouchers = listOf(
                "AMBAMARTGRATISONGKIR" to "Gratis Ongkir Pengantaran ke Rumah 3 Menit",
                "SARAPANHEMAT10" to "Diskon Tambahan 10% Roti & Susu Segar",
                "POINDOBELWEEKEND" to "Bonus 2x Poin Ambamart Setiap Akhir Pekan"
            )

            items(vouchers) { (code, desc) ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = CleanWhite),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = AlfaYellowLight
                            ) {
                                Text(
                                    text = code,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AlfaYellowDark,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(desc, fontSize = 11.sp, color = TextSecondary)
                        }

                        Button(
                            onClick = { /* applied automatically */ },
                            colors = ButtonDefaults.buttonColors(containerColor = AlfaRedLight),
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Pakai", color = AlfaRed, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
