package com.personal.budspro.service

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.companion.AssociationInfo
import android.companion.CompanionDeviceService
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import com.personal.budspro.data.AudioDeviceClassifier
import com.personal.budspro.data.EarbudBatteryExtractor
import com.personal.budspro.data.EarbudStatus
import com.personal.budspro.data.PopupSettingsRepository
import com.personal.budspro.overlay.PopupOverlayManager

@RequiresApi(Build.VERSION_CODES.S)
class EarbudPresenceService : CompanionDeviceService() {

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onDeviceAppeared(address: String) {
        handleDeviceAppeared(address)
    }

    override fun onDeviceAppeared(associationInfo: AssociationInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val address = associationInfo.deviceMacAddress?.toString()
            if (!address.isNullOrBlank()) {
                handleDeviceAppeared(address)
            }
        }
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onDeviceDisappeared(address: String) {
        PopupOverlayManager.dismiss()
    }

    override fun onDeviceDisappeared(associationInfo: AssociationInfo) {
        PopupOverlayManager.dismiss()
    }

    @SuppressLint("MissingPermission")
    private fun handleDeviceAppeared(address: String) {
        val repo = PopupSettingsRepository(this)
        val config = repo.load()
        if (!config.selectedDeviceAddress.isNullOrBlank() &&
            !address.equals(config.selectedDeviceAddress, ignoreCase = true)
        ) {
            return
        }

        val bluetoothManager = getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val device = runCatching {
            bluetoothManager?.adapter?.getRemoteDevice(address)
        }.getOrNull()

        val status = if (device != null) {
            EarbudBatteryExtractor.extract(device, null)
        } else {
            val fallbackName = config.selectedDeviceName ?: "Wireless Earbuds"
            EarbudStatus(
                deviceName = fallbackName,
                isConnected = true,
                isPreview = false,
                deviceType = AudioDeviceClassifier.classify(
                    device = null,
                    deviceName = fallbackName,
                    hasSeparateBudsData = false
                )
            )
        }

        PopupOverlayManager.show(applicationContext, status, address)
    }
}