package com.evolo.app.ui.components

import com.evolo.app.R
import com.evolo.app.data.db.ScheduleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorValidationTest {
    @Test
    fun `task editor reports each invalid field independently`() {
        val errors = validateTaskEditor("", ScheduleType.WEEKDAYS, emptySet(), "181", "0", "25:00")

        assertEquals(R.string.name_required, errors.title)
        assertEquals(R.string.task_weekday_required, errors.weekdays)
        assertEquals(R.string.task_minutes_invalid, errors.minutes)
        assertEquals(R.string.task_points_invalid, errors.points)
        assertEquals(R.string.editor_reminder_invalid, errors.reminder)
        assertTrue(!errors.isValid)
    }

    @Test
    fun `valid task editor accepts optional duration and normalized reminder`() {
        val errors = validateTaskEditor("Read", ScheduleType.DAILY, emptySet(), "", "10", "9:30")

        assertTrue(errors.isValid)
    }

    @Test
    fun `reward editor identifies blank name and nonpositive cost`() {
        val errors = validateRewardEditor("", "0")

        assertEquals(R.string.name_required, errors.name)
        assertEquals(R.string.reward_cost_invalid, errors.cost)
        assertTrue(!errors.isValid)
    }
}
