package com.personal.budspro.ui

import android.os.Build
import android.view.Surface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.budspro.R
import com.personal.budspro.data.EarbudStatus
import com.personal.budspro.data.PopupConfig
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private data class BatteryRingItem(
    val label: String,
    val subtitle: String,
    val percent: Int
)

private enum class TouchZone { LEFT, BOTH, RIGHT }

/**
- Reference defaults matching your external overlay window sizing.
- Used as safe fallbacks if PopupConfig ever supplies <= 0 values.
 */
object EarbudsPopupDefaults {
    const val WIDTH_FRACTION = 0.92f
    const val HEIGHT_DP = 260
    const val CORNER_RADIUS_DP = 42
}

/**
- Alignment, 3-zone touch, and animation constants calibrated to your assets in res/drawable-nodpi/:
- - earbuds_case.png: 2040 x 1560 (horizontal open case)
- - earbud_left.png:  1624 x 1624 (stem L sits left of center)
- - earbud_right.png: 1624 x 1624 (stem R sits right of center)
 */
private object EarbudsArtworkMetrics {
    const val CASE_ASPECT_RATIO = 2040f / 1560f   // ~1.3077f
    const val CASE_RIM_Y_FRAC = 0.416f            // Straight horizontal front rim clip line

    // Case LED coordinates (normalized to case image bounds)
    const val CASE_LED_X_FRAC = 0.500f
    const val CASE_LED_Y_FRAC = 0.562f

    // Actual vertical stem center inside each 1:1 cropped earbud PNG
    const val LEFT_BUD_STEM_X_FRAC = 0.422f
    const val RIGHT_BUD_STEM_X_FRAC = 0.578f

    // Target stem center X inside the case width (lines ear tips up inside lid hollows)
    const val LEFT_BUD_SLOT_X_FRAC = 0.255f
    const val RIGHT_BUD_SLOT_X_FRAC = 0.745f

    // 3 equal horizontal touch zones across the case width: Left / Mid (both) / Right
    const val TOUCH_ZONE_LEFT_END_FRAC = 1f / 3f
    const val TOUCH_ZONE_RIGHT_START_FRAC = 2f / 3f

    // Sizing & subtle vertical lift relative to case height
    const val BUD_HEIGHT_TO_CASE_HEIGHT = 0.58f
    const val BUD_SEATED_TOP_Y_FRAC = 0.055f      // Resting/seated top Y inside lid cavity
    const val POP_UP_TRAVEL_FRAC = 0.12f          // Subtle lift so stem stays behind rim
    const val POP_UP_SCALE_DELTA = 0.03f          // Gentle forward scale during lift
    const val POP_UP_TILT_DEG = 1.4f              // Subtle tilt while lifting
    const val MANUAL_DRAG_SPAN_FRAC = 0.30f       // Finger drag travel for 0f -> 1f manual lift
    const val MIN_MANUAL_PUSH_IN = -0.22f         // Slight tactile downward press into socket

    // Smooth critically damped return spring (zero bounce, gentle magnetic settle)
    const val RELEASE_RETURN_STIFFNESS = 120f
    const val RELEASE_VISIBILITY_THRESHOLD = 0.001f
    const val AUTO_RESUME_DELAY_MS = 700L

    // Extra padding inside the stage so lifted buds & drop shadows never clip in any orientation
    const val STAGE_TOP_HEADROOM_FRAC = 0.16f
    const val STAGE_BOTTOM_SHADOW_FRAC = 0.11f
    const val STAGE_SIDE_SHADOW_FRAC = 0.06f
    const val STAGE_TOTAL_HEIGHT_FRAC =
        STAGE_TOP_HEADROOM_FRAC + 1f + STAGE_BOTTOM_SHADOW_FRAC
    const val STAGE_TOTAL_WIDTH_FRAC =
        CASE_ASPECT_RATIO * (1f + STAGE_SIDE_SHADOW_FRAC * 2f)

    // Right earbud auto-animates; left stays seated unless touched/dragged
    const val ANIMATE_LEFT_BUD = false
    const val ANIMATE_RIGHT_BUD = true
}

