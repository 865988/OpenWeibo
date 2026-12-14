package com.openweibo.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode {
    System,
    Dark,
    Light
}

enum class ThemePreset(val label: String) {
    Dynamic("系统动态"),
    MistBlue("雾霾蓝"),
    SageGreen("鼠尾草绿"),
    WarmOat("燕麦暖杏"),
    BlushRose("落霞粉"),
    TwilightViolet("暮云紫")
}

enum class RefreshSoundStyle(val label: String) {
    WaterDrop("清脆水滴"),
    BubblePop("经典泡泡"),
    CrispTick("机械轻哒"),
    LightChime("轻快叮咚"),
    SoftSwoosh("微风拂过"),
    WoodTap("木质轻敲")
}

enum class FontSizeScale(val label: String, val scale: Float) {
    Small("小", 0.90f),
    Standard("标准", 1.00f),
    Large("大", 1.12f),
    ExtraLarge("特大", 1.24f)
}

class SettingsStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    private val _themeMode = MutableStateFlow(loadThemeMode())
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _themePreset = MutableStateFlow(loadThemePreset())
    val themePreset: StateFlow<ThemePreset> = _themePreset.asStateFlow()

    private val _ignoredUpdateVersion = MutableStateFlow(
        prefs.getString(KEY_IGNORED_UPDATE, "").orEmpty()
    )
    val ignoredUpdateVersion: StateFlow<String> = _ignoredUpdateVersion.asStateFlow()

    private val _refreshSoundEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_REFRESH_SOUND, true)
    )
    val refreshSoundEnabled: StateFlow<Boolean> = _refreshSoundEnabled.asStateFlow()

    private val _refreshSoundStyle = MutableStateFlow(loadRefreshSoundStyle())
    val refreshSoundStyle: StateFlow<RefreshSoundStyle> = _refreshSoundStyle.asStateFlow()

    private val _fontSizeScale = MutableStateFlow(loadFontSizeScale())
    val fontSizeScale: StateFlow<FontSizeScale> = _fontSizeScale.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        if (_themeMode.value == mode) return
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _themeMode.value = mode
    }

    fun setThemePreset(preset: ThemePreset) {
        if (_themePreset.value == preset) return
        prefs.edit().putString(KEY_THEME_PRESET, preset.name).apply()
        _themePreset.value = preset
    }

    fun setIgnoredUpdateVersion(version: String) {
        val cleaned = version.trim()
        prefs.edit().putString(KEY_IGNORED_UPDATE, cleaned).apply()
        _ignoredUpdateVersion.value = cleaned
    }

    fun setRefreshSoundEnabled(enabled: Boolean) {
        if (_refreshSoundEnabled.value == enabled) return
        prefs.edit().putBoolean(KEY_REFRESH_SOUND, enabled).apply()
        _refreshSoundEnabled.value = enabled
    }

    fun setRefreshSoundStyle(style: RefreshSoundStyle) {
        if (_refreshSoundStyle.value == style) return
        prefs.edit().putString(KEY_REFRESH_SOUND_STYLE, style.name).apply()
        _refreshSoundStyle.value = style
    }

    fun setFontSizeScale(scale: FontSizeScale) {
        if (_fontSizeScale.value == scale) return
        prefs.edit().putString(KEY_FONT_SIZE_SCALE, scale.name).apply()
        _fontSizeScale.value = scale
    }

    private fun loadThemeMode(): ThemeMode {
        val raw = prefs.getString(KEY_THEME_MODE, null) ?: return ThemeMode.System
        return runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.System)
    }

    private fun loadThemePreset(): ThemePreset {
        val raw = prefs.getString(KEY_THEME_PRESET, null) ?: return ThemePreset.Dynamic
        return runCatching { ThemePreset.valueOf(raw) }.getOrDefault(ThemePreset.Dynamic)
    }

    private fun loadRefreshSoundStyle(): RefreshSoundStyle {
        val raw = prefs.getString(KEY_REFRESH_SOUND_STYLE, null) ?: return RefreshSoundStyle.WaterDrop
        return runCatching { RefreshSoundStyle.valueOf(raw) }.getOrDefault(RefreshSoundStyle.WaterDrop)
    }

    private fun loadFontSizeScale(): FontSizeScale {
        val raw = prefs.getString(KEY_FONT_SIZE_SCALE, null) ?: return FontSizeScale.Standard
        return runCatching { FontSizeScale.valueOf(raw) }.getOrDefault(FontSizeScale.Standard)
    }

    companion object {
        private const val PREFS_NAME = "openweibo_settings"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_THEME_PRESET = "theme_preset"
        private const val KEY_IGNORED_UPDATE = "ignored_update_version"
        private const val KEY_REFRESH_SOUND = "refresh_sound_enabled"
        private const val KEY_REFRESH_SOUND_STYLE = "refresh_sound_style"
        private const val KEY_FONT_SIZE_SCALE = "font_size_scale"
    }
}
