package com.alum.app

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** MP3 and WAV. Phones disagree on what to call WAV. */
private val SoundTypes = arrayOf("audio/mpeg", "audio/mp3", "audio/wav", "audio/x-wav", "audio/wave", "audio/vnd.wave")

/** Android's own file picker, so the app needs no permission to read the phone's storage. */
private class PickSound : ActivityResultContracts.OpenDocument() {
    override fun createIntent(context: Context, input: Array<String>): Intent =
        super.createIntent(context, input)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .putExtra(Intent.EXTRA_LOCAL_ONLY, true) // An online file might not load at alarm time.
}

@Composable
fun SoundPicker(soundName: String, onPick: (uri: String, name: String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnPick by rememberUpdatedState(onPick)
    var unreadable by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(PickSound()) { uri ->
        if (uri != null) {
            scope.launch {
                val name = withContext(Dispatchers.IO) { openSound(context, uri) }
                unreadable = name == null
                if (name != null) currentOnPick(uri.toString(), name)
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(soundName.ifEmpty { "Phone's alarm sound" }, modifier = Modifier.weight(1f))
        OutlinedButton(onClick = { launcher.launch(SoundTypes) }) { Text("Choose file") }
    }
    if (unreadable) {
        Text("That file couldn't be played. Try another one.", color = MaterialTheme.colorScheme.error)
    }
}

/** Checks that [uri] can be played, keeps access to it for later, and returns its file name. */
private fun openSound(context: Context, uri: Uri): String? = try {
    val retriever = MediaMetadataRetriever()
    val duration = try {
        retriever.setDataSource(context, uri)
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
    } finally {
        retriever.release()
    }
    if (duration <= 0) {
        null
    } else {
        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
            ?: "Chosen file"
    }
} catch (_: Exception) {
    null
}
