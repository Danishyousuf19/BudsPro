package com.personal.budspro.ui

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.companion.CompanionDeviceManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.res.painterResource
import com.personal.budspro.R
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NoiseControlOff
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.personal.budspro.data.AppThemeMode
import com.personal.budspro.data.AudioDeviceClassifier
import com.personal.budspro.data.AudioDeviceType
import com.personal.budspro.data.EarbudStatus
import com.personal.budspro.data.PopupConfig
import com.personal.budspro.data.PopupSettingsRepository
import com.personal.budspro.overlay.PopupOverlayManager
import com.personal.budspro.service.AncMode
import com.personal.budspro.service.EarbudRfcommController
import com.personal.budspro.service.LiveBudsTelemetry
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class PairedDeviceItem(
    val name: String,
    val address: String,
    val isConnectedNow: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("MissingPermission", "BatteryLife")
@Composable
fun MainScreen() {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val systemDark = isSystemInDarkTheme()
    val repo = remember { PopupSettingsRepository(context) }
    val glassTuning by PopupSettingsRepository.glassConfigFlow.collectAsState()
    val isDark = glassTuning.themeMode.resolveDark(systemDark)
    val tokens = rememberSpatialGlassTokens(isDark = isDark, tuning = glassTuning)
    val toastState = rememberGlassToastState()
    val modalHostState = rememberInAppModalHostState()
    val density = LocalDensity.current

    var config by remember { mutableStateOf(repo.load()) }
    var widthPercent by remember { mutableFloatStateOf(config.widthPercent) }
    var heightDp by remember { mutableIntStateOf(config.heightDp) }
    var cornerRadiusDp by remember { mutableIntStateOf(config.cornerRadiusDp) }

    var bluetoothGranted by remember { mutableStateOf(checkBluetoothPermission(context)) }
    var overlayGranted by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var batteryOptIgnored by remember { mutableStateOf(checkBatteryOptimizationIgnored(context)) }

    var showDevicePicker by remember { mutableStateOf(false) }
    var showPopupAppearanceDialog by remember { mutableStateOf(false) }
    var pairedDevices by remember { mutableStateOf<List<PairedDeviceItem>>(emptyList()) }

    val connectedDevices by EarbudRfcommController.connectedDevices.collectAsState()
    val telemetry by EarbudRfcommController.telemetry.collectAsState()
    var showFindBudsDialog by remember { mutableStateOf(false) }
    var findTargetAddress by remember { mutableStateOf("") }
    var lastAncIntensity by remember { mutableStateOf(AncMode.ANC_HIGH) }

    fun refreshPermissions() {
        bluetoothGranted = checkBluetoothPermission(context)
        overlayGranted = Settings.canDrawOverlays(context)
        batteryOptIgnored = checkBatteryOptimizationIgnored(context)
    }

    // Foreground-only Bluetooth listener: reacts instantly to connect/disconnect while app is visible
    DisposableEffect(context, bluetoothGranted, config.selectedDeviceAddress) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                val device: BluetoothDevice? =
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }

                when (intent.action) {
                    BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                        EarbudRfcommController.onDeviceDisconnected(device?.address)
                    }
                    BluetoothDevice.ACTION_ACL_CONNECTED -> {
                        if (checkBluetoothPermission(ctx)) {
                            EarbudRfcommController.connectAndQuery(
                                context = ctx,
                                preferredAddress = device?.address ?: config.selectedDeviceAddress
                            )
                        }
                    }
                    BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED,
                    BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED -> {
                        val state = intent.getIntExtra(
                            BluetoothA2dp.EXTRA_STATE,
                            BluetoothA2dp.STATE_DISCONNECTED
                        )
                        if (state == BluetoothA2dp.STATE_DISCONNECTED) {
                            EarbudRfcommController.onDeviceDisconnected(device?.address)
                        } else if (state == BluetoothA2dp.STATE_CONNECTED && checkBluetoothPermission(ctx)) {
                            EarbudRfcommController.connectAndQuery(
                                context = ctx,
                                preferredAddress = device?.address ?: config.selectedDeviceAddress
                            )
                        }
                    }
                    BluetoothAdapter.ACTION_STATE_CHANGED -> {
                        val btState = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                        if (btState == BluetoothAdapter.STATE_OFF || btState == BluetoothAdapter.STATE_TURNING_OFF) {
                            EarbudRfcommController.onDeviceDisconnected(null)
                        }
                    }
                }
            }
        }

        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
        }

        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )

        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    DisposableEffect(lifecycleOwner, bluetoothGranted, config.selectedDeviceAddress) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    refreshPermissions()
                    if (checkBluetoothPermission(context)) {
                        EarbudRfcommController.startForegroundMonitoring(
                            context = context,
                            preferredAddress = config.selectedDeviceAddress
                        )
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    EarbudRfcommController.stopForegroundMonitoring(context)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            EarbudRfcommController.stopForegroundMonitoring(context)
        }
    }

    LaunchedEffect(bluetoothGranted, config.selectedDeviceAddress) {
        if (bluetoothGranted) {
            EarbudRfcommController.startForegroundMonitoring(
                context = context,
                preferredAddress = config.selectedDeviceAddress
            )
        }
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        refreshPermissions()
    }

    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        refreshPermissions()
    }

    fun persistSliders() {
        repo.saveConfig(
            widthPercent = widthPercent,
            heightDp = heightDp,
            cornerRadiusDp = cornerRadiusDp
        )
        config = repo.load()
    }

    fun openDevicePicker() {
        if (!bluetoothGranted) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
            }
            return
        }
        pairedDevices = loadPairedDevices(context)
        showDevicePicker = true
    }

    val devicesToShow = if (connectedDevices.isNotEmpty()) {
        connectedDevices
    } else {
        listOf(LiveBudsTelemetry())
    }

    val pagerState = rememberPagerState(pageCount = { devicesToShow.size })
    val safePage = pagerState.currentPage.coerceIn(0, devicesToShow.lastIndex)
    val activeDeviceTelemetry = devicesToShow[safePage]

    // Track last chosen ANC intensity whenever active device reports an ANC level
    LaunchedEffect(activeDeviceTelemetry.ancMode) {
        if (activeDeviceTelemetry.ancMode.isNoiseCancellation) {
            lastAncIntensity = activeDeviceTelemetry.ancMode
        }
    }

    // Auto-focus pager onto preferred target device if connected
    LaunchedEffect(config.selectedDeviceAddress, devicesToShow.size) {
        val preferred = config.selectedDeviceAddress
        if (!preferred.isNullOrBlank()) {
            val idx = devicesToShow.indexOfFirst {
                it.address.equals(preferred, ignoreCase = true)
            }
            if (idx >= 0 && idx != pagerState.currentPage) {
                pagerState.animateScrollToPage(idx)
            }
        }
    }


    val allGranted = bluetoothGranted && overlayGranted && batteryOptIgnored

    val anyModalOpen = showDevicePicker ||
        showPopupAppearanceDialog ||
        showFindBudsDialog ||
        modalHostState.isAnyOpen

    val stageScale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (anyModalOpen && !tokens.reducedMotion) MotionSpecs.STAGE_PUSHBACK_SCALE else 1f,
        animationSpec = tween(
            durationMillis = if (tokens.reducedMotion) 1 else MotionSpecs.STAGE_PUSHBACK_MS,
            easing = MotionSpecs.EaseSmooth
        ),
        label = "stage_pushback_scale"
    )
    val stageDimAlpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (anyModalOpen) 0.08f else 0f,
        animationSpec = tween(
            durationMillis = if (tokens.reducedMotion) 1 else MotionSpecs.STAGE_PUSHBACK_MS,
            easing = MotionSpecs.EaseSmooth
        ),
        label = "stage_dim_alpha"
    )

    val stageRawLayer = rememberGraphicsLayer()
    val stageBlurredLayer = rememberGraphicsLayer()
    val stageBackdropState = remember(stageBlurredLayer) { BackdropLayerState(stageBlurredLayer) }
    val modalBlurPx = with(density) { (glassTuning.blurRadiusDp * 0.55f).coerceIn(0f, 24f).dp.toPx() }
    val stageRenderEffect = remember(modalBlurPx, glassTuning.enableRealTimeBlur, glassTuning.saturation) {
        if (glassTuning.enableRealTimeBlur) {
            createGlassRenderEffect(modalBlurPx, (glassTuning.saturation * 0.85f).coerceIn(1.0f, 1.8f))
        } else null
    }
    val keepStageRecorded = anyModalOpen || stageScale < 0.998f || stageDimAlpha > 0.002f

    val themeIconRotation by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isDark) 360f else 0f,
        animationSpec = tween(
            durationMillis = if (tokens.reducedMotion) 1 else MotionSpecs.THEME_ICON_IN_MS,
            easing = MotionSpecs.SpringBouncy
        ),
        label = "theme_icon_spin"
    )

    CompositionLocalProvider(
        LocalGlassToast provides toastState,
        LocalInAppModalHost provides modalHostState,
        LocalStageBackdrop provides stageBackdropState
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Recorded Stage (orbs + scrollable cards) with OriginOS pushback synced cleanly with modal enter/exit
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = stageScale
                        scaleY = stageScale
                    }
                    .drawWithContent {
                        if (keepStageRecorded) {
                            stageRawLayer.record {
                                this@drawWithContent.drawContent()
                            }
                            if (stageRenderEffect != null) {
                                stageBlurredLayer.renderEffect = stageRenderEffect
                                stageBlurredLayer.record {
                                    drawLayer(stageRawLayer)
                                }
                                stageBackdropState.isReady = true
                            } else {
                                stageBlurredLayer.renderEffect = null
                                stageBackdropState.isReady = false
                            }
                            drawLayer(stageRawLayer)
                        } else {
                            stageBackdropState.isReady = false
                            this@drawWithContent.drawContent()
                        }
                    }
            ) {
                SpatialAmbientBackground(tokens = tokens) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        modifier = Modifier.fillMaxSize()
                    ) { innerPadding ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(tokens.cardSpacing)
                        ) {
                // 1. TOP APP HEADER (Wordmark + Ready Pill on Left, Global Controls + Dark/Light Toggle on Right)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "BudsPro",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.5).sp,
                            color = tokens.textPrimary
                        )

                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(tokens.glassRecessedWell)
                                .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (allGranted) tokens.toastText
                                            else tokens.warningAmber
                                        )
                                )
                                Text(
                                    text = if (allGranted) "Ready" else "Setup Needed",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                    }

                    val anyRinging = connectedDevices.any { it.isRinging } || telemetry.isRinging

                    // Top-right Controls: Find My Earbuds + Popup Appearance + Dark / Light Mode
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .spatialGlassCard(tokens = tokens, cornerRadius = 999.dp)
                                .spatialGlassClickable {
                                    findTargetAddress = activeDeviceTelemetry.address.ifBlank {
                                        connectedDevices.firstOrNull {
                                            it.address.equals(config.selectedDeviceAddress, ignoreCase = true)
                                        }?.address ?: connectedDevices.firstOrNull()?.address.orEmpty()
                                    }
                                    showFindBudsDialog = true
                                }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = "Find My Earbuds",
                                tint = if (anyRinging) {
                                    tokens.dangerRed
                                } else {
                                    tokens.textPrimary
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .spatialGlassCard(tokens = tokens, cornerRadius = 999.dp)
                                .spatialGlassClickable {
                                    showPopupAppearanceDialog = true
                                }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Popup Appearance",
                                tint = tokens.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        val themeInteraction = remember { MutableInteractionSource() }
                        val isThemePressed by themeInteraction.collectIsPressedAsState()
                        val themePressScale by animateFloatAsState(
                            targetValue = if (isThemePressed) MotionSpecs.PRESS_SCALE_DEFAULT else 1f,
                            animationSpec = tween(220, easing = MotionSpecs.SpringBouncy),
                            label = "theme_press_scale"
                        )
                        val themeInnerRotation by animateFloatAsState(
                            targetValue = if (isThemePressed) 35f else 0f,
                            animationSpec = tween(450, easing = MotionSpecs.SpringBouncy),
                            label = "theme_inner_rotation"
                        )
                        val themeInnerScale by animateFloatAsState(
                            targetValue = if (isThemePressed) 0.90f else 1f,
                            animationSpec = tween(450, easing = MotionSpecs.SpringBouncy),
                            label = "theme_inner_scale"
                        )

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .graphicsLayer {
                                    scaleX = themePressScale
                                    scaleY = themePressScale
                                }
                                .spatialGlassCard(tokens = tokens, cornerRadius = 999.dp)
                                .spatialGlassClickable(interactionSource = themeInteraction) {
                                    val nextMode = when (glassTuning.themeMode) {
                                        AppThemeMode.AUTO -> AppThemeMode.LIGHT
                                        AppThemeMode.LIGHT -> AppThemeMode.DARK
                                        AppThemeMode.DARK -> AppThemeMode.AUTO
                                    }
                                    repo.updateThemeMode(nextMode)
                                    showAppToast(
                                        context = context,
                                        toastState = toastState,
                                        useGlassToast = glassTuning.useGlassToast,
                                        message = when (nextMode) {
                                            AppThemeMode.AUTO -> "Auto Theme (System)"
                                            AppThemeMode.LIGHT -> "Glacial Pearl"
                                            AppThemeMode.DARK -> "Obsidian Slate"
                                        }
                                    )
                                }
                        ) {
                            AnimatedContent(
                                targetState = glassTuning.themeMode,
                                transitionSpec = {
                                    (fadeIn(initialAlpha = 0.35f, animationSpec = tween(450, easing = MotionSpecs.SpringBouncy)) +
                                            scaleIn(initialScale = 0.72f, animationSpec = tween(450, easing = MotionSpecs.SpringBouncy)))
                                        .togetherWith(fadeOut(animationSpec = tween(140)))
                                },
                                label = "theme_icon_transition"
                            ) { mode ->
                                val rotationAnim by animateFloatAsState(
                                    targetValue = 0f,
                                    animationSpec = tween(450, easing = MotionSpecs.SpringBouncy),
                                    label = "icon_enter_rotation"
                                )
                                val iconMod = Modifier
                                    .size(18.dp)
                                    .graphicsLayer {
                                        rotationZ = -28f * (1f - rotationAnim) + themeInnerRotation + 30f
                                        scaleX = themeInnerScale
                                        scaleY = themeInnerScale
                                    }
                                when (mode) {
                                    AppThemeMode.AUTO -> Icon(
//                                        painter = painterResource(R.drawable.ic_theme_auto),
                                        imageVector=Icons.Rounded.BrightnessAuto,
                                        contentDescription = "Theme: Auto (System)",
                                        tint = tokens.textPrimary,
                                        modifier = iconMod
                                    )
                                    AppThemeMode.LIGHT -> Icon(
                                        imageVector = Icons.Rounded.LightMode,
                                        contentDescription = "Theme: Light",
                                        tint = tokens.textPrimary,
                                        modifier = iconMod
                                    )
                                    AppThemeMode.DARK -> Icon(
                                        imageVector = Icons.Rounded.DarkMode,
                                        contentDescription = "Theme: Dark",
                                        tint = tokens.textPrimary,
                                        modifier = iconMod
                                    )
                                }
                            }
                        }
                    }
                }

                // 2 + 3. FLOATING GLASS SWITCHER DOCK + HERO BATTERY CARD + CONDITIONAL NOISE CONTROL
                Column(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .spatialGlassCard(tokens = tokens, cornerRadius = 999.dp)
                                .padding(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            devicesToShow.forEachIndexed { index, dev ->
                                val isSelected = index == safePage
                                val pillShape = CircleShape

                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .then(
                                            if (isSelected) {
                                                Modifier.spatialGlassElevatedPill(
                                                    tokens = tokens,
                                                    shape = pillShape,
                                                    cornerRadiusForSpecular = 20.dp
                                                )
                                            } else {
                                                Modifier.clip(pillShape)
                                            }
                                        )
                                        .spatialGlassClickable {
                                            coroutineScope.launch {
                                                pagerState.animateScrollToPage(
                                                    page = index,
                                                    animationSpec = spring(
                                                        dampingRatio = 0.95f,
                                                        stiffness = 450f
                                                    )
                                                )
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (dev.isConnected) {
                                                    if (isSelected) tokens.mint
                                                    else tokens.mint.copy(alpha = 0.55f)
                                                } else {
                                                    tokens.textMuted.copy(alpha = 0.5f)
                                                }
                                            )
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (dev.isConnected) dev.deviceName else "No Device",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (isSelected) tokens.accentText else tokens.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .spatialGlassCard(tokens = tokens, cornerRadius = 999.dp)
                                    .spatialGlassClickable {
                                        openDevicePicker()
                                    }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bluetooth,
                                    contentDescription = "Select Paired Devices",
                                    tint = if (!config.selectedDeviceAddress.isNullOrBlank()) {
                                        if (tokens.isDark) tokens.accentEmeraldHighlight else tokens.accentEmerald
                                    } else {
                                        tokens.textPrimary
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        HorizontalPager(
                            state = pagerState,
                            userScrollEnabled = devicesToShow.size > 1,
                            pageSpacing = 12.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) { pageIndex ->
                            val pageDevice = devicesToShow[pageIndex]
                            Box(modifier = Modifier.height(276.dp)) {
                                BudsHeroBatteryCard(
                                    telemetry = pageDevice,
                                    isDark = isDark,
                                    pageCount = devicesToShow.size,
                                    currentPage = pageIndex,
                                    onSelectPage = { targetPage ->
                                        coroutineScope.launch {
                                            pagerState.animateScrollToPage(
                                                page = targetPage,
                                                animationSpec = spring(
                                                    dampingRatio = 0.95f,
                                                    stiffness = 450f
                                                )
                                            )
                                        }
                                    },
                                    onRefreshClick = {
                                        if (bluetoothGranted && !pageDevice.isFetching) {
                                            val targetAddr = pageDevice.address.ifBlank {
                                                config.selectedDeviceAddress
                                            }
                                            EarbudRfcommController.connectAndQuery(
                                                context = context,
                                                preferredAddress = targetAddr,
                                                targetOnlyAddress = targetAddr
                                            )
                                        }
                                    },
                                    onHardRefreshClick = {
                                        if (bluetoothGranted && !pageDevice.isFetching) {
                                            val targetAddr = pageDevice.address.ifBlank {
                                                config.selectedDeviceAddress
                                            }
                                            EarbudRfcommController.hardRefresh(
                                                context = context,
                                                preferredAddress = targetAddr,
                                                targetOnlyAddress = targetAddr
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = activeDeviceTelemetry.isConnected && activeDeviceTelemetry.supportsAnc,
                        enter = expandVertically(
                            expandFrom = Alignment.Top,
                            animationSpec = spring(dampingRatio = 0.88f, stiffness = 450f)
                        ) + fadeIn(animationSpec = spring(stiffness = 500f)),
                        exit = shrinkVertically(
                            shrinkTowards = Alignment.Top,
                            animationSpec = spring(dampingRatio = 0.92f, stiffness = 500f)
                        ) + fadeOut(animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing))
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            NoiseControlStudioCard(
                                currentMode = activeDeviceTelemetry.ancMode,
                                lastAncIntensity = lastAncIntensity,
                                tokens = tokens,
                                onSelectMode = { chosenMode ->
                                    if (chosenMode.isNoiseCancellation) {
                                        lastAncIntensity = chosenMode
                                    }
                                    EarbudRfcommController.setAncMode(
                                        context = context,
                                        targetAddress = activeDeviceTelemetry.address,
                                        mode = chosenMode
                                    )
                                }
                            )
                        }
                    }
                }

                // 4. SOUND & TOUCH STUDIO (T310 / Extended HeyTap Protocol Controls for Realme, OnePlus, Oppo)
                T310ExtendedControlsCard(
                    deviceAddress = activeDeviceTelemetry.address.ifBlank { config.selectedDeviceAddress.orEmpty() },
                    isConnected = activeDeviceTelemetry.isConnected,
                    isDark = isDark,
                    modifier = Modifier.fillMaxWidth()
                )



                // 6. PERMISSIONS NEEDED CARD (ONLY SHOWN IF PERMISSIONS NEEDED)
                if (!allGranted) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .spatialGlassCard(tokens = tokens, cornerRadius = tokens.cardCornerRadius)
                            .padding(tokens.cardPadding)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = tokens.warningAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Permissions Needed • Tap to Enable",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.textPrimary
                                )
                            }

                            if (!bluetoothGranted) {
                                PermissionActionRow(
                                    title = "Bluetooth Connect",
                                    subtitle = "Detect when your earbuds connect",
                                    buttonLabel = "Grant",
                                    tokens = tokens,
                                    onClick = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                            btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                                        }
                                    }
                                )
                            }

                            if (!overlayGranted) {
                                PermissionActionRow(
                                    title = "Display Over Other Apps",
                                    subtitle = "Show the glass popup on any screen",
                                    buttonLabel = "Allow",
                                    tokens = tokens,
                                    onClick = {
                                        val intent = Intent(
                                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                            Uri.parse("package:${context.packageName}")
                                        )
                                        settingsLauncher.launch(intent)
                                    }
                                )
                            }

                            if (!batteryOptIgnored) {
                                PermissionActionRow(
                                    title = "Unrestricted Background Access",
                                    subtitle = "Allow background wake-ups so the popup appears reliably",
                                    buttonLabel = "Allow",
                                    tokens = tokens,
                                    onClick = {
                                        val intent = Intent(
                                            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                            Uri.parse("package:${context.packageName}")
                                        )
                                        settingsLauncher.launch(intent)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    }

    // Subtle dim layer synced with modal stage pushback
    if (stageDimAlpha > 0.001f) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = stageDimAlpha))
        )
    }

    // IN-APP FROSTED GLASS MODAL: TARGET DEVICES / SELECT PAIRED DEVICES
    InAppGlassModalOverlay(
        visible = showDevicePicker,
        tokens = tokens,
        onDismiss = { showDevicePicker = false },
        cornerRadius = 32.dp,
        contentPadding = 20.dp
    ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Select Paired Devices",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = config.selectedDeviceName ?: "Any Bluetooth Audio Device",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (!config.selectedDeviceAddress.isNullOrBlank()) {
                                    val anyShape = RoundedCornerShape(12.dp)
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .clip(anyShape)
                                            .background(tokens.glassRecessedWell)
                                            .border(1.dp, tokens.glassBorderOuter, anyShape)
                                            .spatialGlassClickable {
                                                repo.saveSelectedDevice(null, null)
                                                config = repo.load()
                                            }
                                            .padding(horizontal = 10.dp, vertical = 7.dp)
                                    ) {
                                        Text(
                                            text = "Any",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = tokens.textSecondary
                                        )
                                    }
                                }

                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .spatialGlassCard(tokens = tokens, cornerRadius = 999.dp)
                                        .spatialGlassClickable { showDevicePicker = false }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Close",
                                        tint = tokens.textPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        if (pairedDevices.isEmpty()) {
                            Text(
                                text = "No paired Bluetooth devices found. Pair your audio device in Android Bluetooth settings first, then open Target Devices again.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textSecondary
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pairedDevices.forEach { device ->
                                    val isActiveOrPreferred = device.isConnectedNow ||
                                            device.address.equals(config.selectedDeviceAddress, ignoreCase = true)
                                    val rowShape = RoundedCornerShape(16.dp)
                                    val rowFill = if (isActiveOrPreferred) {
                                        tokens.accentEmeraldGlassFill
                                    } else {
                                        tokens.glassRecessedWell
                                    }
                                    val rowBorder = if (isActiveOrPreferred) {
                                        tokens.accentEmeraldGlassBorder
                                    } else {
                                        tokens.glassBorderOuter
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(rowShape)
                                            .background(rowFill)
                                            .border(1.dp, rowBorder, rowShape)
                                            .spatialGlassClickable {
                                                repo.saveSelectedDevice(device.address, device.name)
                                                config = repo.load()
                                                registerCompanionPresence(context, device.address)
                                                showDevicePicker = false
                                            }
                                            .padding(horizontal = 12.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(tokens.glassRecessedWell)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Headphones,
                                                contentDescription = null,
                                                tint = if (isActiveOrPreferred) {
                                                    tokens.accentEmeraldHighlight
                                                } else {
                                                    tokens.textSecondary
                                                },
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = device.name,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = tokens.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                if (device.isConnectedNow) {
                                                    Text(
                                                        text = "Connected •",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = if (tokens.isDark) {
                                                            tokens.accentEmeraldHighlight
                                                        } else {
                                                            tokens.accentEmerald
                                                        }
                                                    )
                                                }
                                                Text(
                                                    text = device.address,
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        fontFamily = FontFamily.Monospace,
                                                        fontFeatureSettings = "tnum"
                                                    ),
                                                    color = tokens.textSecondary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }


                    }
                }

    // IN-APP FROSTED GLASS MODAL: POPUP APPEARANCE STUDIO
    InAppGlassModalOverlay(
        visible = showPopupAppearanceDialog,
        tokens = tokens,
        onDismiss = { showPopupAppearanceDialog = false },
        cornerRadius = 32.dp,
        contentPadding = 20.dp
    ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(tokens.glassRecessedWell)
                                        .border(1.dp, tokens.glassBorderOuter, RoundedCornerShape(11.dp))
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = null,
                                        tint = tokens.textPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Popup Appearance Studio",
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = tokens.textPrimary
                                    )
                                    Text(
                                        text = "Floating connection sheet customization",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tokens.textSecondary
                                    )
                                }
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(32.dp)
                                    .spatialGlassCard(tokens = tokens, cornerRadius = 999.dp)
                                    .spatialGlassClickable { showPopupAppearanceDialog = false }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close",
                                    tint = tokens.textPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        // Popup Customization Sliders
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            MaterialStudioSlider(
                                label = "Popup Width",
                                valueText = "${(widthPercent * 100).roundToInt()}%",
                                value = widthPercent,
                                range = 0.70f..0.96f,
                                tokens = tokens,
                                onValueChange = {
                                    widthPercent = it
                                    persistSliders()
                                }
                            )

                            MaterialStudioSlider(
                                label = "Popup Height",
                                valueText = "${heightDp} dp",
                                value = heightDp.toFloat(),
                                range = 190f..340f,
                                tokens = tokens,
                                onValueChange = {
                                    heightDp = it.roundToInt()
                                    persistSliders()
                                }
                            )

                            MaterialStudioSlider(
                                label = "Corner Radius",
                                valueText = "$cornerRadiusDp dp",
                                value = cornerRadiusDp.toFloat(),
                                range = 12f..42f,
                                tokens = tokens,
                                onValueChange = {
                                    cornerRadiusDp = it.roundToInt()
                                    persistSliders()
                                }
                            )
                        }

                        // Docked Transparent Action Bar (Preview Popup + Reset Defaults)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(58.dp)
                                .spatialGlassCard(tokens = tokens, cornerRadius = 999.dp)
                                .padding(5.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val previewInteraction = remember { MutableInteractionSource() }
                            val isPreviewPressed by previewInteraction.collectIsPressedAsState()
                            val previewScale by animateFloatAsState(
                                targetValue = if (isPreviewPressed) 0.96f else 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                ),
                                label = "preview_scale"
                            )
                            val eyeAnim = remember { Animatable(1f) }
                            var previewPulseBorder by remember { mutableStateOf(false) }

                            val previewBgColor by animateColorAsState(
                                targetValue = if (isPreviewPressed) tokens.accentTint.copy(alpha = 0.28f) else tokens.accentTint,
                                animationSpec = tween(140),
                                label = "preview_bg_color"
                            )
                            val previewBorderColor by animateColorAsState(
                                targetValue = if (previewPulseBorder || isPreviewPressed) tokens.accentText.copy(alpha = 0.70f) else tokens.accentBorder,
                                animationSpec = tween(140),
                                label = "preview_border_color"
                            )

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .graphicsLayer {
                                        scaleX = previewScale
                                        scaleY = previewScale
                                    }
                                    .clip(CircleShape)
                                    .background(previewBgColor)
                                    .border(1.dp, previewBorderColor, CircleShape)
                                    .spatialGlassClickable(interactionSource = previewInteraction) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        coroutineScope.launch {
                                            previewPulseBorder = true
                                            eyeAnim.animateTo(0.0f, tween(190, easing = FastOutSlowInEasing))
                                            eyeAnim.animateTo(1.0f, tween(200, easing = FastOutSlowInEasing))
                                            previewPulseBorder = false
                                        }

                                        if (!Settings.canDrawOverlays(context)) {
                                            showAppToast(
                                                context = context,
                                                toastState = toastState,
                                                useGlassToast = glassTuning.useGlassToast,
                                                message = "Please allow 'Display Over Other Apps' first"
                                            )
                                            val intent = Intent(
                                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                                Uri.parse("package:${context.packageName}")
                                            )
                                            settingsLauncher.launch(intent)
                                            return@spatialGlassClickable
                                        }

                                        val liveConfig = PopupConfig(
                                            widthPercent = widthPercent,
                                            heightDp = heightDp,
                                            cornerRadiusDp = cornerRadiusDp,
                                            selectedDeviceAddress = config.selectedDeviceAddress,
                                            selectedDeviceName = config.selectedDeviceName
                                        )

                                        val previewName = config.selectedDeviceName
                                            ?: activeDeviceTelemetry.deviceName.takeIf { activeDeviceTelemetry.isConnected }
                                            ?: "AirPods Pro"
                                        val randLeft = (6..10).random() * 10
                                        val randRight = randLeft
                                        val randCase = (1..10).random() * 10
                                        val previewStatus = EarbudStatus(
                                            deviceName = previewName,
                                            unifiedBattery = (randLeft + randRight) / 2,
                                            leftBattery = randLeft,
                                            rightBattery = randRight,
                                            caseBattery = randCase,
                                            isCharging = false,
                                            isConnected = true,
                                            isPreview = true,
                                            deviceType = AudioDeviceClassifier.classify(
                                                device = null,
                                                deviceName = previewName,
                                                hasSeparateBudsData = true
                                            )
                                        )
                                        PopupOverlayManager.show(
                                            context = context,
                                            status = previewStatus,
                                            overrideConfig = liveConfig
                                        )
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Visibility,
                                        contentDescription = null,
                                        tint = tokens.accentText,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .graphicsLayer {
                                                scaleY = eyeAnim.value
                                            }
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Preview Popup",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.accentText
                                    )
                                }
                            }

                            val resetInteraction = remember { MutableInteractionSource() }
                            val isResetPressed by resetInteraction.collectIsPressedAsState()
                            val resetScale by animateFloatAsState(
                                targetValue = if (isResetPressed) 0.96f else 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                ),
                                label = "reset_scale"
                            )
                            val resetRotation = remember { Animatable(0f) }

                            val resetBgColor by animateColorAsState(
                                targetValue = if (isResetPressed) tokens.coralBg.copy(alpha = 0.35f) else tokens.coralBg,
                                animationSpec = tween(140),
                                label = "reset_bg_color"
                            )
                            val resetBorderColor by animateColorAsState(
                                targetValue = if (isResetPressed) tokens.coral.copy(alpha = 0.65f) else tokens.coralBorder,
                                animationSpec = tween(140),
                                label = "reset_border_color"
                            )

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .graphicsLayer {
                                        scaleX = resetScale
                                        scaleY = resetScale
                                    }
                                    .clip(CircleShape)
                                    .background(resetBgColor)
                                    .border(1.dp, resetBorderColor, CircleShape)
                                    .spatialGlassClickable(
                                        interactionSource = resetInteraction,
                                        rippleColor = tokens.coral.copy(alpha = 0.25f)
                                    ) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        coroutineScope.launch {
                                            resetRotation.animateTo(
                                                targetValue = resetRotation.value - 360f,
                                                animationSpec = tween(
                                                    durationMillis = if (tokens.reducedMotion) 1 else MotionSpecs.THEME_ICON_IN_MS,
                                                    easing = MotionSpecs.SpringBouncy
                                                )
                                            )
                                        }
                                        repo.resetDefaults()
                                        config = repo.load()
                                        widthPercent = config.widthPercent
                                        heightDp = config.heightDp
                                        cornerRadiusDp = config.cornerRadiusDp
                                        showAppToast(
                                            context = context,
                                            toastState = toastState,
                                            useGlassToast = glassTuning.useGlassToast,
                                            message = "Popup settings reset to defaults"
                                        )
                                    }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RestartAlt,
                                    contentDescription = "Reset Defaults",
                                    tint = tokens.coral,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .graphicsLayer { rotationZ = resetRotation.value }
                                )
                            }
                        }


                    }
                }

    // IN-APP FROSTED GLASS MODAL: FIND MY EARBUDS / DEVICE
    val anyRinging = connectedDevices.any { it.isRinging } || telemetry.isRinging
    FindMyEarbudsModal(
        visible = showFindBudsDialog,
        connectedDevices = connectedDevices,
        selectedAddress = findTargetAddress,
        onSelectDevice = { findTargetAddress = it },
        isDark = isDark,
        isRinging = anyRinging,
        onToggleSound = { targetAddr ->
            if (anyRinging) {
                EarbudRfcommController.stopFindMyEarbuds()
            } else {
                EarbudRfcommController.startFindMyEarbuds(
                    context = context,
                    targetAddress = targetAddr
                )
            }
        },
        onDismiss = { showFindBudsDialog = false }
    )

    // HOST NESTED FULL-SCREEN MODALS (e.g., T310 Connected Devices & Gesture Picker)
    modalHostState.slots.values.forEach { renderModal ->
        renderModal()
    }

    // FLOATING GLASS TOAST PILL HOST (Always on top)
    GlassToastHost(state = toastState, tokens = tokens)
        }
    }
}

