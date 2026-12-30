package com.alum.app

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Settings that apply to every alarm. Use from the main thread only. */
class AlarmSettings private constructor(private val prefs: SharedPreferences) {

    private val _snoozeMinutes = MutableStateFlow(prefs.getInt(KEY_SNOOZE, 10))

    /** How long a snooze lasts, or [OFF]. */
    val snoozeMinutes: StateFlow<Int> = _snoozeMinutes

    private val _silenceMinutes = MutableStateFlow(prefs.getInt(KEY_SILENCE, 3))

    /** How long an alarm stays at full light before it stops by itself, or [OFF]. */
    val silenceMinutes: StateFlow<Int> = _silenceMinutes

    fun setSnoozeMinutes(minutes: Int) {
        prefs.edit { putInt(KEY_SNOOZE, minutes) }
        _snoozeMinutes.value = minutes
    }

    fun setSilenceMinutes(minutes: Int) {
        prefs.edit { putInt(KEY_SILENCE, minutes) }
        _silenceMinutes.value = minutes
    }

    companion object {
        /** For either setting: no snooze button, or never silencing by itself. */
        const val OFF = 0
        val SnoozeChoices = listOf(OFF, 1, 3, 5, 10, 15, 20, 30)
        val SilenceChoices = listOf(OFF, 1, 2, 3, 5, 10, 15, 20, 30, 45, 60)

        /** Longest custom snooze or silence time. */
        const val MAX_MINUTES = 180

        /** The minutes in [text], or null if it isn't a usable custom time. */
        fun parseMinutes(text: String): Int? = text.trim().toIntOrNull()?.takeIf { it in 1..MAX_MINUTES }

        private const val KEY_SNOOZE = "snoozeMinutes"
        private const val KEY_SILENCE = "silenceMinutes"
        private var instance: AlarmSettings? = null

        fun get(context: Context): AlarmSettings = instance ?: run {
            // Like the alarms, these are needed after a restart, before the phone is unlocked.
            val storage = context.applicationContext.createDeviceProtectedStorageContext()
            AlarmSettings(storage.getSharedPreferences("alarm_settings", Context.MODE_PRIVATE))
                .also { instance = it }
        }
    }
}
