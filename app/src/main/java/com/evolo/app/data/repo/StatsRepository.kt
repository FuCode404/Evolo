package com.evolo.app.data.repo

import com.evolo.app.data.db.CheckInDao
import com.evolo.app.data.db.CheckInEntity
import com.evolo.app.data.db.CheckInStatus
import com.evolo.app.data.db.LedgerReason
import com.evolo.app.data.db.PointsLedgerEntity
import com.evolo.app.data.db.PointsLedgerDao
import com.evolo.app.data.db.ReviewDao
import com.evolo.app.data.db.TaskDao
import com.evolo.app.data.db.TaskEntity
import com.evolo.app.data.settings.SettingsStore
import com.evolo.app.domain.DayClock
import com.evolo.app.domain.DayProgress
import com.evolo.app.domain.StreakCalculator
import com.evolo.app.domain.TaskSchedule
import com.evolo.app.domain.review.DayStats
import com.evolo.app.domain.review.WeeklyStatsCalculator
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import javax.inject.Singleton

data class StatsChartPoint(
    val periodStartEpochDay: Long,
    val completionRate: Float?,
    val scheduledTasks: Int,
    val completedTasks: Int,
    val isToday: Boolean = false,
)

data class TaskCompletionRate(
    val taskId: Long,
    val title: String,
    val completionRate: Float,
    val scheduledTasks: Int,
    val completedTasks: Int,
    val leaveTasks: Int,
)

data class StatsSnapshot(
    val days: List<DayStats>,
    val heatmapDays: List<DayStats?>,
    val weeklyPoints: List<StatsChartPoint>,
    val monthlyPoints: List<StatsChartPoint>,
    val yearlyPoints: List<StatsChartPoint>,
    val weeklyCompletionRate: Float?,
    val currentStreak: Int,
    val cumulativePoints: Int,
    val weeklyTaskRates: List<TaskCompletionRate>,
    val monthlyTaskRates: List<TaskCompletionRate>,
    val yearlyTaskRates: List<TaskCompletionRate>,
    val tasks: List<TaskEntity>,
    val checkIns: List<CheckInEntity>,
    val dayStartHour: Int,
    val zoneId: String,
    val todayEpochDay: Long,
    val previousWeekStartEpochDay: Long,
    val hasUnviewedPreviousWeekReview: Boolean,
)

