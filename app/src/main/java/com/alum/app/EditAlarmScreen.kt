package com.alum.app

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

private val LightColors = listOf(
    "Warm white" to Alarm.DEFAULT_COLOR,
    "Cool white" to 0xFFFFFFFF.toInt(),
    "Yellow" to 0xFFFFE03D.toInt(),
    "Orange" to 0xFFFF8A1F.toInt(),
    "Red" to 0xFFFF2A1F.toInt(),
    "Pink" to 0xFFFF6FAE.toInt(),
    "Purple" to 0xFF9B5CFF.toInt(),
    "Blue" to 0xFF3D8BFF.toInt(),
    "Teal" to 0xFF2FE0D0.toInt(),
    "Green" to 0xFF4BE05A.toInt(),
)

private val RampChoices = listOf(1, 5, 10, 15, 30, 60)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditAlarmScreen(
    alarm: Alarm,
    isNew: Boolean,
    torch: Torch,
    onChange: (Alarm) -> Unit,
    onCancel: () -> Unit,
    onSave: (Alarm) -> Unit,
    onDelete: () -> Unit,
) {
    val timeState = rememberTimePickerState(
        initialHour = alarm.hour,
        initialMinute = alarm.minute,
        is24Hour = DateFormat.is24HourFormat(LocalContext.current),
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isNew) "New alarm" else "Edit alarm") },
                navigationIcon = { TextButton(onClick = onCancel) { Text("Cancel") } },
                actions = {
                    TextButton(
                        onClick = { onSave(alarm.copy(hour = timeState.hour, minute = timeState.minute)) },
                    ) { Text("Save") }
                },
            )
        },
    ) { insets ->
        Column(
            modifier = Modifier
                .padding(insets)
                .imePadding()
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            TimePicker(timeState, modifier = Modifier.align(Alignment.CenterHorizontally))

            OutlinedTextField(
                value = alarm.name,
                onValueChange = { onChange(alarm.copy(name = it)) },
                label = { Text("Name (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Section("Repeat", hint = if (alarm.days.isEmpty()) "No days picked: goes off once" else null) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val firstDay = WeekFields.of(Locale.getDefault()).firstDayOfWeek
                    (0L..6L).map { firstDay.plus(it) }.forEach { day ->
                        DayChip(day, day in alarm.days) { selected ->
                            onChange(alarm.copy(days = if (selected) alarm.days + day else alarm.days - day))
                        }
                    }
                }
            }

            HorizontalDivider()
            SwitchRow(
                title = "Light",
                hint = "The screen gets brighter until the alarm time",
                checked = alarm.light,
                onCheckedChange = { onChange(alarm.copy(light = it)) },
            )
            if (alarm.light) {
                Section("Screen color") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LightColors.forEach { (name, color) ->
                            ColorSwatch(name, color, color == alarm.color) { onChange(alarm.copy(color = color)) }
                        }
                        CustomColorSwatch(
                            color = alarm.color,
                            selected = LightColors.none { (_, color) -> color == alarm.color },
                            onColor = { onChange(alarm.copy(color = it)) },
                        )
                    }
                }
                Section("Light fade-in start") {
                    RampChips(alarm.lightRampMinutes) { onChange(alarm.copy(lightRampMinutes = it)) }
                }
                SwitchRow(
                    title = "Flashlight",
                    hint = when {
                        !torch.isAvailable -> "This phone doesn't have a flashlight"
                        torch.canDim -> "Brightens along with the screen"
                        else -> "This phone can't dim its flashlight, so it turns on at the alarm time"
                    },
                    checked = alarm.flashlight && torch.isAvailable,
                    enabled = torch.isAvailable,
                    onCheckedChange = { onChange(alarm.copy(flashlight = it)) },
                )
            }

            HorizontalDivider()
            SwitchRow(
                title = "Sound",
                hint = "Gets louder until the alarm time, up to your phone's alarm volume",
                checked = alarm.sound,
                onCheckedChange = { onChange(alarm.copy(sound = it)) },
            )
            if (alarm.sound) {
                Section("Sound file", hint = "MP3 and WAV files start from a random point") {
                    SoundPicker(alarm.soundName) { uri, name ->
                        onChange(alarm.copy(soundUri = uri, soundName = name))
                    }
                }
                Section("Volume increase start") {
                    RampChips(alarm.soundRampMinutes) { onChange(alarm.copy(soundRampMinutes = it)) }
                }
            }

            HorizontalDivider()
            val vibrationOnly = !alarm.light && !alarm.sound
            SwitchRow(
                title = "Vibration",
                hint = if (vibrationOnly) {
                    "Stays on while light and sound are both off"
                } else {
                    "Starts at the alarm time"
                },
                checked = alarm.vibrates,
                enabled = !vibrationOnly,
                onCheckedChange = { onChange(alarm.copy(vibrate = it)) },
            )

            if (!isNew) {
                TextButton(onClick = onDelete, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("Delete alarm", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RampChips(selected: Int, onSelect: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RampChoices.forEach { minutes ->
            FilterChip(
                selected = minutes == selected,
                onClick = { onSelect(minutes) },
                label = { Text("$minutes min before") },
            )
        }
    }
}

@Composable
internal fun Section(title: String, hint: String? = null, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        content()
        if (hint != null) Hint(hint)
    }
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun DayChip(day: DayOfWeek, selected: Boolean, onToggle: (Boolean) -> Unit) {
    FilterChip(
        selected = selected,
        onClick = { onToggle(!selected) },
        label = { Text(day.getDisplayName(TextStyle.SHORT, Locale.getDefault())) },
    )
}

@Composable
private fun ColorSwatch(name: String, color: Int, selected: Boolean, onClick: () -> Unit) {
    val ring = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent
    Box(
        modifier = Modifier
            .size(48.dp)
            .border(BorderStroke(3.dp, ring), CircleShape)
            .padding(7.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name },
    ) {
        Surface(
            color = Color(color),
            shape = CircleShape,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxSize(),
        ) { }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    hint: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Hint(hint)
        }
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}
