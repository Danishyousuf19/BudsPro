package com.personal.budspro.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.Surface
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.personal.budspro.data.EarbudStatus
import com.personal.budspro.data.PopupConfig
import com.personal.budspro.data.PopupSettingsRepository
import com.personal.budspro.ui.EarbudsPopupContent
import com.personal.budspro.ui.LocalGlassTuning
import com.personal.budspro.ui.theme.EarbudsPopupTheme
import java.lang.ref.WeakReference
import kotlin.math.min
import kotlin.math.roundToInt

object PopupOverlayManager {

    private const val TAG = "PopupOverlayManager"
    private const val AUTO_DISMISS_MS = 4500L
    private const val EXIT_ANIM_DURATION_MS = 280L
    private const val LANDSCAPE_SHORT_EDGE_COVERAGE = 0.90f

    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeContainerRef: WeakReference<FrameLayout>? = null
    private var activeLifecycleOwner: OverlayLifecycleOwner? = null
    private var activeDeviceAddress: String? = null
    private var shownAtElapsedMs: Long = 0L
    private var isDismissing = false

    private var currentStatusState by mutableStateOf<EarbudStatus?>(null)
    private var currentConfigState by mutableStateOf(PopupConfig())
    private var currentRotationState by mutableIntStateOf(Surface.ROTATION_0)
    private var isPopupVisibleState by mutableStateOf(false)

    private val autoDismissRunnable = Runnable { dismiss() }
    private val finalRemoveRunnable = Runnable { removeWindowImmediately() }

    fun isShowingFor(address: String?): Boolean {
        return !isDismissing &&
                activeContainerRef?.get() != null &&
                !address.isNullOrBlank() &&
                address.equals(activeDeviceAddress, ignoreCase = true)
    }

    fun show(
        context: Context,
        status: EarbudStatus,
        deviceAddress: String? = null,
        overrideConfig: PopupConfig? = null
    ) {
        val appContext = context.applicationContext
        mainHandler.post {
            if (!Settings.canDrawOverlays(appContext)) {
                Log.w(TAG, "Overlay permission not granted; skipping popup.")
                return@post
            }

            mainHandler.removeCallbacks(autoDismissRunnable)
            mainHandler.removeCallbacks(finalRemoveRunnable)
            isDismissing = false

            val repo = PopupSettingsRepository(appContext)
            PopupSettingsRepository.ensureInitialized(appContext)
            val config = overrideConfig ?: repo.load()
            val rotation = getDisplayRotation(appContext)

            currentStatusState = status
            currentConfigState = config
            currentRotationState = rotation
            activeDeviceAddress = deviceAddress

            val existingContainer = activeContainerRef?.get()
            if (existingContainer != null && existingContainer.isAttachedToWindow) {
                shownAtElapsedMs = SystemClock.elapsedRealtime()
                isPopupVisibleState = true
                updateWindowParams(appContext, existingContainer, config, rotation)
                mainHandler.postDelayed(autoDismissRunnable, AUTO_DISMISS_MS)
                return@post
            }

            isPopupVisibleState = true

            val windowManager = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val lifecycleOwner = OverlayLifecycleOwner().apply {
                performRestore()
                handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
                handleLifecycleEvent(Lifecycle.Event.ON_START)
                handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
            }

            val container = object : FrameLayout(appContext) {
                override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
                    if (ev.action == MotionEvent.ACTION_OUTSIDE) {
                        if (SystemClock.elapsedRealtime() - shownAtElapsedMs > 450L) {
                            dismiss()
                        }
                        return true
                    }
                    return super.dispatchTouchEvent(ev)
                }
            }.apply {
                background = null
                setViewTreeLifecycleOwner(lifecycleOwner)
                setViewTreeViewModelStoreOwner(lifecycleOwner)
                setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            }

            val composeView = ComposeView(appContext).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
                setContent {
                    val liveStatus = currentStatusState
                    val liveConfig = currentConfigState
                    val liveRotation = currentRotationState
                    val liveVisible = isPopupVisibleState
                    val liveGlassTuning by PopupSettingsRepository.glassConfigFlow.collectAsState()
                    val systemDark = isSystemInDarkTheme()
                    val resolvedDark = liveGlassTuning.themeMode.resolveDark(systemDark)
                    if (liveStatus != null) {
                        CompositionLocalProvider(LocalGlassTuning provides liveGlassTuning) {
                            EarbudsPopupTheme(darkTheme = resolvedDark) {
                                EarbudsPopupContent(
                                    status = liveStatus,
                                    config = liveConfig,
                                    displayRotation = liveRotation,
                                    isVisible = liveVisible,
                                    onDismiss = { dismiss() }
                                )
                            }
                        }
                    }
                }
            }

            container.addView(
                composeView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )

            val params = buildLayoutParams(appContext, config, rotation)