@Composable
private fun NoiseControlStudioCard(
    currentMode: AncMode,
    lastAncIntensity: AncMode,
    tokens: SpatialGlassTokens,
    onSelectMode: (AncMode) -> Unit
) {
    val modeBadgeText = when {
        currentMode.isNoiseCancellation -> "ANC"
        currentMode == AncMode.TRANSPARENCY -> "Transparency"
        else -> "Normal"
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .spatialGlassCard(tokens = tokens, cornerRadius = tokens.cardCornerRadius)
            .padding(tokens.cardPadding)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(tokens.glassRecessedWell)
                            .border(1.dp, tokens.glassBorderOuter, RoundedCornerShape(11.dp))
                    ) {

                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = if (tokens.isDark) tokens.accentEmeraldHighlight else tokens.accentEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Noise Control",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = "Active acoustic environment",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(tokens.accentEmeraldGlassFill)
                        .border(1.dp, tokens.accentEmeraldGlassBorder, CircleShape)
                        .padding(horizontal = 11.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = modeBadgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (tokens.isDark) tokens.accentEmeraldHighlight else tokens.accentEmerald
                    )
                }
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(tokens.glassRecessedWell)
                        .border(1.dp, tokens.glassBorderOuter, RoundedCornerShape(16.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AncPrimaryPill(
                        label = "ANC",
                        icon = Icons.Rounded.GraphicEq,
                        selected = currentMode.isNoiseCancellation,
                        tokens = tokens,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (!currentMode.isNoiseCancellation) {
                                onSelectMode(lastAncIntensity)
                            }
                        }
                    )
                    AncPrimaryPill(
                        label = "Normal",
                        icon = Icons.Rounded.NoiseControlOff,
                        selected = currentMode == AncMode.OFF,
                        tokens = tokens,
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectMode(AncMode.OFF) }
                    )
                    AncPrimaryPill(
                        label = "Transparency",
                        icon = Icons.Rounded.Hearing,
                        selected = currentMode == AncMode.TRANSPARENCY,
                        tokens = tokens,
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectMode(AncMode.TRANSPARENCY) }
                    )
                }

                AnimatedVisibility(
                    visible = currentMode.isNoiseCancellation,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "Noise Cancellation Depth",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.textSecondary
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(tokens.glassRecessedWell)
                                .border(1.dp, tokens.glassBorderOuter, RoundedCornerShape(14.dp))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(AncMode.ANC_LOW, AncMode.ANC_MEDIUM, AncMode.ANC_HIGH).forEach { level ->
                                val isLevelSelected = currentMode == level
                                val levelShape = RoundedCornerShape(11.dp)
                                val levelAccent = if (tokens.isDark) tokens.accentEmeraldHighlight else tokens.accentEmerald
                                val levelTextColor by animateColorAsState(
                                    targetValue = if (isLevelSelected) levelAccent else tokens.textSecondary,
                                    animationSpec = tween(durationMillis = 130, easing = FastOutSlowInEasing),
                                    label = "anc_depth_text"
                                )
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(levelShape)
                                        .background(
                                            if (isLevelSelected) tokens.accentEmeraldGlassFill
                                            else Color.Transparent
                                        )
                                        .border(
                                            1.dp,
                                            if (isLevelSelected) tokens.accentEmeraldGlassBorder else Color.Transparent,
                                            levelShape
                                        )
                                        .spatialGlassClickable { onSelectMode(level) }
                                        .padding(vertical = 8.dp)
                                ) {
                                    Text(
                                        text = level.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isLevelSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = levelTextColor
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AncPrimaryPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    tokens: SpatialGlassTokens,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val accentColor = if (tokens.isDark) tokens.accentEmeraldHighlight else tokens.accentEmerald
    val contentColor by animateColorAsState(
        targetValue = if (selected) accentColor else tokens.textSecondary,
        animationSpec = tween(durationMillis = 130, easing = FastOutSlowInEasing),
        label = "anc_pill_tint"
    )
    val pillShape = RoundedCornerShape(13.dp)

    val containerColor by animateColorAsState(
        targetValue = if (selected) tokens.accentEmeraldGlassFill else Color.Transparent,
        animationSpec = tween(durationMillis = 130, easing = FastOutSlowInEasing),
        label = "anc_pill_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) tokens.accentEmeraldGlassBorder else Color.Transparent,
        animationSpec = tween(durationMillis = 130, easing = FastOutSlowInEasing),
        label = "anc_pill_border"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .clip(pillShape)
            .background(containerColor)
            .border(1.dp, borderColor, pillShape)
            .spatialGlassClickable { onClick() }
            .padding(vertical = 10.dp, horizontal = 6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PermissionActionRow(
    title: String,
    subtitle: String,
    buttonLabel: String,
    tokens: SpatialGlassTokens,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Layers,
            contentDescription = null,
            tint = tokens.textPrimary
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = tokens.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary
            )
        }
        val btnShape = RoundedCornerShape(12.dp)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .clip(btnShape)
                .background(tokens.accentEmeraldGlassFill)
                .border(1.dp, tokens.accentEmeraldGlassBorder, btnShape)
                .spatialGlassClickable { onClick() }
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(
                text = buttonLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (tokens.isDark) tokens.accentEmeraldHighlight else tokens.accentEmerald
            )
        }
    }
}

@Composable
private fun MaterialStudioSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    tokens: SpatialGlassTokens,
    onValueChange: (Float) -> Unit
) {
    OriginCapsuleSlider(
        label = label,
        valueText = valueText,
        value = value,
        range = range,
        tokens = tokens,
        onValueChange = onValueChange
    )
}

