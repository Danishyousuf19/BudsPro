package com.personal.budspro.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Obsidian Slate (Dark) — Extracted OriginOS 6 & 7 Palette
private val ObsidianSlateDarkColorScheme = darkColorScheme(
    primary = Color(0xFF3B8DFF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF141A24),
    onPrimaryContainer = Color(0xFF72B6FF),
    secondary = Color(0xFF55D0FF),
    onSecondary = Color(0xFF05070B),
    secondaryContainer = Color(0xFF181E2A),
    onSecondaryContainer = Color(0xFFDCE6F7),
    tertiary = Color(0xFF1FD896),
    onTertiary = Color(0xFF05070B),
    background = Color(0xFF05070B),
    onBackground = Color(0xFFF4F7FC),
    surface = Color(0xFF05070B),
    onSurface = Color(0xFFF4F7FC),
    surfaceVariant = Color(0xFF141A24),
    onSurfaceVariant = Color(0xB8DAE4F4),
    surfaceContainerLowest = Color(0xFF05070B),
    surfaceContainerLow = Color(0xFF0C1119),
    surfaceContainer = Color(0xFF121822),
    surfaceContainerHigh = Color(0xFF181E2A),
    surfaceContainerHighest = Color(0xFF202838),
    outline = Color(0x28FFFFFF),
    outlineVariant = Color(0x18FFFFFF),
    error = Color(0xFFFF4D61),
    onError = Color(0xFFFFFFFF)
)

// Glacial Pearl (Light) — Extracted OriginOS 6 & 7 Palette
private val GlacialPearlLightColorScheme = lightColorScheme(
    primary = Color(0xFF1A75FF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE2ECF9),
    onPrimaryContainer = Color(0xFF0F5CD6),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF0D1726),
    secondaryContainer = Color(0xFFEAF1FB),
    onSecondaryContainer = Color(0xFF182A44),
    tertiary = Color(0xFF0D9666),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFEEF3FA),
    onBackground = Color(0xFF0D1726),
    surface = Color(0xFFEEF3FA),
    onSurface = Color(0xFF0D1726),
    surfaceVariant = Color(0xFFE4ECF7),
    onSurfaceVariant = Color(0xAD182A44),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FBFF),
    surfaceContainer = Color(0xFFEEF3FA),
    surfaceContainerHigh = Color(0xFFE5EDF8),
    surfaceContainerHighest = Color(0xFFDCE6F4),
    outline = Color(0xB3FFFFFF),
    outlineVariant = Color(0x18122A4E),
    error = Color(0xFFFF4D61),
    onError = Color(0xFFFFFFFF)
)

@Composable
fun EarbudsPopupTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) ObsidianSlateDarkColorScheme else GlacialPearlLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
