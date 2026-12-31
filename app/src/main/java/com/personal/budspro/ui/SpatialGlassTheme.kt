package com.personal.budspro.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Window
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindowProvider
import com.personal.budspro.data.GlassTuningConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

// ---------------------------------------------------------------------------
// DESIGN TOKENS — OriginOS 6 & 7 (Obsidian Slate & Glacial Pearl)
// ---------------------------------------------------------------------------

@Immutable
data class SpatialGlassTokens(
    val isDark: Boolean,
    val tuning: GlassTuningConfig,
    val reducedMotion: Boolean,
    val appBg: Color,
    val baseBgBrush: Brush,
    val orb1Color: Color,
    val orb2Color: Color,
    val orb3Color: Color,
    val orb4Color: Color,
    val orbPrimaryColor: Color,
    val orbSecondaryColor: Color,
    // Primary glass surfaces (resolved from preset + custom overrides)
    val glassCardBase: Color,
    val glassModalBase: Color,
    val glassPopupBase: Color,
    val glassCardGradient: Brush,
    val glassElevatedPillBrush: Brush,
    val glassElevatedShadowColor: Color,
    val glassRecessedWell: Color,
    val nestedBg: Color,
    val nestedBorder: Color,
    val trackBg: Color,
    val trackBorder: Color,
    val ringTrack: Color,
    val ringInner: Color,
    val glassBorderOuter: Color,
    val glassBorderSpecularTop: Color,
    val glassBorderSpecularBottom: Color,
    val modalScrimColor: Color,
    val cardShadowColor: Color,
    val cardShadowElevation: Dp,
    // Header fade mask
    val headerFadeBrush: Brush,
    // Switch tokens
    val switchOffBg: Color,
    val switchOffBorder: Color,
    val switchOffThumb: Color,
    // Text hierarchy
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    // Primary Blue / Cyan Accent System
    val accent: Color,
    val accent2: Color,
    val accentGradStart: Color,
    val accentGradEnd: Color,
    val accentGrad: Brush,
    val accentTint: Color,
    val accentBorder: Color,
    val accentText: Color,
    val accentGlow: Color,
    // Semantic Mint / Coral / Warning
    val mint: Color,
    val mintText: Color,
    val mintFill: Color,
    val mintBorder: Color,
    val coral: Color,
    val coralBg: Color,
    val coralBorder: Color,
    val warningAmber: Color,
    // Battery ring gradient
    val batteryGradStart: Color,
    val batteryGradEnd: Color,
    // Toast pill
    val toastBg: Color,
    val toastBorder: Color,
    val toastText: Color,
    // Backward-compatible aliases mapped to OriginOS tokens
    val accentEmerald: Color,
    val accentEmeraldHighlight: Color,
    val accentEmeraldGlassFill: Color,
    val accentEmeraldGlassBorder: Color,
    val dangerRed: Color,
    val dangerGlassFill: Color,
    val dangerGlassBorder: Color,
    // Resolved dimensions & blur
    val blurRadiusDp: Dp,
    val saturation: Float,
    val enableRealTimeBlur: Boolean,
    val cardCornerRadius: Dp,
    val nestedCornerRadius: Dp,
    val cardPadding: Dp,
    val cardSpacing: Dp
)

@Composable
fun rememberSpatialGlassTokens(
    isDark: Boolean,
    tuning: GlassTuningConfig = LocalGlassTuning.current
): SpatialGlassTokens {
    val context = LocalContext.current
    val reducedMotion = remember(context) { MotionSpecs.isReducedMotionEnabled(context) }

    return remember(isDark, tuning, reducedMotion) {
        buildSpatialGlassTokens(isDark = isDark, tuning = tuning, reducedMotion = reducedMotion)
    }
}

