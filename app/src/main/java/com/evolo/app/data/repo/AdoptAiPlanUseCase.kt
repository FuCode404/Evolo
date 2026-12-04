package com.evolo.app.data.repo

import androidx.room.withTransaction
import com.evolo.app.data.db.EvoloDatabase
import com.evolo.app.data.db.RewardDao
import com.evolo.app.data.db.RewardEntity
import com.evolo.app.data.db.TaskDao
import com.evolo.app.data.db.TaskEntity
import com.evolo.app.domain.ai.ProposedPlan
import com.evolo.app.domain.ai.PlanValidator
import com.evolo.app.reminder.ReminderScheduler
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AdoptAiPlanUseCase @Inject constructor(
    private val database: EvoloDatabase,
    private val taskDao: TaskDao,
    private val rewardDao: RewardDao,
    private val reminderScheduler: ReminderScheduler,
) {
    suspend operator fun invoke(plan: ProposedPlan, selectedTaskIndices: Set<Int>) {
        val validated = PlanValidator.validate(plan)
        val selectedTasks = selectedTaskIndices
            .filter { it in validated.tasks.indices }
            .sorted()
            .map(validated.tasks::get)
        require(selectedTasks.isNotEmpty())

        val previousReminderTimes = taskDao.getActive().mapNotNull(TaskEntity::reminderTime)
        database.withTransaction {
            val sortStart = taskDao.getActive().maxOfOrNull(TaskEntity::sortOrder)?.plus(1) ?: 0
            selectedTasks.forEachIndexed { index, task ->
                taskDao.insert(
                    TaskEntity(
                        title = task.title,
                        note = task.note,
                        scheduleType = task.scheduleType,
                        weekdayMask = if (task.weekdays.isEmpty()) {
                            0x7f
                        } else {
                            task.weekdays.fold(0) { mask, day -> mask or (1 shl day) }
                        },
                        targetMinutes = task.targetMinutes,
                        points = task.points,
                        reminderTime = task.reminderTime,
                        sortOrder = sortStart + index,
                        createdAt = System.currentTimeMillis(),
                    ),
                )
            }
            validated.rewards.forEach { reward ->
                rewardDao.insert(
                    RewardEntity(
                        name = reward.name,
                        cost = reward.cost,
                        createdAt = System.currentTimeMillis(),
                    ),
                )
            }
        }
        reminderScheduler.replaceSchedule(previousReminderTimes)
    }
}
