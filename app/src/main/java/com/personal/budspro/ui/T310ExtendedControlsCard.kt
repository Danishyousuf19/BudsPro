package com.personal.budspro.ui

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.budspro.service.BudsExtendedState
import com.personal.budspro.service.EarbudGestureConfig
import com.personal.budspro.service.EarbudRfcommController
import com.personal.budspro.service.EqualizerPreset
import com.personal.budspro.service.TouchGestureAction

@Composable
fun T310ExtendedControlsCard(
    deviceAddress: String,
    isConnected: Boolean,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tokens = rememberSpatialGlassTokens(isDark)
    val allStatesMap by EarbudRfcommController.extendedStates.collectAsState()

    val normalizedAddr = deviceAddress.trim().uppercase()

    LaunchedEffect(normalizedAddr, isConnected) {
        if (normalizedAddr.isNotBlank()) {
            EarbudRfcommController.loadExtendedState(context, normalizedAddr)
            if (isConnected) {
                EarbudRfcommController.syncExtendedFeatures(context, normalizedAddr)
            }
        }
    }

    val extState = remember(normalizedAddr, allStatesMap) {
        if (normalizedAddr.isNotBlank()) {
            allStatesMap[normalizedAddr] ?: EarbudRfcommController.extendedStateFor(normalizedAddr)
        } else {
            BudsExtendedState()
        }
    }

    val hasAnyDetectedControl = extState.supportsLowLatency ||
            extState.supportsVoiceEnhancer ||
            extState.supportsWindNoise ||
            extState.supports3dAudio ||
            extState.supportsBassBoostFeature ||
            extState.supportsEq ||
            extState.supportsGestures ||
            extState.isProtocolSupported

    val shouldShowCard = isConnected && hasAnyDetectedControl

    AnimatedVisibility(
        visible = shouldShowCard,
        enter = expandVertically(
            expandFrom = Alignment.Top,
            animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
        ) + fadeIn(animationSpec = tween(durationMillis = 200)),
        exit = shrinkVertically(
            shrinkTowards = Alignment.Top,
            animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
        ) + fadeOut(animationSpec = tween(durationMillis = 150)),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .spatialGlassCard(tokens = tokens, cornerRadius = 24.dp)
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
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
                                .size(36.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(tokens.glassRecessedWell)
                                .border(1.dp, tokens.glassBorderOuter, RoundedCornerShape(11.dp))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = tokens.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Sound & Touch Studio",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = tokens.textPrimary
                            )
                            val subtitleParts = buildList {
                                if (extState.supportsDualConnection) {
                                    val dualLabel = when (extState.dualConnectionEnabled) {
                                        true -> "Dual Conn: ON"
                                        false -> "Dual Conn: OFF"
                                        null -> "Dual Conn: --"
                                    }
                                    add(dualLabel)
                                }
                                if (extState.lastAckStatus.isNotBlank()) {
                                    add(extState.lastAckStatus)
                                }
                            }
                            Text(
                                text = subtitleParts.joinToString(" • ").ifBlank { "Device features synced" },
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .spatialGlassElevatedPill(
                                tokens = tokens,
                                shape = CircleShape,
                                cornerRadiusForSpecular = 17.dp
                            )
                            .spatialGlassClickable(enabled = normalizedAddr.isNotBlank()) {
                                EarbudRfcommController.syncExtendedFeatures(context, normalizedAddr)
                            }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Sync Earbud Settings",
                            tint = tokens.textPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                val hasAnyToggle = extState.supportsLowLatency ||
                        extState.supportsVoiceEnhancer ||
                        extState.supportsWindNoise ||
                        extState.supports3dAudio ||
                        extState.supportsBassBoostFeature

                if (hasAnyToggle) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (extState.supportsLowLatency) {
                            FeatureToggleRow(
                                title = "Low Latency Mode",
                                subtitle = "Lower audio delay for gaming & video",
                                icon = Icons.Rounded.Speed,
                                checked = extState.lowLatencyEnabled,
                                enabled = normalizedAddr.isNotBlank(),
                                tokens = tokens,
                                onCheckedChange = {
                                    EarbudRfcommController.setLowLatency(context, normalizedAddr, it)
                                }
                            )
                        }
                        if (extState.supportsVoiceEnhancer) {
                            FeatureToggleRow(
                                title = "Voice Enhancer",
                                subtitle = "Boost vocal clarity & call speech",
                                icon = Icons.Rounded.GraphicEq,
                                checked = extState.voiceEnhancerEnabled,
                                enabled = normalizedAddr.isNotBlank(),
                                tokens = tokens,
                                onCheckedChange = {
                                    EarbudRfcommController.setVoiceEnhancer(context, normalizedAddr, it)
                                }
                            )
                        }
                        if (extState.supportsWindNoise) {
                            FeatureToggleRow(
                                title = "Wind Noise Reduction",
                                subtitle = "Cut wind rush during outdoor use",
                                icon = Icons.Rounded.SurroundSound,
                                checked = extState.windNoiseReductionEnabled,
                                enabled = normalizedAddr.isNotBlank(),
                                tokens = tokens,
                                onCheckedChange = {
                                    EarbudRfcommController.setWindNoiseReduction(context, normalizedAddr, it)
                                }
                            )
                        }
                        if (extState.supports3dAudio) {
                            FeatureToggleRow(
                                title = "3D Audio",
                                subtitle = "Spatial soundstage processing",
                                icon = Icons.Rounded.SurroundSound,
                                checked = extState.spatial3dAudioEnabled,
                                enabled = normalizedAddr.isNotBlank(),
                                tokens = tokens,
                                onCheckedChange = {
                                    EarbudRfcommController.set3dAudio(context, normalizedAddr, it)
                                }
                            )
                        }
                        if (extState.supportsBassBoostFeature) {
                            FeatureToggleRow(
                                title = "Bass Boost Switch",
                                subtitle = "Hardware bass enhancement flag",
                                icon = Icons.Rounded.GraphicEq,
                                checked = extState.bassBoostFeatureEnabled,
                                enabled = normalizedAddr.isNotBlank(),
                                tokens = tokens,
                                onCheckedChange = {
                                    EarbudRfcommController.setBassBoostFeature(context, normalizedAddr, it)
                                }
                            )
                        }
                    }
                }

                if (extState.supportsEq) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Equalizer Preset",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = tokens.textPrimary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EqualizerPreset.entries.forEach { preset ->
                                val selected = extState.eqPreset == preset.id
                                val chipShape = RoundedCornerShape(14.dp)
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .clip(chipShape)
                                        .background(
                                            if (selected) tokens.accentEmeraldGlassFill
                                            else tokens.glassRecessedWell
                                        )
                                        .border(
                                            1.dp,
                                            if (selected) tokens.accentEmeraldGlassBorder else tokens.glassBorderOuter,
                                            chipShape
                                        )
                                        .spatialGlassClickable(enabled = normalizedAddr.isNotBlank()) {
                                            EarbudRfcommController.setEqPreset(context, normalizedAddr, preset)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) {
                                            if (tokens.isDark) tokens.accentEmeraldHighlight else tokens.accentEmerald
                                        } else {
                                            tokens.textSecondary
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                if (extState.supportsGestures) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TouchApp,
                                contentDescription = null,
                                tint = tokens.textPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Touch Gestures",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = tokens.textPrimary
                            )
                        }

                        val g = extState.gestures
                        GestureSlotSelector(
                            slotTitle = "Left Double Tap",
                            current = g.leftDoubleTap,
                            tokens = tokens,
                            enabled = normalizedAddr.isNotBlank()
                        ) { action ->
                            updateGesture(context, normalizedAddr, g) { it.copy(leftDoubleTap = action) }
                        }
                        GestureSlotSelector(
                            slotTitle = "Left Triple Tap",
                            current = g.leftTripleTap,
                            tokens = tokens,
                            enabled = normalizedAddr.isNotBlank()
                        ) { action ->
                            updateGesture(context, normalizedAddr, g) { it.copy(leftTripleTap = action) }
                        }
                        GestureSlotSelector(
                            slotTitle = "Left Hold",
                            current = g.leftLongPress,
                            tokens = tokens,
                            enabled = normalizedAddr.isNotBlank()
                        ) { action ->
                            updateGesture(context, normalizedAddr, g) { it.copy(leftLongPress = action) }
                        }
                        GestureSlotSelector(
                            slotTitle = "Right Double Tap",
                            current = g.rightDoubleTap,
                            tokens = tokens,
                            enabled = normalizedAddr.isNotBlank()
                        ) { action ->
                            updateGesture(context, normalizedAddr, g) { it.copy(rightDoubleTap = action) }
                        }
                        GestureSlotSelector(
                            slotTitle = "Right Triple Tap",
                            current = g.rightTripleTap,
                            tokens = tokens,
                            enabled = normalizedAddr.isNotBlank()
                        ) { action ->
                            updateGesture(context, normalizedAddr, g) { it.copy(rightTripleTap = action) }
                        }
                        GestureSlotSelector(
                            slotTitle = "Right Hold",
                            current = g.rightLongPress,
                            tokens = tokens,
                            enabled = normalizedAddr.isNotBlank()
                        ) { action ->
                            updateGesture(context, normalizedAddr, g) { it.copy(rightLongPress = action) }
                        }
                    }
                }
            }
        }
    }
}

