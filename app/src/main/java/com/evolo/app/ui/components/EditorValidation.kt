package com.evolo.app.ui.components

import com.evolo.app.R
import com.evolo.app.data.db.ScheduleType
import com.evolo.app.ui.settings.SettingsInputRules

data class TaskEditorErrors(
    val title: Int? = null,
    val weekdays: Int? = null,
    val minutes: Int? = null,
    val points: Int? = null,
    val reminder: Int? = null,
) {
    val isValid get() = listOf(title, weekdays, minutes, points, reminder).all { it == null }
}

fun validateTaskEditor(
    title: String,
    schedule: ScheduleType,
    weekdays: Set<Int>,
    minutes: String,
    points: String,
    reminder: String,
    requireMinutes: Boolean = false,
): TaskEditorErrors {
    val parsedMinutes = minutes.toIntOrNull()
    val parsedPoints = points.toIntOrNull()
    return TaskEditorErrors(
        title = R.string.name_required.takeIf { title.isBlank() },
        weekdays = R.string.task_weekday_required.takeIf {
            schedule == ScheduleType.WEEKDAYS && (weekdays.isEmpty() || weekdays.any { it !in 0..6 })
        },
        minutes = R.string.task_minutes_invalid.takeIf {
            (requireMinutes || minutes.isNotBlank()) && (parsedMinutes == null || parsedMinutes !in 1..180)
        },
        points = R.string.task_points_invalid.takeIf { parsedPoints == null || parsedPoints !in 1..50 },
        reminder = reminderError(reminder),
    )
}

fun reminderError(value: String): Int? = R.string.editor_reminder_invalid.takeIf {
    value.isNotBlank() && SettingsInputRules.normalizeReminderTime(value) == null
}

data class RewardEditorErrors(val name: Int? = null, val cost: Int? = null) {
    val isValid get() = name == null && cost == null
}

fun validateRewardEditor(name: String, cost: String) = RewardEditorErrors(
    name = R.string.name_required.takeIf { name.isBlank() },
    cost = R.string.reward_cost_invalid.takeIf { (cost.toIntOrNull() ?: 0) <= 0 },
)
