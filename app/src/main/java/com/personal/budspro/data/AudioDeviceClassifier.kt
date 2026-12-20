package com.personal.budspro.data

import android.annotation.SuppressLint
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice

enum class AudioDeviceType {
    TWS_EARBUDS,
    HEADPHONES,
    SPEAKER
}

object AudioDeviceClassifier {

    private val HEADPHONE_KEYWORDS = listOf(
        "headphone", "headset", "wh-", "qc35", "qc45", "quietcomfort",
        "major", "monitor", "momentum", "studio", "solo", "crusher",
        "rockerz", "nirvana", "tune", "live", "tour", "space", "life q"
    )

    private val SPEAKER_KEYWORDS = listOf(
        "speaker", "soundbar", "boom", "flip", "charge", "pulse",
        "go ", "clip", "xtreme", "wonderboom", "megaboom", "stone", "echo"
    )

    private val TWS_KEYWORDS = listOf(
        "buds", "airpods", "pods", "enco", "ear", "freebuds",
        "liberty", "dot", "beam", "nothing ear", "wf-", "galaxy buds",
        "t310", "realme", "tws", "oneplus", "oppo", "nord", "vivo",
        "soundcore", "jbl", "boat", "boult", "qcy", "haylou", "edifier",
        "baseus", "soundpeats", "jabra", "pixel buds"
    )

    @SuppressLint("MissingPermission")
    fun classify(
        device: BluetoothDevice?,
        deviceName: String?,
        hasSeparateBudsData: Boolean = false
    ): AudioDeviceType {
        if (hasSeparateBudsData) return AudioDeviceType.TWS_EARBUDS

        val lowerName = (deviceName ?: runCatching { device?.name }.getOrNull())
            ?.lowercase()
            .orEmpty()

        if (SPEAKER_KEYWORDS.any { lowerName.contains(it) }) {
            return AudioDeviceType.SPEAKER
        }
        if (HEADPHONE_KEYWORDS.any { lowerName.contains(it) }) {
            return AudioDeviceType.HEADPHONES
        }
        if (TWS_KEYWORDS.any { lowerName.contains(it) }) {
            return AudioDeviceType.TWS_EARBUDS
        }

        val devClass = runCatching { device?.bluetoothClass?.deviceClass }.getOrNull()
        return when (devClass) {
            BluetoothClass.Device.AUDIO_VIDEO_LOUDSPEAKER,
            BluetoothClass.Device.AUDIO_VIDEO_PORTABLE_AUDIO,
            BluetoothClass.Device.AUDIO_VIDEO_HIFI_AUDIO -> AudioDeviceType.SPEAKER

            BluetoothClass.Device.AUDIO_VIDEO_HEADPHONES -> AudioDeviceType.HEADPHONES

            // Most TWS earbuds report WEARABLE_HEADSET; if they only expose 1 battery,
            // the UI will still show a single clean ring labeled "Battery"
            else -> AudioDeviceType.HEADPHONES
        }
    }
}