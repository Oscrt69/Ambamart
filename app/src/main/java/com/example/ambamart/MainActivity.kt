package com.example.ambamart

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.example.ambamart.ui.AmbamartApp
import com.example.ambamart.ui.theme.AmbamartTheme
import com.example.ambamart.ui.theme.SurfaceGray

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
}
