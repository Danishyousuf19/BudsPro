package com.personal.budspro.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.view.Window
import android.view.WindowManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider

@Immutable
data class SpatialGlassTokens(
    val isDark: Boolean,
    val baseBgBrush: Brush,
    val orbPrimaryColor: Color,
    val orbSecondaryColor: Color,
    val glassCardBase: Color,
    val glassCardGradient: Brush,
    val glassElevatedPillBrush: Brush,
    val glassElevatedShadowColor: Color,
    val glassRecessedWell: Color,
    val glassBorderOuter: Color,
    val glassBorderSpecularTop: Color,
    val glassModalBase: Color,
    val modalScrimColor: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accentEmerald: Color,
    val accentEmeraldHighlight: Color,
    val accentEmeraldGlassFill: Color,
    val accentEmeraldGlassBorder: Color,
    val dangerRed: Color,
    val dangerGlassFill: Color,
    val dangerGlassBorder: Color,
    val warningAmber: Color
)

fun rememberSpatialGlassTokens(isDark: Boolean): SpatialGlassTokens {
    return if (isDark) {
        SpatialGlassTokens(
            isDark = true,
            baseBgBrush = Brush.verticalGradient(
                colors = listOf(Color(0xFF000000), Color(0xFF09090B))
            ),
            orbPrimaryColor = Color(0xFF22C55E).copy(alpha = 0.08f),
            orbSecondaryColor = Color(0xFF27272A).copy(alpha = 0.20f),
            glassCardBase = Color(0xFF121215).copy(alpha = 0.85f),
            glassCardGradient = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.06f),
                    Color.White.copy(alpha = 0.015f)
                ),
                start = Offset.Zero,
                end = Offset.Infinite
            ),
            glassElevatedPillBrush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF27272A),
                    Color(0xFF18181B)
                )
            ),
            glassElevatedShadowColor = Color.Transparent,
            glassRecessedWell = Color(0xFF09090B),
            glassBorderOuter = Color(0xFF27272A),
            glassBorderSpecularTop = Color.White.copy(alpha = 0.18f),
            glassModalBase = Color(0xFF121215).copy(alpha = 0.95f),
            modalScrimColor = Color.Black.copy(alpha = 0.70f),
            textPrimary = Color(0xFFF8FAFC),
            textSecondary = Color(0xFFA1A1AA),
            textMuted = Color(0xFF71717A),
            accentEmerald = Color(0xFF16A34A),
            accentEmeraldHighlight = Color(0xFF22C55E),
            accentEmeraldGlassFill = Color(0xFF22C55E).copy(alpha = 0.12f),
            accentEmeraldGlassBorder = Color(0xFF22C55E).copy(alpha = 0.35f),
            dangerRed = Color(0xFFEF4444),
            dangerGlassFill = Color(0xFFEF4444).copy(alpha = 0.14f),
            dangerGlassBorder = Color(0xFFEF4444).copy(alpha = 0.35f),
            warningAmber = Color(0xFFF59E0B)
        )
    } else {
        SpatialGlassTokens(
            isDark = false,
            baseBgBrush = Brush.verticalGradient(
                colors = listOf(Color(0xFFF8FAFC), Color(0xFFF1F5F9))
            ),
            orbPrimaryColor = Color(0xFF16A34A).copy(alpha = 0.10f),
            orbSecondaryColor = Color(0xFFE2E8F0).copy(alpha = 0.50f),
            glassCardBase = Color.White.copy(alpha = 0.92f),
            glassCardGradient = Brush.linearGradient(
                colors = listOf(
                    Color.White,
                    Color(0xFFF8FAFC)
                ),
                start = Offset.Zero,
                end = Offset.Infinite
            ),
            glassElevatedPillBrush = Brush.verticalGradient(
                colors = listOf(
                    Color.White,
                    Color(0xFFF1F5F9)
                )
            ),
            glassElevatedShadowColor = Color(0xFF0F172A).copy(alpha = 0.06f),
            glassRecessedWell = Color(0xFFF1F5F9),
            glassBorderOuter = Color(0xFFE2E8F0),
            glassBorderSpecularTop = Color.White,
            glassModalBase = Color.White.copy(alpha = 0.98f),
            modalScrimColor = Color(0xFF09090B).copy(alpha = 0.45f),
            textPrimary = Color(0xFF09090B),
            textSecondary = Color(0xFF475569),
            textMuted = Color(0xFF64748B),
            accentEmerald = Color(0xFF16A34A),
            accentEmeraldHighlight = Color(0xFF22C55E),
            accentEmeraldGlassFill = Color(0xFF16A34A).copy(alpha = 0.12f),
            accentEmeraldGlassBorder = Color(0xFF16A34A).copy(alpha = 0.30f),
            dangerRed = Color(0xFFDC2626),
            dangerGlassFill = Color(0xFFDC2626).copy(alpha = 0.12f),
            dangerGlassBorder = Color(0xFFDC2626).copy(alpha = 0.30f),
            warningAmber = Color(0xFFD97706)
        )
    }
}

