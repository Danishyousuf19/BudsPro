package com.personal.budspro.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

    var isAnimateVisible by remember { mutableStateOf(false) }
    var isDismissing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        isAnimateVisible = true
    }

    val activeDevice = connectedDevices.firstOrNull {
        it.address.equals(selectedAddress, ignoreCase = true)
    } ?: connectedDevices.firstOrNull()

    fun safeDismiss() {
        if (isDismissing) return
        isDismissing = true
        if (isRinging) onToggleSound(activeDevice?.address.orEmpty())
        isAnimateVisible = false
    }

    LaunchedEffect(isAnimateVisible) {
        if (!isAnimateVisible && isDismissing) {
            delay(140L)
            onDismiss()
        }
    }

    val isConnected = activeDevice?.isConnected == true
    val deviceLabel = when (activeDevice?.deviceType) {
        AudioDeviceType.HEADPHONES -> "headphones"
        AudioDeviceType.SPEAKER -> "speaker"
        else -> "earbuds"
    }

    val hubAccent = if (isRinging) tokens.dangerRed else tokens.accentEmeraldHighlight
    val hubFill = if (isRinging) tokens.dangerGlassFill else tokens.accentEmeraldGlassFill
    val hubBorder = if (isRinging) tokens.dangerGlassBorder else tokens.accentEmeraldGlassBorder

    val sonarTransition = rememberInfiniteTransition(label = "sonar_pulse")
    val wave1 by sonarTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_1"
    )
    val wave2 by sonarTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, delayMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_2"
    )

    Dialog(
        onDismissRequest = { safeDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            val backdropAlpha by animateFloatAsState(
                targetValue = if (isAnimateVisible) 1f else 0f,
                animationSpec = tween(durationMillis = 140),
                label = "sonar_backdrop"
            )

            // Blurred + frosted scrim backdrop
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = backdropAlpha }
                    .optionalBackdropBlur(16.dp)
                    .background(tokens.modalScrimColor)
                    .spatialGlassClickable { safeDismiss() }
            )

            AnimatedVisibility(
                visible = isAnimateVisible,
                enter = scaleIn(
                    initialScale = 0.92f,
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f)
                ) + fadeIn(animationSpec = tween(durationMillis = 160)),
                exit = scaleOut(
                    targetScale = 0.94f,
                    animationSpec = tween(durationMillis = 140)
                ) + fadeOut(animationSpec = tween(durationMillis = 140))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .spatialGlassCard(tokens = tokens, cornerRadius = 28.dp, isModal = true)
                        .padding(22.dp)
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
                                    .size(32.dp)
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
                                    val pillShape = RoundedCornerShape(16.dp)
                                    val rowFill = if (isSelected) {
                                        tokens.accentEmeraldGlassFill
                                    } else {
                                        tokens.glassRecessedWell
                                    }
                                    val rowBorder = if (isSelected) {
                                        tokens.accentEmeraldGlassBorder
                                    } else {
                                        tokens.glassBorderOuter
                                    }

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
                                            tint = if (isSelected) tokens.accentEmeraldHighlight else tokens.textPrimary,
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

                        // Central 68.dp Emerald Glass Icon Hub + Staggered Sonar Ripple
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(120.dp)
                        ) {
                            if (isRinging) {
                                listOf(wave1, wave2).forEach { progress ->
                                    val scale = 1.0f + (0.75f * progress)
                                    val alpha = (1f - progress) * 0.5f
                                    Box(
                                        modifier = Modifier
                                            .size(68.dp)
                                            .graphicsLayer {
                                                scaleX = scale
                                                scaleY = scale
                                                this.alpha = alpha
                                            }
                                            .background(hubFill, CircleShape)
                                            .border(1.5.dp, hubAccent, CircleShape)
                                    )
                                }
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

                        val primaryShape = RoundedCornerShape(18.dp)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .graphicsLayer { alpha = if (isConnected || isRinging) 1f else 0.45f }
                                .clip(primaryShape)
                                .background(if (isRinging) tokens.dangerGlassFill else tokens.accentEmeraldGlassFill)
                                .border(
                                    width = 1.dp,
                                    color = if (isRinging) tokens.dangerGlassBorder else tokens.accentEmeraldGlassBorder,
                                    shape = primaryShape
                                )
                                .spatialGlassClickable(enabled = isConnected || isRinging) {
                                    onToggleSound(activeDevice?.address.orEmpty())
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (isRinging) Icons.Rounded.Stop else Icons.Rounded.VolumeUp,
                                    contentDescription = null,
                                    tint = hubAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isRinging) "Stop Sound" else "Play Sound",
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
