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
import android.util.Log
import androidx.core.content.ContextCompat
import com.personal.budspro.data.AudioDeviceClassifier
import com.personal.budspro.data.AudioDeviceType
import com.personal.budspro.data.FastPairBatteryRepository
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
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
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

enum class EqualizerPreset(val id: Int, val label: String) {
    RECOMMENDED(0, "Recommended"),
    CLEAR_VOCALS(1, "Clear Vocals"),
    NATURE_BALANCE(2, "Nature Balance"),
    CLEAR_BASS(3, "Clear Bass"),
    CUSTOM_4(4, "Custom 4"),
    CUSTOM_5(5, "Custom 5");

    companion object {
        fun fromId(id: Int): EqualizerPreset? = entries.firstOrNull { it.id == id }
    }
}

enum class TouchGestureAction(val code: Byte, val label: String) {
    NONE(0x00, "None"),
    PLAY_PAUSE(0x01, "Play / Pause"),
    NEXT_TRACK(0x02, "Next Track"),
    PREV_TRACK(0x03, "Previous Track"),
    VOICE_ASSISTANT(0x04, "Voice Assistant"),
    ANC_CYCLE(0x08, "ANC Cycle"),
    VOLUME_DOWN(0x0B, "Volume Down"),
    VOLUME_UP(0x0C, "Volume Up");

    companion object {
        fun fromCode(code: Int): TouchGestureAction? =
            entries.firstOrNull { (it.code.toInt() and 0xFF) == (code and 0xFF) }
    }
}

data class EarbudGestureConfig(
    val leftDoubleTap: TouchGestureAction = TouchGestureAction.PLAY_PAUSE,
    val leftTripleTap: TouchGestureAction = TouchGestureAction.VOLUME_DOWN,
    val leftLongPress: TouchGestureAction = TouchGestureAction.ANC_CYCLE,
    val rightDoubleTap: TouchGestureAction = TouchGestureAction.PLAY_PAUSE,
    val rightTripleTap: TouchGestureAction = TouchGestureAction.VOLUME_UP,
    val rightLongPress: TouchGestureAction = TouchGestureAction.ANC_CYCLE
)

data class BudsExtendedState(
    val address: String = "",
    val productIdHex: String = "",
    val isProtocolSupported: Boolean = false,
    val supportsLowLatency: Boolean = false,
    val supportsWindNoise: Boolean = false,
    val supports3dAudio: Boolean = false,
    val supportsBassBoostFeature: Boolean = false,
    val supportsVoiceEnhancer: Boolean = false,
    val supportsDualConnection: Boolean = false,
    val supportsEq: Boolean = false,
    val supportsGestures: Boolean = false,
    val lowLatencyEnabled: Boolean = false,
    val windNoiseReductionEnabled: Boolean = false,
    val spatial3dAudioEnabled: Boolean = false,
    val bassBoostFeatureEnabled: Boolean = false,
    val voiceEnhancerEnabled: Boolean = false,
    val dualConnectionEnabled: Boolean? = null,
    val eqPreset: Int? = null,
    val eqPresetLabel: String? = null,
    val gestures: EarbudGestureConfig = EarbudGestureConfig(),
    val lastAckStatus: String = "",
    val lastSyncedAtMs: Long = 0L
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
    val connectionNote: String = "Disconnected",
    val updatedAtMs: Long = 0L
)

object EarbudRfcommController {

    private const val DEBUG_TAG = "BUDS_DEBUG"
    private const val CACHE_TTL_MS = 60_000L
    private const val EXT_PREFS_NAME = "buds_extended_protocol_prefs"

    private val HEYTAP_VENDOR_UUID: UUID = UUID.fromString("0000079A-D102-11E1-9B23-00025B00A5A5")
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    private const val METADATA_UNTETHERED_LEFT_BATTERY = 10
    private const val METADATA_UNTETHERED_RIGHT_BATTERY = 11
    private const val METADATA_UNTETHERED_CASE_BATTERY = 12
    private const val METADATA_UNTETHERED_LEFT_CHARGING = 13
    private const val METADATA_UNTETHERED_RIGHT_CHARGING = 14
    private const val METADATA_UNTETHERED_CASE_CHARGING = 15

    private const val FEATURE_LOW_LATENCY: Byte = 0x06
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

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val fetchMutex = Mutex()
    private val ancMutex = Mutex()
    private val extMutex = Mutex()
    private val seqCounter = AtomicInteger(0x13)
    private var monitorJob: Job? = null
    private var ringJob: Job? = null
    private var ringingAddress: String? = null

    @Volatile
    private var isForegroundActive: Boolean = false

    @Volatile
    private var appContextRef: Context? = null

    private val activeSockets = ConcurrentHashMap<String, BluetoothSocket>()
    private val activeStreams = ConcurrentHashMap<String, OutputStream>()
    private val sessionTelemetry = ConcurrentHashMap<String, LiveBudsTelemetry>()
    private val deviceAncModes = ConcurrentHashMap<String, AncMode>()
    private val deviceAncSupported = ConcurrentHashMap<String, Boolean>()
    private val fetchingAddresses = ConcurrentHashMap.newKeySet<String>()
    private val extendedDeviceStates = ConcurrentHashMap<String, BudsExtendedState>()

    private val _connectedDevices = MutableStateFlow<List<LiveBudsTelemetry>>(emptyList())
    val connectedDevices: StateFlow<List<LiveBudsTelemetry>> = _connectedDevices.asStateFlow()

    private val _telemetry = MutableStateFlow(LiveBudsTelemetry())
    val telemetry: StateFlow<LiveBudsTelemetry> = _telemetry.asStateFlow()