/**
 * Enables genuine hardware background blur behind Dialog windows on Android 12–16+ (API 31+).
 */
@Composable
fun ApplyNativeDialogBlur(blurRadiusPx: Int = 48) {
    val view = LocalView.current
    DisposableEffect(view, blurRadiusPx) {
        val window: Window? = (view.parent as? DialogWindowProvider)?.window
            ?: view.context.findActivityWindow()
        if (window != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.attributes = window.attributes.apply {
                    blurBehindRadius = blurRadiusPx
                }
            }
        }
        onDispose {
            if (window != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    window.attributes = window.attributes.apply {
                        blurBehindRadius = 0
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findActivityWindow(): Window? {
    return when (this) {
        is Activity -> window
        is ContextWrapper -> baseContext.findActivityWindow()
        else -> null
    }
}

@Composable
fun SpatialAmbientBackground(
    tokens: SpatialGlassTokens,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.baseBgBrush)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val topOrbCenter = Offset(size.width * 0.5f, size.height * 0.18f)
            val topOrbRadius = size.width * 0.95f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(tokens.orbPrimaryColor, Color.Transparent),
                    center = topOrbCenter,
                    radius = topOrbRadius
                ),
                radius = topOrbRadius,
                center = topOrbCenter
            )

            val bottomOrbCenter = Offset(size.width * 0.85f, size.height * 0.78f)
            val bottomOrbRadius = size.width * 0.82f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(tokens.orbSecondaryColor, Color.Transparent),
                    center = bottomOrbCenter,
                    radius = bottomOrbRadius
                ),
                radius = bottomOrbRadius,
                center = bottomOrbCenter
            )
        }
        content()
    }
}

fun Modifier.spatialGlassCard(
    tokens: SpatialGlassTokens,
    cornerRadius: Dp = 24.dp,
    isModal: Boolean = false
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    val baseFill = if (isModal) tokens.glassModalBase else tokens.glassCardBase
    val shadowMod = if (!tokens.isDark) {
        Modifier.shadow(
            elevation = if (isModal) 18.dp else 6.dp,
            shape = shape,
            ambientColor = Color(0xFF0F172A).copy(alpha = 0.08f),
            spotColor = Color(0xFF0F172A).copy(alpha = 0.08f)
        )
    } else {
        Modifier
    }

    // Diagonal 2-opposite-corner glass border for both dark & light modes (Reference Popup Border)
    val borderBrush = if (tokens.isDark) {
        Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color.White.copy(alpha = 0.40f),
                0.23f to Color.White.copy(alpha = 0.15f),
                0.37f to Color.White.copy(alpha = 0.06f),
                0.63f to Color.White.copy(alpha = 0.06f),
                0.77f to Color.White.copy(alpha = 0.15f),
                1.00f to Color.White.copy(alpha = 0.40f)
            ),
            start = Offset.Zero,
            end = Offset.Infinite
        )
    } else {
        Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFF1E293B).copy(alpha = 0.88f),
                0.25f to Color(0xFF334155).copy(alpha = 0.60f),
                0.40f to Color(0xFF64748B).copy(alpha = 0.21f),
                0.60f to Color(0xFF64748B).copy(alpha = 0.21f),
                0.75f to Color(0xFF334155).copy(alpha = 0.60f),
                1.00f to Color(0xFF1E293B).copy(alpha = 0.88f)
            ),
            start = Offset.Zero,
            end = Offset.Infinite
        )
    }

    // Dark mode uses subtle black edge depth; light mode uses luminous white glass bevel
    val innerEdgeShadowColor = if (tokens.isDark) {
        Color.Black.copy(alpha = 0.16f)
    } else {
        Color.White.copy(alpha = 0.45f)
    }
    val innerRimHairlineColor = if (tokens.isDark) {
        Color.Black.copy(alpha = 0.22f)
    } else {
        Color.White.copy(alpha = 0.88f)
    }

    return this
        .then(shadowMod)
        .clip(shape)
        .background(baseFill)
        .background(tokens.glassCardGradient)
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
            val rPx = cornerRadius.toPx()
            drawRoundRect(
                color = innerRimHairlineColor,
                topLeft = Offset(insetPx, insetPx),
                size = Size(
                    (size.width - insetPx * 2f).coerceAtLeast(0f),
                    (size.height - insetPx * 2f).coerceAtLeast(0f)
                ),
                cornerRadius = CornerRadius((rPx - insetPx).coerceAtLeast(0f)),
                style = Stroke(width = 1.dp.toPx())
            )
        }
        .border(width = 1.2.dp, brush = borderBrush, shape = shape)
}

