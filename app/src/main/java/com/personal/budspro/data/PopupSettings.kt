package com.personal.budspro.data

import android.content.Context

data class PopupConfig(
    val widthPercent: Float = 0.92f,
    val heightDp: Int = 260,
    val cornerRadiusDp: Int = 42,
    val selectedDeviceAddress: String? = null,
    val selectedDeviceName: String? = null,
    val glassThemeName: String = "AMOLED"
)

class PopupSettingsRepository(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        "earbuds_popup_prefs",
        Context.MODE_PRIVATE
    )

    fun load(): PopupConfig {
        return PopupConfig(
            widthPercent = prefs.getFloat(KEY_WIDTH_PERCENT, 0.92f).coerceIn(0.70f, 0.96f),
            heightDp = prefs.getInt(KEY_HEIGHT_DP, 260).coerceIn(190, 340),
            cornerRadiusDp = prefs.getInt(KEY_CORNER_RADIUS_DP, 42).coerceIn(12, 42),
            selectedDeviceAddress = prefs.getString(KEY_DEVICE_ADDRESS, null),
            selectedDeviceName = prefs.getString(KEY_DEVICE_NAME, null),
            glassThemeName = prefs.getString(KEY_GLASS_THEME, "AMOLED") ?: "AMOLED"
        )
    }

    fun saveConfig(
        widthPercent: Float,
        heightDp: Int,
        cornerRadiusDp: Int
    ) {
        prefs.edit()
            .putFloat(KEY_WIDTH_PERCENT, widthPercent.coerceIn(0.70f, 0.96f))
            .putInt(KEY_HEIGHT_DP, heightDp.coerceIn(190, 340))
            .putInt(KEY_CORNER_RADIUS_DP, cornerRadiusDp.coerceIn(12, 42))
            .apply()
    }

    fun saveSelectedDevice(address: String?, name: String?) {
        prefs.edit()
            .putString(KEY_DEVICE_ADDRESS, address)
            .putString(KEY_DEVICE_NAME, name)
            .apply()
    }

    fun saveGlassTheme(themeName: String) {
        prefs.edit()
            .putString(KEY_GLASS_THEME, themeName)
            .apply()
    }

    fun resetDefaults() {
        val current = load()
        prefs.edit()
            .putFloat(KEY_WIDTH_PERCENT, 0.92f)
            .putInt(KEY_HEIGHT_DP, 260)
            .putInt(KEY_CORNER_RADIUS_DP, 42)
            .putString(KEY_DEVICE_ADDRESS, current.selectedDeviceAddress)
            .putString(KEY_DEVICE_NAME, current.selectedDeviceName)
            .putString(KEY_GLASS_THEME, current.glassThemeName)
            .apply()
    }

    companion object {
        private const val KEY_WIDTH_PERCENT = "width_percent"
        private const val KEY_HEIGHT_DP = "height_dp"
        private const val KEY_CORNER_RADIUS_DP = "corner_radius_dp"
        private const val KEY_DEVICE_ADDRESS = "selected_device_address"
        private const val KEY_DEVICE_NAME = "selected_device_name"
        private const val KEY_GLASS_THEME = "glass_theme_name"
    }
}