    private val _isFetching = MutableStateFlow(false)
    val isFetching: StateFlow<Boolean> = _isFetching.asStateFlow()

    private val _extendedStates = MutableStateFlow<Map<String, BudsExtendedState>>(emptyMap())
    val extendedStates: StateFlow<Map<String, BudsExtendedState>> = _extendedStates.asStateFlow()

    private fun ByteArray.toHex(len: Int = this.size): String =
        take(len).joinToString(" ") { "%02X".format(it) }

    private fun normAddr(address: String): String = address.trim().uppercase()

    private fun nextExtSeq(): Byte = (seqCounter.getAndIncrement() and 0xFF).toByte()

    fun onDeviceDisconnected(address: String?) {
        if (!address.isNullOrBlank()) {
            closeSocketFor(address)
            sessionTelemetry.remove(address)
            deviceAncModes.remove(address)
            deviceAncSupported.remove(address)
            fetchingAddresses.remove(address)
        } else {
            closeAllSockets()
            sessionTelemetry.clear()
            deviceAncModes.clear()
            deviceAncSupported.clear()
            fetchingAddresses.clear()
        }
        FastPairBatteryRepository.clear()
        _connectedDevices.value = _connectedDevices.value.filterNot {
            !address.isNullOrBlank() && it.address.equals(address, ignoreCase = true)
        }
        if (_connectedDevices.value.isEmpty()) {
            _telemetry.value = LiveBudsTelemetry()
        }
    }

