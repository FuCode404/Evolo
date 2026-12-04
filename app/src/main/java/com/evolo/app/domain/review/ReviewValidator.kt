package com.evolo.app.domain.review

data class ProposedAdjustment(
    val taskId: Long,
    val action: String,
    val newValue: Int,
    val reason: String,
)

data class ProposedReview(
    val summary: String,
    val adjustments: List<ProposedAdjustment>,
    val encouragement: String,
)

data class ValidatedAdjustment(
    val taskId: Long,
    val action: String,
    val currentValue: Int,
    val newValue: Int,
    val reason: String,
)

data class ValidatedReview(
    val summary: String,
    val adjustments: List<ValidatedAdjustment>,
    val encouragement: String,
)

object ReviewValidator {
    private val allowedActions = setOf(
        "INCREASE_TARGET",
        "DECREASE_TARGET",
        "CHANGE_WEEKDAYS",
        "PAUSE_TASK",
        "CHANGE_POINTS",
    )

    fun validate(review: ProposedReview, taskValues: Map<Long, TaskReviewValues>): ValidatedReview {
        require(review.summary.isNotBlank() && review.encouragement.isNotBlank())
        val adjustments = review.adjustments.mapNotNull { proposed ->
            if (proposed.taskId !in taskValues) return@mapNotNull null
            require(proposed.action in allowedActions && proposed.reason.isNotBlank())
            val values = taskValues.getValue(proposed.taskId)
            val current = when (proposed.action) {
                "INCREASE_TARGET", "DECREASE_TARGET" -> values.targetMinutes ?: return@mapNotNull null
                "CHANGE_WEEKDAYS" -> values.weekdayMask
                "PAUSE_TASK" -> 0
                "CHANGE_POINTS" -> values.points
                else -> return@mapNotNull null
            }
            val updated = when (proposed.action) {
                "INCREASE_TARGET" -> proposed.newValue.coerceIn(current, minOf(180, current + current / 5))
                "DECREASE_TARGET" -> proposed.newValue.coerceIn(1, current)
                "CHANGE_WEEKDAYS" -> proposed.newValue.also { require(it in 1..0x7f) }
                "PAUSE_TASK" -> 0
                "CHANGE_POINTS" -> proposed.newValue.coerceAtLeast(1).coerceAtMost(minOf(50, current + current / 5))
                else -> return@mapNotNull null
            }
            ValidatedAdjustment(proposed.taskId, proposed.action, current, updated, proposed.reason.trim())
        }
        return ValidatedReview(review.summary.trim(), adjustments, review.encouragement.trim())
    }
}

data class TaskReviewValues(
    val targetMinutes: Int?,
    val weekdayMask: Int,
    val points: Int,
)