private fun checkBluetoothPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.BLUETOOTH_CONNECT
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
}

private fun checkBatteryOptimizationIgnored(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    return pm?.isIgnoringBatteryOptimizations(context.packageName) ?: true
}

@SuppressLint("MissingPermission")
private fun loadPairedDevices(context: Context): List<PairedDeviceItem> {
    val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    val adapter = bm?.adapter ?: return emptyList()
    val bonded = runCatching { adapter.bondedDevices }.getOrNull().orEmpty()

    return bonded.map { device ->
        val connected = isDeviceConnected(device)
        PairedDeviceItem(
            name = device.name?.takeIf { it.isNotBlank() } ?: "Bluetooth Device",
            address = device.address,
            isConnectedNow = connected
        )
    }.sortedByDescending { it.isConnectedNow }
}

private fun isDeviceConnected(device: BluetoothDevice): Boolean {
    return runCatching {
        val method = BluetoothDevice::class.java.getMethod("isConnected")
        (method.invoke(device) as? Boolean) == true
    }.getOrDefault(false)
}

@SuppressLint("MissingPermission")
private fun registerCompanionPresence(context: Context, address: String) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        runCatching {
            val cdm = context.getSystemService(Context.COMPANION_DEVICE_SERVICE) as? CompanionDeviceManager
            cdm?.startObservingDevicePresence(address)
        }
    }
}