fun buildSpatialGlassTokens(
    isDark: Boolean,
    tuning: GlassTuningConfig = GlassTuningConfig(),
    reducedMotion: Boolean = false
): SpatialGlassTokens {
    val supportsRenderEffect = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val effectiveBlurActive = supportsRenderEffect && tuning.enableRealTimeBlur && tuning.blurRadiusDp >= 0.5f

    // Pre-Android 12 or blur disabled: gracefully raise alpha toward Soft matte mist so legibility stays crisp
    val cardAlpha = if (effectiveBlurActive) {
        tuning.resolvedCardOpacity(isDark)
    } else if (tuning.cardOpacityOverride >= 0f) {
        tuning.cardOpacityOverride.coerceIn(0.10f, 0.98f)
    } else {
        if (isDark) 0.78f else 0.86f
    }

    val modalAlpha = if (effectiveBlurActive) {
        tuning.resolvedModalOpacity(isDark)
    } else if (tuning.modalOpacityOverride >= 0f) {
        tuning.modalOpacityOverride.coerceIn(0.20f, 0.98f)
    } else {
        if (isDark) 0.92f else 0.95f
    }

    val popupAlpha = tuning.resolvedPopupOpacity(isDark)
    val borderAlpha = tuning.resolvedBorderAlpha(isDark)
    val specularAlpha = tuning.resolvedSpecularAlpha(isDark)
    val orbScale = tuning.orbIntensity.coerceIn(0f, 1.8f)

    val toastBg = Color(0xFF0A0E18).copy(alpha = 0.92f)
    val toastBorder = Color.White.copy(alpha = 0.16f)
    val toastText = Color(0xFFF4F7FC)
    val mint = Color(0xFF1FD896)
    val coral = Color(0xFFFF4D61)
    val coralBg = coral.copy(alpha = 0.16f)
    val coralBorder = coral.copy(alpha = 0.34f)
    val warn = Color(0xFFF59E0B)

    return if (isDark) {
        val appBg = Color(0xFF05070B)
        val accent = Color(0xFF3B8DFF)
        val accent2 = Color(0xFF55D0FF)
        val accentGradStart = Color(0xFF1B76FF)
        val accentGradEnd = Color(0xFF34B6FF)
        val accentTint = Color(0xFF3B8DFF).copy(alpha = 0.16f)
        val accentBorder = Color(0xFF55D0FF).copy(alpha = 0.38f)
        val accentText = Color(0xFF72B6FF)
        val accentGlow = Color(0xFF3B8DFF).copy(alpha = 0.34f)
        val orb1 = Color(0xFF1B76FF).copy(alpha = (0.30f * orbScale).coerceIn(0f, 0.75f))
        val orb2 = Color(0xFF45C8FF).copy(alpha = (0.22f * orbScale).coerceIn(0f, 0.65f))
        val orb3 = Color(0xFF6E5CFF).copy(alpha = (0.20f * orbScale).coerceIn(0f, 0.60f))
        val orb4 = Color(0xFF1FD896).copy(alpha = (0.14f * orbScale).coerceIn(0f, 0.50f))

        SpatialGlassTokens(
            isDark = true,
            tuning = tuning,
            reducedMotion = reducedMotion,
            appBg = appBg,
            baseBgBrush = Brush.verticalGradient(listOf(appBg, Color(0xFF070A12))),
            orb1Color = orb1,
            orb2Color = orb2,
            orb3Color = orb3,
            orb4Color = orb4,
            orbPrimaryColor = orb1,
            orbSecondaryColor = orb2,
            glassCardBase = Color(0xFF181E2A).copy(alpha = cardAlpha),
            glassModalBase = Color(0xFF141A26).copy(alpha = modalAlpha),
            glassPopupBase = Color(0xFF121824).copy(alpha = popupAlpha),
            glassCardGradient = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = (specularAlpha * 0.24f).coerceIn(0f, 0.18f)),
                    Color.White.copy(alpha = 0.015f),
                    Color.Transparent
                )
            ),
            glassElevatedPillBrush = Brush.linearGradient(
                colors = listOf(accentGradStart, accentGradEnd)
            ),
            glassElevatedShadowColor = accentGlow,
            glassRecessedWell = Color.White.copy(alpha = 0.055f),
            nestedBg = Color.White.copy(alpha = 0.045f),
            nestedBorder = Color.White.copy(alpha = 0.085f),
            trackBg = Color.White.copy(alpha = 0.055f),
            trackBorder = Color.White.copy(alpha = 0.09f),
            ringTrack = Color.White.copy(alpha = 0.10f),
            ringInner = Color(0xFF0A0E16).copy(alpha = 0.65f),
            glassBorderOuter = Color.White.copy(alpha = borderAlpha),
            glassBorderSpecularTop = Color.White.copy(alpha = specularAlpha),
            glassBorderSpecularBottom = Color.White.copy(alpha = (specularAlpha * 0.18f).coerceIn(0f, 0.2f)),
            modalScrimColor = Color(0xFF03060C).copy(alpha = 0.62f),
            cardShadowColor = Color.Black.copy(alpha = 0.34f),
            cardShadowElevation = 14.dp,
            headerFadeBrush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFF05070B).copy(alpha = 0.88f),
                    0.70f to Color(0xFF05070B).copy(alpha = 0.64f),
                    1.00f to Color.Transparent
                )
            ),
            switchOffBg = Color.White.copy(alpha = 0.14f),
            switchOffBorder = Color.White.copy(alpha = 0.22f),
            switchOffThumb = Color(0xFFDCE6F7),
            textPrimary = Color(0xFFF4F7FC),
            textSecondary = Color(0xFFDAE4F4).copy(alpha = 0.72f),
            textMuted = Color(0xFFBAC8E0).copy(alpha = 0.50f),
            accent = accent,
            accent2 = accent2,
            accentGradStart = accentGradStart,
            accentGradEnd = accentGradEnd,
            accentGrad = Brush.linearGradient(listOf(accentGradStart, accentGradEnd)),
            accentTint = accentTint,
            accentBorder = accentBorder,
            accentText = accentText,
            accentGlow = accentGlow,
            mint = mint,
            mintText = mint,
            mintFill = mint.copy(alpha = 0.14f),
            mintBorder = mint.copy(alpha = 0.34f),
            coral = coral,
            coralBg = coralBg,
            coralBorder = coralBorder,
            warningAmber = warn,
            batteryGradStart = Color(0xFF1B76FF),
            batteryGradEnd = Color(0xFF2CE0B8),
            toastBg = toastBg,
            toastBorder = toastBorder,
            toastText = toastText,
            // Mapped aliases so existing components seamlessly adopt the Obsidian Slate accent
            accentEmerald = accentGradStart,
            accentEmeraldHighlight = accentText,
            accentEmeraldGlassFill = accentTint,
            accentEmeraldGlassBorder = accentBorder,
            dangerRed = coral,
            dangerGlassFill = coralBg,
            dangerGlassBorder = coralBorder,
            blurRadiusDp = tuning.blurRadiusDp.dp,
            saturation = tuning.saturation,
            enableRealTimeBlur = effectiveBlurActive,
            cardCornerRadius = tuning.cardCornerRadiusDp.dp,
            nestedCornerRadius = tuning.nestedCornerRadiusDp.dp,
            cardPadding = tuning.cardPaddingDp.dp,
            cardSpacing = tuning.cardSpacingDp.dp
        )
    } else {
        val appBg = Color(0xFFEEF3FA)
        val accent = Color(0xFF1A75FF)
        val accent2 = Color(0xFF38BDF8)
        val accentGradStart = Color(0xFF1A75FF)
        val accentGradEnd = Color(0xFF34B6FF)
        val accentTint = Color(0xFF1A75FF).copy(alpha = 0.12f)
        val accentBorder = Color(0xFF1A75FF).copy(alpha = 0.34f)
        val accentText = Color(0xFF0F5CD6)
        val accentGlow = Color(0xFF1A75FF).copy(alpha = 0.24f)
        val orb1 = Color(0xFF1A75FF).copy(alpha = (0.24f * orbScale).coerceIn(0f, 0.70f))
        val orb2 = Color(0xFF38BDF8).copy(alpha = (0.28f * orbScale).coerceIn(0f, 0.70f))
        val orb3 = Color(0xFF8C78FF).copy(alpha = (0.16f * orbScale).coerceIn(0f, 0.55f))
        val orb4 = Color(0xFF1FD896).copy(alpha = (0.18f * orbScale).coerceIn(0f, 0.55f))

        SpatialGlassTokens(
            isDark = false,
            tuning = tuning,
            reducedMotion = reducedMotion,
            appBg = appBg,
            baseBgBrush = Brush.verticalGradient(listOf(appBg, Color(0xFFEFF3F8))),
            orb1Color = orb1,
            orb2Color = orb2,
            orb3Color = orb3,
            orb4Color = orb4,
            orbPrimaryColor = orb1,
            orbSecondaryColor = orb2,
            glassCardBase = Color.White.copy(alpha = cardAlpha),
            glassModalBase = Color.White.copy(alpha = modalAlpha),
            glassPopupBase = Color(0xFFFAFAFD).copy(alpha = popupAlpha),
            glassCardGradient = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = (specularAlpha * 0.38f).coerceIn(0f, 0.42f)),
                    Color.White.copy(alpha = 0.04f),
                    Color.Transparent
                )
            ),
            glassElevatedPillBrush = Brush.linearGradient(
                colors = listOf(accentGradStart, accentGradEnd)
            ),
            glassElevatedShadowColor = accentGlow,
            glassRecessedWell = Color(0xFF141C28).copy(alpha = 0.045f),
            nestedBg = Color.White.copy(alpha = 0.44f),
            nestedBorder = Color.White.copy(alpha = 0.78f),
            trackBg = Color(0xFF141C28).copy(alpha = 0.045f),
            trackBorder = Color.White.copy(alpha = 0.70f),
            ringTrack = Color(0xFF141C28).copy(alpha = 0.08f),
            ringInner = Color.White.copy(alpha = 0.75f),
            glassBorderOuter = Color.White.copy(alpha = borderAlpha),
            glassBorderSpecularTop = Color.White.copy(alpha = specularAlpha),
            glassBorderSpecularBottom = Color.White.copy(alpha = (specularAlpha * 0.45f).coerceIn(0f, 0.55f)),
            modalScrimColor = Color(0xFF14171E).copy(alpha = 0.22f),
            cardShadowColor = Color(0xFF183462).copy(alpha = 0.09f),
            cardShadowElevation = 12.dp,
            headerFadeBrush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFFEEF3FA).copy(alpha = 0.90f),
                    0.70f to Color(0xFFEEF3FA).copy(alpha = 0.66f),
                    1.00f to Color.Transparent
                )
            ),
            switchOffBg = Color(0xFF122A4E).copy(alpha = 0.14f),
            switchOffBorder = Color(0xFF122A4E).copy(alpha = 0.10f),
            switchOffThumb = Color.White,
            textPrimary = Color(0xFF0D1726),
            textSecondary = Color(0xFF182A44).copy(alpha = 0.68f),
            textMuted = Color(0xFF243856).copy(alpha = 0.48f),
            accent = accent,
            accent2 = accent2,
            accentGradStart = accentGradStart,
            accentGradEnd = accentGradEnd,
            accentGrad = Brush.linearGradient(listOf(accentGradStart, accentGradEnd)),
            accentTint = accentTint,
            accentBorder = accentBorder,
            accentText = accentText,
            accentGlow = accentGlow,
            mint = mint,
            mintText = Color(0xFF0D9666),
            mintFill = mint.copy(alpha = 0.14f),
            mintBorder = mint.copy(alpha = 0.34f),
            coral = coral,
            coralBg = coralBg,
            coralBorder = coralBorder,
            warningAmber = warn,
            batteryGradStart = Color(0xFF1B76FF),
            batteryGradEnd = Color(0xFF2CE0B8),
            toastBg = toastBg,
            toastBorder = toastBorder,
            toastText = toastText,
            accentEmerald = accentGradStart,
            accentEmeraldHighlight = accentText,
            accentEmeraldGlassFill = accentTint,
            accentEmeraldGlassBorder = accentBorder,
            dangerRed = coral,
            dangerGlassFill = coralBg,
            dangerGlassBorder = coralBorder,
            blurRadiusDp = tuning.blurRadiusDp.dp,
            saturation = tuning.saturation,
            enableRealTimeBlur = effectiveBlurActive,
            cardCornerRadius = tuning.cardCornerRadiusDp.dp,
            nestedCornerRadius = tuning.nestedCornerRadiusDp.dp,
            cardPadding = tuning.cardPaddingDp.dp,
            cardSpacing = tuning.cardSpacingDp.dp
        )
    }
}

