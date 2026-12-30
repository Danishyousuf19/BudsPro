package com.personal.budspro.ui

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring

/**
 * OriginOS 6 & 7 physical motion curves and damped harmonic springs.
 * Damping ratios are converted directly from JS oscillator parameters (k, c, m) via:
 *   zeta = c / (2 * sqrt(k * m))
 */
object MotionSpecs {
    // Named Cubic-Bezier Curves (Extracted verbatim from reference CSS)
    val SpringBouncy = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)
    val SpringFluid = CubicBezierEasing(0.22f, 1.28f, 0.36f, 1f)
    val EaseSmooth = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val EaseExit = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
    val ModalEnterCurve = CubicBezierEasing(0.22f, 1.32f, 0.36f, 1f)

    // Damped Harmonic Springs
    // Toggle Switch Thumb: k=430, c=19, m=0.9 -> zeta ~ 0.48
    fun switchThumbSpring(reducedMotion: Boolean = false): SpringSpec<Float> =
        if (reducedMotion) spring(dampingRatio = 1f, stiffness = 10_000f)
        else spring(dampingRatio = 0.48f, stiffness = 430f)

    // Segmented Controls & Flying Grid Pill: k=380, c=22, m=0.9 -> zeta ~ 0.59
    fun segmentedSpring(reducedMotion: Boolean = false): SpringSpec<Float> =
        if (reducedMotion) spring(dampingRatio = 1f, stiffness = 10_000f)
        else spring(dampingRatio = 0.59f, stiffness = 380f)

    // Row Icon Pop: k=500, c=15, m=0.85 -> zeta ~ 0.36
    fun iconPopSpring(reducedMotion: Boolean = false): SpringSpec<Float> =
        if (reducedMotion) spring(dampingRatio = 1f, stiffness = 10_000f)
        else spring(dampingRatio = 0.36f, stiffness = 500f)

    // Press Deformation Recovery (0.968 -> 1.0)
    fun pressScaleSpring(reducedMotion: Boolean = false): SpringSpec<Float> =
        if (reducedMotion) spring(dampingRatio = 1f, stiffness = 10_000f)
        else spring(dampingRatio = 0.54f, stiffness = 520f)

    // Subtle UI reveal / modal settle
    fun fluidSpring(reducedMotion: Boolean = false): SpringSpec<Float> =
        if (reducedMotion) spring(dampingRatio = 1f, stiffness = 10_000f)
        else spring(dampingRatio = 0.72f, stiffness = 420f)

    // Transition Durations (ms)
    const val THEME_COLOR_MS = 350
    const val THEME_ICON_OUT_MS = 160
    const val THEME_ICON_IN_MS = 450
    const val MODAL_OPEN_CARD_MS = 380
    const val MODAL_OPEN_SCRIM_MS = 260
    const val MODAL_CLOSE_CARD_MS = 260
    const val MODAL_CLOSE_SCRIM_MS = 240
    const val STAGE_PUSHBACK_MS = 360
    const val CHECKMARK_POP_MS = 340
    const val ACCORDION_MS = 380
    const val ACCORDION_FADE_MS = 280
    const val GAUGE_SWEEP_MS = 820
    const val TOAST_ENTER_MS = 300
    const val TOAST_EXIT_MS = 240
    const val TOAST_DISMISS_MS = 2100L
    const val SYNC_RIPPLE_MS = 850
    const val SWITCH_RING_PULSE_MS = 480
    const val SONAR_PING_MS = 1800
    const val DOT_PULSE_MS = 800
    const val EQ_BAR_MS = 1100
    const val SHAKE_MS = 360
    const val STAGGER_STEP_MS = 30
    const val STAGGER_MAX_MS = 210

    const val PRESS_SCALE_DEFAULT = 0.968f
    const val PRESS_SCALE_TILE = 0.96f
    const val STAGE_PUSHBACK_SCALE = 0.96f

    fun isReducedMotionEnabled(context: Context): Boolean {
        return runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1.0f
            ) == 0f
        }.getOrDefault(false)
    }

    fun <T> maybeSnap(reducedMotion: Boolean, spec: SpringSpec<T>) =
        if (reducedMotion) snap<T>() else spec
}
