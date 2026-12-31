package com.personal.budspro.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class GlassMaterialPreset(val id: String, val label: String, val subtitle: String) {
    REALISTIC("realistic", "Realistic", "Liquid Glass"),
    NATURAL("natural", "Natural", "Balanced Frost"),
    SOFT("soft", "Soft", "Matte Mist");

    companion object {
        fun fromId(id: String?): GlassMaterialPreset =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: REALISTIC
    }
}

enum class AppThemeMode(val id: String, val label: String) {
    AUTO("auto", "Auto"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    fun resolveDark(systemIsDark: Boolean): Boolean = when (this) {
        AUTO -> systemIsDark
        DARK -> true
        LIGHT -> false
    }

    companion object {
        fun fromId(id: String?): AppThemeMode = when (id?.lowercase()) {
            "system", "auto" -> AUTO
            "light" -> LIGHT
            "dark" -> DARK
            else -> AUTO
        }
    }
}

data class PopupConfig(
    val widthPercent: Float = 0.92f,
    val heightDp: Int = 260,
    val cornerRadiusDp: Int = 42,
    val selectedDeviceAddress: String? = null,
    val selectedDeviceName: String? = null,
    val glassThemeName: String = "REALISTIC"
)

data class GlassTuningConfig(
    val themeMode: AppThemeMode = AppThemeMode.AUTO,
    val materialPreset: GlassMaterialPreset = GlassMaterialPreset.REALISTIC,
    val enableRealTimeBlur: Boolean = true,
    val blurRadiusDp: Float = 28f,
    val saturation: Float = 1.90f,
    /** Negative value means "use materialPreset default". */
    val cardOpacityOverride: Float = -1f,
    val modalOpacityOverride: Float = -1f,
    val popupOpacityOverride: Float = -1f,
    val borderAlphaOverride: Float = -1f,
    val specularAlphaOverride: Float = -1f,
    val cardCornerRadiusDp: Float = 24f,
    val nestedCornerRadiusDp: Float = 16f,
    val cardPaddingDp: Float = 18f,
    val cardSpacingDp: Float = 14f,
    val orbCount: Int = 4,
    val orbIntensity: Float = 0.60f,
    val orbDriftEnabled: Boolean = true,
    val useGlassToast: Boolean = true
) {
    fun defaultCardOpacity(isDark: Boolean): Float = when (materialPreset) {
        GlassMaterialPreset.REALISTIC -> if (isDark) 0.42f else 0.56f
        GlassMaterialPreset.NATURAL -> if (isDark) 0.58f else 0.70f
        GlassMaterialPreset.SOFT -> if (isDark) 0.78f else 0.86f
    }

    fun defaultModalOpacity(isDark: Boolean): Float = when (materialPreset) {
        GlassMaterialPreset.REALISTIC -> if (isDark) 0.68f else 0.78f
        GlassMaterialPreset.NATURAL -> if (isDark) 0.80f else 0.88f
        GlassMaterialPreset.SOFT -> if (isDark) 0.92f else 0.95f
    }

    fun defaultPopupOpacity(isDark: Boolean): Float = when (materialPreset) {
        GlassMaterialPreset.REALISTIC -> if (isDark) 0.97f else 0.93f
        GlassMaterialPreset.NATURAL -> if (isDark) 0.97f else 0.94f
        GlassMaterialPreset.SOFT -> if (isDark) 0.98f else 0.95f
    }

    fun defaultBorderAlpha(isDark: Boolean): Float = when (materialPreset) {
        GlassMaterialPreset.REALISTIC -> if (isDark) 0.18f else 0.88f
        GlassMaterialPreset.NATURAL -> if (isDark) 0.12f else 0.82f
        GlassMaterialPreset.SOFT -> if (isDark) 0.08f else 0.68f
    }

    fun defaultSpecularAlpha(isDark: Boolean): Float = when (materialPreset) {
        GlassMaterialPreset.REALISTIC -> if (isDark) 0.30f else 0.95f
        GlassMaterialPreset.NATURAL -> if (isDark) 0.16f else 0.85f
        GlassMaterialPreset.SOFT -> if (isDark) 0.08f else 0.65f
    }

    fun resolvedCardOpacity(isDark: Boolean): Float =
        if (cardOpacityOverride >= 0f) cardOpacityOverride.coerceIn(0.10f, 0.98f)
        else defaultCardOpacity(isDark)

    fun resolvedModalOpacity(isDark: Boolean): Float =
        if (modalOpacityOverride >= 0f) modalOpacityOverride.coerceIn(0.20f, 0.98f)
        else defaultModalOpacity(isDark)

    fun resolvedPopupOpacity(isDark: Boolean): Float =
        if (popupOpacityOverride >= 0f) popupOpacityOverride.coerceIn(0.20f, 0.98f)
        else defaultPopupOpacity(isDark)

    fun resolvedBorderAlpha(isDark: Boolean): Float =
        if (borderAlphaOverride >= 0f) borderAlphaOverride.coerceIn(0.0f, 1.0f)
        else defaultBorderAlpha(isDark)

    fun resolvedSpecularAlpha(isDark: Boolean): Float =
        if (specularAlphaOverride >= 0f) specularAlphaOverride.coerceIn(0.0f, 1.0f)
        else defaultSpecularAlpha(isDark)

    fun withPresetDefaults(preset: GlassMaterialPreset): GlassTuningConfig {
        val (blur, sat) = when (preset) {
            GlassMaterialPreset.REALISTIC -> 28f to 1.90f
            GlassMaterialPreset.NATURAL -> 20f to 1.60f
            GlassMaterialPreset.SOFT -> 12f to 1.25f
        }
        return copy(
            materialPreset = preset,
            blurRadiusDp = blur,
            saturation = sat,
            cardOpacityOverride = -1f,
            modalOpacityOverride = -1f,
            popupOpacityOverride = -1f,
            borderAlphaOverride = -1f,
            specularAlphaOverride = -1f
        )
    }

    fun toExportText(): String = buildString {
        appendLine("BudsPro v3.1.0.0 Glass Tuning Values")
        appendLine("themeMode = ${themeMode.id}")
        appendLine("materialPreset = ${materialPreset.id}")
        appendLine("enableRealTimeBlur = $enableRealTimeBlur")
        appendLine("blurRadiusDp = ${"%.1f".format(blurRadiusDp)}")
        appendLine("saturation = ${"%.2f".format(saturation)}")
        appendLine("cardOpacity = ${"%.2f".format(if (cardOpacityOverride >= 0f) cardOpacityOverride else -1f)} (dark=${"%.2f".format(resolvedCardOpacity(true))}, light=${"%.2f".format(resolvedCardOpacity(false))})")
        appendLine("modalOpacity = ${"%.2f".format(if (modalOpacityOverride >= 0f) modalOpacityOverride else -1f)} (dark=${"%.2f".format(resolvedModalOpacity(true))}, light=${"%.2f".format(resolvedModalOpacity(false))})")
        appendLine("popupOpacity = ${"%.2f".format(if (popupOpacityOverride >= 0f) popupOpacityOverride else -1f)} (dark=${"%.2f".format(resolvedPopupOpacity(true))}, light=${"%.2f".format(resolvedPopupOpacity(false))})")
        appendLine("borderAlpha = ${"%.2f".format(if (borderAlphaOverride >= 0f) borderAlphaOverride else -1f)} (dark=${"%.2f".format(resolvedBorderAlpha(true))}, light=${"%.2f".format(resolvedBorderAlpha(false))})")
        appendLine("specularAlpha = ${"%.2f".format(if (specularAlphaOverride >= 0f) specularAlphaOverride else -1f)} (dark=${"%.2f".format(resolvedSpecularAlpha(true))}, light=${"%.2f".format(resolvedSpecularAlpha(false))})")
        appendLine("cardCornerRadiusDp = ${"%.1f".format(cardCornerRadiusDp)}")
        appendLine("nestedCornerRadiusDp = ${"%.1f".format(nestedCornerRadiusDp)}")
        appendLine("cardPaddingDp = ${"%.1f".format(cardPaddingDp)}")
        appendLine("cardSpacingDp = ${"%.1f".format(cardSpacingDp)}")
        appendLine("orbCount = $orbCount")
        appendLine("orbIntensity = ${"%.2f".format(orbIntensity)}")
        appendLine("orbDriftEnabled = $orbDriftEnabled")
        appendLine("useGlassToast = $useGlassToast")
    }.trimEnd()
}

class PopupSettingsRepository(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    init {
        if (!_initialized) {
            _initialized = true
            _glassConfigFlow.value = loadGlassConfig()
        }
    }

    fun load(): PopupConfig {
        return PopupConfig(
            widthPercent = prefs.getFloat(KEY_WIDTH_PERCENT, 0.92f).coerceIn(0.70f, 0.96f),
            heightDp = prefs.getInt(KEY_HEIGHT_DP, 260).coerceIn(190, 340),
            cornerRadiusDp = prefs.getInt(KEY_CORNER_RADIUS_DP, 42).coerceIn(12, 42),
            selectedDeviceAddress = prefs.getString(KEY_DEVICE_ADDRESS, null),
            selectedDeviceName = prefs.getString(KEY_DEVICE_NAME, null),
            glassThemeName = prefs.getString(KEY_GLASS_THEME, "REALISTIC") ?: "REALISTIC"
        )
    }

    fun loadGlassConfig(): GlassTuningConfig {
        val preset = GlassMaterialPreset.REALISTIC
        return GlassTuningConfig(
            themeMode = AppThemeMode.fromId(prefs.getString(KEY_THEME_MODE, AppThemeMode.AUTO.id)),
            materialPreset = preset,
            enableRealTimeBlur = true,
            blurRadiusDp = 28f,
            saturation = 1.90f,
            cardOpacityOverride = -1f,
            modalOpacityOverride = -1f,
            popupOpacityOverride = -1f,
            borderAlphaOverride = -1f,
            specularAlphaOverride = -1f,
            cardCornerRadiusDp = 24f,
            nestedCornerRadiusDp = 16f,
            cardPaddingDp = 18f,
            cardSpacingDp = 14f,
            orbCount = 4,
            orbIntensity = 0.60f,
            orbDriftEnabled = true,
            useGlassToast = true
        )
    }

    fun saveGlassConfig(config: GlassTuningConfig) {
        prefs.edit()
            .putString(KEY_THEME_MODE, config.themeMode.id)
            .putString(KEY_GLASS_PRESET, config.materialPreset.id)
            .putString(KEY_GLASS_THEME, config.materialPreset.name)
            .putBoolean(KEY_ENABLE_BLUR, config.enableRealTimeBlur)
            .putFloat(KEY_BLUR_RADIUS_DP, config.blurRadiusDp.coerceIn(0f, 40f))
            .putFloat(KEY_SATURATION, config.saturation.coerceIn(1.0f, 2.5f))
            .putFloat(KEY_CARD_OPACITY, config.cardOpacityOverride)
            .putFloat(KEY_MODAL_OPACITY, config.modalOpacityOverride)
            .putFloat(KEY_POPUP_OPACITY, config.popupOpacityOverride)
            .putFloat(KEY_BORDER_ALPHA, config.borderAlphaOverride)
            .putFloat(KEY_SPECULAR_ALPHA, config.specularAlphaOverride)
            .putFloat(KEY_CARD_CORNER_DP, config.cardCornerRadiusDp.coerceIn(12f, 36f))
            .putFloat(KEY_NESTED_CORNER_DP, config.nestedCornerRadiusDp.coerceIn(8f, 28f))
            .putFloat(KEY_CARD_PADDING_DP, config.cardPaddingDp.coerceIn(10f, 26f))
            .putFloat(KEY_CARD_SPACING_DP, config.cardSpacingDp.coerceIn(6f, 24f))
            .putInt(KEY_ORB_COUNT, config.orbCount)
            .putFloat(KEY_ORB_INTENSITY, config.orbIntensity.coerceIn(0f, 1.8f))
            .putBoolean(KEY_ORB_DRIFT, config.orbDriftEnabled)
            .putBoolean(KEY_USE_GLASS_TOAST, config.useGlassToast)
            .apply()
        _glassConfigFlow.value = config
    }

    fun updateThemeMode(mode: AppThemeMode) {
        val updated = loadGlassConfig().copy(themeMode = mode)
        saveGlassConfig(updated)
    }

    fun resetGlassDefaults() {
        val currentTheme = loadGlassConfig().themeMode
        saveGlassConfig(GlassTuningConfig(themeMode = currentTheme))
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
        private const val PREFS_NAME = "earbuds_popup_prefs"
        private const val KEY_WIDTH_PERCENT = "width_percent"
        private const val KEY_HEIGHT_DP = "height_dp"
        private const val KEY_CORNER_RADIUS_DP = "corner_radius_dp"
        private const val KEY_DEVICE_ADDRESS = "selected_device_address"
        private const val KEY_DEVICE_NAME = "selected_device_name"
        private const val KEY_GLASS_THEME = "glass_theme_name"

        private const val KEY_THEME_MODE = "app_theme_mode"
        private const val KEY_GLASS_PRESET = "glass_material_preset"
        private const val KEY_ENABLE_BLUR = "glass_enable_realtime_blur"
        private const val KEY_BLUR_RADIUS_DP = "glass_blur_radius_dp"
        private const val KEY_SATURATION = "glass_saturation"
        private const val KEY_CARD_OPACITY = "glass_card_opacity"
        private const val KEY_MODAL_OPACITY = "glass_modal_opacity"
        private const val KEY_POPUP_OPACITY = "glass_popup_opacity"
        private const val KEY_BORDER_ALPHA = "glass_border_alpha"
        private const val KEY_SPECULAR_ALPHA = "glass_specular_alpha"
        private const val KEY_CARD_CORNER_DP = "glass_card_corner_dp"
        private const val KEY_NESTED_CORNER_DP = "glass_nested_corner_dp"
        private const val KEY_CARD_PADDING_DP = "glass_card_padding_dp"
        private const val KEY_CARD_SPACING_DP = "glass_card_spacing_dp"
        private const val KEY_ORB_COUNT = "glass_orb_count"
        private const val KEY_ORB_INTENSITY = "glass_orb_intensity"
        private const val KEY_ORB_DRIFT = "glass_orb_drift"
        private const val KEY_USE_GLASS_TOAST = "glass_use_glass_toast"

        @Volatile
        private var _initialized = false
        private val _glassConfigFlow = MutableStateFlow(GlassTuningConfig())
        val glassConfigFlow: StateFlow<GlassTuningConfig> = _glassConfigFlow.asStateFlow()

        fun ensureInitialized(context: Context): GlassTuningConfig {
            if (!_initialized) {
                val repo = PopupSettingsRepository(context.applicationContext)
                _glassConfigFlow.value = repo.loadGlassConfig()
                _initialized = true
            }
            return _glassConfigFlow.value
        }
    }
}
