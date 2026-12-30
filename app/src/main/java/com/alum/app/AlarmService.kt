package com.alum.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.text.format.DateFormat
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Date

/**
 * Runs while an alarm is going: brightens the flashlight, plays the sound, vibrates at the set time,
 * and shows [LightActivity] over the lock screen through a full-screen notification.
 */
class AlarmService : Service() {

    /** Alarms whose brightening periods overlap. Only the one in [current] is shown. */
    private val sessions = mutableListOf<Session>()
    private val handler = Handler(Looper.getMainLooper())
    private val ticker = Runnable { tick() }
    private lateinit var torch: Torch
    private lateinit var sound: AlarmSound
    private lateinit var vibrator: Vibrator
    private var vibrating = false
    private var shownNotification: Pair<Session, Boolean>? = null
    private var notificationId = 1

    override fun onCreate() {
        super.onCreate()
        running = this
        torch = Torch(this)
        sound = AlarmSound(this)
        @Suppress("DEPRECATION") // The replacement needs Android 12.
        vibrator = getSystemService(VIBRATOR_SERVICE) as Vibrator
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Light alarms", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Shows the light when an alarm starts"
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // If Android has to restart us it repeats alarm starts, but must not repeat button presses.
        when (intent?.action) {
            ACTION_STOP -> {
                stopCurrent()
                return START_NOT_STICKY
            }
            ACTION_SNOOZE -> {
                snoozeCurrent()
                return START_NOT_STICKY
            }
        }
        acquireWakeLock(this)
        val alarm = AlarmStore.get(this).get(intent?.getIntExtra(AlarmScheduler.EXTRA_ID, 0) ?: 0)
        val firedTarget = intent?.getLongExtra(AlarmScheduler.EXTRA_TARGET, 0L) ?: 0L
        // Android repeats the original start if it had to restart us, so check for a later snooze.
        val target = maxOf(firedTarget, alarm?.snoozedUntil ?: 0L)
        if (alarm != null && alarm.enabled && sessions.none { it.alarm.id == alarm.id && it.target == target }) {
            sessions += if (target == firedTarget) {
                Session.of(alarm, intent!!.getLongExtra(AlarmScheduler.EXTRA_RAMP_START, target), target)
            } else {
                val now = System.currentTimeMillis()
                Session(alarm, lightStart = now, soundStart = now, target = target)
            }
        }
        // Android requires a notification for every start, even if there turns out to be nothing to do.
        if (shownNotification == null) showNotification(sessions.firstOrNull(), false)
        tick()
        return START_REDELIVER_INTENT
    }

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        torch.off()
        sound.stop()
        vibrator.cancel()
        _current.value = null
        running = null
        releaseWakeLock()
        super.onDestroy()
    }

    private fun tick() {
        handler.removeCallbacks(ticker)
        val now = System.currentTimeMillis()
        val silenceMinutes = AlarmSettings.get(this).silenceMinutes.value
        val silenceAfter =
            if (silenceMinutes == AlarmSettings.OFF) Long.MAX_VALUE else silenceMinutes * 60_000L

        // Once an alarm is due it takes over from any earlier one, and it stops by itself after the time chosen in settings.
        val newestDue = sessions.filter { it.isDue(now) }
            .maxWithOrNull(compareBy({ it.target }, { it.alarm.sound }, { it.alarm.vibrates }, { it.alarm.usesFlashlight }))
        sessions.filter { it.isDue(now) && (it != newestDue || now - it.target >= silenceAfter) }
            .forEach { finish(it) }

        val session = sessions.minByOrNull { it.target }
        _current.value = session
        if (session == null) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        val due = session.isDue(now)
        if (shownNotification != session to due) showNotification(session, due)
        val alarm = session.alarm
        if (alarm.usesFlashlight && session.lightOn(now)) torch.set(session.lightLevel(now), due) else torch.off()
        if (session.soundOn(now)) sound.play(alarm.soundUri, session.soundLevel(now)) else sound.stop()
        // If no sound will play at all, vibrating is better than letting the alarm pass unnoticed.
        setVibrating(due && (alarm.vibrates || sound.failed))
        handler.postDelayed(ticker, TICK_MS)
    }

    private fun stopCurrent() {
        _current.value?.let { finish(it) }
        tick()
    }

    private fun snoozeCurrent() {
        val session = _current.value
        val minutes = AlarmSettings.get(this).snoozeMinutes.value
        if (session != null && minutes != AlarmSettings.OFF) {
            acquireWakeLock(this) // Restarts its time limit.
            val snoozed = session.snoozed(System.currentTimeMillis(), minutes)
            sessions -= session
            sessions += snoozed
            val store = AlarmStore.get(this)
            store.markSnoozed(session.alarm.id, snoozed.target)
            store.get(session.alarm.id)?.let { AlarmScheduler.scheduleSnoozeEnd(this, it) }
        }
        tick()
    }

    private fun finish(session: Session) {
        sessions -= session
        val store = AlarmStore.get(this)
        store.markHandled(session.alarm.id, session.target)
        store.get(session.alarm.id)?.let { AlarmScheduler.schedule(this, it) }
    }

    private fun setVibrating(on: Boolean) {
        if (on == vibrating) return
        vibrating = on
        if (!on) {
            vibrator.cancel()
            return
        }
        val effect = VibrationEffect.createWaveform(longArrayOf(0, 600, 900), 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(
                effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
            )
        }
    }

    private fun showNotification(session: Session?, due: Boolean) {
        // A notification only opens the full-screen light when it's new. If the light was closed
        // while brightening, use a new id at the set time so that it comes back.
        val previousId = notificationId
        if (due && !lightVisible) notificationId++

        val openLight = PendingIntent.getActivity(
            this, 0,
            Intent(this, LightActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val time = session?.let { DateFormat.getTimeFormat(this).format(Date(it.target)) }.orEmpty()
        val alarm = session?.alarm
        val waiting = when {
            alarm?.light == true && alarm.sound -> "Getting brighter and louder until $time"
            alarm?.light == true -> "Getting brighter until $time"
            alarm?.sound == true -> "Getting louder until $time"
            else -> "Alarm at $time"
        }
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(alarm?.name?.ifBlank { null } ?: "Alarm")
            .setContentText(if (due) "It's $time" else waiting)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setOngoing(true)
            .setOnlyAlertOnce(true) // Otherwise each update pops up a banner over the light.
            .setContentIntent(openLight)
            .setFullScreenIntent(openLight, true)
            .apply {
                val minutes = AlarmSettings.get(this@AlarmService).snoozeMinutes.value
                if (minutes != AlarmSettings.OFF) {
                    addAction(0, "Snooze $minutes min", serviceAction(ACTION_SNOOZE))
                }
            }
            .addAction(0, "Stop", serviceAction(ACTION_STOP))
            .build()
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED
        } else {
            0
        }
        ServiceCompat.startForeground(this, notificationId, notification, type)
        if (previousId != notificationId) {
            getSystemService(NotificationManager::class.java).cancel(previousId)
        }
        shownNotification = session?.let { it to due }
    }

    private fun serviceAction(action: String): PendingIntent = PendingIntent.getService(
        this, 0, Intent(this, AlarmService::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        private const val CHANNEL = "light_alarm"
        private const val ACTION_STOP = "com.alum.app.STOP"
        private const val ACTION_SNOOZE = "com.alum.app.SNOOZE"
        private const val TICK_MS = 250L

        /** Longer than the longest snooze plus the longest time at full light. */
        private const val WAKE_LOCK_MS = (2 * AlarmSettings.MAX_MINUTES + 60) * 60_000L

        private val _current = MutableStateFlow<Session?>(null)

        /** The alarm whose light is on right now, if any. */
        val current: StateFlow<Session?> = _current

        /** Whether [LightActivity] is on screen. */
        var lightVisible = false

        private var running: AlarmService? = null
        private var wakeLock: PowerManager.WakeLock? = null

        fun start(context: Context, fireIntent: Intent) {
            // Taken here because the phone may fall asleep again before the service is up.
            acquireWakeLock(context)
            context.startForegroundService(
                Intent(context, AlarmService::class.java).putExtras(fireIntent),
            )
        }

        /** Stops the alarm that is showing. */
        fun stop() {
            running?.stopCurrent()
        }

        /** Dims the alarm that is showing and starts it again over the chosen snooze time. */
        fun snooze() {
            running?.snoozeCurrent()
        }

        /** Turns the light off for an alarm that was edited, switched off or deleted. */
        fun drop(alarmId: Int) {
            running?.run {
                if (sessions.removeAll { it.alarm.id == alarmId }) tick()
            }
        }

        private fun acquireWakeLock(context: Context) {
            val lock = wakeLock ?: context.applicationContext.getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "alum:light")
                .apply { setReferenceCounted(false) }
                .also { wakeLock = it }
            if (AlarmSettings.get(context).silenceMinutes.value == AlarmSettings.OFF) {
                lock.acquire() // The alarm may go on for any length of time.
            } else {
                lock.acquire(WAKE_LOCK_MS)
            }
        }

        private fun releaseWakeLock() {
            wakeLock?.takeIf { it.isHeld }?.release()
        }
    }
}
