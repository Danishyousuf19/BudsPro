package com.personal.budspro.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp

private class CachedStemEarbudGeometry(
    val stemPath: Path,
    val stemBrush: Brush,
    val stemTipTopLeft: Offset,
    val stemTipSize: Size,
    val stemTipCorner: CornerRadius,
    val headCenter: Offset,
    val headDegrees: Float,
    val tipTopLeft: Offset,
    val tipSize: Size,
    val headTopLeft: Offset,
    val headSize: Size,
    val headBrush: Brush,
    val headStroke: Stroke,
    val meshTopLeft: Offset,
    val meshSize: Size,
    val sensorCenter: Offset,
    val sensorRadius: Float
)

@Composable
fun AppleEarbudsCanvas(
    isLowBattery: Boolean,
    isCharging: Boolean,
    modifier: Modifier = Modifier,
    animateIdleFloat: Boolean = true
) {
    var opened by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { opened = true }

    // Keep as State<Float> so animation ticks stay strictly in the draw phase (zero recomposition).
    val openProgressState = animateFloatAsState(
        targetValue = if (opened) 1f else 0f,
        animationSpec = MotionTokens.SoftFloatSpring,
        label = "lid_open"
    )

    // Only run the gentle hover animation when requested so hidden/exiting popups consume zero frames.
    val floatFactorState = if (animateIdleFloat) {
        val infiniteTransition = rememberInfiniteTransition(label = "buds_float")
        infiniteTransition.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "float_offset"
        )
    } else {
        null
    }

    val targetLedColor = if (isLowBattery || isCharging) Color(0xFFF59E0B) else Color(0xFF22C55E)
    val ledColorState = animateColorAsState(
        targetValue = targetLedColor,
        animationSpec = MotionTokens.ToggleColorTween,
        label = "case_led_color"
    )

    Spacer(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) {
                return@drawWithCache onDrawBehind {}
            }

            val cx = w * 0.5f
            val caseW = w * 0.78f
            val caseH = h * 0.43f
            val caseLeft = cx - caseW / 2f
            val caseTop = h * 0.49f
            val caseCornerRadius = caseH * 0.34f
            val caseCorner = CornerRadius(caseCornerRadius, caseCornerRadius)
            val caseTopLeft = Offset(caseLeft, caseTop)
            val caseSize = Size(caseW, caseH)

            // 1. Cached grounding shadow below case
            val shadowRadius = caseW * 0.46f
            val shadowBrush = Brush.radialGradient(
                colors = listOf(Color.Black.copy(alpha = 0.22f), Color.Transparent),
                center = Offset(cx, caseTop + caseH + h * 0.035f),
                radius = shadowRadius
            )
            val shadowTopLeft = Offset(cx - caseW * 0.44f, caseTop + caseH - h * 0.01f)
            val shadowSize = Size(caseW * 0.88f, h * 0.08f)

            // 2. Cached hinged lid geometry & brushes (scaled vertically around pinned bottom during open)
            val hingeY = caseTop + caseH * 0.08f
            val lidMaxH = caseH * 0.44f
            val lidBottomY = hingeY + caseH * 0.06f
            val lidTopFull = hingeY - lidMaxH
            val lidCornerRadius = caseCornerRadius * 0.92f
            val lidCorner = CornerRadius(lidCornerRadius, lidCornerRadius)
            val lidOuterTopLeft = Offset(caseLeft + caseW * 0.015f, lidTopFull)
            val lidOuterSize = Size(caseW * 0.97f, lidMaxH + caseH * 0.06f)
            val lidOuterBrush = Brush.verticalGradient(
                colors = listOf(Color(0xFFE9EDF4), Color(0xFFFFFFFF)),
                startY = lidTopFull,
                endY = lidBottomY
            )

            val insetX = caseW * 0.08f
            val insetY = lidMaxH * 0.16f
            val lidInnerTopLeft = Offset(caseLeft + insetX, lidTopFull + insetY)
            val lidInnerSize = Size(caseW - insetX * 2f, (lidMaxH - insetY * 0.7f).coerceAtLeast(2f))
            val lidInnerCorner = CornerRadius(lidCornerRadius * 0.7f, lidCornerRadius * 0.7f)
            val lidInnerBrush = Brush.verticalGradient(
                colors = listOf(Color(0xFFCED4E0), Color(0xFFE3E7F0)),
                startY = lidTopFull + insetY,
                endY = hingeY
            )

            val hingeW = caseW * 0.44f
            val hingeH = 4.dp.toPx()
            val hingeTopLeft = Offset(cx - hingeW / 2f, hingeY - 2.dp.toPx())
            val hingeSize = Size(hingeW, hingeH)
            val hingeCorner = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            val hingeColor = Color(0xFFB8C0CE)
            val lidScalePivot = Offset(cx, lidBottomY)

            // 3. Cached earbud geometry & brushes (translated vertically by -budRise each frame)
            val maxBudRise = h * 0.14f
            val maxFloatPx = 2.5.dp.toPx()
            val stemBottomBaseY = caseTop + caseH * 0.46f
            val leftBud = buildCachedStemEarbudGeometry(
                centerX = cx - caseW * 0.21f,
                stemBottomY = stemBottomBaseY,
                caseW = caseW,
                caseH = caseH,
                isLeft = true,
                tipOffsetPx = 3.dp.toPx(),
                tipCornerPx = 1.5.dp.toPx(),
                headStrokePx = 0.8.dp.toPx()
            )
            val rightBud = buildCachedStemEarbudGeometry(
                centerX = cx + caseW * 0.21f,
                stemBottomY = stemBottomBaseY,
                caseW = caseW,
                caseH = caseH,
                isLeft = false,
                tipOffsetPx = 3.dp.toPx(),
                tipCornerPx = 1.5.dp.toPx(),
                headStrokePx = 0.8.dp.toPx()
            )

            // 4. Cached lower charging case body & rim brushes
            val caseBodyBrush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFFFFFFF),
                    Color(0xFFF3F5F9),
                    Color(0xFFE1E5EE)
                ),
                startY = caseTop,
                endY = caseTop + caseH
            )
            val caseRimBrush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.9f),
                    Color(0xFFC5CCD8).copy(alpha = 0.75f)
                ),
                startY = caseTop,
                endY = caseTop + caseH
            )
            val caseRimStroke = Stroke(width = 1.dp.toPx())

            val seamY = caseTop + caseH * 0.14f
            val seamStart = Offset(caseLeft + caseW * 0.04f, seamY)
            val seamEnd = Offset(caseLeft + caseW * 0.96f, seamY)
            val seamStrokeWidth = 1.dp.toPx()
            val seamColor = Color(0xFFCBD2DF)
            val notchW = caseW * 0.20f
            val notchTopLeft = Offset(cx - notchW / 2f, seamY - 1.5.dp.toPx())
            val notchSize = Size(notchW, 3.dp.toPx())
            val notchCorner = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
            val notchColor = Color(0xFFD5DCE7)

            // 5. LED geometry & lazy color-cached radial glow brush
            val ledCenter = Offset(cx, caseTop + caseH * 0.56f)
            val ledGlowRadius = 11.dp.toPx()
            val ledDotRadius = 3.2.dp.toPx()
            var cachedLedColor = Color.Unspecified
            var cachedLedGlowBrush: Brush? = null

            onDrawBehind {
                val openProgress = openProgressState.value.coerceAtLeast(0f)
                val floatFactor = floatFactorState?.value ?: 0f

                // 1. Soft grounding shadow below case
                drawOval(
                    brush = shadowBrush,
                    topLeft = shadowTopLeft,
                    size = shadowSize
                )

                // 2. Hinged lid opening smoothly from behind the case body
                if (openProgress > 0.01f) {
                    scale(
                        scaleX = 1f,
                        scaleY = openProgress,
                        pivot = lidScalePivot
                    ) {
                        drawRoundRect(
                            brush = lidOuterBrush,
                            topLeft = lidOuterTopLeft,
                            size = lidOuterSize,
                            cornerRadius = lidCorner
                        )
                        drawRoundRect(
                            brush = lidInnerBrush,
                            topLeft = lidInnerTopLeft,
                            size = lidInnerSize,
                            cornerRadius = lidInnerCorner
                        )
                    }

                    // Keep hinge bar crisp and unscaled
                    drawRoundRect(
                        color = hingeColor,
                        topLeft = hingeTopLeft,
                        size = hingeSize,
                        cornerRadius = hingeCorner
                    )
                }

                // 3. Sculpted Left & Right Stem Earbuds rising smoothly with cached paths/brushes
                val budRise = (maxBudRise * openProgress) + (floatFactor * maxFloatPx * openProgress)
                translate(left = 0f, top = -budRise) {
                    drawCachedStemEarbud(leftBud)
                    drawCachedStemEarbud(rightBud)
                }

                // 4. Front Lower Charging Case Body
                drawRoundRect(
                    brush = caseBodyBrush,
                    topLeft = caseTopLeft,
                    size = caseSize,
                    cornerRadius = caseCorner
                )
                drawRoundRect(
                    brush = caseRimBrush,
                    topLeft = caseTopLeft,
                    size = caseSize,
                    cornerRadius = caseCorner,
                    style = caseRimStroke
                )

                // Horizontal lid seam groove & subtle front finger notch
                drawLine(
                    color = seamColor,
                    start = seamStart,
                    end = seamEnd,
                    strokeWidth = seamStrokeWidth,
                    cap = StrokeCap.Round
                )
                drawRoundRect(
                    color = notchColor,
                    topLeft = notchTopLeft,
                    size = notchSize,
                    cornerRadius = notchCorner
                )

                // 5. Glowing Front Status LED (rebuilds glow brush only when LED color transitions)
                val currentLedColor = ledColorState.value
                val glowBrush = if (currentLedColor == cachedLedColor && cachedLedGlowBrush != null) {
                    cachedLedGlowBrush!!
                } else {
                    cachedLedColor = currentLedColor
                    Brush.radialGradient(
                        colors = listOf(currentLedColor.copy(alpha = 0.55f), Color.Transparent),
                        center = ledCenter,
                        radius = ledGlowRadius
                    ).also { cachedLedGlowBrush = it }
                }

                drawCircle(
                    brush = glowBrush,
                    radius = ledGlowRadius,
                    center = ledCenter
                )
                drawCircle(
                    color = currentLedColor,
                    radius = ledDotRadius,
                    center = ledCenter
                )
            }
        }
    )
}

