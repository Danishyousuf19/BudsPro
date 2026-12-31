package com.personal.budspro.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.budspro.data.AudioDeviceType
import com.personal.budspro.service.LiveBudsTelemetry
import kotlinx.coroutines.launch

private enum class HeroSlotKind {
    LEFT_EARBUD,
    CHARGING_CASE,
    RIGHT_EARBUD,
    HEADPHONES,
    SPEAKER
}

@Composable
fun BudsHeroBatteryCard(
    telemetry: LiveBudsTelemetry,
    isDark: Boolean,
    pageCount: Int = 1,
    currentPage: Int = 0,
    onSelectPage: (Int) -> Unit = {},
    onRefreshClick: () -> Unit,
    onHardRefreshClick: () -> Unit = {}
) {
    val tokens = rememberSpatialGlassTokens(isDark)
    val scope = rememberCoroutineScope()
    val syncRipple = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(1f) }

    val glowTransition = rememberInfiniteTransition(label = "connected_dot_glow")
    val glowAlpha by glowTransition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = MotionSpecs.DOT_PULSE_MS, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_alpha"
    )
    val glowScale by glowTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = MotionSpecs.DOT_PULSE_MS, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_scale"
    )

    val heroCorner = (tokens.cardCornerRadius + 2.dp).coerceIn(14.dp, 36.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(276.dp)
            .spatialGlassCombinedClickable(
                shape = RoundedCornerShape(heroCorner),
                onLongClick = {
                    scope.launch {
                        if (!tokens.reducedMotion) {
                            syncRipple.snapTo(0f)
                            syncRipple.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(
                                    durationMillis = MotionSpecs.SYNC_RIPPLE_MS,
                                    easing = MotionSpecs.EaseSmooth
                                )
                            )
                        }
                    }
                    onHardRefreshClick()
                },
                onClick = {
                    scope.launch {
                        if (!tokens.reducedMotion) {
                            syncRipple.snapTo(0f)
                            syncRipple.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(
                                    durationMillis = MotionSpecs.SYNC_RIPPLE_MS,
                                    easing = MotionSpecs.EaseSmooth
                                )
                            )
                        }
                    }
                    onRefreshClick()
                }
            )
            .spatialGlassCard(tokens = tokens, cornerRadius = heroCorner)
            .drawWithContent {
                drawContent()
                val rp = syncRipple.value
                if (rp < 0.99f) {
                    val maxRadius = size.maxDimension * 0.72f
                    val radius = 14.dp.toPx() + maxRadius * rp
                    val alpha = (1f - rp) * 0.55f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to tokens.accent2.copy(alpha = alpha),
                                0.7f to tokens.accentGradStart.copy(alpha = 0f),
                                1.0f to Color.Transparent
                            ),
                            center = center,
                            radius = radius
                        ),
                        radius = radius,
                        center = center
                    )
                }
            }
            .padding(tokens.cardPadding + 2.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Top Meta Row: Connected Status Pill (Single-Point Glow) + Pagination Capsule
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val pillFill = if (telemetry.isConnected) {
                    tokens.mintFill
                } else {
                    tokens.trackBg
                }
                val pillBorder = if (telemetry.isConnected) {
                    tokens.mintBorder
                } else {
                    tokens.trackBorder
                }
                val statusTextColor = if (telemetry.isConnected) {
                    tokens.mintText
                } else {
                    tokens.textSecondary
                }

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(pillFill)
                        .border(1.dp, pillBorder, CircleShape)
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    if (telemetry.isConnected) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(12.dp)
                        ) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = glowScale
                                        scaleY = glowScale
                                        alpha = glowAlpha
                                    }
                            ) {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            tokens.mint.copy(alpha = 0.65f),
                                            Color.Transparent
                                        ),
                                        center = center,
                                        radius = size.minDimension * 0.5f
                                    )
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(tokens.mint)
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(tokens.textMuted)
                        )
                    }

                    Text(
                        text = when {
                            !telemetry.isConnected -> "Disconnected"
                            telemetry.isFetching -> "Syncing..."
                            else -> "Connected"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusTextColor
                    )
                }

                if (pageCount > 1) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(tokens.glassRecessedWell)
                            .border(1.dp, tokens.glassBorderOuter, CircleShape)
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        repeat(pageCount) { index ->
                            val isSelected = index == currentPage
                            Box(
                                modifier = Modifier
                                    .height(5.dp)
                                    .width(if (isSelected) 16.dp else 5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) tokens.accentEmeraldHighlight
                                        else tokens.textMuted.copy(alpha = 0.45f)
                                    )
                                    .clickable { onSelectPage(index) }
                            )
                        }
                    }
                }
            }

            // 2. Dynamic Battery Rings Stage
            if (telemetry.isConnected && telemetry.deviceType != AudioDeviceType.TWS_EARBUDS) {
                val isSpeaker = telemetry.deviceType == AudioDeviceType.SPEAKER
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BatteryRingSlot(
                        label = if (isSpeaker) "Speaker" else "Headphones",
                        percent = telemetry.unifiedPercent,
                        isCharging = telemetry.caseCharging,
                        kind = if (isSpeaker) HeroSlotKind.SPEAKER else HeroSlotKind.HEADPHONES,
                        tokens = tokens,
                        ringSizeDp = 92
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BatteryRingSlot(
                        label = "Left",
                        percent = if (telemetry.isConnected) telemetry.leftPercent else null,
                        isCharging = telemetry.isConnected && telemetry.leftInCase,
                        kind = HeroSlotKind.LEFT_EARBUD,
                        tokens = tokens
                    )

                    BatteryRingSlot(
                        label = "Case",
                        percent = if (telemetry.isConnected) telemetry.casePercent else null,
                        isCharging = telemetry.isConnected && telemetry.caseCharging,
                        kind = HeroSlotKind.CHARGING_CASE,
                        tokens = tokens
                    )

                    BatteryRingSlot(
                        label = "Right",
                        percent = if (telemetry.isConnected) telemetry.rightPercent else null,
                        isCharging = telemetry.isConnected && telemetry.rightInCase,
                        kind = HeroSlotKind.RIGHT_EARBUD,
                        tokens = tokens
                    )
                }
            }

            // 3. Grouped Device Title & Subtitle
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = if (telemetry.isConnected) telemetry.deviceName else "No Device Connected",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = tokens.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val subtitleText = when {
                    !telemetry.isConnected -> "Connect Bluetooth earbuds or headphones"
                    pageCount > 1 -> "Hold 1s to sync • Hold 3s to reset • Swipe to switch"
                    else -> "Hold 1s to sync • Hold 3s for hard refresh"
                }

                Text(
                    text = subtitleText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = tokens.textSecondary
                )
            }
        }
    }
}

