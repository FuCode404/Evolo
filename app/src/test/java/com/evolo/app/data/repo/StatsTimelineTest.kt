package com.evolo.app.data.repo

import com.evolo.app.data.db.TaskEntity
import com.evolo.app.domain.review.DayStats
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StatsTimelineTest {
    @Test
    fun `first plan includes archived plans and respects the day boundary`() {
        val tasks = listOf(
            TaskEntity(id = 2, title = "Later", createdAt = Instant.parse("2026-12-05T12:00:00Z").toEpochMilli()),
            TaskEntity(id = 1, title = "First", archived = true, createdAt = Instant.parse("2026-12-01T02:00:00Z").toEpochMilli()),
        )

        assertEquals(day("2026-11-30"), StatsTimeline.firstPlanDay(tasks, ZoneOffset.UTC, 4))
        assertEquals(day("2026-12-01"), StatsTimeline.firstPlanDay(tasks, ZoneOffset.UTC, 0))
    }

    @Test
    fun `no plan has no timeline or chart points`() {
        assertNull(StatsTimeline.firstPlanDay(emptyList(), ZoneOffset.UTC, 4))
        StatsPeriod.entries.forEach { assertTrue(StatsTimeline.chartPoints(emptyList(), it).isEmpty()) }
    }

    @Test
    fun `calendar padding before creation and after today is not statistical data`() {
        val days = listOf(DayStats(day("2026-12-04"), 1, 1), DayStats(day("2026-12-05"), 1, 0))
        val week = StatsTimeline.calendarWeeks(days).single()

        assertEquals(listOf(null, null, null, null), week.take(4))
        assertEquals(days, week.drop(4).take(2))
        assertNull(week.last())
        assertEquals(1, StatsTimeline.chartPoints(days, StatsPeriod.MONTH).size)
        assertEquals(day("2026-12-01"), StatsTimeline.chartPoints(days, StatsPeriod.MONTH).single().periodStartEpochDay)
    }

    @Test
    fun `completion uses task totals rather than averaging daily rates`() {
        val days = listOf(DayStats(day("2026-12-04"), 1, 1), DayStats(day("2026-12-05"), 9, 0))

        StatsPeriod.entries.forEach { period ->
            assertEquals(0.1f, StatsTimeline.chartPoints(days, period).single().completionRate!!, 0.0001f)
        }
    }

    @Test
    fun `weeks start on monday and include the incomplete current week`() {
        val points = StatsTimeline.chartPoints(
            listOf(DayStats(day("2026-12-06"), 2, 2), DayStats(day("2026-12-07"), 2, 0)),
            StatsPeriod.WEEK,
        )

        assertEquals(listOf(day("2026-11-30"), day("2026-12-07")), points.map { it.periodStartEpochDay })
        assertEquals(listOf(1f, 0f), points.map { it.completionRate })
    }

    @Test
    fun `calendar month and year boundaries do not merge different years`() {
        val days = listOf(
            DayStats(day("2025-12-31"), 1, 1),
            DayStats(day("2026-01-01"), 1, 0),
            DayStats(day("2026-12-31"), 4, 3),
            DayStats(day("2027-01-01"), 0, 0),
        )
        val months = StatsTimeline.chartPoints(days, StatsPeriod.MONTH)
        val years = StatsTimeline.chartPoints(days, StatsPeriod.YEAR)

        assertEquals(listOf("2025-12-01", "2026-01-01", "2026-12-01", "2027-01-01"), months.map { LocalDate.ofEpochDay(it.periodStartEpochDay).toString() })
        assertEquals(listOf(1f, 0.6f, null), years.map { it.completionRate })
    }

    @Test
    fun `unscheduled periods remain distinct from scheduled zero completion`() {
        val points = StatsTimeline.chartPoints(
            listOf(DayStats(day("2026-01-31"), 1, 1), DayStats(day("2026-02-01"), 0, 0), DayStats(day("2026-03-01"), 2, 0)),
            StatsPeriod.MONTH,
        )

        assertEquals(listOf(1f, null, 0f), points.map { it.completionRate })
    }

    private fun day(value: String) = LocalDate.parse(value).toEpochDay()
}
