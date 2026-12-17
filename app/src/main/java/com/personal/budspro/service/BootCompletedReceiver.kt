package com.personal.budspro.service

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.companion.CompanionDeviceManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.personal.budspro.data.PopupSettingsRepository

class BootCompletedReceiver : BroadcastReceiver() {

    @SuppressLint("MissingPermission")
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_LOCKED_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        val config = PopupSettingsRepository(context).load()
        val savedAddress = config.selectedDeviceAddress

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                val cdm = context.getSystemService(Context.COMPANION_DEVICE_SERVICE) as? CompanionDeviceManager
                    ?: return

                if (!savedAddress.isNullOrBlank()) {
                    cdm.startObservingDevicePresence(savedAddress)
                } else {
                    // If "Any" device is selected, observe all paired Bluetooth devices
                    val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                    bm?.adapter?.bondedDevices?.forEach { device ->
                        device.address?.let { addr ->
                            runCatching { cdm.startObservingDevicePresence(addr) }
                        }
                    }
                }
            }
        }
    }
}