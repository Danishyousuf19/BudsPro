package com.personal.budspro.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.SpatialTracking
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Air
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.personal.budspro.R
import com.personal.budspro.service.BudsExtendedState
import com.personal.budspro.service.EarbudRfcommController
import com.personal.budspro.service.EqualizerPreset
import com.personal.budspro.service.TouchGestureAction

private enum class SelectedEarbudTab {
    LEFT, RIGHT
}

private data class ActiveGesturePickerTarget(
    val slotTitle: String,
    val isLeft: Boolean,
    val isDoubleTap: Boolean,
    val isTripleTap: Boolean,
    val isHold: Boolean,
    val currentAction: TouchGestureAction
)

private fun EqualizerPreset.icon(): ImageVector = when (this) {
    EqualizerPreset.RECOMMENDED -> Icons.Rounded.AutoAwesome
    else -> when (label.trim().lowercase()) {
        "clear vocals" -> Icons.Rounded.Mic
        "nature balance" -> Icons.Rounded.Balance
        "clear bass" -> Icons.Rounded.Speaker
        else -> Icons.Rounded.GraphicEq
    }
}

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
    var selectedEarbudTab by remember { mutableStateOf(SelectedEarbudTab.LEFT) }
    var activePickerTarget by remember { mutableStateOf<ActiveGesturePickerTarget?>(null) }

    LaunchedEffect(normalizedAddr, isConnected) {
        if (normalizedAddr.isNotBlank()) {
            val loaded = EarbudRfcommController.loadExtendedState(context, normalizedAddr)
            if (isConnected && !loaded.isSynced && !loaded.isSyncing) {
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

    // Only show & allow modifications once live earbud detection & sync is complete (matching Noise Control)
    val canModify = isConnected && extState.isSynced && !extState.isSyncing && normalizedAddr.isNotBlank()
    val shouldShowCard = isConnected && extState.isProtocolSupported && extState.isSynced

    LaunchedEffect(canModify) {
        if (!canModify) {
            activePickerTarget = null
        }
    }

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
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // CARD 3: AUDIO ENHANCEMENTS CARD
            val hasAnyToggle = extState.supportsLowLatency ||
                    extState.supportsVoiceEnhancer ||
                    extState.supportsWindNoise ||
                    extState.supports3dAudio ||
                    extState.supportsBassBoostFeature

            if (hasAnyToggle) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .spatialGlassCard(tokens = tokens, cornerRadius = 24.dp)
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                                        imageVector = Icons.Rounded.SpatialTracking,
                                        contentDescription = null,
                                        tint = if (tokens.isDark) tokens.accentEmeraldHighlight else tokens.accentEmerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Audio Enhancements",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.textPrimary
                                    )
                                    Text(
                                        text = "Hardware acoustic processing switches",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tokens.textSecondary
                                    )
                                }
                            }
                        }

                        if (extState.supportsLowLatency) {
                            StudioFeatureTile(
                                title = "Low Latency (Game Mode)",
                                subtitle = "Ultra-low latency for video & gaming sync",
                                icon = Icons.Rounded.Speed,
                                checked = extState.lowLatencyEnabled,
                                enabled = canModify,
                                tokens = tokens,
                                onCheckedChange = {
                                    EarbudRfcommController.setLowLatency(context, normalizedAddr, it)
                                }
                            )
                        }
                        if (extState.supportsWindNoise) {
                            StudioFeatureTile(
                                title = "Wind Noise Reduction",
                                subtitle = "Suppresses outdoor wind rush",
                                icon = Icons.Rounded.Air,
                                checked = extState.windNoiseReductionEnabled,
                                enabled = canModify,
                                tokens = tokens,
                                onCheckedChange = {
                                    EarbudRfcommController.setWindNoiseReduction(context, normalizedAddr, it)
                                }
                            )
                        }
                        if (extState.supportsVoiceEnhancer) {
                            StudioFeatureTile(
                                title = "Voice Enhancer",
                                subtitle = "Boosts vocal clarity for calls & speech",
                                icon = Icons.Rounded.Mic,
                                checked = extState.voiceEnhancerEnabled,
                                enabled = canModify,
                                tokens = tokens,
                                onCheckedChange = {
                                    EarbudRfcommController.setVoiceEnhancer(context, normalizedAddr, it)
                                }
                            )
                        }
                        if (extState.supports3dAudio) {
                            StudioFeatureTile(
                                title = "3D Spatial Audio",
                                subtitle = "Expands acoustic soundstage processing",
                                icon = Icons.Rounded.SurroundSound,
                                checked = extState.spatial3dAudioEnabled,
                                enabled = canModify,
                                tokens = tokens,
                                onCheckedChange = {
                                    EarbudRfcommController.set3dAudio(context, normalizedAddr, it)
                                }
                            )
                        }
                    }
                }
            }

            // CARD 4: EQUALIZER STUDIO CARD (2x2 Grid)
            if (extState.supportsEq) {
                val presetRows = EqualizerPreset.entries.chunked(2)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .spatialGlassCard(tokens = tokens, cornerRadius = 24.dp)
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                                        imageVector = Icons.Rounded.Equalizer,
                                        contentDescription = null,
                                        tint = if (tokens.isDark) tokens.accentEmeraldHighlight else tokens.accentEmerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Equalizer Studio",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.textPrimary
                                    )
                                    val activeLabel = extState.eqPresetLabel ?: EqualizerPreset.RECOMMENDED.label
                                    Text(
                                        text = "Active Profile: $activeLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tokens.textSecondary
                                    )
                                }
                            }
                        }

                        // 2x2 Tactile Mode Grid
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            presetRows.forEach { rowPresets ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowPresets.forEach { preset ->
                                        EqualizerModeTile(
                                            preset = preset,
                                            selected = extState.eqPreset == preset.id,
                                            enabled = canModify,
                                            tokens = tokens,
                                            onClick = {
                                                EarbudRfcommController.setEqPreset(
                                                    context,
                                                    normalizedAddr,
                                                    preset
                                                )
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (rowPresets.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // CARD 5: TOUCH GESTURE STUDIO CARD
            if (extState.supportsGestures) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .spatialGlassCard(tokens = tokens, cornerRadius = 24.dp)
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                                        imageVector = Icons.Rounded.TouchApp,
                                        contentDescription = null,
                                        tint = if (tokens.isDark) tokens.accentEmeraldHighlight else tokens.accentEmerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Touch Gesture Studio",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.textPrimary
                                    )
                                    Text(
                                        text = "Rebind earbud touch sensors",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tokens.textSecondary
                                    )
                                }
                            }
                        }

                        // Earbud Selector Switcher (Left vs Right, single mirrored + tilted drawable)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .spatialGlassCard(tokens = tokens, cornerRadius = 999.dp)
                                .padding(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val leftSelected = selectedEarbudTab == SelectedEarbudTab.LEFT
                            val rightSelected = selectedEarbudTab == SelectedEarbudTab.RIGHT
                            val pillShape = CircleShape

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .then(
                                        if (leftSelected) {
                                            Modifier.spatialGlassElevatedPill(
                                                tokens = tokens,
                                                shape = pillShape,
                                                cornerRadiusForSpecular = 20.dp
                                            )
                                        } else {
                                            Modifier.clip(pillShape)
                                        }
                                    )
                                    .spatialGlassClickable {
                                        selectedEarbudTab = SelectedEarbudTab.LEFT
                                    }
                                    .padding(vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_earbud_left),
                                    contentDescription = "Left Earbud",
                                    tint = if (leftSelected) {
                                        if (tokens.isDark) tokens.accentEmeraldHighlight else tokens.accentEmerald
                                    } else {
                                        tokens.textSecondary
                                    },
                                    modifier = Modifier
                                        .size(18.dp)
                                        .graphicsLayer {
                                            rotationZ = 12f
                                        }
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Left Earbud",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (leftSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (leftSelected) tokens.textPrimary else tokens.textSecondary
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .then(
                                        if (rightSelected) {
                                            Modifier.spatialGlassElevatedPill(
                                                tokens = tokens,
                                                shape = pillShape,
                                                cornerRadiusForSpecular = 20.dp
                                            )
                                        } else {
                                            Modifier.clip(pillShape)
                                        }
                                    )
                                    .spatialGlassClickable {
                                        selectedEarbudTab = SelectedEarbudTab.RIGHT
                                    }
                                    .padding(vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_earbud_left),
                                    contentDescription = "Right Earbud",
                                    tint = if (rightSelected) {
                                        if (tokens.isDark) tokens.accentEmeraldHighlight else tokens.accentEmerald
                                    } else {
                                        tokens.textSecondary
                                    },
                                    modifier = Modifier
                                        .size(18.dp)
                                        .graphicsLayer {
                                            scaleX = -1f
                                            rotationZ = -12f
                                        }
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Right Earbud",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (rightSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (rightSelected) tokens.textPrimary else tokens.textSecondary
                                )
                            }
                        }

                        // Gesture slots for active earbud tab
                        val g = extState.gestures
                        val isLeft = selectedEarbudTab == SelectedEarbudTab.LEFT

                        ModernGestureSlotTile(
                            triggerLabel = "Double Tap",
                            currentAction = if (isLeft) g.leftDoubleTap else g.rightDoubleTap,
                            tokens = tokens,
                            enabled = canModify,
                            onClick = {
                                activePickerTarget = ActiveGesturePickerTarget(
                                    slotTitle = if (isLeft) "Left Earbud • Double Tap" else "Right Earbud • Double Tap",
                                    isLeft = isLeft,
                                    isDoubleTap = true,
                                    isTripleTap = false,
                                    isHold = false,
                                    currentAction = if (isLeft) g.leftDoubleTap else g.rightDoubleTap
                                )
                            }
                        )

                        ModernGestureSlotTile(
                            triggerLabel = "Triple Tap",
                            currentAction = if (isLeft) g.leftTripleTap else g.rightTripleTap,
                            tokens = tokens,
                            enabled = canModify,
                            onClick = {
                                activePickerTarget = ActiveGesturePickerTarget(
                                    slotTitle = if (isLeft) "Left Earbud • Triple Tap" else "Right Earbud • Triple Tap",
                                    isLeft = isLeft,
                                    isDoubleTap = false,
                                    isTripleTap = true,
                                    isHold = false,
                                    currentAction = if (isLeft) g.leftTripleTap else g.rightTripleTap
                                )
                            }
                        )

                        ModernGestureSlotTile(
                            triggerLabel = "Touch & Hold",
                            currentAction = if (isLeft) g.leftLongPress else g.rightLongPress,
                            tokens = tokens,
                            enabled = canModify,
                            onClick = {
                                activePickerTarget = ActiveGesturePickerTarget(
                                    slotTitle = if (isLeft) "Left Earbud • Touch & Hold" else "Right Earbud • Touch & Hold",
                                    isLeft = isLeft,
                                    isDoubleTap = false,
                                    isTripleTap = false,
                                    isHold = true,
                                    currentAction = if (isLeft) g.leftLongPress else g.rightLongPress
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    // Modal Sheet Picker for Gesture Actions
    val activeTarget = activePickerTarget
    if (activeTarget != null) {
        GestureActionPickerModal(
            target = activeTarget,
            tokens = tokens,
            onSelectAction = { chosenAction ->
                val g = extState.gestures
                val nextConfig = when {
                    activeTarget.isLeft && activeTarget.isDoubleTap -> g.copy(leftDoubleTap = chosenAction)
                    activeTarget.isLeft && activeTarget.isTripleTap -> g.copy(leftTripleTap = chosenAction)
                    activeTarget.isLeft && activeTarget.isHold -> g.copy(leftLongPress = chosenAction)
                    !activeTarget.isLeft && activeTarget.isDoubleTap -> g.copy(rightDoubleTap = chosenAction)
                    !activeTarget.isLeft && activeTarget.isTripleTap -> g.copy(rightTripleTap = chosenAction)
                    else -> g.copy(rightLongPress = chosenAction)
                }
                EarbudRfcommController.setGestures(context, normalizedAddr, nextConfig)
                activePickerTarget = null
            },
            onDismiss = { activePickerTarget = null }
        )
    }
}

@Composable
private fun EqualizerModeTile(
    preset: EqualizerPreset,
    selected: Boolean,
    enabled: Boolean,
    tokens: SpatialGlassTokens,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tileShape = RoundedCornerShape(16.dp)
    val accentColor = if (tokens.isDark) tokens.accentEmeraldHighlight else tokens.accentEmerald

    val containerColor by animateColorAsState(
        targetValue = if (selected) tokens.accentEmeraldGlassFill else tokens.glassRecessedWell,
        animationSpec = tween(durationMillis = 180),
        label = "eq_tile_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) tokens.accentEmeraldGlassBorder else tokens.glassBorderOuter,
        animationSpec = tween(durationMillis = 180),
        label = "eq_tile_border"
    )
    val iconTint by animateColorAsState(
        targetValue = if (selected) accentColor else tokens.textSecondary,
        animationSpec = tween(durationMillis = 180),
        label = "eq_tile_icon"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) tokens.textPrimary else tokens.textSecondary,
        animationSpec = tween(durationMillis = 180),
        label = "eq_tile_text"
    )
    val iconWellColor by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.14f) else Color.Transparent,
        animationSpec = tween(durationMillis = 180),
        label = "eq_tile_icon_well"
    )

    Row(
        modifier = modifier
            .clip(tileShape)
            .background(containerColor)
            .border(1.dp, borderColor, tileShape)
            .spatialGlassClickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconWellColor)
        ) {
            Icon(
                imageVector = preset.icon(),
                contentDescription = preset.label,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
        }

        Text(
            text = preset.label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StudioFeatureTile(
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
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(tokens.glassRecessedWell)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) tokens.textPrimary else tokens.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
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
private fun ModernGestureSlotTile(
    triggerLabel: String,
    currentAction: TouchGestureAction,
    tokens: SpatialGlassTokens,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(tokens.glassRecessedWell)
            .border(1.dp, tokens.glassBorderOuter, RoundedCornerShape(16.dp))
            .spatialGlassClickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = triggerLabel,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = tokens.textPrimary
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(tokens.accentEmeraldGlassFill)
                    .border(1.dp, tokens.accentEmeraldGlassBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = currentAction.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (tokens.isDark) tokens.accentEmeraldHighlight else tokens.accentEmerald
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Choose Gesture Action",
                tint = tokens.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun GestureActionPickerModal(
    target: ActiveGesturePickerTarget,
    tokens: SpatialGlassTokens,
    onSelectAction: (TouchGestureAction) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .optionalBackdropBlur(16.dp)
                    .background(tokens.modalScrimColor)
                    .spatialGlassClickable(onClick = onDismiss)
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .spatialGlassCard(tokens = tokens, cornerRadius = 28.dp, isModal = true)
                    .padding(22.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Select Gesture Action",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = tokens.textPrimary
                            )
                            Text(
                                text = target.slotTitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.textSecondary
                            )
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(tokens.glassRecessedWell)
                                .spatialGlassClickable(onClick = onDismiss)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = tokens.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TouchGestureAction.entries.forEach { action ->
                            val isSelected = action == target.currentAction
                            val pillShape = RoundedCornerShape(16.dp)
                            val rowFill = if (isSelected) tokens.accentEmeraldGlassFill else tokens.glassRecessedWell
                            val rowBorder = if (isSelected) tokens.accentEmeraldGlassBorder else tokens.glassBorderOuter

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(pillShape)
                                    .background(rowFill)
                                    .border(1.dp, rowBorder, pillShape)
                                    .spatialGlassClickable {
                                        onSelectAction(action)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = action.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                    color = tokens.textPrimary
                                )

                                if (isSelected) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(tokens.accentEmeraldHighlight)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}