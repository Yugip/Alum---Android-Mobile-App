package com.alum.app

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.provider.Settings
import kotlin.random.Random

/** Plays an alarm's sound file on repeat from a random point, at a volume that follows the alarm. */
class AlarmSound(private val context: Context) {

    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
    private val audioManager = context.getSystemService(AudioManager::class.java)

    /** Pauses music from other apps while the alarm plays. */
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener { } // An alarm keeps going even if another app wants to play.
        .build()

    private var player: MediaPlayer? = null
    private var playing: String? = null
    private var volume = 0f

    /** True if nothing could be played, not even the phone's own alarm sound. */
    var failed = false
        private set

    /** Plays [uri], or the phone's alarm sound if it's empty, with [level] from 0 (quiet) to 1 (full). */
    fun play(uri: String, level: Float) {
        volume = soundVolume(level)
        if (uri != playing) {
            stop()
            playing = uri
            audioManager.requestAudioFocus(focus)
            if (uri.isEmpty()) openPhoneSound() else open(Uri.parse(uri), fromRandomPoint = true)
        }
        player?.setVolume(volume, volume)
    }

    fun stop() {
        if (playing == null) return
        release()
        playing = null
        failed = false
        audioManager.abandonAudioFocusRequest(focus)
    }

    private fun openPhoneSound() = open(Settings.System.DEFAULT_ALARM_ALERT_URI, fromRandomPoint = false)

    private fun open(uri: Uri, fromRandomPoint: Boolean) {
        val opened = MediaPlayer()
        player = opened
        opened.setAudioAttributes(attributes)
        opened.isLooping = true
        opened.setOnPreparedListener {
            if (fromRandomPoint) it.seekTo(randomStart(it.duration), MediaPlayer.SEEK_CLOSEST)
            it.setVolume(volume, volume)
            it.start()
        }
        opened.setOnErrorListener { broken, _, _ ->
            if (broken === player) onBroken(uri)
            true
        }
        try {
            opened.setDataSource(context, uri)
            opened.prepareAsync()
        } catch (_: Exception) {
            // The file was deleted or moved, or the phone restarted and hasn't been unlocked yet.
            onBroken(uri)
        }
    }

    private fun onBroken(uri: Uri) {
        release()
        if (uri == Settings.System.DEFAULT_ALARM_ALERT_URI) failed = true else openPhoneSound()
    }

    private fun release() {
        player?.release()
        player = null
    }
}

/** Never quite silent, so the sound can be heard starting. */
fun soundVolume(level: Float): Float = level.coerceIn(0.02f, 1f)

/** A random position in a recording that lasts [duration] milliseconds. */
fun randomStart(duration: Int, random: Random = Random): Long =
    if (duration > 0) random.nextLong(duration.toLong()) else 0L
