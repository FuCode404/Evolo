package com.evolo.app.ui.settings

import com.evolo.app.data.settings.UserSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsInputRulesTest {
    @Test
    fun `accepts and normalizes one digit reminder hour`() {
        assertEquals("09:30", SettingsInputRules.normalizeReminderTime("9:30"))
        assertEquals("09:30", SettingsInputRules.normalizeReminderTime("09:30"))
        assertEquals("00:05", SettingsInputRules.normalizeReminderTime("0:05"))
        assertEquals("23:59", SettingsInputRules.normalizeReminderTime("23:59"))
    }

    @Test
    fun `rejects malformed and out of range reminder times`() {
        listOf("", "9:3", "9", "24:00", "12:60", "1:30pm").forEach {
            assertNull("$it must be rejected", SettingsInputRules.normalizeReminderTime(it))
        }
    }

    @Test
    fun `normalizes optional reminders and rejects more than two`() {
        assertEquals(listOf("09:30", "20:00"), SettingsInputRules.normalizeReminderTimes(listOf("9:30", "20:00")))
        assertEquals(emptyList<String>(), SettingsInputRules.normalizeReminderTimes(listOf("", " ")))
        assertNull(SettingsInputRules.normalizeReminderTimes(listOf("9:30", "20:00", "21:00")))
        assertNull(SettingsInputRules.normalizeReminderTimes(listOf("9:30", "bad")))
    }

    @Test
    fun `validates rules independently by field`() {
        assertTrue(SettingsInputRules.isValidDayStartHour(0))
        assertTrue(SettingsInputRules.isValidDayStartHour(23))
        assertFalse(SettingsInputRules.isValidDayStartHour(24))
        assertTrue(SettingsInputRules.isValidLeaveQuota(31))
        assertFalse(SettingsInputRules.isValidLeaveQuota(32))
        assertTrue(SettingsInputRules.isValidDailyBonus(1000))
        assertFalse(SettingsInputRules.isValidDailyBonus(1001))
    }

    @Test
    fun `invalid reminder does not invalidate the other rule values`() {
        assertEquals(
            setOf(SettingsRuleField.REMINDERS),
            SettingsInputRules.invalidRuleFields(9, 2, 5, listOf("9:30", "9:3")),
        )
    }

    @Test
    fun `invalid numeric setting leaves other fields valid`() {
        assertEquals(
            setOf(SettingsRuleField.DAY_START),
            SettingsInputRules.invalidRuleFields(24, 2, 5, listOf("9:30", "")),
        )
    }

    @Test
    fun `autosave selects only changed valid fields`() {
        val current = UserSettings(
            dayStartHour = 4,
            monthlyLeaveQuota = 2,
            dailyBonusPoints = 5,
            reminderTimes = listOf("09:30"),
        )

        assertEquals(
            setOf(SettingsRuleField.LEAVE_QUOTA),
            SettingsInputRules.changedValidRuleFields(24, 3, 5, listOf("9:30"), current),
        )
    }

    @Test
    fun `autosave normalizes changed reminder values before comparing`() {
        val current = UserSettings(reminderTimes = listOf("09:30"))

        assertEquals(
            setOf(SettingsRuleField.REMINDERS),
            SettingsInputRules.changedValidRuleFields(4, 2, 5, listOf("9:30", "21:00"), current),
        )
        assertTrue(
            SettingsInputRules.changedValidRuleFields(4, 2, 5, listOf("9:30"), current).isEmpty(),
        )
    }

    @Test
    fun `empty draft does not overwrite saved rule or block other fields`() {
        assertEquals(
            setOf(SettingsRuleField.LEAVE_QUOTA, SettingsRuleField.DAILY_BONUS),
            SettingsInputRules.changedValidRuleFields(-1, 0, 1000, listOf("invalid"), UserSettings()),
        )
    }

    @Test
    fun `clearing reminders queues a schedule update`() {
        assertEquals(
            setOf(SettingsRuleField.REMINDERS),
            SettingsInputRules.changedValidRuleFields(
                4, 2, 5, listOf("", ""), UserSettings(reminderTimes = listOf("21:30")),
            ),
        )
    }
}
