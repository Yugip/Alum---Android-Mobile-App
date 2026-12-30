package com.alum.app

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray

/** Saved alarms. Use from the main thread only. */
class AlarmStore private constructor(private val prefs: SharedPreferences) {

    private val _alarms = MutableStateFlow(load())
    val alarms: StateFlow<List<Alarm>> = _alarms

    fun get(id: Int): Alarm? = _alarms.value.find { it.id == id }

    fun newId(): Int = (_alarms.value.maxOfOrNull { it.id } ?: 0) + 1

    fun save(alarm: Alarm) = update(_alarms.value.filter { it.id != alarm.id } + alarm)

    fun delete(id: Int) = update(_alarms.value.filter { it.id != id })

    /** Records that the occurrence at [target] is over. One-time alarms switch themselves off. */
    fun markHandled(id: Int, target: Long) {
        val alarm = get(id) ?: return
        save(
            if (alarm.days.isEmpty()) {
                alarm.copy(enabled = false, snoozedUntil = 0L)
            } else {
                alarm.copy(handledUntil = target, snoozedUntil = 0L)
            },
        )
    }

    fun markSnoozed(id: Int, until: Long) {
        get(id)?.let { save(it.copy(snoozedUntil = until)) }
    }

    private fun update(alarms: List<Alarm>) {
        val sorted = alarms.sortedWith(compareBy({ it.hour }, { it.minute }, { it.id }))
        prefs.edit { putString(KEY, JSONArray(sorted.map { it.toJson() }).toString()) }
        _alarms.value = sorted
    }

    private fun load(): List<Alarm> {
        val json = JSONArray(prefs.getString(KEY, "[]"))
        return (0 until json.length()).map { Alarm.fromJson(json.getJSONObject(it)) }
    }

    companion object {
        private const val KEY = "alarms"
        private var instance: AlarmStore? = null

        fun get(context: Context): AlarmStore = instance ?: run {
            // Device-protected storage can be read after a restart, before the phone is unlocked.
            val storage = context.applicationContext.createDeviceProtectedStorageContext()
            AlarmStore(storage.getSharedPreferences("alarms", Context.MODE_PRIVATE))
                .also { instance = it }
        }
    }
}
