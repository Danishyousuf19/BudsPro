package com.personal.budspro.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.SpatialTracking
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.SpeakerGroup
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.personal.budspro.R
import com.personal.budspro.service.BudsExtendedState
import com.personal.budspro.service.ConnectedHostDevice
import com.personal.budspro.service.EarbudRfcommController
import com.personal.budspro.service.EqualizerPreset
import com.personal.budspro.service.HoldCycleMode
import com.personal.budspro.service.TouchGestureAction
import com.personal.budspro.service.TouchGestureSlot

private val ControlColorAnimSpec = tween<Color>(
    durationMillis = 180,
    easing = FastOutSlowInEasing
)
private val SoftSizeSpring = spring(
    dampingRatio = 0.90f,
    stiffness = 400f,
    visibilityThreshold = IntSize.VisibilityThreshold
)
private val FastCollapseTween = tween<IntSize>(
    durationMillis = 160,
    easing = FastOutLinearInEasing
)
private val TabSwitchScaleSpring = spring<Float>(
    dampingRatio = 0.90f,
    stiffness = 600f
)
private val TabSwitchSlideSpring = spring(
    dampingRatio = 0.90f,
    stiffness = 600f,
    visibilityThreshold = IntOffset.VisibilityThreshold
)

private enum class SelectedEarbudTab {
    LEFT, RIGHT
}

private data class ActiveGesturePickerTarget(
    val slotTitle: String,
    val isLeft: Boolean,
    val slot: TouchGestureSlot
)

