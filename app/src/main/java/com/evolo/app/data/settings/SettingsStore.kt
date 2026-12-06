package com.evolo.app.data.settings

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.evoloSettingsDataStore by preferencesDataStore(name = "settings")

data class UserSettings(
    val dayStartHour: Int = 4,
    val monthlyLeaveQuota: Int = 2,
    val dailyBonusPoints: Int = 5,
    val reminderTimes: List<String> = emptyList(),
    val aiBaseUrl: String = "https://api.deepseek.com",
    val aiModel: String = "",
    val lowValleyShownTaskId: Long? = null,
    val lowValleyShownSecondMissDay: Long? = null,
    val weeklyBackupReminderEnabled: Boolean = false,
    val darkTheme: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val lastViewedReviewWeekStartEpochDay: Long? = null,
    val lastBackupAtEpochMillis: Long? = null,
)

@Singleton
class SettingsStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val dayStartHour = intPreferencesKey("day_start_hour")
        val monthlyLeaveQuota = intPreferencesKey("monthly_leave_quota")
        val dailyBonusPoints = intPreferencesKey("daily_bonus_points")
        val reminderTimes = stringPreferencesKey("reminder_times")
        val aiBaseUrl = stringPreferencesKey("ai_base_url")
        val aiModel = stringPreferencesKey("ai_model")
        val lowValleyShownTaskId = longPreferencesKey("low_valley_shown_task_id")
        val lowValleyShownSecondMissDay = longPreferencesKey("low_valley_shown_second_miss_day")
        val weeklyBackupReminderEnabled = booleanPreferencesKey("weekly_backup_reminder_enabled")
        val darkTheme = booleanPreferencesKey("dark_theme")
        val hapticsEnabled = booleanPreferencesKey("haptics_enabled")
        val aiInterviewDraft = stringPreferencesKey("ai_interview_draft")
        val lastViewedReviewWeekStartEpochDay = longPreferencesKey("last_viewed_review_week_start")
        val lastBackupAtEpochMillis = longPreferencesKey("last_backup_at_epoch_millis")
    }

    val settings: Flow<UserSettings> = context.evoloSettingsDataStore.data.map { preferences ->
        UserSettings(
            dayStartHour = preferences[Keys.dayStartHour] ?: 4,
            monthlyLeaveQuota = preferences[Keys.monthlyLeaveQuota] ?: 2,
            dailyBonusPoints = preferences[Keys.dailyBonusPoints] ?: 5,
            reminderTimes = preferences[Keys.reminderTimes]
                .orEmpty()
                .split(',')
                .map(String::trim)
                .filter(String::isNotEmpty)
                .distinct()
                .take(2),
            aiBaseUrl = preferences[Keys.aiBaseUrl] ?: "https://api.deepseek.com",
            aiModel = preferences[Keys.aiModel].orEmpty(),
            lowValleyShownTaskId = preferences[Keys.lowValleyShownTaskId],
            lowValleyShownSecondMissDay = preferences[Keys.lowValleyShownSecondMissDay],
            weeklyBackupReminderEnabled = preferences[Keys.weeklyBackupReminderEnabled] ?: false,
            darkTheme = preferences[Keys.darkTheme] ?: true,
            hapticsEnabled = preferences[Keys.hapticsEnabled] ?: true,
            lastViewedReviewWeekStartEpochDay = preferences[Keys.lastViewedReviewWeekStartEpochDay],
            lastBackupAtEpochMillis = preferences[Keys.lastBackupAtEpochMillis],
        )
    }

    suspend fun get(): UserSettings = settings.first()

    suspend fun setDayStartHour(hour: Int) {
        require(hour in 0..23)
        context.evoloSettingsDataStore.edit { it[Keys.dayStartHour] = hour }
    }

    suspend fun setMonthlyLeaveQuota(quota: Int) {
        require(quota >= 0)
        context.evoloSettingsDataStore.edit { it[Keys.monthlyLeaveQuota] = quota }
    }

    suspend fun setDailyBonusPoints(points: Int) {
        require(points >= 0)
        context.evoloSettingsDataStore.edit { it[Keys.dailyBonusPoints] = points }
    }

    suspend fun setReminderTimes(times: List<String>) {
        require(times.size <= 2)
        val normalized = times.map { LocalTime.parse(it).format(DateTimeFormatter.ofPattern("HH:mm")) }.distinct()
        context.evoloSettingsDataStore.edit {
            it[Keys.reminderTimes] = normalized.joinToString(",")
        }
    }

    suspend fun setAiConfig(baseUrl: String, model: String) {
        require(baseUrl.isNotBlank() && model.isNotBlank())
        context.evoloSettingsDataStore.edit {
            it[Keys.aiBaseUrl] = baseUrl.trim().trimEnd('/')
            it[Keys.aiModel] = model.trim()
        }
    }

    suspend fun markLowValleyPrompt(taskId: Long, secondMissEpochDay: Long) {
        context.evoloSettingsDataStore.edit {
            it[Keys.lowValleyShownTaskId] = taskId
            it[Keys.lowValleyShownSecondMissDay] = secondMissEpochDay
        }
    }

    suspend fun setWeeklyBackupReminderEnabled(enabled: Boolean) {
        context.evoloSettingsDataStore.edit { it[Keys.weeklyBackupReminderEnabled] = enabled }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.evoloSettingsDataStore.edit { it[Keys.darkTheme] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.evoloSettingsDataStore.edit { it[Keys.hapticsEnabled] = enabled }
    }

    suspend fun markReviewViewed(weekStartEpochDay: Long) {
        context.evoloSettingsDataStore.edit { it[Keys.lastViewedReviewWeekStartEpochDay] = weekStartEpochDay }
    }

    suspend fun markBackupExported(epochMillis: Long) {
        context.evoloSettingsDataStore.edit { it[Keys.lastBackupAtEpochMillis] = epochMillis }
    }

    suspend fun getAiInterviewDraft(): String? =
        context.evoloSettingsDataStore.data.first()[Keys.aiInterviewDraft]

    suspend fun setAiInterviewDraft(value: String?) {
        context.evoloSettingsDataStore.edit { preferences ->
            if (value.isNullOrBlank()) preferences.remove(Keys.aiInterviewDraft)
            else preferences[Keys.aiInterviewDraft] = value
        }
    }
}
