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
    /** Whether to use the screen, and the flashlight if that's on too. */
    val light: Boolean = true,
    val sound: Boolean = true,
    /** The chosen sound file. Empty means the phone's own alarm sound. */
    val soundUri: String = "",
    val soundName: String = "",
    /** How long before the set time the light starts to brighten. */
    val lightRampMinutes: Int = DEFAULT_RAMP_MINUTES,
    /** How long before the set time the sound starts to get louder. */
    val soundRampMinutes: Int = DEFAULT_RAMP_MINUTES,
    val enabled: Boolean = true,
    /** Set time of the last occurrence that finished, so stopping early doesn't restart it. */
    val handledUntil: Long = 0L,
    /** When a snoozed alarm is due again. Saved so a restart doesn't lose it. */
    val snoozedUntil: Long = 0L,
) {
    val usesFlashlight get() = flashlight && light

    /** With light and sound both off, vibrating is all that's left. */
    val vibrates get() = vibrate || (!light && !sound)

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

    /** When the first of light and sound should start for [target]. If that has passed, it's now. */
    fun rampStart(target: Long, now: Long): Long {
        val minutes = maxOf(if (light) lightRampMinutes else 0, if (sound) soundRampMinutes else 0)
        return maxOf(now, target - minutes * 60_000L)
    }

    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("hour", hour)
        .put("minute", minute)
        .put("name", name)
        .put("days", JSONArray(days.map { it.value }))
        .put("color", color)
        .put("flashlight", flashlight)
        .put("vibrate", vibrate)
        .put("light", light)
        .put("sound", sound)
        .put("soundUri", soundUri)
        .put("soundName", soundName)
        .put("lightRampMinutes", lightRampMinutes)
        .put("soundRampMinutes", soundRampMinutes)
        .put("enabled", enabled)
        .put("handledUntil", handledUntil)
        .put("snoozedUntil", snoozedUntil)

    companion object {
        const val DEFAULT_COLOR = 0xFFFFD9A0.toInt()
        const val DEFAULT_RAMP_MINUTES = 15

        fun fromJson(json: JSONObject): Alarm {
            // Older versions saved one start time, and light or sound as a single choice.
            val oldChoice = json.optString("wakeWith")
            val oldRamp = json.optInt("rampMinutes", DEFAULT_RAMP_MINUTES)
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
                light = json.optBoolean("light", oldChoice != "SOUND"),
                sound = json.optBoolean("sound", oldChoice == "SOUND" || oldChoice == "BOTH"),
                soundUri = json.optString("soundUri"),
                soundName = json.optString("soundName"),
                lightRampMinutes = json.optInt("lightRampMinutes", oldRamp),
                soundRampMinutes = json.optInt("soundRampMinutes", oldRamp),
                enabled = json.getBoolean("enabled"),
                handledUntil = json.getLong("handledUntil"),
                snoozedUntil = json.optLong("snoozedUntil", 0L), // Missing in older saves.
            )
        }
    }
}

/** One occurrence of an alarm that is currently going off or building up to its set time. */
data class Session(val alarm: Alarm, val lightStart: Long, val soundStart: Long, val target: Long) {

    fun isDue(now: Long): Boolean = now >= target

    /**
     * Starts again from dim and quiet, reaching full light and volume when the snooze ends. Snoozing while the light is
     * still brightening never makes the alarm due before its set time.
     */
    fun snoozed(now: Long, minutes: Int): Session =
        copy(lightStart = now, soundStart = now, target = maxOf(target, now + minutes * 60_000L))

    fun lightOn(now: Long): Boolean = alarm.light && now >= lightStart

    fun soundOn(now: Long): Boolean = alarm.sound && now >= soundStart

    fun lightLevel(now: Long): Float = level(lightStart, now)

    fun soundLevel(now: Long): Float = level(soundStart, now)

    /**
     * Light output or sound volume from 0 to 1. Eyes notice changes in dim light far more than in
     * bright light, so progress is squared to make the brightening look even. Ears work much the
     * same way.
     */
    private fun level(start: Long, now: Long): Float {
        if (now >= target) return 1f
        if (now <= start) return 0f
        val progress = (now - start).toFloat() / (target - start)
        return progress * progress
    }

    companion object {
        /** An alarm that went off at [firedAt]. Light and sound each wait for their own start time. */
        fun of(alarm: Alarm, firedAt: Long, target: Long) = Session(
            alarm = alarm,
            lightStart = maxOf(firedAt, target - alarm.lightRampMinutes * 60_000L),
            soundStart = maxOf(firedAt, target - alarm.soundRampMinutes * 60_000L),
            target = target,
        )
    }
}

/** Maps a light level to a flashlight step from 1 to [maxLevel]. */
fun torchStep(level: Float, maxLevel: Int): Int =
    (1 + level * (maxLevel - 1)).toInt().coerceIn(1, maxLevel)
