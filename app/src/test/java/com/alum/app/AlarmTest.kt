package com.alum.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.LocalDateTime
import java.time.ZoneId

class AlarmTest {
    private val zone = ZoneId.of("America/New_York")
    private val sevenAm = Alarm(id = 1, hour = 7, minute = 0)

    // 2026-06-01 is a Monday.
    private fun at(day: Int, hour: Int, minute: Int = 0, month: Int = 6) =
        LocalDateTime.of(2026, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun oneTimeAlarmIsTodayOrTomorrow() {
        assertEquals(at(1, 7), sevenAm.nextTarget(at(1, 6), zone))
        assertEquals(at(2, 7), sevenAm.nextTarget(at(1, 7), zone))
    }

    @Test
    fun repeatingAlarmPicksNextChosenDay() {
        val alarm = sevenAm.copy(days = setOf(MONDAY, FRIDAY))
        assertEquals(at(1, 7), alarm.nextTarget(at(1, 6), zone))
        assertEquals(at(5, 7), alarm.nextTarget(at(1, 8), zone))
        assertEquals(at(8, 7), alarm.copy(days = setOf(MONDAY)).nextTarget(at(1, 8), zone))
    }

    @Test
    fun disabledAlarmHasNoTarget() {
        assertNull(sevenAm.copy(enabled = false).nextTarget(at(1, 6), zone))
    }

    @Test
    fun stoppingEarlySkipsToNextOccurrence() {
        val alarm = sevenAm.copy(days = setOf(MONDAY), handledUntil = at(1, 7))
        assertEquals(at(8, 7), alarm.nextTarget(at(1, 6, 50), zone))
    }

    @Test
    fun keepsLocalTimeAcrossDaylightSaving() {
        // Clocks go forward on 2026-03-08.
        assertEquals(at(8, 7, month = 3), sevenAm.nextTarget(at(7, 8, month = 3), zone))
    }

    @Test
    fun rampStartsBeforeTargetButNeverInThePast() {
        assertEquals(at(1, 6, 45), sevenAm.rampStart(at(1, 7), now = at(1, 1)))
        assertEquals(at(1, 6, 58), sevenAm.rampStart(at(1, 7), now = at(1, 6, 58)))
    }

    @Test
    fun lightGoesFromDimToFullAtTarget() {
        val session = Session(sevenAm, lightStart = 1_000, soundStart = 1_000, target = 11_000)
        assertEquals(0f, session.lightLevel(1_000), 0f)
        assertEquals(0.25f, session.lightLevel(6_000), 0.001f)
        assertEquals(1f, session.lightLevel(11_000), 0f)
        assertEquals(1f, session.lightLevel(99_000), 0f)
        val levels = (1_000L..11_000L step 500).map { session.lightLevel(it) }
        assertTrue(levels.zipWithNext().all { (a, b) -> b > a })
    }

    @Test
    fun snoozeRestartsFromDimAndEndsAtFullLight() {
        val snoozed = Session.of(sevenAm, at(1, 6, 45), at(1, 7)).snoozed(at(1, 7, 2), minutes = 10)
        assertEquals(at(1, 7, 12), snoozed.target)
        assertEquals(0f, snoozed.lightLevel(at(1, 7, 2)), 0f)
        assertEquals(0.25f, snoozed.lightLevel(at(1, 7, 7)), 0.001f)
        assertEquals(1f, snoozed.lightLevel(at(1, 7, 12)), 0f)
        assertEquals(0.25f, snoozed.soundLevel(at(1, 7, 7)), 0.001f)
    }

    @Test
    fun snoozingEarlyNeverMakesTheAlarmEarlier() {
        val session = Session.of(sevenAm, at(1, 6, 30), at(1, 7))
        assertEquals(at(1, 7), session.snoozed(at(1, 6, 40), minutes = 5).target)
        assertEquals(at(1, 7, 8), session.snoozed(at(1, 6, 58), minutes = 10).target)
    }

    @Test
    fun snoozedAlarmIsNextUntilItPasses() {
        val alarm = sevenAm.copy(days = setOf(MONDAY), snoozedUntil = at(1, 7, 10))
        assertEquals(at(1, 7, 10), alarm.nextTarget(at(1, 7, 5), zone))
        assertEquals(at(8, 7), alarm.nextTarget(at(1, 7, 10), zone))
        assertNull(alarm.copy(enabled = false).nextTarget(at(1, 7, 5), zone))
    }

    @Test
    fun loadsAlarmsSavedByOlderVersions() {
        val old = sevenAm.toJson().put("rampMinutes", 30).apply {
            listOf(
                "snoozedUntil", "light", "sound", "soundUri", "soundName", "lightRampMinutes", "soundRampMinutes",
            ).forEach { remove(it) }
        }
        val expected = sevenAm.copy(lightRampMinutes = 30, soundRampMinutes = 30)
        assertEquals(expected.copy(sound = false), Alarm.fromJson(old))
        assertEquals(expected.copy(sound = false), Alarm.fromJson(old.put("wakeWith", "LIGHT")))
        assertEquals(expected.copy(light = false), Alarm.fromJson(old.put("wakeWith", "SOUND")))
        assertEquals(expected, Alarm.fromJson(old.put("wakeWith", "BOTH")))
    }

    @Test
    fun turningLightOffAlsoTurnsTheFlashlightOff() {
        val alarm = sevenAm.copy(flashlight = true)
        assertTrue(alarm.usesFlashlight)
        assertTrue(!alarm.copy(light = false).usesFlashlight)
    }

    @Test
    fun alarmWithoutLightOrSoundStillVibrates() {
        assertTrue(!sevenAm.vibrates)
        assertTrue(!sevenAm.copy(light = false).vibrates)
        val silent = sevenAm.copy(light = false, sound = false)
        assertTrue(silent.vibrates)
        assertEquals(at(1, 7), silent.rampStart(at(1, 7), now = at(1, 1)))
    }

    @Test
    fun lightAndSoundStartAtTheirOwnTimes() {
        val alarm = sevenAm.copy(lightRampMinutes = 30, soundRampMinutes = 5)
        val start = alarm.rampStart(at(1, 7), now = at(1, 1))
        assertEquals(at(1, 6, 30), start)
        val session = Session.of(alarm, start, at(1, 7))
        assertTrue(session.lightOn(at(1, 6, 50)) && !session.soundOn(at(1, 6, 50)))
        assertTrue(session.soundOn(at(1, 6, 55)))
        assertEquals(0f, session.soundLevel(at(1, 6, 55)), 0f)
        assertEquals(1f, session.soundLevel(at(1, 7)), 0f)
        // Turned off, a longer light setting no longer starts the alarm early.
        assertEquals(at(1, 6, 55), alarm.copy(light = false).rampStart(at(1, 7), now = at(1, 1)))
    }

    @Test
    fun soundStartsQuietAndReachesFullVolume() {
        assertEquals(0.02f, soundVolume(0f), 0f)
        assertEquals(0.25f, soundVolume(0.25f), 0f)
        assertEquals(1f, soundVolume(1f), 0f)
    }

    @Test
    fun soundStartsAnywhereInTheRecording() {
        val starts = List(1_000) { randomStart(60_000, kotlin.random.Random(it)) }
        assertTrue(starts.all { it in 0 until 60_000 })
        assertTrue(starts.min() < 5_000 && starts.max() > 55_000)
        assertEquals(0L, randomStart(-1)) // Length unknown.
    }

    @Test
    fun torchUsesItsWholeRange() {
        assertEquals(1, torchStep(0f, 45))
        assertEquals(45, torchStep(1f, 45))
        assertEquals(1, torchStep(1f, 1))
    }

    @Test
    fun survivesSavingAndLoading() {
        val alarm = Alarm(
            id = 3, hour = 22, minute = 5, name = "Pills \"now\"", days = setOf(FRIDAY),
            color = 0xFF3D8BFF.toInt(), flashlight = true, vibrate = true, lightRampMinutes = 30, soundRampMinutes = 5,
            light = false, sound = true, soundUri = "content://files/a%20b", soundName = "Rain.mp3",
            enabled = false, handledUntil = 1_780_000_000_000, snoozedUntil = 1_780_000_600_000,
        )
        assertEquals(alarm, Alarm.fromJson(org.json.JSONObject(alarm.toJson().toString())))
    }
}
