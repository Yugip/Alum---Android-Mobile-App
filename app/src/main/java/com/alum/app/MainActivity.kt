package com.alum.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
        val barStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(barStyle, barStyle)

        val store = AlarmStore.get(this)
        val torch = Torch(this)

        setContent {
            AlumTheme {
                val alarms by store.alarms.collectAsStateWithLifecycle()
                var editing by rememberSaveable(stateSaver = AlarmSaver) { mutableStateOf<Alarm?>(null) }

                when (val draft = editing) {
                    null -> AlarmListScreen(
                        alarms = alarms,
                        onAdd = {
                            val now = LocalTime.now()
                            editing = Alarm(id = store.newId(), hour = now.hour, minute = now.minute)
                        },
                        onEdit = { editing = it },
                        onToggle = { alarm, on -> apply(alarm.copy(enabled = on)) },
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

    private fun apply(alarm: Alarm) {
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
