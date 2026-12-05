package com.evolo.app.data.repo

import com.evolo.app.data.db.CheckInDao
import com.evolo.app.data.db.TaskDao
import com.evolo.app.data.db.TaskEntity
import com.evolo.app.data.settings.SettingsStore
import com.evolo.app.domain.DayClock
import com.evolo.app.domain.review.DayStats
import com.evolo.app.domain.review.WeeklyStatsCalculator
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

data class StatsChartPoint(
    val periodStartEpochDay: Long,
    val completionRate: Float?,
)

data class StatsSnapshot(
    val days: List<DayStats>,
    val weeklyPoints: List<StatsChartPoint>,
    val monthlyPoints: List<StatsChartPoint>,
    val yearlyPoints: List<StatsChartPoint>,
    val todayEpochDay: Long,
)

@Singleton
class StatsRepository @Inject constructor(
    private val taskDao: TaskDao,
    private val checkInDao: CheckInDao,
    private val settingsStore: SettingsStore,
) {
    suspend fun load(): StatsSnapshot {
        val settings = settingsStore.get()
        val zoneId = ZoneId.systemDefault()
        val today = DayClock.todayEpochDay(Instant.now(), zoneId, settings.dayStartHour)
        val tasks = taskDao.getAll()
        val start = StatsTimeline.firstPlanDay(tasks, zoneId, settings.dayStartHour)?.takeIf { it <= today }
        val checkIns = start?.let { checkInDao.getBetweenDays(it, today) }.orEmpty()
        val days = start?.let {
            WeeklyStatsCalculator.calculateDays(it, today, tasks, checkIns, zoneId, settings.dayStartHour)
        }.orEmpty()
        return StatsSnapshot(
            days = days,
            weeklyPoints = StatsTimeline.chartPoints(days, StatsPeriod.WEEK),
            monthlyPoints = StatsTimeline.chartPoints(days, StatsPeriod.MONTH),
            yearlyPoints = StatsTimeline.chartPoints(days, StatsPeriod.YEAR),
            todayEpochDay = today,
        )
    }
}

internal enum class StatsPeriod { WEEK, MONTH, YEAR }

internal object StatsTimeline {
    fun firstPlanDay(tasks: List<TaskEntity>, zoneId: ZoneId, dayStartHour: Int): Long? =
        tasks.minOfOrNull { task ->
            DayClock.todayEpochDay(Instant.ofEpochMilli(task.createdAt), zoneId, dayStartHour)
        }

    fun calendarWeeks(days: List<DayStats>): List<List<DayStats?>> {
        if (days.isEmpty()) return emptyList()
        val weekdayOffset = LocalDate.ofEpochDay(days.first().epochDay).dayOfWeek.value - 1
        return (List<DayStats?>(weekdayOffset) { null } + days).chunked(7).map { week ->
            week + List(7 - week.size) { null }
        }
    }

    fun chartPoints(days: List<DayStats>, period: StatsPeriod): List<StatsChartPoint> =
        days.groupBy { day ->
            val date = LocalDate.ofEpochDay(day.epochDay)
            when (period) {
                StatsPeriod.WEEK -> date.minusDays(date.dayOfWeek.value - 1L)
                StatsPeriod.MONTH -> date.withDayOfMonth(1)
                StatsPeriod.YEAR -> date.withDayOfYear(1)
            }.toEpochDay()
        }.toSortedMap().map { (start, periodDays) ->
            val scheduled = periodDays.sumOf(DayStats::scheduledTasks)
            val completed = periodDays.sumOf(DayStats::completedTasks)
            StatsChartPoint(start, WeeklyStatsCalculator.completionRateOrNull(scheduled, completed))
        }
}
