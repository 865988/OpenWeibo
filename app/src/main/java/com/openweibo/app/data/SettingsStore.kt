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

class SettingsStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    private val _themeMode = MutableStateFlow(loadThemeMode())
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _ignoredUpdateVersion = MutableStateFlow(
        prefs.getString(KEY_IGNORED_UPDATE, "").orEmpty()
    )
    val ignoredUpdateVersion: StateFlow<String> = _ignoredUpdateVersion.asStateFlow()

    private val _refreshSoundEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_REFRESH_SOUND, true)
    )
    val refreshSoundEnabled: StateFlow<Boolean> = _refreshSoundEnabled.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        if (_themeMode.value == mode) return
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _themeMode.value = mode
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

    private fun loadThemeMode(): ThemeMode {
        val raw = prefs.getString(KEY_THEME_MODE, null) ?: return ThemeMode.System
        return runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.System)
    }

    companion object {
        private const val PREFS_NAME = "openweibo_settings"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_IGNORED_UPDATE = "ignored_update_version"
        private const val KEY_REFRESH_SOUND = "refresh_sound_enabled"
    }
}
