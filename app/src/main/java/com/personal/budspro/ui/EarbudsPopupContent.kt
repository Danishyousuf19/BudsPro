package com.personal.budspro.ui

import android.view.Surface
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.budspro.data.EarbudStatus
import com.personal.budspro.data.PopupConfig
import kotlin.math.abs
import kotlin.math.roundToInt

private data class BatteryRingItem(
    val label: String,
    val subtitle: String,
    val percent: Int
)

@Composable
fun EarbudsPopupContent(
    status: EarbudStatus,
    config: PopupConfig,
    displayRotation: Int = Surface.ROTATION_0,
    isVisible: Boolean = true,
    onDismiss: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val density = LocalDensity.current
    val isLandscape = displayRotation == Surface.ROTATION_90 || displayRotation == Surface.ROTATION_270

    var hasEntered by remember { mutableStateOf(false) }
    var rawDragOffset by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var cardWidthPx by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) { hasEntered = true }

    val targetVisible = isVisible && hasEntered
    val slideProgress by animateFloatAsState(
        targetValue = if (targetVisible) 1f else 0f,
        animationSpec = if (targetVisible) {
            spring(
                dampingRatio = 0.82f,
                stiffness = Spring.StiffnessMediumLow
            )
        } else {
            tween(
                durationMillis = 260,
                easing = FastOutSlowInEasing
            )
        },
        label = "popup_slide"
    )

    val currentDragOffset by animateFloatAsState(
        targetValue = rawDragOffset,
        animationSpec = if (isDragging) {
            snap()
        } else {
            spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)
        },
        label = "popup_drag"
    )

    val verticalTravelPx = with(density) { (config.heightDp + 36).dp.toPx() }
    val horizontalTravelPx = if (cardWidthPx > 0f) {
        cardWidthPx + with(density) { 32.dp.toPx() }
    } else {
        with(density) { (config.heightDp + 32).dp.toPx() }
    }

    val cardShape = RoundedCornerShape(config.cornerRadiusDp.dp)

    // Dark mode: untouched AMOLED obsidian glass
    // Light mode: cool platinum frosted acrylic gradient for crisp contrast with white earbuds
    val glassBackground = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF0E0E10).copy(alpha = 0.94f),
                Color(0xFF050506).copy(alpha = 0.96f),
                Color(0xFF000000).copy(alpha = 0.98f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFFF5F8FC).copy(alpha = 0.95f),
                Color(0xF2F1F1F1).copy(alpha = 0.92f),
                Color(0xFFDCE3EC).copy(alpha = 0.93f)
            )
        )
    }

    val topFrostSheen = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.09f),
                Color.Transparent
            )
        )
    } else {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to Color.White.copy(alpha = 0.82f),
                0.35f to Color.White.copy(alpha = 0.25f),
                1.00f to Color.Transparent
            )
        )
    }

    // Diagonal 2-opposite-corner glass border for both dark & light modes
    val borderBrush = if (isDark) {
        Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color.White.copy(alpha = 0.34f),
                0.18f to Color.White.copy(alpha = 0.08f),
                0.32f to Color.White.copy(alpha = 0.015f),
                0.68f to Color.White.copy(alpha = 0.015f),
                0.82f to Color.White.copy(alpha = 0.08f),
                1.00f to Color.White.copy(alpha = 0.34f)
            ),
            start = Offset.Zero,


            end = Offset.Infinite
        )
    } else {
        Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFF1E293B).copy(alpha = 0.85f),
                0.22f to Color(0xFF334155).copy(alpha = 0.55f),
                0.38f to Color(0xFF64748B).copy(alpha = 0.14f),
                0.62f to Color(0xFF64748B).copy(alpha = 0.14f),
                0.78f to Color(0xFF334155).copy(alpha = 0.55f),
                1.00f to Color(0xFF1E293B).copy(alpha = 0.85f)
            ),
            start = Offset.Zero,
            end = Offset.Infinite
        )
    }

    // Dark mode uses subtle black edge depth; light mode uses luminous white glass bevel
    val innerEdgeShadowColor = if (isDark) {
        Color.Black.copy(alpha = 0.16f)
    } else {
        Color.White.copy(alpha = 0.45f)
    }
    val innerRimHairlineColor = if (isDark) {
        Color.Black.copy(alpha = 0.22f)
    } else {
        Color.White.copy(alpha = 0.88f)
    }

    val primaryTextColor = if (isDark) Color(0xFFF5F5F7) else Color(0xFF0F172A)
    val secondaryTextColor = if (isDark) Color(0xFF9E9EA8) else Color(0xFF475569)
    val connectedAccent = if (isDark) Color(0xFF34D399) else Color(0xFF15803D)
    val handleColor = if (isDark) Color.White.copy(alpha = 0.26f) else Color(0xFF334155).copy(alpha = 0.24f)

    val batteryItems = remember(status) {
        if (status.isPreview) {
            listOf(
                BatteryRingItem("Left", "Connected", status.leftBattery ?: 85),
                BatteryRingItem("Right", "Connected", status.rightBattery ?: 90),
                BatteryRingItem("Case", "Connected", status.caseBattery ?: 95)
            )
        } else {
            val individual = buildList {
                status.leftBattery?.let { add(BatteryRingItem("Left", "Connected", it)) }
                status.rightBattery?.let { add(BatteryRingItem("Right", "Connected", it)) }
                status.caseBattery?.let { add(BatteryRingItem("Case", "Connected", it)) }
            }
            when {
                individual.isNotEmpty() -> individual
                status.unifiedBattery != null -> listOf(
                    BatteryRingItem(
                        label = status.singleRingLabel,
                        subtitle = if (status.isCharging) "Charging" else "Connected",
                        percent = status.unifiedBattery
                    )
                )
                else -> emptyList()
            }
        }
    }

    val hasLowBattery = batteryItems.any { it.percent <= 20 }
    val dragFade = (1f - (abs(currentDragOffset) / 260f).coerceIn(0f, 1f))

    val dragGestureModifier = if (isLandscape) {
        Modifier.pointerInput(displayRotation) {
            detectHorizontalDragGestures(
                onDragStart = { isDragging = true },
                onHorizontalDrag = { change, dragAmount ->
                    change.consume()
                    rawDragOffset = if (displayRotation == Surface.ROTATION_90) {
                        // Charging port on right: swipe right to dismiss
                        (rawDragOffset + dragAmount).coerceAtLeast(-16f)
                    } else {
                        // Charging port on left: swipe left to dismiss
                        (rawDragOffset + dragAmount).coerceAtMost(16f)
                    }
                },
                onDragEnd = {
                    isDragging = false
                    val shouldDismiss = if (displayRotation == Surface.ROTATION_90) {
                        rawDragOffset > 65f
                    } else {
                        rawDragOffset < -65f
                    }
                    if (shouldDismiss) onDismiss() else rawDragOffset = 0f
                },
                onDragCancel = {
                    isDragging = false
                    rawDragOffset = 0f
                }
            )
        }
    } else {
        Modifier.pointerInput(displayRotation) {
            detectVerticalDragGestures(
                onDragStart = { isDragging = true },
                onVerticalDrag = { change, dragAmount ->
                    change.consume()
                    rawDragOffset = if (displayRotation == Surface.ROTATION_180) {
                        (rawDragOffset + dragAmount).coerceAtMost(16f)
                    } else {
                        (rawDragOffset + dragAmount).coerceAtLeast(-16f)
                    }
                },
                onDragEnd = {
                    isDragging = false
                    val shouldDismiss = if (displayRotation == Surface.ROTATION_180) {
                        rawDragOffset < -65f
                    } else {
                        rawDragOffset > 65f
                    }
                    if (shouldDismiss) onDismiss() else rawDragOffset = 0f
                },
                onDragCancel = {
                    isDragging = false
                    rawDragOffset = 0f
                }
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { cardWidthPx = it.width.toFloat() }
            .offset {
                val activeDrag = currentDragOffset * slideProgress
                when (displayRotation) {
                    Surface.ROTATION_90 -> {
                        val hiddenX = (1f - slideProgress) * horizontalTravelPx
                        IntOffset((hiddenX + activeDrag).roundToInt(), 0)
                    }
                    Surface.ROTATION_270 -> {
                        val hiddenX = (1f - slideProgress) * horizontalTravelPx
                        IntOffset((-hiddenX + activeDrag).roundToInt(), 0)
                    }
                    Surface.ROTATION_180 -> {
                        val hiddenY = (1f - slideProgress) * verticalTravelPx
                        IntOffset(0, (-hiddenY + activeDrag).roundToInt())
                    }
                    else -> {
                        val hiddenY = (1f - slideProgress) * verticalTravelPx
                        IntOffset(0, (hiddenY + activeDrag).roundToInt())
                    }
                }
            }
            .graphicsLayer {
                alpha = (slideProgress * dragFade).coerceIn(0f, 1f)
            }
            .clip(cardShape)
            .background(glassBackground)
            .background(topFrostSheen)
            .drawWithContent {
                drawContent()

                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to innerEdgeShadowColor,
                            0.09f to Color.Transparent,
                            0.91f to Color.Transparent,
                            1.00f to innerEdgeShadowColor
                        )
                    )
                )
                drawRect(
                    brush = Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.00f to innerEdgeShadowColor,
                            0.07f to Color.Transparent,
                            0.93f to Color.Transparent,
                            1.00f to innerEdgeShadowColor
                        )
                    )
                )

                val insetPx = 1.dp.toPx()
                drawRoundRect(
                    color = innerRimHairlineColor,
                    topLeft = Offset(insetPx, insetPx),
                    size = Size(size.width - insetPx * 2f, size.height - insetPx * 2f),
                    cornerRadius = CornerRadius(
                        (config.cornerRadiusDp.dp.toPx() - insetPx).coerceAtLeast(0f)
                    ),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
            .border(width = 1.2.dp, brush = borderBrush, shape = cardShape)
            .then(dragGestureModifier)
            .padding(
                horizontal = if (isLandscape) 12.dp else 16.dp,
                vertical = if (isLandscape) 12.dp else 10.dp
            )
    ) {
        if (isLandscape) {
            // Landscape: Top-to-bottom stacked layout inside the 90%-short-edge tall card
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (displayRotation == Surface.ROTATION_90) {
                    // Inner edge handle on left when card is anchored to right edge
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(36.dp)
                            .clip(CircleShape)
                            .background(handleColor)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Top
                ) {
                    // 1. Top: Device Name & Connection Status
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                    ) {
                        Text(
                            text = status.deviceName,
                            color = primaryTextColor,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            textAlign = TextAlign.Center,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (status.isPreview) "Preview Mode" else "Connected",
                            color = connectedAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // 2. Middle: Earbuds & Charging Case Artwork
                    Box(
                        modifier = Modifier
                            .width(168.dp)
                            .height(190.dp)
                            .padding(top = 0.dp, bottom = 20.dp)
                            .then(
                                if (!isDark) {
                                    Modifier.background(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                Color(0xFF64748B).copy(alpha = 0.14f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                                } else {
                                    Modifier
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        AppleEarbudsCanvas(
                            isLowBattery = hasLowBattery,
                            isCharging = status.isCharging,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer{
                                    scaleX=1.3f
                                    scaleY=1.3f
                                }
                        )
                    }

                    // 3. Bottom: Battery Information
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            batteryItems.size >= 2 -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    batteryItems.forEach { item ->
                                        VerticalBatteryRingTile(
                                            item = item,
                                            isDark = isDark,
                                            primaryTextColor = primaryTextColor,
                                            secondaryTextColor = secondaryTextColor
                                        )
                                    }
                                }
                            }

                            batteryItems.size == 1 -> {
                                BatteryRingRow(
                                    item = batteryItems.first(),
                                    isDark = isDark,
                                    primaryTextColor = primaryTextColor,
                                    secondaryTextColor = secondaryTextColor,
                                    compact = false
                                )
                            }

                            else -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (isDark) Color.White.copy(alpha = 0.08f)
                                            else Color(0xFF0F172A).copy(alpha = 0.06f)
                                        )
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.BluetoothConnected,
                                        contentDescription = null,
                                        tint = connectedAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Connected",
                                        color = primaryTextColor,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                if (displayRotation == Surface.ROTATION_270) {
                    // Inner edge handle on right when card is anchored to left edge
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(36.dp)
                            .clip(CircleShape)
                            .background(handleColor)
                    )
                }
            }
        } else {
            // Portrait / Inverted Portrait: Original side-by-side layout
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (displayRotation != Surface.ROTATION_180) {
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(handleColor)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }

                Text(
                    text = status.deviceName,
                    color = primaryTextColor,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = if (status.isPreview) "Preview Mode" else "Connected",
                    color = connectedAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(0.48f)
                            .fillMaxHeight()
                            .then(
                                if (!isDark) {
                                    Modifier.background(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                Color(0xFF64748B).copy(alpha = 0.14f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                                } else {
                                    Modifier
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        AppleEarbudsCanvas(
                            isLowBattery = hasLowBattery,
                            isCharging = status.isCharging,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Box(
                        modifier = Modifier
                            .weight(0.52f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            batteryItems.size >= 2 -> {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    horizontalAlignment = Alignment.Start
                                ) {
                                    batteryItems.forEach { item ->
                                        BatteryRingRow(
                                            item = item,
                                            isDark = isDark,
                                            primaryTextColor = primaryTextColor,
                                            secondaryTextColor = secondaryTextColor,
                                            compact = true
                                        )
                                    }
                                }
                            }

                            batteryItems.size == 1 -> {
                                BatteryRingRow(
                                    item = batteryItems.first(),
                                    isDark = isDark,
                                    primaryTextColor = primaryTextColor,
                                    secondaryTextColor = secondaryTextColor,
                                    compact = false
                                )
                            }

                            else -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (isDark) Color.White.copy(alpha = 0.08f)
                                            else Color(0xFF0F172A).copy(alpha = 0.06f)
                                        )
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.BluetoothConnected,
                                        contentDescription = null,
                                        tint = connectedAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Audio Connected",
                                        color = primaryTextColor,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                if (displayRotation == Surface.ROTATION_180) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(handleColor)
                    )
                }
            }
        }
    }
}

@Composable
private fun VerticalBatteryRingTile(
    item: BatteryRingItem,
    isDark: Boolean,
    primaryTextColor: Color,
    secondaryTextColor: Color
) {
    var animated by remember { mutableStateOf(false) }
    LaunchedEffect(item.percent) { animated = true }

    val sweepProgress by animateFloatAsState(
        targetValue = if (animated) (item.percent.coerceIn(0, 100) / 100f) else 0f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "tile_ring_${item.label}"
    )

    val ringColor = when {
        item.percent <= 20 -> Color(0xFFEF4444)
        item.percent <= 40 -> Color(0xFFF59E0B)
        else -> if (isDark) Color(0xFF34D399) else Color(0xFF16A34A)
    }
    val trackColor = if (isDark) {
        Color.White.copy(alpha = 0.16f)
    } else {
        Color(0xFF334155).copy(alpha = 0.16f)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier.size(40.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                drawArc(
                    color = trackColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = stroke
                )
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * sweepProgress,
                    useCenter = false,
                    style = stroke
                )
            }
            Text(
                text = "${item.percent}%",
                color = primaryTextColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = item.label,
            color = secondaryTextColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun BatteryRingRow(
    item: BatteryRingItem,
    isDark: Boolean,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    compact: Boolean
) {
    var animated by remember { mutableStateOf(false) }
    LaunchedEffect(item.percent) { animated = true }

    val sweepProgress by animateFloatAsState(
        targetValue = if (animated) (item.percent.coerceIn(0, 100) / 100f) else 0f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "ring_${item.label}"
    )

    val ringSize = if (compact) 38.dp else 54.dp
    val strokeWidth = if (compact) 3.dp else 4.dp
    val ringColor = when {
        item.percent <= 20 -> Color(0xFFEF4444)
        item.percent <= 40 -> Color(0xFFF59E0B)
        else -> if (isDark) Color(0xFF34D399) else Color(0xFF16A34A)
    }
    val trackColor = if (isDark) {
        Color.White.copy(alpha = 0.16f)
    } else {
        Color(0xFF334155).copy(alpha = 0.16f)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier.size(ringSize),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round)
                drawArc(
                    color = trackColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = stroke
                )
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * sweepProgress,
                    useCenter = false,
                    style = stroke
                )
            }
            Text(
                text = "${item.percent}%",
                color = primaryTextColor,
                fontSize = if (compact) 10.sp else 13.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Column {
            Text(
                text = item.label,
                color = primaryTextColor,
                fontSize = if (compact) 13.sp else 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = item.subtitle,
                color = secondaryTextColor,
                fontSize = if (compact) 10.sp else 12.sp
            )
        }
    }
}