// ---------------------------------------------------------------------------
// COMPOSITION LOCALS (Global Tuning, Live GPU Backdrop Layers, Glass Toast)
// ---------------------------------------------------------------------------

val LocalGlassTuning = compositionLocalOf { GlassTuningConfig() }

class BackdropLayerState(
    val blurredLayer: GraphicsLayer
) {
    var originInRoot by mutableStateOf(Offset.Zero)
    var isReady by mutableStateOf(false)
}

val LocalAmbientBackdrop = compositionLocalOf<BackdropLayerState?> { null }
val LocalStageBackdrop = compositionLocalOf<BackdropLayerState?> { null }

data class ModalOrigin(
    val centerOffset: Offset = Offset.Zero,
    val sourceSize: IntSize = IntSize.Zero
)

val LocalModalOrigin = compositionLocalOf<androidx.compose.runtime.MutableState<ModalOrigin>> {
    mutableStateOf(ModalOrigin())
}

fun Modifier.captureModalOrigin(
    originState: androidx.compose.runtime.MutableState<ModalOrigin>? = null
): Modifier = composed {
    val state = originState ?: LocalModalOrigin.current
    this.onGloballyPositioned { coords ->
        if (coords.isAttached) {
            val bounds = coords.boundsInWindow()
            state.value = ModalOrigin(
                centerOffset = bounds.center,
                sourceSize = IntSize(bounds.width.toInt(), bounds.height.toInt())
            )
        }
    }
}

/**
 * Allows nested screens/cards (like T310ExtendedControlsCard) to mount full-screen
 * in-app frosted glass modals above the entire stage so Vivo/iQOO devices always render
 * genuine real-time blurred transparency behind every modal.
 */
