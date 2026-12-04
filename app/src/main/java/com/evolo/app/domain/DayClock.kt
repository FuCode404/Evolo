package com.evolo.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

object DayClock {
    fun today(now: Instant, zoneId: ZoneId, dayStartHour: Int): LocalDate {
        require(dayStartHour in 0..23)
        return now.atZone(zoneId).minusHours(dayStartHour.toLong()).toLocalDate()
    }

    fun todayEpochDay(now: Instant, zoneId: ZoneId, dayStartHour: Int): Long =
        today(now, zoneId, dayStartHour).toEpochDay()

    fun monthStartEpochDay(now: Instant, zoneId: ZoneId, dayStartHour: Int): Long =
        today(now, zoneId, dayStartHour)
            .withDayOfMonth(1)
            .toEpochDay()
}
