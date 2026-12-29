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
        val session = Session(sevenAm, rampStart = 1_000, target = 11_000)
        assertEquals(0f, session.lightLevel(1_000), 0f)
        assertEquals(0.25f, session.lightLevel(6_000), 0.001f)
        assertEquals(1f, session.lightLevel(11_000), 0f)
        assertEquals(1f, session.lightLevel(99_000), 0f)
        val levels = (1_000L..11_000L step 500).map { session.lightLevel(it) }
        assertTrue(levels.zipWithNext().all { (a, b) -> b > a })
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
            color = 0xFF3D8BFF.toInt(), flashlight = true, vibrate = true, rampMinutes = 30,
            enabled = false, handledUntil = 1_780_000_000_000,
        )
        assertEquals(alarm, Alarm.fromJson(org.json.JSONObject(alarm.toJson().toString())))
    }
}
