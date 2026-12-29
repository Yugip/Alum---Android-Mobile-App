package com.alum.app

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode(val label: String) {
    SYSTEM("Default (same as phone)"),
    LIGHT("Light"),
    DARK("Dark"),
}

/** The user's saved choice of light or dark mode. */
class ThemeSetting(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _mode = MutableStateFlow(
        ThemeMode.entries.find { it.name == prefs.getString(KEY, null) } ?: ThemeMode.SYSTEM,
    )
    val mode: StateFlow<ThemeMode> = _mode

    fun set(mode: ThemeMode) {
        prefs.edit { putString(KEY, mode.name) }
        _mode.value = mode
    }

    private companion object {
        const val KEY = "theme"
    }
}
