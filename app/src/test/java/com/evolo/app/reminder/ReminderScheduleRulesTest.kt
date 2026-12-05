package com.evolo.app.reminder

import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderScheduleRulesTest {
    @Test
    fun `merges settings and task times without duplicates and keeps daily limit`() {
        assertEquals(
            listOf("09:00", "20:30"),
            ReminderScheduleRules.select(
                settingsTimes = listOf("20:30", "09:00"),
                taskTimes = listOf("21:00", "09:00"),
            ),
        )
    }

    @Test
    fun `ignores empty entries`() {
        assertEquals(
            listOf("23:00"),
            ReminderScheduleRules.select(listOf("", "23:00", "23:00"), emptyList()),
        )
    }
}
