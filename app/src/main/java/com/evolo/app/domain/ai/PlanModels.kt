package com.evolo.app.domain.ai

import com.evolo.app.data.db.ScheduleType

data class ProposedPlan(
    val summary: String,
    val tasks: List<ProposedTask>,
    val rewards: List<ProposedReward>,
)

data class ProposedTask(
    val title: String,
    val note: String? = null,
    val scheduleType: ScheduleType = ScheduleType.DAILY,
    val weekdays: Set<Int> = emptySet(),
    val targetMinutes: Int,
    val points: Int,
    val reminderTime: String? = null,
)

data class ProposedReward(
    val name: String,
    val cost: Int,
)

data class ProposedTaskUpdate(
    val taskId: Long,
    val reminderTime: String,
)

data class ValidatedTaskUpdate(
    val taskId: Long,
    val taskTitle: String,
    val oldReminderTime: String?,
    val newReminderTime: String,
)

data class ValidatedTaskUpdates(
    val summary: String,
    val updates: List<ValidatedTaskUpdate>,
)

object TaskUpdateValidator {
    fun validate(summary: String, updates: List<ProposedTaskUpdate>, currentTasks: List<com.evolo.app.data.db.TaskEntity>): ValidatedTaskUpdates {
        require(summary.isNotBlank() && updates.isNotEmpty() && updates.size <= 7)
        val activeTasks = currentTasks.filterNot(com.evolo.app.data.db.TaskEntity::archived).associateBy(com.evolo.app.data.db.TaskEntity::id)
        val uniqueUpdates = updates.distinctBy(ProposedTaskUpdate::taskId)
        val validated = uniqueUpdates.mapNotNull { update ->
            val task = activeTasks[update.taskId] ?: return@mapNotNull null
            val newTime = java.time.LocalTime.parse(update.reminderTime)
                .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
            ValidatedTaskUpdate(task.id, task.title, task.reminderTime, newTime)
        }
        require(validated.isNotEmpty())
        return ValidatedTaskUpdates(summary.trim(), validated)
    }
}

data class ValidatedPlan(
    val summary: String,
    val tasks: List<ProposedTask>,
    val rewards: List<ProposedReward>,
    val needsFirstWeekLimitNotice: Boolean,
) {
    val initiallySelectedTaskIndices: Set<Int> = tasks.indices.take(FIRST_WEEK_TASK_LIMIT).toSet()

    companion object {
        const val FIRST_WEEK_TASK_LIMIT = 4
    }
}
