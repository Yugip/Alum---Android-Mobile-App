package com.alum.app

import android.os.Bundle
import android.text.format.DateFormat
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import java.util.Date

/** Fills the screen with the alarm's color and raises the screen brightness as time passes. */
class LightActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setBrightness(0f)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        val settings = AlarmSettings.get(this)
        setContent {
            AlumTheme(dark = true) {
                val session by AlarmService.current.collectAsStateWithLifecycle()
                val snoozeMinutes by settings.snoozeMinutes.collectAsStateWithLifecycle()
                BackHandler { } // Only the buttons end or snooze the light.
                when (val shown = session) {
                    null -> LaunchedEffect(Unit) { finish() }
                    else -> LightScreen(
                        session = shown,
                        snoozeMinutes = snoozeMinutes,
                        onBrightness = ::setBrightness,
                        onSnooze = AlarmService::snooze,
                        onStop = AlarmService::stop,
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        AlarmService.lightVisible = true
    }

    override fun onStop() {
        AlarmService.lightVisible = false
        super.onStop()
    }

    private fun setBrightness(level: Float) {
        // Exactly 0 can switch the screen off on some phones.
        window.attributes = window.attributes.apply { screenBrightness = level.coerceIn(0.01f, 1f) }
    }
}

@Composable
private fun LightScreen(
    session: Session,
    snoozeMinutes: Int,
    onBrightness: (Float) -> Unit,
    onSnooze: () -> Unit,
    onStop: () -> Unit,
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(session) {
        while (true) {
            now = System.currentTimeMillis()
            onBrightness(session.lightLevel(now))
            delay(100)
        }
    }

    // The color also rises from near black, since minimum screen brightness is still quite bright.
    val background = lerp(Color.Black, Color(session.alarm.color), 0.15f + 0.85f * session.lightLevel(now))
    val textColor = if (background.luminance() > 0.18f) Color.Black else Color.White
    val timeFormat = DateFormat.getTimeFormat(LocalContext.current)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
            .safeDrawingPadding()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier.padding(top = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(timeFormat.format(Date(now)), color = textColor, fontSize = 64.sp)
            if (session.alarm.name.isNotBlank()) {
                Text(
                    session.alarm.name,
                    color = textColor,
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
            }
            if (!session.isDue(now)) {
                Text("Alarm at ${timeFormat.format(Date(session.target))}", color = textColor)
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            if (snoozeMinutes != AlarmSettings.SNOOZE_OFF) {
                LightButton("Snooze $snoozeMinutes min", onSnooze)
            }
            LightButton("Stop", onStop)
        }
    }
}

@Composable
private fun LightButton(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = Color.Black, contentColor = Color.White),
    ) {
        Text(label, modifier = Modifier.padding(horizontal = 32.dp, vertical = 12.dp), fontSize = 20.sp)
    }
}
