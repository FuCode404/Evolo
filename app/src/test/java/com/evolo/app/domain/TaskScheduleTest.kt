package com.evolo.app.domain

import com.evolo.app.data.db.ScheduleType
import com.evolo.app.data.db.TaskEntity
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskScheduleTest {
    @Test
    fun weeklyMaskUsesMondayAsBitZero() {
        val monday = LocalDate.parse("2026-12-07").toEpochDay()
        val mask = (1 shl 0) or (1 shl 4) or (1 shl 6)

        assertTrue(TaskSchedule.isScheduled(ScheduleType.WEEKDAYS, mask, monday))
        assertFalse(TaskSchedule.isScheduled(ScheduleType.WEEKDAYS, mask, monday + 1))
        assertTrue(TaskSchedule.isScheduled(ScheduleType.WEEKDAYS, mask, monday + 4))
        assertTrue(TaskSchedule.isScheduled(ScheduleType.WEEKDAYS, mask, monday + 6))
    }

    @Test
    fun archivedTaskRemainsValidForEarlierDaysButNotArchiveDay() {
        val day = LocalDate.parse("2026-12-07").toEpochDay()
        val task = TaskEntity(
            id = 1,
            title = "Read",
            archived = true,
            archivedAtEpochDay = day,
            createdAt = LocalDate.parse("2026-12-01")
                .atStartOfDay(ZoneId.of("Asia/Shanghai"))
                .toInstant()
                .toEpochMilli(),
        )

        assertTrue(TaskSchedule.wasActiveOn(task, day - 1, ZoneId.of("Asia/Shanghai"), 4))
        assertFalse(TaskSchedule.wasActiveOn(task, day, ZoneId.of("Asia/Shanghai"), 4))
    }
}
