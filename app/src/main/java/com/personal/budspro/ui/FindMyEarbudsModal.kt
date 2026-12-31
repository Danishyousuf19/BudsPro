package com.personal.budspro.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowRight
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.budspro.data.AudioDeviceType
import com.personal.budspro.service.LiveBudsTelemetry
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun FindMyEarbudsModal(
    visible: Boolean,
    connectedDevices: List<LiveBudsTelemetry>,
    selectedAddress: String,
    onSelectDevice: (String) -> Unit,
    isDark: Boolean,
    isRinging: Boolean,
    onToggleSound: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = rememberSpatialGlassTokens(isDark)

    val activeDevice = connectedDevices.firstOrNull {
        it.address.equals(selectedAddress, ignoreCase = true)
    } ?: connectedDevices.firstOrNull()

    fun safeDismiss() {
        if (isRinging) onToggleSound(activeDevice?.address.orEmpty())
        onDismiss()
    }

    val isConnected = activeDevice?.isConnected == true
    val deviceLabel = when (activeDevice?.deviceType) {
        AudioDeviceType.HEADPHONES -> "headphones"
        AudioDeviceType.SPEAKER -> "speaker"
        else -> "earbuds"
    }

    val hubAccent = if (isRinging) tokens.coral else tokens.accent2
    val hubFill = if (isRinging) tokens.coralBg else tokens.accentTint
    val hubBorder = if (isRinging) tokens.coralBorder else tokens.accentBorder

    // 3 staggered sonar radar rings (1800ms, 0s / 0.6s / 1.2s, scale 0.75 -> 2.4)
    val sonarTransition = rememberInfiniteTransition(label = "sonar_pulse")
    val wave1 by sonarTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = MotionSpecs.SONAR_PING_MS, easing = MotionSpecs.EaseSmooth),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_1"
    )
    val wave2 by sonarTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = MotionSpecs.SONAR_PING_MS, delayMillis = 600, easing = MotionSpecs.EaseSmooth),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_2"
    )
    val wave3 by sonarTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = MotionSpecs.SONAR_PING_MS, delayMillis = 1200, easing = MotionSpecs.EaseSmooth),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_3"
    )

    InAppGlassModalOverlay(
        visible = visible,
        tokens = tokens,
        onDismiss = { safeDismiss() },
        cornerRadius = 32.dp,
        contentPadding = 20.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (activeDevice != null) {
                        "Find ${activeDevice.deviceName}"
                    } else {
                        "Find my $deviceLabel"
                    },
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = tokens.textPrimary,
                    textAlign = TextAlign.Start,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .spatialGlassCard(tokens = tokens, cornerRadius = 999.dp)
                        .spatialGlassClickable { safeDismiss() }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = tokens.textPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (connectedDevices.size > 1) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Choose which device to ring:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.textSecondary
                    )
                    connectedDevices.forEach { dev ->
                        val isSelected = dev.address.equals(activeDevice?.address, ignoreCase = true)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .originNestedSurface(
                                    tokens = tokens,
                                    cornerRadius = tokens.nestedCornerRadius,
                                    selected = isSelected
                                )
                                .spatialGlassClickable(enabled = !isRinging) {
                                    onSelectDevice(dev.address)
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (dev.deviceType == AudioDeviceType.SPEAKER) {
                                    Icons.Rounded.Speaker
                                } else {
                                    Icons.Rounded.Headphones
                                },
                                contentDescription = null,
                                tint = if (isSelected) tokens.accentText else tokens.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = dev.deviceName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = tokens.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            val pctLabel = when (dev.deviceType) {
                                AudioDeviceType.TWS_EARBUDS -> {
                                    val l = dev.leftPercent?.let { "$it%" } ?: "--"
                                    val r = dev.rightPercent?.let { "$it%" } ?: "--"
                                    "L:$l R:$r"
                                }
                                else -> dev.unifiedPercent?.let { "$it%" } ?: ""
                            }
                            if (pctLabel.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(tokens.trackBg)
                                        .border(1.dp, tokens.trackBorder, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = pctLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = "tnum"
                                        ),
                                        fontWeight = FontWeight.SemiBold,
                                        color = tokens.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Central 68dp Sonar Hub + 3 staggered radar rings
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(136.dp)
            ) {
                if (isRinging && !tokens.reducedMotion) {
                    listOf(wave1, wave2, wave3).forEach { progress ->
                        val scale = 0.75f + (1.65f * progress)
                        val alpha = (1f - progress) * 0.85f
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    this.alpha = alpha
                                }
                                .border(1.5.dp, hubAccent, CircleShape)
                        )
                    }
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(68.dp)
                        .drawBehind {
                            drawCircle(
                                color = hubAccent.copy(alpha = if (isRinging) 0.35f else 0.18f),
                                radius = size.minDimension / 2f + (if (isRinging) 6.dp else 3.dp).toPx()
                            )
                        }
                        .clip(CircleShape)
                        .background(hubFill)
                        .border(1.dp, hubBorder, CircleShape)
                ) {
                    val centerIcon = when {
                        isRinging -> Icons.Rounded.VolumeUp
                        activeDevice?.deviceType == AudioDeviceType.SPEAKER -> Icons.Rounded.Speaker
                        else -> Icons.Rounded.Headphones
                    }
                    Icon(
                        imageVector = centerIcon,
                        contentDescription = null,
                        tint = hubAccent,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Text(
                text = if (!isConnected) {
                    "Connect your $deviceLabel via Bluetooth first to play the locator sound."
                } else if (isRinging) {
                    "Playing high-pitched locator chirp on ${activeDevice?.deviceName}. Remove them from your ears before ringing."
                } else {
                    "Plays a loud high-frequency chirp through ${activeDevice?.deviceName} so you can locate them nearby."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textSecondary,
                textAlign = TextAlign.Center
            )

            SlideToPlayControl(
                isRinging = isRinging,
                enabled = isConnected || isRinging,
                tokens = tokens,
                onToggleSound = { onToggleSound(activeDevice?.address.orEmpty()) }
            )
        }
    }
}

@Composable
private fun SlideToPlayControl(
    isRinging: Boolean,
    enabled: Boolean,
    tokens: SpatialGlassTokens,
    onToggleSound: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    val thumbSizeDp = 48.dp
    val thumbPaddingDp = 4.dp
    val thumbSizePx = with(density) { thumbSizeDp.toPx() }
    val paddingPx = with(density) { thumbPaddingDp.toPx() }

    val maxDragPx = (trackWidthPx - thumbSizePx - paddingPx * 2f).coerceAtLeast(0f)

    val thumbAnim = remember { Animatable(0f) }
    var isDragging by remember { mutableStateOf(false) }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed || isDragging) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "slide_thumb_scale"
    )

    val trackBgColor by animateColorAsState(
        targetValue = if (isRinging) tokens.coralBg else tokens.trackBg,
        animationSpec = tween(220),
        label = "track_bg_color"
    )
    val trackBorderColor by animateColorAsState(
        targetValue = if (isRinging) tokens.coralBorder else tokens.accentBorder,
        animationSpec = tween(220),
        label = "track_border_color"
    )
    val activeFillColor = if (isRinging) tokens.coralBg else tokens.accentTint

    val dragProgress = if (maxDragPx > 0f) (thumbAnim.value / maxDragPx).coerceIn(0f, 1f) else 0f
    val labelAlpha = (1f - dragProgress * 1.5f).coerceIn(0f, 1f)

    val shimmerTransition = rememberInfiniteTransition(label = "chevron_shimmer")
    val chevronAlpha by shimmerTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.70f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "chevron_alpha"
    )
    val chevronShift by shimmerTransition.animateFloat(
        initialValue = 0f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "chevron_shift"
    )

    val sonarPulse by shimmerTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_sonar_pulse"
    )

    fun executeToggle() {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onToggleSound()
        scope.launch {
            thumbAnim.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth(0.90f)
            .height(56.dp)
            .graphicsLayer {
                alpha = if (enabled) 1f else 0.45f
                scaleX = scale
                scaleY = scale
            }
            .onSizeChanged { trackWidthPx = it.width.toFloat() }
            .clip(CircleShape)
            .background(trackBgColor)
            .border(1.dp, trackBorderColor, CircleShape)
            .spatialGlassClickable(enabled = enabled) {
                executeToggle()
            }
            .draggable(
                orientation = Orientation.Horizontal,
                enabled = enabled,
                onDragStarted = { isDragging = true },
                onDragStopped = {
                    isDragging = false
                    val currentPos = thumbAnim.value
                    if (maxDragPx > 0f && currentPos >= maxDragPx * 0.65f) {
                        executeToggle()
                    } else {
                        scope.launch {
                            thumbAnim.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = 0.72f,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        }
                    }
                },
                state = rememberDraggableState { delta ->
                    if (maxDragPx > 0f) {
                        val newOffset = (thumbAnim.value + delta).coerceIn(0f, maxDragPx)
                        scope.launch { thumbAnim.snapTo(newOffset) }
                    }
                }
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        if (dragProgress > 0.01f) {
            val progressWidthDp = with(density) { (thumbAnim.value + thumbSizePx * 0.5f + paddingPx).toDp() }
            Box(
                modifier = Modifier
                    .width(progressWidthDp)
                    .height(56.dp)
                    .clip(CircleShape)
                    .background(activeFillColor)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = labelAlpha },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedContent(
                targetState = isRinging,
                transitionSpec = {
                    (fadeIn(tween(180)) + scaleIn(tween(180))) togetherWith (fadeOut(tween(140)) + scaleOut(tween(140)))
                },
                label = "play_label_anim"
            ) { ringing ->
                Text(
                    text = if (ringing) "Stop Sound" else "Play Sound",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (ringing) tokens.coral else tokens.textSecondary
                )
            }

            if (!isRinging && !isDragging && dragProgress < 0.05f) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Rounded.KeyboardDoubleArrowRight,
                    contentDescription = null,
                    tint = tokens.accentText,
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer {
                            alpha = chevronAlpha
                            translationX = chevronShift
                        }
                )
            }
        }

        if (isRinging && !tokens.reducedMotion) {
            val ringScale = 1f + (0.38f * sonarPulse)
            val ringAlpha = (1f - sonarPulse) * 0.45f
            Box(
                modifier = Modifier
                    .padding(start = thumbPaddingDp)
                    .size(thumbSizeDp)
                    .graphicsLayer {
                        scaleX = ringScale
                        scaleY = ringScale
                        alpha = ringAlpha
                    }
                    .border(1.5.dp, tokens.coral, CircleShape)
            )
        }

        Box(
            modifier = Modifier
                .padding(start = thumbPaddingDp)
                .offset { IntOffset(thumbAnim.value.roundToInt(), 0) }
                .size(thumbSizeDp)
                .shadow(
                    elevation = 6.dp,
                    shape = CircleShape,
                    ambientColor = if (isRinging) tokens.coral else tokens.accentGlow,
                    spotColor = if (isRinging) tokens.coral else tokens.accentGlow
                )
                .clip(CircleShape)
                .background(
                    if (isRinging) Brush.linearGradient(listOf(tokens.coral, Color(0xFFFF6B7D)))
                    else tokens.accentGrad
                ),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = isRinging,
                transitionSpec = {
                    (fadeIn(tween(180)) + scaleIn(tween(180))) togetherWith (fadeOut(tween(140)) + scaleOut(tween(140)))
                },
                label = "thumb_icon_anim"
            ) { ringing ->
                Icon(
                    imageVector = if (ringing) Icons.Rounded.Stop else Icons.Rounded.VolumeUp,
                    contentDescription = if (ringing) "Stop Sound" else "Play Sound",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
