package com.personal.budspro.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Exact HTML palette tokens for the Dynamic Audio harmonic spectrum (Dark & Light themes).
 */
@Immutable
internal data class HarmonicSpectrumPalette(
    val accentTint: Color,
    val accentBorder: Color,
    val accentText: Color,
    val accentGlow: Color,
    val barPosBottom: Color,
    val barPosTop: Color,
    val barPosBorder: Color,
    val barGlowBase: Color,
    val barNegTop: Color,
    val barNegBottom: Color,
    val barNegBorder: Color,
    val trackBg: Color,
    val trackBorder: Color,
    val nestedBg: Color,
    val nestedBorder: Color,
    val zeroLine: Color,
    val guideLine: Color,
    val zoneHover: Color,
    val textMuted: Color
)

@Composable
internal fun rememberHarmonicSpectrumPalette(isDark: Boolean): HarmonicSpectrumPalette {
    return remember(isDark) {
        if (isDark) {
            HarmonicSpectrumPalette(
                accentTint = Color(0xFF3B8DFF).copy(alpha = 0.16f),
                accentBorder = Color(0xFF55D0FF).copy(alpha = 0.38f),
                accentText = Color(0xFF72B6FF),
                accentGlow = Color(0xFF3B8DFF).copy(alpha = 0.34f),
                barPosBottom = Color(0xFF1B76FF),
                barPosTop = Color(0xFF34B6FF),
                barPosBorder = Color(0xFF55D0FF).copy(alpha = 0.32f),
                barGlowBase = Color(0xFF3B8DFF),
                barNegTop = Color(0xFF1B76FF).copy(alpha = 0.42f),
                barNegBottom = Color(0xFF34B6FF).copy(alpha = 0.24f),
                barNegBorder = Color(0xFF55D0FF).copy(alpha = 0.28f),
                trackBg = Color.White.copy(alpha = 0.055f),
                trackBorder = Color.White.copy(alpha = 0.09f),
                nestedBg = Color.White.copy(alpha = 0.045f),
                nestedBorder = Color.White.copy(alpha = 0.085f),
                zeroLine = Color.White.copy(alpha = 0.20f),
                guideLine = Color.White.copy(alpha = 0.055f),
                zoneHover = Color(0xFF3B8DFF).copy(alpha = 0.06f),
                textMuted = Color(0xFFBAC8E0).copy(alpha = 0.50f)
            )
        } else {
            HarmonicSpectrumPalette(
                accentTint = Color(0xFF1A75FF).copy(alpha = 0.12f),
                accentBorder = Color(0xFF1A75FF).copy(alpha = 0.34f),
                accentText = Color(0xFF0F5CD6),
                accentGlow = Color(0xFF1A75FF).copy(alpha = 0.24f),
                barPosBottom = Color(0xFF1A75FF),
                barPosTop = Color(0xFF34B6FF),
                barPosBorder = Color(0xFF55D0FF).copy(alpha = 0.32f),
                barGlowBase = Color(0xFF3B8DFF),
                barNegTop = Color(0xFF1A75FF).copy(alpha = 0.40f),
                barNegBottom = Color(0xFF34B6FF).copy(alpha = 0.22f),
                barNegBorder = Color(0xFF1A75FF).copy(alpha = 0.28f),
                trackBg = Color(0xFF122A4E).copy(alpha = 0.055f),
                trackBorder = Color.White.copy(alpha = 0.70f),
                nestedBg = Color.White.copy(alpha = 0.44f),
                nestedBorder = Color.White.copy(alpha = 0.78f),
                zeroLine = Color(0xFF122A4E).copy(alpha = 0.22f),
                guideLine = Color(0xFF122A4E).copy(alpha = 0.06f),
                zoneHover = Color(0xFF1A75FF).copy(alpha = 0.06f),
                textMuted = Color(0xFF243856).copy(alpha = 0.48f)
            )
        }
    }
}

/**
 * Dynamic Audio 3-band tuning section (Harmonic 20-Bar Spectrum).
 * Bordered 16.dp row matching Connected Devices; tapping opens the Dynamic Audio modal.
 * The read-only spectrum is visible ONLY when enabled && (low != 0 || med != 0 || high != 0).
 */
