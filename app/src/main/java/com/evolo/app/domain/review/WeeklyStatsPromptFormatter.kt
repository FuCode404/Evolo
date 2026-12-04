package com.evolo.app.domain.review

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

object WeeklyStatsPromptFormatter {
    fun encode(stats: WeekStats): String = buildJsonObject {
        put("weekStart", stats.weekStart)
        put("overallRate", stats.overallRate)
        putJsonArray("tasks") {
            stats.tasks.forEach { task ->
                add(buildJsonObject {
                    put("taskId", task.taskId)
                    put("title", task.title)
                    put("scheduledDays", task.scheduledDays)
                    put("doneDays", task.doneDays)
                    put("leaveDays", task.leaveDays)
                    put("avgActualMinutes", task.avgActualMinutes)
                    put("targetMinutes", task.targetMinutes)
                })
            }
        }
        put("pointsEarned", stats.pointsEarned)
        put("pointsSpent", stats.pointsSpent)
    }.toString()
}
