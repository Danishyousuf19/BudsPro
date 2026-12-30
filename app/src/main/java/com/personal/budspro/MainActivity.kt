package com.personal.budspro

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.personal.budspro.data.PopupSettingsRepository
import com.personal.budspro.ui.LocalGlassTuning
import com.personal.budspro.ui.MainScreen
import com.personal.budspro.ui.theme.EarbudsPopupTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PopupSettingsRepository.ensureInitialized(this)
        enableEdgeToEdge()
        setContent {
            val glassTuning by PopupSettingsRepository.glassConfigFlow.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val isDark = glassTuning.themeMode.resolveDark(systemDark)

            LaunchedEffect(isDark) {
                val barStyle = if (isDark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }

            CompositionLocalProvider(LocalGlassTuning provides glassTuning) {
                EarbudsPopupTheme(darkTheme = isDark) {
                    MainScreen()
                }
            }
        }
    }
}