@Composable
fun DynamicAudioSection(
    enabled: Boolean,
    low: Int,
    med: Int,
    high: Int,
    isWriteInFlight: Boolean = false,
    tokens: SpatialGlassTokens,
    canModify: Boolean = true,
    onOpenModal: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val hasNonZeroBands = low != 0 || med != 0 || high != 0
    val showMainSpectrum = enabled && hasNonZeroBands
    val palette = rememberHarmonicSpectrumPalette(tokens.isDark)

    // Active peek zone on main-screen card (1=Low, 2=Med, 3=High)
    var activePeekZone by remember { mutableStateOf<Int?>(null) }
    var peekTimerJob by remember { mutableStateOf<Job?>(null) }

    // Auto-clear peek pill when disabled or when bands reset to flat 0,0,0
    LaunchedEffect(enabled, hasNonZeroBands) {
        if (!enabled || !hasNonZeroBands) {
            activePeekZone = null
            peekTimerJob?.cancel()
        }
    }

    val statusLabel = when {
        !enabled -> "Off"
        !hasNonZeroBands -> "Flat"
        else -> "Custom"
    }

    val pillBg = if (enabled) tokens.accentTint else tokens.trackBg
    val pillTextColor = if (enabled) tokens.accentText else tokens.textSecondary
    val pillBorder = if (enabled) tokens.accentBorder else tokens.trackBorder
    val cardShape = RoundedCornerShape(16.dp)
    val wellShape = RoundedCornerShape(12.dp)

    // No spacedBy() on this Column so AnimatedVisibility collapses cleanly to 0px with zero end snap
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(tokens.glassRecessedWell)
            .border(1.dp, tokens.glassBorderOuter, cardShape)
    ) {
        // Clickable Header Row: Title (left weight) + Pill Badge + Chevron (right)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .spatialGlassClickable {
                    activePeekZone = null
                    peekTimerJob?.cancel()
                    onOpenModal()
                }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Dynamic Audio",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = tokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(pillBg)
                        .border(1.dp, pillBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = pillTextColor,
                        maxLines = 1
                    )
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Open Dynamic Audio Studio",
                    tint = tokens.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Read-only Spectrum (Visible ONLY when enabled && non-zero bands).
        // All spacing/padding lives INSIDE AnimatedVisibility content so collapse has zero leftover gap.
        AnimatedVisibility(
            visible = showMainSpectrum,
            enter = expandVertically(
                animationSpec = tween(380, easing = FastOutSlowInEasing),
                clip = true
            ) + fadeIn(animationSpec = tween(280)),
            exit = shrinkVertically(
                animationSpec = tween(380, easing = FastOutSlowInEasing),
                clip = true
            ) + fadeOut(animationSpec = tween(280))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
            ) {
                // Unified HTML .spectrum-well container (background, border, stage, and Low/Med/High labels)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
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
                                .height(138.dp)
                                .pointerInput(showMainSpectrum) {
                                    if (!showMainSpectrum) return@pointerInput
                                    detectTapGestures { offset ->
                                        val width = size.width.toFloat()
                                        if (width > 0f) {
                                            val zone = when {
                                                offset.x < width / 3f -> 1
                                                offset.x < 2f * width / 3f -> 2
                                                else -> 3
                                            }
                                            activePeekZone = zone
                                            peekTimerJob?.cancel()
                                            peekTimerJob = coroutineScope.launch {
                                                delay(1500L)
                                                activePeekZone = null
                                            }
                                        }
                                    }
                                }
                        ) {
                            HarmonicSpectrumCanvas(
                                low = low,
                                med = med,
                                high = high,
                                isWriteInFlight = isWriteInFlight,
                                activeZone = activePeekZone,
                                tokens = tokens,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        SpectrumZoneLabels(
                            activeZone = activePeekZone,
                            palette = palette,
                            reducedMotion = tokens.reducedMotion
                        )
                    }

                    // Transient floating peek value pill (live from state, top=4.dp over well)
                    SpectrumFloatingPill(
                        activeZone = activePeekZone,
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
        }
    }
}

