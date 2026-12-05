package com.evolo.app.data.repo

import androidx.room.withTransaction
import com.evolo.app.data.db.EvoloDatabase
import com.evolo.app.data.db.TaskEntity
import com.evolo.app.domain.ai.ValidatedTaskUpdates
import com.evolo.app.reminder.ReminderScheduler
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ApplyAiTaskUpdatesUseCase @Inject constructor(
    private val database: EvoloDatabase,
    private val reminderScheduler: ReminderScheduler,
) {
    suspend operator fun invoke(updates: ValidatedTaskUpdates) {
        require(updates.updates.isNotEmpty())
        val taskDao = database.taskDao()
        val previousReminderTimes = taskDao.getActive().mapNotNull(TaskEntity::reminderTime)
        database.withTransaction {
            updates.updates.forEach { update ->
                val task = requireNotNull(taskDao.getById(update.taskId)) { "任务不存在" }
                require(!task.archived)
                require(task.title == update.taskTitle)
                taskDao.update(task.copy(reminderTime = update.newReminderTime))
            }
        }
        reminderScheduler.replaceSchedule(previousReminderTimes)
    }
}
