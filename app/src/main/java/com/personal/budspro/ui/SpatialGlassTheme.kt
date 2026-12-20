package com.personal.budspro.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.view.Window
import android.view.WindowManager
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider

/**
 * Shared motion tokens matching Specification #15.
 * Reuse these constants and transitions across all UI components to keep
 * motion refined, controlled, and free of redundant animation spec allocations.
 */
object MotionTokens {
    // A. Shared Spring Configurations (Optimized for 120Hz fluid smoothness and organic spring physics)
    fun <T> responsiveSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.78f,
        stiffness = 260f
    )

    fun <T> softSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.84f,
        stiffness = 180f
    )

    fun <T> smoothProgressSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.90f,
        stiffness = 220f
    )

    fun <T> firmSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.88f,
        stiffness = 380f
    )

    val ResponsiveFloatSpring: SpringSpec<Float> = responsiveSpring()
    val SoftFloatSpring: SpringSpec<Float> = softSpring()
    val SoftIntOffsetSpring: SpringSpec<IntOffset> = softSpring()
    val SoftIntSizeSpring: SpringSpec<IntSize> = softSpring()
    val SmoothProgressFloatSpring: SpringSpec<Float> = smoothProgressSpring()
    val FirmFloatSpring: SpringSpec<Float> = firmSpring()

    val EarbudSwitchFloatSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.82f,
        stiffness = 220f
    )
    val EarbudSwitchIntOffsetSpring: SpringSpec<IntOffset> = spring(
        dampingRatio = 0.82f,
        stiffness = 220f
    )

    // B. Button Press and Release
    const val ButtonPressedScale = 0.96f
    const val ButtonNormalScale = 1.0f

    // C. Card Entrance
    const val CardEnterAlphaDurationMs = 220
    const val CardEnterInitialScale = 0.96f
    val CardEnterTranslationY: Dp = 12.dp

    // D. Card Disappearance
    const val CardExitDurationMs = 160
    const val CardExitTargetScale = 0.98f

    // E. Toggle Animation
    const val ToggleTrackDurationMs = 180

    // G. Left/Right Earbud Switching
    const val EarbudSwitchEnterFadeMs = 200
    const val EarbudSwitchExitFadeMs = 180
    const val EarbudSwitchEnterScale = 0.97f
    const val EarbudSwitchExitScale = 0.98f
    val EarbudSwitchTranslationX: Dp = 8.dp

    // H. Rings and Conditional Elements
    const val ElementEnterFadeMs = 200
    const val ElementEnterInitialScale = 0.94f
    const val ElementExitFadeMs = 160
    const val ElementExitTargetScale = 0.98f

    // Reusable Tween Specs
    val CardEnterAlphaTween: TweenSpec<Float> = tween(
        durationMillis = CardEnterAlphaDurationMs,
        easing = FastOutSlowInEasing
    )
    val CardExitTween: TweenSpec<Float> = tween(
        durationMillis = CardExitDurationMs,
        easing = FastOutLinearInEasing
    )
    val CardExitIntSizeTween: TweenSpec<IntSize> = tween(
        durationMillis = CardExitDurationMs,
        easing = FastOutLinearInEasing
    )
    val ToggleColorTween: TweenSpec<Color> = tween(
        durationMillis = ToggleTrackDurationMs,
        easing = FastOutSlowInEasing
    )
    val ElementEnterAlphaTween: TweenSpec<Float> = tween(
        durationMillis = ElementEnterFadeMs,
        easing = FastOutSlowInEasing
    )
    val ElementExitTween: TweenSpec<Float> = tween(
        durationMillis = ElementExitFadeMs,
        easing = FastOutLinearInEasing
    )
    val EarbudSwitchEnterFadeTween: TweenSpec<Float> = tween(
        durationMillis = EarbudSwitchEnterFadeMs,
        easing = FastOutSlowInEasing
    )
    val EarbudSwitchExitFadeTween: TweenSpec<Float> = tween(
        durationMillis = EarbudSwitchExitFadeMs,
        easing = FastOutLinearInEasing
    )
    val EarbudSwitchExitOffsetTween: TweenSpec<IntOffset> = tween(
        durationMillis = EarbudSwitchExitFadeMs,
        easing = FastOutLinearInEasing
    )

    // C. Coordinated Card Entrance Transition
    fun cardEnterTransition(
        translationYPx: Int,
        expandVertically: Boolean = false
    ): EnterTransition {
        val base = fadeIn(animationSpec = CardEnterAlphaTween) +
            scaleIn(
                initialScale = CardEnterInitialScale,
                animationSpec = SoftFloatSpring
            ) +
            slideInVertically(
                initialOffsetY = { translationYPx },
                animationSpec = SoftIntOffsetSpring
            )
        return if (expandVertically) {
            expandVertically(
                expandFrom = Alignment.Top,
                animationSpec = SoftIntSizeSpring
            ) + base
        } else {
            base
        }
    }

    // D. Coordinated Card Exit Transition
    fun cardExitTransition(
        shrinkVertically: Boolean = false
    ): ExitTransition {
        val base = fadeOut(animationSpec = CardExitTween) +
            scaleOut(
                targetScale = CardExitTargetScale,
                animationSpec = CardExitTween
            )
        return if (shrinkVertically) {
            shrinkVertically(
                shrinkTowards = Alignment.Top,
                animationSpec = CardExitIntSizeTween
            ) + base
        } else {
            base
        }
    }

    // G. Left/Right Earbud Content Switch Transition
    fun earbudSwitchTransition(
        forward: Boolean,
        slideOffsetPx: Int
    ): ContentTransform {
        val direction = if (forward) 1 else -1
        val enter = fadeIn(animationSpec = EarbudSwitchEnterFadeTween) +
            scaleIn(
                initialScale = EarbudSwitchEnterScale,
                animationSpec = EarbudSwitchFloatSpring
            ) +
            slideInHorizontally(
                initialOffsetX = { slideOffsetPx * direction },
                animationSpec = EarbudSwitchIntOffsetSpring
            )
        val exit = fadeOut(animationSpec = EarbudSwitchExitFadeTween) +
            scaleOut(
                targetScale = EarbudSwitchExitScale,
                animationSpec = EarbudSwitchExitFadeTween
            ) +
            slideOutHorizontally(
                targetOffsetX = { -slideOffsetPx * direction },
                animationSpec = EarbudSwitchExitOffsetTween
            )
        return enter.togetherWith(exit)
    }

    // H. Rings and Conditional Elements
    fun elementEnterTransition(): EnterTransition =
        fadeIn(animationSpec = ElementEnterAlphaTween) +
            scaleIn(
                initialScale = ElementEnterInitialScale,
                animationSpec = SoftFloatSpring
            )

    fun elementExitTransition(): ExitTransition =
        fadeOut(animationSpec = ElementExitTween) +
            scaleOut(
                targetScale = ElementExitTargetScale,
                animationSpec = ElementExitTween
            )
}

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
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val topOrbRadius = size.width * 0.95f
                    val bottomOrbRadius = size.width * 0.82f
                    if (topOrbRadius <= 0f || bottomOrbRadius <= 0f) {
                        return@drawWithCache onDrawBehind {}
                    }

                    val topOrbCenter = Offset(size.width * 0.5f, size.height * 0.18f)
                    val topBrush = Brush.radialGradient(
                        colors = listOf(tokens.orbPrimaryColor, Color.Transparent),
                        center = topOrbCenter,
                        radius = topOrbRadius
                    )

                    val bottomOrbCenter = Offset(size.width * 0.85f, size.height * 0.78f)
                    val bottomBrush = Brush.radialGradient(
                        colors = listOf(tokens.orbSecondaryColor, Color.Transparent),
                        center = bottomOrbCenter,
                        radius = bottomOrbRadius
                    )

                    onDrawBehind {
                        drawCircle(
                            brush = topBrush,
                            radius = topOrbRadius,
                            center = topOrbCenter
                        )
                        drawCircle(
                            brush = bottomBrush,
                            radius = bottomOrbRadius,
                            center = bottomOrbCenter
                        )
                    }
                }
        )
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

    return this
        .then(shadowMod)
        .clip(shape)
        .background(baseFill)
        .background(tokens.glassCardGradient)
        .border(width = 1.dp, color = tokens.glassBorderOuter, shape = shape)
        .drawWithCache {
            val strokePx = 1.dp.toPx()
            val rPx = cornerRadius.toPx()
            val specularBrush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to tokens.glassBorderSpecularTop,
                    0.32f to Color.Transparent,
                    1.00f to Color.Transparent
                )
            )
            val topLeft = Offset(strokePx * 0.5f, strokePx * 0.5f)
            val rectSize = Size(
                (size.width - strokePx).coerceAtLeast(0f),
                (size.height - strokePx).coerceAtLeast(0f)
            )
            val cr = CornerRadius(rPx, rPx)
            val stroke = Stroke(width = strokePx)
            onDrawWithContent {
                drawContent()
                drawRoundRect(
                    brush = specularBrush,
                    topLeft = topLeft,
                    size = rectSize,
                    cornerRadius = cr,
                    style = stroke
                )
            }
        }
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
        .drawWithCache {
            val strokePx = 1.dp.toPx()
            val rPx = cornerRadiusForSpecular.toPx()
            val topTint = if (pressedHighlight) {
                tokens.glassBorderSpecularTop.copy(alpha = 1f)
            } else {
                tokens.glassBorderSpecularTop
            }
            val specularBrush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to topTint,
                    0.38f to Color.Transparent,
                    1.00f to Color.Transparent
                )
            )
            val topLeft = Offset(strokePx * 0.5f, strokePx * 0.5f)
            val rectSize = Size(
                (size.width - strokePx).coerceAtLeast(0f),
                (size.height - strokePx).coerceAtLeast(0f)
            )
            val cr = CornerRadius(rPx, rPx)
            val stroke = Stroke(width = strokePx)
            onDrawWithContent {
                drawContent()
                drawRoundRect(
                    brush = specularBrush,
                    topLeft = topLeft,
                    size = rectSize,
                    cornerRadius = cr,
                    style = stroke
                )
            }
        }
}