@Singleton
class StatsRepository @Inject constructor(
    private val taskDao: TaskDao,
    private val checkInDao: CheckInDao,
    private val pointsLedgerDao: PointsLedgerDao,
    private val reviewDao: ReviewDao,
    private val settingsStore: SettingsStore,
) {
    suspend fun load(): StatsSnapshot {
        val settings = settingsStore.get()
        val zoneId = ZoneId.systemDefault()
        val today = DayClock.todayEpochDay(Instant.now(), zoneId, settings.dayStartHour)
        val date = LocalDate.ofEpochDay(today)
        val tasks = taskDao.getAll()
        val start = StatsTimeline.firstPlanDay(tasks, zoneId, settings.dayStartHour)
            ?.takeIf { it <= today }
        val checkIns = start?.let { checkInDao.getBetweenDays(it, today) }.orEmpty()
        val days = start?.let {
            WeeklyStatsCalculator.calculateDays(it, today, tasks, checkIns, zoneId, settings.dayStartHour)
        }.orEmpty()
        val daysByEpoch = days.associateBy(DayStats::epochDay)
        val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()
        val weekRangeStart = StatsTimeline.dailyWindow(today, 7).first()
        val monthRangeStart = StatsTimeline.dailyWindow(today, 30).first()
        val yearRangeStart = StatsTimeline.yearWindowStart(today)
        val currentWeekDays = days.filter { it.epochDay in monday..today }
        val previousWeekStart = WeeklyStatsCalculator.previousWeekStart(today)
        val lastViewed = settings.lastViewedReviewWeekStartEpochDay
        val previousWeekReview = reviewDao.getForWeek(previousWeekStart)
        val progress = days.map {
            DayProgress(it.epochDay, it.scheduledTasks, it.completedTasks)
        }
        val ledgers = pointsLedgerDao.getAll()
        val cumulativePoints = StatsTimeline.cumulativePoints(ledgers)

        return StatsSnapshot(
            days = days,
            heatmapDays = StatsTimeline.heatmapDays(today, start, daysByEpoch),
            weeklyPoints = StatsTimeline.dailyPoints(weekRangeStart, today, daysByEpoch, today),
            monthlyPoints = StatsTimeline.dailyPoints(monthRangeStart, today, daysByEpoch, today),
            yearlyPoints = StatsTimeline.monthlyPoints(date, daysByEpoch, today),
            weeklyCompletionRate = StatsTimeline.completionRate(currentWeekDays),
            currentStreak = StatsTimeline.currentStreak(progress, today),
            cumulativePoints = cumulativePoints,
            weeklyTaskRates = StatsTimeline.taskCompletionRates(
                tasks, checkIns, weekRangeStart, today, zoneId, settings.dayStartHour,
            ),
            monthlyTaskRates = StatsTimeline.taskCompletionRates(
                tasks, checkIns, monthRangeStart, today, zoneId, settings.dayStartHour,
            ),
            yearlyTaskRates = StatsTimeline.taskCompletionRates(
                tasks, checkIns, yearRangeStart, today, zoneId, settings.dayStartHour,
            ),
            tasks = tasks,
            checkIns = checkIns,
            dayStartHour = settings.dayStartHour,
            zoneId = zoneId.id,
            todayEpochDay = today,
            previousWeekStartEpochDay = previousWeekStart,
            hasUnviewedPreviousWeekReview = previousWeekReview != null &&
                (lastViewed == null || previousWeekStart > lastViewed),
        )
    }
}

internal enum class StatsPeriod { WEEK, MONTH, YEAR }

internal object StatsTimeline {
    fun cumulativePoints(ledger: List<PointsLedgerEntity>): Int =
        ledger.filter { it.reason != LedgerReason.REDEEM }.sumOf { it.delta }

    fun currentStreak(progress: List<DayProgress>, todayEpochDay: Long): Int =
        StreakCalculator.currentStreak(progress, todayEpochDay)

    fun dailyWindow(todayEpochDay: Long, slotCount: Int): LongRange {
        require(slotCount > 0)
        return (todayEpochDay - slotCount + 1)..todayEpochDay
    }

    fun yearWindowStart(todayEpochDay: Long): Long =
        LocalDate.ofEpochDay(todayEpochDay).withDayOfMonth(1).minusMonths(11).toEpochDay()

    fun firstPlanDay(tasks: List<TaskEntity>, zoneId: ZoneId, dayStartHour: Int): Long? =
        tasks.minOfOrNull { task ->
            DayClock.todayEpochDay(Instant.ofEpochMilli(task.createdAt), zoneId, dayStartHour)
        }

    fun completionRate(days: List<DayStats>): Float? {
        val scheduled = days.sumOf(DayStats::scheduledTasks)
        val completed = days.sumOf(DayStats::completedTasks)
        return WeeklyStatsCalculator.completionRateOrNull(scheduled, completed)
    }

    fun heatmapDays(todayEpochDay: Long, firstPlanDay: Long?, daysByEpoch: Map<Long, DayStats>): List<DayStats?> {
        val today = LocalDate.ofEpochDay(todayEpochDay)
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()
        val start = weekStart - 11 * 7L
        return (start..start + 83).map { epochDay ->
            when {
                epochDay > todayEpochDay -> null
                firstPlanDay == null || epochDay < firstPlanDay -> DayStats(epochDay, 0, 0)
                else -> daysByEpoch[epochDay] ?: DayStats(epochDay, 0, 0)
            }
        }
    }

