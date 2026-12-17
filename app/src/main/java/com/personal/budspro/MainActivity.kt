package com.personal.budspro

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.personal.budspro.ui.MainScreen
import com.personal.budspro.ui.theme.EarbudsPopupTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EarbudsPopupTheme {
                MainScreen()
            }
        }
    }
}