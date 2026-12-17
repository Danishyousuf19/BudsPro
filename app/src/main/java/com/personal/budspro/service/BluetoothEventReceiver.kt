package com.personal.budspro.service

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.personal.budspro.data.EarbudBatteryExtractor
import com.personal.budspro.data.EarbudStatus
import com.personal.budspro.data.FastPairBatteryRepository
import com.personal.budspro.data.PopupSettingsRepository
import com.personal.budspro.overlay.PopupOverlayManager

class BluetoothEventReceiver : BroadcastReceiver() {

    @SuppressLint("MissingPermission")
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (!hasBluetoothPermission(context)) return

        val device: BluetoothDevice = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        } ?: return

        val config = PopupSettingsRepository(context).load()
        val selectedAddress = config.selectedDeviceAddress
        if (!selectedAddress.isNullOrBlank() &&
            !device.address.equals(selectedAddress, ignoreCase = true)
        ) {
            return
        }

        when (action) {
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                val devName = runCatching { device.name }.getOrNull()
                FastPairBatteryRepository.clear(devName)
                EarbudRfcommController.stopForegroundMonitoring(context.applicationContext)
                if (PopupOverlayManager.isShowingFor(device.address)) {
                    PopupOverlayManager.dismiss()
                }
            }

            BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED,
            BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED -> {
                val state = intent.getIntExtra(
                    BluetoothProfile.EXTRA_STATE,
                    BluetoothProfile.STATE_DISCONNECTED
                )
                if (state == BluetoothProfile.STATE_CONNECTED) {
                    triggerPopupIfNotDebounced(context, device, intent)
                } else if (state == BluetoothProfile.STATE_DISCONNECTED) {
                    val devName = runCatching { device.name }.getOrNull()
                    FastPairBatteryRepository.clear(devName)
                }
            }

            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                val majorClass = runCatching { device.bluetoothClass?.majorDeviceClass }.getOrNull()
                val isAudioDevice = majorClass == BluetoothClass.Device.Major.AUDIO_VIDEO ||
                        majorClass == BluetoothClass.Device.Major.UNCATEGORIZED
                if (isAudioDevice) {
                    triggerPopupIfNotDebounced(context, device, intent)
                }
            }

            "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED" -> {
                if (PopupOverlayManager.isShowingFor(device.address)) {
                    val updatedStatus = buildMergedStatus(device, intent)
                    PopupOverlayManager.show(context.applicationContext, updatedStatus, device.address)
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun triggerPopupIfNotDebounced(
        context: Context,
        device: BluetoothDevice,
        intent: Intent
    ) {
        val now = SystemClock.elapsedRealtime()
        val address = device.address ?: return
        if (address.equals(lastTriggeredAddress, ignoreCase = true) &&
            now - lastTriggeredAtMs < 4500L
        ) {
            return
        }
        lastTriggeredAddress = address
        lastTriggeredAtMs = now

        EarbudRfcommController.connectAndQuery(context.applicationContext, address)
        val status = buildMergedStatus(device, intent)
        FastPairBatteryRepository.markPopupShown()
        PopupOverlayManager.show(context.applicationContext, status, address)
    }

    @SuppressLint("MissingPermission")
    private fun buildMergedStatus(device: BluetoothDevice, intent: Intent): EarbudStatus {
        val baseStatus = EarbudBatteryExtractor.extract(device, intent)
        val deviceName = runCatching { device.name }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: baseStatus.deviceName

        val liveRfcomm = EarbudRfcommController.getCachedTelemetry(device.address, deviceName)
        val fastPair = FastPairBatteryRepository.resolveReadings(device, deviceName)

        val hasTelemetry = liveRfcomm != null || fastPair != null
        val left = if (hasTelemetry) (liveRfcomm?.leftPercent ?: fastPair?.left) else baseStatus.leftBattery
        val right = if (hasTelemetry) (liveRfcomm?.rightPercent ?: fastPair?.right) else baseStatus.rightBattery
        val caseBat = if (hasTelemetry) (liveRfcomm?.casePercent ?: fastPair?.case) else baseStatus.caseBattery

        return baseStatus.copy(
            deviceName = deviceName,
            leftBattery = left,
            rightBattery = right,
            caseBattery = caseBat,
            isCharging = (liveRfcomm?.caseCharging == true) ||
                    (fastPair?.isCharging ?: baseStatus.isCharging)
        )
    }

    private fun hasBluetoothPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    companion object {
        @Volatile
        private var lastTriggeredAddress: String? = null

        @Volatile
        private var lastTriggeredAtMs: Long = 0L
    }
}