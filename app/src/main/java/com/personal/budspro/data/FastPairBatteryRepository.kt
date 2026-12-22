package com.personal.budspro.data

import android.bluetooth.BluetoothDevice
import android.os.SystemClock
import java.util.concurrent.ConcurrentHashMap

data class ParsedBatteryReadings(
    val left: Int? = null,
    val right: Int? = null,
    val case: Int? = null,
    val isCharging: Boolean = false,
    val updatedAtElapsedMs: Long = SystemClock.elapsedRealtime()
) {
    fun hasAnySeparate(): Boolean = left != null || right != null || case != null
}

object FastPairBatteryRepository {

    private const val METADATA_UNTETHERED_LEFT_BATTERY = 10
    private const val METADATA_UNTETHERED_RIGHT_BATTERY = 11
    private const val METADATA_UNTETHERED_CASE_BATTERY = 12
    private const val METADATA_UNTETHERED_LEFT_CHARGING = 13
    private const val METADATA_UNTETHERED_RIGHT_CHARGING = 14
    private const val METADATA_UNTETHERED_CASE_CHARGING = 15

    private const val CACHE_TTL_MS = 30_000L
    private const val POPUP_COOLDOWN_MS = 30_000L

    private data class GlobalBatteryEntry(
        val deviceKey: String,
        val readings: ParsedBatteryReadings
    )

    private val readingsByName = ConcurrentHashMap<String, ParsedBatteryReadings>()

    @Volatile
    private var lastGlobalEntry: GlobalBatteryEntry? = null

    @Volatile
    private var lastPopupTriggerElapsedMs: Long = 0L

    fun updateFromNotification(deviceTitle: String?, readings: ParsedBatteryReadings) {
        if (!readings.hasAnySeparate()) return
        val key = normalizeName(deviceTitle)
        if (key.isNotEmpty()) {
            readingsByName[key] = readings
        }
        lastGlobalEntry = GlobalBatteryEntry(deviceKey = key, readings = readings)
    }

    fun clear(deviceName: String? = null) {
        if (deviceName.isNullOrBlank()) {
            lastGlobalEntry = null
            readingsByName.clear()
        } else {
            val key = normalizeName(deviceName)
            if (key.isNotEmpty()) {
                readingsByName.remove(key)
                val currentGlobal = lastGlobalEntry
                if (currentGlobal != null &&
                    (currentGlobal.deviceKey == key || currentGlobal.deviceKey.isEmpty())
                ) {
                    lastGlobalEntry = null
                }
            }
        }
    }

    fun shouldTriggerPopupForNotification(): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (now - lastPopupTriggerElapsedMs < POPUP_COOLDOWN_MS) return false
        lastPopupTriggerElapsedMs = now
        return true
    }

    fun markPopupShown() {
        lastPopupTriggerElapsedMs = SystemClock.elapsedRealtime()
    }

    fun resolveReadings(device: BluetoothDevice?, deviceName: String?): ParsedBatteryReadings? {
        val now = SystemClock.elapsedRealtime()

        val key = normalizeName(deviceName)
        if (key.isNotEmpty()) {
            val cached = readingsByName[key]
            if (cached != null) {
                if (now - cached.updatedAtElapsedMs <= CACHE_TTL_MS) {
                    return cached
                } else {
                    readingsByName.remove(key, cached)
                }
            }
        }

        if (device != null) {
            val meta = readFromSystemMetadata(device)
            if (meta != null && meta.hasAnySeparate()) {
                if (key.isNotEmpty()) readingsByName[key] = meta
                return meta
            }
        }

        val globalEntry = lastGlobalEntry
        if (globalEntry != null &&
            now - globalEntry.readings.updatedAtElapsedMs <= CACHE_TTL_MS &&
            (globalEntry.deviceKey.isEmpty() || key.isEmpty() || globalEntry.deviceKey == key)
        ) {
            return globalEntry.readings
        }

        return null
    }

    private fun readFromSystemMetadata(device: BluetoothDevice): ParsedBatteryReadings? {
        return runCatching {
            val method = BluetoothDevice::class.java.getMethod("getMetadata", Int::class.javaPrimitiveType)

            fun readInt(key: Int): Int? {
                val bytes = method.invoke(device, key) as? ByteArray ?: return null
                return bytes.toString(Charsets.UTF_8).trim().toIntOrNull()?.takeIf { it in 0..100 }
            }

            fun readBool(key: Int): Boolean {
                val bytes = method.invoke(device, key) as? ByteArray ?: return false
                return bytes.toString(Charsets.UTF_8).trim().equals("true", ignoreCase = true)
            }

            val left = readInt(METADATA_UNTETHERED_LEFT_BATTERY)
            val right = readInt(METADATA_UNTETHERED_RIGHT_BATTERY)
            val caseBat = readInt(METADATA_UNTETHERED_CASE_BATTERY)
            val charging = readBool(METADATA_UNTETHERED_LEFT_CHARGING) ||
                    readBool(METADATA_UNTETHERED_RIGHT_CHARGING) ||
                    readBool(METADATA_UNTETHERED_CASE_CHARGING)

            ParsedBatteryReadings(
                left = left,
                right = right,
                case = caseBat,
                isCharging = charging
            )
        }.getOrNull()
    }

    private fun normalizeName(raw: String?): String {
        return raw?.lowercase()?.replace(Regex("[^a-z0-9]"), "") ?: ""
    }
}