package com.personal.budspro.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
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

private enum class HeroSlotKind {
    LEFT_EARBUD,
    CHARGING_CASE,
    RIGHT_EARBUD,
    HEADPHONES,
    SPEAKER
}

private enum class HeroStageMode {
    TWS_EARBUDS,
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
    animateEntrance: Boolean = true
) {
    val tokens = rememberSpatialGlassTokens(isDark)
    val cardInteractionSource = remember { MutableInteractionSource() }
    val rippleColor = if (tokens.isDark) {
        Color.White.copy(alpha = 0.22f)
    } else {
        Color.Black.copy(alpha = 0.08f)
    }

    val pillFill by animateColorAsState(
        targetValue = if (telemetry.isConnected) {
            tokens.accentEmeraldGlassFill
        } else {
            tokens.glassRecessedWell
        },
        animationSpec = MotionTokens.ToggleColorTween,
        label = "hero_status_pill_fill"
    )
    val pillBorder by animateColorAsState(
        targetValue = if (telemetry.isConnected) {
            tokens.accentEmeraldGlassBorder
        } else {
            tokens.glassBorderOuter
        },
        animationSpec = MotionTokens.ToggleColorTween,
        label = "hero_status_pill_border"
    )
    val statusTextColor by animateColorAsState(
        targetValue = if (telemetry.isConnected) {
            if (tokens.isDark) tokens.accentEmeraldHighlight else tokens.accentEmerald
        } else {
            tokens.textSecondary
        },
        animationSpec = MotionTokens.ToggleColorTween,
        label = "hero_status_text_color"
    )

    val statusLabel = when {
        !telemetry.isConnected -> "Disconnected"
        telemetry.isFetching -> "Syncing..."
        else -> "Connected"
    }

    // Keyed strictly on device form factor so battery updates never recreate rings.
    val stageMode = if (telemetry.isConnected && telemetry.deviceType != AudioDeviceType.TWS_EARBUDS) {
        if (telemetry.deviceType == AudioDeviceType.SPEAKER) {
            HeroStageMode.SPEAKER
        } else {
            HeroStageMode.HEADPHONES
        }
    } else {
        HeroStageMode.TWS_EARBUDS
    }

    val titleText = if (telemetry.isConnected) telemetry.deviceName else "No Device Connected"
    val subtitleText = when {
        !telemetry.isConnected -> "Connect Bluetooth earbuds or headphones"
        pageCount > 1 -> "Tap card to sync • Swipe to switch device"
        else -> "Tap card to sync battery"
    }

    val entranceModifier = if (animateEntrance) {
        Modifier.spatialCardEntrance()
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(276.dp)
            .then(entranceModifier)
            .spatialPressScale(interactionSource = cardInteractionSource)
            .spatialGlassCard(tokens = tokens, cornerRadius = 28.dp)
            .clickable(
                interactionSource = cardInteractionSource,
                indication = ripple(bounded = true, color = rippleColor),
                onClick = onRefreshClick
            )
            .padding(20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Top Meta Row: Connected Status Pill + Conditional Pagination Capsule
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(pillFill)
                        .border(1.dp, pillBorder, CircleShape)
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    AnimatedContent(
                        targetState = telemetry.isConnected,
                        transitionSpec = {
                            MotionTokens.elementEnterTransition()
                                .togetherWith(MotionTokens.elementExitTransition())
                        },
                        label = "hero_status_dot"
                    ) { connectedNow ->
                        if (connectedNow) {
                            ConnectedStatusDot(glowColor = tokens.accentEmeraldHighlight)
                        } else {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(tokens.textMuted)
                                )
                            }
                        }
                    }

                    AnimatedContent(
                        targetState = statusLabel,
                        transitionSpec = {
                            fadeIn(animationSpec = MotionTokens.ElementEnterAlphaTween)
                                .togetherWith(fadeOut(animationSpec = MotionTokens.ElementExitTween))
                                .using(
                                    SizeTransform(
                                        clip = false,
                                        sizeAnimationSpec = { _, _ -> MotionTokens.SoftIntSizeSpring }
                                    )
                                )
                        },
                        label = "hero_status_label"
                    ) { labelText ->
                        Text(
                            text = labelText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = statusTextColor
                        )
                    }
                }

                AnimatedVisibility(
                    visible = pageCount > 1,
                    enter = MotionTokens.elementEnterTransition(),
                    exit = MotionTokens.elementExitTransition()
                ) {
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
                            PaginationDot(
                                isSelected = index == currentPage,
                                tokens = tokens,
                                onClick = { onSelectPage(index) }
                            )
                        }
                    }
                }
            }

            // 2. Dynamic Battery Rings Stage (Section F + Section H)
            AnimatedContent(
                targetState = stageMode,
                transitionSpec = {
                    MotionTokens.elementEnterTransition()
                        .togetherWith(MotionTokens.elementExitTransition())
                        .using(
                            SizeTransform(
                                clip = false,
                                sizeAnimationSpec = { _, _ -> MotionTokens.SoftIntSizeSpring }
                            )
                        )
                },
                label = "hero_ring_stage_mode"
            ) { mode ->
                when (mode) {
                    HeroStageMode.SPEAKER, HeroStageMode.HEADPHONES -> {
                        val isSpeaker = mode == HeroStageMode.SPEAKER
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
                    }

                    HeroStageMode.TWS_EARBUDS -> {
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
                }
            }

            // 3. Grouped Device Title & Subtitle
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                AnimatedContent(
                    targetState = titleText,
                    transitionSpec = {
                        fadeIn(animationSpec = MotionTokens.ElementEnterAlphaTween)
                            .togetherWith(fadeOut(animationSpec = MotionTokens.ElementExitTween))
                    },
                    label = "hero_device_title"
                ) { text ->
                    Text(
                        text = text,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = tokens.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                AnimatedContent(
                    targetState = subtitleText,
                    transitionSpec = {
                        fadeIn(animationSpec = MotionTokens.ElementEnterAlphaTween)
                            .togetherWith(fadeOut(animationSpec = MotionTokens.ElementExitTween))
                    },
                    label = "hero_device_subtitle"
                ) { text ->
                    Text(
                        text = text,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = tokens.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun ConnectedStatusDot(glowColor: Color) {
    // Scoped strictly to connected state; reads State<Float> in graphicsLayer (zero recomposition).
    val glowTransition = rememberInfiniteTransition(label = "connected_dot_glow")
    val glowAlphaState = glowTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_alpha"
    )
    val glowScaleState = glowTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_scale"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(12.dp)
    ) {
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val s = glowScaleState.value
                    scaleX = s
                    scaleY = s
                    alpha = glowAlphaState.value
                }
                .drawWithCache {
                    val radius = size.minDimension * 0.5f
                    if (radius <= 0f) {
                        return@drawWithCache onDrawBehind {}
                    }
                    val glowCenter = Offset(size.width * 0.5f, size.height * 0.5f)
                    val glowBrush = Brush.radialGradient(
                        colors = listOf(glowColor.copy(alpha = 0.65f), Color.Transparent),
                        center = glowCenter,
                        radius = radius
                    )
                    onDrawBehind {
                        drawCircle(brush = glowBrush, radius = radius, center = glowCenter)
                    }
                }
        )
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(glowColor)
        )
    }
}

