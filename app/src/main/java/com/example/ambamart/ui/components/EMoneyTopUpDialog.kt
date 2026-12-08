package com.example.ambamart.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ambamart.data.model.EMoneyType
import com.example.ambamart.data.repository.AmbamartRepository
import com.example.ambamart.ui.theme.*
import com.example.ambamart.utils.NfcHelper
import java.text.NumberFormat
import java.util.*

@Composable
fun EMoneyTopUpDialog(
    onDismiss: () -> Unit
) {
    val activeCard by AmbamartRepository.activeEMoneyCard.collectAsState()
    val currentUser by AmbamartRepository.currentUser.collectAsState()
    val fmt = NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID"))

    var message by remember { mutableStateOf<String?>(null) }
    var isSuccess by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Nfc, contentDescription = null, tint = AlfaRed)
                Spacer(modifier = Modifier.width(8.dp))
                Text("E-Money & NFC Top-Up", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextPrimary)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Card Display Box
                if (activeCard != null) {
                    val card = activeCard!!
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(AlfaRedDark)
                            .padding(16.dp)
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = card.cardType.displayName,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = CleanWhite
                                )
                                Icon(Icons.Default.Nfc, contentDescription = null, tint = CleanWhite, modifier = Modifier.size(20.dp))
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = card.cardNumber,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CleanWhite,
                                letterSpacing = 2.sp
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Column {
                                    Text("Saldo Kartu", fontSize = 10.sp, color = CleanWhite.copy(alpha = 0.7f))
                                    Text(
                                        text = "Rp ${fmt.format(card.balance)}",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Black,
                                        color = AlfaYellow
                                    )
                                }
                                Text(
                                    text = card.holderName,
                                    fontSize = 11.sp,
                                    color = CleanWhite.copy(alpha = 0.9f)
                                )
                            }
                        }
                    }
                }

                // NFC Tap Simulation / Scanner Button
                OutlinedButton(
                    onClick = {
                        val newCard = NfcHelper.generateSimulatedEMoneyCard(
                            listOf(EMoneyType.BCA_FLAZZ, EMoneyType.MANDIRI_EMONEY, EMoneyType.BRI_BRIZZI, EMoneyType.BNI_TAPCASH).random()
                        )
                        AmbamartRepository.setActiveEMoneyCard(newCard)
                        message = "Berhasil membaca kartu ${newCard.cardType.displayName} via NFC!"
                        isSuccess = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AlfaRed)
                ) {
                    Icon(Icons.Default.Nfc, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("📡 Simulasi Tap Kartu NFC Baru", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                HorizontalDivider(color = BorderGray, thickness = 1.dp)

                // Top Up Section
                Text(
                    text = "Top-Up Saldo E-Money (Sumber: Fake Money)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "Saldo Fake Money Anda: Rp ${fmt.format(currentUser?.fakeMoneyBalance ?: 0L)}",
                    fontSize = 11.sp,
                    color = TextSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(50_000L, 100_000L, 200_000L).forEach { amount ->
                        Button(
                            onClick = {
                                val res = AmbamartRepository.topUpEMoney(amount)
                                if (res.isSuccess) {
                                    isSuccess = true
                                    message = "Top-up Rp ${fmt.format(amount)} berhasil!"
                                } else {
                                    isSuccess = false
                                    message = res.exceptionOrNull()?.message ?: "Gagal top-up."
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AlfaRed),
                            contentPadding = PaddingValues(4.dp)
                        ) {
                            Text("+Rp ${amount / 1000}rb", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (message != null) {
                    Text(
                        text = message!!,
                        fontSize = 11.sp,
                        color = if (isSuccess) Color(0xFF059669) else AlfaRed,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup", color = AlfaRed, fontWeight = FontWeight.Bold)
            }
        }
    )
}
