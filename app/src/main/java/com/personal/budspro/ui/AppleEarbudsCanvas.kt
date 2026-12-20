package com.personal.budspro.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.unit.dp

@Composable
fun AppleEarbudsCanvas(
    isLowBattery: Boolean,
    isCharging: Boolean,
    modifier: Modifier = Modifier
) {
    var opened by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { opened = true }

    val openProgress by animateFloatAsState(
        targetValue = if (opened) 1f else 0f,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "lid_open"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "buds_float")
    val floatFactor by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float_offset"
    )

    val ledColor = if (isLowBattery || isCharging) Color(0xFFF59E0B) else Color(0xFF22C55E)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f

        val caseW = w * 0.78f
        val caseH = h * 0.43f
        val caseLeft = cx - caseW / 2f
        val caseTop = h * 0.49f
        val caseCorner = caseH * 0.34f

        // 1. Soft grounding shadow below case
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color.Black.copy(alpha = 0.22f), Color.Transparent),
                center = Offset(cx, caseTop + caseH + h * 0.035f),
                radius = caseW * 0.46f
            ),
            topLeft = Offset(cx - caseW * 0.44f, caseTop + caseH - h * 0.01f),
            size = Size(caseW * 0.88f, h * 0.08f)
        )

        // 2. Physically attached hinged lid opening at the top-back seam
        val hingeY = caseTop + caseH * 0.08f
        val lidH = caseH * 0.44f * openProgress
        if (lidH > 1f) {
            val lidTop = hingeY - lidH
            val lidCorner = caseCorner * 0.92f

            // Outer glossy lid shell
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFE9EDF4), Color(0xFFFFFFFF)),
                    startY = lidTop,
                    endY = hingeY + caseH * 0.06f
                ),
                topLeft = Offset(caseLeft + caseW * 0.015f, lidTop),
                size = Size(caseW * 0.97f, lidH + caseH * 0.06f),
                cornerRadius = CornerRadius(lidCorner, lidCorner)
            )

            // Recessed inner lid cavity
            val insetX = caseW * 0.08f
            val insetY = lidH * 0.16f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFCED4E0), Color(0xFFE3E7F0)),
                    startY = lidTop + insetY,
                    endY = hingeY
                ),
                topLeft = Offset(caseLeft + insetX, lidTop + insetY),
                size = Size(caseW - insetX * 2f, (lidH - insetY * 0.7f).coerceAtLeast(2f)),
                cornerRadius = CornerRadius(lidCorner * 0.7f, lidCorner * 0.7f)
            )

            // Brushed metallic hinge bar connecting lid & body
            val hingeW = caseW * 0.44f
            drawRoundRect(
                color = Color(0xFFB8C0CE),
                topLeft = Offset(cx - hingeW / 2f, hingeY - 2.dp.toPx()),
                size = Size(hingeW, 4.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
        }

        // 3. Sculpted Left & Right Stem Earbuds emerging from open case slots
        val budRise = h * 0.14f * openProgress + (floatFactor * 2.5.dp.toPx() * openProgress)
        val leftBudX = cx - caseW * 0.21f
        val rightBudX = cx + caseW * 0.21f
        val stemBottomY = caseTop + caseH * 0.46f - budRise

        drawStemEarbud(
            centerX = leftBudX,
            stemBottomY = stemBottomY,
            caseW = caseW,
            caseH = caseH,
            isLeft = true
        )
        drawStemEarbud(
            centerX = rightBudX,
            stemBottomY = stemBottomY,
            caseW = caseW,
            caseH = caseH,
            isLeft = false
        )

        // 4. Front Lower Charging Case Body (covers lower stems cleanly)
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFFFFFFF),
                    Color(0xFFF3F5F9),
                    Color(0xFFE1E5EE)
                ),
                startY = caseTop,
                endY = caseTop + caseH
            ),
            topLeft = Offset(caseLeft, caseTop),
            size = Size(caseW, caseH),
            cornerRadius = CornerRadius(caseCorner, caseCorner)
        )

        // Crisp 3D rim border & top highlight on case body
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.9f),
                    Color(0xFFC5CCD8).copy(alpha = 0.75f)
                ),
                startY = caseTop,
                endY = caseTop + caseH
            ),
            topLeft = Offset(caseLeft, caseTop),
            size = Size(caseW, caseH),
            cornerRadius = CornerRadius(caseCorner, caseCorner),
            style = Stroke(width = 1.dp.toPx())
        )

        // Horizontal lid seam groove & subtle front finger notch
        val seamY = caseTop + caseH * 0.14f
        drawLine(
            color = Color(0xFFCBD2DF),
            start = Offset(caseLeft + caseW * 0.04f, seamY),
            end = Offset(caseLeft + caseW * 0.96f, seamY),
            strokeWidth = 1.dp.toPx(),
            cap = StrokeCap.Round
        )
        val notchW = caseW * 0.20f
        drawRoundRect(
            color = Color(0xFFD5DCE7),
            topLeft = Offset(cx - notchW / 2f, seamY - 1.5.dp.toPx()),
            size = Size(notchW, 3.dp.toPx()),
            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
        )

        // 5. Glowing Front Status LED
        val ledCenter = Offset(cx, caseTop + caseH * 0.56f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(ledColor.copy(alpha = 0.55f), Color.Transparent),
                center = ledCenter,
                radius = 11.dp.toPx()
            ),
            radius = 11.dp.toPx(),
            center = ledCenter
        )
        drawCircle(
            color = ledColor,
            radius = 3.2.dp.toPx(),
            center = ledCenter
        )
    }
}