@Composable
private fun PaginationDot(
    isSelected: Boolean,
    tokens: SpatialGlassTokens,
    onClick: () -> Unit
) {
    val dotWidth by animateDpAsState(
        targetValue = if (isSelected) 16.dp else 5.dp,
        animationSpec = MotionTokens.firmSpring(),
        label = "pagination_dot_width"
    )
    val dotColor by animateColorAsState(
        targetValue = if (isSelected) {
            tokens.accentEmeraldHighlight
        } else {
            tokens.textMuted.copy(alpha = 0.45f)
        },
        animationSpec = MotionTokens.ToggleColorTween,
        label = "pagination_dot_color"
    )
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .height(5.dp)
            .width(dotWidth)
            .spatialPressScale(interactionSource = interactionSource)
            .clip(CircleShape)
            .background(dotColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    )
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
    // Keep as State<Float> read strictly in onDrawBehind so progress ticks never recompose.
    val animatedProgressState = animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = MotionTokens.SmoothProgressFloatSpring,
        label = "ring_progress_$label"
    )

    val (targetStartColor, targetEndColor) = dynamicBatteryGradient(percent, tokens)
    val startColorState = animateColorAsState(
        targetValue = targetStartColor,
        animationSpec = MotionTokens.ToggleColorTween,
        label = "ring_start_color_$label"
    )
    val endColorState = animateColorAsState(
        targetValue = targetEndColor,
        animationSpec = MotionTokens.ToggleColorTween,
        label = "ring_end_color_$label"
    )
    val glyphColorState = animateColorAsState(
        targetValue = if (percent != null) {
            tokens.textPrimary
        } else {
            tokens.textPrimary.copy(alpha = 0.45f)
        },
        animationSpec = MotionTokens.ToggleColorTween,
        label = "ring_glyph_color_$label"
    )
    val caseLedColorState = animateColorAsState(
        targetValue = if (percent != null) {
            targetEndColor
        } else {
            tokens.textMuted.copy(alpha = 0.45f)
        },
        animationSpec = MotionTokens.ToggleColorTween,
        label = "case_glyph_led_$label"
    )

    val innerCutoutColor = if (tokens.isDark) Color(0xFF0A0F0D) else Color(0xFFDCE6E2)
    val innerSizeDp = (ringSizeDp * 0.74f).toInt()
    val trackColor = tokens.glassBorderOuter

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(ringSizeDp.dp)
                .clip(CircleShape)
                .background(tokens.glassRecessedWell)
                .border(1.dp, trackColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val strokeWidth = 5.dp.toPx()
                        val inset = strokeWidth / 2f + 1.dp.toPx()
                        val arcSize = Size(
                            (size.width - inset * 2f).coerceAtLeast(0f),
                            (size.height - inset * 2f).coerceAtLeast(0f)
                        )
                        val topLeft = Offset(inset, inset)
                        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        val gradEnd = Offset(size.width, size.height)

                        // Lazily cache diagonal gradient; rebuild only if threshold colors change.
                        var cachedStart = Color.Unspecified
                        var cachedEnd = Color.Unspecified
                        var cachedBrush: Brush? = null

                        onDrawBehind {
                            drawArc(
                                color = trackColor,
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = stroke
                            )

                            val currentProgress = animatedProgressState.value
                            if (currentProgress > 0.001f) {
                                val startCol = startColorState.value
                                val endCol = endColorState.value
                                val arcBrush = if (
                                    startCol == cachedStart &&
                                    endCol == cachedEnd &&
                                    cachedBrush != null
                                ) {
                                    cachedBrush!!
                                } else {
                                    cachedStart = startCol
                                    cachedEnd = endCol
                                    Brush.linearGradient(
                                        colors = listOf(startCol, endCol),
                                        start = Offset.Zero,
                                        end = gradEnd
                                    ).also { cachedBrush = it }
                                }

                                drawArc(
                                    brush = arcBrush,
                                    startAngle = -90f,
                                    sweepAngle = 360f * currentProgress,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = stroke
                                )
                            }
                        }
                    }
            )

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(innerSizeDp.dp)
            ) {
                when (kind) {
                    HeroSlotKind.LEFT_EARBUD -> LeftEarbudGlyph(
                        colorState = glyphColorState,
                        accentColor = innerCutoutColor,
                        modifier = Modifier.size(30.dp)
                    )
                    HeroSlotKind.RIGHT_EARBUD -> RightEarbudGlyph(
                        colorState = glyphColorState,
                        accentColor = innerCutoutColor,
                        modifier = Modifier.size(30.dp)
                    )
                    HeroSlotKind.CHARGING_CASE -> ChargingCaseGlyph(
                        colorState = glyphColorState,
                        seamColor = innerCutoutColor,
                        ledColorState = caseLedColorState,
                        modifier = Modifier.size(30.dp)
                    )
                    HeroSlotKind.HEADPHONES -> Icon(
                        imageVector = Icons.Rounded.Headphones,
                        contentDescription = "Headphones",
                        tint = glyphColorState.value,
                        modifier = Modifier.size(30.dp)
                    )
                    HeroSlotKind.SPEAKER -> Icon(
                        imageVector = Icons.Rounded.Speaker,
                        contentDescription = "Speaker",
                        tint = glyphColorState.value,
                        modifier = Modifier.size(30.dp)
                    )
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = isCharging,
                    enter = MotionTokens.elementEnterTransition(),
                    exit = MotionTokens.elementExitTransition(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(2.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (tokens.isDark) Color(0xFF0E1512) else Color.White,
                        modifier = Modifier.size(15.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = "Charging",
                            tint = endColorState.value,
                            modifier = Modifier.padding(1.dp)
                        )
                    }
                }
            }
        }

        // Actual numeric battery readout updates immediately; only visual ring interpolates.
        Text(
            text = if (percent != null) "$percent%" else "--%",
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold,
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
    colorState: State<Color>,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Spacer(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val pivot = Offset(w * 0.44f, h * 0.45f)
            val stemTopLeft = Offset(w * 0.34f, h * 0.38f)
            val stemSize = Size(w * 0.17f, h * 0.50f)
            val stemCorner = CornerRadius(w * 0.085f, w * 0.085f)
            val slotTopLeft = Offset(w * 0.405f, h * 0.50f)
            val slotSize = Size(w * 0.035f, h * 0.24f)
            val slotCorner = CornerRadius(w * 0.02f, w * 0.02f)
            val slotColor = accentColor.copy(alpha = 0.55f)
            val headTopLeft = Offset(w * 0.28f, h * 0.14f)
            val headSize = Size(w * 0.42f, h * 0.38f)
            val tipTopLeft = Offset(w * 0.56f, h * 0.19f)
            val tipSize = Size(w * 0.24f, h * 0.28f)
            val sensorRadius = w * 0.045f
            val sensorCenter = Offset(w * 0.44f, h * 0.31f)

            onDrawBehind {
                val glyphColor = colorState.value
                rotate(degrees = 14f, pivot = pivot) {
                    drawRoundRect(
                        color = glyphColor,
                        topLeft = stemTopLeft,
                        size = stemSize,
                        cornerRadius = stemCorner
                    )
                    drawRoundRect(
                        color = slotColor,
                        topLeft = slotTopLeft,
                        size = slotSize,
                        cornerRadius = slotCorner
                    )
                }
                drawOval(color = glyphColor, topLeft = headTopLeft, size = headSize)
                drawOval(color = glyphColor, topLeft = tipTopLeft, size = tipSize)
                drawCircle(color = accentColor, radius = sensorRadius, center = sensorCenter)
            }
        }
    )
}

