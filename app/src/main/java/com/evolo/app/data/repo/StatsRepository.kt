package com.evolo.app.data.repo

import com.evolo.app.data.db.CheckInDao
import com.evolo.app.data.db.TaskDao
import com.evolo.app.data.settings.SettingsStore
import com.evolo.app.domain.DayClock
import com.evolo.app.domain.review.DayStats
import com.evolo.app.domain.review.WeeklyStatsCalculator
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

data class WeekChartPoint(
    val weekStartEpochDay: Long,
    val completionRate: Float?,
)

data class StatsSnapshot(
    val days: List<DayStats>,
    val weeks: List<WeekChartPoint>,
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
        val weekStart = LocalDate.ofEpochDay(today)
            .with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
            .toEpochDay()
        val start = weekStart - 25 * 7L
        val tasks = taskDao.getAll()
        val checkIns = checkInDao.getBetweenDays(start, today)
        val days = WeeklyStatsCalculator.calculateDays(
            start, today, tasks, checkIns, zoneId, settings.dayStartHour,
        )
        val weeks = (11L downTo 0L).map { offset ->
            val from = weekStart - offset * 7
            val daily = WeeklyStatsCalculator.calculateDays(
                from, minOf(today, from + 6), tasks, checkIns, zoneId, settings.dayStartHour,
            )
            val scheduled = daily.sumOf(DayStats::scheduledTasks)
            val completed = daily.sumOf(DayStats::completedTasks)
            WeekChartPoint(from, WeeklyStatsCalculator.completionRateOrNull(scheduled, completed))
        }
        return StatsSnapshot(days = days, weeks = weeks, todayEpochDay = today)
    }
}