class InAppModalHostState {
    private val _slots = androidx.compose.runtime.mutableStateMapOf<String, @Composable () -> Unit>()
    private val _visibleKeys = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()
    val slots: Map<String, @Composable () -> Unit> get() = _slots
    val isAnyOpen: Boolean get() = _visibleKeys.values.any { it }

    fun set(key: String, visible: Boolean = true, content: @Composable () -> Unit) {
        _slots[key] = content
        _visibleKeys[key] = visible
    }

    fun remove(key: String) {
        _visibleKeys.remove(key)
        _slots.remove(key)
    }
}

val LocalInAppModalHost = compositionLocalOf<InAppModalHostState?> { null }

@Composable
fun rememberInAppModalHostState(): InAppModalHostState = remember { InAppModalHostState() }

/**
 * Helper to create a chained RenderEffect: saturation first, then Gaussian blur (CLAMP edge mode).
 * Matches CSS `backdrop-filter: blur(Npx) saturate(M%)`.
 */
fun createGlassRenderEffect(blurPx: Float, saturation: Float): androidx.compose.ui.graphics.RenderEffect? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || blurPx < 1f) return null
    return runCatching {
        val blurEffect = RenderEffect.createBlurEffect(
            blurPx.coerceAtLeast(1f),
            blurPx.coerceAtLeast(1f),
            Shader.TileMode.CLAMP
        )
        if (abs(saturation - 1.0f) > 0.02f) {
            val matrix = ColorMatrix().apply { setSaturation(saturation.coerceIn(0f, 3f)) }
            val satEffect = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(matrix))
            RenderEffect.createChainEffect(blurEffect, satEffect).asComposeRenderEffect()
        } else {
            blurEffect.asComposeRenderEffect()
        }
    }.getOrNull()
}

// ---------------------------------------------------------------------------
// IN-APP GLASS TOAST CONTROLLER & FLOATING CAPSULE HOST
// ---------------------------------------------------------------------------

class GlassToastState {
    var message by mutableStateOf<String?>(null)
        private set
    var triggerId by mutableLongStateOf(0L)
        private set

    fun show(text: String) {
        message = text
        triggerId = System.nanoTime()
    }

    fun clear() {
        message = null
    }
}

val LocalGlassToast = compositionLocalOf<GlassToastState?> { null }

@Composable
fun rememberGlassToastState(): GlassToastState = remember { GlassToastState() }

