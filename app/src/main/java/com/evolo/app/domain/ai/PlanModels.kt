package com.evolo.app.domain.ai

import com.evolo.app.data.db.ScheduleType
import com.evolo.app.data.db.TaskEntity
import kotlinx.serialization.Serializable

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

@Serializable
enum class TaskUpdateField {
    TITLE,
    NOTE,
    SCHEDULE,
    MINUTES,
    POINTS,
    REMINDER,
}

data class ProposedTaskUpdate(
    val taskId: Long,
    val changedFields: Set<TaskUpdateField>,
    val title: String? = null,
    val note: String? = null,
    val scheduleType: ScheduleType? = null,
    val weekdays: Set<Int>? = null,
    val targetMinutes: Int? = null,
    val points: Int? = null,
    val reminderTime: String? = null,
)

data class ValidatedTaskUpdate(
    val taskId: Long,
    val taskTitle: String,
    val oldReminderTime: String?,
    val newReminderTime: String?,
    val originalTask: TaskEntity,
    val updatedTask: TaskEntity,
)

data class ValidatedTaskUpdates(
    val summary: String,
    val updates: List<ValidatedTaskUpdate>,
)

object TaskUpdateValidator {
    fun validate(summary: String, updates: List<ProposedTaskUpdate>, currentTasks: List<com.evolo.app.data.db.TaskEntity>): ValidatedTaskUpdates {
        require(summary.isNotBlank() && updates.isNotEmpty())
        val activeTasks = currentTasks.filterNot(com.evolo.app.data.db.TaskEntity::archived).associateBy(com.evolo.app.data.db.TaskEntity::id)
        val uniqueUpdates = updates.distinctBy(ProposedTaskUpdate::taskId)
        require(uniqueUpdates.size == updates.size) { "Duplicate task id" }
        val validated = uniqueUpdates.map { update ->
            val task = requireNotNull(activeTasks[update.taskId]) { "Unknown task id" }
            require(update.changedFields.isNotEmpty())
            val scheduleChanged = TaskUpdateField.SCHEDULE in update.changedFields
            val scheduleType = if (scheduleChanged) {
                requireNotNull(update.scheduleType)
            } else task.scheduleType
            val weekdays = if (scheduleChanged) {
                requireNotNull(update.weekdays)
            } else task.weekdayMask.let { mask -> (0..6).filter { mask and (1 shl it) != 0 }.toSet() }
            if (scheduleChanged) {
                when (scheduleType) {
                    ScheduleType.DAILY -> require(weekdays.isEmpty())
                    ScheduleType.WEEKDAYS -> require(weekdays.isNotEmpty() && weekdays.all { it in 0..6 })
                }
            }
            val title = if (TaskUpdateField.TITLE in update.changedFields) {
                requireNotNull(update.title).trim().also { require(it.isNotEmpty()) }
            } else task.title
            val note = if (TaskUpdateField.NOTE in update.changedFields) {
                update.note?.trim()?.takeIf(String::isNotEmpty)
            } else task.note
            val targetMinutes = if (TaskUpdateField.MINUTES in update.changedFields) {
                requireNotNull(update.targetMinutes).also { require(it in 1..180) }
            } else task.targetMinutes
            val points = if (TaskUpdateField.POINTS in update.changedFields) {
                requireNotNull(update.points).also { require(it in 1..50) }
            } else task.points
            val reminderTime = if (TaskUpdateField.REMINDER in update.changedFields) {
                update.reminderTime?.let { java.time.LocalTime.parse(it).format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")) }
            } else task.reminderTime
            val updatedTask = task.copy(
                title = title,
                note = note,
                scheduleType = scheduleType,
                weekdayMask = if (!scheduleChanged) task.weekdayMask else if (scheduleType == ScheduleType.DAILY) 0x7f else weekdays.fold(0) { mask, day -> mask or (1 shl day) },
                targetMinutes = targetMinutes,
                points = points,
                reminderTime = reminderTime,
            )
            ValidatedTaskUpdate(task.id, task.title, task.reminderTime, reminderTime, task, updatedTask)
        }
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