@Composable
internal fun SpectrumZoneLabels(
    activeZone: Int?,
    palette: HarmonicSpectrumPalette,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val labels = listOf("Low", "Med", "High")
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        labels.forEachIndexed { idx, label ->
            val zone = idx + 1
            val color by animateColorAsState(
                targetValue = if (activeZone == zone) palette.accentText else palette.textMuted,
                animationSpec = if (reducedMotion) snap() else tween(180),
                label = "da_lbl_$zone"
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = color,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/**
 * Floating signed value pill matching the HTML .drag-pill animation, position, colors, and glow shadow.
 */
@Composable
internal fun SpectrumFloatingPill(
    activeZone: Int?,
    low: Int,
    med: Int,
    high: Int,
    palette: HarmonicSpectrumPalette,
    reducedMotion: Boolean,
    topOffset: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    fun zoneCenterFrac(z: Int): Float = when (z) {
        1 -> 0.1667f
        2 -> 0.5f
        else -> 0.8333f
    }

    var lastZone by remember { mutableStateOf<Int?>(null) }
    var lastText by remember { mutableStateOf("0") }
    val xFracAnim = remember { Animatable(0.5f) }
    val bumpAnim = remember { Animatable(0f) }

    val liveZone = activeZone
    val liveText = liveZone?.let { zone ->
        val v = when (zone) { 1 -> low; 2 -> med; else -> high }
        if (v > 0) "+$v" else "$v"
    }

    LaunchedEffect(liveZone, liveText, reducedMotion) {
        if (liveZone != null && liveText != null) {
            val targetX = zoneCenterFrac(liveZone)
            val wasHidden = lastZone == null
            val sameZoneValueChanged = lastZone == liveZone && lastText != liveText
            lastZone = liveZone
            lastText = liveText

            if (wasHidden || reducedMotion) {
                xFracAnim.snapTo(targetX)
            } else {
                xFracAnim.animateTo(targetX, animationSpec = tween(120, easing = FastOutSlowInEasing))
            }

            if (sameZoneValueChanged && !reducedMotion) {
                bumpAnim.snapTo(1f)
                delay(110L)
                bumpAnim.animateTo(0f, animationSpec = tween(180))
            }
        } else {
            lastZone = null
            bumpAnim.snapTo(0f)
        }
    }

    val isShown = liveZone != null
    val pillAlpha by animateFloatAsState(
        targetValue = if (isShown) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else tween(150, easing = FastOutSlowInEasing),
        label = "da_pill_alpha"
    )
    val pillBaseScale by animateFloatAsState(
        targetValue = if (isShown) 1f else 0.8f,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.58f, stiffness = 420f),
        label = "da_pill_scale"
    )
    val pillShiftY by animateFloatAsState(
        targetValue = if (isShown) 0f else 4f,
        animationSpec = if (reducedMotion) snap() else tween(180, easing = FastOutSlowInEasing),
        label = "da_pill_shift_y"
    )

    if (pillAlpha <= 0.01f) return

    val displayedText = liveText ?: lastText
    val density = LocalDensity.current

    Box(
        modifier = modifier
            .padding(top = topOffset.coerceAtLeast(0.dp))
            .graphicsLayer {
                alpha = pillAlpha
                val bump = bumpAnim.value
                val baseTopShift = if (topOffset < 0.dp) with(density) { topOffset.toPx() } else 0f
                val bumpLift = with(density) { (-2.dp * bump).toPx() }
                translationY = baseTopShift + with(density) { pillShiftY.dp.toPx() } + bumpLift
            }
    ) {
        Box(
            modifier = Modifier
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints.copy(minWidth = 0))
                    val maxX = (constraints.maxWidth - placeable.width).coerceAtLeast(0)
                    val centeredX = (constraints.maxWidth * xFracAnim.value - placeable.width / 2f)
                        .roundToInt()
                        .coerceIn(0, maxX)
                    layout(constraints.maxWidth, placeable.height) {
                        placeable.placeRelative(centeredX, 0)
                    }
                }
                .graphicsLayer {
                    val s = pillBaseScale + 0.12f * bumpAnim.value
                    scaleX = s
                    scaleY = s
                }
                .shadow(
                    elevation = 10.dp,
                    shape = CircleShape,
                    ambientColor = palette.accentGlow,
                    spotColor = palette.accentGlow
                )
                .clip(CircleShape)
                .background(palette.accentTint)
                .border(1.dp, palette.accentBorder, CircleShape)
                .padding(horizontal = 10.dp, vertical = 3.dp)
        ) {
            Text(
                text = displayedText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.Bold,
                color = palette.accentText
            )
        }
    }
}

/**
 * Shared 20-bar canvas matching the HTML harmonic Gaussian interpolation, spring physics,
 * positive glow shadows, translucent negative bars, idle pills, guide lines, and zone focus states.
 */