fun showAppToast(
    context: Context,
    toastState: GlassToastState?,
    useGlassToast: Boolean,
    message: String
) {
    if (useGlassToast && toastState != null) {
        toastState.show(message)
    } else {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun GlassToastHost(
    state: GlassToastState,
    tokens: SpatialGlassTokens,
    modifier: Modifier = Modifier
) {
    var visible by remember { mutableStateOf(false) }
    var displayedText by remember { mutableStateOf("") }

    LaunchedEffect(state.triggerId) {
        val msg = state.message
        if (!msg.isNullOrBlank()) {
            displayedText = msg
            visible = true
            delay(MotionSpecs.TOAST_DISMISS_MS)
            visible = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(bottom = 22.dp, start = 20.dp, end = 20.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(
                initialOffsetY = { (it * 0.9f).roundToInt() + 36 },
                animationSpec = tween(
                    durationMillis = if (tokens.reducedMotion) 1 else MotionSpecs.TOAST_ENTER_MS,
                    easing = MotionSpecs.SpringBouncy
                )
            ) + fadeIn(
                animationSpec = tween(
                    durationMillis = if (tokens.reducedMotion) 1 else 240,
                    easing = MotionSpecs.EaseSmooth
                )
            ),
            exit = slideOutVertically(
                targetOffsetY = { (it * 0.8f).roundToInt() + 28 },
                animationSpec = tween(
                    durationMillis = if (tokens.reducedMotion) 1 else MotionSpecs.TOAST_EXIT_MS,
                    easing = MotionSpecs.EaseExit
                )
            ) + fadeOut(
                animationSpec = tween(
                    durationMillis = if (tokens.reducedMotion) 1 else 180,
                    easing = MotionSpecs.EaseExit
                )
            )
        ) {
            Box(
                modifier = Modifier
                    .shadow(
                        elevation = 16.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = 0.36f),
                        spotColor = Color.Black.copy(alpha = 0.36f)
                    )
                    .clip(CircleShape)
                    .background(tokens.toastBg)
                    .border(1.dp, tokens.toastBorder, CircleShape)
                    .padding(horizontal = 16.dp, vertical = 9.dp)
            ) {
                Text(
                    text = displayedText,
                    color = tokens.toastText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 120FPS AMBIENT BACKDROP WITH 4 DRIFTING ORBS & SINGLE-PASS BLUR RECORDING
// ---------------------------------------------------------------------------

/**
 * Renders the living Obsidian Slate / Glacial Pearl backdrop with up to 4 radial-gradient orbs.
 * Zero blur shaders are applied to the orbs themselves; instead the entire backdrop is recorded
 * ONCE per frame into a GraphicsLayer with chained RenderEffect (blur + saturation) so every
 * glass card on screen samples genuine frosted glass refraction at 120fps—even on iQOO Z10x.
 */
@Composable
fun SpatialAmbientBackground(
    tokens: SpatialGlassTokens,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val density = LocalDensity.current
    val rawAmbientLayer = rememberGraphicsLayer()
    val blurredAmbientLayer = rememberGraphicsLayer()
    val ambientState = remember(blurredAmbientLayer) { BackdropLayerState(blurredAmbientLayer) }

    val blurPx = with(density) { tokens.blurRadiusDp.toPx() }
    val composeRenderEffect = remember(blurPx, tokens.saturation, tokens.enableRealTimeBlur) {
        if (tokens.enableRealTimeBlur) createGlassRenderEffect(blurPx, tokens.saturation) else null
    }

    val animateOrbs = tokens.tuning.orbDriftEnabled && !tokens.reducedMotion && tokens.tuning.orbCount > 0

    val orb1Progress: Float
    val orb2Progress: Float
    val orb3Progress: Float
    val orb4Progress: Float

    if (animateOrbs) {
        val driftTransition = rememberInfiniteTransition(label = "ambient_orb_drift")
        orb1Progress = driftTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 18_000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orb1"
        ).value
        orb2Progress = driftTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 22_000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orb2"
        ).value
        orb3Progress = driftTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 24_000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orb3"
        ).value
        orb4Progress = driftTransition.animateFloat(
            initialValue = 1f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 20_000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orb4"
        ).value
    } else {
        orb1Progress = 0.2f
        orb2Progress = 0.2f
        orb3Progress = 0.2f
        orb4Progress = 0.2f
    }

    val animatedAppBg by animateColorAsState(
        targetValue = tokens.appBg,
        animationSpec = tween(
            durationMillis = if (tokens.reducedMotion) 1 else MotionSpecs.THEME_COLOR_MS,
            easing = MotionSpecs.EaseSmooth
        ),
        label = "app_bg_color"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                ambientState.originInRoot = coords.positionInRoot()
            }
    ) {
        // Ambient orb layer recorded cleanly into rawAmbientLayer -> blurredAmbientLayer (1 GPU pass)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    rawAmbientLayer.record {
                        this@drawWithContent.drawContent()
                    }
                    if (composeRenderEffect != null) {
                        blurredAmbientLayer.renderEffect = composeRenderEffect
                        blurredAmbientLayer.record {
                            drawLayer(rawAmbientLayer)
                        }
                        ambientState.isReady = true
                    } else {
                        blurredAmbientLayer.renderEffect = null
                        ambientState.isReady = false
                    }
                    drawLayer(rawAmbientLayer)
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(color = animatedAppBg)

                val orbCount = tokens.tuning.orbCount
                if (orbCount >= 1) {
                    // orb-1: Essential Top-Left Electric Blue (500dp)
                    val r1 = 250.dp.toPx() * (1f + 0.12f * orb1Progress)
                    val c1 = Offset(
                        x = (80.dp + 42.dp * orb1Progress).toPx(),
                        y = (80.dp + 56.dp * orb1Progress).toPx()
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to tokens.orb1Color,
                                0.68f to Color.Transparent,
                                1.0f to Color.Transparent
                            ),
                            center = c1,
                            radius = r1
                        ),
                        radius = r1,
                        center = c1
                    )
                }

                if (orbCount >= 2) {
                    // orb-2: Essential Upper-Right Cyan (470dp)
                    val r2 = 235.dp.toPx() * (1.05f - 0.11f * orb2Progress)
                    val c2 = Offset(
                        x = size.width - (45.dp + 48.dp * orb2Progress).toPx(),
                        y = (225.dp + 64.dp * orb2Progress).toPx()
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to tokens.orb2Color,
                                0.68f to Color.Transparent,
                                1.0f to Color.Transparent
                            ),
                            center = c2,
                            radius = r2
                        ),
                        radius = r2,
                        center = c2
                    )
                }

                if (orbCount >= 4) {
                    // orb-3: Optional Bottom-Left Violet (520dp)
                    val r3 = 260.dp.toPx() * (0.96f + 0.14f * orb3Progress)
                    val c3 = Offset(
                        x = (60.dp + 55.dp * orb3Progress).toPx(),
                        y = size.height - (220.dp + 50.dp * orb3Progress).toPx()
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to tokens.orb3Color,
                                0.68f to Color.Transparent,
                                1.0f to Color.Transparent
                            ),
                            center = c3,
                            radius = r3
                        ),
                        radius = r3,
                        center = c3
                    )

                    // orb-4: Optional Bottom-Right Mint (460dp)
                    val r4 = 230.dp.toPx() * (1f + 0.12f * orb4Progress)
                    val c4 = Offset(
                        x = size.width - (70.dp - 42.dp * orb4Progress).toPx(),
                        y = size.height - (70.dp - 56.dp * orb4Progress).toPx()
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to tokens.orb4Color,
                                0.68f to Color.Transparent,
                                1.0f to Color.Transparent
                            ),
                            center = c4,
                            radius = r4
                        ),
                        radius = r4,
                        center = c4
                    )
                }
            }
        }

        CompositionLocalProvider(LocalAmbientBackdrop provides ambientState) {
            content()
        }
    }
}

// ---------------------------------------------------------------------------
// GLASS CARD, NESTED ROW & ELEVATED PILL MODIFIERS
// ---------------------------------------------------------------------------

/**
 * Applies the OriginOS 6 & 7 translucent frosted glass surface with:
 * 1. Real single-pass GPU blurred backdrop sampling (API 31+, works natively on iQOO Z10x)
 * 2. Tunable translucent tint fill (Realistic / Natural / Soft or user slider override)
 * 3. Top-edge specular inner highlight (`inset 0 1px 0`)
 * 4. Crisp 1dp vertical-gradient specular border
 */
