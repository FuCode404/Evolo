package com.evolo.app.data.repo

import com.evolo.app.data.db.CheckInEntity
import com.evolo.app.data.db.CheckInStatus
import com.evolo.app.data.db.LedgerReason
import com.evolo.app.data.db.PointsLedgerEntity
import com.evolo.app.data.db.ScheduleType
import com.evolo.app.data.db.TaskEntity
import com.evolo.app.domain.review.DayStats
import com.evolo.app.domain.DayProgress
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StatsTimelineTest {
    @Test
    fun `today occupies its own weekday row in the last heatmap column`() {
        val monday = LocalDate.parse("2026-12-07")
        repeat(7) { weekday ->
            val today = monday.plusDays(weekday.toLong()).toEpochDay()
            val days = StatsTimeline.heatmapDays(today, today, emptyMap())
            assertEquals(today, days[77 + weekday]?.epochDay)
            assertEquals(1, days.count { it?.epochDay == today })
        }
    }

    @Test
    fun `fixed daily windows include today and have seven and thirty slots`() {
        val today = day("2026-12-05")

        assertEquals(7, StatsTimeline.dailyWindow(today, 7).count())
        assertEquals(day("2026-11-29"), StatsTimeline.dailyWindow(today, 7).first())
        assertEquals(today, StatsTimeline.dailyWindow(today, 7).last())
        assertEquals(30, StatsTimeline.dailyWindow(today, 30).count())
        assertEquals(day("2026-11-06"), StatsTimeline.dailyWindow(today, 30).first())
    }

    @Test
    fun `year window contains current month and eleven earlier months`() {
        assertEquals(day("2026-01-01"), StatsTimeline.yearWindowStart(day("2026-12-05")))
        assertEquals(day("2025-02-01"), StatsTimeline.yearWindowStart(day("2026-01-31")))
    }

    @Test
    fun `year chart always contains twelve months ending with the current month`() {
        val today = LocalDate.parse("2026-12-05")
        val points = StatsTimeline.monthlyPoints(today, emptyMap(), today.toEpochDay())

        assertEquals(12, points.size)
        assertEquals(day("2026-01-01"), points.first().periodStartEpochDay)
        assertEquals(day("2026-12-01"), points.last().periodStartEpochDay)
        assertTrue(points.all { it.completionRate == null })
    }

    @Test
    fun `daily chart window has one marked today slot and excludes future days`() {
        val today = day("2026-12-05")
        val points = StatsTimeline.dailyPoints(today - 6, today, emptyMap(), today)

        assertEquals(7, points.size)
        assertEquals(1, points.count(StatsChartPoint::isToday))
        assertTrue(points.dropLast(1).none(StatsChartPoint::isToday))
        assertNull(points.last().completionRate)
    }

    @Test
    fun `first plan includes archived plans and respects day boundary`() {
        val tasks = listOf(
            TaskEntity(id = 2, title = "Later", createdAt = instant("2026-12-05T12:00:00Z")),
            TaskEntity(id = 1, title = "First", archived = true, createdAt = instant("2026-12-01T02:00:00Z")),
        )

        assertEquals(day("2026-11-30"), StatsTimeline.firstPlanDay(tasks, ZoneOffset.UTC, 4))
        assertEquals(day("2026-12-01"), StatsTimeline.firstPlanDay(tasks, ZoneOffset.UTC, 0))
        assertNull(StatsTimeline.firstPlanDay(emptyList(), ZoneOffset.UTC, 4))
    }

    @Test
    fun `heatmap has twelve monday-first weeks with pre-plan blanks and future slots`() {
        val today = day("2026-12-05")
        val start = day("2026-12-03")
        val slots = StatsTimeline.heatmapDays(today, start, mapOf(start to DayStats(start, 2, 1)))

        assertEquals(84, slots.size)
        assertEquals(day("2026-09-14"), slots.first()?.epochDay)
        assertEquals(DayStats(start, 2, 1), slots.lastOrNull { it?.epochDay == start })
        assertNull(slots.last())
        assertTrue(slots.filterNotNull().filter { it.epochDay < start }.all { it.scheduledTasks == 0 })
    }

    @Test
    fun `no scheduled tasks are missing data and scheduled zero is zero percent`() {
        assertNull(StatsTimeline.completionRate(listOf(DayStats(day("2026-12-01"), 0, 0))))
        assertEquals(0f, StatsTimeline.completionRate(listOf(DayStats(day("2026-12-01"), 3, 0)))!!, 0f)
    }

    @Test
    fun `streak skips days without tasks and treats leave as complete`() {
        val yesterday = day("2026-12-04")
        val today = day("2026-12-05")
        val progress = listOf(
            DayProgress(yesterday - 1, 0, 0),
            DayProgress(yesterday, 1, 1),
            DayProgress(today, 0, 0),
        )

        assertEquals(1, StatsTimeline.currentStreak(progress, today))
    }

    @Test
    fun `earned points exclude redemptions but include revoked earned points`() {
        val entries = listOf(
            PointsLedgerEntity(id = 1, delta = 10, reason = LedgerReason.TASK_DONE, epochDay = 1, createdAt = 1),
            PointsLedgerEntity(id = 2, delta = 5, reason = LedgerReason.DAY_BONUS, epochDay = 1, createdAt = 2),
            PointsLedgerEntity(id = 3, delta = -8, reason = LedgerReason.REVOKE, epochDay = 1, createdAt = 3),
            PointsLedgerEntity(id = 4, delta = -4, reason = LedgerReason.REDEEM, epochDay = 1, createdAt = 4),
        )

        assertEquals(7, StatsTimeline.cumulativePoints(entries))
    }

    @Test
    fun `completion is task weighted and leave counts as complete`() {
        val date = day("2026-12-01")
        val task = TaskEntity(id = 1, title = "Read", createdAt = instant("2026-11-01T12:00:00Z"))
        val checkIns = listOf(
            CheckInEntity(taskId = 1, epochDay = date, status = CheckInStatus.LEAVE, createdAt = 1),
            CheckInEntity(taskId = 1, epochDay = date + 1, status = CheckInStatus.DONE, createdAt = 2),
        )
        val values = StatsTimeline.taskCompletionRates(
            listOf(task), checkIns, date, date + 1, ZoneOffset.UTC, dayStartHour = 4,
        )

        assertEquals(1, values.size)
        assertEquals(1f, values.single().completionRate, 0f)
        assertEquals(2, values.single().scheduledTasks)
        assertEquals(2, values.single().completedTasks)
        assertEquals(1, values.single().leaveTasks)
    }

    @Test
    fun `task rates exclude dates before creation and after archive`() {
        val first = day("2026-12-01")
        val last = day("2026-12-07")
        val task = TaskEntity(
            id = 1,
            title = "Short plan",
            archived = true,
            archivedAtEpochDay = day("2026-12-05"),
            createdAt = instant("2026-12-03T12:00:00Z"),
        )
        val checkIns = listOf(
            CheckInEntity(taskId = 1, epochDay = day("2026-12-04"), status = CheckInStatus.DONE, createdAt = 1),
            CheckInEntity(taskId = 1, epochDay = day("2026-12-06"), status = CheckInStatus.DONE, createdAt = 2),
        )

        val rates = StatsTimeline.taskCompletionRates(
            listOf(task), checkIns, first, last, ZoneOffset.UTC, dayStartHour = 4,
        )

        assertEquals(2, rates.single().scheduledTasks)
        assertEquals(0.5f, rates.single().completionRate, 0f)
    }

    @Test
    fun `weekday schedule and daily details honor scheduled dates only`() {
        val monday = day("2026-12-07")
        val task = TaskEntity(
            id = 2,
            title = "Monday task",
            scheduleType = ScheduleType.WEEKDAYS,
            weekdayMask = 1,
            createdAt = instant("2026-12-01T12:00:00Z"),
        )
        val details = StatsTimeline.tasksForDay(listOf(task), emptyList(), monday, ZoneOffset.UTC, 4)

        assertEquals(1, details.size)
        assertEquals(null, details.single().status)
        assertTrue(StatsTimeline.tasksForDay(listOf(task), emptyList(), monday + 1, ZoneOffset.UTC, 4).isEmpty())
    }

    private fun day(value: String) = LocalDate.parse(value).toEpochDay()
    private fun instant(value: String) = Instant.parse(value).toEpochMilli()
}
