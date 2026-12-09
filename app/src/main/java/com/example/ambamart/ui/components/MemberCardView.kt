package com.example.ambamart.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ambamart.data.model.MemberTier
import com.example.ambamart.data.model.MemberType
import com.example.ambamart.data.model.TierConfig
import com.example.ambamart.data.model.User
import com.example.ambamart.data.model.getDefaultTierConfigs
import com.example.ambamart.data.model.getMemberTier
import com.example.ambamart.ui.theme.*
import java.text.NumberFormat
import java.util.Locale

@Composable
fun MemberCardView(
    user: User?,
    onLoginClick: () -> Unit,
    onAdjustFakeMoneyClick: () -> Unit = {},
    tierConfigs: Map<MemberTier, TierConfig> = getDefaultTierConfigs(),
    modifier: Modifier = Modifier
) {
    if (user == null) {
        // GUEST CARD
        Card(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp)),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
            colors = CardDefaults.cardColors(containerColor = CleanWhite)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(AlfaRedLight, CleanWhite)
                        )
                    )
                    .padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(AlfaRed),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CardGiftcard,
                                contentDescription = null,
                                tint = CleanWhite,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Halo, Pelanggan Setia!",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = TextPrimary
                            )
                            Text(
                                text = "Daftar member untuk dapatkan poin & diskon",
                                fontSize = 12.sp,
                                color = TextSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onLoginClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AlfaRed),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Masuk / Daftar Member", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    } else {
        // MEMBER ACTIVE DIGITAL CARD
        val tier = getMemberTier(user.points)
        val tierColor = when (tier) {
            MemberTier.BRONZE -> BronzeTier
            MemberTier.SILVER -> SilverTier
            MemberTier.GOLD -> GoldTier
            MemberTier.DIAMOND -> DiamondTier
        }

        var showBarcodeDialog by remember { mutableStateOf(false) }

        Card(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp)),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            colors = CardDefaults.cardColors(containerColor = CleanWhite)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                AlfaRed,
                                AlfaRedDark
                            )
                        )
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    // Header Card
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(CleanWhite.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("A", fontWeight = FontWeight.Black, color = AlfaYellow, fontSize = 20.sp)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "AMBAMART MEMBER",
                                    color = CleanWhite,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 13.sp,
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    text = "ID: #${user.id.take(8).uppercase()}",
                                    color = CleanWhite.copy(alpha = 0.8f),
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }

                        // Tier Badge
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = CleanWhite,
                            shadowElevation = 2.dp
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(tierColor)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = tier.title.uppercase(),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = tierColor
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Points & Type Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column {
                            Text(
                                text = "Poin Ambamart",
                                color = CleanWhite.copy(alpha = 0.85f),
                                fontSize = 11.sp
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Stars,
                                    contentDescription = null,
                                    tint = AlfaYellow,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${user.points}",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 24.sp,
                                    color = CleanWhite
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Poin",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = CleanWhite.copy(alpha = 0.9f)
                                )
                            }
                        }

                        // Barcode scan trigger
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = CleanWhite.copy(alpha = 0.2f),
                            modifier = Modifier.clickable { showBarcodeDialog = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.QrCode,
                                    contentDescription = "Barcode",
                                    tint = CleanWhite,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Barcode",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = CleanWhite
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Benefit description
                    val benefitDesc = tierConfigs[tier]?.benefitDescription ?: tier.benefitDescription
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(CleanWhite.copy(alpha = 0.15f))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Benefit: $benefitDesc",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = CleanWhite
                        )
                    }

                    // Member Uji Coba indicator
                    if (user.memberType == MemberType.UJI_COBA) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(AlfaYellowLight)
                                .clickable { onAdjustFakeMoneyClick() }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.MonetizationOn,
                                    contentDescription = null,
                                    tint = AlfaYellowDark,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                val fmt = NumberFormat.getNumberInstance(Locale("id", "ID"))
                                Text(
                                    text = "Akun Uji Coba: Fake Money Rp ${fmt.format(user.fakeMoneyBalance)}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AlfaYellowDark
                                )
                            }
                            Text(
                                text = "Atur ✎",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = AlfaRed
                            )
                        }
                    }
                }
            }
        }

        // Barcode Popup Dialog
        if (showBarcodeDialog) {
            AlertDialog(
                onDismissRequest = { showBarcodeDialog = false },
                title = {
                    Text(
                        text = "Kartu Member Digital",
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                },
                text = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Tunjukkan kepada kasir saat berbelanja di kasir toko Ambamart",
                            fontSize = 12.sp,
                            color = TextSecondary,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        // Fake Barcode Lines
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(60.dp)
                                .background(Color.White)
                                .border(1.dp, BorderGray)
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val barWidths = listOf(3, 1, 2, 4, 1, 3, 2, 5, 2, 1, 4, 2, 3, 1, 4, 2, 5, 1, 3, 2, 4)
                                barWidths.forEach { w ->
                                    Box(
                                        modifier = Modifier
                                            .width(w.dp)
                                            .fillMaxHeight(0.85f)
                                            .background(Color.Black)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "9988 7721 0034 ${user.id.takeLast(4)}",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = TextPrimary
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        QrCodeView(
                            content = "AMBAMART-MEMBER:${user.id}:${user.username}:${tier.name}",
                            size = 140.dp
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showBarcodeDialog = false }) {
                        Text("Tutup", color = AlfaRed, fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    }
}