private fun buildCachedStemEarbudGeometry(
    centerX: Float,
    stemBottomY: Float,
    caseW: Float,
    caseH: Float,
    isLeft: Boolean,
    tipOffsetPx: Float,
    tipCornerPx: Float,
    headStrokePx: Float
): CachedStemEarbudGeometry {
    val stemW = caseW * 0.082f
    val stemH = caseH * 0.56f
    val stemTopY = stemBottomY - stemH
    val dir = if (isLeft) -1f else 1f

    val stemPath = Path().apply {
        moveTo(centerX - stemW * 0.52f, stemTopY)
        lineTo(centerX + stemW * 0.52f, stemTopY)
        lineTo(centerX + stemW * 0.44f, stemBottomY)
        lineTo(centerX - stemW * 0.44f, stemBottomY)
        close()
    }

    val stemBrush = Brush.horizontalGradient(
        colors = listOf(Color(0xFFDCE1EB), Color(0xFFFFFFFF), Color(0xFFD3D9E5)),
        startX = centerX - stemW,
        endX = centerX + stemW
    )

    val headW = caseW * 0.215f
    val headH = caseH * 0.30f
    val headCenter = Offset(centerX + dir * (headW * 0.24f), stemTopY + headH * 0.18f)
    val tipCenter = Offset(headCenter.x + dir * (headW * 0.36f), headCenter.y - headH * 0.06f)
    val meshCenter = Offset(headCenter.x - dir * (headW * 0.08f), headCenter.y - headH * 0.14f)

    return CachedStemEarbudGeometry(
        stemPath = stemPath,
        stemBrush = stemBrush,
        stemTipTopLeft = Offset(centerX - stemW * 0.42f, stemBottomY - tipOffsetPx),
        stemTipSize = Size(stemW * 0.84f, tipOffsetPx),
        stemTipCorner = CornerRadius(tipCornerPx, tipCornerPx),
        headCenter = headCenter,
        headDegrees = dir * 12f,
        tipTopLeft = Offset(tipCenter.x - headW * 0.26f, tipCenter.y - headH * 0.36f),
        tipSize = Size(headW * 0.52f, headH * 0.72f),
        headTopLeft = Offset(headCenter.x - headW * 0.5f, headCenter.y - headH * 0.5f),
        headSize = Size(headW, headH),
        headBrush = Brush.verticalGradient(
            colors = listOf(Color(0xFFFFFFFF), Color(0xFFE5E9F2)),
            startY = headCenter.y - headH * 0.5f,
            endY = headCenter.y + headH * 0.5f
        ),
        headStroke = Stroke(width = headStrokePx),
        meshTopLeft = Offset(meshCenter.x - headW * 0.14f, meshCenter.y - headH * 0.09f),
        meshSize = Size(headW * 0.28f, headH * 0.18f),
        sensorCenter = Offset(headCenter.x + dir * (headW * 0.12f), headCenter.y + headH * 0.12f),
        sensorRadius = headW * 0.085f
    )
}