    fun getCachedTelemetry(address: String?, deviceName: String?): LiveBudsTelemetry? {
        val now = System.currentTimeMillis()
        val candidate = when {
            !address.isNullOrBlank() -> sessionTelemetry[address]
            !deviceName.isNullOrBlank() -> sessionTelemetry.values.firstOrNull {
                it.deviceName.equals(deviceName, ignoreCase = true)
            }
            else -> null
        } ?: return null

        if (now - candidate.updatedAtMs > CACHE_TTL_MS) {
            if (!address.isNullOrBlank()) sessionTelemetry.remove(address)
            return null
        }
        return candidate
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchFreshForPopup(context: Context, address: String?): LiveBudsTelemetry? {
        appContextRef = context.applicationContext
        if (!address.isNullOrBlank()) {
            sessionTelemetry.remove(address)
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
                _telemetry.value = _telemetry.value.copy(isFetching = false)
                _connectedDevices.value = _connectedDevices.value.map { it.copy(isFetching = false) }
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
            scope.launch {
                fetchingAddresses.add(targetOnlyAddress)
                setDeviceFetchingUi(targetOnlyAddress, true)
                try {
                    val existingOut = activeStreams[targetOnlyAddress]
                    if (existingOut != null) {
                        runCatching {
                            existingOut.write(TX_QUERY_BATTERY)
                            existingOut.flush()
                            delay(90L)
                            existingOut.write(TX_QUERY_ANC)
                            existingOut.flush()
                        }
                        delay(650L)
                    } else {
                        performBatteryFetch(
                            context = appContext,
                            preferredAddress = targetOnlyAddress,
                            targetOnlyAddress = targetOnlyAddress,
                            keepAliveInForeground = true
                        )
                    }
                } finally {
                    fetchingAddresses.remove(targetOnlyAddress)
                    setDeviceFetchingUi(targetOnlyAddress, false)
                }
            }
            return
        }

        if (_isFetching.value) return
        monitorJob?.cancel()
        monitorJob = scope.launch {
            fetchMutex.withLock {
                if (_isFetching.value) return@withLock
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
                    _telemetry.value = _telemetry.value.copy(isFetching = false)
                    _connectedDevices.value = _connectedDevices.value.map { it.copy(isFetching = false) }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun setAncMode(context: Context, targetAddress: String, mode: AncMode) {
        if (targetAddress.isBlank()) return
        val appContext = context.applicationContext
        appContextRef = appContext

        // Optimistically update UI immediately
        deviceAncModes[targetAddress] = mode
        updateDeviceAncUi(targetAddress, mode)

        scope.launch {
            ancMutex.withLock {
                val seq = (seqCounter.getAndIncrement() and 0xFF).toByte()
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

                var sent = false
                val existingOut = activeStreams[targetAddress]
                if (existingOut != null) {
                    sent = runCatching {
                        existingOut.write(packet)
                        existingOut.flush()
                        Log.d(DEBUG_TAG, "ANC_TX[$targetAddress] hex=${packet.toHex()}")
                        true
                    }.getOrDefault(false)
                }

                if (!sent) {
                    val bm = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                    val dev = runCatching { bm?.adapter?.getRemoteDevice(targetAddress) }.getOrNull()
                    if (dev != null) {
                        val socket = openVendorRfcommSocket(dev)
                        if (socket != null) {
                            activeSockets[targetAddress] = socket
                            runCatching {
                                val out = socket.outputStream
                                activeStreams[targetAddress] = out
                                out.write(TX_HANDSHAKE)
                                out.flush()
                                delay(90L)
                                out.write(packet)
                                out.flush()
                                Log.d(DEBUG_TAG, "ANC_TX_RECONNECT[$targetAddress] hex=${packet.toHex()}")
                            }
                        }
                    }
                }
            }
        }
    }

    private fun updateDeviceAncUi(address: String, mode: AncMode) {
        sessionTelemetry[address]?.let { cached ->
            sessionTelemetry[address] = cached.copy(ancMode = mode)
        }
        _connectedDevices.value = _connectedDevices.value.map { item ->
            if (item.address.equals(address, ignoreCase = true)) {
                item.copy(ancMode = mode)
            } else {
                item
            }
        }
        if (_telemetry.value.address.equals(address, ignoreCase = true)) {
            _telemetry.value = _telemetry.value.copy(ancMode = mode)
        }
    }

    private fun setDeviceFetchingUi(address: String, fetching: Boolean) {
        _connectedDevices.value = _connectedDevices.value.map { item ->
            if (item.address.equals(address, ignoreCase = true)) {
                item.copy(
                    isFetching = fetching,
                    connectionNote = if (fetching) "Syncing..." else "Connected"
                )
            } else {
                item
            }
        }
        if (_telemetry.value.address.equals(address, ignoreCase = true)) {
            _telemetry.value = _telemetry.value.copy(
                isFetching = fetching,
                connectionNote = if (fetching) "Syncing..." else "Connected"
            )
        }
    }

    fun stopForegroundMonitoring(context: Context) {
        isForegroundActive = false
        monitorJob?.cancel()
        monitorJob = null
        fetchingAddresses.clear()
        _isFetching.value = false
        closeAllSockets()
        sessionTelemetry.clear()
        deviceAncSupported.clear()
        FastPairBatteryRepository.clear()
        _connectedDevices.value = emptyList()
        _telemetry.value = LiveBudsTelemetry()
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
            _connectedDevices.value = emptyList()
            _telemetry.value = LiveBudsTelemetry()
            return
        }

        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = bm?.adapter
        if (adapter == null || !adapter.isEnabled) {
            closeAllSockets()
            sessionTelemetry.clear()
            deviceAncSupported.clear()
            _connectedDevices.value = emptyList()
            _telemetry.value = LiveBudsTelemetry()
            return
        }

        val connectedBonded = runCatching { adapter.bondedDevices }
            .getOrNull()
            .orEmpty()
            .filter { isDeviceConnected(it) }

        if (connectedBonded.isEmpty()) {
            closeAllSockets()
            sessionTelemetry.clear()
            deviceAncSupported.clear()
            _connectedDevices.value = emptyList()
            _telemetry.value = LiveBudsTelemetry()
            return
        }

        val activeAddresses = connectedBonded.map { it.address }.toSet()
        sessionTelemetry.keys.retainAll(activeAddresses)
        deviceAncModes.keys.retainAll(activeAddresses)
        deviceAncSupported.keys.retainAll(activeAddresses)

        val now = System.currentTimeMillis()
        sessionTelemetry.entries.removeIf { now - it.value.updatedAtMs > CACHE_TTL_MS }

        val targetDevices = if (!targetOnlyAddress.isNullOrBlank()) {
            connectedBonded.filter { it.address.equals(targetOnlyAddress, ignoreCase = true) }
        } else {
            connectedBonded
        }

        targetDevices.forEach { fetchingAddresses.add(it.address) }
        publishSnapshot(connectedBonded, preferredAddress)

        if (keepAliveInForeground) {
            targetDevices.forEach { dev ->
                val devName = runCatching { dev.name }.getOrNull().orEmpty()
                val type = AudioDeviceClassifier.classify(dev, devName, hasSeparateBudsData = false)
                if (type == AudioDeviceType.TWS_EARBUDS) {
                    scope.launch {
                        streamDeviceInForeground(dev, connectedBonded, preferredAddress)
                    }
                }
            }
            delay(1500L)
            targetDevices.forEach { fetchingAddresses.remove(it.address) }
            publishSnapshot(connectedBonded, preferredAddress)
        } else {
            val jobs = targetDevices.map { dev ->
                scope.launch {
                    queryDeviceOnceForPopup(dev, connectedBonded, preferredAddress)
                }
            }
            jobs.forEach { it.join() }
            targetDevices.forEach { fetchingAddresses.remove(it.address) }
            publishSnapshot(connectedBonded, preferredAddress)
        }
    }

    @SuppressLint("MissingPermission")
    private fun publishSnapshot(
        devices: List<BluetoothDevice>,
        preferredAddress: String?
    ) {
        val now = System.currentTimeMillis()
        val list = devices.map { dev ->
            val addr = dev.address
            val devName = runCatching { dev.name }.getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: "Bluetooth Audio"

            val rfcomm = sessionTelemetry[addr]?.takeIf { now - it.updatedAtMs <= CACHE_TTL_MS }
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

            val isItemFetching = fetchingAddresses.contains(addr)
            val ancSupported = (deviceType == AudioDeviceType.TWS_EARBUDS) &&
                    (deviceAncSupported[addr] == true)
            val currentAnc = deviceAncModes[addr] ?: rfcomm?.ancMode ?: AncMode.OFF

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
                isRinging = _telemetry.value.isRinging && (ringingAddress == null || ringingAddress == addr),
                supportsAnc = ancSupported,
                ancMode = currentAnc,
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

    @SuppressLint("MissingPermission")
    private suspend fun streamDeviceInForeground(
        device: BluetoothDevice,
        allConnected: List<BluetoothDevice>,
        preferredAddress: String?
    ) {
        val addr = device.address
        val devName = runCatching { device.name }.getOrNull().orEmpty()
        closeSocketFor(addr)

        val socket = openVendorRfcommSocket(device) ?: return
        activeSockets[addr] = socket

        runCatching {
            val out = socket.outputStream
            activeStreams[addr] = out

            val sequence = listOf(
                TX_HANDSHAKE,
                TX_QUERY_CMDS,
                TX_REGISTER_NOTIF,
                TX_QUERY_BATTERY,
                TX_QUERY_ANC
            ) + buildExtendedQueryPackets()

            for (pkt in sequence) {
                if (!socket.isConnected || !isForegroundActive) break
                out.write(pkt)
                out.flush()
                delay(140L)
            }

            val input: InputStream = socket.inputStream
            val buffer = ByteArray(512)
            while (currentCoroutineContext().isActive && isForegroundActive && socket.isConnected) {
                val avail = runCatching { input.available() }.getOrDefault(0)
                if (avail > 0) {
                    val read = runCatching { input.read(buffer) }.getOrDefault(-1)
                    if (read <= 0) break
                    Log.d(DEBUG_TAG, "LIVE_RX[$devName] hex=${buffer.toHex(read)}")
                    parseExtendedProtocolFrames(addr, buffer, read)
                    if (parseQuickBudsBatteryStream(addr, devName, buffer, read)) {
                        publishSnapshot(allConnected, preferredAddress)
                    }
                } else {
                    delay(120L)
                }
            }
        }.onFailure { err ->
            Log.d(DEBUG_TAG, "LIVE_RFCOMM_END[$devName]: ${err.message}")
        }

        closeSocketFor(addr)
    }

    @SuppressLint("MissingPermission")
    private suspend fun queryDeviceOnceForPopup(
        device: BluetoothDevice,
        allConnected: List<BluetoothDevice>,
        preferredAddress: String?
    ) {
        val addr = device.address
        val devName = runCatching { device.name }.getOrNull().orEmpty()
        val socket = openVendorRfcommSocket(device) ?: return
        activeSockets[addr] = socket

        runCatching {
            val out = socket.outputStream
            activeStreams[addr] = out

            val sequence = listOf(
                TX_HANDSHAKE,
                TX_QUERY_CMDS,
                TX_REGISTER_NOTIF,
                TX_QUERY_BATTERY,
                TX_QUERY_ANC
            )
            for (pkt in sequence) {
                if (!socket.isConnected) break
                out.write(pkt)
                out.flush()
                delay(140L)
            }

            val input: InputStream = socket.inputStream
            val buffer = ByteArray(512)
            withTimeoutOrNull(1800L) {
                while (isActive && socket.isConnected) {
                    val avail = runCatching { input.available() }.getOrDefault(0)
                    if (avail > 0) {
                        val read = runCatching { input.read(buffer) }.getOrDefault(-1)
                        if (read <= 0) break
                        parseExtendedProtocolFrames(addr, buffer, read)
                        if (parseQuickBudsBatteryStream(addr, devName, buffer, read)) {
                            publishSnapshot(allConnected, preferredAddress)
                        }
                    } else {
                        delay(70L)
                    }
                }
            }
        }

        closeSocketFor(addr)
    }

    private fun parseQuickBudsBatteryStream(
        address: String,
        devName: String,
        data: ByteArray,
        length: Int
    ): Boolean {
        val now = System.currentTimeMillis()
        val existing = sessionTelemetry[address]?.takeIf { now - it.updatedAtMs <= CACHE_TTL_MS }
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
        var ancMode = deviceAncModes[address] ?: existing.ancMode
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
                    val isAncQueryReply = (cmdGroup == 0x0C && cmdId == 0x81 && subId == 0x05)
                    val isAncPushOrReply =
                        (cmdGroup == 0x04 && cmdId == 0x02 && status == 0x04) ||
                                (cmdGroup == 0x04 && (cmdId == 0x03 || cmdId == 0x81 || cmdId == 0x84)) ||
                                (cmdGroup == 0x0C && cmdId == 0x84)

                    if (isHandshakeMaskReply && status == 0x00 && frameEnd >= i + 12) {
                        // Bit 12 (0x0C) in the supported-commands bitmask indicates ANC command group support
                        val cmdMaskByte1 = data[i + 11].toInt() and 0xFF
                        if ((cmdMaskByte1 and 0x10) != 0) {
                            if (deviceAncSupported.put(address, true) != true) {
                                Log.d(DEBUG_TAG, "ANC_CAPABILITY_CONFIRMED[$devName] via handshake mask")
                                updated = true
                            }
                        }
                    } else if ((isDirectBatteryReply || isBatteryPushNotif) && frameLen >= 13) {
                        sawBatteryFrame = true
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
                    } else if (isAncQueryReply && status == 0x00 && frameEnd >= i + 13) {
                        val mask = data[frameEnd - 1].toInt() and 0xFF
                        AncMode.fromBitmask(mask)?.let { parsedMode ->
                            if (deviceAncSupported.put(address, true) != true) {
                                Log.d(DEBUG_TAG, "ANC_CAPABILITY_CONFIRMED[$devName] via 0C 81 05")
                                updated = true
                            }
                            if (ancMode != parsedMode) {
                                ancMode = parsedMode
                                deviceAncModes[address] = parsedMode
                                updated = true
                            }
                        }
                    } else if (isAncPushOrReply && frameEnd >= i + 12) {
                        val mask = data[frameEnd - 1].toInt() and 0xFF
                        AncMode.fromBitmask(mask)?.let { parsedMode ->
                            if (deviceAncSupported.put(address, true) != true) {
                                updated = true
                            }
                            if (ancMode != parsedMode) {
                                ancMode = parsedMode
                                deviceAncModes[address] = parsedMode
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

        if (updated && (sawBatteryFrame || sessionTelemetry.containsKey(address))) {
            Log.d(DEBUG_TAG, "BATTERY_PARSED[$devName] L=$left R=$right Case=$caseBat ANC=$ancMode")
            sessionTelemetry[address] = existing.copy(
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
            sessionTelemetry[address]?.let { cached ->
                sessionTelemetry[address] = cached.copy(updatedAtMs = now)
            }
        }
        return updated
    }

    // -------------------------------------------------------------------------
    // Extended T310 / HeyTap Protocol Controls (Additive - Non-Invasive)
    // -------------------------------------------------------------------------

    private fun extPrefs(context: Context?): SharedPreferences? {
        val ctx = context?.applicationContext ?: appContextRef
        return ctx?.getSharedPreferences(EXT_PREFS_NAME, Context.MODE_PRIVATE)
    }

    private fun buildExtendedQueryPackets(): List<ByteArray> = listOf(
        byteArrayOf(0xAA.toByte(), 0x07, 0x00, 0x00, 0x03, 0x01, nextExtSeq(), 0x00, 0x00),
        byteArrayOf(
            0xAA.toByte(), 0x11, 0x00, 0x00, 0x0D, 0x01, nextExtSeq(), 0x0A, 0x00,
            0x09, 0x05, 0x06, 0x09, 0x11, 0x1A, 0x1B, 0x1D, 0x26, 0x28
        ),
        byteArrayOf(0xAA.toByte(), 0x07, 0x00, 0x00, 0x0F, 0x01, nextExtSeq(), 0x00, 0x00),
        byteArrayOf(0xAA.toByte(), 0x07, 0x00, 0x00, 0x08, 0x01, nextExtSeq(), 0x00, 0x00)
    )

    fun loadExtendedState(context: Context, address: String): BudsExtendedState {
        val key = normAddr(address)
        if (key.isBlank()) return BudsExtendedState()
        appContextRef = context.applicationContext

        extendedDeviceStates[key]?.let { return it }

        val sp = extPrefs(context) ?: return BudsExtendedState(address = key)
        val prefix = "dev_${key}_"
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

        val loaded = BudsExtendedState(
            address = key,
            productIdHex = sp.getString("${prefix}pid", "") ?: "",
            isProtocolSupported = sp.getBoolean("${prefix}proto_ok", false),
            supportsLowLatency = sp.getBoolean("${prefix}sup_ll", false),
            supportsWindNoise = sp.getBoolean("${prefix}sup_wnr", false),
            supports3dAudio = sp.getBoolean("${prefix}sup_3d", false),
            supportsBassBoostFeature = sp.getBoolean("${prefix}sup_bb", false),
            supportsVoiceEnhancer = sp.getBoolean("${prefix}sup_ve", false),
            supportsDualConnection = sp.getBoolean("${prefix}sup_dc", false),
            supportsEq = sp.getBoolean("${prefix}sup_eq", false),
            supportsGestures = sp.getBoolean("${prefix}sup_gest", false),
            lowLatencyEnabled = sp.getBoolean("${prefix}low_latency", false),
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
                rightLongPress = gestureFromName(sp.getString("${prefix}g_rl", null), TouchGestureAction.ANC_CYCLE)
            ),
            lastAckStatus = sp.getString("${prefix}last_ack", "") ?: "",
            lastSyncedAtMs = sp.getLong("${prefix}last_sync", 0L)
        )

        extendedDeviceStates[key] = loaded
        _extendedStates.value = extendedDeviceStates.toMap()
        return loaded
    }

    fun extendedStateFor(address: String): BudsExtendedState {
        val key = normAddr(address)
        if (key.isBlank()) return BudsExtendedState()
        extendedDeviceStates[key]?.let { return it }
        val ctx = appContextRef
        return if (ctx != null) loadExtendedState(ctx, key) else BudsExtendedState(address = key)
    }

    fun syncExtendedFeatures(context: Context, address: String) {
        val key = normAddr(address)
        if (key.isBlank()) return
        appContextRef = context.applicationContext
        loadExtendedState(context, key)

        scope.launch {
            extMutex.withLock {
                val ok = writeExtendedPackets(context.applicationContext, key, buildExtendedQueryPackets())
                if (ok) {
                    updateExtendedState(context, key) { it.copy(lastSyncedAtMs = System.currentTimeMillis()) }
                }
            }
        }
    }

    fun setLowLatency(context: Context, address: String, enabled: Boolean) {
        val key = normAddr(address)
        if (key.isBlank()) return
        updateExtendedState(context, key) { it.copy(lowLatencyEnabled = enabled) }
        sendExtendedFeaturePacket(context, key, FEATURE_LOW_LATENCY, enabled, "Low Latency")
    }

    fun setWindNoiseReduction(context: Context, address: String, enabled: Boolean) {
        val key = normAddr(address)
        if (key.isBlank()) return
        updateExtendedState(context, key) { it.copy(windNoiseReductionEnabled = enabled) }
        sendExtendedFeaturePacket(context, key, FEATURE_WIND_NOISE_REDUCTION, enabled, "Wind Noise Reduction")
    }

    fun set3dAudio(context: Context, address: String, enabled: Boolean) {
        val key = normAddr(address)
        if (key.isBlank()) return
        updateExtendedState(context, key) { it.copy(spatial3dAudioEnabled = enabled) }
        sendExtendedFeaturePacket(context, key, FEATURE_3D_AUDIO, enabled, "3D Audio")
    }

    fun setBassBoostFeature(context: Context, address: String, enabled: Boolean) {
        val key = normAddr(address)
        if (key.isBlank()) return
        updateExtendedState(context, key) { it.copy(bassBoostFeatureEnabled = enabled) }
        sendExtendedFeaturePacket(context, key, FEATURE_BASS_BOOST, enabled, "Bass Boost")
    }

    fun setVoiceEnhancer(context: Context, address: String, enabled: Boolean) {
        val key = normAddr(address)
        if (key.isBlank()) return
        updateExtendedState(context, key) { it.copy(voiceEnhancerEnabled = enabled) }

        scope.launch {
            extMutex.withLock {
                val frame = byteArrayOf(
                    0xAA.toByte(), 0x08, 0x00, 0x00, 0x07, 0x04, nextExtSeq(), 0x01, 0x00,
                    if (enabled) 0x01 else 0x00
                )
                val ok = writeExtendedPackets(context.applicationContext, key, listOf(frame))
                updateExtendedState(context, key) {
                    it.copy(
                        lastAckStatus = if (ok) {
                            "Voice Enhancer: ${if (enabled) "ON" else "OFF"}"
                        } else {
                            "Send failed"
                        }
                    )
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
        val safePreset = presetId.coerceIn(0, 5)
        val resolvedLabel = label ?: EqualizerPreset.fromId(safePreset)?.label ?: "Preset $safePreset"
        updateExtendedState(context, key) { it.copy(eqPreset = safePreset, eqPresetLabel = resolvedLabel) }

        scope.launch {
            extMutex.withLock {
                val setFrame = byteArrayOf(
                    0xAA.toByte(), 0x08, 0x00, 0x00, 0x06, 0x04, nextExtSeq(), 0x01, 0x00,
                    (safePreset and 0xFF).toByte()
                )
                val queryEqFrame = byteArrayOf(
                    0xAA.toByte(), 0x07, 0x00, 0x00, 0x0F, 0x01, nextExtSeq(), 0x00, 0x00
                )
                val ok = writeExtendedPackets(context.applicationContext, key, listOf(setFrame, queryEqFrame))
                updateExtendedState(context, key) {
                    it.copy(lastAckStatus = if (ok) "EQ: $resolvedLabel" else "Send failed")
                }
            }
        }
    }

    fun setGestures(context: Context, address: String, gestures: EarbudGestureConfig) {
        val key = normAddr(address)
        if (key.isBlank()) return
        updateExtendedState(context, key) { it.copy(gestures = gestures) }

        scope.launch {
            extMutex.withLock {
                val setFrame = byteArrayOf(
                    0xAA.toByte(), 0x20, 0x00, 0x00, 0x01, 0x04, nextExtSeq(), 0x19, 0x00, 0x06,
                    0x01, 0x01, 0x02, gestures.leftDoubleTap.code,
                    0x01, 0x03, gestures.leftTripleTap.code,
                    0x01, 0x04, gestures.leftLongPress.code,
                    0x02, 0x01, 0x02, gestures.rightDoubleTap.code,
                    0x02, 0x03, gestures.rightTripleTap.code,
                    0x02, 0x04, gestures.rightLongPress.code
                )
                val queryFrame = byteArrayOf(
                    0xAA.toByte(), 0x07, 0x00, 0x00, 0x08, 0x01, nextExtSeq(), 0x00, 0x00
                )
                val ok = writeExtendedPackets(context.applicationContext, key, listOf(setFrame, queryFrame))
                updateExtendedState(context, key) {
                    it.copy(lastAckStatus = if (ok) "Gestures updated" else "Send failed")
                }
            }
        }
    }

    private fun sendExtendedFeaturePacket(
        context: Context,
        address: String,
        featureId: Byte,
        enabled: Boolean,
        featureLabel: String
    ) {
        val key = normAddr(address)
        if (key.isBlank()) return
        scope.launch {
            extMutex.withLock {
                val frame = byteArrayOf(
                    0xAA.toByte(), 0x09, 0x00, 0x00, 0x03, 0x04, nextExtSeq(), 0x02, 0x00,
                    featureId, if (enabled) 0x01 else 0x00
                )
                val statusQuery = byteArrayOf(
                    0xAA.toByte(), 0x11, 0x00, 0x00, 0x0D, 0x01, nextExtSeq(), 0x0A, 0x00,
                    0x09, 0x05, 0x06, 0x09, 0x11, 0x1A, 0x1B, 0x1D, 0x26, 0x28
                )
                val ok = writeExtendedPackets(context.applicationContext, key, listOf(frame, statusQuery))
                updateExtendedState(context, key) {
                    it.copy(
                        lastAckStatus = if (ok) {
                            "$featureLabel: ${if (enabled) "ON" else "OFF"}"
                        } else {
                            "Send failed"
                        }
                    )
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun writeExtendedPackets(
        context: Context,
        address: String,
        packets: List<ByteArray>
    ): Boolean {
        val key = normAddr(address)
        appContextRef = context.applicationContext

        // 1. Reuse the active foreground stream if connected
        val streamEntry = activeStreams.entries.firstOrNull { it.key.equals(key, ignoreCase = true) }
        val socketEntry = activeSockets.entries.firstOrNull { it.key.equals(key, ignoreCase = true) }
        if (streamEntry != null && socketEntry?.value?.isConnected == true) {
            val sentOnLiveStream = runCatching {
                val out = streamEntry.value
                for (pkt in packets) {
                    out.write(pkt)
                    out.flush()
                    Log.d(DEBUG_TAG, "EXT_TX_LIVE[$key] ${pkt.toHex()}")
                    delay(100L)
                }
                true
            }.getOrDefault(false)
            if (sentOnLiveStream) {
                delay(300L)
                return true
            }
        }

        // 2. Fallback to a temporary vendor RFCOMM socket if no foreground stream is active
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val dev = runCatching { bm?.adapter?.getRemoteDevice(key) }.getOrNull() ?: return false
        val tempSocket = openVendorRfcommSocket(dev) ?: return false

        return try {
            val out = tempSocket.outputStream
            out.write(TX_HANDSHAKE)
            out.flush()
            delay(90L)
            for (pkt in packets) {
                out.write(pkt)
                out.flush()
                Log.d(DEBUG_TAG, "EXT_TX_TEMP[$key] ${pkt.toHex()}")
                delay(110L)
            }
            val input = tempSocket.inputStream
            val buf = ByteArray(256)
            val deadline = System.currentTimeMillis() + 650L
            while (System.currentTimeMillis() < deadline) {
                val avail = runCatching { input.available() }.getOrDefault(0)
                if (avail > 0) {
                    val read = runCatching { input.read(buf) }.getOrDefault(-1)
                    if (read > 0) {
                        parseExtendedProtocolFrames(key, buf, read)
                    }
                } else {
                    delay(50L)
                }
            }
            true
        } catch (err: Exception) {
            Log.d(DEBUG_TAG, "EXT_RFCOMM_ERR[$key]: ${err.message}")
            false
        } finally {
            runCatching { tempSocket.close() }
        }
    }

    private fun parseExtendedProtocolFrames(address: String, data: ByteArray, length: Int) {
        val key = normAddr(address)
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
            val payloadStart = i + 9

            when {
                cmdGroup == 0x00 && cmdId == 0x81 -> {
                    updateExtendedState(appContextRef, key) { it.copy(isProtocolSupported = true) }
                }

                cmdGroup == 0x03 && cmdId == 0x81 && payloadStart + 3 < frameEnd -> {
                    val b0 = data[payloadStart + 1].toInt() and 0xFF
                    val b1 = data[payloadStart + 2].toInt() and 0xFF
                    val b2 = data[payloadStart + 3].toInt() and 0xFF
                    val pidHex = "%02X%02X%02X".format(b2, b1, b0)
                    val hasVoiceEnhancer = pidHex in VOICE_ENHANCER_PRODUCT_IDS
                    updateExtendedState(appContextRef, key) { cur ->
                        cur.copy(
                            isProtocolSupported = true,
                            productIdHex = pidHex,
                            supportsVoiceEnhancer = hasVoiceEnhancer || cur.supportsVoiceEnhancer
                        )
                    }
                }

                cmdGroup == 0x07 && cmdId == 0x84 && payloadStart < frameEnd -> {
                    val status = data[payloadStart].toInt() and 0xFF
                    if (status == 0x00) {
                        updateExtendedState(appContextRef, key) {
                            it.copy(isProtocolSupported = true, supportsVoiceEnhancer = true)
                        }
                    }
                }

                cmdGroup == 0x0D && cmdId == 0x81 && payloadStart < frameEnd -> {
                    val count = data[payloadStart].toInt() and 0xFF
                    var idx = payloadStart + 1
                    var lowLat: Boolean? = null
                    var dualConn: Boolean? = null
                    var wnr: Boolean? = null
                    var d3: Boolean? = null
                    var bassBoost: Boolean? = null

                    var hasLowLat = false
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

                    updateExtendedState(appContextRef, key) { cur ->
                        cur.copy(
                            isProtocolSupported = true,
                            supportsLowLatency = hasLowLat || cur.supportsLowLatency,
                            supportsDualConnection = hasDualConn || cur.supportsDualConnection,
                            supportsWindNoise = hasWnr || cur.supportsWindNoise,
                            supports3dAudio = has3d || cur.supports3dAudio,
                            supportsBassBoostFeature = hasBassBoost || cur.supportsBassBoostFeature,
                            lowLatencyEnabled = lowLat ?: cur.lowLatencyEnabled,
                            dualConnectionEnabled = dualConn ?: cur.dualConnectionEnabled,
                            windNoiseReductionEnabled = wnr ?: cur.windNoiseReductionEnabled,
                            spatial3dAudioEnabled = d3 ?: cur.spatial3dAudioEnabled,
                            bassBoostFeatureEnabled = bassBoost ?: cur.bassBoostFeatureEnabled
                        )
                    }
                }

                cmdGroup == 0x0F && cmdId == 0x81 && frameEnd > payloadStart -> {
                    val preset = data[frameEnd - 1].toInt() and 0xFF
                    val label = EqualizerPreset.fromId(preset)?.label ?: "Preset $preset"
                    updateExtendedState(appContextRef, key) {
                        it.copy(
                            isProtocolSupported = true,
                            supportsEq = true,
                            eqPreset = preset,
                            eqPresetLabel = label
                        )
                    }
                }

                cmdGroup == 0x08 && cmdId == 0x81 && frameEnd > payloadStart -> {
                    val parsed = parseGestureTable(data, payloadStart, frameEnd)
                    updateExtendedState(appContextRef, key) {
                        it.copy(
                            isProtocolSupported = true,
                            supportsGestures = true,
                            gestures = parsed
                        )
                    }
                }
            }

            i = frameEnd
        }
    }

    private fun parseGestureTable(data: ByteArray, start: Int, end: Int): EarbudGestureConfig {
        var cur = EarbudGestureConfig()
        var idx = start
        while (idx + 3 < end) {
            val side = data[idx].toInt() and 0xFF
            val gestureType = data[idx + 2].toInt() and 0xFF
            val actionCode = data[idx + 3].toInt() and 0xFF
            val action = TouchGestureAction.fromCode(actionCode)
            val validSide = side == 0x01 || side == 0x02
            val validType = gestureType == 0x02 || gestureType == 0x03 || gestureType == 0x04
            if (validSide && validType && action != null) {
                cur = when {
                    side == 0x01 && gestureType == 0x02 -> cur.copy(leftDoubleTap = action)
                    side == 0x01 && gestureType == 0x03 -> cur.copy(leftTripleTap = action)
                    side == 0x01 && gestureType == 0x04 -> cur.copy(leftLongPress = action)
                    side == 0x02 && gestureType == 0x02 -> cur.copy(rightDoubleTap = action)
                    side == 0x02 && gestureType == 0x03 -> cur.copy(rightTripleTap = action)
                    side == 0x02 && gestureType == 0x04 -> cur.copy(rightLongPress = action)
                    else -> cur
                }
                idx += 4
            } else {
                idx++
            }
        }
        return cur
    }

    private fun gestureFromName(name: String?, fallback: TouchGestureAction): TouchGestureAction {
        if (name.isNullOrBlank()) return fallback
        return TouchGestureAction.entries.firstOrNull { it.name == name } ?: fallback
    }

    private fun updateExtendedState(
        context: Context?,
        address: String,
        transform: (BudsExtendedState) -> BudsExtendedState
    ) {
        val key = normAddr(address)
        if (key.isBlank()) return
        val prev = extendedDeviceStates[key] ?: BudsExtendedState(address = key)
        val next = transform(prev).copy(address = key)
        extendedDeviceStates[key] = next
        persistExtendedState(context, key, next)
        _extendedStates.value = extendedDeviceStates.toMap()
    }

    private fun persistExtendedState(context: Context?, key: String, st: BudsExtendedState) {
        val sp = extPrefs(context) ?: return
        val prefix = "dev_${key}_"
        sp.edit().apply {
            putBoolean("${prefix}has_data", true)
            putString("${prefix}pid", st.productIdHex)
            putBoolean("${prefix}proto_ok", st.isProtocolSupported)
            putBoolean("${prefix}sup_ll", st.supportsLowLatency)
            putBoolean("${prefix}sup_wnr", st.supportsWindNoise)
            putBoolean("${prefix}sup_3d", st.supports3dAudio)
            putBoolean("${prefix}sup_bb", st.supportsBassBoostFeature)
            putBoolean("${prefix}sup_ve", st.supportsVoiceEnhancer)
            putBoolean("${prefix}sup_dc", st.supportsDualConnection)
            putBoolean("${prefix}sup_eq", st.supportsEq)
            putBoolean("${prefix}sup_gest", st.supportsGestures)
            putBoolean("${prefix}low_latency", st.lowLatencyEnabled)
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
            putString("${prefix}last_ack", st.lastAckStatus)
            putLong("${prefix}last_sync", st.lastSyncedAtMs)
            apply()
        }
    }

    @SuppressLint("MissingPermission")
    private fun openVendorRfcommSocket(device: BluetoothDevice): BluetoothSocket? {
        runCatching {
            val s = device.createRfcommSocketToServiceRecord(HEYTAP_VENDOR_UUID)
            s.connect()
            return s
        }
        runCatching {
            val s = device.createInsecureRfcommSocketToServiceRecord(HEYTAP_VENDOR_UUID)
            s.connect()
            return s
        }
        runCatching {
            val s = device.createInsecureRfcommSocketToServiceRecord(SPP_UUID)
            s.connect()
            return s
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
            _telemetry.value = _telemetry.value.copy(
                connectionNote = "Connect earbuds/headphones first"
            )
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
        _connectedDevices.value = _connectedDevices.value.map { item ->
            val match = !targetAddress.isNullOrBlank() && item.address.equals(targetAddress, ignoreCase = true)
            item.copy(isRinging = ringing && match)
        }
        _telemetry.value = _telemetry.value.copy(
            isRinging = ringing && (targetAddress.isNullOrBlank() ||
                    _telemetry.value.address.equals(targetAddress, ignoreCase = true))
        )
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

        if (!targetAddress.isNullOrBlank()) {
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
        return runCatching {
            val m = BluetoothDevice::class.java.getMethod("isConnected")
            (m.invoke(device) as? Boolean) == true
        }.getOrDefault(false)
    }

    private fun readHfpBatteryLevel(device: BluetoothDevice): Int? {
        return runCatching {
            val m = BluetoothDevice::class.java.getMethod("getBatteryLevel")
            (m.invoke(device) as? Int)?.takeIf { it in 0..100 }
        }.getOrNull()
    }

    @SuppressLint("DiscouragedPrivateApi")
    private fun readIntMetadata(device: BluetoothDevice, key: Int): Int? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            val method = BluetoothDevice::class.java.getMethod("getMetadata", Int::class.javaPrimitiveType)
            val bytes = method.invoke(device, key) as? ByteArray ?: return null
            String(bytes, Charsets.UTF_8).trim().toIntOrNull()?.takeIf { it in 0..100 }
        }.getOrNull()
    }

    @SuppressLint("DiscouragedPrivateApi")
    private fun readBoolMetadata(device: BluetoothDevice, key: Int): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return runCatching {
            val method = BluetoothDevice::class.java.getMethod("getMetadata", Int::class.javaPrimitiveType)
            val bytes = method.invoke(device, key) as? ByteArray ?: return false
            String(bytes, Charsets.UTF_8).trim().equals("true", ignoreCase = true)
        }.getOrDefault(false)
    }

    private fun closeSocketFor(address: String) {
        runCatching { activeStreams.remove(address)?.close() }
        runCatching { activeSockets.remove(address)?.close() }
    }

    private fun closeAllSockets() {
        activeSockets.keys.toList().forEach { closeSocketFor(it) }
    }
}