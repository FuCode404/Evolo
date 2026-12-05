package com.evolo.app.domain.review

import com.evolo.app.data.db.CheckInEntity
import com.evolo.app.data.db.CheckInStatus
import com.evolo.app.data.db.LedgerReason
import com.evolo.app.data.db.PointsLedgerEntity
import com.evolo.app.data.db.ScheduleType
import com.evolo.app.data.db.TaskEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonArray

class WeeklyStatsCalculatorTest {
    private val weekStart = LocalDate.parse("2026-11-30").toEpochDay()

    @Test
    fun `calculates scheduled days completion leave average and points`() {
        val task = TaskEntity(id = 1, title = "Read", targetMinutes = 10, points = 10, createdAt = Instant.parse("2026-11-29T12:00:00Z").toEpochMilli())
        val checkIns = listOf(
            checkIn(1, 0, CheckInStatus.DONE, 8),
            checkIn(1, 1, CheckInStatus.LEAVE, null),
            checkIn(1, 2, CheckInStatus.DONE, 10),
            checkIn(1, 3, CheckInStatus.DONE, null),
        )
        val ledger = listOf(
            PointsLedgerEntity(id = 1, delta = 40, reason = LedgerReason.TASK_DONE, epochDay = weekStart, createdAt = 1),
            PointsLedgerEntity(id = 2, delta = 5, reason = LedgerReason.DAY_BONUS, epochDay = weekStart + 1, createdAt = 2),
            PointsLedgerEntity(id = 3, delta = -30, reason = LedgerReason.REDEEM, epochDay = weekStart + 2, createdAt = 3),
            PointsLedgerEntity(id = 4, delta = -10, reason = LedgerReason.REVOKE, epochDay = weekStart + 3, createdAt = 4),
        )

        val stats = WeeklyStatsCalculator.calculate(
            weekStart, listOf(task), checkIns, ledger, ZoneOffset.UTC, dayStartHour = 4,
        )

        assertEquals("2026-11-30", stats.weekStart)
        assertEquals(4.0 / 7.0, stats.overallRate, 0.0001)
        assertEquals(7, stats.tasks.single().scheduledDays)
        assertEquals(3, stats.tasks.single().doneDays)
        assertEquals(1, stats.tasks.single().leaveDays)
        assertEquals(9, stats.tasks.single().avgActualMinutes)
        assertEquals(45, stats.pointsEarned)
        assertEquals(30, stats.pointsSpent)
        assertEquals(1, stats.days[0].completedTasks)
    }

    @Test
    fun `previous week starts on prior monday`() {
        val monday = LocalDate.parse("2026-12-07").toEpochDay()
        assertEquals(weekStart, WeeklyStatsCalculator.previousWeekStart(monday))
    }

    @Test
    fun `weekly chart omits weeks with no scheduled tasks`() {
        assertEquals(null, WeeklyStatsCalculator.completionRateOrNull(0, 0))
        assertEquals(0f, WeeklyStatsCalculator.completionRateOrNull(4, 0))
        assertEquals(1f, WeeklyStatsCalculator.completionRateOrNull(4, 4))
    }

    @Test
    fun `formats only the contracted review statistics`() {
        val stats = WeeklyStatsCalculator.calculate(
            weekStart,
            emptyList(),
            emptyList(),
            emptyList(),
            ZoneOffset.UTC,
            4,
        )

        val json = Json.parseToJsonElement(WeeklyStatsPromptFormatter.encode(stats)).jsonObject

        assertEquals(setOf("weekStart", "overallRate", "tasks", "pointsEarned", "pointsSpent"), json.keys)
        assertEquals(0, json["tasks"]?.jsonArray?.size)
    }

    private fun checkIn(taskId: Long, offset: Long, status: CheckInStatus, minutes: Int?) = CheckInEntity(
        taskId = taskId,
        epochDay = weekStart + offset,
        status = status,
        actualMinutes = minutes,
        createdAt = 0,
    )
}
