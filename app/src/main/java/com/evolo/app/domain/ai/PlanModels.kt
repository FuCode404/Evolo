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
