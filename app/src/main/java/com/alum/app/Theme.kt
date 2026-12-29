package com.alum.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Always dark, because the app is mostly opened at bedtime. */
private val NightColors = darkColorScheme(
    primary = Color(0xFFFFB74D),
    onPrimary = Color(0xFF3A2300),
    primaryContainer = Color(0xFF5A3B0C),
    onPrimaryContainer = Color(0xFFFFDDB5),
    secondaryContainer = Color(0xFF5A3B0C),
    onSecondaryContainer = Color(0xFFFFDDB5),
    tertiaryContainer = Color(0xFF5A3B0C),
    onTertiaryContainer = Color(0xFFFFDDB5),
    background = Color(0xFF12141C),
    onBackground = Color(0xFFE5E5EC),
    surface = Color(0xFF12141C),
    onSurface = Color(0xFFE5E5EC),
    surfaceVariant = Color(0xFF2A2D3A),
    onSurfaceVariant = Color(0xFFB9BBC8),
    surfaceContainer = Color(0xFF1C1F2A),
    surfaceContainerHigh = Color(0xFF232633),
    surfaceContainerHighest = Color(0xFF2A2D3A),
    outline = Color(0xFF7D8090),
)

@Composable
fun AlumTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = NightColors, content = content)
}