fun Modifier.spatialGlassElevatedPill(
    tokens: SpatialGlassTokens,
    shape: Shape,
    cornerRadiusForSpecular: Dp = 16.dp,
    pressedHighlight: Boolean = false
): Modifier {
    val shadowMod = if (!tokens.isDark && tokens.glassElevatedShadowColor != Color.Transparent) {
        Modifier.shadow(
            elevation = 6.dp,
            shape = shape,
            ambientColor = tokens.glassElevatedShadowColor,
            spotColor = tokens.glassElevatedShadowColor
        )
    } else {
        Modifier
    }

    return this
        .then(shadowMod)
        .clip(shape)
        .background(tokens.glassElevatedPillBrush)
        .border(width = 1.dp, color = tokens.glassBorderOuter, shape = shape)
        .drawWithContent {
            drawContent()
            val strokePx = 1.dp.toPx()
            val rPx = cornerRadiusForSpecular.toPx()
            val topTint = if (pressedHighlight) {
                tokens.glassBorderSpecularTop.copy(alpha = 1f)
            } else {
                tokens.glassBorderSpecularTop
            }
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to topTint,
                        0.38f to Color.Transparent,
                        1.00f to Color.Transparent
                    )
                ),
                topLeft = Offset(strokePx * 0.5f, strokePx * 0.5f),
                size = Size(
                    (size.width - strokePx).coerceAtLeast(0f),
                    (size.height - strokePx).coerceAtLeast(0f)
                ),
                cornerRadius = CornerRadius(rPx, rPx),
                style = Stroke(width = strokePx)
            )
        }
}

fun Modifier.spatialGlassClickable(
    enabled: Boolean = true,
    rippleColor: Color = Color.White.copy(alpha = 0.28f),
    shape: Shape? = null,
    onClick: () -> Unit
): Modifier = composed {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = 0.85f,
            stiffness = 380f
        ),
        label = "glass_tactile_scale"
    )
    val clipModifier = if (shape != null) Modifier.clip(shape) else Modifier
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .then(clipModifier)
        .clickable(
            interactionSource = interactionSource,
            indication = ripple(bounded = true, color = rippleColor),
            enabled = enabled,
            onClick = {
                triggerSmallVibration(context, haptic)
                onClick()
            }
        )
}

fun Modifier.spatialGlassCombinedClickable(
    enabled: Boolean = true,
    rippleColor: Color = Color.White.copy(alpha = 0.28f),
    shape: Shape? = null,
    syncHoldTimeoutMs: Long = 1000L,
    hardRefreshTimeoutMs: Long = 3000L,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
): Modifier = composed {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = 0.85f,
            stiffness = 380f
        ),
        label = "glass_tactile_scale"
    )
    val clipModifier = if (shape != null) Modifier.clip(shape) else Modifier
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .then(clipModifier)
        .indication(interactionSource, ripple(bounded = true, color = rippleColor))
        .pointerInput(enabled, onLongClick, onClick) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val press = PressInteraction.Press(down.position)
                scope.launch {
                    interactionSource.emit(press)
                }

                var syncReady = false
                var hardRefreshTriggered = false

                try {
                    val syncTimerJob = scope.launch {
                        delay(syncHoldTimeoutMs)
                        syncReady = true
                        triggerSmallVibration(context, haptic)
                    }

                    val hardRefreshJob = if (onLongClick != null) {
                        scope.launch {
                            delay(hardRefreshTimeoutMs)
                            hardRefreshTriggered = true
                            triggerSmallVibration(context, haptic)
                            interactionSource.emit(PressInteraction.Release(press))
                            delay(120L)
                            onLongClick()
                        }
                    } else null

                    val up = waitForUpOrCancellation()
                    syncTimerJob.cancel()
                    hardRefreshJob?.cancel()

                    if (!hardRefreshTriggered) {
                        scope.launch {
                            if (up != null) {
                                interactionSource.emit(PressInteraction.Release(press))
                            } else {
                                interactionSource.emit(PressInteraction.Cancel(press))
                            }
                        }
                    }

                    if (up != null && syncReady && !hardRefreshTriggered) {
                        onClick()
                    }
                } finally {
                    scope.launch {
                        interactionSource.emit(PressInteraction.Cancel(press))
                    }
                }
            }
        }
}

@SuppressLint("MissingPermission")
private fun triggerSmallVibration(context: Context, haptic: HapticFeedback) {
    runCatching {
        val vibrator = getVibrator(context)
        if (vibrator?.hasVibrator() == true) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(20L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(20L)
            }
        } else {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
}



private fun getVibrator(context: Context): Vibrator? {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        vm?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
}

fun Modifier.optionalBackdropBlur(radiusDp: Dp): Modifier = composed {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        this.graphicsLayer {
            val px = radiusDp.toPx()
            if (px > 0f) {
                renderEffect = RenderEffect
                    .createBlurEffect(px, px, Shader.TileMode.CLAMP)
                    .asComposeRenderEffect()
            }
        }
    } else {
        this
    }
}