@Composable
private fun RightEarbudGlyph(
    colorState: State<Color>,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Spacer(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val pivot = Offset(w * 0.56f, h * 0.45f)
            val stemTopLeft = Offset(w * 0.49f, h * 0.38f)
            val stemSize = Size(w * 0.17f, h * 0.50f)
            val stemCorner = CornerRadius(w * 0.085f, w * 0.085f)
            val slotTopLeft = Offset(w * 0.56f, h * 0.50f)
            val slotSize = Size(w * 0.035f, h * 0.24f)
            val slotCorner = CornerRadius(w * 0.02f, w * 0.02f)
            val slotColor = accentColor.copy(alpha = 0.55f)
            val headTopLeft = Offset(w * 0.30f, h * 0.14f)
            val headSize = Size(w * 0.42f, h * 0.38f)
            val tipTopLeft = Offset(w * 0.20f, h * 0.19f)
            val tipSize = Size(w * 0.24f, h * 0.28f)
            val sensorRadius = w * 0.045f
            val sensorCenter = Offset(w * 0.56f, h * 0.31f)

            onDrawBehind {
                val glyphColor = colorState.value
                rotate(degrees = -14f, pivot = pivot) {
                    drawRoundRect(
                        color = glyphColor,
                        topLeft = stemTopLeft,
                        size = stemSize,
                        cornerRadius = stemCorner
                    )
                    drawRoundRect(
                        color = slotColor,
                        topLeft = slotTopLeft,
                        size = slotSize,
                        cornerRadius = slotCorner
                    )
                }
                drawOval(color = glyphColor, topLeft = headTopLeft, size = headSize)
                drawOval(color = glyphColor, topLeft = tipTopLeft, size = tipSize)
                drawCircle(color = accentColor, radius = sensorRadius, center = sensorCenter)
            }
        }
    )
}