@Composable
fun HarmonicSpectrumCanvas(
    low: Int,
    med: Int,
    high: Int,
    isWriteInFlight: Boolean,
    activeZone: Int?,
    tokens: SpatialGlassTokens,
    modifier: Modifier = Modifier
) {
    val palette = rememberHarmonicSpectrumPalette(tokens.isDark)
    val density = LocalDensity.current

    val barCount = 20
    val anchors = remember { floatArrayOf(2.5f, 9.5f, 16.5f) }
    val sigma2 = 16.5f

    // Exact normalized Gaussian interpolation from the HTML prototype
    val targets = remember(low, med, high) {
        val bVals = floatArrayOf(low.toFloat(), med.toFloat(), high.toFloat())
        FloatArray(barCount) { i ->
            var wSum = 0f
            var vSum = 0f
            for (z in 0 until 3) {
                val d = i - anchors[z]
                val w = exp(-(d * d) / sigma2)
                wSum += w
                vSum += bVals[z] * w
            }
            if (wSum > 0f && vSum.isFinite()) (vSum / wSum).coerceIn(-5f, 5f) else 0f
        }
    }

    // Matches HTML Spring(stiffness = 380, damping = 22, mass = 0.9): zeta ~= 0.595, k/m ~= 422
    val barSpringSpec = remember(tokens.reducedMotion) {
        if (tokens.reducedMotion) snap<Float>()
        else spring(dampingRatio = 0.595f, stiffness = 422f)
    }
    val barStates = Array(barCount) { i ->
        animateFloatAsState(
            targetValue = targets[i],
            animationSpec = barSpringSpec,
            label = "da_bar_$i"
        )
    }

    // Per-zone focus dimming (0.56 unfocused / 1.0 focused), hover background tint, and highlight boost
    val focusAnimSpec = remember(tokens.reducedMotion) {
        if (tokens.reducedMotion) snap<Float>() else tween(180)
    }
    val zoneOpacityStates = Array(3) { zIdx ->
        val zone = zIdx + 1
        animateFloatAsState(
            targetValue = if (activeZone == null || activeZone == zone) 1f else 0.56f,
            animationSpec = focusAnimSpec,
            label = "da_zone_op_$zone"
        )
    }
    val zoneActiveStates = Array(3) { zIdx ->
        val zone = zIdx + 1
        animateFloatAsState(
            targetValue = if (activeZone == zone) 1f else 0f,
            animationSpec = focusAnimSpec,
            label = "da_zone_active_$zone"
        )
    }

    val dashEffect = remember(density) {
        val segPx = with(density) { 4.dp.toPx() }
        PathEffect.dashPathEffect(floatArrayOf(segPx, segPx), 0f)
    }
    val borderStroke = remember(density) {
        Stroke(width = with(density) { 1.dp.toPx() })
    }
    val zoneClipPath = remember { Path() }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val padY = 10.dp.toPx()
        val midY = h / 2f
        val maxHalfPx = (midY - padY).coerceAtLeast(1f)
        val oneDp = 1.dp.toPx()

        // 1. Zone background tint & vertical dividers (clipped to 12.dp rounded rect)
        val zoneCorner = CornerRadius(12.dp.toPx(), 12.dp.toPx())
        zoneClipPath.reset()
        zoneClipPath.addRoundRect(RoundRect(0f, 0f, w, h, zoneCorner))
        clipPath(zoneClipPath) {
            val zoneW = w / 3f
            for (zIdx in 0 until 3) {
                val activeFrac = zoneActiveStates[zIdx].value
                if (activeFrac > 0.005f) {
                    drawRect(
                        color = palette.zoneHover.copy(alpha = palette.zoneHover.alpha * activeFrac),
                        topLeft = Offset(zIdx * zoneW, 0f),
                        size = Size(zoneW, h)
                    )
                }
                if (zIdx < 2) {
                    val divX = (zIdx + 1) * zoneW
                    drawLine(
                        color = palette.guideLine,
                        start = Offset(divX, padY),
                        end = Offset(divX, h - padY),
                        strokeWidth = oneDp
                    )
                }
            }
        }

        // 2. Horizontal guide lines (+5 dashed, 0 solid, -5 dashed)
        val guidePadX = 4.dp.toPx()
        drawLine(
            color = palette.guideLine,
            start = Offset(guidePadX, padY),
            end = Offset(w - guidePadX, padY),
            strokeWidth = oneDp,
            pathEffect = dashEffect
        )
        drawLine(
            color = palette.zeroLine,
            start = Offset(guidePadX, midY),
            end = Offset(w - guidePadX, midY),
            strokeWidth = oneDp
        )
        drawLine(
            color = palette.guideLine,
            start = Offset(guidePadX, h - padY),
            end = Offset(w - guidePadX, h - padY),
            strokeWidth = oneDp,
            pathEffect = dashEffect
        )

        // 3. 20 Harmonic Bars
        val sidePad = 2.dp.toPx()
        val availableW = w - sidePad * 2f
        if (availableW <= 0f) return@Canvas
        val barGap = 4.dp.toPx()
        val barW = (availableW - (barCount - 1) * barGap) / barCount
        if (barW <= 0f) return@Canvas
        val minBarH = 6.dp.toPx()
        val halfStroke = oneDp / 2f

        for (i in 0 until barCount) {
            val rawV = barStates[i].value
            val v = if (rawV.isFinite()) rawV.coerceIn(-5f, 5f) else 0f
            val absV = abs(v)

            val barX = sidePad + i * (barW + barGap)
            val zIdx = when {
                i <= 6 -> 0
                i <= 13 -> 1
                else -> 2
            }
            val zoneAlpha = zoneOpacityStates[zIdx].value
            val focusBoost = zoneActiveStates[zIdx].value

            if (absV < 0.08f) {
                // Idle flat bar: 6.dp capsule centered on 0 midline
                val topY = midY - minBarH / 2f
                val corner = CornerRadius(min(barW, minBarH) / 2f, min(barW, minBarH) / 2f)
                drawRoundRect(
                    color = palette.trackBg,
                    topLeft = Offset(barX, topY),
                    size = Size(barW, minBarH),
                    cornerRadius = corner,
                    alpha = zoneAlpha
                )
                drawRoundRect(
                    color = palette.trackBorder,
                    topLeft = Offset(barX + halfStroke, topY + halfStroke),
                    size = Size((barW - oneDp).coerceAtLeast(0f), (minBarH - oneDp).coerceAtLeast(0f)),
                    cornerRadius = corner,
                    style = borderStroke,
                    alpha = zoneAlpha
                )
            } else if (v > 0f) {
                // Positive bar (+): bottom #1B76FF/#1A75FF -> top #34B6FF + soft blue glow shadow
                val barH = (absV / 5f * maxHalfPx).coerceAtLeast(minBarH)
                val topY = midY - barH
                val corner = CornerRadius(min(barW, barH) / 2f, min(barW, barH) / 2f)

                // Soft radial halo replicating CSS: 0 0 10px rgba(59, 141, 255, glowAlpha)
                val glowAlpha = min(0.45f, 0.14f + (absV / 5f) * 0.30f) * zoneAlpha
                val s1 = 9.dp.toPx()
                val s2 = 6.dp.toPx()
                val s3 = 3.5.dp.toPx()
                val s4 = 1.5.dp.toPx()




                val posBrush = Brush.verticalGradient(
                    colors = listOf(palette.barPosTop, palette.barPosBottom),
                    startY = topY,
                    endY = midY
                )
                drawRoundRect(
                    brush = posBrush,
                    topLeft = Offset(barX, topY),
                    size = Size(barW, barH),
                    cornerRadius = corner,
                    alpha = zoneAlpha
                )
                if (focusBoost > 0.005f) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.09f * focusBoost),
                        topLeft = Offset(barX, topY),
                        size = Size(barW, barH),
                        cornerRadius = corner
                    )
                }
                drawRoundRect(
                    color = palette.barPosBorder,
                    topLeft = Offset(barX + halfStroke, topY + halfStroke),
                    size = Size((barW - oneDp).coerceAtLeast(0f), (barH - oneDp).coerceAtLeast(0f)),
                    cornerRadius = corner,
                    style = borderStroke,
                    alpha = zoneAlpha
                )
            } else {
                // Negative bar (-): translucent downward gradient + subtle border, no shadow
                val barH = (absV / 5f * maxHalfPx).coerceAtLeast(minBarH)
                val corner = CornerRadius(min(barW, barH) / 2f, min(barW, barH) / 2f)
                val negBrush = Brush.verticalGradient(
                    colors = listOf(palette.barNegTop, palette.barNegBottom),
                    startY = midY,
                    endY = midY + barH
                )
                drawRoundRect(
                    brush = negBrush,
                    topLeft = Offset(barX, midY),
                    size = Size(barW, barH),
                    cornerRadius = corner,
                    alpha = zoneAlpha
                )
                if (focusBoost > 0.005f) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.06f * focusBoost),
                        topLeft = Offset(barX, midY),
                        size = Size(barW, barH),
                        cornerRadius = corner
                    )
                }
                drawRoundRect(
                    color = palette.barNegBorder,
                    topLeft = Offset(barX + halfStroke, midY + halfStroke),
                    size = Size((barW - oneDp).coerceAtLeast(0f), (barH - oneDp).coerceAtLeast(0f)),
                    cornerRadius = corner,
                    style = borderStroke,
                    alpha = zoneAlpha
                )
            }
        }
    }
}