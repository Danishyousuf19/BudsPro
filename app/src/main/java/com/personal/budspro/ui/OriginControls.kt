package com.personal.budspro.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * OriginOS 6 & 7 Capsule Slider (Section 8.4):
 * - 18dp height pill track with dynamic #1B76FF -> #34B6FF linear fill
 * - 22dp white thumb with 2.5dp accent stroke and soft blue glow
 * - Tabular numerals ("tnum") on value readout pill
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OriginCapsuleSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    tokens: SpatialGlassTokens,
    onValueChange: (Float) -> Unit
) {
    val activeBrush = Brush.horizontalGradient(
        colors = listOf(tokens.accentGradStart, tokens.accentGradEnd)
    )

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = tokens.textPrimary
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(tokens.accentTint)
                    .border(1.dp, tokens.accentBorder, CircleShape)
                    .padding(horizontal = 9.dp, vertical = 2.dp)
            ) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.ExtraBold,
                    color = tokens.accentText
                )
            }
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.height(28.dp),
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = tokens.accent,
                inactiveTrackColor = tokens.trackBg
            ),
            thumb = {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .shadow(
                            elevation = 8.dp,
                            shape = CircleShape,
                            ambientColor = tokens.accentGlow,
                            spotColor = tokens.accentGlow
                        )
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(2.5.dp, tokens.accent, CircleShape)
                )
            },
            track = { sliderState ->
                val span = (range.endInclusive - range.start).coerceAtLeast(0.0001f)
                val fraction = ((sliderState.value - range.start) / span).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(CircleShape)
                        .background(tokens.trackBg)
                        .border(1.dp, tokens.trackBorder, CircleShape)
                        .drawWithContent {
                            drawContent()
                            clipRect(
                                left = 0f,
                                top = 0f,
                                right = size.width * fraction,
                                bottom = size.height
                            ) {
                                drawRect(brush = activeBrush)
                            }
                        }
                )
            }
        )
    }
}

/**
 * OriginOS 6 & 7 Modal Checkmark Circle (Section 9.2):
 * 24dp circle with --accent-grad fill and pop-in scale(0.3) rotate(-20deg) -> 1, 0deg.
 */
@Composable
fun OriginAnimatedCheckmark(
    selected: Boolean,
    tokens: SpatialGlassTokens,
    modifier: Modifier = Modifier
) {
    val progress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (tokens.reducedMotion) 1 else MotionSpecs.CHECKMARK_POP_MS,
            easing = MotionSpecs.SpringBouncy
        ),
        label = "checkmark_pop"
    )
    val fade by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (tokens.reducedMotion) 1 else 200,
            easing = MotionSpecs.EaseSmooth
        ),
        label = "checkmark_fade"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(24.dp)
            .graphicsLayer {
                scaleX = 0.3f + 0.7f * progress
                scaleY = 0.3f + 0.7f * progress
                rotationZ = -20f * (1f - progress)
                alpha = fade
            }
            .shadow(
                elevation = 8.dp,
                shape = CircleShape,
                ambientColor = tokens.accentGlow,
                spotColor = tokens.accentGlow
            )
            .clip(CircleShape)
            .background(tokens.accentGrad)
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(14.dp)
        )
    }
}

/**
 * OriginOS Header Icon Badge (Section 7): 40dp x 40dp squircle, tinted fill, accent border.
 */
@Composable
fun OriginHeaderIconBadge(
    tokens: SpatialGlassTokens,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(40.dp)
            .shadow(
                elevation = 6.dp,
                shape = RoundedCornerShape(13.dp),
                ambientColor = tokens.accentGlow,
                spotColor = tokens.accentGlow
            )
            .clip(RoundedCornerShape(13.dp))
            .background(tokens.accentTint)
            .border(1.dp, tokens.accentBorder, RoundedCornerShape(13.dp))
    ) {
        content()
    }
}
