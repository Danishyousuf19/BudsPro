package com.personal.budspro.service

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import com.personal.budspro.data.AudioDeviceClassifier
import com.personal.budspro.data.AudioDeviceType
import com.personal.budspro.data.FastPairBatteryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.io.InputStream
import java.io.OutputStream
import java.lang.reflect.Method
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.sin

enum class AncMode(val bitmask: Int, val label: String) {
    OFF(0x01, "Normal"),
    TRANSPARENCY(0x02, "Transparency"),
    ANC_LOW(0x04, "Low"),
    ANC_MEDIUM(0x08, "Medium"),
    ANC_HIGH(0x10, "High");

    val isNoiseCancellation: Boolean
        get() = this == ANC_LOW || this == ANC_MEDIUM || this == ANC_HIGH

    companion object {
        fun fromBitmask(mask: Int): AncMode? = entries.firstOrNull { it.bitmask == mask }
    }
}

enum class HoldCycleMode(val bitmask: Int, val label: String) {
    NORMAL(0x01, "Normal"),
    TRANSPARENCY(0x02, "Transparency"),
    NOISE_CANCELLATION(0x08, "Noise Cancellation");

    companion object {
        // Verified from log: 0x0B = 0x01 (Normal) | 0x02 (Transparency) | 0x08 (ANC-Deep)
        const val DEFAULT_MASK: Int = 0x0B
        const val KNOWN_MASK: Int = 0x01 or 0x02 or 0x08

        fun fromMask(mask: Int): Set<HoldCycleMode> =
            entries.filter { (mask and it.bitmask) != 0 }.toSet()

        fun toMask(modes: Set<HoldCycleMode>, preserveExtraBitsFrom: Int = 0): Int {
            val extraBits = preserveExtraBitsFrom and KNOWN_MASK.inv()
            val selectedBits = modes.fold(0) { acc, m -> acc or m.bitmask }
            return extraBits or selectedBits
        }

        fun formatMask(mask: Int): String {
            val active = entries.filter { (mask and it.bitmask) != 0 }.map { it.label }
            return if (active.isEmpty()) "None" else active.joinToString(" • ")
        }
    }
}

enum class EqualizerPreset(val id: Int, val label: String) {
    RECOMMENDED(0, "Recommended"),//#natual balance
    NATURE_BALANCE(1, "Bass Boost"),
    CLEAR_VOCALS(2, "Clear Vocals"),
    CLEAR_BASS(3, "Clear Bass");//clear bass

    companion object {
        fun fromId(id: Int): EqualizerPreset? = entries.firstOrNull { it.id == id }
    }
}

enum class TouchGestureSlot(val typeCode: Byte, val label: String) {
    DOUBLE_TAP(0x02, "Double Tap"),
    TRIPLE_TAP(0x03, "Triple Tap"),
    LONG_PRESS(0x04, "Touch & Hold");

    companion object {
        fun fromTypeCode(code: Int): TouchGestureSlot? =
            entries.firstOrNull { (it.typeCode.toInt() and 0xFF) == (code and 0xFF) }
    }
}

enum class TouchGestureAction(val code: Byte, val label: String) {
    NONE(0x00, "None"),
    PLAY_PAUSE(0x01, "Play / Pause"),
    VOICE_ASSISTANT(0x03, "Voice Assistant"),
    PREV_TRACK(0x05, "Previous Track"),
    NEXT_TRACK(0x06, "Next Track"),
    ANC_CYCLE(0x08, "Switch Noise Control"),
    VOLUME_UP(0x0B, "Volume Up"),
    VOLUME_DOWN(0x0C, "Volume Down"),
    GAME_MODE(0x11, "Game Mode");

    companion object {
        fun fromCode(code: Int): TouchGestureAction? =
            entries.firstOrNull { (it.code.toInt() and 0xFF) == (code and 0xFF) }

        fun actionsForSlot(slot: TouchGestureSlot): List<TouchGestureAction> = when (slot) {
            TouchGestureSlot.DOUBLE_TAP -> listOf(
                PLAY_PAUSE,
                NEXT_TRACK,
                VOICE_ASSISTANT,
                NONE
            )
            TouchGestureSlot.TRIPLE_TAP -> listOf(
                PREV_TRACK,
                NEXT_TRACK,
                VOICE_ASSISTANT,
                VOLUME_UP,
                VOLUME_DOWN,
                GAME_MODE,
                NONE
            )
            TouchGestureSlot.LONG_PRESS -> listOf(
                ANC_CYCLE,
                VOICE_ASSISTANT,
                GAME_MODE,
                NONE
            )
        }
    }
}

data class EarbudGestureConfig(
    val leftDoubleTap: TouchGestureAction = TouchGestureAction.PLAY_PAUSE,
    val leftTripleTap: TouchGestureAction = TouchGestureAction.VOLUME_DOWN,
    val leftLongPress: TouchGestureAction = TouchGestureAction.ANC_CYCLE,
    val rightDoubleTap: TouchGestureAction = TouchGestureAction.PLAY_PAUSE,
    val rightTripleTap: TouchGestureAction = TouchGestureAction.VOLUME_UP,
    val rightLongPress: TouchGestureAction = TouchGestureAction.ANC_CYCLE,
    val leftDoubleTapRaw: Int? = null,
    val leftTripleTapRaw: Int? = null,
    val leftLongPressRaw: Int? = null,
    val rightDoubleTapRaw: Int? = null,
    val rightTripleTapRaw: Int? = null,
    val rightLongPressRaw: Int? = null
) {
    fun actionFor(isLeft: Boolean, slot: TouchGestureSlot): TouchGestureAction = when {
        isLeft && slot == TouchGestureSlot.DOUBLE_TAP -> leftDoubleTap
        isLeft && slot == TouchGestureSlot.TRIPLE_TAP -> leftTripleTap
        isLeft && slot == TouchGestureSlot.LONG_PRESS -> leftLongPress
        !isLeft && slot == TouchGestureSlot.DOUBLE_TAP -> rightDoubleTap
        !isLeft && slot == TouchGestureSlot.TRIPLE_TAP -> rightTripleTap
        else -> rightLongPress
    }

    fun rawCodeFor(isLeft: Boolean, slot: TouchGestureSlot): Int? = when {
        isLeft && slot == TouchGestureSlot.DOUBLE_TAP -> leftDoubleTapRaw
        isLeft && slot == TouchGestureSlot.TRIPLE_TAP -> leftTripleTapRaw
        isLeft && slot == TouchGestureSlot.LONG_PRESS -> leftLongPressRaw
        !isLeft && slot == TouchGestureSlot.DOUBLE_TAP -> rightDoubleTapRaw
        !isLeft && slot == TouchGestureSlot.TRIPLE_TAP -> rightTripleTapRaw
        else -> rightLongPressRaw
    }

    fun effectiveCode(isLeft: Boolean, slot: TouchGestureSlot): Byte =
        (rawCodeFor(isLeft, slot) ?: (actionFor(isLeft, slot).code.toInt() and 0xFF)).toByte()

    fun displayLabel(isLeft: Boolean, slot: TouchGestureSlot): String {
        val raw = rawCodeFor(isLeft, slot)
        val known = if (raw != null) TouchGestureAction.fromCode(raw) else actionFor(isLeft, slot)
        return known?.label ?: "Custom (0x%02X)".format(raw ?: 0)
    }

    fun withBinding(
        isLeft: Boolean,
        slot: TouchGestureSlot,
        action: TouchGestureAction
    ): EarbudGestureConfig = when {
        isLeft && slot == TouchGestureSlot.DOUBLE_TAP ->
            copy(leftDoubleTap = action, leftDoubleTapRaw = null)
        isLeft && slot == TouchGestureSlot.TRIPLE_TAP ->
            copy(leftTripleTap = action, leftTripleTapRaw = null)
        isLeft && slot == TouchGestureSlot.LONG_PRESS ->
            copy(leftLongPress = action, leftLongPressRaw = null)
        !isLeft && slot == TouchGestureSlot.DOUBLE_TAP ->
            copy(rightDoubleTap = action, rightDoubleTapRaw = null)
        !isLeft && slot == TouchGestureSlot.TRIPLE_TAP ->
            copy(rightTripleTap = action, rightTripleTapRaw = null)
        else ->
            copy(rightLongPress = action, rightLongPressRaw = null)
    }
}

data class ConnectedHostDevice(
    val name: String,
    val rawMacHex: String = "",
    val stateFlagsHex: String = "",
    val isCurrentDevice: Boolean = false,
    val isConnectedFlag: Boolean = false
)

data class BudsExtendedState(
    val address: String = "",
    val productIdHex: String = "",
    val isProtocolSupported: Boolean = false,
    val supportsLowLatency: Boolean = false,
    val supportsVocalEnhancement: Boolean = false,
    val supportsWindNoise: Boolean = false,
    val supports3dAudio: Boolean = false,
    val supportsBassBoostFeature: Boolean = false,
    // Volume Enhancer (0x0407); retains existing field/pref name for backward compatibility
    val supportsVoiceEnhancer: Boolean = false,
    val supportsDualConnection: Boolean = false,
    val supportsEq: Boolean = false,
    val supportsGestures: Boolean = false,
    val supportsHoldCycle: Boolean = false,
    val lowLatencyEnabled: Boolean = false,
    val vocalEnhancementEnabled: Boolean = false,
    val windNoiseReductionEnabled: Boolean = false,
    val spatial3dAudioEnabled: Boolean = false,
    val bassBoostFeatureEnabled: Boolean = false,
    // Volume Enhancer (0x0407); retains existing field/pref name for backward compatibility
    val voiceEnhancerEnabled: Boolean = false,
    val dualConnectionEnabled: Boolean? = null,
    val eqPreset: Int? = null,
    val eqPresetLabel: String? = null,
    val gestures: EarbudGestureConfig = EarbudGestureConfig(),
    val holdCycleMask: Int = HoldCycleMode.DEFAULT_MASK,
    val lastAckStatus: String = "",
    val lastSyncedAtMs: Long = 0L,
    val isSyncing: Boolean = false,
    val isSynced: Boolean = false,
    val isUpdating: Boolean = false,
    val pendingActionLabel: String? = null,
    val lastError: String? = null,
    val firmwareVersion: String = "",
    val audioCodecCode: Int? = null,
    val connectedHostDevices: List<ConnectedHostDevice> = emptyList(),
    val isDeviceInfoLoading: Boolean = false,
    val deviceInfoUpdatedAtMs: Long = 0L
)

data class LiveBudsTelemetry(
    val address: String = "",
    val isConnected: Boolean = false,
    val isFetching: Boolean = false,
    val deviceName: String = "No Device Connected",
    val deviceType: AudioDeviceType = AudioDeviceType.TWS_EARBUDS,
    val unifiedPercent: Int? = null,
    val leftPercent: Int? = null,
    val rightPercent: Int? = null,
    val casePercent: Int? = null,
    val leftInCase: Boolean = false,
    val rightInCase: Boolean = false,
    val caseCharging: Boolean = false,
    val isRinging: Boolean = false,
    val supportsAnc: Boolean = false,
    val ancMode: AncMode = AncMode.OFF,
    val isAncUpdating: Boolean = false,
    val ancError: String? = null,
    val connectionNote: String = "Disconnected",
    val updatedAtMs: Long = 0L
)

object EarbudRfcommController {

    private const val DEBUG_TAG = "BUDS_DEBUG"
    private const val CACHE_TTL_MS = 60_000L
    private const val EXT_PREFS_NAME = "buds_extended_protocol_prefs"

    // Handshake-gated pipelined pacing & finite two-stage recovery (zero background polling)
    private const val HANDSHAKE_WAIT_MS = 180L
    private const val TX_CORE_GAP_MS = 18L
    private const val TX_RETRY_GAP_MS = 25L
    private const val TX_BG_GAP_MS = 20L
    private const val TX_CMD_GAP_MS = 25L
    private const val TX_POPUP_GAP_MS = 15L
    private const val RECONNECT_RETRY_DELAY_MS = 200L
    private const val BURST_RETRY_1_AFTER_MS = 220L
    private const val BURST_UI_FLUSH_MS = 480L
    private const val BURST_RETRY_2_AFTER_MS = 700L
    private const val BURST_FINAL_SYNC_CAP_MS = 1_150L
    private const val STARTUP_WAIT_CAP_MS = 1_400L
    private const val PREVIOUS_JOB_JOIN_CAP_MS = 1_000L
    private const val EXT_AUTO_RETRY_COOLDOWN_MS = 15_000L
    private const val PERSIST_DEBOUNCE_MS = 120L

    private val HEYTAP_VENDOR_UUID: UUID = UUID.fromString("0000079A-D102-11E1-9B23-00025B00A5A5")
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    private const val RFCOMM_MODE_SECURE_HEYTAP = 0
    private const val RFCOMM_MODE_INSECURE_HEYTAP = 1
    private const val RFCOMM_MODE_INSECURE_SPP = 2

    private const val METADATA_UNTETHERED_LEFT_BATTERY = 10
    private const val METADATA_UNTETHERED_RIGHT_BATTERY = 11
    private const val METADATA_UNTETHERED_CASE_BATTERY = 12
    private const val METADATA_UNTETHERED_LEFT_CHARGING = 13
    private const val METADATA_UNTETHERED_RIGHT_CHARGING = 14
    private const val METADATA_UNTETHERED_CASE_CHARGING = 15

    private const val FEATURE_LOW_LATENCY: Byte = 0x06
    private const val FEATURE_VOCAL_ENHANCEMENT: Byte = 0x09
    private const val FEATURE_DUAL_CONNECTION: Byte = 0x11
    private const val FEATURE_WIND_NOISE_REDUCTION: Byte = 0x1A
    private const val FEATURE_3D_AUDIO: Byte = 0x1B
    private const val FEATURE_BASS_BOOST: Byte = 0x1D

    private val VOICE_ENHANCER_PRODUCT_IDS = setOf("063C12")

    private val TX_HANDSHAKE = byteArrayOf(0xAA.toByte(), 0x07, 0x00, 0x00, 0x00, 0x01, 0x01, 0x00, 0x00)
    private val TX_QUERY_CMDS = byteArrayOf(0xAA.toByte(), 0x07, 0x00, 0x00, 0x00, 0x02, 0x03, 0x00, 0x00)
    private val TX_REGISTER_NOTIF = byteArrayOf(
        0xAA.toByte(), 0x0C, 0x00, 0x00, 0x05, 0x02, 0x04, 0x05, 0x00, 0x04, 0x01, 0x02, 0x03, 0x04
    )
    private val TX_QUERY_BATTERY = byteArrayOf(0xAA.toByte(), 0x07, 0x00, 0x00, 0x06, 0x01, 0xF0.toByte(), 0x00, 0x00)
    private val TX_QUERY_ANC = byteArrayOf(0xAA.toByte(), 0x09, 0x00, 0x00, 0x0C, 0x01, 0x05, 0x02, 0x00, 0x01, 0x01)