            runCatching {
                shownAtElapsedMs = SystemClock.elapsedRealtime()
                windowManager.addView(container, params)
                activeContainerRef = WeakReference(container)
                activeLifecycleOwner = lifecycleOwner
                mainHandler.postDelayed(autoDismissRunnable, AUTO_DISMISS_MS)
            }.onFailure { error ->
                Log.e(TAG, "Failed to add overlay window", error)
                lifecycleOwner.destroy()
            }
        }
    }

    fun dismiss() {
        mainHandler.post {
            mainHandler.removeCallbacks(autoDismissRunnable)
            if (isDismissing) return@post

            val container = activeContainerRef?.get()
            if (container == null) {
                removeWindowImmediately()
                return@post
            }

            isDismissing = true
            isPopupVisibleState = false
            mainHandler.removeCallbacks(finalRemoveRunnable)
            mainHandler.postDelayed(finalRemoveRunnable, EXIT_ANIM_DURATION_MS)
        }
    }

    private fun removeWindowImmediately() {
        mainHandler.removeCallbacks(autoDismissRunnable)
        mainHandler.removeCallbacks(finalRemoveRunnable)

        val container = activeContainerRef?.get()
        activeContainerRef?.clear()
        activeContainerRef = null

        if (container != null) {
            val appContext = container.context.applicationContext
            val windowManager = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            runCatching {
                windowManager.removeViewImmediate(container)
            }.onFailure {
                runCatching { windowManager.removeView(container) }
            }
        }

        activeLifecycleOwner?.destroy()
        activeLifecycleOwner = null
        activeDeviceAddress = null
        currentStatusState = null
        isDismissing = false
        isPopupVisibleState = false
    }

    private fun updateWindowParams(
        context: Context,
        container: FrameLayout,
        config: PopupConfig,
        rotation: Int
    ) {
        val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val params = buildLayoutParams(context, config, rotation)
        runCatching {
            windowManager.updateViewLayout(container, params)
        }
    }

    private fun getDisplayRotation(context: Context): Int {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        return dm?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
    }

    @SuppressLint("RtlHardcoded")
    private fun buildLayoutParams(
        context: Context,
        config: PopupConfig,
        rotation: Int
    ): WindowManager.LayoutParams {
        val metrics = context.resources.displayMetrics
        val shortEdgePx = min(metrics.widthPixels, metrics.heightPixels)
        val userHeightPx = dpToPx(context, config.heightDp)
        val isLandscape = rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270

        // In landscape:
        // - Width (inward along the phone's longest side) = user's configured vertical heightDp
        // - Height (along the phone's smaller side) = 90% of shortEdgePx (overrides vertical height)
        val windowWidthPx = if (isLandscape) {
            (userHeightPx * 1.15f).toInt()
        } else {
            (shortEdgePx * config.widthPercent).toInt()
        }
        val windowHeightPx = if (isLandscape) {
            (shortEdgePx * LANDSCAPE_SHORT_EDGE_COVERAGE).toInt()
        } else {
            userHeightPx
        }

        // NOTE: Do NOT set FLAG_BLUR_BEHIND on TYPE_APPLICATION_OVERLAY windows because Android's
        // WindowManager.LayoutParams only supports full-screen blur-behind (Window.setBackgroundBlurRadius
        // is not exposed on raw overlay views). Removing it prevents blurring the entire screen behind
        // the popup while keeping the popup's own crisp Realistic translucent glass surface.
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED

        return WindowManager.LayoutParams(
            windowWidthPx,
            windowHeightPx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            when (rotation) {
                Surface.ROTATION_90 -> {
                    // Counter-clockwise landscape: physical bottom (charging port) is on the right edge
                    gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
                    x = dpToPx(context, 18)
                    y = 0
                }
                Surface.ROTATION_270 -> {
                    // Clockwise landscape: physical bottom (charging port) is on the left edge
                    gravity = Gravity.LEFT or Gravity.CENTER_VERTICAL
                    x = dpToPx(context, 18)
                    y = 0
                }
                Surface.ROTATION_180 -> {
                    // Upside-down portrait: physical bottom (charging port) is on the top edge
                    gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                    x = 0
                    y = dpToPx(context, 24)
                }
                else -> {
                    // Normal portrait: physical bottom (charging port) is on the bottom edge
                    gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                    x = 0
                    y = dpToPx(context, 24)
                }
            }
        }
    }

    private fun dpToPx(context: Context, dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }

    private class OverlayLifecycleOwner :
        LifecycleOwner,
        ViewModelStoreOwner,
        SavedStateRegistryOwner {

        private val lifecycleRegistry = LifecycleRegistry(this)
        private val store = ViewModelStore()
        private val savedStateController = SavedStateRegistryController.create(this)

        override val lifecycle: Lifecycle get() = lifecycleRegistry
        override val viewModelStore: ViewModelStore get() = store
        override val savedStateRegistry: SavedStateRegistry
            get() = savedStateController.savedStateRegistry

        fun performRestore() {
            savedStateController.performAttach()
            savedStateController.performRestore(null)
        }

        fun handleLifecycleEvent(event: Lifecycle.Event) {
            lifecycleRegistry.handleLifecycleEvent(event)
        }

        fun destroy() {
            runCatching {
                lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
                lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
                lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
                store.clear()
            }
        }
    }
}