private fun DrawScope.drawStemEarbud(
    centerX: Float,
    stemBottomY: Float,
    caseW: Float,
    caseH: Float,
    isLeft: Boolean
) {
    val stemW = caseW * 0.082f
    val stemH = caseH * 0.56f
    val stemTopY = stemBottomY - stemH
    val dir = if (isLeft) -1f else 1f

    // Tapered 3D white stem
    val stemPath = Path().apply {
        moveTo(centerX - stemW * 0.52f, stemTopY)
        lineTo(centerX + stemW * 0.52f, stemTopY)
        lineTo(centerX + stemW * 0.44f, stemBottomY)
        lineTo(centerX - stemW * 0.44f, stemBottomY)
        close()
    }
    drawPath(
        path = stemPath,
        brush = Brush.horizontalGradient(
            colors = listOf(Color(0xFFDCE1EB), Color(0xFFFFFFFF), Color(0xFFD3D9E5)),
            startX = centerX - stemW,
            endX = centerX + stemW
        )
    )

    // Metallic charging tip at bottom of stem
    drawRoundRect(
        color = Color(0xFFB4BCCB),
        topLeft = Offset(centerX - stemW * 0.42f, stemBottomY - 3.dp.toPx()),
        size = Size(stemW * 0.84f, 3.dp.toPx()),
        cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
    )

    // Ergonomic rounded acoustic head tilted outward
    val headW = caseW * 0.215f
    val headH = caseH * 0.30f
    val headCenter = Offset(centerX + dir * (headW * 0.24f), stemTopY + headH * 0.18f)

    rotate(degrees = dir * 12f, pivot = headCenter) {
        // Outer silicone tip contour
        val tipCenter = Offset(headCenter.x + dir * (headW * 0.36f), headCenter.y - headH * 0.06f)
        drawOval(
            color = Color(0xFFE6EAF2),
            topLeft = Offset(tipCenter.x - headW * 0.26f, tipCenter.y - headH * 0.36f),
            size = Size(headW * 0.52f, headH * 0.72f)
        )

        // Main glossy white earbud head
        drawOval(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFFFFFFF), Color(0xFFE5E9F2)),
                startY = headCenter.y - headH * 0.5f,
                endY = headCenter.y + headH * 0.5f
            ),
            topLeft = Offset(headCenter.x - headW * 0.5f, headCenter.y - headH * 0.5f),
            size = Size(headW, headH)
        )
        drawOval(
            color = Color(0xFFCBD2DF),
            topLeft = Offset(headCenter.x - headW * 0.5f, headCenter.y - headH * 0.5f),
            size = Size(headW, headH),
            style = Stroke(width = 0.8.dp.toPx())
        )

        // Dark acoustic vent mesh
        val meshCenter = Offset(headCenter.x - dir * (headW * 0.08f), headCenter.y - headH * 0.14f)
        drawOval(
            color = Color(0xFF282C34),
            topLeft = Offset(meshCenter.x - headW * 0.14f, meshCenter.y - headH * 0.09f),
            size = Size(headW * 0.28f, headH * 0.18f)
        )

        // Glossy black optical in-ear sensor dot
        drawCircle(
            color = Color(0xFF14171D),
            radius = headW * 0.085f,
            center = Offset(headCenter.x + dir * (headW * 0.12f), headCenter.y + headH * 0.12f)
        )
    }
}