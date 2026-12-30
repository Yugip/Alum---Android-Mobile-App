package com.alum.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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

private val DayColors = lightColorScheme(
    primary = Color(0xFF8A5100),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDDB5),
    onPrimaryContainer = Color(0xFF3A2300),
    secondaryContainer = Color(0xFFFFDDB5),
    onSecondaryContainer = Color(0xFF3A2300),
    tertiaryContainer = Color(0xFFFFDDB5),
    onTertiaryContainer = Color(0xFF3A2300),
    background = Color(0xFFFFF8F2),
    onBackground = Color(0xFF201B14),
    surface = Color(0xFFFFF8F2),
    onSurface = Color(0xFF201B14),
    surfaceVariant = Color(0xFFF0E3D5),
    onSurfaceVariant = Color(0xFF5A4F42),
    surfaceContainer = Color(0xFFF9EEE2),
    surfaceContainerHigh = Color(0xFFF5E9DC),
    surfaceContainerHighest = Color(0xFFF0E3D5),
    outline = Color(0xFF82756A),
)

@OptIn(ExperimentalTextApi::class)
private val Outfit = FontFamily(
    Font(
        R.font.outfit,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
)

/** The app's name in the logo's yellow, a little deeper in light mode so it shows up. */
@Composable
fun AppName() {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Text(
        stringResource(R.string.app_name),
        color = if (dark) Color(0xFFFFB74D) else Color(0xFFE8950F),
        fontFamily = Outfit,
        fontWeight = FontWeight.SemiBold,
        fontSize = 30.sp,
    )
}

/** The launcher icon, which keeps its dark background in light mode. */
@Composable
fun AppLogo() {
    Box(
        modifier = Modifier
            .padding(start = 12.dp)
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colorResource(R.color.night)),
        contentAlignment = Alignment.Center,
    ) {
        // The logo's file has wide empty margins, which launchers also crop.
        Image(
            painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier.requiredSize(64.dp),
        )
    }
}

@Composable
fun AlumTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) NightColors else DayColors, content = content)
}