fun Modifier.spatialGlassCard(
    tokens: SpatialGlassTokens,
    cornerRadius: Dp = tokens.cardCornerRadius,
    isModal: Boolean = false
): Modifier = composed {
    val shape = RoundedCornerShape(cornerRadius)
    val baseFill = if (isModal) tokens.glassModalBase else tokens.glassCardBase
    val backdrop = if (isModal) {
        LocalStageBackdrop.current ?: LocalAmbientBackdrop.current
    } else {
        LocalAmbientBackdrop.current
    }

    var myPositionInRoot by remember { mutableStateOf(Offset.Zero) }
    val reusablePath = remember { Path() }

    val shadowColor = if (isModal) {
        Color.Black.copy(alpha = if (tokens.isDark) 0.48f else 0.22f)
    } else {
        tokens.cardShadowColor
    }
    val shadowElev = if (isModal) 26.dp else tokens.cardShadowElevation

    // Diagonal 2-opposite-corner glass border (NO blue bottom border!):
    // Top-left & bottom-right corners carry matching specular highlight; opposite corners stay subtly dark.
    val borderBrush = if (tokens.isDark) {
        Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color.White.copy(alpha = 0.45f),
                0.24f to Color.White.copy(alpha = 0.16f),
                0.42f to Color.Black.copy(alpha = 0.22f),
                0.58f to Color.Black.copy(alpha = 0.22f),
                0.76f to Color.White.copy(alpha = 0.16f),
                1.00f to Color.White.copy(alpha = 0.45f)
            ),
            start = Offset.Zero,
            end = Offset.Infinite
        )
    } else {
        Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color.White.copy(alpha = 0.96f),
                0.24f to Color.White.copy(alpha = 0.62f),
                0.42f to Color(0xFF182A44).copy(alpha = 0.16f),
                0.58f to Color(0xFF182A44).copy(alpha = 0.16f),
                0.76f to Color.White.copy(alpha = 0.62f),
                1.00f to Color.White.copy(alpha = 0.96f)
            ),
            start = Offset.Zero,
            end = Offset.Infinite
        )
    }

    val useShadow = !tokens.isDark || isModal || shadowElev > 0.dp

    this
        .then(
            if (useShadow) {
                Modifier.shadow(
                    elevation = shadowElev,
                    shape = shape,
                    ambientColor = shadowColor,
                    spotColor = shadowColor
                )
            } else Modifier
        )
        .onGloballyPositioned { coords ->
            myPositionInRoot = coords.positionInRoot()
        }
        .drawBehind {
            val rPx = cornerRadius.toPx()
            reusablePath.reset()
            reusablePath.addRoundRect(
                RoundRect(
                    left = 0f,
                    top = 0f,
                    right = size.width,
                    bottom = size.height,
                    cornerRadius = CornerRadius(rPx, rPx)
                )
            )
            // Sample the single-pass GPU-blurred backdrop layer directly behind this card!
            if (tokens.enableRealTimeBlur && backdrop != null && backdrop.isReady) {
                val dx = myPositionInRoot.x - backdrop.originInRoot.x
                val dy = myPositionInRoot.y - backdrop.originInRoot.y
                runCatching {
                    clipPath(reusablePath) {
                        translate(left = -dx, top = -dy) {
                            drawLayer(backdrop.blurredLayer)
                        }
                    }
                }
            }
        }
        .clip(shape)
        .background(baseFill)
        .background(tokens.glassCardGradient)
        .drawWithContent {
            drawContent()
            // Top-edge inset specular reflection (reproduces CSS `inset 0 1px 0`)
            val strokePx = 1.dp.toPx()
            val inset = strokePx * 0.5f
            val innerR = (cornerRadius.toPx() - inset).coerceAtLeast(0f)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to tokens.glassBorderSpecularTop.copy(
                            alpha = (tokens.glassBorderSpecularTop.alpha * 0.85f).coerceIn(0f, 0.95f)
                        ),
                        0.12f to Color.Transparent,
                        0.90f to Color.Transparent,
                        1.00f to tokens.glassBorderSpecularBottom
                    )
                ),
                topLeft = Offset(inset, inset),
                size = Size(
                    (size.width - strokePx).coerceAtLeast(0f),
                    (size.height - strokePx).coerceAtLeast(0f)
                ),
                cornerRadius = CornerRadius(innerR, innerR),
                style = Stroke(width = strokePx)
            )
        }
        .border(width = 1.dp, brush = borderBrush, shape = shape)
}

/**
 * Nested translucent row/tile/well surface — NO nested blur pass (Section 6 & 15 rule).
 */
fun Modifier.originNestedSurface(
    tokens: SpatialGlassTokens,
    cornerRadius: Dp = tokens.nestedCornerRadius,
    selected: Boolean = false
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    val bg = if (selected) tokens.accentTint else tokens.nestedBg
    val border = if (selected) tokens.accentBorder else tokens.nestedBorder
    return this
        .then(
            if (selected) {
                Modifier.shadow(
                    elevation = 10.dp,
                    shape = shape,
                    ambientColor = tokens.accentGlow,
                    spotColor = tokens.accentGlow
                )
            } else Modifier
        )
        .clip(shape)
        .background(bg)
        .border(width = 1.dp, color = border, shape = shape)
}

/**
 * HTML-matched translucent tinted accent pill (used for device switcher chip, Left/Right earbud tabs,
 * active segments, and modal primary action buttons — avoids harsh solid blue slabs in Light mode).
 */