@Composable
fun EarbudsPopupContent(
    status: EarbudStatus,
    config: PopupConfig,
    displayRotation: Int = Surface.ROTATION_0,
    isVisible: Boolean = true,
    manualLiftProgress: Float? = null,
    onDismiss: () -> Unit
) {
    val glassTuning = LocalGlassTuning.current
    val systemDark = isSystemInDarkTheme()
    val isDark = glassTuning.themeMode.resolveDark(systemDark)
    val tokens = rememberSpatialGlassTokens(isDark = isDark, tuning = glassTuning)
    val density = LocalDensity.current
    val isLandscape = displayRotation == Surface.ROTATION_90 || displayRotation == Surface.ROTATION_270

    val resolvedHeightDp = if (config.heightDp > 0) config.heightDp else EarbudsPopupDefaults.HEIGHT_DP
    val resolvedCornerRadiusDp =
        if (config.cornerRadiusDp > 0) config.cornerRadiusDp else EarbudsPopupDefaults.CORNER_RADIUS_DP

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
                dampingRatio = 0.84f,
                stiffness = 550f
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

    val verticalTravelPx = with(density) { (resolvedHeightDp + 36).dp.toPx() }
    val horizontalTravelPx = if (cardWidthPx > 0f) {
        cardWidthPx + with(density) { 32.dp.toPx() }
    } else {
        with(density) { (resolvedHeightDp + 32).dp.toPx() }
    }

    val cardShape = RoundedCornerShape(resolvedCornerRadiusDp.dp)

    // Full-card drop shadow tuned per theme (applied before clip so outer shadow shows on all sides)
    val cardShadowColor = if (isDark) {
        Color.Black.copy(alpha = 0.56f)
    } else {
        Color(0xFF183462).copy(alpha = 0.22f)
    }
    val cardMaxShadowPx = with(density) { (if (isDark) 20.dp else 16.dp).toPx() }

    // Noise blur grain texture generator for frosted glass feel
    val noiseGrainTexture = rememberNoiseGrainTexture()
    val noiseShader = remember(noiseGrainTexture) {
        ImageShader(noiseGrainTexture, TileMode.Repeated, TileMode.Repeated)
    }
    val noisePaint = remember(noiseShader, isDark) {
        Paint().apply {
            shader = noiseShader
            alpha = if (isDark) 0.38f else 0.24f
        }
    }

    // Realistic Liquid Glass surface (reduced transparency & deep blackish obsidian tint in dark mode)
    val rawPopupAlpha = glassTuning.resolvedPopupOpacity(isDark)
    val popupAlpha = if (isDark) rawPopupAlpha.coerceIn(0.965f, 0.985f) else rawPopupAlpha.coerceIn(0.93f, 0.96f)
    val glassBackground = if (isDark) {
        // Light-to-dark gradient from bottom to top (bottom: lighter 0xFF121620, top: darker 0xFF05070D)
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF05070D).copy(alpha = (popupAlpha + 0.010f).coerceAtMost(0.99f)),
                Color(0xFF0A0C14).copy(alpha = popupAlpha),
                Color(0xFF121620).copy(alpha = (popupAlpha + 0.010f).coerceAtMost(0.99f))
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFFFFFFFF).copy(alpha = (popupAlpha + 0.04f).coerceAtMost(0.98f)),
                Color(0xFFF0F5FC).copy(alpha = popupAlpha),
                Color(0xFFE3ECF9).copy(alpha = (popupAlpha + 0.03f).coerceAtMost(0.98f))
            )
        )
    }

    val specAlpha = glassTuning.resolvedSpecularAlpha(isDark)
    val topFrostSheen = if (isDark) {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to Color.White.copy(alpha = (specAlpha * 0.52f).coerceIn(0f, 0.26f)),
                0.28f to Color(0xFF55D0FF).copy(alpha = (specAlpha * 0.14f).coerceIn(0f, 0.08f)),
                0.65f to Color.Transparent,
                1.00f to Color(0xFF1B76FF).copy(alpha = 0.06f)
            )
        )
    } else {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to Color.White.copy(alpha = (specAlpha * 0.90f).coerceIn(0f, 0.92f)),
                0.35f to Color.White.copy(alpha = 0.28f),
                1.00f to Color(0xFF1A75FF).copy(alpha = 0.06f)
            )
        )
    }

    // Liquid Glass Specular Border:
    // Dark mode: Vibrant pure white (Color.White) on top-left (0.00f) and bottom-right (1.00f) light corners; darker edges quietly dimmed.
    val borderAlpha = glassTuning.resolvedBorderAlpha(isDark)
    val pureWhite = Color.White
    val borderBrush = if (isDark) {
        val ghostCornerAlpha = (0.92f * borderAlpha * 1.8f).coerceIn(0.68f, 0.99f)
        val dimEdgeAlpha = (0.10f * borderAlpha).coerceIn(0.03f, 0.20f)
        val dimMidAlpha = (0.22f * borderAlpha).coerceIn(0.06f, 0.35f)
        Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to pureWhite.copy(alpha = ghostCornerAlpha),
                0.20f to pureWhite.copy(alpha = dimEdgeAlpha),
                0.38f to Color.Black.copy(alpha = dimMidAlpha),
                0.62f to Color.Black.copy(alpha = dimMidAlpha),
                0.80f to pureWhite.copy(alpha = dimEdgeAlpha),
                1.00f to pureWhite.copy(alpha = ghostCornerAlpha)
            ),
            start = Offset.Zero,
            end = Offset.Infinite
        )
    } else {
        val cornerAlpha = (0.96f * borderAlpha).coerceIn(0.30f, 1.0f)
        val oppositeCornerAlpha = (0.75f * borderAlpha).coerceIn(0.22f, 0.90f)
        val edgeAlpha = (0.62f * borderAlpha).coerceIn(0.18f, 0.85f)
        Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color.White.copy(alpha = cornerAlpha),
                0.22f to Color.White.copy(alpha = edgeAlpha),
                0.40f to Color.White.copy(alpha = oppositeCornerAlpha),
                0.60f to Color.White.copy(alpha = oppositeCornerAlpha),
                0.78f to Color.White.copy(alpha = edgeAlpha),
                1.00f to Color.White.copy(alpha = cornerAlpha)
            ),
            start = Offset.Zero,
            end = Offset.Infinite
        )
    }

    val innerEdgeShadowColor = if (isDark) {
        Color.Black.copy(alpha = 0.14f)
    } else {
        Color.White.copy(alpha = 0.45f)
    }
    val innerRimHairlineColor = if (isDark) {
        Color.White.copy(alpha = (specAlpha * 0.42f).coerceIn(0.04f, 0.20f))
    } else {
        Color.White.copy(alpha = (specAlpha * 0.92f).coerceIn(0.25f, 0.92f))
    }

    val primaryTextColor = tokens.textPrimary
    val secondaryTextColor = tokens.textSecondary
    val connectedAccent = tokens.mintText
    val handleColor = if (isDark) Color.White.copy(alpha = 0.26f) else Color(0xFF182A44).copy(alpha = 0.22f)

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
    val visibleFactor = (slideProgress * dragFade).coerceIn(0f, 1f)
    val effectiveCardDragOffset = currentDragOffset * slideProgress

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
                when (displayRotation) {
                    Surface.ROTATION_90 -> {
                        val hiddenX = (1f - slideProgress) * horizontalTravelPx
                        IntOffset((hiddenX + effectiveCardDragOffset).roundToInt(), 0)
                    }
                    Surface.ROTATION_270 -> {
                        val hiddenX = (1f - slideProgress) * horizontalTravelPx
                        IntOffset((-hiddenX + effectiveCardDragOffset).roundToInt(), 0)
                    }
                    Surface.ROTATION_180 -> {
                        val hiddenY = (1f - slideProgress) * verticalTravelPx
                        IntOffset(0, (-hiddenY + effectiveCardDragOffset).roundToInt())
                    }
                    else -> {
                        val hiddenY = (1f - slideProgress) * verticalTravelPx
                        IntOffset(0, (hiddenY + effectiveCardDragOffset).roundToInt())
                    }
                }
            }
            .graphicsLayer {
                // Full-card elevation drop shadow across all sides (before .clip)
                shadowElevation = cardMaxShadowPx * visibleFactor
                shape = cardShape
                clip = false
                ambientShadowColor = cardShadowColor
                spotShadowColor = cardShadowColor
                alpha = visibleFactor
            }
            .clip(cardShape)
            .background(glassBackground)
            .background(topFrostSheen)
            .drawWithContent {
                drawContent()

                // Draw noise blur grain texture layer (gives realistic frosted noise blur feel)
                drawIntoCanvas { canvas ->
                    canvas.drawRect(
                        rect = androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height),
                        paint = noisePaint
                    )
                }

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
                        (resolvedCornerRadiusDp.dp.toPx() - insetPx).coerceAtLeast(0f)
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
            // Landscape (ROTATION_90 & ROTATION_270): Stacked layout with adaptive artwork area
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

                    // 2. Middle: Adaptive Earbuds & Case Artwork across both landscape rotations
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(vertical = 4.dp)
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
                        EarbudsPhotoStage(
                            status = status,
                            isDark = isDark,
                            isLowBattery = hasLowBattery,
                            isCharging = status.isCharging,
                            displayRotation = displayRotation,
                            cardDragOffsetPx = effectiveCardDragOffset,
                            manualLiftProgress = manualLiftProgress,
                            modifier = Modifier.fillMaxSize()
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
            // Portrait (ROTATION_0) & Inverted Portrait (ROTATION_180): Side-by-side layout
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
                        EarbudsPhotoStage(
                            status = status,
                            isDark = isDark,
                            isLowBattery = hasLowBattery,
                            isCharging = status.isCharging,
                            displayRotation = displayRotation,
                            cardDragOffsetPx = effectiveCardDragOffset,
                            manualLiftProgress = manualLiftProgress,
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
private fun EarbudsPhotoStage(
    status: EarbudStatus,
    isDark: Boolean,
    isLowBattery: Boolean,
    isCharging: Boolean,
    displayRotation: Int,
    cardDragOffsetPx: Float,
    modifier: Modifier = Modifier,
    manualLiftProgress: Float? = null,
    animateLeftBud: Boolean = EarbudsArtworkMetrics.ANIMATE_LEFT_BUD,
    animateRightBud: Boolean = EarbudsArtworkMetrics.ANIMATE_RIGHT_BUD
) {
    val isLandscape = displayRotation == Surface.ROTATION_90 || displayRotation == Surface.ROTATION_270
    val isExternalManual = manualLiftProgress != null

    // Independent animation & manual-drag states for left and right earbuds
    val leftBudAnim = remember { Animatable(0f) }
    val rightBudAnim = remember { Animatable(0f) }

    var isDraggingLeft by remember { mutableStateOf(false) }
    var isDraggingRight by remember { mutableStateOf(false) }
    var manualLeftActive by remember { mutableStateOf(false) }
    var manualRightActive by remember { mutableStateOf(false) }
    var leftDragLift by remember { mutableFloatStateOf(0f) }
    var rightDragLift by remember { mutableFloatStateOf(0f) }

    // Live case bounds in BoxWithConstraints coordinates for accurate 3-zone hit-testing
    val latestCaseLeftInBoxPx = remember { mutableFloatStateOf(0f) }
    val latestCaseWidthPx = remember { mutableFloatStateOf(0f) }
    val latestCaseHeightPx = remember { mutableFloatStateOf(0f) }

    val smoothReturnSpec = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = EarbudsArtworkMetrics.RELEASE_RETURN_STIFFNESS,
            visibilityThreshold = EarbudsArtworkMetrics.RELEASE_VISIBILITY_THRESHOLD
        )
    }

    // Left earbud controller: drags independently, glides smoothly back to 0f on release
    LaunchedEffect(isExternalManual, manualLiftProgress, isDraggingLeft, manualLeftActive, animateLeftBud) {
        when {
            isExternalManual && animateLeftBud -> {
                leftBudAnim.animateTo(
                    targetValue = manualLiftProgress!!.coerceIn(0f, 1f),
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                        visibilityThreshold = EarbudsArtworkMetrics.RELEASE_VISIBILITY_THRESHOLD
                    )
                )
            }
            isDraggingLeft -> {
                // Live finger drag updates leftDragLift directly for zero-lag tracking
            }
            manualLeftActive -> {
                leftBudAnim.snapTo(leftDragLift)
                leftBudAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = smoothReturnSpec
                )
                if (animateLeftBud) {
                    delay(EarbudsArtworkMetrics.AUTO_RESUME_DELAY_MS)
                }
                manualLeftActive = false
            }
            animateLeftBud && !isExternalManual -> {
                while (isActive) {
                    leftBudAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 1500, easing = FastOutSlowInEasing)
                    )
                    leftBudAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 1500, easing = FastOutSlowInEasing)
                    )
                }
            }
            else -> {
                if (leftBudAnim.value != 0f) {
                    leftBudAnim.animateTo(targetValue = 0f, animationSpec = smoothReturnSpec)
                }
            }
        }
    }

    // Right earbud controller: drags independently, glides smoothly back on release, then resumes auto-loop
    LaunchedEffect(isExternalManual, manualLiftProgress, isDraggingRight, manualRightActive, animateRightBud) {
        when {
            isExternalManual && animateRightBud -> {
                rightBudAnim.animateTo(
                    targetValue = manualLiftProgress!!.coerceIn(0f, 1f),
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                        visibilityThreshold = EarbudsArtworkMetrics.RELEASE_VISIBILITY_THRESHOLD
                    )
                )
            }
            isDraggingRight -> {
                // Live finger drag updates rightDragLift directly for zero-lag tracking
            }
            manualRightActive -> {
                rightBudAnim.snapTo(rightDragLift)
                rightBudAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = smoothReturnSpec
                )
                if (animateRightBud) {
                    delay(EarbudsArtworkMetrics.AUTO_RESUME_DELAY_MS)
                }
                manualRightActive = false
            }
            animateRightBud && !isExternalManual -> {
                while (isActive) {
                    rightBudAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 1500, easing = FastOutSlowInEasing)
                    )
                    rightBudAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 1500, easing = FastOutSlowInEasing)
                    )
                }
            }
            else -> {
                if (rightBudAnim.value != 0f) {
                    rightBudAnim.animateTo(targetValue = 0f, animationSpec = smoothReturnSpec)
                }
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "earbuds_led_stage")
    val ledPulse by infiniteTransition.animateFloat(
        initialValue = 0.30f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "case_led_pulse"
    )

    val leftLift = if (isDraggingLeft) leftDragLift else leftBudAnim.value
    val rightLift = if (isDraggingRight) rightDragLift else rightBudAnim.value

    val density = LocalDensity.current
    val supportsHardwareBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val cardDragNorm = (cardDragOffsetPx / with(density) { 120.dp.toPx() }).coerceIn(-1f, 1f)

    // Divides the charging case width into 3 equal vertical zones:
    // - Left third  -> moves only the left earbud
    // - Middle third -> moves both earbuds together
    // - Right third -> moves only the right earbud
    // Swipe-to-dismiss remains untouched when dragging in the dismiss direction from rest.
    val manualBudTouchModifier = if (!isExternalManual) {
        Modifier.pointerInput(displayRotation, isLandscape) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val pointerId = down.id
                val touchSlop = viewConfiguration.touchSlop

                val caseWidth = latestCaseWidthPx.floatValue.coerceAtLeast(1f)
                val caseNormX =
                    ((down.position.x - latestCaseLeftInBoxPx.floatValue) / caseWidth).coerceIn(0f, 1f)
                val zone = when {
                    caseNormX < EarbudsArtworkMetrics.TOUCH_ZONE_LEFT_END_FRAC -> TouchZone.LEFT
                    caseNormX > EarbudsArtworkMetrics.TOUCH_ZONE_RIGHT_START_FRAC -> TouchZone.RIGHT
                    else -> TouchZone.BOTH
                }

                var totalDx = 0f
                var totalDy = 0f
                var startLeftLift = 0f
                var startRightLift = 0f
                var claimed = false
                var rejected = false

                try {
                    while (!rejected) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (!change.pressed) break
                        if (change.isConsumed && !claimed) {
                            rejected = true
                            break
                        }

                        val delta = change.positionChange()
                        if (!claimed) {
                            totalDx += delta.x
                            totalDy += delta.y
                            if (abs(totalDx) > touchSlop && abs(totalDx) > abs(totalDy)) {
                                rejected = true
                                break
                            }
                            if (abs(totalDy) > touchSlop) {
                                val zoneLift = when (zone) {
                                    TouchZone.LEFT -> leftBudAnim.value
                                    TouchZone.RIGHT -> rightBudAnim.value
                                    TouchZone.BOTH -> maxOf(leftBudAnim.value, rightBudAnim.value)
                                }
                                val allowClaim = when {
                                    isLandscape -> true
                                    displayRotation == Surface.ROTATION_180 ->
                                        totalDy > 0f || zoneLift > 0.04f
                                    else ->
                                        totalDy < 0f || zoneLift > 0.04f
                                }
                                if (allowClaim) {
                                    claimed = true
                                    if (zone == TouchZone.LEFT || zone == TouchZone.BOTH) {
                                        startLeftLift = leftBudAnim.value
                                        leftDragLift = startLeftLift
                                        isDraggingLeft = true
                                        manualLeftActive = true
                                    }
                                    if (zone == TouchZone.RIGHT || zone == TouchZone.BOTH) {
                                        startRightLift = rightBudAnim.value
                                        rightDragLift = startRightLift
                                        isDraggingRight = true
                                        manualRightActive = true
                                    }
                                    totalDy = 0f
                                    change.consume()
                                } else {
                                    rejected = true
                                    break
                                }
                            }
                        } else {
                            totalDy += delta.y
                            change.consume()
                            val dragSpanPx =
                                (latestCaseHeightPx.floatValue * EarbudsArtworkMetrics.MANUAL_DRAG_SPAN_FRAC)
                                    .coerceAtLeast(36f)
                            val deltaLift = -totalDy / dragSpanPx
                            if (zone == TouchZone.LEFT || zone == TouchZone.BOTH) {
                                leftDragLift = (startLeftLift + deltaLift).coerceIn(
                                    EarbudsArtworkMetrics.MIN_MANUAL_PUSH_IN,
                                    1f
                                )
                            }
                            if (zone == TouchZone.RIGHT || zone == TouchZone.BOTH) {
                                rightDragLift = (startRightLift + deltaLift).coerceIn(
                                    EarbudsArtworkMetrics.MIN_MANUAL_PUSH_IN,
                                    1f
                                )
                            }
                        }
                    }
                } finally {
                    if (claimed) {
                        if (zone == TouchZone.LEFT || zone == TouchZone.BOTH) {
                            isDraggingLeft = false
                        }
                        if (zone == TouchZone.RIGHT || zone == TouchZone.BOTH) {
                            isDraggingRight = false
                        }
                    }
                }
            }
        }
    } else {
        Modifier
    }

    BoxWithConstraints(
        modifier = modifier.then(manualBudTouchModifier),
        contentAlignment = Alignment.Center
    ) {
        val maxWidthPx = with(density) { maxWidth.toPx() }
        val maxHeightPx = with(density) { maxHeight.toPx() }
        if (maxWidthPx <= 0f || maxHeightPx <= 0f) return@BoxWithConstraints

        val caseAspect = EarbudsArtworkMetrics.CASE_ASPECT_RATIO

        // Scale uniformly within width (with side shadow margin) and height (with headroom + floor shadow)
        val caseHeightPx = min(
            maxHeightPx / EarbudsArtworkMetrics.STAGE_TOTAL_HEIGHT_FRAC,
            maxWidthPx / EarbudsArtworkMetrics.STAGE_TOTAL_WIDTH_FRAC
        )
        val caseWidthPx = caseHeightPx * caseAspect
        val caseLeftPx = caseWidthPx * EarbudsArtworkMetrics.STAGE_SIDE_SHADOW_FRAC
        val caseTopPx = caseHeightPx * EarbudsArtworkMetrics.STAGE_TOP_HEADROOM_FRAC

        val stageWidthPx = caseWidthPx + caseLeftPx * 2f
        val stageHeightPx = caseHeightPx * EarbudsArtworkMetrics.STAGE_TOTAL_HEIGHT_FRAC
        val rimLineYPx = caseTopPx + caseHeightPx * EarbudsArtworkMetrics.CASE_RIM_Y_FRAC

        // Record actual case bounds inside BoxWithConstraints for accurate 3-zone hit-testing
        latestCaseLeftInBoxPx.floatValue = (maxWidthPx - stageWidthPx) * 0.5f + caseLeftPx
        latestCaseWidthPx.floatValue = caseWidthPx
        latestCaseHeightPx.floatValue = caseHeightPx

        val budSizePx = caseHeightPx * EarbudsArtworkMetrics.BUD_HEIGHT_TO_CASE_HEIGHT
        val budSeatedTopYPx = caseTopPx + caseHeightPx * EarbudsArtworkMetrics.BUD_SEATED_TOP_Y_FRAC

        val leftBudBaseXPx =
            caseLeftPx +
                    caseWidthPx * EarbudsArtworkMetrics.LEFT_BUD_SLOT_X_FRAC -
                    budSizePx * EarbudsArtworkMetrics.LEFT_BUD_STEM_X_FRAC
        val rightBudBaseXPx =
            caseLeftPx +
                    caseWidthPx * EarbudsArtworkMetrics.RIGHT_BUD_SLOT_X_FRAC -
                    budSizePx * EarbudsArtworkMetrics.RIGHT_BUD_STEM_X_FRAC

        // Subtle inertia parallax on both earbuds whenever the user manually drags the popup card
        val cardParallaxXPx = if (isLandscape) -cardDragNorm * caseWidthPx * 0.040f else 0f
        val cardParallaxYPx = if (!isLandscape) -cardDragNorm * caseHeightPx * 0.050f else 0f
        val cardParallaxTiltDeg = if (isLandscape) -cardDragNorm * 1.8f else 0f

        val stageWidthDp = with(density) { stageWidthPx.toDp() }
        val stageHeightDp = with(density) { stageHeightPx.toDp() }
        val caseWidthDp = with(density) { caseWidthPx.toDp() }
        val caseHeightDp = with(density) { caseHeightPx.toDp() }
        val budSizeDp = with(density) { budSizePx.toDp() }

        val caseShadowBlurDp = with(density) { (caseHeightPx * 0.065f).toDp() }
        val caseShadowAlpha = if (isDark) 0.55f else 0.24f
        val groundShadowAlpha = if (isDark) 0.72f else 0.28f

        val casePainter = painterResource(id = R.drawable.earbuds_case)
        val leftBudPainter = painterResource(id = R.drawable.earbuds_left)
        val rightBudPainter = painterResource(id = R.drawable.earbuds_right)



        Box(
            modifier = Modifier.size(width = stageWidthDp, height = stageHeightDp)
        ) {
            // 1. Subtle ambient backlight in dark mode + grounded floor drop shadow beneath the case
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (isDark) {
                    drawSoftEllipseShadow(
                        center = Offset(
                            x = caseLeftPx + caseWidthPx * 0.5f,
                            y = caseTopPx + caseHeightPx * 0.52f
                        ),
                        radiusX = caseWidthPx * 0.56f,
                        radiusY = caseHeightPx * 0.58f,
                        color = Color(0xFFE2E8F0).copy(alpha = 0.009f)
                    )
                }

                val groundCenter = Offset(
                    x = caseLeftPx + caseWidthPx * 0.5f,
                    y = caseTopPx + caseHeightPx * 1.005f
                )
                drawSoftEllipseShadow(
                    center = groundCenter,
                    radiusX = caseWidthPx * 0.45f,
                    radiusY = caseHeightPx * 0.080f,
                    color = Color.Black.copy(alpha = groundShadowAlpha * 0.75f)
                )
                drawSoftEllipseShadow(
                    center = groundCenter,
                    radiusX = caseWidthPx * 0.31f,
                    radiusY = caseHeightPx * 0.044f,
                    color = Color.Black.copy(alpha = groundShadowAlpha)
                )
            }

            // 2. Ambient silhouette drop shadow behind the charging case (Android 12+)
            if (supportsHardwareBlur) {
                Image(
                    painter = casePainter,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.tint(
                        color = Color.Black.copy(alpha = caseShadowAlpha),
                        blendMode = BlendMode.SrcIn
                    ),
                    modifier = Modifier
                        .size(width = caseWidthDp, height = caseHeightDp)
                        .offset {
                            IntOffset(
                                x = caseLeftPx.roundToInt(),
                                y = (caseTopPx + caseHeightPx * 0.032f).roundToInt()
                            )
                        }
                        .blur(
                            radius = caseShadowBlurDp,
                            edgeTreatment = BlurredEdgeTreatment.Unbounded
                        )
                )
            }

            // 3. Open Charging Case PNG
            Image(
                painter = casePainter,
                contentDescription = "Charging case",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(width = caseWidthDp, height = caseHeightDp)
                    .offset {
                        IntOffset(
                            x = caseLeftPx.roundToInt(),
                            y = caseTopPx.roundToInt()
                        )
                    }
            )

            // 4. Earbuds Layer — clipped cleanly along the straight horizontal front rim
            //    so earbud stems and shadows disappear behind the lower front wall.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        clipRect(
                            left = -size.width * 0.40f,
                            top = -size.height * 0.50f,
                            right = size.width * 1.40f,
                            bottom = rimLineYPx
                        ) {
                            this@drawWithContent.drawContent()
                        }
                    }
            ) {
                EarbudWithShadow(
                    painter = leftBudPainter,
                    contentDescription = "Left earbud",
                    budSizePx = budSizePx,
                    budSizeDp = budSizeDp,
                    caseHeightPx = caseHeightPx,
                    baseXPx = leftBudBaseXPx,
                    baseYPx = budSeatedTopYPx,
                    stemPivotXFrac = EarbudsArtworkMetrics.LEFT_BUD_STEM_X_FRAC,
                    liftProgress = leftLift,
                    tiltDirection = -1f,
                    extraTranslateXPx = cardParallaxXPx,
                    extraTranslateYPx = cardParallaxYPx,
                    extraRotationDeg = cardParallaxTiltDeg,
                    isDark = isDark,
                    supportsHardwareBlur = supportsHardwareBlur
                )

                EarbudWithShadow(
                    painter = rightBudPainter,
                    contentDescription = "Right earbud",
                    budSizePx = budSizePx,
                    budSizeDp = budSizeDp,
                    caseHeightPx = caseHeightPx,
                    baseXPx = rightBudBaseXPx,
                    baseYPx = budSeatedTopYPx,
                    stemPivotXFrac = EarbudsArtworkMetrics.RIGHT_BUD_STEM_X_FRAC,
                    liftProgress = rightLift,
                    tiltDirection = 1f,
                    extraTranslateXPx = cardParallaxXPx,
                    extraTranslateYPx = cardParallaxYPx,
                    extraRotationDeg = cardParallaxTiltDeg,
                    isDark = isDark,
                    supportsHardwareBlur = supportsHardwareBlur
                )
            }

            // 5. Subtle live LED glow aligned to the case indicator dot (Red <= 20, Yellow 21..50, Green > 50)
            val ledBatteryPercent = status.caseBattery
                ?: status.unifiedBattery
                ?: status.leftBattery
                ?: status.rightBattery
                ?: 85

            val ledColor = when {
                ledBatteryPercent <= 20 -> Color(0xFFEF4444) // Red
                ledBatteryPercent <= 50 -> Color(0xFFF59E0B) // Yellow / Amber
                else -> Color(0xFF34D399) // Green (> 50) with blink/pulse
            }

            Canvas(modifier = Modifier.fillMaxSize()) {
                val ledCenter = Offset(
                    x = caseLeftPx + caseWidthPx * EarbudsArtworkMetrics.CASE_LED_X_FRAC + 1f, // Moved 1 pixel to right along X axis
                    y = caseTopPx + caseHeightPx * EarbudsArtworkMetrics.CASE_LED_Y_FRAC - 2f
                )
                drawSoftEllipseShadow(
                    center = ledCenter,
                    radiusX = caseWidthPx * 0.042f,
                    radiusY = caseWidthPx * 0.042f,
                    color = ledColor.copy(alpha = 0.55f * ledPulse)
                )
                drawCircle(
                    color = ledColor.copy(alpha = 0.90f * ledPulse),
                    radius = caseWidthPx * 0.011f,
                    center = ledCenter
                )
            }
        }
    }
}

