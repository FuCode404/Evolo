package com.evolo.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.net.Uri
import com.evolo.app.data.ai.AiClient
import com.evolo.app.data.ai.AiClientException
import com.evolo.app.data.ai.AiConfig
import com.evolo.app.data.ai.AiFailure
import com.evolo.app.data.ai.SecretStore
import com.evolo.app.data.settings.SettingsStore
import com.evolo.app.data.settings.UserSettings
import com.evolo.app.data.backup.BackupRepository
import com.evolo.app.reminder.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: UserSettings = UserSettings(),
    val message: Int? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsStore: SettingsStore,
    private val reminderScheduler: ReminderScheduler,
    private val aiClient: AiClient,
    private val secretStore: SecretStore,
    private val backupRepository: BackupRepository,
) : ViewModel() {
    private val _message = MutableStateFlow<Int?>(null)
    val message: StateFlow<Int?> = _message

    val settings: StateFlow<UserSettings> = settingsStore.settings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        UserSettings(),
    )

    fun save(dayStartHour: Int, leaveQuota: Int, dailyBonus: Int, times: List<String>) {
        viewModelScope.launch {
            _message.value = null
            val parsedTimes = times.map(String::trim).filter(String::isNotEmpty)
            runCatching {
                require(dayStartHour in 0..23)
                require(leaveQuota in 0..31)
                require(dailyBonus in 0..1000)
                require(parsedTimes.size <= 2)
                parsedTimes.forEach(java.time.LocalTime::parse)
                val previousTimes = settingsStore.get().reminderTimes
                settingsStore.setDayStartHour(dayStartHour)
                settingsStore.setMonthlyLeaveQuota(leaveQuota)
                settingsStore.setDailyBonusPoints(dailyBonus)
                settingsStore.setReminderTimes(parsedTimes)
                reminderScheduler.replaceSchedule(previousTimes)
            }.onSuccess {
                _message.value = com.evolo.app.R.string.settings_saved
            }.onFailure {
                _message.value = com.evolo.app.R.string.reminder_time_invalid
            }
        }
    }

    fun scheduleTestReminder() {
        runCatching { reminderScheduler.scheduleTest() }
            .onSuccess { _message.value = com.evolo.app.R.string.test_reminder_scheduled }
            .onFailure { _message.value = com.evolo.app.R.string.reminder_permission_needed }
    }

    fun saveAiConfig(baseUrl: String, model: String, apiKey: String) {
        viewModelScope.launch {
            _message.value = null
            runCatching {
                require(baseUrl.trim().startsWith("https://", ignoreCase = true))
                settingsStore.setAiConfig(baseUrl, model)
                if (apiKey.isNotBlank()) secretStore.write(apiKey.trim())
            }.onSuccess {
                _message.value = com.evolo.app.R.string.ai_config_saved
            }.onFailure {
                _message.value = com.evolo.app.R.string.ai_config_invalid
            }
        }
    }

    fun testAiConnection(baseUrl: String, model: String, apiKey: String) {
        viewModelScope.launch {
            _message.value = null
            runCatching {
                val savedKey = secretStore.read()
                aiClient.testConnection(
                    AiConfig(
                        baseUrl = baseUrl.trim(),
                        model = model.trim(),
                        apiKey = apiKey.trim().ifEmpty { savedKey.orEmpty() },
                    ),
                )
            }.onSuccess {
                _message.value = com.evolo.app.R.string.ai_connection_ok
            }.onFailure { error ->
                _message.value = aiFailureMessage(error)
            }
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            runCatching { backupRepository.exportTo(uri) }
                .onSuccess { _message.value = com.evolo.app.R.string.backup_exported }
                .onFailure { _message.value = com.evolo.app.R.string.backup_failed }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            runCatching { backupRepository.importFrom(uri) }
                .onSuccess { _message.value = com.evolo.app.R.string.backup_imported }
                .onFailure { _message.value = com.evolo.app.R.string.backup_failed }
        }
    }

    fun setWeeklyBackupReminder(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setWeeklyBackupReminderEnabled(enabled) }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setDarkTheme(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setHapticsEnabled(enabled) }
    }

    private fun aiFailureMessage(error: Throwable): Int = when ((error as? AiClientException)?.failure) {
        AiFailure.CONFIGURATION -> com.evolo.app.R.string.ai_config_invalid
        AiFailure.AUTHENTICATION -> com.evolo.app.R.string.ai_auth_error
        AiFailure.ENDPOINT -> com.evolo.app.R.string.ai_endpoint_error
        AiFailure.SERVICE -> com.evolo.app.R.string.ai_service_error
        AiFailure.NETWORK -> com.evolo.app.R.string.ai_network_error
        AiFailure.RESPONSE_FORMAT -> com.evolo.app.R.string.ai_response_error
        null -> com.evolo.app.R.string.ai_service_error
    }

    fun clearMessage() {
        _message.value = null
    }
}