fun Modifier.spatialGlassElevatedPill(
    tokens: SpatialGlassTokens,
    shape: Shape,
    cornerRadiusForSpecular: Dp = 16.dp,
    pressedHighlight: Boolean = false
): Modifier {
    val fillColor = tokens.accentTint
    val borderColor = tokens.accentBorder
    val innerTopAlpha = if (tokens.isDark) {
        if (pressedHighlight) 0.34f else 0.22f
    } else {
        if (pressedHighlight) 0.90f else 0.72f
    }
    return this
        .shadow(
            elevation = if (tokens.isDark) 8.dp else 4.dp,
            shape = shape,
            ambientColor = tokens.accentGlow.copy(alpha = if (tokens.isDark) 0.30f else 0.16f),
            spotColor = tokens.accentGlow.copy(alpha = if (tokens.isDark) 0.30f else 0.16f)
        )
        .clip(shape)
        .background(fillColor)
        .border(width = 1.dp, color = borderColor, shape = shape)
        .drawWithContent {
            drawContent()
            val strokePx = 1.dp.toPx()
            val rPx = cornerRadiusForSpecular.toPx()
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to Color.White.copy(alpha = innerTopAlpha),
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

// ---------------------------------------------------------------------------
// JELLY SQUASH-AND-STRETCH TOGGLE SWITCH (k=430, c=19, m=0.9 -> zeta ~ 0.48)
// ---------------------------------------------------------------------------

@Composable
fun OriginGlassSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tokens: SpatialGlassTokens
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val trackWidth = 52.dp
    val trackHeight = 30.dp
    val thumbSize = 21.dp
    val thumbPadding = 4.dp
    val density = LocalDensity.current
    val maxOffsetPx = with(density) { (trackWidth - thumbSize - thumbPadding * 2).toPx() }

    val thumbProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = MotionSpecs.switchThumbSpring(tokens.reducedMotion),
        label = "origin_switch_thumb"
    )

    val trackOverlayAlpha by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = if (tokens.reducedMotion) tween(1)
        else spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "origin_switch_track_alpha"
    )

    // Estimate instantaneous velocity for squash-and-stretch deformation
    var lastProgress by remember { mutableFloatStateOf(if (checked) 1f else 0f) }
    var velocitySquash by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(thumbProgress) {
        val delta = abs(thumbProgress - lastProgress)
        lastProgress = thumbProgress
        velocitySquash = (delta * 2.4f).coerceIn(0f, 0.36f)
    }

    // Turn-ON expanding glow ring pulse
    var pulseTrigger by remember { mutableLongStateOf(0L) }
    var prevChecked by remember { mutableStateOf(checked) }
    LaunchedEffect(checked) {
        if (checked && !prevChecked) {
            pulseTrigger = System.nanoTime()
        }
        prevChecked = checked
    }
    val ringProgress = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(pulseTrigger) {
        if (pulseTrigger > 0L && !tokens.reducedMotion) {
            ringProgress.snapTo(0f)
            ringProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = MotionSpecs.SWITCH_RING_PULSE_MS,
                    easing = MotionSpecs.EaseSmooth
                )
            )
        }
    }

    val pressScaleX by animateFloatAsState(
        targetValue = if (isPressed && enabled) 1.26f else 1f,
        animationSpec = MotionSpecs.pressScaleSpring(tokens.reducedMotion),
        label = "origin_switch_press_sx"
    )
    val pressScaleY by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.92f else 1f,
        animationSpec = MotionSpecs.pressScaleSpring(tokens.reducedMotion),
        label = "origin_switch_press_sy"
    )
    val pressNudgePx by animateFloatAsState(
        targetValue = when {
            !isPressed || !enabled -> 0f
            checked -> with(density) { (-3).dp.toPx() }
            else -> with(density) { 3.dp.toPx() }
        },
        animationSpec = MotionSpecs.pressScaleSpring(tokens.reducedMotion),
        label = "origin_switch_nudge"
    )

    val dynamicScaleX = (pressScaleX + velocitySquash).coerceAtMost(1.36f)
    val dynamicScaleY = (pressScaleY / sqrt((1f + velocitySquash).coerceAtLeast(1f))).coerceAtLeast(0.82f)

    Box(
        modifier = modifier
            .size(trackWidth, trackHeight)
            .drawBehind {
                // Expanding glow ring on turn-ON
                val rp = ringProgress.value
                if (rp < 0.99f) {
                    val spread = 10.dp.toPx() * rp
                    val alpha = (1f - rp) * 0.55f
                    drawRoundRect(
                        color = tokens.accent.copy(alpha = alpha),
                        topLeft = Offset(-spread, -spread),
                        size = Size(size.width + spread * 2f, size.height + spread * 2f),
                        cornerRadius = CornerRadius(999f, 999f),
                        style = Stroke(width = 2.5.dp.toPx() * (1f - rp * 0.6f))
                    )
                }
            }
            .then(
                if (checked) {
                    Modifier.shadow(
                        elevation = 10.dp,
                        shape = CircleShape,
                        ambientColor = tokens.accentGlow,
                        spotColor = tokens.accentGlow
                    )
                } else Modifier
            )
            .clip(CircleShape)
            .background(tokens.switchOffBg)
            .drawWithContent {
                if (trackOverlayAlpha > 0.01f) {
                    drawRect(brush = tokens.accentGrad, alpha = trackOverlayAlpha)
                }
                drawContent()
            }
            .border(
                width = 1.dp,
                color = if (checked) Color.White.copy(alpha = 0.26f) else tokens.switchOffBorder,
                shape = CircleShape
            )
            .then(
                if (enabled && onCheckedChange != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null
                    ) {
                        triggerSmallVibration(context, haptic)
                        onCheckedChange(!checked)
                    }
                } else Modifier
            )
            .padding(thumbPadding),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .size(thumbSize)
                .graphicsLayer {
                    translationX = (thumbProgress * maxOffsetPx) + pressNudgePx
                    scaleX = dynamicScaleX
                    scaleY = dynamicScaleY
                }
                .shadow(
                    elevation = 4.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.28f),
                    spotColor = Color.Black.copy(alpha = 0.28f)
                )
                .clip(CircleShape)
                .background(if (checked) Color.White else tokens.switchOffThumb)
        )
    }
}

// ---------------------------------------------------------------------------
// IN-APP GLASS MODAL OVERLAY (True Blurred Stage Scrim — Works on iQOO Z10x!)
// ---------------------------------------------------------------------------

/**
 * Renders a centered OriginOS 6/7 frosted glass modal directly inside the app's Compose hierarchy
 * (bypassing Android's OS Dialog window so Vivo/OriginOS devices like iQOO Z10x ALWAYS display
 * genuine real-time blurred transparency behind the modal).
 */