@Composable
private fun BatteryRingSlot(
    label: String,
    percent: Int?,
    isCharging: Boolean,
    kind: HeroSlotKind,
    tokens: SpatialGlassTokens,
    ringSizeDp: Int = 78
) {
    val targetProgress = if (percent != null) (percent.coerceIn(0, 100) / 100f) else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(
            durationMillis = if (tokens.reducedMotion) 1 else MotionSpecs.GAUGE_SWEEP_MS,
            easing = MotionSpecs.SpringFluid
        ),
        label = "ring_progress_$label"
    )

    val ringColors = dynamicBatteryGradient(percent, tokens)
    val leadRingColor = ringColors.last()
    val glyphColor = if (percent != null) {
        tokens.textPrimary
    } else {
        tokens.textPrimary.copy(alpha = 0.45f)
    }
    val innerCutoutColor = tokens.ringInner
    val innerSizeDp = (ringSizeDp * 0.68f).toInt()

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(ringSizeDp.dp)
                .clip(CircleShape)
                .background(tokens.ringInner)
                .border(1.dp, tokens.nestedBorder, CircleShape)
                .drawWithCache {
                    val strokeWidth = 6.dp.toPx()
                    val inset = strokeWidth / 2f + 1.dp.toPx()
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    val smoothArcBrush = Brush.linearGradient(
                        colors = ringColors,
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height)
                    )
                    onDrawWithContent {
                        drawContent()
                        drawArc(
                            color = tokens.ringTrack,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        if (percent != null && animatedProgress > 0f) {
                            drawArc(
                                brush = smoothArcBrush,
                                startAngle = -90f,
                                sweepAngle = 360f * animatedProgress,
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
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(innerSizeDp.dp)
            ) {
                when (kind) {
                    HeroSlotKind.LEFT_EARBUD -> LeftEarbudGlyph(
                        color = glyphColor,
                        accentColor = innerCutoutColor,
                        modifier = Modifier.size(30.dp)
                    )
                    HeroSlotKind.RIGHT_EARBUD -> RightEarbudGlyph(
                        color = glyphColor,
                        accentColor = innerCutoutColor,
                        modifier = Modifier.size(30.dp)
                    )
                    HeroSlotKind.CHARGING_CASE -> ChargingCaseGlyph(
                        color = glyphColor,
                        seamColor = innerCutoutColor,
                        ledColor = if (percent != null) leadRingColor else tokens.textMuted.copy(alpha = 0.45f),
                        modifier = Modifier.size(30.dp)
                    )
                    HeroSlotKind.HEADPHONES -> Icon(
                        imageVector = Icons.Rounded.Headphones,
                        contentDescription = "Headphones",
                        tint = glyphColor,
                        modifier = Modifier.size(30.dp)
                    )
                    HeroSlotKind.SPEAKER -> Icon(
                        imageVector = Icons.Rounded.Speaker,
                        contentDescription = "Speaker",
                        tint = glyphColor,
                        modifier = Modifier.size(30.dp)
                    )
                }

                if (isCharging) {
                    Surface(
                        shape = CircleShape,
                        color = if (tokens.isDark) Color(0xFF0A0E16) else Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(2.dp)
                            .size(15.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = "Charging",
                            tint = leadRingColor,
                            modifier = Modifier.padding(1.dp)
                        )
                    }
                }
            }
        }

        Text(
            text = if (percent != null) "$percent%" else "--%",
            style = MaterialTheme.typography.titleMedium.copy(
                fontFeatureSettings = "tnum",
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold
            ),
            color = if (percent != null) tokens.textPrimary else tokens.textSecondary
        )

        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = tokens.textSecondary
        )
    }
}

