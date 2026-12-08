package com.example.ambamart.ui.components

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ambamart.data.repository.AmbamartRepository
import com.example.ambamart.ui.theme.*
import com.example.ambamart.utils.NfcHelper
import java.text.NumberFormat
import java.util.*

@Composable
fun NfcTapPaymentDialog(
    amount: Long,
    onSuccess: () -> Unit,
    onDismiss: () -> Unit
) {
    val activeCard by AmbamartRepository.activeEMoneyCard.collectAsState()
    val fmt = NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID"))

    var statusMessage by remember { mutableStateOf("Menunggu Tap Kartu E-Money / Flazz...") }
    var isSuccess by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Nfc, contentDescription = null, tint = AlfaRed, modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("NFC Tap Payment Kasir", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextPrimary)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Total Tagihan:",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
                Text(
                    text = "Rp ${fmt.format(amount)}",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    color = AlfaRed
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSuccess) Color(0xFFD1FAE5) else AlfaRedLight)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (isSuccess) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF059669), modifier = Modifier.size(40.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Pembayaran NFC Berhasil!", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF065F46))
                        } else {
                            Text("📡", fontSize = 36.sp)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = statusMessage,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = AlfaRedDark,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tempelkan kartu e-Money/Flazz di belakang HP Anda",
                                fontSize = 10.sp,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                if (activeCard != null) {
                    Text(
                        text = "Kartu Terhubung: ${activeCard!!.cardType.displayName} (${activeCard!!.cardNumber})\nSaldo: Rp ${fmt.format(activeCard!!.balance)}",
                        fontSize = 11.sp,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }

                // Simulation / Manual Tap Button for Demo
                if (!isSuccess) {
                    Button(
                        onClick = {
                            val card = activeCard ?: NfcHelper.generateSimulatedEMoneyCard()
                            if (card.balance < amount) {
                                statusMessage = "Saldo kartu tidak cukup (Rp ${fmt.format(card.balance)})! Top-up dulu."
                            } else {
                                isSuccess = true
                                statusMessage = "Pembayaran sukses via NFC!"
                                Handler(Looper.getMainLooper()).postDelayed({
                                    onSuccess()
                                }, 1200)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AlfaRed),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Nfc, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("📡 Simulasi Tap Kartu NFC Sekarang", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = TextSecondary, fontWeight = FontWeight.Bold)
            }
        }
    )
}
