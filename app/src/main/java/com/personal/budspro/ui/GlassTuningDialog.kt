package com.personal.budspro.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.budspro.data.AppThemeMode
import com.personal.budspro.data.GlassMaterialPreset
import com.personal.budspro.data.GlassTuningConfig
import kotlin.math.roundToInt

/**
 * Custom Glass & Alignment Tuning Studio.
 * Lets the user experiment live with OriginOS 6/7 blur, transparency, borders, corner radii,
 * padding, spacing, ambient orbs, and toast style—and copy the exact values to paste back later.
 */
@Composable
fun GlassTuningModalContent(
    tuning: GlassTuningConfig,
    tokens: SpatialGlassTokens,
    onUpdate: (GlassTuningConfig) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val toastState = LocalGlassToast.current
    val isDark = tokens.isDark
    val osWindowBlurEnabled = remember(context) { isSystemCrossWindowBlurEnabled(context) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 640.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(tokens.accentTint)
                        .border(1.dp, tokens.accentBorder, RoundedCornerShape(13.dp))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = tokens.accentText,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column {
                    Text(
                        text = "Glass & Motion Studio",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = "Live overrides • copy values anytime",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary
                    )
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(tokens.nestedBg)
                    .border(1.dp, tokens.glassBorderOuter, CircleShape)
                    .spatialGlassClickable(onClick = onDismiss)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = tokens.textPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        // Scrollable controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Diagnostics banner for iQOO / OEM cross-window blur
            val blurStatusText = when {
                Build.VERSION.SDK_INT < Build.VERSION_CODES.S ->
                    "In-app blur fallback active (Android < 12)"
                osWindowBlurEnabled ->
                    "In-app GPU blur active • OS window blur enabled"
                else ->
                    "In-app GPU blur active • OS window blur disabled by ROM (popup uses translucent liquid glass)"
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .originNestedSurface(tokens = tokens, cornerRadius = 14.dp)
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Text(
                    text = blurStatusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary
                )
            }

            // 1. Theme Override (applies to app + dialogs + overlay popup)
            StudioSectionLabel(title = "Theme Polarity Override", tokens = tokens)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(tokens.trackBg)
                    .border(1.dp, tokens.trackBorder, CircleShape)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AppThemeMode.entries.forEach { mode ->
                    val selected = tuning.themeMode == mode
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .then(
                                if (selected) {
                                    Modifier.spatialGlassElevatedPill(
                                        tokens = tokens,
                                        shape = CircleShape,
                                        cornerRadiusForSpecular = 20.dp
                                    )
                                } else Modifier.clip(CircleShape)
                            )
                            .spatialGlassClickable { onUpdate(tuning.copy(themeMode = mode)) }
                            .padding(vertical = 8.dp)
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (selected) Color.White else tokens.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 2. Material Preset (Realistic default)
            StudioSectionLabel(title = "Glass Material Preset", tokens = tokens)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(tokens.trackBg)
                    .border(1.dp, tokens.trackBorder, RoundedCornerShape(18.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                GlassMaterialPreset.entries.forEach { preset ->
                    val selected = tuning.materialPreset == preset
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) tokens.accentTint else Color.Transparent)
                            .border(
                                width = 1.dp,
                                color = if (selected) tokens.accentBorder else Color.Transparent,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .spatialGlassClickable { onUpdate(tuning.withPresetDefaults(preset)) }
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = if (selected) tokens.accentText else tokens.textPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = preset.subtitle,
                            fontSize = 10.sp,
                            color = tokens.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 3. Blur & Translucency Sliders
            StudioSectionLabel(title = "Blur & Transparency", tokens = tokens)
            StudioSwitchRow(
                title = "Real-Time GPU Blur",
                subtitle = "Samples orbs & content directly (bypasses OEM block)",
                checked = tuning.enableRealTimeBlur,
                tokens = tokens,
                onCheckedChange = { onUpdate(tuning.copy(enableRealTimeBlur = it)) }
            )
            OriginCapsuleSlider(
                label = "Blur Radius",
                valueText = "${tuning.blurRadiusDp.roundToInt()} dp",
                value = tuning.blurRadiusDp,
                range = 0f..40f,
                tokens = tokens,
                onValueChange = { onUpdate(tuning.copy(blurRadiusDp = it)) }
            )
            OriginCapsuleSlider(
                label = "Glass Saturation",
                valueText = "${(tuning.saturation * 100).roundToInt()}%",
                value = tuning.saturation,
                range = 1.0f..2.5f,
                tokens = tokens,
                onValueChange = { onUpdate(tuning.copy(saturation = it)) }
            )
            val activeCardOpacity = tuning.resolvedCardOpacity(isDark)
            OriginCapsuleSlider(
                label = "Card Opacity",
                valueText = "${(activeCardOpacity * 100).roundToInt()}%",
                value = activeCardOpacity,
                range = 0.15f..0.96f,
                tokens = tokens,
                onValueChange = { onUpdate(tuning.copy(cardOpacityOverride = it)) }
            )
            val activeModalOpacity = tuning.resolvedModalOpacity(isDark)
            OriginCapsuleSlider(
                label = "Modal Opacity",
                valueText = "${(activeModalOpacity * 100).roundToInt()}%",
                value = activeModalOpacity,
                range = 0.25f..0.98f,
                tokens = tokens,
                onValueChange = { onUpdate(tuning.copy(modalOpacityOverride = it)) }
            )
            val activePopupOpacity = tuning.resolvedPopupOpacity(isDark)
            OriginCapsuleSlider(
                label = "Overlay Popup Opacity",
                valueText = "${(activePopupOpacity * 100).roundToInt()}%",
                value = activePopupOpacity,
                range = 0.25f..0.98f,
                tokens = tokens,
                onValueChange = { onUpdate(tuning.copy(popupOpacityOverride = it)) }
            )
            val activeBorderAlpha = tuning.resolvedBorderAlpha(isDark)
            OriginCapsuleSlider(
                label = "Border Visibility",
                valueText = "${(activeBorderAlpha * 100).roundToInt()}%",
                value = activeBorderAlpha,
                range = 0.0f..1.0f,
                tokens = tokens,
                onValueChange = { onUpdate(tuning.copy(borderAlphaOverride = it)) }
            )
            val activeSpecAlpha = tuning.resolvedSpecularAlpha(isDark)
            OriginCapsuleSlider(
                label = "Specular Top Highlight",
                valueText = "${(activeSpecAlpha * 100).roundToInt()}%",
                value = activeSpecAlpha,
                range = 0.0f..1.0f,
                tokens = tokens,
                onValueChange = { onUpdate(tuning.copy(specularAlphaOverride = it)) }
            )

            // 4. Card Geometry & Alignment Overrides
            StudioSectionLabel(title = "Card Alignment & Radii", tokens = tokens)
            OriginCapsuleSlider(
                label = "Card Corner Radius",
                valueText = "${tuning.cardCornerRadiusDp.roundToInt()} dp",
                value = tuning.cardCornerRadiusDp,
                range = 12f..36f,
                tokens = tokens,
                onValueChange = { onUpdate(tuning.copy(cardCornerRadiusDp = it)) }
            )
            OriginCapsuleSlider(
                label = "Nested Row Radius",
                valueText = "${tuning.nestedCornerRadiusDp.roundToInt()} dp",
                value = tuning.nestedCornerRadiusDp,
                range = 8f..28f,
                tokens = tokens,
                onValueChange = { onUpdate(tuning.copy(nestedCornerRadiusDp = it)) }
            )
            OriginCapsuleSlider(
                label = "Card Inner Padding",
                valueText = "${tuning.cardPaddingDp.roundToInt()} dp",
                value = tuning.cardPaddingDp,
                range = 10f..26f,
                tokens = tokens,
                onValueChange = { onUpdate(tuning.copy(cardPaddingDp = it)) }
            )
            OriginCapsuleSlider(
                label = "Card Gap / Spacing",
                valueText = "${tuning.cardSpacingDp.roundToInt()} dp",
                value = tuning.cardSpacingDp,
                range = 6f..24f,
                tokens = tokens,
                onValueChange = { onUpdate(tuning.copy(cardSpacingDp = it)) }
            )

            // 5. Ambient Orbs
            StudioSectionLabel(title = "Ambient Background Orbs", tokens = tokens)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(tokens.trackBg)
                    .border(1.dp, tokens.trackBorder, CircleShape)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(0 to "Off", 2 to "2 Essential", 4 to "4 Full").forEach { (count, label) ->
                    val selected = tuning.orbCount == count
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(if (selected) tokens.accentTint else Color.Transparent)
                            .border(
                                width = 1.dp,
                                color = if (selected) tokens.accentBorder else Color.Transparent,
                                shape = CircleShape
                            )
                            .spatialGlassClickable { onUpdate(tuning.copy(orbCount = count)) }
                            .padding(vertical = 8.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (selected) tokens.accentText else tokens.textSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
            OriginCapsuleSlider(
                label = "Orb Intensity",
                valueText = "${(tuning.orbIntensity * 100).roundToInt()}%",
                value = tuning.orbIntensity,
                range = 0.0f..1.8f,
                tokens = tokens,
                onValueChange = { onUpdate(tuning.copy(orbIntensity = it)) }
            )
            StudioSwitchRow(
                title = "Ambient Orb Drift",
                subtitle = "Slow floating light pool motion (18s–24s)",
                checked = tuning.orbDriftEnabled,
                tokens = tokens,
                onCheckedChange = { onUpdate(tuning.copy(orbDriftEnabled = it)) }
            )

            // 6. Toast preference
            StudioSectionLabel(title = "Notifications", tokens = tokens)
            StudioSwitchRow(
                title = "In-App Glass Toast Pill",
                subtitle = "Bouncy OriginOS capsule instead of system toast",
                checked = tuning.useGlassToast,
                tokens = tokens,
                onCheckedChange = { onUpdate(tuning.copy(useGlassToast = it)) }
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .originNestedSurface(tokens = tokens, cornerRadius = 14.dp)
                    .spatialGlassClickable {
                        showAppToast(
                            context = context,
                            toastState = toastState,
                            useGlassToast = tuning.useGlassToast,
                            message = "BudsPro Glass Toast • ${tuning.materialPreset.label} (${tuning.blurRadiusDp.roundToInt()}dp blur)"
                        )
                    }
                    .padding(vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = tokens.accentText,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Test Toast Preview",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.textPrimary
                    )
                }
            }
        }

        // Action Buttons: Copy Values (Primary Gradient) + Reset Realistic (Secondary)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(tokens.nestedBg)
                    .border(1.dp, tokens.nestedBorder, RoundedCornerShape(16.dp))
                    .spatialGlassClickable {
                        onReset()
                        showAppToast(
                            context = context,
                            toastState = toastState,
                            useGlassToast = tuning.useGlassToast,
                            message = "Reset to Realistic defaults"
                        )
                    }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.textPrimary
                    )
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1.3f)
                    .height(46.dp)
                    .spatialGlassElevatedPill(
                        tokens = tokens,
                        shape = RoundedCornerShape(16.dp),
                        cornerRadiusForSpecular = 16.dp
                    )
                    .spatialGlassClickable {
                        val exported = tuning.toExportText()
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("BudsPro Glass Values", exported))
                        showAppToast(
                            context = context,
                            toastState = toastState,
                            useGlassToast = tuning.useGlassToast,
                            message = "Copied glass values to clipboard"
                        )
                    }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Copy Values",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioSectionLabel(title: String, tokens: SpatialGlassTokens) {
    Text(
        text = title.uppercase(),
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        color = tokens.textMuted,
        modifier = Modifier.padding(top = 4.dp, start = 2.dp)
    )
}

@Composable
private fun StudioSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    tokens: SpatialGlassTokens,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .originNestedSurface(tokens = tokens, cornerRadius = 16.dp)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = tokens.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textSecondary
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        OriginGlassSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            tokens = tokens
        )
    }
}