@Composable
private fun LeftEarbudGlyph(
    color: Color,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        rotate(degrees = 14f, pivot = Offset(w * 0.44f, h * 0.45f)) {
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.34f, h * 0.38f),
                size = Size(w * 0.17f, h * 0.50f),
                cornerRadius = CornerRadius(w * 0.085f, w * 0.085f)
            )
            drawRoundRect(
                color = accentColor.copy(alpha = 0.55f),
                topLeft = Offset(w * 0.405f, h * 0.50f),
                size = Size(w * 0.035f, h * 0.24f),
                cornerRadius = CornerRadius(w * 0.02f, w * 0.02f)
            )
        }

        drawOval(
            color = color,
            topLeft = Offset(w * 0.28f, h * 0.14f),
            size = Size(w * 0.42f, h * 0.38f)
        )

        drawOval(
            color = color,
            topLeft = Offset(w * 0.56f, h * 0.19f),
            size = Size(w * 0.24f, h * 0.28f)
        )

        drawCircle(
            color = accentColor,
            radius = w * 0.045f,
            center = Offset(w * 0.44f, h * 0.31f)
        )
    }
}

@Composable
private fun RightEarbudGlyph(
    color: Color,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        rotate(degrees = -14f, pivot = Offset(w * 0.56f, h * 0.45f)) {
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.49f, h * 0.38f),
                size = Size(w * 0.17f, h * 0.50f),
                cornerRadius = CornerRadius(w * 0.085f, w * 0.085f)
            )
            drawRoundRect(
                color = accentColor.copy(alpha = 0.55f),
                topLeft = Offset(w * 0.56f, h * 0.50f),
                size = Size(w * 0.035f, h * 0.24f),
                cornerRadius = CornerRadius(w * 0.02f, w * 0.02f)
            )
        }

        drawOval(
            color = color,
            topLeft = Offset(w * 0.30f, h * 0.14f),
            size = Size(w * 0.42f, h * 0.38f)
        )

        drawOval(
            color = color,
            topLeft = Offset(w * 0.20f, h * 0.19f),
            size = Size(w * 0.24f, h * 0.28f)
        )

        drawCircle(
            color = accentColor,
            radius = w * 0.045f,
            center = Offset(w * 0.56f, h * 0.31f)
        )
    }
}

@Composable
private fun ChargingCaseGlyph(
    color: Color,
    seamColor: Color,
    ledColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        val bodyLeft = w * 0.16f
        val bodyTop = h * 0.20f
        val bodyWidth = w * 0.68f
        val bodyHeight = h * 0.60f
        val corner = CornerRadius(w * 0.24f, w * 0.24f)

        drawRoundRect(
            color = color,
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyWidth, bodyHeight),
            cornerRadius = corner
        )

        val seamY = bodyTop + bodyHeight * 0.36f
        drawLine(
            color = seamColor,
            start = Offset(bodyLeft + w * 0.02f, seamY),
            end = Offset(bodyLeft + bodyWidth - w * 0.02f, seamY),
            strokeWidth = 2.dp.toPx()
        )

        drawRoundRect(
            color = seamColor,
            topLeft = Offset(w * 0.41f, seamY - 1.dp.toPx()),
            size = Size(w * 0.18f, 3.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )

        drawCircle(
            color = ledColor,
            radius = w * 0.045f,
            center = Offset(w * 0.50f, seamY + bodyHeight * 0.28f)
        )
    }
}

private fun dynamicBatteryGradient(percent: Int?, tokens: SpatialGlassTokens): List<Color> {
    if (percent == null) {
        return listOf(tokens.textMuted.copy(alpha = 0.35f), tokens.textMuted.copy(alpha = 0.35f))
    }
    return when {
        percent > 50 -> listOf(tokens.batteryGradStart, tokens.batteryGradEnd)
        percent > 20 -> listOf(
            Color(0xFFEA580C),
            Color(0xFFF97316),
            Color(0xFFEAB308)
        )
        else -> listOf(
            Color(0xFFFF2400),
            Color(0xFFFF1F4B),
            Color(0xFFFF1F6E)
        )
    }
}