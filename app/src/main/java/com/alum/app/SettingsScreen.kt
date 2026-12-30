package com.alum.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    snoozeMinutes: Int,
    silenceMinutes: Int,
    onThemeMode: (ThemeMode) -> Unit,
    onSnoozeMinutes: (Int) -> Unit,
    onSilenceMinutes: (Int) -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
            )
        },
    ) { insets ->
        Column(
            modifier = Modifier
                .padding(insets)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Section("Theme") {
                ThemeChoices(themeMode, onThemeMode)
            }
            Section(
                "Snooze",
                hint = if (snoozeMinutes == AlarmSettings.OFF) {
                    "Alarms won't show a Snooze button"
                } else {
                    "The light goes back to dim and the sound to quiet, then both build up again over this time"
                },
            ) {
                MinuteChoices("Custom snooze", AlarmSettings.SnoozeChoices, snoozeMinutes, onSnoozeMinutes)
            }
            Section(
                "Silence after",
                hint = if (silenceMinutes == AlarmSettings.OFF) {
                    "Alarms keep going until you stop or snooze them"
                } else {
                    "If you don't respond, the light, sound and vibration stop this long after the alarm time"
                },
            ) {
                MinuteChoices("Custom silence time", AlarmSettings.SilenceChoices, silenceMinutes, onSilenceMinutes)
            }
        }
    }
}

@Composable
private fun ThemeChoices(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    Column(Modifier.selectableGroup()) {
        ThemeMode.entries.forEach { mode ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(mode == selected, role = Role.RadioButton) { onSelect(mode) }
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = mode == selected, onClick = null)
                Text(mode.label, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MinuteChoices(
    customTitle: String,
    choices: List<Int>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    var enteringCustom by rememberSaveable { mutableStateOf(false) }
    if (enteringCustom) {
        CustomMinutesDialog(
            title = customTitle,
            onConfirm = {
                onSelect(it)
                enteringCustom = false
            },
            onCancel = { enteringCustom = false },
        )
    }

    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        choices.forEach { minutes ->
            FilterChip(
                selected = minutes == selected,
                onClick = { onSelect(minutes) },
                label = { Text(if (minutes == AlarmSettings.OFF) "Off" else "$minutes min") },
            )
        }
        val isCustom = selected !in choices
        FilterChip(
            selected = isCustom,
            onClick = { enteringCustom = true },
            label = { Text(if (isCustom) "Custom: $selected min" else "Custom") },
        )
    }
}

@Composable
private fun CustomMinutesDialog(
    title: String,
    onConfirm: (Int) -> Unit,
    onCancel: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() } // Opens the keyboard right away.
    val minutes = AlarmSettings.parseMinutes(text)
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.focusRequester(focus),
                label = { Text("Minutes") },
                supportingText = { Text("Enter 1 to ${AlarmSettings.MAX_MINUTES}") },
                isError = text.isNotEmpty() && minutes == null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions { minutes?.let(onConfirm) },
            )
        },
        confirmButton = {
            TextButton(onClick = { minutes?.let(onConfirm) }, enabled = minutes != null) { Text("Set") }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}