private fun updateGesture(
    context: Context,
    address: String,
    current: EarbudGestureConfig,
    transform: (EarbudGestureConfig) -> EarbudGestureConfig
) {
    EarbudRfcommController.setGestures(context, address, transform(current))
}

@Composable
private fun FeatureToggleRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    enabled: Boolean,
    tokens: SpatialGlassTokens,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(tokens.glassRecessedWell)
            .border(1.dp, tokens.glassBorderOuter, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) tokens.accentEmeraldHighlight else tokens.textSecondary,
            modifier = Modifier.size(18.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = tokens.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textSecondary
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = tokens.accentEmerald,
                uncheckedThumbColor = tokens.textSecondary,
                uncheckedTrackColor = tokens.glassCardBase
            )
        )
    }
}

@Composable
private fun GestureSlotSelector(
    slotTitle: String,
    current: TouchGestureAction,
    tokens: SpatialGlassTokens,
    enabled: Boolean,
    onSelect: (TouchGestureAction) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(tokens.glassRecessedWell)
            .border(1.dp, tokens.glassBorderOuter, RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = slotTitle,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = tokens.textPrimary
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TouchGestureAction.entries.forEach { action ->
                val selected = action == current
                val pillShape = RoundedCornerShape(10.dp)
                Box(
                    modifier = Modifier
                        .clip(pillShape)
                        .background(
                            if (selected) tokens.accentEmeraldGlassFill else Color.Transparent
                        )
                        .border(
                            1.dp,
                            if (selected) tokens.accentEmeraldGlassBorder else tokens.glassBorderOuter,
                            pillShape
                        )
                        .spatialGlassClickable(enabled = enabled) { onSelect(action) }
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = action.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) {
                            if (tokens.isDark) tokens.accentEmeraldHighlight else tokens.accentEmerald
                        } else {
                            tokens.textSecondary
                        }
                    )
                }
            }
        }
    }
}