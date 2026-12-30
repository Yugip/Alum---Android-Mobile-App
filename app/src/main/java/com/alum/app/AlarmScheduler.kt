package com.alum.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

/** Hands alarms to Android so the light starts on time even while the app is closed. */
object AlarmScheduler {

    const val EXTRA_ID = "id"
    const val EXTRA_TARGET = "target"
    const val EXTRA_RAMP_START = "rampStart"

    fun canSchedule(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    fun rescheduleAll(context: Context) {
        AlarmStore.get(context).alarms.value.forEach { schedule(context, it) }
    }

    /** Replaces whatever was scheduled for [alarm] with its next occurrence after [after]. */
    fun schedule(context: Context, alarm: Alarm, after: Long = System.currentTimeMillis()) {
        cancel(context, alarm.id)
        val target = alarm.nextTarget(after) ?: return
        set(context, alarm, target, alarm.rampStart(target, System.currentTimeMillis()))
    }

    /**
     * Has Android start the light when the snooze ends. The running [AlarmService] normally gets
     * there by itself, so this only matters if the app is killed during the snooze.
     */
    fun scheduleSnoozeEnd(context: Context, alarm: Alarm) =
        set(context, alarm, target = alarm.snoozedUntil, rampStart = alarm.snoozedUntil)

    private fun set(context: Context, alarm: Alarm, target: Long, rampStart: Long) {
        if (!canSchedule(context)) return
        val intent = fireIntent(context)
            .putExtra(EXTRA_ID, alarm.id)
            .putExtra(EXTRA_TARGET, target)
            .putExtra(EXTRA_RAMP_START, rampStart)
        val fire = PendingIntent.getBroadcast(
            context, alarm.id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val showApp = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        context.getSystemService(AlarmManager::class.java)
            .setAlarmClock(AlarmManager.AlarmClockInfo(rampStart, showApp), fire)
    }

    fun cancel(context: Context, id: Int) {
        val existing = PendingIntent.getBroadcast(
            context, id, fireIntent(context),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        context.getSystemService(AlarmManager::class.java).cancel(existing)
        existing.cancel()
    }

    private fun fireIntent(context: Context) =
        Intent(context, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_FIRE)
}
