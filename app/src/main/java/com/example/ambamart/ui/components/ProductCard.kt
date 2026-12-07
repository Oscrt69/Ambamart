package com.example.ambamart.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ambamart.data.model.*
import com.example.ambamart.ui.theme.*
import java.text.NumberFormat
import java.util.Locale

@Composable
fun ProductCard(
    product: Product,
    user: User?,
    cartQuantity: Int,
    onAddToCart: (Product) -> Unit,
    onUpdateQuantity: (Product, Int) -> Unit,
    tierConfigs: Map<MemberTier, TierConfig> = getDefaultTierConfigs(),
    modifier: Modifier = Modifier
) {
    val tier = user?.let { getMemberTier(it.points) }
    val tierDiscountRate = if (tier != null) calculateTierDiscountRate(tier, product.category, tierConfigs) else 0.0
    val memberDiscountAmount = (product.price * tierDiscountRate).toLong()
    val finalPrice = product.price - memberDiscountAmount
    val fmt = NumberFormat.getNumberInstance(Locale("id", "ID"))

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp)),
        colors = CardDefaults.cardColors(containerColor = CleanWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp)
        ) {
            // Top badges (Category & Promo)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Color(product.category.badgeColorHex).copy(alpha = 0.1f)
                ) {
                    Text(
                        text = product.category.displayName,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(product.category.badgeColorHex),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                if (product.isPromo || tierDiscountRate > 0.0) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = AlfaRed
                    ) {
                        val pct = if (tierDiscountRate > 0.0) (tierDiscountRate * 100).toInt() else 10
                        Text(
                            text = "-$pct%",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            color = CleanWhite,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Image Thumbnail Box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(SurfaceGray),
                contentAlignment = Alignment.Center
            ) {
                if (product.customBitmap != null) {
                    Image(
                        bitmap = product.customBitmap.asImageBitmap(),
                        contentDescription = product.name,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = product.dummyEmoji,
                        fontSize = 48.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Product Name
            Text(
                text = product.name,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                minLines = 2
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Strikethrough price if promo or member discount
            if (memberDiscountAmount > 0 || product.originalPrice != null) {
                val strikedPrice = product.originalPrice ?: product.price
                Text(
                    text = "Rp ${fmt.format(strikedPrice)}",
                    fontSize = 10.sp,
                    color = TextMuted,
                    textDecoration = TextDecoration.LineThrough
                )
            } else {
                Spacer(modifier = Modifier.height(14.dp))
            }

            // Final Price
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Rp ${fmt.format(finalPrice)}",
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp,
                    color = AlfaRed
                )
            }

            if (tier != null && tierDiscountRate > 0.0) {
                Text(
                    text = "★ Harga Khusus ${tier.title}",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AlfaYellowDark
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Add to Cart / Quantity controls
            if (cartQuantity == 0) {
                Button(
                    onClick = { onAddToCart(product) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AlfaRed),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text(
                        text = "+ Keranjang",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = CleanWhite
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, AlfaRed, RoundedCornerShape(8.dp))
                        .background(AlfaRedLight),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = { onUpdateQuantity(product, cartQuantity - 1) },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = "Kurang",
                            tint = AlfaRed,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Text(
                        text = "$cartQuantity",
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        color = AlfaRed
                    )

                    IconButton(
                        onClick = { onUpdateQuantity(product, cartQuantity + 1) },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Tambah",
                            tint = AlfaRed,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
