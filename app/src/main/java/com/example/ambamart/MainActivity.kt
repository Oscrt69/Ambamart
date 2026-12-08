package com.example.ambamart

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.example.ambamart.data.model.EMoneyType
import com.example.ambamart.data.repository.AmbamartRepository
import com.example.ambamart.ui.AmbamartApp
import com.example.ambamart.ui.theme.AmbamartTheme
import com.example.ambamart.ui.theme.SurfaceGray
import com.example.ambamart.utils.NfcHelper

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AmbamartTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = SurfaceGray
                ) {
                    AmbamartApp()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        NfcHelper.enableForegroundDispatch(this)
    }

    override fun onPause() {
        super.onPause()
        NfcHelper.disableForegroundDispatch(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val tagId = NfcHelper.extractTagId(intent)
        if (tagId != null) {
            val card = NfcHelper.generateSimulatedEMoneyCard(EMoneyType.BCA_FLAZZ)
            val scannedCard = card.copy(
                cardNumber = "NFC Tag: ...${tagId.takeLast(8)}"
            )
            AmbamartRepository.setActiveEMoneyCard(scannedCard)
        }
    }
}
