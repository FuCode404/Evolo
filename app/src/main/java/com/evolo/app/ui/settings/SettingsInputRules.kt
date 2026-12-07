package com.evolo.app.ui.settings

import com.evolo.app.data.settings.UserSettings

internal object SettingsInputRules {
    fun isValidDayStartHour(value: Int): Boolean = value in 0..23

    fun isValidLeaveQuota(value: Int): Boolean = value in 0..31

    fun isValidDailyBonus(value: Int): Boolean = value in 0..1000

    fun invalidRuleFields(dayStartHour: Int, leaveQuota: Int, dailyBonus: Int, reminders: List<String>): Set<SettingsRuleField> = buildSet {
        if (!isValidDayStartHour(dayStartHour)) add(SettingsRuleField.DAY_START)
        if (!isValidLeaveQuota(leaveQuota)) add(SettingsRuleField.LEAVE_QUOTA)
        if (!isValidDailyBonus(dailyBonus)) add(SettingsRuleField.DAILY_BONUS)
        if (normalizeReminderTimes(reminders) == null) add(SettingsRuleField.REMINDERS)
    }

    fun changedValidRuleFields(
        dayStartHour: Int,
        leaveQuota: Int,
        dailyBonus: Int,
        reminders: List<String>,
        current: UserSettings,
    ): Set<SettingsRuleField> {
        val invalidFields = invalidRuleFields(dayStartHour, leaveQuota, dailyBonus, reminders)
        val normalizedReminders = normalizeReminderTimes(reminders)
        return buildSet {
            if (SettingsRuleField.DAY_START !in invalidFields && dayStartHour != current.dayStartHour) {
                add(SettingsRuleField.DAY_START)
            }
            if (SettingsRuleField.LEAVE_QUOTA !in invalidFields && leaveQuota != current.monthlyLeaveQuota) {
                add(SettingsRuleField.LEAVE_QUOTA)
            }
            if (SettingsRuleField.DAILY_BONUS !in invalidFields && dailyBonus != current.dailyBonusPoints) {
                add(SettingsRuleField.DAILY_BONUS)
            }
            if (normalizedReminders != null && normalizedReminders != current.reminderTimes) {
                add(SettingsRuleField.REMINDERS)
            }
        }
    }

    fun normalizeReminderTime(value: String): String? {
        val match = REMINDER_TIME.matchEntire(value.trim()) ?: return null
        val hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return "%02d:%02d".format(hour, minute)
    }

    fun normalizeReminderTimes(values: List<String>): List<String>? {
        val nonBlank = values.map(String::trim).filter(String::isNotEmpty)
        if (nonBlank.size > 2) return null
        val normalized = nonBlank.map { normalizeReminderTime(it) ?: return null }
        return normalized.distinct()
    }

    private val REMINDER_TIME = Regex("^(\\d{1,2}):(\\d{2})$")
}