    fun dailyPoints(
        fromEpochDay: Long,
        throughEpochDay: Long,
        daysByEpoch: Map<Long, DayStats>,
        todayEpochDay: Long,
    ): List<StatsChartPoint> = (fromEpochDay..throughEpochDay).map { epochDay ->
        val stats = daysByEpoch[epochDay]
        StatsChartPoint(
            periodStartEpochDay = epochDay,
            completionRate = stats?.let { completionRate(listOf(it)) },
            scheduledTasks = stats?.scheduledTasks ?: 0,
            completedTasks = stats?.completedTasks ?: 0,
            isToday = epochDay == todayEpochDay,
        )
    }

    fun monthlyPoints(
        today: LocalDate,
        daysByEpoch: Map<Long, DayStats>,
        todayEpochDay: Long,
    ): List<StatsChartPoint> = (11L downTo 0L).map { offset ->
        val month = today.withDayOfMonth(1).minusMonths(offset)
        val from = month.toEpochDay()
        val until = minOf(month.withDayOfMonth(month.lengthOfMonth()).toEpochDay(), todayEpochDay)
        val periodDays = (from..until).mapNotNull(daysByEpoch::get)
        StatsChartPoint(
            periodStartEpochDay = from,
            completionRate = completionRate(periodDays),
            scheduledTasks = periodDays.sumOf(DayStats::scheduledTasks),
            completedTasks = periodDays.sumOf(DayStats::completedTasks),
            isToday = offset == 0L,
        )
    }

    fun taskCompletionRates(
        tasks: List<TaskEntity>,
        checkIns: List<CheckInEntity>,
        fromEpochDay: Long,
        throughEpochDay: Long,
        zoneId: ZoneId,
        dayStartHour: Int,
    ): List<TaskCompletionRate> {
        if (tasks.isEmpty() || fromEpochDay > throughEpochDay) return emptyList()
        val checkInsByTaskDay = checkIns.associateBy { it.taskId to it.epochDay }
        return tasks.mapNotNull { task ->
            val scheduledDays = (fromEpochDay..throughEpochDay).filter { epochDay ->
                TaskSchedule.wasActiveOn(task, epochDay, zoneId, dayStartHour) &&
                    TaskSchedule.isScheduled(task.scheduleType, task.weekdayMask, epochDay)
            }
            if (scheduledDays.isEmpty()) return@mapNotNull null
            val statuses = scheduledDays.mapNotNull { day -> checkInsByTaskDay[task.id to day]?.status }
            val completed = statuses.count { it == CheckInStatus.DONE || it == CheckInStatus.LEAVE }
            val leaves = statuses.count { it == CheckInStatus.LEAVE }
            TaskCompletionRate(
                taskId = task.id,
                title = task.title,
                completionRate = completed.toFloat() / scheduledDays.size,
                scheduledTasks = scheduledDays.size,
                completedTasks = completed,
                leaveTasks = leaves,
            )
        }.sortedWith(compareByDescending<TaskCompletionRate> { it.completionRate }.thenBy(TaskCompletionRate::title))
    }

    fun tasksForDay(
        tasks: List<TaskEntity>,
        checkIns: List<CheckInEntity>,
        epochDay: Long,
        zoneId: ZoneId,
        dayStartHour: Int,
    ): List<StatsDayTask> {
        val statusByTask = checkIns.asSequence()
            .filter { it.epochDay == epochDay }
            .associateBy(CheckInEntity::taskId)
        return tasks.filter { task ->
            TaskSchedule.wasActiveOn(task, epochDay, zoneId, dayStartHour) &&
                TaskSchedule.isScheduled(task.scheduleType, task.weekdayMask, epochDay)
        }.sortedWith(compareBy(TaskEntity::sortOrder, TaskEntity::createdAt, TaskEntity::id)).map { task ->
            StatsDayTask(task, statusByTask[task.id]?.status)
        }
    }
}

data class StatsDayTask(val task: TaskEntity, val status: CheckInStatus?)