private fun EqualizerPreset.icon(): ImageVector = when (this) {
    EqualizerPreset.RECOMMENDED -> Icons.Rounded.AutoAwesome
    else -> when (label.trim().lowercase()) {
        "clear vocals" -> Icons.Rounded.RecordVoiceOver
        "bass boost" -> Icons.Rounded.SpeakerGroup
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
    val density = LocalDensity.current
    val tokens = rememberSpatialGlassTokens(isDark)
    val allStatesMap by EarbudRfcommController.extendedStates.collectAsState()

    val cardEnterSlidePx = remember(density) { with(density) { MotionTokens.CardEnterTranslationY.roundToPx() } }
    val tabSlidePx = remember(density) { with(density) { 8.dp.roundToPx() } }

    val normalizedAddr = deviceAddress.trim().uppercase()
    var selectedEarbudTab by remember { mutableStateOf(SelectedEarbudTab.LEFT) }
    var activePickerTarget by remember { mutableStateOf<ActiveGesturePickerTarget?>(null) }
    var showConnectedDevicesModal by remember { mutableStateOf(false) }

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

    val canModify = isConnected && extState.isSynced && !extState.isSyncing && normalizedAddr.isNotBlank()
    val controlsInteractive = canModify && !extState.isUpdating
    val shouldShowCard = isConnected && extState.isProtocolSupported && extState.isSynced

    LaunchedEffect(canModify) {
        if (!canModify) {
            activePickerTarget = null
            showConnectedDevicesModal = false
        }
    }

    LaunchedEffect(showConnectedDevicesModal, canModify, normalizedAddr) {
        if (showConnectedDevicesModal && canModify) {
            EarbudRfcommController.refreshDeviceInfo(context, normalizedAddr)
        }
    }

    AnimatedVisibility(
        visible = shouldShowCard,
        enter = MotionTokens.cardEnterTransition(
            translationYPx = cardEnterSlidePx,
            expandVertically = true
        ),
        exit = MotionTokens.cardExitTransition(
            shrinkVertically = true
        ),
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // CARD 3: AUDIO ENHANCEMENTS CARD
            val hasAnyToggle = extState.supportsLowLatency ||
                    extState.supportsVocalEnhancement ||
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
                                    if (controlsInteractive) {
                                        EarbudRfcommController.setLowLatency(context, normalizedAddr, it)
                                    }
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
                                    if (controlsInteractive) {
                                        EarbudRfcommController.setWindNoiseReduction(context, normalizedAddr, it)
                                    }
                                }
                            )
                        }
                        if (extState.supportsVoiceEnhancer) {
                            StudioFeatureTile(
                                title = "Volume Enhancer",
                                subtitle = "Increases overall audio output level",
                                icon = Icons.Rounded.Mic,
                                checked = extState.voiceEnhancerEnabled,
                                enabled = canModify,
                                tokens = tokens,
                                onCheckedChange = {
                                    if (controlsInteractive) {
                                        EarbudRfcommController.setVoiceEnhancer(context, normalizedAddr, it)
                                    }
                                }
                            )
                        }
                        if (extState.supportsVocalEnhancement) {
                            StudioFeatureTile(
                                title = "Vocal Enhancement",
                                subtitle = "Boosts vocal clarity in calls and audio",
                                icon = Icons.Rounded.RecordVoiceOver,
                                checked = extState.vocalEnhancementEnabled,
                                enabled = canModify,
                                tokens = tokens,
                                onCheckedChange = {
                                    if (controlsInteractive) {
                                        EarbudRfcommController.setVocalEnhancement(context, normalizedAddr, it)
                                    }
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
                                    if (controlsInteractive) {
                                        EarbudRfcommController.set3dAudio(context, normalizedAddr, it)
                                    }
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
                                                if (controlsInteractive) {
                                                    EarbudRfcommController.setEqPreset(
                                                        context,
                                                        normalizedAddr,
                                                        preset
                                                    )
                                                }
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

            // DUAL CONNECTION CARD
            if (extState.supportsDualConnection) {
                val isDualOn = extState.dualConnectionEnabled == true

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
                                modifier = Modifier.weight(1f),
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
                                        imageVector = Icons.Rounded.Devices,
                                        contentDescription = null,
                                        tint = if (tokens.isDark) tokens.accentEmeraldHighlight else tokens.accentEmerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Dual Connection",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.textPrimary
                                    )
                                    Text(
                                        text = "Connect to two devices at once",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tokens.textSecondary
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            SpatialGlassSwitch(
                                checked = isDualOn,
                                enabled = canModify,
                                tokens = tokens,
                                onCheckedChange = {
                                    if (controlsInteractive) {
                                        EarbudRfcommController.setDualConnection(context, normalizedAddr, it)
                                    }
                                }
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(tokens.glassRecessedWell)
                                .border(1.dp, tokens.glassBorderOuter, RoundedCornerShape(16.dp))
                                .spatialGlassClickable(enabled = canModify) {
                                    showConnectedDevicesModal = true
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Connected Devices",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = tokens.textPrimary,
                                modifier = Modifier.weight(1f)
                            )

                            Spacer(modifier = Modifier.width(8.dp))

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
                                        text = "${extState.connectedHostDevices.size} Paired",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (tokens.isDark) tokens.accentEmeraldHighlight else tokens.accentEmerald
                                    )
                                }

                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "View Connected Devices",
                                    tint = tokens.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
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
                                            rotationZ = 8f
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
                                            rotationZ = -8f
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

                        // Gesture slots for active earbud tab (per-slot filtered options with Section G motion guidelines)
                        val g = extState.gestures

                        AnimatedContent(
                            targetState = selectedEarbudTab,
                            transitionSpec = {
                                val direction = if (targetState == SelectedEarbudTab.RIGHT) 1 else -1
                                val enterSlidePx = tabSlidePx * direction
                                val exitSlidePx = -tabSlidePx * direction

                                (fadeIn(animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)) +
                                        scaleIn(
                                            initialScale = 0.97f,
                                            animationSpec = TabSwitchScaleSpring
                                        ) +
                                        slideInHorizontally(
                                            initialOffsetX = { enterSlidePx },
                                            animationSpec = TabSwitchSlideSpring
                                        )
                                        ).togetherWith(
                                        fadeOut(animationSpec = tween(durationMillis = 180, easing = FastOutLinearInEasing)) +
                                                scaleOut(
                                                    targetScale = 0.98f,
                                                    animationSpec = tween(durationMillis = 180, easing = FastOutLinearInEasing)
                                                ) +
                                                slideOutHorizontally(
                                                    targetOffsetX = { exitSlidePx },
                                                    animationSpec = tween(durationMillis = 180, easing = FastOutLinearInEasing)
                                                )
                                    )
                            },
                            label = "earbud_tab_transition"
                        ) { tab ->
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                val isLeft = tab == SelectedEarbudTab.LEFT
                                val earbudPrefix = if (isLeft) "Left Earbud" else "Right Earbud"

                                TouchGestureSlot.entries.forEach { slot ->
                                    val isAncCycleHold = slot == TouchGestureSlot.LONG_PRESS &&
                                            extState.supportsHoldCycle &&
                                            g.rawCodeFor(isLeft, slot) == null &&
                                            g.actionFor(isLeft, slot) == TouchGestureAction.ANC_CYCLE
                                    val cycleSummary = if (isAncCycleHold) {
                                        HoldCycleMode.formatMask(extState.holdCycleMask)
                                    } else {
                                        null
                                    }

                                    ModernGestureSlotTile(
                                        triggerLabel = slot.label,
                                        actionLabel = g.displayLabel(isLeft, slot),
                                        subtitle = cycleSummary,
                                        tokens = tokens,
                                        enabled = canModify,
                                        onClick = {
                                            if (controlsInteractive) {
                                                activePickerTarget = ActiveGesturePickerTarget(
                                                    slotTitle = "$earbudPrefix • ${slot.label}",
                                                    isLeft = isLeft,
                                                    slot = slot
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        extState.lastError?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Connected Devices Modal (supports removing non-current paired host device with confirmation)
    if (showConnectedDevicesModal) {
        ConnectedDevicesModal(
            devices = extState.connectedHostDevices,
            isLoading = extState.isDeviceInfoLoading,
            isUpdating = extState.isUpdating,
            pendingActionLabel = extState.pendingActionLabel,
            lastError = extState.lastError,
            canModify = canModify,
            interactive = controlsInteractive,
            tokens = tokens,
            onDeleteDevice = { target ->
                if (controlsInteractive) {
                    EarbudRfcommController.deleteConnectedHostDevice(context, normalizedAddr, target)
                }
            },
            onDismiss = { showConnectedDevicesModal = false }
        )
    }

    // Modal Sheet Picker for Gesture Actions (with inline Hold Cycle sub-list under Switch Noise Control)
    val activeTarget = activePickerTarget
    if (activeTarget != null) {
        val currentAction = extState.gestures.actionFor(activeTarget.isLeft, activeTarget.slot)
        val currentRawCode = extState.gestures.rawCodeFor(activeTarget.isLeft, activeTarget.slot)

        GestureActionPickerModal(
            target = activeTarget,
            currentAction = currentAction,
            currentRawCode = currentRawCode,
            supportsHoldCycle = extState.supportsHoldCycle,
            holdCycleMask = extState.holdCycleMask,
            canModify = canModify,
            interactive = controlsInteractive,
            isUpdating = extState.isUpdating,
            pendingActionLabel = extState.pendingActionLabel,
            lastError = extState.lastError,
            tokens = tokens,
            onSelectAction = { chosenAction ->
                val isAlreadySelected = currentRawCode == null && chosenAction == currentAction
                val keepOpenForSubList = activeTarget.slot == TouchGestureSlot.LONG_PRESS &&
                        chosenAction == TouchGestureAction.ANC_CYCLE &&
                        extState.supportsHoldCycle

                if (!isAlreadySelected) {
                    val nextConfig = extState.gestures.withBinding(
                        isLeft = activeTarget.isLeft,
                        slot = activeTarget.slot,
                        action = chosenAction
                    )
                    EarbudRfcommController.setGestures(context, normalizedAddr, nextConfig)
                }

                if (!keepOpenForSubList) {
                    activePickerTarget = null
                }
            },
            onToggleHoldCycleMode = { mode ->
                val selected = HoldCycleMode.fromMask(extState.holdCycleMask).toMutableSet()
                if (mode in selected) {
                    if (selected.size <= 2) return@GestureActionPickerModal
                    selected.remove(mode)
                } else {
                    selected.add(mode)
                }
                val nextMask = HoldCycleMode.toMask(
                    modes = selected,
                    preserveExtraBitsFrom = extState.holdCycleMask
                )
                EarbudRfcommController.setHoldCycleMask(context, normalizedAddr, nextMask)
            },
            onDismiss = { activePickerTarget = null }
        )
    }
}

@Composable
private fun ConnectedDevicesModal(
    devices: List<ConnectedHostDevice>,
    isLoading: Boolean,
    isUpdating: Boolean,
    pendingActionLabel: String?,
    lastError: String?,
    canModify: Boolean,
    interactive: Boolean,
    tokens: SpatialGlassTokens,
    onDeleteDevice: (ConnectedHostDevice) -> Unit,
    onDismiss: () -> Unit
) {
    val accentColor = if (tokens.isDark) tokens.accentEmeraldHighlight else tokens.accentEmerald
    var devicePendingDelete by remember { mutableStateOf<ConnectedHostDevice?>(null) }

    LaunchedEffect(canModify, devices, isLoading) {
        val target = devicePendingDelete ?: return@LaunchedEffect
        if (!canModify || (!isLoading && devices.none { it.rawMacHex == target.rawMacHex && it.name == target.name })) {
            devicePendingDelete = null
        }
    }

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
                    .padding(horizontal = 20.dp, vertical = 24.dp)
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column {
                                Text(
                                    text = "Connected Devices",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = "Dual Connection",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.textSecondary
                                )
                            }

                            AnimatedVisibility(
                                visible = isUpdating || isLoading,
                                enter = MotionTokens.elementEnterTransition(),
                                exit = MotionTokens.elementExitTransition()
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = accentColor
                                )
                            }
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(tokens.glassRecessedWell)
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

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (devices.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(tokens.glassRecessedWell)
                                    .border(1.dp, tokens.glassBorderOuter, RoundedCornerShape(16.dp))
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = if (isLoading) {
                                        "Loading connected devices..."
                                    } else {
                                        "No connected devices reported"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.textSecondary
                                )
                            }
                        } else {
                            devices.forEach { device ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(tokens.glassRecessedWell)
                                        .border(1.dp, tokens.glassBorderOuter, RoundedCornerShape(16.dp))
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = device.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = tokens.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )

                                    if (device.isCurrentDevice) {
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(tokens.accentEmeraldGlassFill)
                                                .border(
                                                    1.dp,
                                                    tokens.accentEmeraldGlassBorder,
                                                    RoundedCornerShape(10.dp)
                                                )
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = "This device",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = accentColor
                                            )
                                        }
                                    } else if (device.rawMacHex.isNotBlank()) {
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(32.dp)
                                                .alpha(if (canModify) 1f else 0.45f)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f))
                                                .border(
                                                    width = 1.dp,
                                                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.35f),
                                                    shape = CircleShape
                                                )
                                                .spatialGlassClickable(enabled = canModify) {
                                                    if (interactive) {
                                                        devicePendingDelete = device
                                                    }
                                                }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Delete,
                                                contentDescription = "Remove ${device.name}",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    lastError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }
        }
    }

    val targetToDelete = devicePendingDelete
    if (targetToDelete != null) {
        Dialog(
            onDismissRequest = { devicePendingDelete = null },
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
                        .spatialGlassClickable(onClick = { devicePendingDelete = null })
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp, vertical = 24.dp)
                        .spatialGlassCard(tokens = tokens, cornerRadius = 24.dp, isModal = true)
                        .padding(20.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Remove Device?",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = tokens.textPrimary
                        )

                        Text(
                            text = "\"${targetToDelete.name}\" will be removed from the earbuds' device list.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(tokens.glassRecessedWell)
                                    .border(1.dp, tokens.glassBorderOuter, RoundedCornerShape(14.dp))
                                    .spatialGlassClickable(onClick = { devicePendingDelete = null })
                                    .padding(vertical = 12.dp)
                            ) {
                                Text(
                                    text = "Cancel",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tokens.textPrimary
                                )
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.error)
                                    .spatialGlassClickable(enabled = canModify) {
                                        if (interactive) {
                                            onDeleteDevice(targetToDelete)
                                            devicePendingDelete = null
                                        }
                                    }
                                    .padding(vertical = 12.dp)
                            ) {
                                Text(
                                    text = "Remove",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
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
        animationSpec = ControlColorAnimSpec,
        label = "eq_tile_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) tokens.accentEmeraldGlassBorder else tokens.glassBorderOuter,
        animationSpec = ControlColorAnimSpec,
        label = "eq_tile_border"
    )
    val iconTint by animateColorAsState(
        targetValue = if (selected) accentColor else tokens.textSecondary,
        animationSpec = ControlColorAnimSpec,
        label = "eq_tile_icon"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) tokens.textPrimary else tokens.textSecondary,
        animationSpec = ControlColorAnimSpec,
        label = "eq_tile_text"
    )
    val iconWellColor by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.14f) else Color.Transparent,
        animationSpec = ControlColorAnimSpec,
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
    val accentColor = if (tokens.isDark) tokens.accentEmeraldHighlight else tokens.accentEmerald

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
                .background(if (checked) accentColor.copy(alpha = 0.14f) else tokens.glassRecessedWell)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) accentColor else tokens.textSecondary,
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
        SpatialGlassSwitch(
            checked = checked,
            enabled = enabled,
            tokens = tokens,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun SpatialGlassSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tokens: SpatialGlassTokens
) {
    val trackWidth = 46.dp
    val trackHeight = 26.dp
    val thumbSize = 20.dp
    val thumbPadding = 3.dp

    val trackColor by animateColorAsState(
        targetValue = if (checked) tokens.accentEmerald else tokens.glassCardBase,
        animationSpec = ControlColorAnimSpec,
        label = "switch_track_color"
    )
    val trackBorderColor by animateColorAsState(
        targetValue = if (checked) tokens.accentEmeraldGlassBorder else tokens.glassBorderOuter,
        animationSpec = ControlColorAnimSpec,
        label = "switch_track_border"
    )

    val thumbTarget = if (checked) 1f else 0f
    val thumbProgress by animateFloatAsState(
        targetValue = thumbTarget,
        animationSpec = MotionTokens.ResponsiveFloatSpring,
        label = "switch_thumb_position"
    )

    val shape = CircleShape
    val density = LocalDensity.current
    val maxOffsetPx = remember(density) {
        with(density) { (trackWidth - thumbSize - thumbPadding * 2).toPx() }
    }

    Box(
        modifier = modifier
            .size(trackWidth, trackHeight)
            .clip(shape)
            .background(trackColor)
            .border(1.dp, trackBorderColor, shape)
            .then(
                if (enabled && onCheckedChange != null) {
                    Modifier.spatialGlassClickable { onCheckedChange(!checked) }
                } else Modifier
            )
            .padding(thumbPadding),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .size(thumbSize)
                .graphicsLayer {
                    translationX = thumbProgress * maxOffsetPx
                }
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

@Composable
private fun ModernGestureSlotTile(
    triggerLabel: String,
    actionLabel: String,
    subtitle: String? = null,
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
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = triggerLabel,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = tokens.textPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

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
                    text = actionLabel,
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
    currentAction: TouchGestureAction,
    currentRawCode: Int?,
    supportsHoldCycle: Boolean,
    holdCycleMask: Int,
    canModify: Boolean,
    interactive: Boolean,
    isUpdating: Boolean,
    pendingActionLabel: String?,
    lastError: String?,
    tokens: SpatialGlassTokens,
    onSelectAction: (TouchGestureAction) -> Unit,
    onToggleHoldCycleMode: (HoldCycleMode) -> Unit,
    onDismiss: () -> Unit
) {
    val allowedActions = remember(target.slot) {
        TouchGestureAction.actionsForSlot(target.slot)
    }
    val activeModes = HoldCycleMode.fromMask(holdCycleMask)
    val accentColor = if (tokens.isDark) tokens.accentEmeraldHighlight else tokens.accentEmerald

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
                    .padding(horizontal = 20.dp, vertical = 24.dp)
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

                    if (currentRawCode != null) {
                        Text(
                            text = "Current earbud binding: Custom (0x%02X)".format(currentRawCode),
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary
                        )
                    } else if (currentAction !in allowedActions) {
                        Text(
                            text = "Current earbud binding: ${currentAction.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary
                        )
                    }

                    AnimatedVisibility(
                        visible = isUpdating,
                        enter = expandVertically(
                            expandFrom = Alignment.Top,
                            animationSpec = SoftSizeSpring
                        ) + MotionTokens.elementEnterTransition(),
                        exit = shrinkVertically(
                            shrinkTowards = Alignment.Top,
                            animationSpec = FastCollapseTween
                        ) + MotionTokens.elementExitTransition()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = accentColor
                            )
                            Text(
                                text = pendingActionLabel ?: "Applying...",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textSecondary
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        allowedActions.forEach { action ->
                            val isSelected = currentRawCode == null && action == currentAction
                            val showHoldCycleSubList = target.slot == TouchGestureSlot.LONG_PRESS &&
                                    action == TouchGestureAction.ANC_CYCLE &&
                                    supportsHoldCycle &&
                                    isSelected
                            val pillShape = RoundedCornerShape(16.dp)
                            val rowFill = if (isSelected) tokens.accentEmeraldGlassFill else tokens.glassRecessedWell
                            val rowBorder = if (isSelected) tokens.accentEmeraldGlassBorder else tokens.glassBorderOuter

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(pillShape)
                                        .background(rowFill)
                                        .border(1.dp, rowBorder, pillShape)
                                        .spatialGlassClickable(enabled = canModify) {
                                            if (interactive) onSelectAction(action)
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

                                if (target.slot == TouchGestureSlot.LONG_PRESS &&
                                    action == TouchGestureAction.ANC_CYCLE &&
                                    supportsHoldCycle
                                ) {
                                    AnimatedVisibility(
                                        visible = showHoldCycleSubList,
                                        enter = expandVertically(
                                            expandFrom = Alignment.Top,
                                            animationSpec = SoftSizeSpring
                                        ) + MotionTokens.elementEnterTransition(),
                                        exit = shrinkVertically(
                                            shrinkTowards = Alignment.Top,
                                            animationSpec = FastCollapseTween
                                        ) + MotionTokens.elementExitTransition()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 14.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(tokens.glassCardBase)
                                                .border(1.dp, tokens.glassBorderOuter, RoundedCornerShape(14.dp))
                                                .padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "Select 2 or 3 modes to cycle",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tokens.textSecondary,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                            )

                                            HoldCycleMode.entries.forEach { mode ->
                                                val isModeSelected = mode in activeModes
                                                val isLockedMinimum = isModeSelected && activeModes.size <= 2
                                                val subShape = RoundedCornerShape(11.dp)
                                                val subFill = if (isModeSelected) {
                                                    tokens.accentEmeraldGlassFill
                                                } else {
                                                    tokens.glassRecessedWell
                                                }
                                                val subBorder = if (isModeSelected) {
                                                    tokens.accentEmeraldGlassBorder
                                                } else {
                                                    tokens.glassBorderOuter
                                                }

                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .alpha(if (isLockedMinimum) 0.55f else 1f)
                                                        .clip(subShape)
                                                        .background(subFill)
                                                        .border(1.dp, subBorder, subShape)
                                                        .spatialGlassClickable(
                                                            enabled = canModify && !isLockedMinimum
                                                        ) {
                                                            if (interactive) onToggleHoldCycleMode(mode)
                                                        }
                                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = mode.label,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = if (isModeSelected) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (isModeSelected) tokens.textPrimary else tokens.textSecondary
                                                    )

                                                    if (isModeSelected) {
                                                        Box(
                                                            contentAlignment = Alignment.Center,
                                                            modifier = Modifier
                                                                .size(18.dp)
                                                                .clip(CircleShape)
                                                                .background(accentColor)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Check,
                                                                contentDescription = null,
                                                                tint = Color.White,
                                                                modifier = Modifier.size(12.dp)
                                                            )
                                                        }
                                                    } else {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(18.dp)
                                                                .clip(CircleShape)
                                                                .border(
                                                                    width = 1.5.dp,
                                                                    color = tokens.textSecondary.copy(alpha = 0.45f),
                                                                    shape = CircleShape
                                                                )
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

                    lastError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }
        }
    }
}