@Composable
fun InAppGlassModalOverlay(
    visible: Boolean,
    tokens: SpatialGlassTokens,
    onDismiss: () -> Unit,
    tucked: Boolean = false,
    horizontalPadding: Dp = 20.dp,
    cornerRadius: Dp = 32.dp,
    contentPadding: Dp = 20.dp,
    onExitFinished: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    var mounted by remember { mutableStateOf(false) }
    val scrimAnim = remember { androidx.compose.animation.core.Animatable(0f) }
    val cardAnim = remember { androidx.compose.animation.core.Animatable(0f) }

    LaunchedEffect(visible) {
        if (visible) {
            mounted = true
            if (tokens.reducedMotion) {
                scrimAnim.snapTo(1f)
                cardAnim.snapTo(1f)
            } else {
                // Run true two-phase enter animation from 0 -> 1 simultaneously
                kotlinx.coroutines.coroutineScope {
                    launch {
                        scrimAnim.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(
                                durationMillis = MotionSpecs.MODAL_OPEN_SCRIM_MS,
                                easing = MotionSpecs.EaseSmooth
                            )
                        )
                    }
                    launch {
                        cardAnim.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(
                                durationMillis = MotionSpecs.MODAL_OPEN_CARD_MS,
                                easing = MotionSpecs.ModalEnterCurve
                            )
                        )
                    }
                }
            }
        } else if (mounted) {
            if (tokens.reducedMotion) {
                scrimAnim.snapTo(0f)
                cardAnim.snapTo(0f)
            } else {
                kotlinx.coroutines.coroutineScope {
                    launch {
                        scrimAnim.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(
                                durationMillis = MotionSpecs.MODAL_CLOSE_SCRIM_MS,
                                easing = MotionSpecs.EaseExit
                            )
                        )
                    }
                    launch {
                        cardAnim.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(
                                durationMillis = MotionSpecs.MODAL_CLOSE_CARD_MS,
                                easing = MotionSpecs.EaseExit
                            )
                        )
                    }
                }
            }
            mounted = false
            onExitFinished?.invoke()
        }
    }

    if (!mounted) return

    BackHandler(enabled = visible) {
        onDismiss()
    }

    val tuckScale by animateFloatAsState(
        targetValue = if (tucked) 0.94f else 1f,
        animationSpec = tween(durationMillis = 280, easing = MotionSpecs.EaseSmooth),
        label = "modal_tuck_scale"
    )
    val tuckTranslateY by animateFloatAsState(
        targetValue = if (tucked) -10f else 0f,
        animationSpec = tween(durationMillis = 280, easing = MotionSpecs.EaseSmooth),
        label = "modal_tuck_y"
    )
    val tuckAlpha by animateFloatAsState(
        targetValue = if (tucked) 0.76f else 1f,
        animationSpec = tween(durationMillis = 280, easing = MotionSpecs.EaseSmooth),
        label = "modal_tuck_alpha"
    )

    val density = LocalDensity.current
    val stageBackdrop = LocalStageBackdrop.current
    val modalOrigin = LocalModalOrigin.current.value

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize()
    ) {
        val screenWidthPx = with(density) { maxWidth.toPx() }
        val screenHeightPx = with(density) { maxHeight.toPx() }

        val originCenterX = if (modalOrigin.centerOffset != Offset.Zero) modalOrigin.centerOffset.x else screenWidthPx * 0.5f
        val originCenterY = if (modalOrigin.centerOffset != Offset.Zero) modalOrigin.centerOffset.y else screenHeightPx * 0.5f

        val deltaX = (originCenterX - screenWidthPx * 0.5f).coerceIn(-screenWidthPx * 0.42f, screenWidthPx * 0.42f)
        val deltaY = (originCenterY - screenHeightPx * 0.5f).coerceIn(-screenHeightPx * 0.42f, screenHeightPx * 0.42f)

        // Real GPU-blurred scrim showing the actual app screen behind the modal
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = scrimAnim.value }
                .drawBehind {
                    if (tokens.enableRealTimeBlur && stageBackdrop != null && stageBackdrop.isReady) {
                        runCatching {
                            drawLayer(stageBackdrop.blurredLayer)
                        }
                    }
                }
                .background(tokens.modalScrimColor)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )

        val startScale = 0.28f

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding, vertical = 24.dp)
                .graphicsLayer {
                    val p = cardAnim.value
                    val curScale = (startScale + (1f - startScale) * p) * tuckScale
                    scaleX = curScale
                    scaleY = curScale
                    translationX = (1f - p) * deltaX
                    translationY = ((1f - p) * deltaY) + with(density) { tuckTranslateY.dp.toPx() }
                    alpha = p.coerceIn(0f, 1f) * tuckAlpha
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {} // Consume touches inside card so they don't dismiss modal
                )
                .spatialGlassCard(tokens = tokens, cornerRadius = cornerRadius, isModal = true)
                .padding(contentPadding),
            content = content
        )
    }
}

// ---------------------------------------------------------------------------
// OPTIONAL LEGACY OS DIALOG BLUR HELPER (for Android 12+ where OEM enables it)
// ---------------------------------------------------------------------------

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

// ---------------------------------------------------------------------------
// TACTILE SPRING PRESS & HAPTIC MODIFIERS (0.968 press scale recovery)
// ---------------------------------------------------------------------------

fun Modifier.spatialGlassClickable(
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
    rippleColor: Color = Color.White.copy(alpha = 0.22f),
    shape: Shape? = null,
    pressScale: Float = MotionSpecs.PRESS_SCALE_DEFAULT,
    onClick: () -> Unit
): Modifier = composed {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val actualInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val isPressed by actualInteractionSource.collectIsPressedAsState()
    val reducedMotion = remember(context) { MotionSpecs.isReducedMotionEnabled(context) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressScale else 1f,
        animationSpec = MotionSpecs.pressScaleSpring(reducedMotion),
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
            interactionSource = actualInteractionSource,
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
    rippleColor: Color = Color.White.copy(alpha = 0.22f),
    shape: Shape? = null,
    syncHoldTimeoutMs: Long = 1000L,
    hardRefreshTimeoutMs: Long = 3000L,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
): Modifier = composed {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val reducedMotion = remember(context) { MotionSpecs.isReducedMotionEnabled(context) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) MotionSpecs.PRESS_SCALE_DEFAULT else 1f,
        animationSpec = MotionSpecs.pressScaleSpring(reducedMotion),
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
                vibrator.vibrate(VibrationEffect.createOneShot(18L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(18L)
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

/**
 * Legacy helper kept for compatibility — avoids applying self-blur to foreground content.
 */
fun Modifier.optionalBackdropBlur(radiusDp: Dp): Modifier = composed {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        this.graphicsLayer {
            val px = radiusDp.toPx()
            if (px >= 1f) {
                renderEffect = RenderEffect
                    .createBlurEffect(px, px, Shader.TileMode.CLAMP)
                    .asComposeRenderEffect()
            }
        }
    } else {
        this
    }
}

/**
 * Helper to check if Android reports cross-window blur enabled on the current device/ROM.
 */
fun isSystemCrossWindowBlurEnabled(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        runCatching { wm?.isCrossWindowBlurEnabled ?: false }.getOrDefault(false)
    } else {
        false
    }
}

// Keep unused imports clean: convenience check
@Suppress("unused")
private fun clampAlpha(v: Float): Float = min(1f, v.coerceAtLeast(0f))
