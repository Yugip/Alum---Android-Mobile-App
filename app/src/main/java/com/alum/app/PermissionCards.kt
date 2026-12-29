package com.alum.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect

private data class Missing(
    val notifications: Boolean = false,
    val exactAlarms: Boolean = false,
    val fullScreen: Boolean = false,
)

private fun findMissing(context: Context) = Missing(
    notifications = !NotificationManagerCompat.from(context).areNotificationsEnabled(),
    exactAlarms = !AlarmScheduler.canSchedule(context),
    fullScreen = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
        !context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent(),
)

/** Explains anything Android is blocking that would stop the light from appearing. */
@SuppressLint("InlinedApi") // Each settings page is only offered on versions that have it.
@Composable
fun PermissionCards() {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var missing by remember { mutableStateOf(findMissing(context)) }

    // Checked again on return, since most of these are granted in the Settings app.
    LifecycleResumeEffect(Unit) {
        missing = findMissing(context)
        onPauseOrDispose { }
    }

    fun openNotificationSettings() = context.startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
    )

    fun openAppSetting(action: String) = context.startActivity(
        Intent(action, Uri.fromParts("package", context.packageName, null)),
    )

    val askForNotifications =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            missing = findMissing(context)
            // Android stops showing its prompt after repeated refusals; Settings still works.
            val canAskAgain = activity != null && ActivityCompat.shouldShowRequestPermissionRationale(
                activity, Manifest.permission.POST_NOTIFICATIONS,
            )
            if (!granted && !canAskAgain) openNotificationSettings()
        }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (missing.notifications) {
            PermissionCard("Notifications are off, so the screen light can't appear when an alarm starts.") {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    askForNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    openNotificationSettings()
                }
            }
        }
        if (missing.exactAlarms) {
            PermissionCard("Alarms aren't allowed for this app, so nothing will go off.") {
                openAppSetting(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
            }
        }
        if (missing.fullScreen) {
            PermissionCard("Full-screen alerts are off, so the light can't show over the lock screen.") {
                openAppSetting(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
            }
        }
    }
}

@Composable
private fun PermissionCard(message: String, onAllow: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)) {
            Text(message)
            TextButton(onClick = onAllow) { Text("Allow") }
        }
    }
}
