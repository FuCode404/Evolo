package com.evolo.app.domain.ai

import com.evolo.app.data.db.ScheduleType
import java.time.LocalTime
import java.time.format.DateTimeFormatter

object PlanValidator {
    private val reminderFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun validate(plan: ProposedPlan): ValidatedPlan {
        require(plan.summary.isNotBlank())
        require(plan.tasks.isNotEmpty())

        val tasks = plan.tasks.map { task ->
            val title = task.title.trim()
            require(title.isNotEmpty())
            when (task.scheduleType) {
                ScheduleType.DAILY -> require(task.weekdays.isEmpty())
                ScheduleType.WEEKDAYS -> require(
                    task.weekdays.isNotEmpty() && task.weekdays.all { it in 0..6 },
                )
            }
            val reminder = task.reminderTime?.trim()?.takeIf(String::isNotEmpty)?.let {
                LocalTime.parse(it).format(reminderFormatter)
            }
            task.copy(
                title = title,
                note = task.note?.trim()?.takeIf(String::isNotEmpty),
                targetMinutes = task.targetMinutes.also { require(it in 1..180) },
                points = task.points.coerceIn(1, 50),
                reminderTime = reminder,
            )
        }
        val rewards = plan.rewards.map { reward ->
            val name = reward.name.trim()
            require(name.isNotEmpty() && reward.cost > 0)
            reward.copy(name = name)
        }
        return ValidatedPlan(
            summary = plan.summary.trim(),
            tasks = tasks,
            rewards = rewards,
            needsFirstWeekLimitNotice = tasks.size > ValidatedPlan.FIRST_WEEK_TASK_LIMIT,
        )
    }
}
