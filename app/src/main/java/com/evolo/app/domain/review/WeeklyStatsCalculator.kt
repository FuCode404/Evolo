package com.evolo.app.domain.review

import com.evolo.app.data.db.CheckInEntity
import com.evolo.app.data.db.CheckInStatus
import com.evolo.app.data.db.LedgerReason
import com.evolo.app.data.db.PointsLedgerEntity
import com.evolo.app.data.db.TaskEntity
import com.evolo.app.domain.TaskSchedule
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlinx.serialization.Serializable

@Serializable
data class TaskWeekStats(
    val taskId: Long,
    val title: String,
    val scheduledDays: Int,
    val doneDays: Int,
    val leaveDays: Int,
    val avgActualMinutes: Int?,
    val targetMinutes: Int?,
)

@Serializable
data class DayStats(
    val epochDay: Long,
    val scheduledTasks: Int,
    val completedTasks: Int,
) {
    val completionRate: Float
        get() = if (scheduledTasks == 0) 0f else completedTasks.toFloat() / scheduledTasks
}

@Serializable
data class WeekStats(
    val weekStart: String,
    val overallRate: Double,
    val tasks: List<TaskWeekStats>,
    val pointsEarned: Int,
    val pointsSpent: Int,
    val days: List<DayStats>,
)

object WeeklyStatsCalculator {
    fun completionRateOrNull(scheduledTasks: Int, completedTasks: Int): Float? {
        require(scheduledTasks >= 0 && completedTasks in 0..scheduledTasks)
        return if (scheduledTasks == 0) null else completedTasks.toFloat() / scheduledTasks
    }

    fun previousWeekStart(todayEpochDay: Long): Long =
        LocalDate.ofEpochDay(todayEpochDay)
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            .minusWeeks(1)
            .toEpochDay()

    fun calculate(
        weekStartEpochDay: Long,
        tasks: List<TaskEntity>,
        checkIns: List<CheckInEntity>,
        ledger: List<PointsLedgerEntity>,
        zoneId: ZoneId,
        dayStartHour: Int,
    ): WeekStats {
        require(LocalDate.ofEpochDay(weekStartEpochDay).dayOfWeek == DayOfWeek.MONDAY)
        require(dayStartHour in 0..23)
        val days = calculateDays(weekStartEpochDay, weekStartEpochDay + 6, tasks, checkIns, zoneId, dayStartHour)
        val checkInsByTaskAndDay = checkIns.associateBy { it.taskId to it.epochDay }
        val taskStats = tasks.mapNotNull { task ->
            val scheduledDays = days.mapNotNull { day ->
                day.epochDay.takeIf {
                    TaskSchedule.wasActiveOn(task, it, zoneId, dayStartHour) &&
                        TaskSchedule.isScheduled(task.scheduleType, task.weekdayMask, it)
                }
            }
            if (scheduledDays.isEmpty()) return@mapNotNull null
            val entries = scheduledDays.mapNotNull { epochDay -> checkInsByTaskAndDay[task.id to epochDay] }
            val doneMinutes = entries.filter { it.status == CheckInStatus.DONE }.mapNotNull(CheckInEntity::actualMinutes)
            TaskWeekStats(
                taskId = task.id,
                title = task.title,
                scheduledDays = scheduledDays.size,
                doneDays = entries.count { it.status == CheckInStatus.DONE },
                leaveDays = entries.count { it.status == CheckInStatus.LEAVE },
                avgActualMinutes = doneMinutes.takeIf { it.isNotEmpty() }?.average()?.toInt(),
                targetMinutes = task.targetMinutes,
            )
        }
        val scheduledCount = days.sumOf(DayStats::scheduledTasks)
        val completedCount = days.sumOf(DayStats::completedTasks)
        val from = weekStartEpochDay
        val until = from + 6
        return WeekStats(
            weekStart = LocalDate.ofEpochDay(weekStartEpochDay).toString(),
            overallRate = if (scheduledCount == 0) 0.0 else completedCount.toDouble() / scheduledCount,
            tasks = taskStats,
            pointsEarned = ledger.filter { it.epochDay in from..until && it.delta > 0 }.sumOf(PointsLedgerEntity::delta),
            pointsSpent = ledger
                .filter { it.epochDay in from..until && it.reason == LedgerReason.REDEEM }
                .sumOf { -it.delta },
            days = days,
        )
    }

    fun calculateDays(
        fromEpochDay: Long,
        toEpochDay: Long,
        tasks: List<TaskEntity>,
        checkIns: List<CheckInEntity>,
        zoneId: ZoneId,
        dayStartHour: Int,
    ): List<DayStats> {
        require(fromEpochDay <= toEpochDay)
        require(dayStartHour in 0..23)
        val checkInsByTaskAndDay = checkIns.associateBy { it.taskId to it.epochDay }
        return (fromEpochDay..toEpochDay).map { epochDay ->
            val dueTasks = tasks.filter { task ->
                TaskSchedule.wasActiveOn(task, epochDay, zoneId, dayStartHour) &&
                    TaskSchedule.isScheduled(task.scheduleType, task.weekdayMask, epochDay)
            }
            DayStats(
                epochDay = epochDay,
                scheduledTasks = dueTasks.size,
                completedTasks = dueTasks.count { task ->
                    checkInsByTaskAndDay[task.id to epochDay]?.status in COMPLETED_STATUSES
                },
            )
        }
    }

    private val COMPLETED_STATUSES = setOf(CheckInStatus.DONE, CheckInStatus.LEAVE)
}