    // Cached reflection lookups (eliminates repeated getMethod() overhead per snapshot)
    private val methodIsConnected: Method? by lazy {
        runCatching { BluetoothDevice::class.java.getMethod("isConnected") }.getOrNull()
    }
    private val methodGetBatteryLevel: Method? by lazy {
        runCatching { BluetoothDevice::class.java.getMethod("getBatteryLevel") }.getOrNull()
    }
    private val methodGetMetadata: Method? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                BluetoothDevice::class.java.getMethod("getMetadata", Int::class.javaPrimitiveType)
            }.getOrNull()
        } else {
            null
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val fetchMutex = Mutex()
    private val ancMutex = Mutex()
    private val extMutex = Mutex()
    private val extStateLock = Any()
    private val snapshotLock = Any()
    private val seqCounter = AtomicInteger(0x13)
    private val sessionSeq = AtomicLong(0L)

    @Volatile
    private var monitorJob: Job? = null

    @Volatile
    private var ringJob: Job? = null

    @Volatile
    private var ringingAddress: String? = null

    @Volatile
    private var isForegroundActive: Boolean = false

    @Volatile
    private var appContextRef: Context? = null

    @Volatile
    private var cachedPrefs: SharedPreferences? = null

    // All maps keyed by normalized uppercase MAC (key = normAddr(address))
    private val activeSockets = ConcurrentHashMap<String, BluetoothSocket>()
    private val connectingSockets = ConcurrentHashMap<String, BluetoothSocket>()
    private val activeStreams = ConcurrentHashMap<String, OutputStream>()
    private val streamJobs = ConcurrentHashMap<String, Job>()
    private val exitingStreamJobs = ConcurrentHashMap<String, Job>()
    private val activeSessionIds = ConcurrentHashMap<String, Long>()
    private val socketWriteLocks = ConcurrentHashMap<String, Mutex>()
    private val rfcommModeCache = ConcurrentHashMap<String, Int>()
    private val sessionTelemetry = ConcurrentHashMap<String, LiveBudsTelemetry>()
    private val deviceAncModes = ConcurrentHashMap<String, AncMode>()
    private val deviceAncSupported = ConcurrentHashMap<String, Boolean>()
    private val persistJobs = ConcurrentHashMap<String, Job>()
    private val lastExtSyncFinishedAtMs = ConcurrentHashMap<String, Long>()

    private data class ExtParseOutcome(
        val stateChanged: Boolean = false,
        val ancChanged: Boolean = false
    )

    private class LiveExtSyncProgress(
        @Volatile var isSyncing: Boolean = false,
        @Volatile var isSettled: Boolean = false,
        @Volatile var hasBurstTimer: Boolean = false,
        @Volatile var queriesSentAtMs: Long = 0L,
        @Volatile var hasHandshakeMask: Boolean = false,
        @Volatile var handshakeReportsAnc: Boolean = false,
        @Volatile var hasBattery: Boolean = false,
        @Volatile var hasAnc: Boolean = false,
        @Volatile var hasPid: Boolean = false,
        @Volatile var hasStatus: Boolean = false,
        @Volatile var hasEq: Boolean = false,
        @Volatile var hasGestures: Boolean = false,
        @Volatile var hasHoldCycle: Boolean = false,
        val handshakeAck: CompletableDeferred<Unit> = CompletableDeferred(),
        val recoverySettled: CompletableDeferred<Unit> = CompletableDeferred(),
        val burstPending: AtomicBoolean = AtomicBoolean(false),
        val retry1Sent: AtomicBoolean = AtomicBoolean(false),
        val retry2Sent: AtomicBoolean = AtomicBoolean(false)
    ) {
        fun hasAnyLiveReply(): Boolean =
            hasPid || hasStatus || hasEq || hasGestures || hasHoldCycle || hasAnc || hasBattery || hasHandshakeMask

        fun hasAnyExtendedReply(): Boolean =
            hasPid || hasStatus || hasEq || hasGestures || hasHoldCycle || hasHandshakeMask

        // Extended feature replies that prove interactive controls are usable on partial- or full-feature buds
        fun hasUsableExtendedReply(): Boolean =
            hasStatus || hasEq || hasGestures || hasHoldCycle

        fun isCoreBurstComplete(): Boolean {
            val needsAnc = !hasHandshakeMask || handshakeReportsAnc
            val ancOk = !needsAnc || hasAnc
            val holdOk = !needsAnc || hasHoldCycle
            return hasBattery && ancOk && hasPid && hasStatus && hasEq && hasGestures && holdOk
        }

        fun allMainRepliesReceived(): Boolean {
            val needsAnc = !hasHandshakeMask || handshakeReportsAnc
            val holdOk = !needsAnc || hasHoldCycle
            return hasStatus && hasEq && hasGestures && holdOk
        }
    }

    private data class PendingCommandAck(
        val key: String,
        val cmdGroup: Int,
        val expectedAckCmdId: Int,
        val expectedSeq: Int,
        val requireReadbackCmdGroup: Int? = null,
        val requireReadbackCmdId: Int? = null,
        val expectedReadbackSeq: Int? = null,
        val requireReadbackSubType: Int? = null,
        val deferred: CompletableDeferred<Boolean> = CompletableDeferred()
    ) {
        @Volatile var ackOk: Boolean = false
        @Volatile var readbackReceived: Boolean = (requireReadbackCmdGroup == null)
    }

    private val fetchingAddresses = ConcurrentHashMap.newKeySet<String>()
    private val ancUpdatingAddresses = ConcurrentHashMap.newKeySet<String>()
    private val ancErrors = ConcurrentHashMap<String, String>()
    private val extendedDeviceStates = ConcurrentHashMap<String, BudsExtendedState>()
    private val liveExtSyncProgress = ConcurrentHashMap<String, LiveExtSyncProgress>()
    private val pendingCommandAcks = ConcurrentHashMap<String, CopyOnWriteArrayList<PendingCommandAck>>()
    private val volumeEnhancerReadbackSeq = ConcurrentHashMap<String, AtomicInteger>()

    private val _connectedDevices = MutableStateFlow<List<LiveBudsTelemetry>>(emptyList())
    val connectedDevices: StateFlow<List<LiveBudsTelemetry>> = _connectedDevices.asStateFlow()

    private val _telemetry = MutableStateFlow(LiveBudsTelemetry())
    val telemetry: StateFlow<LiveBudsTelemetry> = _telemetry.asStateFlow()

    private val _isFetching = MutableStateFlow(false)
    val isFetching: StateFlow<Boolean> = _isFetching.asStateFlow()

    private val _extendedStates = MutableStateFlow(emptyMap<String, BudsExtendedState>())
    val extendedStates = _extendedStates.asStateFlow()

    private fun ByteArray.toHex(len: Int = this.size): String =
        take(len).joinToString(" ") { "%02X".format(it) }

    private fun normAddr(address: String): String = address.trim().uppercase()

    private fun nextExtSeq(): Byte = (seqCounter.getAndIncrement() and 0xFF).toByte()

    private fun isSessionCurrent(key: String, sessionId: Long): Boolean =
        isForegroundActive && activeSessionIds[key] == sessionId

    private fun writeLockFor(address: String): Mutex =
        socketWriteLocks.computeIfAbsent(normAddr(address)) { Mutex() }

    private fun emitExtendedStatesSnapshot() {
        _extendedStates.value = synchronized(extStateLock) { extendedDeviceStates.toMap() }
    }

    private fun cancelAndTrackStreamJob(key: String, job: Job) {
        exitingStreamJobs[key] = job
        job.cancel()
        job.invokeOnCompletion { exitingStreamJobs.remove(key, job) }
    }

    private fun cancelAndTrackAllStreamJobs() {
        val snapshot = streamJobs.toMap()
        streamJobs.clear()
        snapshot.forEach { (k, job) -> cancelAndTrackStreamJob(k, job) }
    }

    private fun clearAncStateFor(key: String) {
        deviceAncSupported.remove(key)
        deviceAncModes.remove(key)
        sessionTelemetry[key]?.let { cached ->
            if (cached.ancMode != AncMode.OFF) {
                sessionTelemetry[key] = cached.copy(ancMode = AncMode.OFF)
            }
        }
    }

    private fun registerPendingAck(pending: PendingCommandAck) {
        pendingCommandAcks.computeIfAbsent(pending.key) { CopyOnWriteArrayList() }.add(pending)
    }

    private fun unregisterPendingAck(pending: PendingCommandAck) {
        pendingCommandAcks[pending.key]?.let { list ->
            list.remove(pending)
            if (list.isEmpty()) pendingCommandAcks.remove(pending.key, list)
        }
    }

    private fun failAllPendingAcks(key: String? = null) {
        if (key != null) {
            pendingCommandAcks.remove(key)?.forEach { it.deferred.complete(false) }
        } else {
            pendingCommandAcks.values.forEach { list ->
                list.forEach { it.deferred.complete(false) }
            }
            pendingCommandAcks.clear()
        }
    }

    fun onDeviceDisconnected(address: String?) {
        if (!address.isNullOrBlank()) {
            val key = normAddr(address)
            activeSessionIds.remove(key)
            streamJobs.remove(key)?.let { cancelAndTrackStreamJob(key, it) }
            closeSocketFor(key)
            sessionTelemetry.remove(key)
            deviceAncModes.remove(key)
            deviceAncSupported.remove(key)
            fetchingAddresses.remove(key)
            ancUpdatingAddresses.remove(key)
            ancErrors.remove(key)
            lastExtSyncFinishedAtMs.remove(key)
            persistJobs.remove(key)?.cancel()
            failAllPendingAcks(key)
            resetLiveExtSync(key)
        } else {
            activeSessionIds.clear()
            cancelAndTrackAllStreamJobs()
            closeAllSockets()
            sessionTelemetry.clear()
            deviceAncModes.clear()
            deviceAncSupported.clear()
            fetchingAddresses.clear()
            ancUpdatingAddresses.clear()
            ancErrors.clear()
            lastExtSyncFinishedAtMs.clear()
            persistJobs.values.forEach { it.cancel() }
            persistJobs.clear()
            failAllPendingAcks()
            resetAllLiveExtSync()
        }
        FastPairBatteryRepository.clear()
        synchronized(snapshotLock) {
            if (address.isNullOrBlank()) {
                _connectedDevices.value = emptyList()
                _telemetry.value = LiveBudsTelemetry()
            } else {
                _connectedDevices.value = _connectedDevices.value.filterNot {
                    it.address.equals(address, ignoreCase = true)
                }
                if (_connectedDevices.value.isEmpty()) {
                    _telemetry.value = LiveBudsTelemetry()
                }
            }
        }
    }

    fun getCachedTelemetry(address: String?, deviceName: String?): LiveBudsTelemetry? {
        val now = System.currentTimeMillis()
        val candidate = when {
            !address.isNullOrBlank() -> sessionTelemetry[normAddr(address)]
            !deviceName.isNullOrBlank() -> sessionTelemetry.values.firstOrNull {
                it.deviceName.equals(deviceName, ignoreCase = true)
            }
            else -> null
        } ?: return null

        if (now - candidate.updatedAtMs > CACHE_TTL_MS) {
            if (!address.isNullOrBlank()) sessionTelemetry.remove(normAddr(address))
            return null
        }
        return candidate
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchFreshForPopup(context: Context, address: String?): LiveBudsTelemetry? {
        appContextRef = context.applicationContext
        if (!address.isNullOrBlank()) {
            val key = normAddr(address)
            if (!isForegroundActive || activeSockets[key]?.isConnected != true) {
                sessionTelemetry.remove(key)
            }
        }
        fetchMutex.withLock {
            _isFetching.value = true
            try {
                performBatteryFetch(
                    context = context.applicationContext,
                    preferredAddress = address,
                    targetOnlyAddress = address,
                    keepAliveInForeground = false
                )
            } finally {
                fetchingAddresses.clear()
                _isFetching.value = false
                synchronized(snapshotLock) {
                    _telemetry.value = _telemetry.value.copy(isFetching = false)
                    _connectedDevices.value = _connectedDevices.value.map { it.copy(isFetching = false) }
                }
            }
        }
        return getCachedTelemetry(address, null)
    }

    @SuppressLint("MissingPermission")
    fun startForegroundMonitoring(context: Context, preferredAddress: String? = null) {
        appContextRef = context.applicationContext
        isForegroundActive = true
        connectAndQuery(context, preferredAddress, targetOnlyAddress = null)
    }

    @SuppressLint("MissingPermission")
    fun connectAndQuery(
        context: Context,
        preferredAddress: String? = null,
        targetOnlyAddress: String? = null
    ) {
        val appContext = context.applicationContext
        appContextRef = appContext

        if (isForegroundActive && !targetOnlyAddress.isNullOrBlank()) {
            val targetKey = normAddr(targetOnlyAddress)
            scope.launch {
                val existingOut = activeStreams[targetKey]
                val existingSocket = activeSockets[targetKey]
                val expectedSessionId = activeSessionIds[targetKey]
                if (existingOut != null && existingSocket?.isConnected == true && expectedSessionId != null) {
                    fetchingAddresses.add(targetKey)
                    setDeviceFetchingUi(targetKey, true)
                    try {
                        val lock = writeLockFor(targetKey)
                        runCatching {
                            lock.withLock {
                                existingOut.write(TX_QUERY_BATTERY)
                                existingOut.flush()
                            }
                            delay(TX_CORE_GAP_MS)
                            lock.withLock {
                                existingOut.write(TX_QUERY_ANC)
                                existingOut.flush()
                            }
                        }
                        delay(280L)
                    } finally {
                        if (activeSessionIds[targetKey] == expectedSessionId) {
                            fetchingAddresses.remove(targetKey)
                            setDeviceFetchingUi(targetKey, false)
                        }
                    }
                } else {
                    fetchMutex.withLock {
                        // Re-check inside fetchMutex so we never duplicate an in-flight startForegroundMonitoring stream
                        val liveOut = activeStreams[targetKey]
                        val liveSock = activeSockets[targetKey]
                        if (liveOut != null && liveSock?.isConnected == true) {
                            return@withLock
                        }
                        _isFetching.value = true
                        try {
                            performBatteryFetch(
                                context = appContext,
                                preferredAddress = targetOnlyAddress,
                                targetOnlyAddress = targetOnlyAddress,
                                keepAliveInForeground = true
                            )
                        } finally {
                            fetchingAddresses.remove(targetKey)
                            _isFetching.value = false
                            setDeviceFetchingUi(targetKey, false)
                        }
                    }
                }
            }
            return
        }

        if (_isFetching.value && monitorJob?.isActive == true) return
        monitorJob?.cancel()
        monitorJob = scope.launch {
            fetchMutex.withLock {
                _isFetching.value = true
                try {
                    performBatteryFetch(
                        context = appContext,
                        preferredAddress = preferredAddress,
                        targetOnlyAddress = targetOnlyAddress,
                        keepAliveInForeground = isForegroundActive
                    )
                } finally {
                    fetchingAddresses.clear()
                    _isFetching.value = false
                    synchronized(snapshotLock) {
                        _telemetry.value = _telemetry.value.copy(isFetching = false)
                        _connectedDevices.value = _connectedDevices.value.map { it.copy(isFetching = false) }
                    }
                }
            }
        }
    }

    fun clearAncError(address: String) {
        val key = normAddr(address)
        if (key.isBlank()) return
        ancErrors.remove(key)
        synchronized(snapshotLock) {
            _connectedDevices.value = _connectedDevices.value.map { item ->
                if (item.address.equals(address, ignoreCase = true)) item.copy(ancError = null) else item
            }
            if (_telemetry.value.address.equals(address, ignoreCase = true)) {
                _telemetry.value = _telemetry.value.copy(ancError = null)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun setAncMode(context: Context, targetAddress: String, mode: AncMode) {
        if (targetAddress.isBlank()) return
        val key = normAddr(targetAddress)
        if (ancUpdatingAddresses.contains(key)) return

        val appContext = context.applicationContext
        appContextRef = appContext
        val previousMode = deviceAncModes[key]
            ?: _connectedDevices.value.firstOrNull { it.address.equals(targetAddress, ignoreCase = true) }?.ancMode
            ?: AncMode.OFF

        ancUpdatingAddresses.add(key)
        ancErrors.remove(key)
        updateDeviceAncUi(key, previousMode, isUpdating = true, error = null)

        scope.launch {
            ancMutex.withLock {
                val seq = nextExtSeq()
                val seqInt = seq.toInt() and 0xFF
                val qSeq = nextExtSeq()
                val qSeqInt = qSeq.toInt() and 0xFF
                // Verified packet: AA 0A 00 00 04 04 [SEQ] 03 00 01 01 [MODE_BYTE]
                val packet = byteArrayOf(
                    0xAA.toByte(),
                    0x0A,
                    0x00,
                    0x00,
                    0x04,
                    0x04,
                    seq,
                    0x03,
                    0x00,
                    0x01,
                    0x01,
                    (mode.bitmask and 0xFF).toByte()
                )
                val queryAnc = byteArrayOf(
                    0xAA.toByte(), 0x09, 0x00, 0x00, 0x0C, 0x01, qSeq, 0x02, 0x00, 0x01, 0x01
                )

                val pending = PendingCommandAck(
                    key = key,
                    cmdGroup = 0x04,
                    expectedAckCmdId = 0x84,
                    expectedSeq = seqInt,
                    requireReadbackCmdGroup = 0x0C,
                    requireReadbackCmdId = 0x81,
                    expectedReadbackSeq = qSeqInt,
                    requireReadbackSubType = 0x01
                )
                registerPendingAck(pending)

                var sent = false
                var usedTempSocket = false
                var tempConfirmed = false

                val existingOut = activeStreams[key]
                val existingSocket = activeSockets[key]
                if (existingOut != null && existingSocket?.isConnected == true) {
                    val lock = writeLockFor(key)
                    sent = runCatching {
                        lock.withLock {
                            existingOut.write(packet)
                            existingOut.flush()
                        }
                        delay(TX_CMD_GAP_MS)
                        lock.withLock {
                            existingOut.write(queryAnc)
                            existingOut.flush()
                        }
                        Log.d(DEBUG_TAG, "ANC_TX[$key] hex=${packet.toHex()}")
                        true
                    }.getOrDefault(false)
                }

                if (!sent) {
                    val bm = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                    val dev = runCatching { bm?.adapter?.getRemoteDevice(key) }.getOrNull()
                    if (dev != null) {
                        val socket = openVendorRfcommSocket(dev, key = key, sessionId = null)?.first
                        if (socket != null) {
                            usedTempSocket = true
                            val devName = runCatching { dev.name }.getOrNull().orEmpty()
                            val tempProgress = LiveExtSyncProgress(isSyncing = false)
                            val readJob = scope.launch {
                                try {
                                    val input = socket.inputStream
                                    val buf = ByteArray(256)
                                    var rxAcc = ByteArray(1024)
                                    var rxLen = 0
                                    while (currentCoroutineContext().isActive &&
                                        socket.isConnected &&
                                        !pending.deferred.isCompleted
                                    ) {
                                        val read = input.read(buf)
                                        if (read <= 0) break
                                        if (rxLen + read > rxAcc.size) {
                                            rxAcc = rxAcc.copyOf(maxOf(rxAcc.size * 2, rxLen + read))
                                        }
                                        System.arraycopy(buf, 0, rxAcc, rxLen, read)
                                        rxLen += read
                                        val completeEnd = findTrailingIncompleteFrameStart(rxAcc, rxLen)
                                        if (completeEnd > 0) {
                                            parseExtendedProtocolFrames(
                                                address = key,
                                                data = rxAcc,
                                                length = completeEnd,
                                                expectedProgress = tempProgress
                                            )
                                            parseQuickBudsBatteryStream(
                                                address = key,
                                                devName = devName,
                                                data = rxAcc,
                                                length = completeEnd,
                                                expectedProgress = tempProgress
                                            )
                                            val rem = rxLen - completeEnd
                                            if (rem > 0) System.arraycopy(rxAcc, completeEnd, rxAcc, 0, rem)
                                            rxLen = rem
                                        }
                                    }
                                } catch (ce: CancellationException) {
                                    throw ce
                                } catch (_: Exception) {
                                }
                            }
                            try {
                                sent = runCatching {
                                    val out = socket.outputStream
                                    out.write(TX_HANDSHAKE)
                                    out.flush()
                                    delay(TX_CMD_GAP_MS)
                                    out.write(packet)
                                    out.flush()
                                    delay(TX_CMD_GAP_MS)
                                    out.write(queryAnc)
                                    out.flush()
                                    Log.d(DEBUG_TAG, "ANC_TX_TEMP[$key] hex=${packet.toHex()}")
                                    true
                                }.getOrDefault(false)

                                if (sent) {
                                    tempConfirmed = withTimeoutOrNull(1200L) { pending.deferred.await() } == true
                                }
                            } finally {
                                readJob.cancel()
                                runCatching { socket.close() }
                            }
                        }
                    }
                }

                val confirmed = when {
                    usedTempSocket -> tempConfirmed
                    sent -> withTimeoutOrNull(2000L) { pending.deferred.await() } == true
                    else -> false
                }
                unregisterPendingAck(pending)
                ancUpdatingAddresses.remove(key)

                if (confirmed) {
                    val confirmedMode = deviceAncModes[key] ?: previousMode
                    ancErrors.remove(key)
                    updateDeviceAncUi(key, confirmedMode, isUpdating = false, error = null)
                } else {
                    deviceAncModes[key] = previousMode
                    val errMsg = "Failed to confirm ANC mode (${mode.label})"
                    ancErrors[key] = errMsg
                    updateDeviceAncUi(key, previousMode, isUpdating = false, error = errMsg)
                }
            }
        }
    }

    private fun updateDeviceAncUi(
        address: String,
        mode: AncMode,
        isUpdating: Boolean = ancUpdatingAddresses.contains(normAddr(address)),
        error: String? = ancErrors[normAddr(address)]
    ) {
        val key = normAddr(address)
        sessionTelemetry[key]?.let { cached ->
            sessionTelemetry[key] = cached.copy(ancMode = mode)
        }
        synchronized(snapshotLock) {
            _connectedDevices.value = _connectedDevices.value.map { item ->
                if (item.address.equals(key, ignoreCase = true)) {
                    item.copy(ancMode = mode, isAncUpdating = isUpdating, ancError = error)
                } else {
                    item
                }
            }
            if (_telemetry.value.address.equals(key, ignoreCase = true)) {
                _telemetry.value = _telemetry.value.copy(
                    ancMode = mode,
                    isAncUpdating = isUpdating,
                    ancError = error
                )
            }
        }
    }

    private fun setDeviceFetchingUi(address: String, fetching: Boolean) {
        val key = normAddr(address)
        synchronized(snapshotLock) {
            _connectedDevices.value = _connectedDevices.value.map { item ->
                if (item.address.equals(key, ignoreCase = true)) {
                    item.copy(
                        isFetching = fetching,
                        connectionNote = if (fetching) "Syncing..." else "Connected"
                    )
                } else {
                    item
                }
            }
            if (_telemetry.value.address.equals(key, ignoreCase = true)) {
                _telemetry.value = _telemetry.value.copy(
                    isFetching = fetching,
                    connectionNote = if (fetching) "Syncing..." else "Connected"
                )
            }
        }
    }

    fun stopForegroundMonitoring(context: Context) {
        isForegroundActive = false
        monitorJob?.cancel()
        monitorJob = null
        activeSessionIds.clear()
        cancelAndTrackAllStreamJobs()
        fetchingAddresses.clear()
        _isFetching.value = false
        closeAllSockets()
        sessionTelemetry.clear()
        deviceAncModes.clear()
        deviceAncSupported.clear()
        lastExtSyncFinishedAtMs.clear()
        persistJobs.values.forEach { it.cancel() }
        persistJobs.clear()
        failAllPendingAcks()
        resetAllLiveExtSync()
        FastPairBatteryRepository.clear()
        synchronized(snapshotLock) {
            _connectedDevices.value = emptyList()
            _telemetry.value = LiveBudsTelemetry()
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun performBatteryFetch(
        context: Context,
        preferredAddress: String?,
        targetOnlyAddress: String?,
        keepAliveInForeground: Boolean
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT)
            != PackageManager.PERMISSION_GRANTED
        ) {
            synchronized(snapshotLock) {
                _connectedDevices.value = emptyList()
                _telemetry.value = LiveBudsTelemetry()
            }
            return
        }

        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = bm?.adapter
        if (adapter == null || !adapter.isEnabled) {
            activeSessionIds.clear()
            cancelAndTrackAllStreamJobs()
            closeAllSockets()
            sessionTelemetry.clear()
            deviceAncModes.clear()
            deviceAncSupported.clear()
            lastExtSyncFinishedAtMs.clear()
            failAllPendingAcks()
            resetAllLiveExtSync()
            synchronized(snapshotLock) {
                _connectedDevices.value = emptyList()
                _telemetry.value = LiveBudsTelemetry()
            }
            return
        }

        val connectedBonded = runCatching { adapter.bondedDevices }
            .getOrNull()
            .orEmpty()
            .filter { isDeviceConnected(it) }

        if (connectedBonded.isEmpty()) {
            activeSessionIds.clear()
            cancelAndTrackAllStreamJobs()
            closeAllSockets()
            sessionTelemetry.clear()
            deviceAncModes.clear()
            deviceAncSupported.clear()
            lastExtSyncFinishedAtMs.clear()
            failAllPendingAcks()
            resetAllLiveExtSync()
            synchronized(snapshotLock) {
                _connectedDevices.value = emptyList()
                _telemetry.value = LiveBudsTelemetry()
            }
            return
        }

        val activeNormAddresses = connectedBonded.map { normAddr(it.address) }.toSet()
        sessionTelemetry.keys.retainAll(activeNormAddresses)
        deviceAncModes.keys.retainAll(activeNormAddresses)
        deviceAncSupported.keys.retainAll(activeNormAddresses)
        lastExtSyncFinishedAtMs.keys.retainAll(activeNormAddresses)
        val staleSessionKeys = activeSessionIds.keys.filter { it !in activeNormAddresses }
        staleSessionKeys.forEach { staleKey ->
            activeSessionIds.remove(staleKey)
            streamJobs.remove(staleKey)?.let { cancelAndTrackStreamJob(staleKey, it) }
            failAllPendingAcks(staleKey)
            closeSocketFor(staleKey)
        }
        val staleExtKeys = synchronized(extStateLock) {
            extendedDeviceStates.keys.filter { it !in activeNormAddresses }
        }
        staleExtKeys.forEach { resetLiveExtSync(it) }

        val now = System.currentTimeMillis()
        sessionTelemetry.entries.removeIf { now - it.value.updatedAtMs > CACHE_TTL_MS }

        val targetDevices = if (!targetOnlyAddress.isNullOrBlank()) {
            val targetKey = normAddr(targetOnlyAddress)
            connectedBonded.filter { normAddr(it.address) == targetKey }
        } else {
            connectedBonded
        }

        // Pre-warm prefs cache off main thread before sockets open
        extPrefs(context)

        val classifiedTargets = targetDevices.map { dev ->
            val key = normAddr(dev.address)
            val devName = runCatching { dev.name }.getOrNull().orEmpty()
            val type = AudioDeviceClassifier.classify(dev, devName, hasSeparateBudsData = false)
            Triple(dev, key, Pair(devName, type))
        }

        targetDevices.forEach { fetchingAddresses.add(normAddr(it.address)) }
        if (keepAliveInForeground) {
            // Clear prior-session ANC state before the initial snapshot so stale ANC UI cannot flash on reopen
            classifiedTargets.forEach { (_, key, info) ->
                if (info.second == AudioDeviceType.TWS_EARBUDS) {
                    clearAncStateFor(key)
                    lastExtSyncFinishedAtMs.remove(key)
                }
            }
        }
        publishSnapshot(connectedBonded, preferredAddress)

        if (keepAliveInForeground) {
            val startupSignals = ArrayList<CompletableDeferred<Unit>>(classifiedTargets.size)
            for ((dev, key, info) in classifiedTargets) {
                val (devName, type) = info
                if (type == AudioDeviceType.TWS_EARBUDS) {
                    val sessionId = sessionSeq.incrementAndGet()
                    activeSessionIds[key] = sessionId

                    // Stop and unblock any previous reader (including one from a rapid stop->start)
                    // with a bounded join so fetchMutex can never deadlock on a stuck OEM socket.
                    val previousJob = streamJobs.remove(key) ?: exitingStreamJobs[key]
                    previousJob?.cancel()
                    failAllPendingAcks(key)
                    closeSocketFor(key)
                    if (previousJob != null) {
                        withTimeoutOrNull(PREVIOUS_JOB_JOIN_CAP_MS) { previousJob.join() }
                        exitingStreamJobs.remove(key, previousJob)
                    }

                    val signal = CompletableDeferred<Unit>()
                    startupSignals.add(signal)
                    val job = scope.launch {
                        streamDeviceInForeground(
                            device = dev,
                            key = key,
                            sessionId = sessionId,
                            cachedDevName = devName,
                            allConnected = connectedBonded,
                            preferredAddress = preferredAddress,
                            startupReady = signal
                        )
                    }
                    streamJobs[key] = job
                } else {
                    fetchingAddresses.remove(key)
                }
            }

            if (startupSignals.isNotEmpty()) {
                withTimeoutOrNull(STARTUP_WAIT_CAP_MS) {
                    startupSignals.forEach { it.await() }
                }
            }
            val clearedAny = targetDevices.fold(false) { acc, dev ->
                fetchingAddresses.remove(normAddr(dev.address)) || acc
            }
            if (clearedAny) {
                publishSnapshot(connectedBonded, preferredAddress)
            }
        } else {
            val jobs = targetDevices.map { dev ->
                scope.launch {
                    queryDeviceOnceForPopup(dev, connectedBonded, preferredAddress)
                }
            }
            jobs.forEach { it.join() }
            targetDevices.forEach { fetchingAddresses.remove(normAddr(it.address)) }
            publishSnapshot(connectedBonded, preferredAddress)
        }
    }

    @SuppressLint("MissingPermission")
    private fun publishSnapshot(
        devices: List<BluetoothDevice>,
        preferredAddress: String?
    ) {
        synchronized(snapshotLock) {
            if (devices.isEmpty()) {
                _connectedDevices.value = emptyList()
                _telemetry.value = LiveBudsTelemetry()
                return
            }

            val now = System.currentTimeMillis()
            val list = devices.map { dev ->
                val addr = dev.address
                val key = normAddr(addr)
                val devName = runCatching { dev.name }.getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: "Bluetooth Audio"

                val rfcomm = sessionTelemetry[key]?.takeIf { now - it.updatedAtMs <= CACHE_TTL_MS }
                val fastPair = FastPairBatteryRepository.resolveReadings(dev, devName)
                val metaLeft = readIntMetadata(dev, METADATA_UNTETHERED_LEFT_BATTERY)
                val metaRight = readIntMetadata(dev, METADATA_UNTETHERED_RIGHT_BATTERY)
                val metaCase = readIntMetadata(dev, METADATA_UNTETHERED_CASE_BATTERY)
                val metaLeftCharging = readBoolMetadata(dev, METADATA_UNTETHERED_LEFT_CHARGING)
                val metaRightCharging = readBoolMetadata(dev, METADATA_UNTETHERED_RIGHT_CHARGING)
                val metaCaseCharging = readBoolMetadata(dev, METADATA_UNTETHERED_CASE_CHARGING)
                val hfpPct = readHfpBatteryLevel(dev)

                val hasSeparateBuds = (rfcomm?.leftPercent != null || rfcomm?.rightPercent != null || rfcomm?.casePercent != null) ||
                        (fastPair?.left != null || fastPair?.right != null || fastPair?.case != null) ||
                        (metaLeft != null || metaRight != null || metaCase != null)

                val deviceType = AudioDeviceClassifier.classify(
                    device = dev,
                    deviceName = devName,
                    hasSeparateBudsData = hasSeparateBuds
                )

                val left = when {
                    deviceType != AudioDeviceType.TWS_EARBUDS -> null
                    rfcomm != null -> rfcomm.leftPercent
                    (fastPair?.left != null || metaLeft != null) -> fastPair?.left ?: metaLeft
                    else -> hfpPct
                }
                val right = when {
                    deviceType != AudioDeviceType.TWS_EARBUDS -> null
                    rfcomm != null -> rfcomm.rightPercent
                    (fastPair?.right != null || metaRight != null) -> fastPair?.right ?: metaRight
                    else -> hfpPct
                }
                val casePct = if (deviceType == AudioDeviceType.TWS_EARBUDS) {
                    if (rfcomm != null) rfcomm.casePercent else (fastPair?.case ?: metaCase)
                } else {
                    null
                }
                val unified = hfpPct ?: left ?: right

                val isCharging = (rfcomm?.caseCharging == true) ||
                        (fastPair?.isCharging == true) ||
                        metaCaseCharging
                val leftInCase = (deviceType == AudioDeviceType.TWS_EARBUDS) &&
                        ((rfcomm?.leftInCase == true) || (metaLeftCharging && casePct != null))
                val rightInCase = (deviceType == AudioDeviceType.TWS_EARBUDS) &&
                        ((rfcomm?.rightInCase == true) || (metaRightCharging && casePct != null))

                val isItemFetching = fetchingAddresses.contains(key)
                val ancSupported = (deviceType == AudioDeviceType.TWS_EARBUDS) &&
                        (deviceAncSupported[key] == true)
                val currentAnc = deviceAncModes[key] ?: rfcomm?.ancMode ?: AncMode.OFF

                LiveBudsTelemetry(
                    address = addr,
                    isConnected = true,
                    isFetching = isItemFetching,
                    deviceName = devName,
                    deviceType = deviceType,
                    unifiedPercent = unified,
                    leftPercent = left,
                    rightPercent = right,
                    casePercent = casePct,
                    leftInCase = leftInCase,
                    rightInCase = rightInCase,
                    caseCharging = isCharging,
                    isRinging = _telemetry.value.isRinging && (ringingAddress == null || ringingAddress.equals(addr, ignoreCase = true)),
                    supportsAnc = ancSupported,
                    ancMode = currentAnc,
                    isAncUpdating = ancUpdatingAddresses.contains(key),
                    ancError = ancErrors[key],
                    connectionNote = if (isItemFetching) "Syncing..." else "Connected",
                    updatedAtMs = rfcomm?.updatedAtMs
                        ?: if (unified != null || left != null || right != null || casePct != null) now else 0L
                )
            }

            _connectedDevices.value = list
            val primary = list.firstOrNull {
                !preferredAddress.isNullOrBlank() && it.address.equals(preferredAddress, ignoreCase = true)
            } ?: list.first()
            _telemetry.value = primary
        }
    }

    private fun flushStartupBurst(
        key: String,
        sessionId: Long,
        progress: LiveExtSyncProgress,
        allConnected: List<BluetoothDevice>,
        preferredAddress: String?,
        startupReady: CompletableDeferred<Unit>,
        burstSettled: CompletableDeferred<Unit>
    ) {
        if (!progress.burstPending.compareAndSet(true, false)) {
            return
        }

        if (!isSessionCurrent(key, sessionId) || liveExtSyncProgress[key] !== progress) {
            startupReady.complete(Unit)
            burstSettled.complete(Unit)
            progress.recoverySettled.complete(Unit)
            return
        }

        val markSyncedNow = progress.isCoreBurstComplete()
        val shouldKeepSyncing = !markSyncedNow

        if (markSyncedNow) {
            progress.isSyncing = false
            progress.isSettled = true
            lastExtSyncFinishedAtMs[key] = SystemClock.elapsedRealtime()
            val now = System.currentTimeMillis()
            synchronized(extStateLock) {
                val prev = extendedDeviceStates[key] ?: BudsExtendedState(address = key)
                extendedDeviceStates[key] = prev.copy(
                    address = key,
                    isSyncing = false,
                    isSynced = true,
                    lastSyncedAtMs = now
                )
            }
            emitExtendedStatesSnapshot()
            persistExtendedStateNowAsync(appContextRef, key)
            progress.recoverySettled.complete(Unit)
        } else {
            // Flush whatever arrived so the UI stays snappy while keeping isSyncing=true
            // and holding recoverySettled until BURST_RETRY_2 / finalization completes.
            progress.isSyncing = shouldKeepSyncing
            synchronized(extStateLock) {
                val prev = extendedDeviceStates[key] ?: BudsExtendedState(address = key)
                extendedDeviceStates[key] = prev.copy(
                    address = key,
                    isSyncing = shouldKeepSyncing
                )
            }
            emitExtendedStatesSnapshot()
            if (progress.hasAnyExtendedReply()) {
                schedulePersistExtendedState(appContextRef, key)
            }
        }

        fetchingAddresses.remove(key)
        if (isSessionCurrent(key, sessionId)) {
            publishSnapshot(allConnected, preferredAddress)
        }
        startupReady.complete(Unit)
        burstSettled.complete(Unit)
    }

    private fun finalizeExtSyncAfterCap(
        key: String,
        sessionId: Long,
        progress: LiveExtSyncProgress
    ) {
        if (!isSessionCurrent(key, sessionId) || liveExtSyncProgress[key] !== progress) {
            progress.recoverySettled.complete(Unit)
            return
        }
        if (!progress.isSyncing) {
            progress.isSettled = true
            progress.recoverySettled.complete(Unit)
            return
        }
        progress.isSyncing = false
        progress.isSettled = true
        lastExtSyncFinishedAtMs[key] = SystemClock.elapsedRealtime()
        // Allow partial-feature buds (e.g., Oppo Enco omitting gestures/EQ) to unlock supported controls,
        // while battery-only or silent responses strictly stay isSynced = false.
        if (progress.isCoreBurstComplete() || progress.hasUsableExtendedReply()) {
            updateExtendedState(appContextRef, key) {
                it.copy(
                    isSyncing = false,
                    isSynced = true,
                    lastSyncedAtMs = System.currentTimeMillis()
                )
            }
        } else {
            updateExtendedState(appContextRef, key, persistNow = false) {
                it.copy(isSyncing = false, isSynced = false)
            }
        }
        progress.recoverySettled.complete(Unit)
    }

    @SuppressLint("MissingPermission")
    private suspend fun streamDeviceInForeground(
        device: BluetoothDevice,
        key: String,
        sessionId: Long,
        cachedDevName: String,
        allConnected: List<BluetoothDevice>,
        preferredAddress: String?,
        startupReady: CompletableDeferred<Unit>
    ) {
        val devName = cachedDevName
        val progress = startLiveExtSync(
            key = key,
            enableStartupBurst = true,
            resetAncCapability = true
        )
        val burstSettled = CompletableDeferred<Unit>()

        val opened = openVendorRfcommSocket(device, key = key, sessionId = sessionId) ?: run {
            if (activeSessionIds[key] == sessionId) {
                progress.isSettled = true
                lastExtSyncFinishedAtMs[key] = SystemClock.elapsedRealtime()
                finishLiveExtSyncOnFailure(key, progress)
                activeSessionIds.remove(key, sessionId)
                fetchingAddresses.remove(key)
                if (isForegroundActive) {
                    publishSnapshot(allConnected, preferredAddress)
                }
            }
            liveExtSyncProgress.remove(key, progress)
            startupReady.complete(Unit)
            burstSettled.complete(Unit)
            progress.recoverySettled.complete(Unit)
            return
        }

        val socket = opened.first
        val connectedMode = opened.second
        if (!isSessionCurrent(key, sessionId)) {
            runCatching { socket.close() }
            liveExtSyncProgress.remove(key, progress)
            startupReady.complete(Unit)
            burstSettled.complete(Unit)
            progress.recoverySettled.complete(Unit)
            return
        }

        activeSockets[key] = socket

        var outRef: OutputStream? = null
        var writerJob: Job? = null
        var burstTimerJob: Job? = null
        try {
            val out = socket.outputStream
            val input: InputStream = socket.inputStream
            outRef = out
            activeStreams[key] = out

            // Launch single-shot finite writer while blocking reader runs immediately below
            writerJob = scope.launch {
                val lock = writeLockFor(key)

                // Phase 1: Send handshake first and await 0x0081 so the earbud protocol handler
                // is fully initialized before receiving the extended query wave.
                val hsWrote = lock.withLock {
                    runCatching {
                        out.write(TX_HANDSHAKE)
                        out.flush()
                        true
                    }.getOrDefault(false)
                }
                if (!hsWrote || !isSessionCurrent(key, sessionId) || !socket.isConnected) {
                    progress.recoverySettled.complete(Unit)
                    return@launch
                }

                withTimeoutOrNull(HANDSHAKE_WAIT_MS) {
                    progress.handshakeAck.await()
                }
                if (!isSessionCurrent(key, sessionId) || !socket.isConnected) {
                    progress.recoverySettled.complete(Unit)
                    return@launch
                }

                // Phase 2: Send all remaining core queries once with safe pacing
                val coreWave = buildList {
                    if (!progress.hasHandshakeMask) add(TX_HANDSHAKE)
                    add(TX_QUERY_CMDS)
                    add(TX_REGISTER_NOTIF)
                    add(TX_QUERY_BATTERY)
                    add(TX_QUERY_ANC)
                    addAll(buildCoreExtendedQueryPackets())
                }

                for ((idx, pkt) in coreWave.withIndex()) {
                    if (!currentCoroutineContext().isActive || !isSessionCurrent(key, sessionId) || !socket.isConnected) {
                        progress.recoverySettled.complete(Unit)
                        return@launch
                    }
                    val wrote = lock.withLock {
                        runCatching {
                            out.write(pkt)
                            out.flush()
                            true
                        }.getOrDefault(false)
                    }
                    if (!wrote) {
                        progress.recoverySettled.complete(Unit)
                        return@launch
                    }
                    if (idx < coreWave.lastIndex) delay(TX_CORE_GAP_MS)
                }

                markExtQueriesSent(key, progress)

                // Launch bounded monotonic recovery timer only if the burst hasn't already completed
                if (progress.isSyncing) {
                    val burstStartMs = SystemClock.elapsedRealtime()
                    burstTimerJob = scope.launch {
                        try {
                            // Stage 1: Targeted retry for any missing core packets (+220 ms)
                            val wait1 = (burstStartMs + BURST_RETRY_1_AFTER_MS - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                            if (wait1 > 0L) delay(wait1)
                            if (!currentCoroutineContext().isActive || !isSessionCurrent(key, sessionId) || !socket.isConnected) {
                                return@launch
                            }
                            if (progress.isSyncing && !progress.isCoreBurstComplete() && progress.retry1Sent.compareAndSet(false, true)) {
                                val retry1 = if (!progress.hasHandshakeMask && !progress.hasAnyLiveReply()) {
                                    listOf(TX_HANDSHAKE, TX_QUERY_BATTERY, TX_QUERY_ANC)
                                } else {
                                    buildMissingCorePackets(progress)
                                }
                                if (retry1.isNotEmpty()) {
                                    Log.d(DEBUG_TAG, "BURST_RETRY_1[$devName] count=${retry1.size}")
                                    for ((rIdx, rPkt) in retry1.withIndex()) {
                                        if (!currentCoroutineContext().isActive || !isSessionCurrent(key, sessionId) || !progress.isSyncing || progress.isCoreBurstComplete()) break
                                        lock.withLock {
                                            runCatching {
                                                out.write(rPkt)
                                                out.flush()
                                            }
                                        }
                                        if (rIdx < retry1.lastIndex) delay(TX_RETRY_GAP_MS)
                                    }
                                }
                            }

                            // Stage 2: UI flush (+480 ms) so app never stalls; recoverySettled stays open if incomplete
                            val waitFlush = (burstStartMs + BURST_UI_FLUSH_MS - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                            if (waitFlush > 0L) delay(waitFlush)
                            if (!currentCoroutineContext().isActive || !isSessionCurrent(key, sessionId)) return@launch
                            flushStartupBurst(
                                key = key,
                                sessionId = sessionId,
                                progress = progress,
                                allConnected = allConnected,
                                preferredAddress = preferredAddress,
                                startupReady = startupReady,
                                burstSettled = burstSettled
                            )
                            if (!progress.isSyncing) return@launch

                            // Stage 3: Second & final targeted recovery retry (+700 ms) for slow wakes
                            val wait2 = (burstStartMs + BURST_RETRY_2_AFTER_MS - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                            if (wait2 > 0L) delay(wait2)
                            if (!currentCoroutineContext().isActive || !isSessionCurrent(key, sessionId) || !socket.isConnected) {
                                return@launch
                            }
                            if (progress.isSyncing && !progress.isCoreBurstComplete() &&
                                (progress.hasAnyLiveReply() || progress.hasHandshakeMask) &&
                                progress.retry2Sent.compareAndSet(false, true)
                            ) {
                                val retry2 = buildMissingCorePackets(progress)
                                if (retry2.isNotEmpty()) {
                                    Log.d(DEBUG_TAG, "BURST_RETRY_2[$devName] count=${retry2.size}")
                                    for ((rIdx, rPkt) in retry2.withIndex()) {
                                        if (!currentCoroutineContext().isActive || !isSessionCurrent(key, sessionId) || !progress.isSyncing || progress.isCoreBurstComplete()) break
                                        lock.withLock {
                                            runCatching {
                                                out.write(rPkt)
                                                out.flush()
                                            }
                                        }
                                        if (rIdx < retry2.lastIndex) delay(TX_RETRY_GAP_MS)
                                    }
                                }
                            }
                            if (!progress.isSyncing) return@launch

                            // Stage 4: Final hard cap (+1,150 ms) so optional unsupported features stop syncing cleanly
                            val waitFinal = (burstStartMs + BURST_FINAL_SYNC_CAP_MS - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                            if (waitFinal > 0L) delay(waitFinal)
                            finalizeExtSyncAfterCap(key, sessionId, progress)
                        } finally {
                            // Never leave Phase 3 blocked if timer exits early or cancels
                            if (!progress.isSyncing) {
                                progress.recoverySettled.complete(Unit)
                            }
                        }
                    }
                }

                // Phase 3: Send one-shot background info queries ONLY after core recovery actually settles
                progress.recoverySettled.await()
                val backgroundWave = listOf(buildVolumeEnhancerQueryPacket()) + buildDeviceInfoQueryPackets()
                for (pkt in backgroundWave) {
                    if (!currentCoroutineContext().isActive || !isSessionCurrent(key, sessionId) || !socket.isConnected) {
                        break
                    }
                    delay(TX_BG_GAP_MS)
                    val wrote = lock.withLock {
                        runCatching {
                            out.write(pkt)
                            out.flush()
                            true
                        }.getOrDefault(false)
                    }
                    if (!wrote) break
                    if (pkt.size >= 6 &&
                        (pkt[4].toInt() and 0xFF) == 0x10 &&
                        (pkt[5].toInt() and 0xFF) == 0x01
                    ) {
                        Log.d(DEBUG_TAG, "TX_0110[$key] ${pkt.toHex()}")
                    }
                }
            }

            // Passive blocking read: zero TX, wakes in <1ms only when earbuds push bytes
            val readBuf = ByteArray(512)
            var rxAcc = ByteArray(2048)
            var rxLen = 0
            while (currentCoroutineContext().isActive && isSessionCurrent(key, sessionId) && socket.isConnected) {
                val read = input.read(readBuf)
                if (read <= 0) break
                Log.d(DEBUG_TAG, "LIVE_RX[$devName] hex=${readBuf.toHex(read)}")
                if (rxLen + read > rxAcc.size) {
                    rxAcc = rxAcc.copyOf(maxOf(rxAcc.size * 2, rxLen + read))
                }
                System.arraycopy(readBuf, 0, rxAcc, rxLen, read)
                rxLen += read

                val completeEnd = findTrailingIncompleteFrameStart(rxAcc, rxLen)
                if (completeEnd > 0) {
                    val wasBurstActive = progress.burstPending.get()
                    val extOutcome = parseExtendedProtocolFrames(
                        address = key,
                        data = rxAcc,
                        length = completeEnd,
                        deferEmit = wasBurstActive,
                        expectedProgress = progress
                    )
                    val batAncUpdated = parseQuickBudsBatteryStream(
                        address = key,
                        devName = devName,
                        data = rxAcc,
                        length = completeEnd,
                        expectedProgress = progress
                    )

                    // Cache the RFCOMM mode only once the earbuds actually reply on this transport
                    if ((progress.hasHandshakeMask || progress.hasAnyLiveReply()) &&
                        connectedMode != RFCOMM_MODE_INSECURE_SPP &&
                        rfcommModeCache[key] != connectedMode
                    ) {
                        persistRfcommMode(key, connectedMode)
                    }

                    if (wasBurstActive) {
                        if (progress.isCoreBurstComplete()) {
                            burstTimerJob?.cancel()
                            flushStartupBurst(
                                key = key,
                                sessionId = sessionId,
                                progress = progress,
                                allConnected = allConnected,
                                preferredAddress = preferredAddress,
                                startupReady = startupReady,
                                burstSettled = burstSettled
                            )
                        } else if (!progress.burstPending.get()) {
                            // Timer flushed concurrently while this chunk was parsing; emit immediately
                            if (extOutcome.stateChanged) emitExtendedStatesSnapshot()
                            maybeCompleteLiveExtSync(key, progress)
                            if (batAncUpdated || extOutcome.ancChanged) {
                                publishSnapshot(allConnected, preferredAddress)
                            }
                        }
                    } else {
                        maybeCompleteLiveExtSync(key, progress)
                        if (batAncUpdated || extOutcome.ancChanged) {
                            publishSnapshot(allConnected, preferredAddress)
                        }
                    }

                    val remaining = rxLen - completeEnd
                    if (remaining > 0) {
                        System.arraycopy(rxAcc, completeEnd, rxAcc, 0, remaining)
                    }
                    rxLen = remaining
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Exception) {
            Log.d(DEBUG_TAG, "LIVE_RFCOMM_END[$devName]: ${err.message}")
        } finally {
            writerJob?.cancel()
            burstTimerJob?.cancel()
            if (activeSessionIds[key] == sessionId) {
                failAllPendingAcks(key)
                progress.burstPending.set(false)
                if (progress.isSyncing) {
                    progress.isSyncing = false
                    progress.isSettled = true
                    lastExtSyncFinishedAtMs[key] = SystemClock.elapsedRealtime()
                    val complete = progress.isCoreBurstComplete() || progress.hasUsableExtendedReply()
                    updateExtendedState(appContextRef, key, persistNow = complete) {
                        if (complete) {
                            it.copy(
                                isSyncing = false,
                                isSynced = true,
                                lastSyncedAtMs = System.currentTimeMillis()
                            )
                        } else {
                            it.copy(isSyncing = false, isSynced = false)
                        }
                    }
                }
                activeSessionIds.remove(key, sessionId)
                fetchingAddresses.remove(key)
                if (isForegroundActive) {
                    publishSnapshot(allConnected, preferredAddress)
                }
            }
            liveExtSyncProgress.remove(key, progress)
            startupReady.complete(Unit)
            burstSettled.complete(Unit)
            progress.recoverySettled.complete(Unit)
            if (outRef != null) activeStreams.remove(key, outRef)
            activeSockets.remove(key, socket)
            runCatching { outRef?.close() }
            runCatching { socket.close() }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun queryDeviceOnceForPopup(
        device: BluetoothDevice,
        allConnected: List<BluetoothDevice>,
        preferredAddress: String?
    ) {
        val key = normAddr(device.address)
        val devName = runCatching { device.name }.getOrNull().orEmpty()

        // Reuse an active foreground socket under writeLockFor(key) rather than clobbering its maps
        val liveOut = activeStreams[key]
        val liveSock = activeSockets[key]
        if (isForegroundActive && liveOut != null && liveSock?.isConnected == true) {
            val beforeTs = sessionTelemetry[key]?.updatedAtMs ?: 0L
            val lock = writeLockFor(key)
            runCatching {
                lock.withLock {
                    liveOut.write(TX_QUERY_BATTERY)
                    liveOut.flush()
                }
                delay(TX_POPUP_GAP_MS)
                lock.withLock {
                    liveOut.write(TX_QUERY_ANC)
                    liveOut.flush()
                }
            }
            val waitEnd = SystemClock.elapsedRealtime() + 450L
            while (SystemClock.elapsedRealtime() < waitEnd) {
                if ((sessionTelemetry[key]?.updatedAtMs ?: 0L) > beforeTs) break
                delay(25L)
            }
            publishSnapshot(allConnected, preferredAddress)
            return
        }

        // Fresh standalone popup socket: keep socket, stream, and progress strictly local
        val socket = openVendorRfcommSocket(device, key = key, sessionId = null)?.first ?: return
        clearAncStateFor(key)
        val doneSignal = CompletableDeferred<Unit>()
        val popupProgress = LiveExtSyncProgress(isSyncing = false)

        val readJob = scope.launch {
            try {
                val input: InputStream = socket.inputStream
                val readBuf = ByteArray(512)
                var rxAcc = ByteArray(1024)
                var rxLen = 0
                while (currentCoroutineContext().isActive && socket.isConnected && !doneSignal.isCompleted) {
                    val read = input.read(readBuf)
                    if (read <= 0) break
                    if (rxLen + read > rxAcc.size) {
                        rxAcc = rxAcc.copyOf(maxOf(rxAcc.size * 2, rxLen + read))
                    }
                    System.arraycopy(readBuf, 0, rxAcc, rxLen, read)
                    rxLen += read
                    val completeEnd = findTrailingIncompleteFrameStart(rxAcc, rxLen)
                    if (completeEnd > 0) {
                        val extOutcome = parseExtendedProtocolFrames(
                            address = key,
                            data = rxAcc,
                            length = completeEnd,
                            expectedProgress = popupProgress
                        )
                        val batAncUpdated = parseQuickBudsBatteryStream(
                            address = key,
                            devName = devName,
                            data = rxAcc,
                            length = completeEnd,
                            expectedProgress = popupProgress
                        )
                        if (batAncUpdated || extOutcome.ancChanged) {
                            publishSnapshot(allConnected, preferredAddress)
                        }
                        val needsAnc = !popupProgress.hasHandshakeMask || popupProgress.handshakeReportsAnc
                        if (popupProgress.hasBattery && (!needsAnc || popupProgress.hasAnc)) {
                            doneSignal.complete(Unit)
                            break
                        }
                        val rem = rxLen - completeEnd
                        if (rem > 0) System.arraycopy(rxAcc, completeEnd, rxAcc, 0, rem)
                        rxLen = rem
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
            }
        }

        try {
            runCatching {
                val out = socket.outputStream
                val sequence = listOf(
                    TX_HANDSHAKE,
                    TX_QUERY_CMDS,
                    TX_REGISTER_NOTIF,
                    TX_QUERY_BATTERY,
                    TX_QUERY_ANC
                )
                for ((idx, pkt) in sequence.withIndex()) {
                    if (!socket.isConnected) break
                    out.write(pkt)
                    out.flush()
                    if (idx < sequence.lastIndex) delay(TX_POPUP_GAP_MS)
                }
                withTimeoutOrNull(1200L) { doneSignal.await() }
            }
        } finally {
            readJob.cancel()
            runCatching { socket.close() }
        }
    }

    private fun parseQuickBudsBatteryStream(
        address: String,
        devName: String,
        data: ByteArray,
        length: Int,
        expectedProgress: LiveExtSyncProgress? = null
    ): Boolean {
        val key = normAddr(address)
        val progress = expectedProgress ?: liveExtSyncProgress[key]
        val now = System.currentTimeMillis()
        val existing = sessionTelemetry[key]?.takeIf { now - it.updatedAtMs <= CACHE_TTL_MS }
            ?: LiveBudsTelemetry(
                address = address,
                isConnected = true,
                deviceName = devName,
                connectionNote = "Connected"
            )
        var left: Int? = existing.leftPercent
        var right: Int? = existing.rightPercent
        var caseBat: Int? = existing.casePercent
        var leftInCase = existing.leftInCase
        var rightInCase = existing.rightInCase
        var caseCharging = existing.caseCharging
        var ancMode = deviceAncModes[key] ?: existing.ancMode
        var updated = false
        var sawBatteryFrame = false

        var i = 0
        while (i <= length - 12) {
            val header = data[i].toInt() and 0xFF
            if (header == 0xAA) {
                val frameLen = data[i + 1].toInt() and 0xFF
                val frameEnd = i + 2 + frameLen
                if (frameLen >= 10 && frameEnd <= length) {
                    val cmdGroup = data[i + 4].toInt() and 0xFF
                    val cmdId = data[i + 5].toInt() and 0xFF
                    val subId = data[i + 6].toInt() and 0xFF
                    val status = data[i + 9].toInt() and 0xFF

                    val isHandshakeMaskReply = (cmdGroup == 0x00 && cmdId == 0x81 && subId == 0x01)
                    val isDirectBatteryReply = (cmdGroup == 0x06 && cmdId == 0x81 && subId == 0xF0)
                    val isBatteryPushNotif = (cmdGroup == 0x04 && cmdId == 0x02 && status == 0x01)
                    // Distinguish active ANC mode reply (itemType 0x01) from Hold Cycle reply (itemType 0x02)
                    val isAncQueryReply = (cmdGroup == 0x0C && cmdId == 0x81 && frameEnd >= i + 13 &&
                            (data[i + 10].toInt() and 0xFF) == 0x01)
                    val isAncPushOrReply =
                        (cmdGroup == 0x04 && cmdId == 0x02 && status == 0x04) ||
                                (cmdGroup == 0x04 && (cmdId == 0x03 || cmdId == 0x81 || cmdId == 0x84)) ||
                                (cmdGroup == 0x0C && cmdId == 0x84)

                    if (isHandshakeMaskReply && status == 0x00 && frameEnd >= i + 12) {
                        val cmdMaskByte1 = data[i + 11].toInt() and 0xFF
                        val supportsAncFlag = (cmdMaskByte1 and 0x10) != 0
                        // Sole owner completing handshakeAck AFTER setting mask flags
                        progress?.let { p ->
                            p.handshakeReportsAnc = supportsAncFlag
                            p.hasHandshakeMask = true
                            p.handshakeAck.complete(Unit)
                        }
                        if (supportsAncFlag) {
                            if (deviceAncSupported.put(key, true) != true) {
                                Log.d(DEBUG_TAG, "ANC_CAPABILITY_CONFIRMED[$devName] via handshake mask")
                                updated = true
                            }
                        }
                    } else if ((isDirectBatteryReply || isBatteryPushNotif) && frameLen >= 13) {
                        sawBatteryFrame = true
                        progress?.hasBattery = true
                        val itemCount = data[i + 10].toInt() and 0xFF
                        var cursor = i + 11
                        var sawLeft = false
                        var sawRight = false

                        repeat(itemCount) {
                            if (cursor + 1 < frameEnd) {
                                val tag = data[cursor].toInt() and 0xFF
                                val raw = data[cursor + 1].toInt() and 0xFF
                                val pct = raw and 0x7F
                                val flag = (raw and 0x80) != 0
                                val isUnavailable = (raw == 0xFF || pct == 0x7F || pct == 0)

                                when (tag) {
                                    0x01 -> {
                                        sawLeft = true
                                        if (isUnavailable) {
                                            if (left != null || leftInCase) {
                                                left = null
                                                leftInCase = false
                                                updated = true
                                            }
                                        } else if (pct in 1..100 && (left != pct || leftInCase != flag)) {
                                            left = pct
                                            leftInCase = flag
                                            updated = true
                                        }
                                    }
                                    0x02 -> {
                                        sawRight = true
                                        if (isUnavailable) {
                                            if (right != null || rightInCase) {
                                                right = null
                                                rightInCase = false
                                                updated = true
                                            }
                                        } else if (pct in 1..100 && (right != pct || rightInCase != flag)) {
                                            right = pct
                                            rightInCase = flag
                                            updated = true
                                        }
                                    }
                                    0x03 -> {
                                        if (isUnavailable) {
                                            if (caseBat != null || caseCharging) {
                                                caseBat = null
                                                caseCharging = false
                                                updated = true
                                            }
                                        } else if (pct in 1..100 && (caseBat != pct || caseCharging != flag)) {
                                            caseBat = pct
                                            caseCharging = flag
                                            updated = true
                                        }
                                    }
                                }
                                cursor += 2
                            }
                        }

                        if (itemCount > 0) {
                            if (!sawLeft && (left != null || leftInCase)) {
                                left = null
                                leftInCase = false
                                updated = true
                            }
                            if (!sawRight && (right != null || rightInCase)) {
                                right = null
                                rightInCase = false
                                updated = true
                            }
                        }
                    } else if (isAncQueryReply && status == 0x00) {
                        val mask = data[i + 12].toInt() and 0xFF
                        AncMode.fromBitmask(mask)?.let { parsedMode ->
                            progress?.hasAnc = true
                            if (deviceAncSupported.put(key, true) != true) {
                                Log.d(DEBUG_TAG, "ANC_CAPABILITY_CONFIRMED[$devName] via 0C 81 type=01")
                                updated = true
                            }
                            if (ancMode != parsedMode) {
                                ancMode = parsedMode
                                deviceAncModes[key] = parsedMode
                                updated = true
                            }
                        }
                    } else if (isAncPushOrReply && frameEnd >= i + 12) {
                        val mask = data[frameEnd - 1].toInt() and 0xFF
                        AncMode.fromBitmask(mask)?.let { parsedMode ->
                            progress?.hasAnc = true
                            if (deviceAncSupported.put(key, true) != true) {
                                updated = true
                            }
                            if (ancMode != parsedMode) {
                                ancMode = parsedMode
                                deviceAncModes[key] = parsedMode
                                updated = true
                            }
                        }
                    }
                    i = frameEnd
                    continue
                }
            }
            i++
        }

        if (updated && (sawBatteryFrame || sessionTelemetry.containsKey(key))) {
            Log.d(DEBUG_TAG, "BATTERY_PARSED[$devName] L=$left R=$right Case=$caseBat ANC=$ancMode")
            sessionTelemetry[key] = existing.copy(
                leftPercent = left,
                rightPercent = right,
                casePercent = caseBat,
                leftInCase = leftInCase,
                rightInCase = rightInCase,
                caseCharging = caseCharging,
                ancMode = ancMode,
                updatedAtMs = now
            )
        } else if (sawBatteryFrame) {
            sessionTelemetry[key]?.let { cached ->
                sessionTelemetry[key] = cached.copy(updatedAtMs = now)
            }
        }
        return updated
    }

    // -------------------------------------------------------------------------
    // Extended T310 / HeyTap Protocol Controls (Additive - Non-Invasive)
    // -------------------------------------------------------------------------

    private fun extPrefs(context: Context?): SharedPreferences? {
        cachedPrefs?.let { return it }
        val ctx = context?.applicationContext ?: appContextRef ?: return null
        return ctx.getSharedPreferences(EXT_PREFS_NAME, Context.MODE_PRIVATE).also {
            cachedPrefs = it
        }
    }

    private fun buildVolumeEnhancerQueryPacket(): ByteArray =
        byteArrayOf(0xAA.toByte(), 0x07, 0x00, 0x00, 0x10, 0x01, nextExtSeq(), 0x00, 0x00)

    // Verified from log (17:03:07 / 17:03:09):
    // Dual OFF -> TX 0x0413 payload 08 00 01; Dual ON -> TX 0x0413 payload 08 00 00
    private fun buildDualConnectionFollowUpPacket(enabled: Boolean): ByteArray =
        byteArrayOf(
            0xAA.toByte(), 0x0A, 0x00, 0x00, 0x13, 0x04, nextExtSeq(), 0x03, 0x00,
            0x08, 0x00, if (enabled) 0x00 else 0x01
        )

    private fun buildCoreExtendedQueryPackets(): List<ByteArray> = listOf(
        byteArrayOf(0xAA.toByte(), 0x07, 0x00, 0x00, 0x03, 0x01, nextExtSeq(), 0x00, 0x00),
        byteArrayOf(
            0xAA.toByte(), 0x11, 0x00, 0x00, 0x0D, 0x01, nextExtSeq(), 0x0A, 0x00,
            0x09, 0x05, 0x06, 0x09, 0x11, 0x1A, 0x1B, 0x1D, 0x26, 0x28
        ),
        byteArrayOf(0xAA.toByte(), 0x07, 0x00, 0x00, 0x0F, 0x01, nextExtSeq(), 0x00, 0x00),
        byteArrayOf(0xAA.toByte(), 0x07, 0x00, 0x00, 0x08, 0x01, nextExtSeq(), 0x00, 0x00),
        // Hold Cycle query verified from log: AA 09 00 00 0C 01 [seq] 02 00 02 01
        byteArrayOf(0xAA.toByte(), 0x09, 0x00, 0x00, 0x0C, 0x01, nextExtSeq(), 0x02, 0x00, 0x02, 0x01)
    )

    private fun buildExtendedQueryPackets(): List<ByteArray> =
        buildCoreExtendedQueryPackets() + listOf(
            // Non-blocking Volume Enhancement GET probe (0x0110 -> 0x8110; not in allMainRepliesReceived)
            buildVolumeEnhancerQueryPacket()
        )

    private fun buildMissingCorePackets(progress: LiveExtSyncProgress): List<ByteArray> {
        val missing = ArrayList<ByteArray>(8)
        val needsAnc = !progress.hasHandshakeMask || progress.handshakeReportsAnc
        if (!progress.hasHandshakeMask) missing.add(TX_HANDSHAKE)
        if (!progress.hasBattery) missing.add(TX_QUERY_BATTERY)
        if (needsAnc && !progress.hasAnc) missing.add(TX_QUERY_ANC)
        if (!progress.hasPid) {
            missing.add(byteArrayOf(0xAA.toByte(), 0x07, 0x00, 0x00, 0x03, 0x01, nextExtSeq(), 0x00, 0x00))
        }
        if (!progress.hasStatus) {
            missing.add(
                byteArrayOf(
                    0xAA.toByte(), 0x11, 0x00, 0x00, 0x0D, 0x01, nextExtSeq(), 0x0A, 0x00,
                    0x09, 0x05, 0x06, 0x09, 0x11, 0x1A, 0x1B, 0x1D, 0x26, 0x28
                )
            )
        }
        if (!progress.hasEq) {
            missing.add(byteArrayOf(0xAA.toByte(), 0x07, 0x00, 0x00, 0x0F, 0x01, nextExtSeq(), 0x00, 0x00))
        }
        if (!progress.hasGestures) {
            missing.add(byteArrayOf(0xAA.toByte(), 0x07, 0x00, 0x00, 0x08, 0x01, nextExtSeq(), 0x00, 0x00))
        }
        if (needsAnc && !progress.hasHoldCycle) {
            missing.add(
                byteArrayOf(0xAA.toByte(), 0x09, 0x00, 0x00, 0x0C, 0x01, nextExtSeq(), 0x02, 0x00, 0x02, 0x01)
            )
        }
        return missing
    }

    private fun buildDeviceInfoQueryPackets(): List<ByteArray> = listOf(
        // 0x0112 Device list (0x8112)
        byteArrayOf(0xAA.toByte(), 0x07, 0x00, 0x00, 0x12, 0x01, nextExtSeq(), 0x00, 0x00),
        // 0x0105 Firmware version (0x8105)
        byteArrayOf(0xAA.toByte(), 0x07, 0x00, 0x00, 0x05, 0x01, nextExtSeq(), 0x00, 0x00),
        // 0x0114 Audio codec code (0x8114)
        byteArrayOf(0xAA.toByte(), 0x07, 0x00, 0x00, 0x14, 0x01, nextExtSeq(), 0x00, 0x00)
    )

    fun loadExtendedState(context: Context, address: String): BudsExtendedState {
        val key = normAddr(address)
        if (key.isBlank()) return BudsExtendedState()
        appContextRef = context.applicationContext

        synchronized(extStateLock) {
            extendedDeviceStates[key]?.let { return it }
        }

        val sp = extPrefs(context) ?: return BudsExtendedState(address = key)
        val prefix = "dev_${key}_"
        if (sp.contains("${prefix}rfcomm_mode")) {
            val savedMode = sp.getInt("${prefix}rfcomm_mode", -1)
            if (savedMode in 0..1) rfcommModeCache[key] = savedMode
        }
        if (!sp.contains("${prefix}has_data")) {
            return BudsExtendedState(address = key)
        }

        val eqId = if (sp.contains("${prefix}eq_preset")) {
            sp.getInt("${prefix}eq_preset", -1).takeIf { it >= 0 }
        } else {
            null
        }
        val dualRaw = if (sp.contains("${prefix}dual_conn")) sp.getInt("${prefix}dual_conn", -1) else -1
        val dualVal = when (dualRaw) {
            1 -> true
            0 -> false
            else -> null
        }
        val codecRaw = if (sp.contains("${prefix}codec_code")) {
            sp.getInt("${prefix}codec_code", -1).takeIf { it >= 0 }
        } else {
            null
        }

        fun readRaw(name: String): Int? =
            if (sp.contains("${prefix}$name")) sp.getInt("${prefix}$name", -1).takeIf { it >= 0 } else null

        val loaded = BudsExtendedState(
            address = key,
            productIdHex = sp.getString("${prefix}pid", "") ?: "",
            isProtocolSupported = sp.getBoolean("${prefix}proto_ok", false),
            supportsLowLatency = sp.getBoolean("${prefix}sup_ll", false),
            supportsVocalEnhancement = sp.getBoolean("${prefix}sup_vocal_enh", false),
            supportsWindNoise = sp.getBoolean("${prefix}sup_wnr", false),
            supports3dAudio = sp.getBoolean("${prefix}sup_3d", false),
            supportsBassBoostFeature = sp.getBoolean("${prefix}sup_bb", false),
            supportsVoiceEnhancer = sp.getBoolean("${prefix}sup_ve", false),
            supportsDualConnection = sp.getBoolean("${prefix}sup_dc", false),
            supportsEq = sp.getBoolean("${prefix}sup_eq", false),
            supportsGestures = sp.getBoolean("${prefix}sup_gest", false),
            supportsHoldCycle = sp.getBoolean("${prefix}sup_hold_cycle", false),
            lowLatencyEnabled = sp.getBoolean("${prefix}low_latency", false),
            vocalEnhancementEnabled = sp.getBoolean("${prefix}vocal_enh", false),
            windNoiseReductionEnabled = sp.getBoolean("${prefix}wnr", false),
            spatial3dAudioEnabled = sp.getBoolean("${prefix}3d_audio", false),
            bassBoostFeatureEnabled = sp.getBoolean("${prefix}bass_boost_feat", false),
            voiceEnhancerEnabled = sp.getBoolean("${prefix}voice_enhancer", false),
            dualConnectionEnabled = dualVal,
            eqPreset = eqId,
            eqPresetLabel = sp.getString("${prefix}eq_label", null)
                ?: eqId?.let { EqualizerPreset.fromId(it)?.label ?: "Preset $it" },
            gestures = EarbudGestureConfig(
                leftDoubleTap = gestureFromName(sp.getString("${prefix}g_ld", null), TouchGestureAction.PLAY_PAUSE),
                leftTripleTap = gestureFromName(sp.getString("${prefix}g_lt", null), TouchGestureAction.VOLUME_DOWN),
                leftLongPress = gestureFromName(sp.getString("${prefix}g_ll", null), TouchGestureAction.ANC_CYCLE),
                rightDoubleTap = gestureFromName(sp.getString("${prefix}g_rd", null), TouchGestureAction.PLAY_PAUSE),
                rightTripleTap = gestureFromName(sp.getString("${prefix}g_rt", null), TouchGestureAction.VOLUME_UP),
                rightLongPress = gestureFromName(sp.getString("${prefix}g_rl", null), TouchGestureAction.ANC_CYCLE),
                leftDoubleTapRaw = readRaw("g_ld_raw"),
                leftTripleTapRaw = readRaw("g_lt_raw"),
                leftLongPressRaw = readRaw("g_ll_raw"),
                rightDoubleTapRaw = readRaw("g_rd_raw"),
                rightTripleTapRaw = readRaw("g_rt_raw"),
                rightLongPressRaw = readRaw("g_rl_raw")
            ),
            holdCycleMask = sp.getInt("${prefix}hold_cycle_mask", HoldCycleMode.DEFAULT_MASK),
            lastAckStatus = sp.getString("${prefix}last_ack", "") ?: "",
            lastSyncedAtMs = sp.getLong("${prefix}last_sync", 0L),
            firmwareVersion = sp.getString("${prefix}fw_ver", "") ?: "",
            audioCodecCode = codecRaw
        )

        synchronized(extStateLock) {
            extendedDeviceStates[key] = loaded
        }
        emitExtendedStatesSnapshot()
        return loaded
    }

    fun extendedStateFor(address: String): BudsExtendedState {
        val key = normAddr(address)
        if (key.isBlank()) return BudsExtendedState()
        synchronized(extStateLock) {
            extendedDeviceStates[key]?.let { return it }
        }
        val ctx = appContextRef
        return if (ctx != null) loadExtendedState(ctx, key) else BudsExtendedState(address = key)
    }

    private fun findTrailingIncompleteFrameStart(data: ByteArray, length: Int): Int {
        var i = 0
        while (i < length) {
            if ((data[i].toInt() and 0xFF) != 0xAA) {
                i++
                continue
            }
            if (i + 1 >= length) return i
            val frameLen = data[i + 1].toInt() and 0xFF
            if (frameLen < 7) {
                i++
                continue
            }
            val frameEnd = i + 2 + frameLen
            if (frameEnd > length) return i
            i = frameEnd
        }
        return length
    }

    private fun startLiveExtSync(
        key: String,
        enableStartupBurst: Boolean = false,
        resetAncCapability: Boolean = true
    ): LiveExtSyncProgress {
        val progress = LiveExtSyncProgress(
            isSyncing = true,
            hasBurstTimer = enableStartupBurst,
            burstPending = AtomicBoolean(enableStartupBurst)
        )
        if (key.isBlank()) return progress
        liveExtSyncProgress[key] = progress
        if (resetAncCapability) {
            // Do not carry a previous session's live ANC capability/mode into a new transport session.
            clearAncStateFor(key)
        }
        val prev = synchronized(extStateLock) { extendedDeviceStates[key] }
            ?: appContextRef?.let { loadExtendedState(it, key) }
            ?: BudsExtendedState(address = key)
        // Preserve verified capabilities & metadata so the UI doesn't flash empty on reopen;
        // reset isProtocolSupported until the live connection confirms it.
        synchronized(extStateLock) {
            extendedDeviceStates[key] = prev.copy(
                address = key,
                isProtocolSupported = false,
                connectedHostDevices = emptyList(),
                isDeviceInfoLoading = false,
                isSyncing = true,
                isSynced = false,
                lastError = null
            )
        }
        emitExtendedStatesSnapshot()
        return progress
    }

    private fun markExtQueriesSent(key: String, expectedProgress: LiveExtSyncProgress? = null) {
        if (key.isBlank()) return
        val progress = expectedProgress
            ?: liveExtSyncProgress.getOrPut(key) { LiveExtSyncProgress(isSyncing = true) }
        progress.queriesSentAtMs = System.currentTimeMillis()
    }

    private fun maybeCompleteLiveExtSync(key: String, expectedProgress: LiveExtSyncProgress? = null) {
        if (key.isBlank()) return
        val progress = liveExtSyncProgress[key] ?: return
        if (expectedProgress != null && progress !== expectedProgress) return
        if (!progress.isSyncing || progress.burstPending.get()) return
        // While a foreground burst timer is active, only finish early on a complete core burst
        // so BURST_RETRY_2 still fires for missing battery, ANC, or product ID frames.
        val done = if (progress.hasBurstTimer) {
            progress.isCoreBurstComplete()
        } else {
            progress.allMainRepliesReceived()
        }
        if (done) {
            progress.isSyncing = false
            progress.isSettled = true
            lastExtSyncFinishedAtMs[key] = SystemClock.elapsedRealtime()
            updateExtendedState(appContextRef, key) {
                it.copy(
                    isSyncing = false,
                    isSynced = true,
                    lastSyncedAtMs = System.currentTimeMillis()
                )
            }
            progress.recoverySettled.complete(Unit)
        }
    }

    private fun finishLiveExtSyncOnFailure(key: String, expectedProgress: LiveExtSyncProgress? = null) {
        if (key.isBlank()) return
        val progress = liveExtSyncProgress[key] ?: return
        if (expectedProgress != null && progress !== expectedProgress) return
        if (progress.isSyncing) {
            progress.isSyncing = false
            progress.burstPending.set(false)
            updateExtendedState(appContextRef, key, persistNow = false) {
                it.copy(isSyncing = false)
            }
        }
        progress.recoverySettled.complete(Unit)
    }

    private fun resetLiveExtSync(address: String) {
        val key = normAddr(address)
        if (key.isBlank()) return
        liveExtSyncProgress.remove(key)?.recoverySettled?.complete(Unit)
        var changed = false
        synchronized(extStateLock) {
            extendedDeviceStates[key]?.let { prev ->
                if (prev.isSyncing || prev.isSynced || prev.isDeviceInfoLoading) {
                    extendedDeviceStates[key] = prev.copy(
                        isSyncing = false,
                        isSynced = false,
                        isDeviceInfoLoading = false
                    )
                    changed = true
                }
            }
        }
        if (changed) emitExtendedStatesSnapshot()
    }

    private fun resetAllLiveExtSync() {
        liveExtSyncProgress.values.forEach { it.recoverySettled.complete(Unit) }
        liveExtSyncProgress.clear()
        var changed = false
        synchronized(extStateLock) {
            extendedDeviceStates.keys.forEach { key ->
                val prev = extendedDeviceStates[key]
                if (prev != null && (prev.isSyncing || prev.isSynced || prev.isDeviceInfoLoading)) {
                    extendedDeviceStates[key] = prev.copy(
                        isSyncing = false,
                        isSynced = false,
                        isDeviceInfoLoading = false
                    )
                    changed = true
                }
            }
        }
        if (changed) emitExtendedStatesSnapshot()
    }

    private fun isWithinAutoRetryCooldown(key: String): Boolean {
        val lastFin = lastExtSyncFinishedAtMs[key] ?: return false
        return (SystemClock.elapsedRealtime() - lastFin) < EXT_AUTO_RETRY_COOLDOWN_MS
    }

    fun syncExtendedFeatures(context: Context, address: String) {
        val key = normAddr(address)
        if (key.isBlank()) return
        appContextRef = context.applicationContext
        val currentState = loadExtendedState(context, key)

        val currentProgress = liveExtSyncProgress[key]
        val hasLiveSocket = activeSockets[key]?.isConnected == true
        if (isForegroundActive && hasLiveSocket) {
            if (currentProgress?.isSyncing == true ||
                fetchingAddresses.contains(key) ||
                currentState.isSynced ||
                (currentProgress?.isSettled == true && isWithinAutoRetryCooldown(key))
            ) {
                return
            }
        } else if (!currentState.isSynced && isWithinAutoRetryCooldown(key)) {
            return
        }

        scope.launch {
            extMutex.withLock {
                val activeProg = liveExtSyncProgress[key]
                val liveSockNow = activeSockets[key]?.isConnected == true
                val latestState = extendedStateFor(key)
                if (activeProg?.isSyncing == true || latestState.isSynced) return@withLock
                if (isWithinAutoRetryCooldown(key)) return@withLock

                val packets = if (liveSockNow && activeProg != null && activeProg.hasAnyLiveReply()) {
                    buildMissingCorePackets(activeProg) + listOf(buildVolumeEnhancerQueryPacket())
                } else {
                    buildExtendedQueryPackets()
                }
                val isTempProgress = !(liveSockNow && activeProg != null)
                val progress = if (liveSockNow && activeProg != null) {
                    activeProg.hasBurstTimer = false
                    activeProg.isSyncing = true
                    updateExtendedState(context, key, persistNow = false) {
                        it.copy(isSyncing = true, lastError = null)
                    }
                    activeProg
                } else {
                    // Preserve cached/current ANC state when only refreshing extended controls over a temp socket
                    startLiveExtSync(key, enableStartupBurst = false, resetAncCapability = false)
                }
                try {
                    markExtQueriesSent(key, progress)
                    val ok = writeExtendedPackets(
                        context = context.applicationContext,
                        address = key,
                        packets = packets,
                        stopWhen = { progress.allMainRepliesReceived() },
                        expectedProgress = progress
                    )
                    if (ok) {
                        val hasLiveStream = activeStreams[key] != null && activeSockets[key]?.isConnected == true
                        if (hasLiveStream) {
                            val waitEnd = SystemClock.elapsedRealtime() + 900L
                            while (SystemClock.elapsedRealtime() < waitEnd) {
                                maybeCompleteLiveExtSync(key, progress)
                                if (!progress.isSyncing) break
                                delay(25L)
                            }
                        } else {
                            maybeCompleteLiveExtSync(key, progress)
                        }
                        if (progress.isSyncing) {
                            progress.isSyncing = false
                            progress.isSettled = true
                            lastExtSyncFinishedAtMs[key] = SystemClock.elapsedRealtime()
                            if (progress.isCoreBurstComplete() || progress.hasUsableExtendedReply()) {
                                updateExtendedState(context, key) {
                                    it.copy(
                                        isSyncing = false,
                                        isSynced = true,
                                        lastSyncedAtMs = System.currentTimeMillis()
                                    )
                                }
                            } else {
                                updateExtendedState(context, key, persistNow = false) {
                                    it.copy(isSyncing = false, isSynced = false)
                                }
                            }
                        }
                    } else {
                        progress.isSettled = true
                        lastExtSyncFinishedAtMs[key] = SystemClock.elapsedRealtime()
                        finishLiveExtSyncOnFailure(key, progress)
                    }
                } finally {
                    if (isTempProgress) {
                        liveExtSyncProgress.remove(key, progress)
                    }
                    progress.recoverySettled.complete(Unit)
                }
            }
        }
    }

    fun clearExtendedError(address: String) {
        val key = normAddr(address)
        if (key.isBlank()) return
        var changed = false
        synchronized(extStateLock) {
            extendedDeviceStates[key]?.let { prev ->
                if (prev.lastError != null) {
                    extendedDeviceStates[key] = prev.copy(lastError = null)
                    changed = true
                }
            }
        }
        if (changed) emitExtendedStatesSnapshot()
    }

    fun setLowLatency(context: Context, address: String, enabled: Boolean) {
        val key = normAddr(address)
        if (key.isBlank()) return
        val cur = extendedStateFor(key)
        if (!cur.isSynced || cur.isSyncing || cur.isUpdating) return
        sendExtendedFeaturePacket(context, key, FEATURE_LOW_LATENCY, enabled, "Low Latency")
    }

    // Vocal Enhancement (Feature ID 0x09 via 0x0403 / 0x010D / 0x810D)
    fun setVocalEnhancement(context: Context, address: String, enabled: Boolean) {
        val key = normAddr(address)
        if (key.isBlank()) return
        val cur = extendedStateFor(key)
        if (!cur.isSynced || cur.isSyncing || cur.isUpdating) return
        sendExtendedFeaturePacket(context, key, FEATURE_VOCAL_ENHANCEMENT, enabled, "Vocal Enhancement")
    }

    fun setWindNoiseReduction(context: Context, address: String, enabled: Boolean) {
        val key = normAddr(address)
        if (key.isBlank()) return
        val cur = extendedStateFor(key)
        if (!cur.isSynced || cur.isSyncing || cur.isUpdating) return
        sendExtendedFeaturePacket(context, key, FEATURE_WIND_NOISE_REDUCTION, enabled, "Wind Noise Reduction")
    }

    fun set3dAudio(context: Context, address: String, enabled: Boolean) {
        val key = normAddr(address)
        if (key.isBlank()) return
        val cur = extendedStateFor(key)
        if (!cur.isSynced || cur.isSyncing || cur.isUpdating) return
        sendExtendedFeaturePacket(context, key, FEATURE_3D_AUDIO, enabled, "3D Audio")
    }

    fun setBassBoostFeature(context: Context, address: String, enabled: Boolean) {
        val key = normAddr(address)
        if (key.isBlank()) return
        val cur = extendedStateFor(key)
        if (!cur.isSynced || cur.isSyncing || cur.isUpdating) return
        sendExtendedFeaturePacket(context, key, FEATURE_BASS_BOOST, enabled, "Bass Boost")
    }

    fun setDualConnection(context: Context, address: String, enabled: Boolean) {
        val key = normAddr(address)
        if (key.isBlank()) return
        val cur = extendedStateFor(key)
        if (!cur.isSynced || cur.isSyncing || cur.isUpdating) return
        sendExtendedFeaturePacket(
            context = context,
            address = key,
            featureId = FEATURE_DUAL_CONNECTION,
            enabled = enabled,
            featureLabel = "Dual-device connection",
            followUpPacket = buildDualConnectionFollowUpPacket(enabled)
        )
    }

    fun refreshDeviceInfo(context: Context, address: String) {
        val key = normAddr(address)
        if (key.isBlank()) return
        appContextRef = context.applicationContext
        val cur = extendedStateFor(key)
        if (cur.isDeviceInfoLoading) return

        updateExtendedState(context, key, persistNow = false) {
            it.copy(isDeviceInfoLoading = true)
        }

        scope.launch {
            extMutex.withLock {
                val packets = listOf(
                    byteArrayOf(0xAA.toByte(), 0x07, 0x00, 0x00, 0x03, 0x01, nextExtSeq(), 0x00, 0x00)
                ) + buildDeviceInfoQueryPackets()
                val sent = writeExtendedPackets(
                    context = context.applicationContext,
                    address = key,
                    packets = packets,
                    stopWhen = { synchronized(extStateLock) { extendedDeviceStates[key]?.isDeviceInfoLoading == false } }
                )
                if (sent) {
                    val waitEnd = SystemClock.elapsedRealtime() + 750L
                    while (SystemClock.elapsedRealtime() < waitEnd) {
                        if (synchronized(extStateLock) { extendedDeviceStates[key]?.isDeviceInfoLoading == false }) break
                        delay(30L)
                    }
                }
                if (synchronized(extStateLock) { extendedDeviceStates[key]?.isDeviceInfoLoading == true }) {
                    updateExtendedState(context, key, persistNow = false) {
                        it.copy(isDeviceInfoLoading = false)
                    }
                }
            }
        }
    }

    private fun parseMacHex(rawMacHex: String): ByteArray? {
        val parts = rawMacHex.trim().split(":").filter { it.isNotBlank() }
        if (parts.size != 6) return null
        val bytes = ByteArray(6)
        for (i in 0 until 6) {
            val v = parts[i].toIntOrNull(16) ?: return null
            if (v !in 0..0xFF) return null
            bytes[i] = v.toByte()
        }
        return bytes
    }

    // Verified from log (17:03:11): TX 0x040B [01, 6B MAC, 02] -> RX 0x840B [00] -> TX 0x0112 -> RX 0x8112
    fun deleteConnectedHostDevice(
        context: Context,
        address: String,
        targetDevice: ConnectedHostDevice
    ) {
        val key = normAddr(address)
        if (key.isBlank()) return
        val cur = extendedStateFor(key)
        if (!cur.isSynced || cur.isSyncing || cur.isUpdating) return
        if (targetDevice.isCurrentDevice) {
            updateExtendedState(context, key, persistNow = false) {
                it.copy(lastError = "Cannot remove this phone from the earbuds")
            }
            return
        }
        val macBytes = parseMacHex(targetDevice.rawMacHex) ?: run {
            updateExtendedState(context, key, persistNow = false) {
                it.copy(lastError = "Invalid device address for ${targetDevice.name}")
            }
            return
        }

        updateExtendedState(context, key, persistNow = false) {
            it.copy(
                isUpdating = true,
                pendingActionLabel = "Removing ${targetDevice.name}...",
                lastError = null
            )
        }

        scope.launch {
            extMutex.withLock {
                val seq = nextExtSeq()
                val seqInt = seq.toInt() and 0xFF
                val qSeq = nextExtSeq()
                val qSeqInt = qSeq.toInt() and 0xFF

                val deleteFrame = byteArrayOf(
                    0xAA.toByte(), 0x0F, 0x00, 0x00, 0x0B, 0x04, seq, 0x08, 0x00,
                    0x01,
                    macBytes[0], macBytes[1], macBytes[2], macBytes[3], macBytes[4], macBytes[5],
                    0x02
                )
                val queryDevicesFrame = byteArrayOf(
                    0xAA.toByte(), 0x07, 0x00, 0x00, 0x12, 0x01, qSeq, 0x00, 0x00
                )
                val pending = PendingCommandAck(
                    key = key,
                    cmdGroup = 0x0B,
                    expectedAckCmdId = 0x84,
                    expectedSeq = seqInt,
                    requireReadbackCmdGroup = 0x12,
                    requireReadbackCmdId = 0x81,
                    expectedReadbackSeq = qSeqInt
                )
                registerPendingAck(pending)
                val sent = writeExtendedPackets(
                    context = context.applicationContext,
                    address = key,
                    packets = listOf(deleteFrame, queryDevicesFrame),
                    stopWhen = { pending.deferred.isCompleted }
                )
                val confirmed = if (sent) {
                    withTimeoutOrNull(2000L) { pending.deferred.await() } == true
                } else {
                    false
                }
                unregisterPendingAck(pending)

                updateExtendedState(context, key) {
                    if (confirmed) {
                        it.copy(
                            isUpdating = false,
                            pendingActionLabel = null,
                            lastError = null,
                            lastAckStatus = "Removed ${targetDevice.name}"
                        )
                    } else {
                        it.copy(
                            isUpdating = false,
                            pendingActionLabel = null,
                            lastError = "Failed to remove ${targetDevice.name}",
                            lastAckStatus = "Device removal failed"
                        )
                    }
                }
            }
        }
    }

    // Volume Enhancer (0x0407); retains existing method name for backward compatibility
    fun setVoiceEnhancer(context: Context, address: String, enabled: Boolean) {
        val key = normAddr(address)
        if (key.isBlank()) return
        val cur = extendedStateFor(key)
        if (!cur.isSynced || cur.isSyncing || cur.isUpdating) return
        updateExtendedState(context, key, persistNow = false) {
            it.copy(isUpdating = true, pendingActionLabel = "Updating Volume Enhancer...", lastError = null)
        }

        scope.launch {
            extMutex.withLock {
                val seq = nextExtSeq()
                val seqInt = seq.toInt() and 0xFF
                val readbackBefore = volumeEnhancerReadbackSeq[key]?.get() ?: 0
                val frame = byteArrayOf(
                    0xAA.toByte(), 0x08, 0x00, 0x00, 0x07, 0x04, seq, 0x01, 0x00,
                    if (enabled) 0x01 else 0x00
                )
                val queryFrame = buildVolumeEnhancerQueryPacket()
                // Keep ACK wait on 0x8407 only until 0x8110 readback is confirmed on T310
                val pending = PendingCommandAck(
                    key = key,
                    cmdGroup = 0x07,
                    expectedAckCmdId = 0x84,
                    expectedSeq = seqInt
                )
                registerPendingAck(pending)
                val sent = writeExtendedPackets(
                    context = context.applicationContext,
                    address = key,
                    packets = listOf(frame, queryFrame),
                    stopWhen = { pending.deferred.isCompleted }
                )
                val confirmed = if (sent) {
                    withTimeoutOrNull(2000L) { pending.deferred.await() } == true
                } else {
                    false
                }
                unregisterPendingAck(pending)

                updateExtendedState(context, key) {
                    if (confirmed) {
                        val gotFreshReadback = (volumeEnhancerReadbackSeq[key]?.get() ?: 0) > readbackBefore
                        val resolvedEnabled = if (gotFreshReadback) it.voiceEnhancerEnabled else enabled
                        it.copy(
                            voiceEnhancerEnabled = resolvedEnabled,
                            isUpdating = false,
                            pendingActionLabel = null,
                            lastError = null,
                            lastAckStatus = "Volume Enhancer: ${if (resolvedEnabled) "ON" else "OFF"}"
                        )
                    } else {
                        it.copy(
                            isUpdating = false,
                            pendingActionLabel = null,
                            lastError = "Failed to confirm Volume Enhancer change",
                            lastAckStatus = "Send failed"
                        )
                    }
                }
            }
        }
    }

    fun setEqPreset(context: Context, address: String, preset: EqualizerPreset) {
        setEqPresetById(context, address, preset.id, preset.label)
    }

    fun setEqPresetById(context: Context, address: String, presetId: Int, label: String? = null) {
        val key = normAddr(address)
        if (key.isBlank()) return
        val cur = extendedStateFor(key)
        if (!cur.isSynced || cur.isSyncing || cur.isUpdating) return
        val safePreset = presetId.coerceIn(0, 3)
        val resolvedLabel = label ?: EqualizerPreset.fromId(safePreset)?.label ?: "Preset $safePreset"
        updateExtendedState(context, key, persistNow = false) {
            it.copy(isUpdating = true, pendingActionLabel = "Applying $resolvedLabel...", lastError = null)
        }

        scope.launch {
            extMutex.withLock {
                val seq = nextExtSeq()
                val seqInt = seq.toInt() and 0xFF
                val qSeq = nextExtSeq()
                val qSeqInt = qSeq.toInt() and 0xFF
                val setFrame = byteArrayOf(
                    0xAA.toByte(), 0x08, 0x00, 0x00, 0x06, 0x04, seq, 0x01, 0x00,
                    (safePreset and 0xFF).toByte()
                )
                val queryEqFrame = byteArrayOf(
                    0xAA.toByte(), 0x07, 0x00, 0x00, 0x0F, 0x01, qSeq, 0x00, 0x00
                )
                val pending = PendingCommandAck(
                    key = key,
                    cmdGroup = 0x06,
                    expectedAckCmdId = 0x84,
                    expectedSeq = seqInt,
                    requireReadbackCmdGroup = 0x0F,
                    requireReadbackCmdId = 0x81,
                    expectedReadbackSeq = qSeqInt
                )
                registerPendingAck(pending)
                val sent = writeExtendedPackets(
                    context = context.applicationContext,
                    address = key,
                    packets = listOf(setFrame, queryEqFrame),
                    stopWhen = { pending.deferred.isCompleted }
                )
                val confirmed = if (sent) {
                    withTimeoutOrNull(2000L) { pending.deferred.await() } == true
                } else {
                    false
                }
                unregisterPendingAck(pending)

                updateExtendedState(context, key) {
                    if (confirmed) {
                        val confirmedLabel = it.eqPresetLabel ?: resolvedLabel
                        it.copy(
                            isUpdating = false,
                            pendingActionLabel = null,
                            lastError = null,
                            lastAckStatus = "EQ: $confirmedLabel"
                        )
                    } else {
                        it.copy(
                            isUpdating = false,
                            pendingActionLabel = null,
                            lastError = "Failed to confirm Equalizer change",
                            lastAckStatus = "EQ update failed"
                        )
                    }
                }
            }
        }
    }

    fun setGestures(context: Context, address: String, gestures: EarbudGestureConfig) {
        val key = normAddr(address)
        if (key.isBlank()) return
        val cur = extendedStateFor(key)
        if (!cur.isSynced || cur.isSyncing || cur.isUpdating) return

        val ancByte = TouchGestureAction.ANC_CYCLE.code
        val switchedHoldToAnc = cur.supportsHoldCycle && (
                (cur.gestures.effectiveCode(true, TouchGestureSlot.LONG_PRESS) != ancByte &&
                        gestures.effectiveCode(true, TouchGestureSlot.LONG_PRESS) == ancByte) ||
                        (cur.gestures.effectiveCode(false, TouchGestureSlot.LONG_PRESS) != ancByte &&
                                gestures.effectiveCode(false, TouchGestureSlot.LONG_PRESS) == ancByte)
                )

        updateExtendedState(context, key, persistNow = false) {
            it.copy(isUpdating = true, pendingActionLabel = "Updating touch gestures...", lastError = null)
        }

        scope.launch {
            extMutex.withLock {
                val seq = nextExtSeq()
                val seqInt = seq.toInt() and 0xFF
                val qSeq = nextExtSeq()
                val qSeqInt = qSeq.toInt() and 0xFF
                // Verified sequence from log: AA 20 00 00 01 04 [seq] 19 00 06 + six 4-byte records
                // Note: 0x8401 ACK payload echoes stale bytes; only the 0x08/0x81 readback is authoritative.
                val setFrame = byteArrayOf(
                    0xAA.toByte(), 0x20, 0x00, 0x00, 0x01, 0x04, seq, 0x19, 0x00, 0x06,
                    0x01, 0x01, 0x02, gestures.effectiveCode(true, TouchGestureSlot.DOUBLE_TAP),
                    0x01, 0x01, 0x03, gestures.effectiveCode(true, TouchGestureSlot.TRIPLE_TAP),
                    0x01, 0x01, 0x04, gestures.effectiveCode(true, TouchGestureSlot.LONG_PRESS),
                    0x02, 0x01, 0x02, gestures.effectiveCode(false, TouchGestureSlot.DOUBLE_TAP),
                    0x02, 0x01, 0x03, gestures.effectiveCode(false, TouchGestureSlot.TRIPLE_TAP),
                    0x02, 0x01, 0x04, gestures.effectiveCode(false, TouchGestureSlot.LONG_PRESS)
                )
                val queryFrame = byteArrayOf(
                    0xAA.toByte(), 0x07, 0x00, 0x00, 0x08, 0x01, qSeq, 0x00, 0x00
                )
                val pending = PendingCommandAck(
                    key = key,
                    cmdGroup = 0x01,
                    expectedAckCmdId = 0x84,
                    expectedSeq = seqInt,
                    requireReadbackCmdGroup = 0x08,
                    requireReadbackCmdId = 0x81,
                    expectedReadbackSeq = qSeqInt
                )
                registerPendingAck(pending)
                val sent = writeExtendedPackets(
                    context = context.applicationContext,
                    address = key,
                    packets = listOf(setFrame, queryFrame),
                    stopWhen = { pending.deferred.isCompleted }
                )
                val confirmed = if (sent) {
                    withTimeoutOrNull(2000L) { pending.deferred.await() } == true
                } else {
                    false
                }
                unregisterPendingAck(pending)

                // Mirror captured behavior (23:12:37): when re-enabling ANC_CYCLE on Touch & Hold,
                // re-apply and verify the current Hold Cycle bitmask.
                if (confirmed && switchedHoldToAnc) {
                    val hcMask = if (HoldCycleMode.fromMask(cur.holdCycleMask).size >= 2) {
                        cur.holdCycleMask and 0xFF
                    } else {
                        HoldCycleMode.DEFAULT_MASK
                    }
                    val hcSeq = nextExtSeq()
                    val hcQSeq = nextExtSeq()
                    val hcSetFrame = byteArrayOf(
                        0xAA.toByte(), 0x0A, 0x00, 0x00, 0x04, 0x04, hcSeq, 0x03, 0x00,
                        0x02, 0x01, hcMask.toByte()
                    )
                    val hcQueryFrame = byteArrayOf(
                        0xAA.toByte(), 0x09, 0x00, 0x00, 0x0C, 0x01, hcQSeq, 0x02, 0x00,
                        0x02, 0x01
                    )
                    val hcPending = PendingCommandAck(
                        key = key,
                        cmdGroup = 0x04,
                        expectedAckCmdId = 0x84,
                        expectedSeq = hcSeq.toInt() and 0xFF,
                        requireReadbackCmdGroup = 0x0C,
                        requireReadbackCmdId = 0x81,
                        expectedReadbackSeq = hcQSeq.toInt() and 0xFF,
                        requireReadbackSubType = 0x02
                    )
                    registerPendingAck(hcPending)
                    val hcSent = writeExtendedPackets(
                        context = context.applicationContext,
                        address = key,
                        packets = listOf(hcSetFrame, hcQueryFrame),
                        stopWhen = { hcPending.deferred.isCompleted }
                    )
                    val hcConfirmed = if (hcSent) {
                        withTimeoutOrNull(2000L) { hcPending.deferred.await() } == true
                    } else {
                        false
                    }
                    unregisterPendingAck(hcPending)
                    if (!hcConfirmed) {
                        Log.d(DEBUG_TAG, "HOLD_CYCLE_RESYNC_WARN[$key] mask=0x%02X".format(hcMask))
                    }
                }

                updateExtendedState(context, key) {
                    if (confirmed) {
                        it.copy(
                            isUpdating = false,
                            pendingActionLabel = null,
                            lastError = null,
                            lastAckStatus = "Gestures confirmed"
                        )
                    } else {
                        it.copy(
                            isUpdating = false,
                            pendingActionLabel = null,
                            lastError = "Failed to confirm gesture update",
                            lastAckStatus = "Gesture update failed"
                        )
                    }
                }
            }
        }
    }

    fun setHoldCycleMask(context: Context, address: String, mask: Int) {
        val key = normAddr(address)
        if (key.isBlank()) return
        val cur = extendedStateFor(key)
        if (!cur.isSynced || cur.isSyncing || cur.isUpdating) return

        val sanitizedMask = mask and 0xFF
        if (HoldCycleMode.fromMask(sanitizedMask).size < 2) {
            updateExtendedState(context, key, persistNow = false) {
                it.copy(lastError = "Select at least 2 noise control modes")
            }
            return
        }

        updateExtendedState(context, key, persistNow = false) {
            it.copy(isUpdating = true, pendingActionLabel = "Updating noise control cycle...", lastError = null)
        }

        scope.launch {
            extMutex.withLock {
                val seq = nextExtSeq()
                val seqInt = seq.toInt() and 0xFF
                val qSeq = nextExtSeq()
                val qSeqInt = qSeq.toInt() and 0xFF
                // Verified sequence from log:
                // TX: AA 0A 00 00 04 04 [seq] 03 00 02 01 [mask]
                // TX: AA 09 00 00 0C 01 [qSeq] 02 00 02 01
                val setFrame = byteArrayOf(
                    0xAA.toByte(), 0x0A, 0x00, 0x00, 0x04, 0x04, seq, 0x03, 0x00,
                    0x02, 0x01, sanitizedMask.toByte()
                )
                val queryFrame = byteArrayOf(
                    0xAA.toByte(), 0x09, 0x00, 0x00, 0x0C, 0x01, qSeq, 0x02, 0x00,
                    0x02, 0x01
                )
                val pending = PendingCommandAck(
                    key = key,
                    cmdGroup = 0x04,
                    expectedAckCmdId = 0x84,
                    expectedSeq = seqInt,
                    requireReadbackCmdGroup = 0x0C,
                    requireReadbackCmdId = 0x81,
                    expectedReadbackSeq = qSeqInt,
                    requireReadbackSubType = 0x02
                )
                registerPendingAck(pending)
                val sent = writeExtendedPackets(
                    context = context.applicationContext,
                    address = key,
                    packets = listOf(setFrame, queryFrame),
                    stopWhen = { pending.deferred.isCompleted }
                )
                val confirmed = if (sent) {
                    withTimeoutOrNull(2000L) { pending.deferred.await() } == true
                } else {
                    false
                }
                unregisterPendingAck(pending)

                updateExtendedState(context, key) {
                    if (confirmed) {
                        it.copy(
                            isUpdating = false,
                            pendingActionLabel = null,
                            lastError = null,
                            lastAckStatus = "Hold cycle: ${HoldCycleMode.formatMask(it.holdCycleMask)}"
                        )
                    } else {
                        it.copy(
                            isUpdating = false,
                            pendingActionLabel = null,
                            lastError = "Failed to confirm noise control cycle",
                            lastAckStatus = "Hold cycle update failed"
                        )
                    }
                }
            }
        }
    }

    private fun sendExtendedFeaturePacket(
        context: Context,
        address: String,
        featureId: Byte,
        enabled: Boolean,
        featureLabel: String,
        followUpPacket: ByteArray? = null
    ) {
        val key = normAddr(address)
        if (key.isBlank()) return
        updateExtendedState(context, key, persistNow = false) {
            it.copy(isUpdating = true, pendingActionLabel = "Updating $featureLabel...", lastError = null)
        }
        scope.launch {
            extMutex.withLock {
                val seq = nextExtSeq()
                val seqInt = seq.toInt() and 0xFF
                val qSeq = nextExtSeq()
                val qSeqInt = qSeq.toInt() and 0xFF
                val frame = byteArrayOf(
                    0xAA.toByte(), 0x09, 0x00, 0x00, 0x03, 0x04, seq, 0x02, 0x00,
                    featureId, if (enabled) 0x01 else 0x00
                )
                val statusQuery = byteArrayOf(
                    0xAA.toByte(), 0x11, 0x00, 0x00, 0x0D, 0x01, qSeq, 0x0A, 0x00,
                    0x09, 0x05, 0x06, 0x09, 0x11, 0x1A, 0x1B, 0x1D, 0x26, 0x28
                )
                val pending = PendingCommandAck(
                    key = key,
                    cmdGroup = 0x03,
                    expectedAckCmdId = 0x84,
                    expectedSeq = seqInt,
                    requireReadbackCmdGroup = 0x0D,
                    requireReadbackCmdId = 0x81,
                    expectedReadbackSeq = qSeqInt
                )
                registerPendingAck(pending)
                val sent = writeExtendedPackets(
                    context = context.applicationContext,
                    address = key,
                    packets = listOf(frame, statusQuery),
                    stopWhen = { pending.deferred.isCompleted }
                )
                val confirmed = if (sent) {
                    withTimeoutOrNull(2000L) { pending.deferred.await() } == true
                } else {
                    false
                }
                unregisterPendingAck(pending)

                if (confirmed && followUpPacket != null) {
                    val followUpSent = writeExtendedPackets(
                        context = context.applicationContext,
                        address = key,
                        packets = listOf(followUpPacket)
                    )
                    Log.d(
                        DEBUG_TAG,
                        "DUAL_FOLLOWUP_TX[$key] sent=$followUpSent hex=${followUpPacket.toHex()}"
                    )
                }

                updateExtendedState(context, key) {
                    if (confirmed) {
                        val actualOn = when (featureId) {
                            FEATURE_LOW_LATENCY -> it.lowLatencyEnabled
                            FEATURE_VOCAL_ENHANCEMENT -> it.vocalEnhancementEnabled
                            FEATURE_DUAL_CONNECTION -> it.dualConnectionEnabled ?: enabled
                            FEATURE_WIND_NOISE_REDUCTION -> it.windNoiseReductionEnabled
                            FEATURE_3D_AUDIO -> it.spatial3dAudioEnabled
                            FEATURE_BASS_BOOST -> it.bassBoostFeatureEnabled
                            else -> enabled
                        }
                        it.copy(
                            isUpdating = false,
                            pendingActionLabel = null,
                            lastError = null,
                            lastAckStatus = "$featureLabel: ${if (actualOn) "ON" else "OFF"}"
                        )
                    } else {
                        it.copy(
                            isUpdating = false,
                            pendingActionLabel = null,
                            lastError = "Failed to confirm $featureLabel change",
                            lastAckStatus = "Update failed"
                        )
                    }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun writeExtendedPackets(
        context: Context,
        address: String,
        packets: List<ByteArray>,
        stopWhen: (() -> Boolean)? = null,
        expectedProgress: LiveExtSyncProgress? = null
    ): Boolean {
        val key = normAddr(address)
        appContextRef = context.applicationContext

        if (packets.isEmpty()) return true

        val existingOut = activeStreams[key]
        val existingSocket = activeSockets[key]
        if (existingOut != null && existingSocket?.isConnected == true) {
            val lock = writeLockFor(key)
            val sentOnLiveStream = runCatching {
                for ((idx, pkt) in packets.withIndex()) {
                    lock.withLock {
                        existingOut.write(pkt)
                        existingOut.flush()
                    }
                    Log.d(DEBUG_TAG, "EXT_TX_LIVE[$key] ${pkt.toHex()}")
                    if (idx < packets.lastIndex) delay(TX_CORE_GAP_MS)
                }
                true
            }.getOrDefault(false)
            if (sentOnLiveStream) {
                return true
            }
        }

        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val dev = runCatching { bm?.adapter?.getRemoteDevice(key) }.getOrNull() ?: return false
        val tempSocket = openVendorRfcommSocket(dev, key = key, sessionId = null)?.first ?: return false

        val tempProgress = expectedProgress ?: LiveExtSyncProgress(isSyncing = false)
        val doneSignal = CompletableDeferred<Unit>()
        val readJob = scope.launch {
            try {
                val input = tempSocket.inputStream
                val buf = ByteArray(256)
                var rxAcc = ByteArray(1024)
                var rxLen = 0
                while (currentCoroutineContext().isActive && tempSocket.isConnected) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    if (rxLen + read > rxAcc.size) {
                        rxAcc = rxAcc.copyOf(maxOf(rxAcc.size * 2, rxLen + read))
                    }
                    System.arraycopy(buf, 0, rxAcc, rxLen, read)
                    rxLen += read
                    val completeEnd = findTrailingIncompleteFrameStart(rxAcc, rxLen)
                    if (completeEnd > 0) {
                        parseExtendedProtocolFrames(
                            address = key,
                            data = rxAcc,
                            length = completeEnd,
                            expectedProgress = tempProgress
                        )
                        val remaining = rxLen - completeEnd
                        if (remaining > 0) {
                            System.arraycopy(rxAcc, completeEnd, rxAcc, 0, remaining)
                        }
                        rxLen = remaining
                        if (stopWhen?.invoke() == true) {
                            doneSignal.complete(Unit)
                            break
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
            }
        }

        return try {
            val out = tempSocket.outputStream
            out.write(TX_HANDSHAKE)
            out.flush()
            delay(TX_CMD_GAP_MS)
            for ((idx, pkt) in packets.withIndex()) {
                out.write(pkt)
                out.flush()
                Log.d(DEBUG_TAG, "EXT_TX_TEMP[$key] ${pkt.toHex()}")
                if (idx < packets.lastIndex) delay(TX_CORE_GAP_MS)
            }
            if (stopWhen?.invoke() != true) {
                withTimeoutOrNull(850L) { doneSignal.await() }
            }
            true
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Exception) {
            Log.d(DEBUG_TAG, "EXT_RFCOMM_ERR[$key]: ${err.message}")
            false
        } finally {
            readJob.cancel()
            runCatching { tempSocket.close() }
        }
    }

    private fun notifyPendingAck(key: String, cmdGroup: Int, cmdId: Int, seq: Int, status: Int) {
        val list = pendingCommandAcks[key] ?: return
        for (pending in list) {
            if (pending.cmdGroup == cmdGroup && pending.expectedAckCmdId == cmdId && pending.expectedSeq == seq) {
                if (status != 0x00) {
                    pending.deferred.complete(false)
                } else {
                    pending.ackOk = true
                    if (pending.readbackReceived) {
                        pending.deferred.complete(true)
                    }
                }
            }
        }
    }

    private fun notifyPendingReadback(
        key: String,
        cmdGroup: Int,
        cmdId: Int,
        seq: Int,
        subType: Int? = null
    ) {
        val list = pendingCommandAcks[key] ?: return
        for (pending in list) {
            val groupMatch = pending.requireReadbackCmdGroup == cmdGroup && pending.requireReadbackCmdId == cmdId
            val seqMatch = pending.expectedReadbackSeq == null || pending.expectedReadbackSeq == seq
            val subMatch = pending.requireReadbackSubType == null || pending.requireReadbackSubType == subType
            if (groupMatch && seqMatch && subMatch) {
                pending.readbackReceived = true
                if (pending.ackOk) {
                    pending.deferred.complete(true)
                }
            }
        }
    }

    private fun parseExtendedProtocolFrames(
        address: String,
        data: ByteArray,
        length: Int,
        deferEmit: Boolean = false,
        expectedProgress: LiveExtSyncProgress? = null
    ): ExtParseOutcome {
        val key = normAddr(address)
        val progress = expectedProgress ?: liveExtSyncProgress[key]
        val ops = ArrayList<(BudsExtendedState) -> BudsExtendedState>(4)
        var shouldPersist = false
        var ancChanged = false

        var i = 0
        val endLimit = minOf(length, data.size)
        while (i + 9 <= endLimit) {
            if ((data[i].toInt() and 0xFF) != 0xAA) {
                i++
                continue
            }
            val frameLen = data[i + 1].toInt() and 0xFF
            val frameEnd = i + 2 + frameLen
            if (frameLen < 7 || frameEnd > endLimit) {
                i++
                continue
            }

            val cmdGroup = data[i + 4].toInt() and 0xFF
            val cmdId = data[i + 5].toInt() and 0xFF
            val seq = data[i + 6].toInt() and 0xFF
            val payloadStart = i + 9

            when {
                // Handshake ACK deferred is completed exclusively by parseQuickBudsBatteryStream()
                // after hasHandshakeMask and handshakeReportsAnc are populated.
                cmdGroup == 0x00 && cmdId == 0x81 && payloadStart < frameEnd &&
                        (data[payloadStart].toInt() and 0xFF) == 0x00 -> {
                    shouldPersist = true
                    ops.add { it.copy(isProtocolSupported = true) }
                }

                cmdGroup == 0x03 && cmdId == 0x81 && payloadStart + 3 < frameEnd -> {
                    val b0 = data[payloadStart + 1].toInt() and 0xFF
                    val b1 = data[payloadStart + 2].toInt() and 0xFF
                    val b2 = data[payloadStart + 3].toInt() and 0xFF
                    val pidHex = "%02X%02X%02X".format(b2, b1, b0)
                    val hasVoiceEnhancer = pidHex in VOICE_ENHANCER_PRODUCT_IDS
                    progress?.hasPid = true
                    shouldPersist = true
                    ops.add { cur ->
                        cur.copy(
                            isProtocolSupported = true,
                            productIdHex = pidHex,
                            supportsVoiceEnhancer = hasVoiceEnhancer || cur.supportsVoiceEnhancer
                        )
                    }
                }

                // 0x8105 Firmware version reply: [00] [count] [ASCII CSV e.g. "1,2,1.1.0.47,2,2,1.1.0.47"]
                cmdGroup == 0x05 && cmdId == 0x81 && frameEnd > payloadStart + 2 -> {
                    val status = data[payloadStart].toInt() and 0xFF
                    if (status == 0x00) {
                        val rawAscii = String(data, payloadStart + 2, frameEnd - (payloadStart + 2), Charsets.UTF_8)
                            .replace("\u0000", "")
                            .trim()
                        val parsedFw = parseFirmwareVersion(rawAscii)
                        if (parsedFw.isNotBlank()) {
                            shouldPersist = true
                            ops.add { cur ->
                                cur.copy(
                                    isProtocolSupported = true,
                                    firmwareVersion = parsedFw
                                )
                            }
                        }
                    }
                }

                // 0x8110 Volume Enhancement readback probe (paired with 0x0407; unconfirmed on T310).
                // Strictly accepts only 2-byte [0x00, 0x00/0x01].
                cmdGroup == 0x10 && cmdId == 0x81 && payloadStart < frameEnd -> {
                    val payloadLen = frameEnd - payloadStart
                    val status = data[payloadStart].toInt() and 0xFF
                    val payloadHex = data.copyOfRange(payloadStart, frameEnd).toHex()
                    Log.d(
                        DEBUG_TAG,
                        "RX_8110[$key] status=0x%02X len=$payloadLen payload=$payloadHex".format(status)
                    )
                    if (status == 0x00 && payloadLen == 2) {
                        val rawState = data[payloadStart + 1].toInt() and 0xFF
                        if (rawState == 0x00 || rawState == 0x01) {
                            val isEnabled = rawState == 0x01
                            volumeEnhancerReadbackSeq.computeIfAbsent(key) { AtomicInteger(0) }.incrementAndGet()
                            shouldPersist = true
                            ops.add { cur ->
                                cur.copy(
                                    isProtocolSupported = true,
                                    supportsVoiceEnhancer = true,
                                    voiceEnhancerEnabled = isEnabled
                                )
                            }
                        }
                    }
                }

                // 0x8112 Connected host device list: [00] [count] N x ([6B raw MAC] [3B flags] [1B len] [name])
                // Verified from log: flags 0F 02 01 = this phone on, 10 02 00 = other host on
                cmdGroup == 0x12 && cmdId == 0x81 && payloadStart + 2 <= frameEnd -> {
                    val status = data[payloadStart].toInt() and 0xFF
                    if (status == 0x00) {
                        val count = data[payloadStart + 1].toInt() and 0xFF
                        val devices = ArrayList<ConnectedHostDevice>(count)
                        var idx = payloadStart + 2
                        var entry = 0
                        while (entry < count && idx + 10 <= frameEnd) {
                            val macBytes = data.copyOfRange(idx, idx + 6)
                            val macHex = macBytes.joinToString(":") { "%02X".format(it.toInt() and 0xFF) }
                            val flag0 = data[idx + 6].toInt() and 0xFF
                            val flag1 = data[idx + 7].toInt() and 0xFF
                            val flag2 = data[idx + 8].toInt() and 0xFF
                            val nameLen = data[idx + 9].toInt() and 0xFF
                            val nameStart = idx + 10
                            val nameEnd = nameStart + nameLen
                            if (nameEnd > frameEnd) break
                            val hostName = String(data, nameStart, nameLen, Charsets.UTF_8)
                                .replace("\u0000", "")
                                .trim()
                                .ifBlank { "Unknown Device" }
                            devices.add(
                                ConnectedHostDevice(
                                    name = hostName,
                                    rawMacHex = macHex,
                                    stateFlagsHex = "%02X %02X %02X".format(flag0, flag1, flag2),
                                    isCurrentDevice = (flag2 == 0x01),
                                    isConnectedFlag = (flag1 == 0x02)
                                )
                            )
                            idx = nameEnd
                            entry++
                        }
                        val now = System.currentTimeMillis()
                        ops.add { cur ->
                            cur.copy(
                                isProtocolSupported = true,
                                connectedHostDevices = devices,
                                isDeviceInfoLoading = false,
                                deviceInfoUpdatedAtMs = now
                            )
                        }
                        notifyPendingReadback(key, cmdGroup, cmdId, seq)
                    }
                }

                // 0x8413 Dual follow-up ACK (if earbuds ever emit one)
                cmdGroup == 0x13 && cmdId == 0x84 && payloadStart < frameEnd -> {
                    val payloadHex = data.copyOfRange(payloadStart, frameEnd).toHex()
                    Log.d(DEBUG_TAG, "RX_8413[$key] seq=$seq payload=$payloadHex")
                }

                // 0x8114 Audio codec code: [00] [codecByte]
                cmdGroup == 0x14 && cmdId == 0x81 && payloadStart + 2 <= frameEnd -> {
                    val status = data[payloadStart].toInt() and 0xFF
                    if (status == 0x00) {
                        val codecCode = data[payloadStart + 1].toInt() and 0xFF
                        shouldPersist = true
                        ops.add { cur ->
                            cur.copy(
                                isProtocolSupported = true,
                                audioCodecCode = codecCode
                            )
                        }
                    }
                }

                (cmdGroup == 0x03 || cmdGroup == 0x04 || cmdGroup == 0x06 || cmdGroup == 0x01 || cmdGroup == 0x0B) &&
                        cmdId == 0x84 && payloadStart < frameEnd -> {
                    val status = data[payloadStart].toInt() and 0xFF
                    notifyPendingAck(key, cmdGroup, cmdId, seq, status)
                }

                cmdGroup == 0x07 && cmdId == 0x84 && payloadStart < frameEnd -> {
                    val status = data[payloadStart].toInt() and 0xFF
                    if (status == 0x00) {
                        shouldPersist = true
                        ops.add { it.copy(isProtocolSupported = true, supportsVoiceEnhancer = true) }
                    }
                    notifyPendingAck(key, cmdGroup, cmdId, seq, status)
                }

                cmdGroup == 0x0C && cmdId == 0x81 && frameEnd >= payloadStart + 4 -> {
                    val status = data[payloadStart].toInt() and 0xFF
                    if (status == 0x00) {
                        val itemType = data[payloadStart + 1].toInt() and 0xFF
                        val valueLen = data[payloadStart + 2].toInt() and 0xFF
                        val value = data[payloadStart + 3].toInt() and 0xFF
                        when (itemType) {
                            0x01 -> {
                                if (valueLen >= 1) {
                                    AncMode.fromBitmask(value)?.let { parsedMode ->
                                        progress?.hasAnc = true
                                        val prevSup = deviceAncSupported.put(key, true)
                                        val prevMode = deviceAncModes.put(key, parsedMode)
                                        if (prevSup != true || prevMode != parsedMode) {
                                            ancChanged = true
                                        }
                                        shouldPersist = true
                                        ops.add { cur -> cur.copy(isProtocolSupported = true) }
                                    }
                                }
                                notifyPendingReadback(key, cmdGroup, cmdId, seq, subType = 0x01)
                            }
                            0x02 -> {
                                if (valueLen >= 1) {
                                    progress?.hasHoldCycle = true
                                    shouldPersist = true
                                    ops.add { cur ->
                                        cur.copy(
                                            isProtocolSupported = true,
                                            supportsHoldCycle = true,
                                            holdCycleMask = value
                                        )
                                    }
                                    notifyPendingReadback(key, cmdGroup, cmdId, seq, subType = 0x02)
                                }
                            }
                        }
                    }
                }

                cmdGroup == 0x0D && cmdId == 0x81 && payloadStart + 2 < frameEnd -> {
                    val status = data[payloadStart].toInt() and 0xFF
                    if (status == 0x00) {
                        val count = data[payloadStart + 1].toInt() and 0xFF
                        var idx = payloadStart + 2
                        var lowLat: Boolean? = null
                        var vocalEnh: Boolean? = null
                        var dualConn: Boolean? = null
                        var wnr: Boolean? = null
                        var d3: Boolean? = null
                        var bassBoost: Boolean? = null

                        var hasLowLat = false
                        var hasVocalEnh = false
                        var hasDualConn = false
                        var hasWnr = false
                        var has3d = false
                        var hasBassBoost = false

                        repeat(count) {
                            if (idx + 1 < frameEnd) {
                                val fid = data[idx].toInt() and 0xFF
                                val enabled = (data[idx + 1].toInt() and 0xFF) != 0
                                when (fid) {
                                    0x06 -> {
                                        hasLowLat = true
                                        lowLat = enabled
                                    }
                                    0x09 -> {
                                        hasVocalEnh = true
                                        vocalEnh = enabled
                                    }
                                    0x11 -> {
                                        hasDualConn = true
                                        dualConn = enabled
                                    }
                                    0x1A -> {
                                        hasWnr = true
                                        wnr = enabled
                                    }
                                    0x1B -> {
                                        has3d = true
                                        d3 = enabled
                                    }
                                    0x1D -> {
                                        hasBassBoost = true
                                        bassBoost = enabled
                                    }
                                }
                                idx += 2
                            }
                        }

                        progress?.hasStatus = true
                        shouldPersist = true
                        ops.add { cur ->
                            cur.copy(
                                isProtocolSupported = true,
                                supportsLowLatency = hasLowLat || cur.supportsLowLatency,
                                supportsVocalEnhancement = hasVocalEnh || cur.supportsVocalEnhancement,
                                supportsDualConnection = hasDualConn || cur.supportsDualConnection,
                                supportsWindNoise = hasWnr || cur.supportsWindNoise,
                                supports3dAudio = has3d || cur.supports3dAudio,
                                supportsBassBoostFeature = hasBassBoost || cur.supportsBassBoostFeature,
                                lowLatencyEnabled = lowLat ?: cur.lowLatencyEnabled,
                                vocalEnhancementEnabled = vocalEnh ?: cur.vocalEnhancementEnabled,
                                dualConnectionEnabled = dualConn ?: cur.dualConnectionEnabled,
                                windNoiseReductionEnabled = wnr ?: cur.windNoiseReductionEnabled,
                                spatial3dAudioEnabled = d3 ?: cur.spatial3dAudioEnabled,
                                bassBoostFeatureEnabled = bassBoost ?: cur.bassBoostFeatureEnabled
                            )
                        }
                        notifyPendingReadback(key, cmdGroup, cmdId, seq)
                    }
                }

                cmdGroup == 0x0F && cmdId == 0x81 && frameEnd >= payloadStart + 2 -> {
                    val status = data[payloadStart].toInt() and 0xFF
                    if (status == 0x00) {
                        val preset = data[frameEnd - 1].toInt() and 0xFF
                        val label = EqualizerPreset.fromId(preset)?.label ?: "Preset $preset"
                        progress?.hasEq = true
                        shouldPersist = true
                        ops.add {
                            it.copy(
                                isProtocolSupported = true,
                                supportsEq = true,
                                eqPreset = preset,
                                eqPresetLabel = label
                            )
                        }
                        notifyPendingReadback(key, cmdGroup, cmdId, seq)
                    }
                }

                cmdGroup == 0x08 && cmdId == 0x81 && frameEnd > payloadStart -> {
                    val fallback = synchronized(extStateLock) {
                        extendedDeviceStates[key]?.gestures ?: EarbudGestureConfig()
                    }
                    val parsed = parseGestureTable(data, payloadStart, frameEnd, fallback)
                    if (parsed != null) {
                        progress?.hasGestures = true
                        shouldPersist = true
                        ops.add {
                            it.copy(
                                isProtocolSupported = true,
                                supportsGestures = true,
                                gestures = parsed
                            )
                        }
                        notifyPendingReadback(key, cmdGroup, cmdId, seq)
                    }
                }
            }

            i = frameEnd
        }

        if (ops.isNotEmpty()) {
            synchronized(extStateLock) {
                var next = extendedDeviceStates[key] ?: BudsExtendedState(address = key)
                for (op in ops) {
                    next = op(next)
                }
                extendedDeviceStates[key] = next.copy(address = key)
            }
            if (!deferEmit) {
                emitExtendedStatesSnapshot()
                if (shouldPersist) {
                    schedulePersistExtendedState(appContextRef, key)
                }
            }
        }

        return ExtParseOutcome(stateChanged = ops.isNotEmpty(), ancChanged = ancChanged)
    }

    private fun parseFirmwareVersion(raw: String): String {
        val parts = raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        return if (parts.size == 6 && parts[2].contains('.') && parts[5].contains('.')) {
            if (parts[2] == parts[5]) parts[2] else "L ${parts[2]} • R ${parts[5]}"
        } else {
            raw
        }
    }

    private fun parseGestureTable(
        data: ByteArray,
        start: Int,
        end: Int,
        fallback: EarbudGestureConfig
    ): EarbudGestureConfig? {
        if (start + 2 >= end) return null
        val status = data[start].toInt() and 0xFF
        if (status != 0x00) return null
        val count = data[start + 1].toInt() and 0xFF
        if (count == 0) return null

        var cur = fallback
        var parsedSlots = 0
        // start is payloadStart (i + 9): [status (1B)] [count (1B)] then count x 4-byte [side, 0x01, type, action]
        var idx = start + 2
        var entry = 0
        while (entry < count && idx + 3 < end) {
            val side = data[idx].toInt() and 0xFF
            val sub = data[idx + 1].toInt() and 0xFF
            val gestureType = data[idx + 2].toInt() and 0xFF
            val actionCode = data[idx + 3].toInt() and 0xFF

            val isLeft = when (side) {
                0x01 -> true
                0x02 -> false
                else -> null
            }
            val slot = if (sub == 0x01) TouchGestureSlot.fromTypeCode(gestureType) else null

            if (isLeft != null && slot != null) {
                val knownAction = TouchGestureAction.fromCode(actionCode)
                cur = if (knownAction != null) {
                    cur.withBinding(isLeft, slot, knownAction)
                } else {
                    when {
                        isLeft && slot == TouchGestureSlot.DOUBLE_TAP -> cur.copy(leftDoubleTapRaw = actionCode)
                        isLeft && slot == TouchGestureSlot.TRIPLE_TAP -> cur.copy(leftTripleTapRaw = actionCode)
                        isLeft && slot == TouchGestureSlot.LONG_PRESS -> cur.copy(leftLongPressRaw = actionCode)
                        !isLeft && slot == TouchGestureSlot.DOUBLE_TAP -> cur.copy(rightDoubleTapRaw = actionCode)
                        !isLeft && slot == TouchGestureSlot.TRIPLE_TAP -> cur.copy(rightTripleTapRaw = actionCode)
                        else -> cur.copy(rightLongPressRaw = actionCode)
                    }
                }
                parsedSlots++
            } else {
                Log.d(
                    DEBUG_TAG,
                    "GESTURE_SKIP side=0x%02X sub=0x%02X type=0x%02X act=0x%02X".format(
                        side, sub, gestureType, actionCode
                    )
                )
            }
            idx += 4
            entry++
        }
        return if (parsedSlots > 0) cur else null
    }

    private fun gestureFromName(name: String?, fallback: TouchGestureAction): TouchGestureAction {
        if (name.isNullOrBlank()) return fallback
        return TouchGestureAction.entries.firstOrNull { it.name == name } ?: fallback
    }

    private fun updateExtendedState(
        context: Context?,
        address: String,
        persistNow: Boolean = true,
        transform: (BudsExtendedState) -> BudsExtendedState
    ) {
        val key = normAddr(address)
        if (key.isBlank()) return
        val next = synchronized(extStateLock) {
            val prev = extendedDeviceStates[key] ?: BudsExtendedState(address = key)
            val updated = transform(prev).copy(address = key)
            extendedDeviceStates[key] = updated
            updated
        }
        emitExtendedStatesSnapshot()
        if (persistNow) {
            persistJobs.remove(key)?.cancel()
            persistExtendedState(context, key, next)
        }
    }

    private fun schedulePersistExtendedState(context: Context?, key: String) {
        persistJobs.remove(key)?.cancel()
        persistJobs[key] = scope.launch {
            delay(PERSIST_DEBOUNCE_MS)
            val snapshot = synchronized(extStateLock) { extendedDeviceStates[key] } ?: return@launch
            persistExtendedState(context, key, snapshot)
        }
    }

    private fun persistExtendedStateNowAsync(context: Context?, key: String) {
        persistJobs.remove(key)?.cancel()
        scope.launch {
            val snapshot = synchronized(extStateLock) { extendedDeviceStates[key] } ?: return@launch
            persistExtendedState(context, key, snapshot)
        }
    }

    private fun persistRfcommMode(key: String, mode: Int) {
        // Never overwrite a working HeyTap transport with generic SPP
        if (mode == RFCOMM_MODE_INSECURE_SPP) return
        rfcommModeCache[key] = mode
        scope.launch {
            extPrefs(appContextRef)?.edit()?.putInt("dev_${key}_rfcomm_mode", mode)?.apply()
        }
    }

    private fun persistExtendedState(context: Context?, key: String, st: BudsExtendedState) {
        val sp = extPrefs(context) ?: return
        val prefix = "dev_${key}_"
        sp.edit().apply {
            putBoolean("${prefix}has_data", true)
            putString("${prefix}pid", st.productIdHex)
            putBoolean("${prefix}proto_ok", st.isProtocolSupported)
            putBoolean("${prefix}sup_ll", st.supportsLowLatency)
            putBoolean("${prefix}sup_vocal_enh", st.supportsVocalEnhancement)
            putBoolean("${prefix}sup_wnr", st.supportsWindNoise)
            putBoolean("${prefix}sup_3d", st.supports3dAudio)
            putBoolean("${prefix}sup_bb", st.supportsBassBoostFeature)
            putBoolean("${prefix}sup_ve", st.supportsVoiceEnhancer)
            putBoolean("${prefix}sup_dc", st.supportsDualConnection)
            putBoolean("${prefix}sup_eq", st.supportsEq)
            putBoolean("${prefix}sup_gest", st.supportsGestures)
            putBoolean("${prefix}sup_hold_cycle", st.supportsHoldCycle)
            putBoolean("${prefix}low_latency", st.lowLatencyEnabled)
            putBoolean("${prefix}vocal_enh", st.vocalEnhancementEnabled)
            putBoolean("${prefix}wnr", st.windNoiseReductionEnabled)
            putBoolean("${prefix}3d_audio", st.spatial3dAudioEnabled)
            putBoolean("${prefix}bass_boost_feat", st.bassBoostFeatureEnabled)
            putBoolean("${prefix}voice_enhancer", st.voiceEnhancerEnabled)
            putInt(
                "${prefix}dual_conn",
                when (st.dualConnectionEnabled) {
                    true -> 1
                    false -> 0
                    null -> -1
                }
            )
            if (st.eqPreset != null) putInt("${prefix}eq_preset", st.eqPreset) else remove("${prefix}eq_preset")
            if (st.eqPresetLabel != null) putString("${prefix}eq_label", st.eqPresetLabel) else remove("${prefix}eq_label")
            putString("${prefix}g_ld", st.gestures.leftDoubleTap.name)
            putString("${prefix}g_lt", st.gestures.leftTripleTap.name)
            putString("${prefix}g_ll", st.gestures.leftLongPress.name)
            putString("${prefix}g_rd", st.gestures.rightDoubleTap.name)
            putString("${prefix}g_rt", st.gestures.rightTripleTap.name)
            putString("${prefix}g_rl", st.gestures.rightLongPress.name)
            fun putRaw(name: String, raw: Int?) {
                if (raw != null) putInt("${prefix}$name", raw) else remove("${prefix}$name")
            }
            putRaw("g_ld_raw", st.gestures.leftDoubleTapRaw)
            putRaw("g_lt_raw", st.gestures.leftTripleTapRaw)
            putRaw("g_ll_raw", st.gestures.leftLongPressRaw)
            putRaw("g_rd_raw", st.gestures.rightDoubleTapRaw)
            putRaw("g_rt_raw", st.gestures.rightTripleTapRaw)
            putRaw("g_rl_raw", st.gestures.rightLongPressRaw)
            putInt("${prefix}hold_cycle_mask", st.holdCycleMask)
            putString("${prefix}last_ack", st.lastAckStatus)
            putLong("${prefix}last_sync", st.lastSyncedAtMs)
            putString("${prefix}fw_ver", st.firmwareVersion)
            if (st.audioCodecCode != null) putInt("${prefix}codec_code", st.audioCodecCode) else remove("${prefix}codec_code")
            apply()
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun openVendorRfcommSocket(
        device: BluetoothDevice,
        key: String = normAddr(device.address),
        sessionId: Long? = null
    ): Pair<BluetoothSocket, Int>? {
        // Cancel discovery if active; inquiry scans severely stall RFCOMM connect()
        runCatching {
            val bm = appContextRef?.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter = bm?.adapter
            if (adapter?.isDiscovering == true) adapter.cancelDiscovery()
        }

        val cachedMode = rfcommModeCache[key] ?: extPrefs(appContextRef)
            ?.takeIf { it.contains("dev_${key}_rfcomm_mode") }
            ?.getInt("dev_${key}_rfcomm_mode", -1)
            ?.takeIf { it in 0..1 }

        // Retry the cached HeyTap mode once after a short teardown delay before falling back
        val order = buildList {
            if (cachedMode != null) {
                add(cachedMode)
                add(cachedMode)
            }
            if (RFCOMM_MODE_SECURE_HEYTAP != cachedMode) add(RFCOMM_MODE_SECURE_HEYTAP)
            if (RFCOMM_MODE_INSECURE_HEYTAP != cachedMode) add(RFCOMM_MODE_INSECURE_HEYTAP)
            add(RFCOMM_MODE_INSECURE_SPP)
        }

        for ((attemptIdx, mode) in order.withIndex()) {
            if (sessionId != null && !isSessionCurrent(key, sessionId)) return null
            if (attemptIdx == 1 && cachedMode != null && mode == cachedMode) {
                delay(RECONNECT_RETRY_DELAY_MS)
                if (sessionId != null && !isSessionCurrent(key, sessionId)) return null
            }

            var socket: BluetoothSocket? = null
            try {
                socket = when (mode) {
                    RFCOMM_MODE_SECURE_HEYTAP -> device.createRfcommSocketToServiceRecord(HEYTAP_VENDOR_UUID)
                    RFCOMM_MODE_INSECURE_HEYTAP -> device.createInsecureRfcommSocketToServiceRecord(HEYTAP_VENDOR_UUID)
                    else -> device.createInsecureRfcommSocketToServiceRecord(SPP_UUID)
                }
                // Register in connectingSockets BEFORE checking isSessionCurrent (Dekker ordering
                // with performBatteryFetch writing activeSessionIds then calling closeSocketFor).
                if (sessionId != null) {
                    connectingSockets[key] = socket
                    if (!isSessionCurrent(key, sessionId)) {
                        runCatching { socket.close() }
                        return null
                    }
                }
                socket.connect()
                if (sessionId != null && !isSessionCurrent(key, sessionId)) {
                    runCatching { socket.close() }
                    return null
                }
                return socket to mode
            } catch (_: Exception) {
                runCatching { socket?.close() }
            } finally {
                if (sessionId != null && socket != null) {
                    connectingSockets.remove(key, socket)
                }
            }
        }
        return null
    }

    fun startFindMyEarbuds(context: Context, targetAddress: String? = null) {
        if (_telemetry.value.isRinging || ringingAddress != null) return

        val appContext = context.applicationContext
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val resolvedAddress = targetAddress?.takeIf { it.isNotBlank() }
            ?: _connectedDevices.value.firstOrNull()?.address
            ?: _telemetry.value.address

        val btOutputDevice = findConnectedBluetoothOutput(audioManager, resolvedAddress)
        if (btOutputDevice == null) {
            synchronized(snapshotLock) {
                _telemetry.value = _telemetry.value.copy(
                    connectionNote = "Connect earbuds/headphones first"
                )
            }
            return
        }

        ringingAddress = resolvedAddress
        updateRingingState(resolvedAddress, true)

        ringJob?.cancel()
        ringJob = scope.launch(Dispatchers.Default) {
            val originalVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)

            if (maxVolume > 0) {
                runCatching {
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, maxVolume, 0)
                }
            }

            val sampleRate = 44100
            val toneSamples = generateLocatorChirpPcm(sampleRate)
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            )

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(maxOf(minBuf, toneSamples.size * 2))
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.preferredDevice = btOutputDevice

            if (!resolvedAddress.isNullOrBlank()) {
                setActiveBluetoothAudioDevice(appContext, resolvedAddress)
                delay(250L)
                findConnectedBluetoothOutput(audioManager, resolvedAddress)?.let { updatedOut ->
                    track.preferredDevice = updatedOut
                }
            }

            try {
                track.write(toneSamples, 0, toneSamples.size)
                track.setLoopPoints(0, toneSamples.size / 2, -1)
                track.play()

                var elapsed = 0L
                while (isActive && ringingAddress != null && elapsed < 45_000L) {
                    if (findConnectedBluetoothOutput(audioManager, resolvedAddress) == null) break
                    delay(200L)
                    elapsed += 200L
                }
            } finally {
                runCatching {
                    track.stop()
                    track.release()
                }
                if (originalVolume >= 0) {
                    runCatching {
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, originalVolume, 0)
                    }
                }
                val prev = ringingAddress
                ringingAddress = null
                updateRingingState(prev, false)
            }
        }
    }

    fun stopFindMyEarbuds() {
        val prev = ringingAddress
        ringingAddress = null
        updateRingingState(prev, false)
        ringJob?.cancel()
    }

    @SuppressLint("MissingPermission", "DiscouragedPrivateApi")
    private fun setActiveBluetoothAudioDevice(context: Context, targetAddress: String): Boolean {
        if (targetAddress.isBlank()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }

        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return false
        val adapter = bm.adapter ?: return false
        val targetDevice = runCatching { adapter.getRemoteDevice(targetAddress) }.getOrNull() ?: return false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val switched = runCatching {
                val method = adapter.javaClass.getMethod(
                    "setActiveDevice",
                    BluetoothDevice::class.java,
                    Int::class.javaPrimitiveType
                )
                (method.invoke(adapter, targetDevice, 0) as? Boolean) == true
            }.getOrDefault(false)
            if (switched) return true
        }

        var switchedViaProfile = false
        val latch = CountDownLatch(1)
        runCatching {
            adapter.getProfileProxy(context, object : BluetoothProfile.ServiceListener {
                override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                    if (profile == BluetoothProfile.A2DP) {
                        switchedViaProfile = runCatching {
                            val method = proxy.javaClass.getMethod("setActiveDevice", BluetoothDevice::class.java)
                            (method.invoke(proxy, targetDevice) as? Boolean) == true
                        }.getOrDefault(false)
                        adapter.closeProfileProxy(BluetoothProfile.A2DP, proxy)
                    }
                    latch.countDown()
                }

                override fun onServiceDisconnected(profile: Int) {
                    latch.countDown()
                }
            }, BluetoothProfile.A2DP)
            latch.await(400L, TimeUnit.MILLISECONDS)
        }
        return switchedViaProfile
    }

    private fun updateRingingState(targetAddress: String?, ringing: Boolean) {
        synchronized(snapshotLock) {
            _connectedDevices.value = _connectedDevices.value.map { item ->
                val match = !targetAddress.isNullOrBlank() && item.address.equals(targetAddress, ignoreCase = true)
                item.copy(isRinging = ringing && match)
            }
            _telemetry.value = _telemetry.value.copy(
                isRinging = ringing && (targetAddress.isNullOrBlank() ||
                        _telemetry.value.address.equals(targetAddress, ignoreCase = true))
            )
        }
    }

    private fun findConnectedBluetoothOutput(
        audioManager: AudioManager,
        targetAddress: String? = null
    ): AudioDeviceInfo? {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter { dev ->
            dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                            (dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                                    dev.type == AudioDeviceInfo.TYPE_BLE_SPEAKER))
        }
        if (outputs.isEmpty()) return null

        if (!targetAddress.isNullOrBlank() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            outputs.firstOrNull { it.address.equals(targetAddress, ignoreCase = true) }?.let {
                return it
            }
        }
        return outputs.first()
    }

    private fun generateLocatorChirpPcm(sampleRate: Int): ShortArray {
        val durationSec = 0.65
        val totalFrames = (sampleRate * durationSec).toInt()
        val stereoSamples = ShortArray(totalFrames * 2)

        for (i in 0 until totalFrames) {
            val t = i.toDouble() / sampleRate
            val active = (t < 0.12) || (t in 0.16..0.28) || (t in 0.32..0.44)
            val sampleValue: Short = if (active) {
                val freq = if ((i / 1400) % 2 == 0) 3550.0 else 4150.0
                val wave = sin(2.0 * PI * freq * t)
                (wave * Short.MAX_VALUE * 0.98).toInt().toShort()
            } else {
                0
            }
            stereoSamples[i * 2] = sampleValue
            stereoSamples[i * 2 + 1] = sampleValue
        }
        return stereoSamples
    }

    private fun isDeviceConnected(device: BluetoothDevice): Boolean {
        val method = methodIsConnected ?: return false
        return runCatching { (method.invoke(device) as? Boolean) == true }.getOrDefault(false)
    }

    private fun readHfpBatteryLevel(device: BluetoothDevice): Int? {
        val method = methodGetBatteryLevel ?: return null
        return runCatching { (method.invoke(device) as? Int)?.takeIf { it in 0..100 } }.getOrNull()
    }

    private fun readIntMetadata(device: BluetoothDevice, key: Int): Int? {
        val method = methodGetMetadata ?: return null
        return runCatching {
            val bytes = method.invoke(device, key) as? ByteArray ?: return null
            String(bytes, Charsets.UTF_8).trim().toIntOrNull()?.takeIf { it in 0..100 }
        }.getOrNull()
    }

    private fun readBoolMetadata(device: BluetoothDevice, key: Int): Boolean {
        val method = methodGetMetadata ?: return false
        return runCatching {
            val bytes = method.invoke(device, key) as? ByteArray ?: return false
            String(bytes, Charsets.UTF_8).trim().equals("true", ignoreCase = true)
        }.getOrDefault(false)
    }

    private fun closeSocketFor(address: String) {
        val key = normAddr(address)
        runCatching { connectingSockets.remove(key)?.close() }
        runCatching { activeStreams.remove(key)?.close() }
        runCatching { activeSockets.remove(key)?.close() }
    }

    private fun closeAllSockets() {
        val keys = (connectingSockets.keys + activeStreams.keys + activeSockets.keys).toSet()
        keys.forEach { closeSocketFor(it) }
    }
}