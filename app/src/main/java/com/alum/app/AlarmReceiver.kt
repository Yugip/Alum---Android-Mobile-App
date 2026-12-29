package com.alum.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Starts the light when an alarm fires, and re-schedules alarms after restarts and clock changes. */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE) {
            AlarmScheduler.rescheduleAll(context)
            return
        }
        AlarmService.start(context, intent)

        // Line up the next repeat right away, so it's safe even if this one is cut short.
        val alarm = AlarmStore.get(context).get(intent.getIntExtra(AlarmScheduler.EXTRA_ID, 0))
        if (alarm != null && alarm.days.isNotEmpty()) {
            AlarmScheduler.schedule(
                context, alarm, after = intent.getLongExtra(AlarmScheduler.EXTRA_TARGET, 0L),
            )
        }
    }

    companion object {
        const val ACTION_FIRE = "com.alum.app.FIRE"
    }
}