/**
 * Reusable graphics-layer press scale (Section B):
 * immediate transition to 0.96f on press, Responsive Spring release to 1.0f.
 * Reads State<Float>.value inside graphicsLayer to avoid recomposition per frame.
 */
fun Modifier.spatialPressScale(
    interactionSource: InteractionSource,
    enabled: Boolean = true
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressActive = isPressed && enabled
    val scaleState = animateFloatAsState(
        targetValue = if (pressActive) MotionTokens.ButtonPressedScale else MotionTokens.ButtonNormalScale,
        animationSpec = MotionTokens.ResponsiveFloatSpring,
        label = "glass_tactile_scale"
    )
    this.graphicsLayer {
        val currentScale = scaleState.value
        scaleX = currentScale
        scaleY = currentScale
    }
}

/**
 * Coordinated graphics-layer card entrance (Section C) and exit (Section D).
 * Runs alpha, scale, and translationY together without triggering recomposition per frame.
 */
fun Modifier.spatialCardEntrance(
    visible: Boolean = true
): Modifier = composed {
    var mounted by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { mounted = true }

    val targetVisible = mounted && visible
    val density = LocalDensity.current
    val initialOffsetPx = remember(density) {
        with(density) { MotionTokens.CardEnterTranslationY.toPx() }
    }

    val alphaState = animateFloatAsState(
        targetValue = if (targetVisible) 1f else 0f,
        animationSpec = if (targetVisible) MotionTokens.CardEnterAlphaTween else MotionTokens.CardExitTween,
        label = "card_entrance_alpha"
    )
    val scaleState = animateFloatAsState(
        targetValue = when {
            targetVisible -> 1f
            !mounted -> MotionTokens.CardEnterInitialScale
            else -> MotionTokens.CardExitTargetScale
        },
        animationSpec = if (targetVisible) MotionTokens.SoftFloatSpring else MotionTokens.CardExitTween,
        label = "card_entrance_scale"
    )
    val translationYState = animateFloatAsState(
        targetValue = when {
            targetVisible -> 0f
            !mounted -> initialOffsetPx
            else -> 0f
        },
        animationSpec = if (targetVisible) MotionTokens.SoftFloatSpring else MotionTokens.CardExitTween,
        label = "card_entrance_translation_y"
    )

    this.graphicsLayer {
        alpha = alphaState.value
        val currentScale = scaleState.value
        scaleX = currentScale
        scaleY = currentScale
        translationY = translationYState.value
    }
}

fun Modifier.spatialGlassClickable(
    enabled: Boolean = true,
    rippleColor: Color = Color.White.copy(alpha = 0.28f),
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    this
        .spatialPressScale(
            interactionSource = interactionSource,
            enabled = enabled
        )
        .clickable(
            interactionSource = interactionSource,
            indication = ripple(bounded = true, color = rippleColor),
            enabled = enabled,
            onClick = onClick
        )
}

fun Modifier.optionalBackdropBlur(radiusDp: Dp): Modifier = composed {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val density = LocalDensity.current
        val cachedEffect = remember(radiusDp, density) {
            val px = with(density) { radiusDp.toPx() }
            if (px > 0f) {
                RenderEffect
                    .createBlurEffect(px, px, Shader.TileMode.CLAMP)
                    .asComposeRenderEffect()
            } else {
                null
            }
        }
        if (cachedEffect != null) {
            this.graphicsLayer {
                renderEffect = cachedEffect
            }
        } else {
            this
        }
    } else {
        this
    }
}
