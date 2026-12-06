package com.evolo.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimePickerValuesTest {
    @Test
    fun `midnight and last minute map to exact indices`() {
        assertEquals(TimeWheelIndices(0, 0), TimePickerValues.fromTime("00:00"))
        assertEquals(TimeWheelIndices(23, 11), TimePickerValues.fromTime("23:55"))
        assertEquals("00:00", TimePickerValues.toTime(TimeWheelIndices(0, 0)))
        assertEquals("23:55", TimePickerValues.toTime(TimeWheelIndices(23, 11)))
    }

    @Test
    fun `empty and invalid initial values default to eight am`() {
        listOf(null, "", " ", "bad", "24:00", "12:60").forEach {
            assertEquals(TimeWheelIndices(8, 0), TimePickerValues.fromTime(it))
        }
    }

    @Test
    fun `every selectable time round trips as HH mm`() {
        repeat(24) { hour ->
            repeat(12) { minute ->
                val indices = TimeWheelIndices(hour, minute)
                val value = TimePickerValues.toTime(indices)
                assertTrue(value.matches(Regex("\\d{2}:\\d{2}")))
                assertEquals(indices, TimePickerValues.fromTime(value))
            }
        }
    }

    @Test
    fun `legacy times round to nearest five minute slot without crossing day boundary`() {
        assertEquals(TimeWheelIndices(9, 6), TimePickerValues.fromTime("9:30"))
        assertEquals("21:35", TimePickerValues.toTime(TimePickerValues.fromTime("21:33")))
        assertEquals("23:55", TimePickerValues.toTime(TimePickerValues.fromTime("23:59")))
    }

    @Test
    fun `repeated hour indices start in middle and wrap across midnight`() {
        val lastHour = TimePickerValues.initialHourIndex(23)
        assertEquals(23, TimePickerValues.hourAt(lastHour))
        assertEquals(0, TimePickerValues.hourAt(lastHour + 1))
        assertEquals(lastHour + 1, TimePickerValues.nearestHourIndex(0, lastHour))
        val midnight = TimePickerValues.initialHourIndex(0)
        assertEquals(midnight - 1, TimePickerValues.nearestHourIndex(23, midnight))
        assertTrue(midnight > 24 && midnight < TimePickerValues.RepeatedHourCount - 24)
    }
}
