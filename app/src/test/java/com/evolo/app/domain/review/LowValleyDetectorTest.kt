package com.evolo.app.domain.review

import com.evolo.app.data.db.CheckInEntity
import com.evolo.app.data.db.CheckInStatus
import com.evolo.app.data.db.ScheduleType
import com.evolo.app.data.db.TaskEntity
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LowValleyDetectorTest {
    @Test
    fun `finds the latest two scheduled days without records`() {
        val today = LocalDate.parse("2026-12-04").toEpochDay()
        val task = TaskEntity(id = 7, title = "Walk", createdAt = 1)

        val candidate = LowValleyDetector.find(today, listOf(task), emptyList(), ZoneOffset.UTC, 4)

        assertEquals(7L, candidate?.taskId)
        assertEquals(today - 2, candidate?.firstMissedEpochDay)
        assertEquals(today - 1, candidate?.secondMissedEpochDay)
    }

    @Test
    fun `a recorded day breaks the consecutive missed-day streak`() {
        val today = LocalDate.parse("2026-12-04").toEpochDay()
        val task = TaskEntity(id = 7, title = "Walk", createdAt = 1)
        val checkIn = CheckInEntity(taskId = 7, epochDay = today - 1, status = CheckInStatus.LEAVE, createdAt = 1)

        assertNull(LowValleyDetector.find(today, listOf(task), listOf(checkIn), ZoneOffset.UTC, 4))
    }

    @Test
    fun `weekly tasks only count their selected weekdays`() {
        val today = LocalDate.parse("2026-12-04").toEpochDay()
        val task = TaskEntity(id = 7, title = "Walk", scheduleType = ScheduleType.WEEKDAYS, weekdayMask = 1 shl 0, createdAt = 1)

        val candidate = LowValleyDetector.find(today, listOf(task), emptyList(), ZoneOffset.UTC, 4)

        assertEquals(today - 4, candidate?.secondMissedEpochDay)
    }
}