@Composable
private fun ChargingCaseGlyph(
    colorState: State<Color>,
    seamColor: Color,
    ledColorState: State<Color>,
    modifier: Modifier = Modifier
) {
    Spacer(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val bodyLeft = w * 0.16f
            val bodyTop = h * 0.20f
            val bodyWidth = w * 0.68f
            val bodyHeight = h * 0.60f
            val bodyTopLeft = Offset(bodyLeft, bodyTop)
            val bodySize = Size(bodyWidth, bodyHeight)
            val bodyCorner = CornerRadius(w * 0.24f, w * 0.24f)

            val seamY = bodyTop + bodyHeight * 0.36f
            val seamStart = Offset(bodyLeft + w * 0.02f, seamY)
            val seamEnd = Offset(bodyLeft + bodyWidth - w * 0.02f, seamY)
            val seamStrokeWidth = 2.dp.toPx()

            val notchTopLeft = Offset(w * 0.41f, seamY - 1.dp.toPx())
            val notchSize = Size(w * 0.18f, 3.dp.toPx())
            val notchCorner = CornerRadius(2.dp.toPx(), 2.dp.toPx())

            val ledRadius = w * 0.045f
            val ledCenter = Offset(w * 0.50f, seamY + bodyHeight * 0.28f)

            onDrawBehind {
                drawRoundRect(
                    color = colorState.value,
                    topLeft = bodyTopLeft,
                    size = bodySize,
                    cornerRadius = bodyCorner
                )
                drawLine(
                    color = seamColor,
                    start = seamStart,
                    end = seamEnd,
                    strokeWidth = seamStrokeWidth
                )
                drawRoundRect(
                    color = seamColor,
                    topLeft = notchTopLeft,
                    size = notchSize,
                    cornerRadius = notchCorner
                )
                drawCircle(
                    color = ledColorState.value,
                    radius = ledRadius,
                    center = ledCenter
                )
            }
        }
    )
}

private fun dynamicBatteryGradient(percent: Int?, tokens: SpatialGlassTokens): Pair<Color, Color> {
    if (percent == null) {
        val muted = tokens.textMuted.copy(alpha = 0.35f)
        return muted to muted
    }
    return when {
        percent > 50 -> Color(0xFF10B981) to Color(0xFF34D399)
        percent > 20 -> Color(0xFFF59E0B) to Color(0xFFFACC15)
        else -> Color(0xFFDC2626) to Color(0xFFF87171)
    }
}