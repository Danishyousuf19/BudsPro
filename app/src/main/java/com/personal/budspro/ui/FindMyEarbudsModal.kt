package com.personal.budspro.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.personal.budspro.data.AudioDeviceType
import com.personal.budspro.service.LiveBudsTelemetry
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun FindMyEarbudsModal(
    connectedDevices: List<LiveBudsTelemetry>,
    selectedAddress: String,
    onSelectDevice: (String) -> Unit,
    isDark: Boolean,
    isRinging: Boolean,
    onToggleSound: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = rememberSpatialGlassTokens(isDark)
    val dismissScope = rememberCoroutineScope()
    val currentOnToggleSound by rememberUpdatedState(onToggleSound)
    val currentOnDismiss by rememberUpdatedState(onDismiss)

    var mounted by remember { mutableStateOf(false) }
    var isDismissing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { mounted = true }

    val activeDevice = connectedDevices.firstOrNull {
        it.address.equals(selectedAddress, ignoreCase = true)
    } ?: connectedDevices.firstOrNull()

    val isConnected = activeDevice?.isConnected == true
    val deviceLabel = when (activeDevice?.deviceType) {
        AudioDeviceType.HEADPHONES -> "headphones"
        AudioDeviceType.SPEAKER -> "speaker"
        else -> "earbuds"
    }

    fun requestDismiss() {
        if (isDismissing) return
        isDismissing = true
        // Stop audio immediately without waiting for the visual exit transition.
        if (isRinging) {
            currentOnToggleSound(activeDevice?.address.orEmpty())
        }
        dismissScope.launch {
            delay(MotionTokens.CardExitDurationMs.toLong())
            currentOnDismiss()
        }
    }

    val scrimVisible = mounted && !isDismissing
    val scrimAlphaState = animateFloatAsState(
        targetValue = if (scrimVisible) 1f else 0f,
        animationSpec = if (scrimVisible) {
            MotionTokens.CardEnterAlphaTween
        } else {
            MotionTokens.CardExitTween
        },
        label = "find_modal_scrim_alpha"
    )

    val hubAccent by animateColorAsState(
        targetValue = if (isRinging) tokens.dangerRed else tokens.accentEmeraldHighlight,
        animationSpec = MotionTokens.ToggleColorTween,
        label = "find_hub_accent"
    )
    val hubFill by animateColorAsState(
        targetValue = if (isRinging) tokens.dangerGlassFill else tokens.accentEmeraldGlassFill,
        animationSpec = MotionTokens.ToggleColorTween,
        label = "find_hub_fill"
    )
    val hubBorder by animateColorAsState(
        targetValue = if (isRinging) tokens.dangerGlassBorder else tokens.accentEmeraldGlassBorder,
        animationSpec = MotionTokens.ToggleColorTween,
        label = "find_hub_border"
    )

    val playButtonEnabled = isConnected || isRinging
    val playButtonAlphaState = animateFloatAsState(
        targetValue = if (playButtonEnabled) 1f else 0.45f,
        animationSpec = tween(
            durationMillis = MotionTokens.ToggleTrackDurationMs,
            easing = FastOutSlowInEasing
        ),
        label = "find_play_btn_alpha"
    )

    val scrimInteractionSource = remember { MutableInteractionSource() }

    Dialog(
        onDismissRequest = { requestDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            // Animated scrim backdrop (no press-scale on full-screen overlay)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = scrimAlphaState.value }
                    .optionalBackdropBlur(16.dp)
                    .background(tokens.modalScrimColor)
                    .clickable(
                        interactionSource = scrimInteractionSource,
                        indication = null,
                        onClick = { requestDismiss() }
                    )
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .spatialCardEntrance(visible = !isDismissing)
                    .spatialGlassCard(tokens = tokens, cornerRadius = 28.dp, isModal = true)
                    .padding(22.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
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
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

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
                                val pillShape = RoundedCornerShape(16.dp)
                                val rowFill by animateColorAsState(
                                    targetValue = if (isSelected) {
                                        tokens.accentEmeraldGlassFill
                                    } else {
                                        tokens.glassRecessedWell
                                    },
                                    animationSpec = MotionTokens.ToggleColorTween,
                                    label = "find_dev_fill_${dev.address}"
                                )
                                val rowBorder by animateColorAsState(
                                    targetValue = if (isSelected) {
                                        tokens.accentEmeraldGlassBorder
                                    } else {
                                        tokens.glassBorderOuter
                                    },
                                    animationSpec = MotionTokens.ToggleColorTween,
                                    label = "find_dev_border_${dev.address}"
                                )
                                val rowIconTint by animateColorAsState(
                                    targetValue = if (isSelected) {
                                        tokens.accentEmeraldHighlight
                                    } else {
                                        tokens.textPrimary
                                    },
                                    animationSpec = MotionTokens.ToggleColorTween,
                                    label = "find_dev_tint_${dev.address}"
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(pillShape)
                                        .background(rowFill)
                                        .border(1.dp, rowBorder, pillShape)
                                        .spatialGlassClickable(enabled = !isRinging) {
                                            onSelectDevice(dev.address)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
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
                                        tint = rowIconTint,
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
                                                .background(tokens.glassRecessedWell)
                                                .padding(horizontal = 7.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                text = pctLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = tokens.textSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Central 68.dp Glass Icon Hub + Gated Staggered Sonar Ripple (0 idle GPU cost)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(120.dp)
                    ) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = isRinging,
                            enter = MotionTokens.elementEnterTransition(),
                            exit = MotionTokens.elementExitTransition()
                        ) {
                            SonarPulseWaves(
                                waveFill = hubFill,
                                waveBorder = hubAccent
                            )
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(hubFill)
                                .border(1.dp, hubBorder, CircleShape)
                        ) {
                            val centerIcon = when {
                                isRinging -> Icons.Rounded.VolumeUp
                                activeDevice?.deviceType == AudioDeviceType.SPEAKER -> Icons.Rounded.Speaker
                                else -> Icons.Rounded.Headphones
                            }
                            AnimatedContent(
                                targetState = centerIcon,
                                transitionSpec = {
                                    MotionTokens.elementEnterTransition()
                                        .togetherWith(MotionTokens.elementExitTransition())
                                },
                                label = "find_hub_icon"
                            ) { iconVector ->
                                Icon(
                                    imageVector = iconVector,
                                    contentDescription = null,
                                    tint = hubAccent,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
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

                    val primaryShape = RoundedCornerShape(18.dp)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .graphicsLayer { alpha = playButtonAlphaState.value }
                            .clip(primaryShape)
                            .background(hubFill)
                            .border(width = 1.dp, color = hubBorder, shape = primaryShape)
                            .spatialGlassClickable(enabled = playButtonEnabled) {
                                currentOnToggleSound(activeDevice?.address.orEmpty())
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            AnimatedContent(
                                targetState = isRinging,
                                transitionSpec = {
                                    MotionTokens.elementEnterTransition()
                                        .togetherWith(MotionTokens.elementExitTransition())
                                },
                                label = "find_play_btn_icon"
                            ) { ringingNow ->
                                Icon(
                                    imageVector = if (ringingNow) Icons.Rounded.Stop else Icons.Rounded.VolumeUp,
                                    contentDescription = null,
                                    tint = hubAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isRinging) "Stop Sound" else "Play Sound",
                                fontWeight = FontWeight.Bold,
                                color = tokens.textPrimary
                            )
                        }
                    }

                    val closeShape = RoundedCornerShape(16.dp)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .spatialGlassElevatedPill(
                                tokens = tokens,
                                shape = closeShape,
                                cornerRadiusForSpecular = 16.dp
                            )
                            .spatialGlassClickable { requestDismiss() }
                    ) {
                        Text(
                            text = "Close",
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.textPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SonarPulseWaves(
    waveFill: Color,
    waveBorder: Color
) {
    // Only instantiated while ringing; State<Float> read inside graphicsLayer avoids recomposition.
    val sonarTransition = rememberInfiniteTransition(label = "sonar_pulse")
    val wave1State = sonarTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_1"
    )
    val wave2State = sonarTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, delayMillis = 900, easing = LinearOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_2"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(120.dp)
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .graphicsLayer {
                    val progress = wave1State.value
                    val s = 1.0f + (0.75f * progress)
                    scaleX = s
                    scaleY = s
                    alpha = (1f - progress) * 0.5f
                }
                .background(waveFill, CircleShape)
                .border(1.5.dp, waveBorder, CircleShape)
        )
        Box(
            modifier = Modifier
                .size(68.dp)
                .graphicsLayer {
                    val progress = wave2State.value
                    val s = 1.0f + (0.75f * progress)
                    scaleX = s
                    scaleY = s
                    alpha = (1f - progress) * 0.5f
                }
                .background(waveFill, CircleShape)
                .border(1.5.dp, waveBorder, CircleShape)
        )
    }
}