@Composable
private fun EarbudWithShadow(
    painter: Painter,
    contentDescription: String,
    budSizePx: Float,
    budSizeDp: Dp,
    caseHeightPx: Float,
    baseXPx: Float,
    baseYPx: Float,
    stemPivotXFrac: Float,
    liftProgress: Float,
    tiltDirection: Float,
    extraTranslateXPx: Float,
    extraTranslateYPx: Float,
    extraRotationDeg: Float,
    isDark: Boolean,
    supportsHardwareBlur: Boolean
) {
    val density = LocalDensity.current
    val positiveLift = liftProgress.coerceAtLeast(0f)

    val travelYPx =
        -liftProgress * (caseHeightPx * EarbudsArtworkMetrics.POP_UP_TRAVEL_FRAC) + extraTranslateYPx
    val scale = 1f + liftProgress * EarbudsArtworkMetrics.POP_UP_SCALE_DELTA
    val tiltDeg =
        tiltDirection * positiveLift * EarbudsArtworkMetrics.POP_UP_TILT_DEG + extraRotationDeg

    // Shadow softens, shifts, and widens smoothly as the bud lifts away from the lid cavity
    val shadowAlpha =
        ((if (isDark) 0.52f else 0.26f) * (1f - liftProgress * 0.35f).coerceIn(0.6f, 1.15f))
            .coerceIn(0f, 1f)
    val shadowShiftX = -tiltDirection * caseHeightPx * (0.012f + positiveLift * 0.014f)
    val shadowShiftY = caseHeightPx * (0.020f + positiveLift * 0.040f)
    // Fixed blur radius avoids reallocating RenderEffect on every animation frame
    val shadowBlurDp = with(density) { (caseHeightPx * 0.040f).toDp() }

    if (supportsHardwareBlur) {
        Image(
            painter = painter,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.tint(
                color = Color.Black,
                blendMode = BlendMode.SrcIn
            ),
            modifier = Modifier
                .size(budSizeDp)
                .offset {
                    IntOffset(
                        x = baseXPx.roundToInt(),
                        y = baseYPx.roundToInt()
                    )
                }
                .graphicsLayer {
                    alpha = shadowAlpha
                    translationX = extraTranslateXPx + shadowShiftX
                    translationY = travelYPx + shadowShiftY
                    scaleX = scale * (1f + positiveLift * 0.05f)
                    scaleY = scale * (1f + positiveLift * 0.05f)
                    rotationZ = tiltDeg
                    transformOrigin = TransformOrigin(stemPivotXFrac, 0.5f)
                }
                .blur(radius = shadowBlurDp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
        )
    } else {
        // Soft radial fallback for Android 11 and below
        Canvas(modifier = Modifier.fillMaxSize()) {
            val headCenter = Offset(
                x = baseXPx + budSizePx * 0.50f + extraTranslateXPx + shadowShiftX,
                y = baseYPx + budSizePx * 0.34f + travelYPx + shadowShiftY
            )
            drawSoftEllipseShadow(
                center = headCenter,
                radiusX = budSizePx * (0.34f + positiveLift * 0.05f),
                radiusY = budSizePx * (0.28f + positiveLift * 0.04f),
                color = Color.Black.copy(alpha = shadowAlpha * 0.85f)
            )
            val stemCenter = Offset(
                x = baseXPx + budSizePx * stemPivotXFrac + extraTranslateXPx + shadowShiftX * 0.6f,
                y = baseYPx + budSizePx * 0.68f + travelYPx + shadowShiftY * 0.7f
            )
            drawSoftEllipseShadow(
                center = stemCenter,
                radiusX = budSizePx * (0.14f + positiveLift * 0.02f),
                radiusY = budSizePx * 0.25f,
                color = Color.Black.copy(alpha = shadowAlpha * 0.65f)
            )
        }
    }

    // Actual earbud image
    Image(
        painter = painter,
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .size(budSizeDp)
            .offset {
                IntOffset(
                    x = baseXPx.roundToInt(),
                    y = baseYPx.roundToInt()
                )
            }
            .graphicsLayer {
                translationX = extraTranslateXPx
                translationY = travelYPx
                scaleX = scale
                scaleY = scale
                rotationZ = tiltDeg
                transformOrigin = TransformOrigin(stemPivotXFrac, 0.5f)
            }
    )
}

private fun DrawScope.drawSoftEllipseShadow(
    center: Offset,
    radiusX: Float,
    radiusY: Float,
    color: Color
) {
    if (radiusX <= 0f || radiusY <= 0f) return
    val baseRadius = maxOf(radiusX, radiusY)
    withTransform({
        scale(
            scaleX = radiusX / baseRadius,
            scaleY = radiusY / baseRadius,
            pivot = center
        )
    }) {
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to color,
                    0.50f to color.copy(alpha = color.alpha * 0.45f),
                    1.00f to Color.Transparent
                ),
                center = center,
                radius = baseRadius
            ),
            radius = baseRadius,
            center = center
        )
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
        animationSpec = spring(
            dampingRatio = 1.0f,
            stiffness = 350f
        ),
        label = "tile_ring_${item.label}"
    )

    val ringColors = when {
        item.percent <= 20 -> listOf(
            Color(0xFFFF2400),
            Color(0xFFFF1F4B),
            Color(0xFFFF1F6E)
        )
        item.percent <= 40 -> listOf(
            Color(0xFFEA580C),
            Color(0xFFF97316),
            Color(0xFFEAB308)
        )
        else -> listOf(Color(0xFF1B76FF), Color(0xFF2CE0B8))
    }
    val trackColor = if (isDark) {
        Color.White.copy(alpha = 0.10f)
    } else {
        Color(0xFF122A4E).copy(alpha = 0.09f)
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
                    brush = Brush.linearGradient(ringColors),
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
                fontWeight = FontWeight.Bold,
                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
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
        animationSpec = spring(
            dampingRatio = 1.0f,
            stiffness = 350f
        ),
        label = "ring_${item.label}"
    )

    val ringSize = if (compact) 38.dp else 54.dp
    val strokeWidth = if (compact) 3.dp else 4.dp
    val ringColors = when {
        item.percent <= 20 -> listOf(
            Color(0xFFFF2400),
            Color(0xFFFF1F4B),
            Color(0xFFFF1F6E)
        )
        item.percent <= 40 -> listOf(
            Color(0xFFEA580C),
            Color(0xFFF97316),
            Color(0xFFEAB308)
        )
        else -> listOf(Color(0xFF1B76FF), Color(0xFF2CE0B8))
    }
    val trackColor = if (isDark) {
        Color.White.copy(alpha = 0.10f)
    } else {
        Color(0xFF122A4E).copy(alpha = 0.09f)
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
                    brush = Brush.linearGradient(ringColors),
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

@Composable
private fun rememberNoiseGrainTexture(): ImageBitmap {
    return remember {
        val size = 128
        val bitmap = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
        val random = java.util.Random(1337)
        val pixels = IntArray(size * size)
        for (i in pixels.indices) {
            val noiseVal = random.nextInt(255)
            val alpha = random.nextInt(22) + 8
            pixels[i] = android.graphics.Color.argb(alpha, noiseVal, noiseVal, noiseVal)
        }
        bitmap.setPixels(pixels, 0, size, 0, 0, size, size)
        bitmap.asImageBitmap()
    }
}