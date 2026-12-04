package com.evolo.app.domain

data class DayProgress(
    val epochDay: Long,
    val scheduledTaskCount: Int,
    val completedOrLeaveTaskCount: Int,
)

object StreakCalculator {
    fun currentStreak(progress: Collection<DayProgress>, todayEpochDay: Long): Int {
        if (progress.isEmpty()) return 0

        val byDay = progress.associateBy(DayProgress::epochDay)
        val todayProgress = byDay[todayEpochDay]
        var cursor = if (todayProgress != null && !isCompleted(todayProgress)) {
            todayEpochDay - 1
        } else {
            todayEpochDay
        }
        val oldestScheduledDay = byDay.values
            .filter { it.scheduledTaskCount > 0 }
            .minOfOrNull(DayProgress::epochDay)
            ?: return 0
        var streak = 0

        while (cursor >= oldestScheduledDay) {
            val day = byDay[cursor]
            if (day != null && day.scheduledTaskCount > 0) {
                if (!isCompleted(day)) break
                streak++
            }
            cursor--
        }

        return streak
    }

    private fun isCompleted(day: DayProgress): Boolean =
        day.scheduledTaskCount > 0 &&
            day.completedOrLeaveTaskCount >= day.scheduledTaskCount
}
