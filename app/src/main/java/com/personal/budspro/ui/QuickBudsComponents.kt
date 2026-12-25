package com.personal.budspro.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.personal.budspro.data.AudioDeviceClassifier
import com.personal.budspro.data.AudioDeviceType
import com.personal.budspro.service.LiveBudsTelemetry

@Composable
fun BudsHeroBatteryCard(
    telemetry: LiveBudsTelemetry,
    isDark: Boolean,
    onRefreshClick: () -> Unit,
    onHardRefreshClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tokens = rememberSpatialGlassTokens(isDark)
    val accentRing = if (isDark) Color.White else Color(0xFF2563EB)

    val hasSeparateBudsData = telemetry.casePercent != null ||
            telemetry.leftInCase ||
            telemetry.rightInCase ||
            (telemetry.leftPercent != null && telemetry.rightPercent != null &&
                    telemetry.leftPercent != telemetry.rightPercent)

    val deviceType = if (!telemetry.isConnected) {
        AudioDeviceType.TWS_EARBUDS
    } else {
        AudioDeviceClassifier.classify(
            device = null,
            deviceName = telemetry.deviceName,
            hasSeparateBudsData = hasSeparateBudsData
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .spatialGlassCombinedClickable(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
                onLongClick = { onHardRefreshClick() },
                onClick = { onRefreshClick() }
            )
            .spatialGlassCard(tokens = tokens, cornerRadius = 24.dp)
            .padding(vertical = 20.dp, horizontal = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (deviceType == AudioDeviceType.TWS_EARBUDS) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BatteryRingSlot(
                    percent = telemetry.leftPercent,
                    subLabel = if (telemetry.leftInCase) "In case" else "Left",
                    icon = Icons.Rounded.Headphones,
                    accentColor = accentRing,
                    isDark = isDark
                )

                BatteryRingSlot(
                    percent = telemetry.casePercent,
                    subLabel = if (telemetry.caseCharging) "Charging" else "Case",
                    icon = Icons.Rounded.Inventory2,
                    accentColor = accentRing,
                    isDark = isDark
                )

                BatteryRingSlot(
                    percent = telemetry.rightPercent,
                    subLabel = if (telemetry.rightInCase) "In case" else "Right",
                    icon = Icons.Rounded.Headphones,
                    accentColor = accentRing,
                    isDark = isDark
                )
            }
        } else {
            val singleLabel = if (deviceType == AudioDeviceType.SPEAKER) "Speaker" else "Headphones"
            BatteryRingSlot(
                percent = telemetry.leftPercent ?: telemetry.rightPercent,
                subLabel = singleLabel,
                icon = Icons.Rounded.Headphones,
                accentColor = accentRing,
                isDark = isDark
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = telemetry.deviceName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (isDark) Color.White else Color(0xFF0F172A)
            )
            Text(
                text = telemetry.connectionNote,
                style = MaterialTheme.typography.bodySmall,
                color = when {
                    telemetry.isConnected -> if (isDark) Color(0xFF4ADE80) else Color(0xFF16A34A)
                    isDark -> Color(0xFFA1A1AA)
                    else -> Color(0xFF64748B)
                }
            )
        }
    }
}

@Composable
private fun BatteryRingSlot(
    percent: Int?,
    subLabel: String,
    icon: ImageVector,
    accentColor: Color,
    isDark: Boolean
) {
    val targetSweep = ((percent ?: 0).coerceIn(0, 100) / 100f) * 360f
    val animatedSweep by animateFloatAsState(
        targetValue = targetSweep,
        animationSpec = spring(
            dampingRatio = 0.95f,
            stiffness = 450f
        ),
        label = "ringSweep"
    )
    val ringColor = when {
        percent == null -> if (isDark) Color(0xFF27272A) else Color(0xFFCBD5E1)
        percent <= 20 -> Color(0xFFEF4444)
        else -> accentColor
    }
    val trackColor = if (isDark) Color(0xFF27272A) else Color(0xFFE2E8F0)
    val innerBg = if (isDark) Color(0xFF18181B) else Color(0xFFF1F5F9)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(78.dp)
                .drawWithCache {
                    val strokeWidth = 5.dp.toPx()
                    val inset = strokeWidth / 2f
                    val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                    onDrawWithContent {
                        drawContent()
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        if (percent != null) {
                            drawArc(
                                color = ringColor,
                                startAngle = -90f,
                                sweepAngle = animatedSweep,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(innerBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = subLabel,
                    tint = if (isDark) Color.White else Color(0xFF1E293B),
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        Text(
            text = if (percent != null) "$percent%" else "--%",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = if (isDark) Color.White else Color(0xFF0F172A)
        )
        Text(
            text = subLabel,
            style = MaterialTheme.typography.bodySmall,
            color = if (isDark) Color(0xFFA1A1AA) else Color(0xFF475569)
        )
    }
}

@Composable
fun FindMyEarbudsModal(
    deviceLabel: String,
    isDark: Boolean,
    isConnected: Boolean,
    isRinging: Boolean,
    onToggleSound: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = rememberSpatialGlassTokens(isDark)
    val titleColor = if (isDark) Color.White else Color(0xFF0F172A)
    val bodyColor = if (isDark) Color(0xFFA1A1AA) else Color(0xFF475569)

    val actionBg = when {
        isRinging -> Color(0xFFEF4444)
        isDark -> Color.White
        else -> Color(0xFF0F172A)
    }
    val actionContent = when {
        isRinging -> Color.White
        isDark -> Color.Black
        else -> Color.White
    }

    Dialog(onDismissRequest = {
        if (isRinging) onToggleSound()
        onDismiss()
    }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .spatialGlassCard(tokens = tokens, cornerRadius = 24.dp, isModal = true)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Find my $deviceLabel",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = titleColor
            )
            Text(
                text = if (isConnected) {
                    "Plays a loud tone directly on your connected $deviceLabel."
                } else {
                    "Connect your $deviceLabel via Bluetooth first to play the locator tone."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = bodyColor,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = onToggleSound,
                enabled = isConnected || isRinging,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = actionBg,
                    contentColor = actionContent
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isRinging) "Stop sound" else "Play sound",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}