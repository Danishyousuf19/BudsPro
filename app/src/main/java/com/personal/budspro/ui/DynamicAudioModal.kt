package com.personal.budspro.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Dynamic Audio Tuning Modal.
 * Reuses the existing frosted glass modal overlay shell, scrim, and animations via InAppGlassModalOverlay.
 * Includes pill-like bordered Dynamic Audio toggle container, conditional Reset pill, description,
 * and interactive HTML-styled 20-bar spectrum tuning (-5.+5) with real-time streaming.
 */
@Composable
fun DynamicAudioModal(
    visible: Boolean,
    enabled: Boolean,
    low: Int,
    med: Int,
    high: Int,
    isWriteInFlight: Boolean,
    tokens: SpatialGlassTokens,
    canModify: Boolean = true,
    onToggleEnabled: (Boolean) -> Unit = {},
    onBandChange: (band: Int, level: Int) -> Unit = { _, _ -> },
    onReset: () -> Unit = {},
    onDragStateChange: (isDragging: Boolean) -> Unit = {},
    onDismiss: () -> Unit = {},
    onExitFinished: () -> Unit = {}
) {
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val hasNonZeroBands = low != 0 || med != 0 || high != 0
    val showResetPill = enabled && hasNonZeroBands

    InAppGlassModalOverlay(
        visible = visible,
        tokens = tokens,
        onDismiss = onDismiss,
        cornerRadius = 32.dp,
        contentPadding = 20.dp,
        onExitFinished = onExitFinished
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header Row: Icon + Title + Subtitle + Close Button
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
                            tint = if (tokens.isDark) tokens.accentEmeraldHighlight else tokens.accentEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Dynamic Audio",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = "3-Band Harmonic Spectrum Tuning",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary
                        )
                    }
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .spatialGlassCard(tokens = tokens, cornerRadius = 999.dp)
                        .spatialGlassClickable { onDismiss() }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = tokens.textPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Bordered 16.dp Controls Container (matching main-screen Dynamic Audio pill row)
            val controlsShape = RoundedCornerShape(16.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(controlsShape)
                    .background(tokens.glassRecessedWell)
                    .border(1.dp, tokens.glassBorderOuter, controlsShape)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Dynamic Audio",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = tokens.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnimatedVisibility(
                        visible = showResetPill,
                        enter = fadeIn(animationSpec = tween(220)) + expandHorizontally(animationSpec = tween(220)),
                        exit = fadeOut(animationSpec = tween(180)) + shrinkHorizontally(animationSpec = tween(180))
                    ) {
                        val resetInteraction = remember { MutableInteractionSource() }
                        val isResetPressed by resetInteraction.collectIsPressedAsState()
                        val resetScale by animateFloatAsState(
                            targetValue = if (isResetPressed) 0.96f else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "modal_da_reset_scale"
                        )
                        val resetRotation = remember { Animatable(0f) }

                        val resetBgColor by animateColorAsState(
                            targetValue = if (isResetPressed) tokens.coralBg.copy(alpha = 0.35f) else tokens.coralBg,
                            animationSpec = tween(140),
                            label = "modal_da_reset_bg"
                        )
                        val resetBorderColor by animateColorAsState(
                            targetValue = if (isResetPressed) tokens.coral.copy(alpha = 0.65f) else tokens.coralBorder,
                            animationSpec = tween(140),
                            label = "modal_da_reset_border"
                        )

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .height(30.dp)
                                .graphicsLayer {
                                    scaleX = resetScale
                                    scaleY = resetScale
                                }
                                .clip(CircleShape)
                                .background(resetBgColor)
                                .border(1.dp, resetBorderColor, CircleShape)
                                .spatialGlassClickable(
                                    interactionSource = resetInteraction,
                                    rippleColor = tokens.coral.copy(alpha = 0.25f)
                                ) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    coroutineScope.launch {
                                        resetRotation.animateTo(
                                            targetValue = resetRotation.value - 360f,
                                            animationSpec = tween(
                                                durationMillis = if (tokens.reducedMotion) 1 else MotionSpecs.THEME_ICON_IN_MS,
                                                easing = MotionSpecs.SpringBouncy
                                            )
                                        )
                                    }
                                    onReset()
                                }
                                .padding(horizontal = 10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RestartAlt,
                                    contentDescription = "Reset Dynamic Audio",
                                    tint = tokens.coral,
                                    modifier = Modifier
                                        .size(15.dp)
                                        .graphicsLayer { rotationZ = resetRotation.value }
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Reset",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.coral
                                )
                            }
                        }
                    }

                    OriginGlassSwitch(
                        checked = enabled,
                        onCheckedChange = { isChecked ->
                            if (canModify) {
                                onToggleEnabled(isChecked)
                            }
                        },
                        enabled = canModify,
                        tokens = tokens
                    )
                }
            }

            // Short Description text
            Text(
                text = "Fine-tune Low, Med, and High frequencies (-5 to +5) on top of your EQ preset. Slide up/down or tap any zone — changes may take a moment to apply to your earbuds.",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary,
                modifier = Modifier.fillMaxWidth()
            )

            // Interactive Spectrum Container (Dimmed/disabled when enabled == false)
            HarmonicSpectrumInteractiveCanvas(
                enabled = enabled,
                low = low,
                med = med,
                high = high,
                isWriteInFlight = isWriteInFlight,
                tokens = tokens,
                canModify = canModify && enabled,
                onBandChange = onBandChange,
                onDragStateChange = onDragStateChange
            )
        }
    }
}

