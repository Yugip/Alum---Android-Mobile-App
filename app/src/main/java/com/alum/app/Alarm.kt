package com.alum.app

import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId

data class Alarm(
    val id: Int,
    val hour: Int,
    val minute: Int,
    val name: String = "",
    /** Days to repeat on. Empty means the alarm goes off once. */
    val days: Set<DayOfWeek> = emptySet(),
    /** Screen light color as ARGB. */
    val color: Int = DEFAULT_COLOR,
    val flashlight: Boolean = false,
    val vibrate: Boolean = false,
    /** How long before the set time the light starts to brighten. */
    val rampMinutes: Int = DEFAULT_RAMP_MINUTES,
    val enabled: Boolean = true,
    /** Set time of the last occurrence that finished, so stopping early doesn't restart it. */
    val handledUntil: Long = 0L,
    /** When a snoozed alarm is due again. Saved so a restart doesn't lose it. */
    val snoozedUntil: Long = 0L,
) {
    /** The next set time strictly after [now], in epoch milliseconds, or null if switched off. */
    fun nextTarget(now: Long, zone: ZoneId = ZoneId.systemDefault()): Long? {
        if (!enabled) return null
        val after = maxOf(now, handledUntil)
        if (snoozedUntil > after) return snoozedUntil
        val startDate = Instant.ofEpochMilli(after).atZone(zone).toLocalDate()
        return (0L..7L).asSequence()
            .map { startDate.plusDays(it) }
            .filter { days.isEmpty() || it.dayOfWeek in days }
            .map { it.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli() }
            .firstOrNull { it > after }
    }

    /** When the light should start for [target]. If that has already passed, it starts now. */
    fun rampStart(target: Long, now: Long): Long =
        maxOf(now, target - rampMinutes * 60_000L)

    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("hour", hour)
        .put("minute", minute)
        .put("name", name)
        .put("days", JSONArray(days.map { it.value }))
        .put("color", color)
        .put("flashlight", flashlight)
        .put("vibrate", vibrate)
        .put("rampMinutes", rampMinutes)
        .put("enabled", enabled)
        .put("handledUntil", handledUntil)
        .put("snoozedUntil", snoozedUntil)

    companion object {
        const val DEFAULT_COLOR = 0xFFFFD9A0.toInt()
        const val DEFAULT_RAMP_MINUTES = 15

        fun fromJson(json: JSONObject): Alarm {
            val days = json.getJSONArray("days")
            return Alarm(
                id = json.getInt("id"),
                hour = json.getInt("hour"),
                minute = json.getInt("minute"),
                name = json.getString("name"),
                days = (0 until days.length()).map { DayOfWeek.of(days.getInt(it)) }.toSet(),
                color = json.getInt("color"),
                flashlight = json.getBoolean("flashlight"),
                vibrate = json.getBoolean("vibrate"),
                rampMinutes = json.getInt("rampMinutes"),
                enabled = json.getBoolean("enabled"),
                handledUntil = json.getLong("handledUntil"),
                snoozedUntil = json.optLong("snoozedUntil", 0L), // Missing in older saves.
            )
        }
    }
}

/** One occurrence of an alarm whose light is currently on. */
data class Session(val alarm: Alarm, val rampStart: Long, val target: Long) {

    fun isDue(now: Long): Boolean = now >= target

    /**
     * Starts again from dim, reaching full light when the snooze ends. Snoozing while the light is
     * still brightening never makes the alarm due before its set time.
     */
    fun snoozed(now: Long, minutes: Int): Session =
        copy(rampStart = now, target = maxOf(target, now + minutes * 60_000L))

    /**
     * Light output from 0 to 1. Eyes notice changes in dim light far more than in bright light,
     * so progress is squared to make the brightening look even.
     */
    fun lightLevel(now: Long): Float {
        if (now >= target) return 1f
        if (now <= rampStart) return 0f
        val progress = (now - rampStart).toFloat() / (target - rampStart)
        return progress * progress
    }
}

/** Maps a light level to a flashlight step from 1 to [maxLevel]. */
fun torchStep(level: Float, maxLevel: Int): Int =
    (1 + level * (maxLevel - 1)).toInt().coerceIn(1, maxLevel)
