package com.alum.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.json.JSONObject
import java.time.LocalTime

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val store = AlarmStore.get(this)
        val torch = Torch(this)
        val themeSetting = ThemeSetting(this)
        val alarmSettings = AlarmSettings.get(this)

        setContent {
            val themeMode by themeSetting.mode.collectAsStateWithLifecycle()
            val dark = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // Keeps the status bar icons readable when the app's mode differs from the phone's.
            LaunchedEffect(dark) {
                val clear = android.graphics.Color.TRANSPARENT
                val barStyle = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
                enableEdgeToEdge(barStyle, barStyle)
            }

            AlumTheme(dark) {
                val alarms by store.alarms.collectAsStateWithLifecycle()
                var editing by rememberSaveable(stateSaver = AlarmSaver) { mutableStateOf<Alarm?>(null) }
                var inSettings by rememberSaveable { mutableStateOf(false) }

                val draft = editing
                when {
                    inSettings -> {
                        val snoozeMinutes by alarmSettings.snoozeMinutes.collectAsStateWithLifecycle()
                        val silenceMinutes by alarmSettings.silenceMinutes.collectAsStateWithLifecycle()
                        BackHandler { inSettings = false }
                        SettingsScreen(
                            themeMode = themeMode,
                            snoozeMinutes = snoozeMinutes,
                            silenceMinutes = silenceMinutes,
                            onThemeMode = themeSetting::set,
                            onSnoozeMinutes = alarmSettings::setSnoozeMinutes,
                            onSilenceMinutes = alarmSettings::setSilenceMinutes,
                            onBack = { inSettings = false },
                        )
                    }

                    draft == null -> AlarmListScreen(
                        alarms = alarms,
                        onAdd = {
                            val now = LocalTime.now()
                            editing = Alarm(id = store.newId(), hour = now.hour, minute = now.minute)
                        },
                        onEdit = { editing = it },
                        onToggle = { alarm, on -> apply(alarm.copy(enabled = on)) },
                        onSettings = { inSettings = true },
                    )

                    else -> {
                        BackHandler { editing = null }
                        EditAlarmScreen(
                            alarm = draft,
                            isNew = alarms.none { it.id == draft.id },
                            torch = torch,
                            onChange = { editing = it },
                            onCancel = { editing = null },
                            onSave = {
                                val old = store.get(it.id)
                                val sameTime = old?.hour == it.hour && old.minute == it.minute
                                apply(
                                    it.copy(
                                        name = it.name.trim(),
                                        enabled = true,
                                        handledUntil = if (sameTime) it.handledUntil else 0L,
                                    ),
                                )
                                editing = null
                            },
                            onDelete = {
                                store.delete(draft.id)
                                AlarmService.drop(draft.id)
                                AlarmScheduler.cancel(this, draft.id)
                                editing = null
                            },
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Covers the user having just granted a permission, or Android having cleared our alarms.
        AlarmScheduler.rescheduleAll(this)
    }

    /** Saves a change made by the user, which also ends any snooze. */
    private fun apply(changed: Alarm) {
        val alarm = changed.copy(snoozedUntil = 0L)
        AlarmStore.get(this).save(alarm)
        AlarmService.drop(alarm.id)
        AlarmScheduler.schedule(this, alarm)
    }
}

/** Keeps unsaved edits when the phone is rotated. */
private val AlarmSaver = Saver<Alarm?, String>(
    save = { it?.toJson()?.toString().orEmpty() },
    restore = { if (it.isEmpty()) null else Alarm.fromJson(JSONObject(it)) },
)
