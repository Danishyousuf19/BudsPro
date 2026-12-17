package com.personal.budspro.data

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.content.Intent
import android.os.Build
import com.personal.budspro.service.EarbudRfcommController

data class EarbudStatus(
    val deviceName: String,
    val unifiedBattery: Int? = null,
    val leftBattery: Int? = null,
    val rightBattery: Int? = null,
    val caseBattery: Int? = null,
    val isCharging: Boolean = false,
    val isConnected: Boolean = true,
    val isPreview: Boolean = false,
    val deviceType: AudioDeviceType = AudioDeviceType.TWS_EARBUDS
) {
    val hasSeparateRings: Boolean
        get() = leftBattery != null || rightBattery != null || caseBattery != null

    val singleRingLabel: String
        get() = when (deviceType) {
            AudioDeviceType.TWS_EARBUDS -> "Earbuds"
            AudioDeviceType.HEADPHONES -> "Headphones"
            AudioDeviceType.SPEAKER -> "Speaker"
        }
}

object EarbudBatteryExtractor {

    // Android BluetoothDevice untethered metadata constants
    private const val METADATA_UNTETHERED_LEFT_BATTERY = 10
    private const val METADATA_UNTETHERED_RIGHT_BATTERY = 11
    private const val METADATA_UNTETHERED_CASE_BATTERY = 12
    private const val METADATA_UNTETHERED_LEFT_CHARGING = 13
    private const val METADATA_UNTETHERED_RIGHT_CHARGING = 14
    private const val METADATA_UNTETHERED_CASE_CHARGING = 15

    @SuppressLint("MissingPermission")
    fun extract(device: BluetoothDevice?, intent: Intent? = null): EarbudStatus {
        val rawName = runCatching { device?.name }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }

        val intentBattery = intent
            ?.getIntExtra("android.bluetooth.device.extra.BATTERY_LEVEL", -1)
            ?.takeIf { it in 0..100 }

        val reflectedBattery = device?.let { readReflectedBattery(it) }
        val unified = intentBattery ?: reflectedBattery

        // Query untethered Left / Right / Case metadata when exposed by the OS Bluetooth stack
        val leftMeta = device?.let { readIntMetadata(it, METADATA_UNTETHERED_LEFT_BATTERY) }
        val rightMeta = device?.let { readIntMetadata(it, METADATA_UNTETHERED_RIGHT_BATTERY) }
        val caseMeta = device?.let { readIntMetadata(it, METADATA_UNTETHERED_CASE_BATTERY) }
        val anyCharging = device?.let {
            readBoolMetadata(it, METADATA_UNTETHERED_LEFT_CHARGING) ||
                    readBoolMetadata(it, METADATA_UNTETHERED_RIGHT_CHARGING) ||
                    readBoolMetadata(it, METADATA_UNTETHERED_CASE_CHARGING)
        } ?: false

        val vendorLevels = parseVendorAtCommand(intent)

        // Also check live RFCOMM telemetry if OS metadata didn't expose per-bud/case values
        val liveRfcomm = EarbudRfcommController.telemetry.value
        val rfcommMatchesDevice = rawName != null &&
                liveRfcomm.deviceName.equals(rawName, ignoreCase = true)

        val finalLeft = leftMeta ?: if (rfcommMatchesDevice) liveRfcomm.leftPercent else null
        val finalRight = rightMeta ?: if (rfcommMatchesDevice) liveRfcomm.rightPercent else null
        val finalCase = caseMeta ?: if (rfcommMatchesDevice) liveRfcomm.casePercent else null

        val hasSeparate = finalLeft != null || finalRight != null || finalCase != null
        val detectedType = AudioDeviceClassifier.classify(
            device = device,
            deviceName = rawName,
            hasSeparateBudsData = hasSeparate
        )

        val safeName = rawName ?: when (detectedType) {
            AudioDeviceType.HEADPHONES -> "Wireless Headphones"
            AudioDeviceType.SPEAKER -> "Bluetooth Speaker"
            AudioDeviceType.TWS_EARBUDS -> "Wireless Earbuds"
        }

        return EarbudStatus(
            deviceName = safeName,
            unifiedBattery = unified ?: vendorLevels.unified ?: finalLeft ?: finalRight,
            leftBattery = finalLeft,
            rightBattery = finalRight,
            caseBattery = finalCase,
            isCharging = anyCharging || vendorLevels.isCharging || (rfcommMatchesDevice && liveRfcomm.caseCharging),
            isConnected = true,
            isPreview = false,
            deviceType = detectedType
        )
    }

    @SuppressLint("DiscouragedPrivateApi")
    private fun readReflectedBattery(device: BluetoothDevice): Int? {
        return runCatching {
            val method = BluetoothDevice::class.java.getMethod("getBatteryLevel")
            val level = method.invoke(device) as? Int
            level?.takeIf { it in 0..100 }
        }.getOrNull()
    }

    @SuppressLint("DiscouragedPrivateApi")
    private fun readIntMetadata(device: BluetoothDevice, key: Int): Int? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            val method = BluetoothDevice::class.java.getMethod(
                "getMetadata",
                Int::class.javaPrimitiveType
            )
            val bytes = method.invoke(device, key) as? ByteArray ?: return null
            String(bytes, Charsets.UTF_8).trim().toIntOrNull()?.takeIf { it in 0..100 }
        }.getOrNull()
    }

    @SuppressLint("DiscouragedPrivateApi")
    private fun readBoolMetadata(device: BluetoothDevice, key: Int): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return runCatching {
            val method = BluetoothDevice::class.java.getMethod(
                "getMetadata",
                Int::class.javaPrimitiveType
            )
            val bytes = method.invoke(device, key) as? ByteArray ?: return false
            String(bytes, Charsets.UTF_8).trim().equals("true", ignoreCase = true)
        }.getOrDefault(false)
    }

    private data class VendorLevels(
        val unified: Int? = null,
        val isCharging: Boolean = false
    )

    private fun parseVendorAtCommand(intent: Intent?): VendorLevels {
        if (intent == null) return VendorLevels()
        val cmd = intent.getStringExtra(BluetoothHeadset.EXTRA_VENDOR_SPECIFIC_HEADSET_EVENT_CMD)
            ?: return VendorLevels()
        if (!cmd.contains("IPHONEACCEV", ignoreCase = true)) return VendorLevels()

        val args = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra(
                BluetoothHeadset.EXTRA_VENDOR_SPECIFIC_HEADSET_EVENT_ARGS,
                Array<Any>::class.java
            )
        } else {
            @Suppress("DEPRECATION")
            intent.getSerializableExtra(BluetoothHeadset.EXTRA_VENDOR_SPECIFIC_HEADSET_EVENT_ARGS) as? Array<*>
        } ?: return VendorLevels()

        var unifiedFromAt: Int? = null
        var charging = false
        var i = 1
        while (i + 1 < args.size) {
            val key = args[i]?.toString()?.toIntOrNull()
            val value = args[i + 1]?.toString()?.toIntOrNull()
            if (key == 1 && value != null && value in 0..9) {
                unifiedFromAt = ((value + 1) * 10).coerceIn(0, 100)
            } else if (key == 2 && value != null) {
                charging = value == 1
            }
            i += 2
        }

        return VendorLevels(unified = unifiedFromAt, isCharging = charging)
    }
}