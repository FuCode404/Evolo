package com.evolo.app.data.repo

import androidx.room.withTransaction
import com.evolo.app.data.db.CheckInDao
import com.evolo.app.data.db.EvoloDatabase
import com.evolo.app.data.db.ReviewAdjustmentEntity
import com.evolo.app.data.db.ReviewDao
import com.evolo.app.data.db.ReviewStatus
import com.evolo.app.data.db.ScheduleType
import com.evolo.app.data.db.TaskDao
import com.evolo.app.data.db.WeeklyReviewEntity
import com.evolo.app.data.db.PointsLedgerDao
import com.evolo.app.data.settings.UserSettings
import com.evolo.app.domain.review.ProposedReview
import com.evolo.app.domain.review.ReviewValidator
import com.evolo.app.domain.review.TaskReviewValues
import com.evolo.app.domain.review.WeekStats
import com.evolo.app.domain.review.WeeklyStatsCalculator
import com.evolo.app.reminder.ReminderScheduler
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WeeklyReviewRepository @Inject constructor(
    private val database: EvoloDatabase,
    private val taskDao: TaskDao,
    private val checkInDao: CheckInDao,
    private val pointsLedgerDao: PointsLedgerDao,
    private val reviewDao: ReviewDao,
    private val reminderScheduler: ReminderScheduler,
) {
    suspend fun isReviewApplied(weekStartEpochDay: Long): Boolean =
        reviewDao.getForWeek(weekStartEpochDay)?.status == ReviewStatus.APPLIED

    suspend fun findForWeek(weekStartEpochDay: Long) = reviewDao.getForWeek(weekStartEpochDay)

    suspend fun stats(weekStartEpochDay: Long, settings: UserSettings): WeekStats {
        val zoneId = ZoneId.systemDefault()
        return WeeklyStatsCalculator.calculate(
            weekStartEpochDay = weekStartEpochDay,
            tasks = taskDao.getAll(),
            checkIns = checkInDao.getBetweenDays(weekStartEpochDay, weekStartEpochDay + 6),
            ledger = pointsLedgerDao.getBetweenDays(weekStartEpochDay, weekStartEpochDay + 6),
            zoneId = zoneId,
            dayStartHour = settings.dayStartHour,
        )
    }

    fun observe(reviewId: Long) = reviewDao.observeWithAdjustments(reviewId)

    suspend fun createReview(weekStartEpochDay: Long, stats: WeekStats, proposed: ProposedReview): Long {
        reviewDao.getForWeek(weekStartEpochDay)?.let { return it.id }
        val validated = validate(proposed)
        val taskTitles = taskDao.getAll().associate { it.id to it.title }
        return database.withTransaction {
            reviewDao.getForWeek(weekStartEpochDay)?.let { return@withTransaction it.id }
            val reviewId = reviewDao.insertReview(
                WeeklyReviewEntity(
                    weekStartEpochDay = weekStartEpochDay,
                    overallRate = stats.overallRate,
                    summary = validated.summary,
                    encouragement = validated.encouragement,
                    createdAt = System.currentTimeMillis(),
                ),
            )
            reviewDao.insertAdjustments(
                validated.adjustments.map { adjustment ->
                    ReviewAdjustmentEntity(
                        reviewId = reviewId,
                        taskId = adjustment.taskId,
                        taskTitle = taskTitles[adjustment.taskId].orEmpty(),
                        action = adjustment.action,
                        currentValue = adjustment.currentValue,
                        newValue = adjustment.newValue,
                        reason = adjustment.reason,
                    )
                },
            )
            reviewId
        }
    }

    suspend fun validate(proposed: ProposedReview) = ReviewValidator.validate(
        proposed,
        taskReviewValues(),
    )

    suspend fun taskReviewValues(): Map<Long, TaskReviewValues> = taskDao.getAll().associate { task ->
        task.id to TaskReviewValues(task.targetMinutes, task.weekdayMask, task.points)
    }

    suspend fun setSelected(adjustmentId: Long, selected: Boolean) {
        val adjustment = reviewDao.getAdjustment(adjustmentId) ?: return
        if (!adjustment.applied && adjustment.selected != selected) {
            reviewDao.updateAdjustment(adjustment.copy(selected = selected))
        }
    }

    suspend fun applySelected(reviewId: Long, todayEpochDay: Long) {
        val previousReminderTimes = taskDao.getActive().mapNotNull { it.reminderTime }
        database.withTransaction {
            val review = requireNotNull(reviewDao.getById(reviewId))
            require(review.status != ReviewStatus.APPLIED)
            val selected = reviewDao.getAdjustments(reviewId).filter { it.selected && !it.applied }
            require(selected.isNotEmpty())
            selected.forEach { adjustment ->
                val task = taskDao.getById(adjustment.taskId)
                if (task != null && !task.archived) {
                    val updated = when (adjustment.action) {
                        "INCREASE_TARGET", "DECREASE_TARGET" -> task.copy(targetMinutes = adjustment.newValue)
                        "CHANGE_WEEKDAYS" -> task.copy(
                            scheduleType = ScheduleType.WEEKDAYS,
                            weekdayMask = adjustment.newValue,
                        )
                        "CHANGE_POINTS" -> task.copy(points = adjustment.newValue)
                        "PAUSE_TASK" -> task.copy(archived = true, archivedAtEpochDay = todayEpochDay)
                        else -> error("Unsupported review action")
                    }
                    taskDao.update(updated)
                }
                reviewDao.updateAdjustment(adjustment.copy(applied = true))
            }
            reviewDao.updateReview(review.copy(status = ReviewStatus.APPLIED))
        }
        reminderScheduler.replaceSchedule(previousReminderTimes)
    }
}