@Composable
private fun HarmonicSpectrumInteractiveCanvas(
    enabled: Boolean,
    low: Int,
    med: Int,
    high: Int,
    isWriteInFlight: Boolean,
    tokens: SpatialGlassTokens,
    canModify: Boolean,
    onBandChange: (band: Int, level: Int) -> Unit,
    onDragStateChange: (isDragging: Boolean) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val palette = rememberHarmonicSpectrumPalette(tokens.isDark)

    // Keep latest state/callbacks without restarting pointerInput mid-drag
    val latestLow by rememberUpdatedState(low)
    val latestMed by rememberUpdatedState(med)
    val latestHigh by rememberUpdatedState(high)
    val latestOnBandChange by rememberUpdatedState(onBandChange)
    val latestOnDragStateChange by rememberUpdatedState(onDragStateChange)

    // Active touch/drag zone inside modal (1=Low, 2=Med, 3=High)
    var activeZone by remember { mutableStateOf<Int?>(null) }

    // Clear active drag/peek pill if disabled
    LaunchedEffect(enabled) {
        if (!enabled) {
            activeZone = null
            latestOnDragStateChange(false)
        }
    }

    // Guarantee drag flag resets if modal is disposed mid-gesture
    DisposableEffect(Unit) {
        onDispose {
            latestOnDragStateChange(false)
        }
    }

    val wellShape = RoundedCornerShape(18.dp)

    // Unified HTML .spectrum-well container
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .clip(wellShape)
            .background(palette.nestedBg)
            .border(1.dp, palette.nestedBorder, wellShape)
            .padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 10.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .pointerInput(canModify) {
                        if (!canModify) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            latestOnDragStateChange(true)
                            try {
                                var lastZone = -1
                                var lastLevel = Int.MIN_VALUE

                                fun samplePointer(offsetX: Float, offsetY: Float) {
                                    val width = size.width.toFloat()
                                    val height = size.height.toFloat()
                                    if (width <= 0f || height <= 0f) return

                                    val zone = when {
                                        offsetX < width / 3f -> 1
                                        offsetX < 2f * width / 3f -> 2
                                        else -> 3
                                    }
                                    val normY = (offsetY / height).coerceIn(0.12f, 0.88f)
                                    val rawLevel = (0.5f - normY) / 0.36f * 5f
                                    if (!rawLevel.isFinite()) return

                                    val level = rawLevel.roundToInt().coerceIn(-5, 5)
                                    activeZone = zone

                                    if (zone != lastZone || level != lastLevel) {
                                        val currentBandVal = when (zone) {
                                            1 -> latestLow
                                            2 -> latestMed
                                            else -> latestHigh
                                        }
                                        lastZone = zone
                                        lastLevel = level
                                        if (level != currentBandVal) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            latestOnBandChange(zone, level)
                                        }
                                    }
                                }

                                samplePointer(down.position.x, down.position.y)
                                down.consume()

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        change.consume()
                                        break
                                    }
                                    change.consume()
                                    samplePointer(change.position.x, change.position.y)
                                }
                            } finally {
                                activeZone = null
                                latestOnDragStateChange(false)
                            }
                        }
                    }
            ) {
                HarmonicSpectrumCanvas(
                    low = low,
                    med = med,
                    high = high,
                    isWriteInFlight = isWriteInFlight,
                    activeZone = activeZone,
                    tokens = tokens,
                    modifier = Modifier.fillMaxSize()
                )
            }

            SpectrumZoneLabels(
                activeZone = if (enabled) activeZone else null,
                palette = palette,
                reducedMotion = tokens.reducedMotion
            )
        }

        // Transient floating value pill (live from state, positioned above active third)
        SpectrumFloatingPill(
            activeZone = if (enabled) activeZone else null,
            low = low,
            med = med,
            high = high,
            palette = palette,
            reducedMotion = tokens.reducedMotion,
            topOffset = (-10).dp,
            modifier = Modifier.fillMaxWidth()
        )
    }
}