package com.evolo.app.data.repo

import androidx.room.withTransaction
import com.evolo.app.data.db.CheckInDao
import com.evolo.app.data.db.CheckInEntity
import com.evolo.app.data.db.CheckInStatus
import com.evolo.app.data.db.EvoloDatabase
import com.evolo.app.data.db.LedgerReason
import com.evolo.app.data.db.PointsLedgerDao
import com.evolo.app.data.db.PointsLedgerEntity
import com.evolo.app.data.db.TaskDao
import com.evolo.app.data.db.TaskEntity
import com.evolo.app.data.settings.SettingsStore
import com.evolo.app.data.settings.UserSettings
import com.evolo.app.domain.DayClock
import com.evolo.app.domain.DayProgress
import com.evolo.app.domain.PointsRules
import com.evolo.app.domain.StreakCalculator
import com.evolo.app.domain.TaskSchedule
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

class LeaveQuotaExceededException : IllegalStateException("本月请假券已用完")

@Singleton
class CheckInRepository @Inject constructor(
    private val database: EvoloDatabase,
    private val taskDao: TaskDao,
    private val checkInDao: CheckInDao,
    private val pointsLedgerDao: PointsLedgerDao,
    private val settingsStore: SettingsStore,
) {
    fun observeForDay(epochDay: Long): Flow<List<CheckInEntity>> =
        checkInDao.observeForDay(epochDay)

    suspend fun getBetweenDays(fromEpochDay: Long, toEpochDay: Long): List<CheckInEntity> =
        checkInDao.getBetweenDays(fromEpochDay, toEpochDay)

    suspend fun setDone(
        taskId: Long,
        epochDay: Long,
        actualMinutes: Int? = null,
        note: String? = null,
    ) {
        require(actualMinutes == null || actualMinutes >= 0)
        val settings = settingsStore.get()
        database.withTransaction {
            val task = requireScheduledTask(taskId, epochDay, settings)
            val existing = checkInDao.getForTaskAndDay(taskId, epochDay)
            val checkIn = when (existing?.status) {
                CheckInStatus.DONE -> existing.copy(
                    actualMinutes = actualMinutes ?: existing.actualMinutes,
                    note = note?.trim()?.takeIf(String::isNotEmpty) ?: existing.note,
                ).also { checkInDao.update(it) }
                CheckInStatus.LEAVE -> existing.copy(
                    status = CheckInStatus.DONE,
                    actualMinutes = actualMinutes,
                    note = note?.trim()?.takeIf(String::isNotEmpty),
                ).also { checkInDao.update(it) }
                null -> CheckInEntity(
                    taskId = task.id,
                    epochDay = epochDay,
                    status = CheckInStatus.DONE,
                    actualMinutes = actualMinutes,
                    note = note?.trim()?.takeIf(String::isNotEmpty),
                    createdAt = System.currentTimeMillis(),
                ).let { checkInDao.insert(it); checkInDao.getForTaskAndDay(taskId, epochDay)!! }
            }

            if (pointsLedgerDao.getForReasonAndReference(LedgerReason.TASK_DONE, checkIn.id) == null) {
                pointsLedgerDao.insert(
                    PointsLedgerEntity(
                        delta = PointsRules.taskCompletion(task.points),
                        reason = LedgerReason.TASK_DONE,
                        refId = checkIn.id,
                        epochDay = epochDay,
                        createdAt = System.currentTimeMillis(),
                    ),
                )
            }
            awardCompletionBonuses(epochDay, settings)
        }
    }

    suspend fun leave(taskId: Long, epochDay: Long) {
        val settings = settingsStore.get()
        database.withTransaction {
            requireScheduledTask(taskId, epochDay, settings)
            val existing = checkInDao.getForTaskAndDay(taskId, epochDay)
            if (existing?.status == CheckInStatus.LEAVE) return@withTransaction
            require(existing == null) { "任务已经完成" }

            val monthStart = LocalDate.ofEpochDay(epochDay)
                .withDayOfMonth(1)
                .toEpochDay()
            if (checkInDao.countLeaves(monthStart, epochDay) >= settings.monthlyLeaveQuota) {
                throw LeaveQuotaExceededException()
            }

            checkInDao.insert(
                CheckInEntity(
                    taskId = taskId,
                    epochDay = epochDay,
                    status = CheckInStatus.LEAVE,
                    createdAt = System.currentTimeMillis(),
                ),
            )
            awardCompletionBonuses(epochDay, settings)
        }
    }

    suspend fun cancel(taskId: Long, epochDay: Long) {
        val settings = settingsStore.get()
        database.withTransaction {
            val checkIn = checkInDao.getForTaskAndDay(taskId, epochDay) ?: return@withTransaction
            if (checkIn.status == CheckInStatus.DONE) {
                val earned = pointsLedgerDao.getForReasonAndReference(
                    LedgerReason.TASK_DONE,
                    checkIn.id,
                )
                if (earned != null && pointsLedgerDao.getForReasonAndReference(LedgerReason.REVOKE, earned.id) == null) {
                    pointsLedgerDao.insert(
                        PointsLedgerEntity(
                            delta = PointsRules.taskRevocation(earned.delta),
                            reason = LedgerReason.REVOKE,
                            refId = earned.id,
                            epochDay = epochDay,
                            createdAt = System.currentTimeMillis(),
                        ),
                    )
                }
            }
            checkInDao.delete(checkIn)
            revokeDailyBonusIfIncomplete(epochDay, settings)
        }
    }

    suspend fun currentStreak(todayEpochDay: Long, settings: UserSettings): Int {
        val progress = buildProgress(todayEpochDay, settings)
        return StreakCalculator.currentStreak(progress, todayEpochDay)
    }

    suspend fun leaveCountForMonth(epochDay: Long): Int {
        val from = LocalDate.ofEpochDay(epochDay).withDayOfMonth(1).toEpochDay()
        return checkInDao.countLeaves(from, epochDay)
    }

    private suspend fun requireScheduledTask(
        taskId: Long,
        epochDay: Long,
        settings: UserSettings,
    ): TaskEntity {
        val task = requireNotNull(taskDao.getById(taskId)) { "任务不存在" }
        val activeOnDay = TaskSchedule.wasActiveOn(
            task = task,
            epochDay = epochDay,
            zoneId = ZoneId.systemDefault(),
            dayStartHour = settings.dayStartHour,
        )
        require(activeOnDay && TaskSchedule.isScheduled(task.scheduleType, task.weekdayMask, epochDay)) {
            "这一天没有安排该任务"
        }
        return task
    }

    private suspend fun awardCompletionBonuses(epochDay: Long, settings: UserSettings) {
        val dueTasks = scheduledTasksOn(epochDay, settings)
        val checkIns = checkInDao.getForDay(epochDay)
        val checkedTaskIds = checkIns
            .filter { it.status == CheckInStatus.DONE || it.status == CheckInStatus.LEAVE }
            .mapTo(mutableSetOf(), CheckInEntity::taskId)
        val bonus = PointsRules.dailyBonus(
            scheduledTaskCount = dueTasks.size,
            completedOrLeaveTaskCount = dueTasks.count { it.id in checkedTaskIds },
            bonusPoints = settings.dailyBonusPoints,
        )
        if (bonus > 0 && pointsLedgerDao.getForReasonAndDay(LedgerReason.DAY_BONUS, epochDay) == null) {
            pointsLedgerDao.insert(
                PointsLedgerEntity(
                    delta = bonus,
                    reason = LedgerReason.DAY_BONUS,
                    epochDay = epochDay,
                    createdAt = System.currentTimeMillis(),
                ),
            )
        }

        val streakBonus = PointsRules.streakMilestonePoints(currentStreak(epochDay, settings))
        if (streakBonus > 0 && pointsLedgerDao.getForReasonAndDay(LedgerReason.STREAK_BONUS, epochDay) == null) {
            pointsLedgerDao.insert(
                PointsLedgerEntity(
                    delta = streakBonus,
                    reason = LedgerReason.STREAK_BONUS,
                    epochDay = epochDay,
                    createdAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    private suspend fun revokeDailyBonusIfIncomplete(epochDay: Long, settings: UserSettings) {
        val bonus = pointsLedgerDao.getForReasonAndDay(LedgerReason.DAY_BONUS, epochDay) ?: return
        val dueTasks = scheduledTasksOn(epochDay, settings)
        val checkIns = checkInDao.getForDay(epochDay)
        val completedIds = checkIns
            .filter { it.status == CheckInStatus.DONE || it.status == CheckInStatus.LEAVE }
            .mapTo(mutableSetOf(), CheckInEntity::taskId)
        val stillComplete = dueTasks.isNotEmpty() && dueTasks.all { it.id in completedIds }
        if (!stillComplete && pointsLedgerDao.getForReasonAndReference(LedgerReason.REVOKE, bonus.id) == null) {
            pointsLedgerDao.insert(
                PointsLedgerEntity(
                    delta = -bonus.delta,
                    reason = LedgerReason.REVOKE,
                    refId = bonus.id,
                    epochDay = epochDay,
                    createdAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    private suspend fun scheduledTasksOn(epochDay: Long, settings: UserSettings): List<TaskEntity> =
        taskDao.getAll().filter { task ->
            TaskSchedule.wasActiveOn(task, epochDay, ZoneId.systemDefault(), settings.dayStartHour) &&
                TaskSchedule.isScheduled(task.scheduleType, task.weekdayMask, epochDay)
        }

    private suspend fun buildProgress(todayEpochDay: Long, settings: UserSettings): List<DayProgress> {
        val tasks = taskDao.getAll()
        if (tasks.isEmpty()) return emptyList()
        val zoneId = ZoneId.systemDefault()
        val firstDay = tasks.minOf { task ->
            DayClock.todayEpochDay(Instant.ofEpochMilli(task.createdAt), zoneId, settings.dayStartHour)
        }
        val checkIns = checkInDao.getBetweenDays(firstDay, todayEpochDay)
            .groupBy(CheckInEntity::epochDay)
        val progress = mutableListOf<DayProgress>()
        var day = firstDay
        while (day <= todayEpochDay) {
            val scheduled = tasks.filter { task ->
                TaskSchedule.wasActiveOn(task, day, zoneId, settings.dayStartHour) &&
                    TaskSchedule.isScheduled(task.scheduleType, task.weekdayMask, day)
            }
            if (scheduled.isNotEmpty()) {
                val completedIds = checkIns[day]
                    .orEmpty()
                    .filter { it.status == CheckInStatus.DONE || it.status == CheckInStatus.LEAVE }
                    .mapTo(mutableSetOf(), CheckInEntity::taskId)
                progress += DayProgress(
                    epochDay = day,
                    scheduledTaskCount = scheduled.size,
                    completedOrLeaveTaskCount = scheduled.count { it.id in completedIds },
                )
            }
            day++
        }
        return progress
    }
}