private fun DrawScope.drawCachedStemEarbud(bud: CachedStemEarbudGeometry) {
    // Tapered 3D white stem
    drawPath(path = bud.stemPath, brush = bud.stemBrush)

    // Metallic charging tip at bottom of stem
    drawRoundRect(
        color = Color(0xFFB4BCCB),
        topLeft = bud.stemTipTopLeft,
        size = bud.stemTipSize,
        cornerRadius = bud.stemTipCorner
    )

    // Ergonomic rounded acoustic head tilted outward
    rotate(degrees = bud.headDegrees, pivot = bud.headCenter) {
        drawOval(
            color = Color(0xFFE6EAF2),
            topLeft = bud.tipTopLeft,
            size = bud.tipSize
        )
        drawOval(
            brush = bud.headBrush,
            topLeft = bud.headTopLeft,
            size = bud.headSize
        )
        drawOval(
            color = Color(0xFFCBD2DF),
            topLeft = bud.headTopLeft,
            size = bud.headSize,
            style = bud.headStroke
        )
        drawOval(
            color = Color(0xFF282C34),
            topLeft = bud.meshTopLeft,
            size = bud.meshSize
        )
        drawCircle(
            color = Color(0xFF14171D),
            radius = bud.sensorRadius,
            center = bud.sensorCenter
        )
    }
}
