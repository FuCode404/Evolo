package com.evolo.app.data.settings

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalTime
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
        val normalized = times.map { LocalTime.parse(it).toString() }.distinct()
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
}
