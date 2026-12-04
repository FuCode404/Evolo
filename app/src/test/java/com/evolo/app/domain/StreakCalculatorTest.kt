package com.evolo.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class StreakCalculatorTest {
    @Test
    fun countsCompletedDaysAndSkipsDaysWithoutTasks() {
        val today = 20L
        val progress = listOf(
            DayProgress(today, 2, 2),
            DayProgress(today - 1, 0, 0),
            DayProgress(today - 2, 1, 1),
        )

        assertEquals(2, StreakCalculator.currentStreak(progress, today))
    }

    @Test
    fun unfinishedTodayDoesNotBreakStreakFromYesterday() {
        val today = 20L
        val progress = listOf(
            DayProgress(today, 2, 0),
            DayProgress(today - 1, 1, 1),
            DayProgress(today - 2, 1, 1),
        )

        assertEquals(2, StreakCalculator.currentStreak(progress, today))
    }

    @Test
    fun leaveCountsAsCompletedAndMissedScheduledDayBreaksStreak() {
        val today = 20L
        val progress = listOf(
            DayProgress(today, 1, 1),
            DayProgress(today - 1, 2, 2),
            DayProgress(today - 2, 1, 0),
            DayProgress(today - 3, 1, 1),
        )

        assertEquals(2, StreakCalculator.currentStreak(progress, today))
    }

    @Test
    fun noScheduledTaskDaysDoNotStartAStreak() {
        assertEquals(
            0,
            StreakCalculator.currentStreak(listOf(DayProgress(20, 0, 0)), 20),
        )
    }
}
