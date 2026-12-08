package com.example.ambamart.utils

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.nfc.NfcAdapter
import android.nfc.Tag
import com.example.ambamart.data.model.EMoneyCard
import com.example.ambamart.data.model.EMoneyType

object NfcHelper {

    fun isNfcSupported(context: Context): Boolean {
        val adapter = NfcAdapter.getDefaultAdapter(context)
        return adapter != null
    }

    fun isNfcEnabled(context: Context): Boolean {
        val adapter = NfcAdapter.getDefaultAdapter(context)
        return adapter != null && adapter.isEnabled
    }

    fun enableForegroundDispatch(activity: Activity) {
        val nfcAdapter = NfcAdapter.getDefaultAdapter(activity) ?: return
        if (!nfcAdapter.isEnabled) return

        val intent = Intent(activity, activity.javaClass).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val pendingIntent = PendingIntent.getActivity(
            activity, 0, intent,
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val intentFilter = IntentFilter(NfcAdapter.ACTION_TAG_DISCOVERED)
        nfcAdapter.enableForegroundDispatch(activity, pendingIntent, arrayOf(intentFilter), null)
    }

    fun disableForegroundDispatch(activity: Activity) {
        val nfcAdapter = NfcAdapter.getDefaultAdapter(activity) ?: return
        nfcAdapter.disableForegroundDispatch(activity)
    }

    fun extractTagId(intent: Intent): String? {
        val tag = intent.getParcelableExtra<Tag>(NfcAdapter.EXTRA_TAG) ?: return null
        val idBytes = tag.id ?: return null
        return idBytes.joinToString("") { String.format("%02X", it) }
    }

    fun generateSimulatedEMoneyCard(type: EMoneyType = EMoneyType.BCA_FLAZZ): EMoneyCard {
        val randomSuffix = (1000..9999).random()
        val prefix = when (type) {
            EMoneyType.BCA_FLAZZ -> "6019"
            EMoneyType.MANDIRI_EMONEY -> "6032"
            EMoneyType.BRI_BRIZZI -> "6013"
            EMoneyType.BNI_TAPCASH -> "7546"
        }
        val cardNumber = "$prefix 8820 $randomSuffix 1982"
        return EMoneyCard(
            id = "card_$randomSuffix",
            cardType = type,
            cardNumber = cardNumber,
            balance = listOf(50_000L, 100_000L, 150_000L, 250_000L).random(),
            holderName = "Member Ambamart"
        )
    }
}
