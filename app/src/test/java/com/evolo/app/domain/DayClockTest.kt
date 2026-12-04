package com.evolo.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DayClockTest {
    private val zone = ZoneId.of("Asia/Shanghai")

    @Test
    fun beforeDayStartBelongsToPreviousDay() {
        val now = Instant.parse("2026-12-04T19:59:00Z")

        assertEquals(LocalDate.parse("2026-12-04"), DayClock.today(now, zone, 4))
    }

    @Test
    fun atDayStartBelongsToCurrentDay() {
        val now = Instant.parse("2026-12-04T20:00:00Z")

        assertEquals(LocalDate.parse("2026-12-05"), DayClock.today(now, zone, 4))
    }

    @Test
    fun monthBoundaryUsesAdjustedBusinessDay() {
        val now = Instant.parse("2026-11-30T18:30:00Z")

        assertEquals(LocalDate.parse("2026-11-01").toEpochDay(), DayClock.monthStartEpochDay(now, zone, 4))
    }

    @Test
    fun rejectsInvalidDayStartHour() {
        assertThrows(IllegalArgumentException::class.java) {
            DayClock.today(Instant.EPOCH, zone, 24)
        }
    }
}
