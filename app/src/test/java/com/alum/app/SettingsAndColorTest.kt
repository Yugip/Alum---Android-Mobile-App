package com.alum.app

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SettingsAndColorTest {
    private val wheel = Size(200f, 200f)

    @Test
    fun customMinutesMustBeInRange() {
        assertEquals(7, AlarmSettings.parseMinutes(" 7 "))
        assertEquals(180, AlarmSettings.parseMinutes("180"))
        listOf("", "0", "-5", "181", "2.5", "99999999999").forEach {
            assertNull(it, AlarmSettings.parseMinutes(it))
        }
    }

    @Test
    fun wheelIsWhiteInTheMiddleAndVividAtTheEdge() {
        assertEquals(Color.White, WheelPoint.at(Offset(100f, 100f), wheel).color())
        assertEquals(Color.Red, WheelPoint.at(Offset(200f, 100f), wheel).color())
        assertEquals(Color.Cyan, WheelPoint.at(Offset(0f, 100f), wheel).color())
        assertEquals(Color.Red, WheelPoint.at(Offset(900f, 100f), wheel).color())
    }

    @Test
    fun wheelMarkerSitsWhereTheFingerWas() {
        listOf(Offset(130f, 40f), Offset(50f, 80f), Offset(90f, 170f)).forEach {
            val marker = WheelPoint.at(it, wheel).position(wheel)
            assertEquals(it.x, marker.x, 0.01f)
            assertEquals(it.y, marker.y, 0.01f)
        }
    }
}
