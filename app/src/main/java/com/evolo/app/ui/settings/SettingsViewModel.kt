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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: UserSettings = UserSettings(),
    val message: Int? = null,
)

enum class SettingsRuleField { DAY_START, LEAVE_QUOTA, DAILY_BONUS, REMINDERS }

data class SettingsSaveFeedback(
    val revision: Int = 0,
    val savedFields: Set<SettingsRuleField> = emptySet(),
    val fieldErrors: Map<SettingsRuleField, Int> = emptyMap(),
    val savedSettings: UserSettings? = null,
    val aiConfigRevision: Int = 0,
    val savedAiBaseUrl: String? = null,
    val savedAiModel: String? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsStore: SettingsStore,
    private val reminderScheduler: ReminderScheduler,
    private val aiClient: AiClient,
    private val secretStore: SecretStore,
    private val backupRepository: BackupRepository,
) : ViewModel() {
    private data class RuleSaveRequest(
        val dayStartHour: Int,
        val leaveQuota: Int,
        val dailyBonus: Int,
        val times: List<String>,
    )

    private val ruleSaveRequests = Channel<RuleSaveRequest>(Channel.CONFLATED)
    private val _message = MutableStateFlow<Int?>(null)
    val message: StateFlow<Int?> = _message

    private val _settings = MutableStateFlow(UserSettings())
    val settings: StateFlow<UserSettings> = _settings
    private val _settingsLoaded = MutableStateFlow(false)
    val settingsLoaded: StateFlow<Boolean> = _settingsLoaded
    private val _saveFeedback = MutableStateFlow(SettingsSaveFeedback())
    val saveFeedback: StateFlow<SettingsSaveFeedback> = _saveFeedback

    init {
        viewModelScope.launch {
            settingsStore.settings.collect { value ->
                _settings.value = value
                _settingsLoaded.value = true
            }
        }
        viewModelScope.launch {
            for (initialRequest in ruleSaveRequests) {
                var request = initialRequest
                delay(RULE_SAVE_DEBOUNCE_MILLIS)
                while (true) {
                    val newerRequest = ruleSaveRequests.tryReceive().getOrNull() ?: break
                    request = newerRequest
                    delay(RULE_SAVE_DEBOUNCE_MILLIS)
                }
                try {
                    persistRuleSettings(request)
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    _saveFeedback.value = _saveFeedback.value.copy(
                        fieldErrors = SettingsRuleField.entries.associateWith(::ruleSaveFailure),
                    )
                }
            }
        }
    }

    fun save(dayStartHour: Int, leaveQuota: Int, dailyBonus: Int, times: List<String>) {
        ruleSaveRequests.trySend(RuleSaveRequest(dayStartHour, leaveQuota, dailyBonus, times))
    }

    private suspend fun persistRuleSettings(request: RuleSaveRequest) {
        val errors = mutableMapOf<SettingsRuleField, Int>()
        val currentSettings = settingsStore.get()
        val changedFields = SettingsInputRules.changedValidRuleFields(
            request.dayStartHour,
            request.leaveQuota,
            request.dailyBonus,
            request.times,
            currentSettings,
        )
        val invalidFields = SettingsInputRules.invalidRuleFields(
            request.dayStartHour,
            request.leaveQuota,
            request.dailyBonus,
            request.times,
        )

        if (SettingsRuleField.DAY_START in invalidFields) {
            errors[SettingsRuleField.DAY_START] = com.evolo.app.R.string.settings_day_start_invalid
        } else if (SettingsRuleField.DAY_START in changedFields) {
            saveField(SettingsRuleField.DAY_START, errors) {
                settingsStore.setDayStartHour(request.dayStartHour)
            }
        }

        if (SettingsRuleField.LEAVE_QUOTA in invalidFields) {
            errors[SettingsRuleField.LEAVE_QUOTA] = com.evolo.app.R.string.settings_leave_quota_invalid
        } else if (SettingsRuleField.LEAVE_QUOTA in changedFields) {
            saveField(SettingsRuleField.LEAVE_QUOTA, errors) {
                settingsStore.setMonthlyLeaveQuota(request.leaveQuota)
            }
        }

        if (SettingsRuleField.DAILY_BONUS in invalidFields) {
            errors[SettingsRuleField.DAILY_BONUS] = com.evolo.app.R.string.settings_daily_bonus_invalid
        } else if (SettingsRuleField.DAILY_BONUS in changedFields) {
            saveField(SettingsRuleField.DAILY_BONUS, errors) {
                settingsStore.setDailyBonusPoints(request.dailyBonus)
            }
        }

        val normalizedTimes = SettingsInputRules.normalizeReminderTimes(request.times)
        if (SettingsRuleField.REMINDERS in invalidFields || normalizedTimes == null) {
            errors[SettingsRuleField.REMINDERS] = com.evolo.app.R.string.reminder_time_invalid
        } else if (SettingsRuleField.REMINDERS in changedFields) {
            try {
                settingsStore.setReminderTimes(normalizedTimes)
                try {
                    reminderScheduler.replaceSchedule(currentSettings.reminderTimes)
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    errors[SettingsRuleField.REMINDERS] = com.evolo.app.R.string.reminder_schedule_failed
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                errors[SettingsRuleField.REMINDERS] = com.evolo.app.R.string.reminder_schedule_failed
            }
        }

        val savedSettings = settingsStore.get()
        _settings.value = savedSettings
        // Autosave feedback must not replace a draft typed while a write was in flight.
        _saveFeedback.value = _saveFeedback.value.copy(fieldErrors = errors)
    }

    private suspend fun saveField(
        field: SettingsRuleField,
        errors: MutableMap<SettingsRuleField, Int>,
        save: suspend () -> Unit,
    ) {
        try {
            save()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            errors[field] = ruleSaveFailure(field)
        }
    }

    private fun ruleSaveFailure(field: SettingsRuleField): Int = when (field) {
        SettingsRuleField.DAY_START -> com.evolo.app.R.string.settings_day_start_failed
        SettingsRuleField.LEAVE_QUOTA -> com.evolo.app.R.string.settings_leave_quota_failed
        SettingsRuleField.DAILY_BONUS -> com.evolo.app.R.string.settings_daily_bonus_failed
        SettingsRuleField.REMINDERS -> com.evolo.app.R.string.reminder_schedule_failed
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
                val savedSettings = settingsStore.get()
                _settings.value = savedSettings
                val current = _saveFeedback.value
                _saveFeedback.value = current.copy(
                    aiConfigRevision = current.aiConfigRevision + 1,
                    savedAiBaseUrl = savedSettings.aiBaseUrl,
                    savedAiModel = savedSettings.aiModel,
                )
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
                .onSuccess {
                    settingsStore.markBackupExported(System.currentTimeMillis())
                    _message.value = com.evolo.app.R.string.backup_exported
                }
                .onFailure { _message.value = com.evolo.app.R.string.backup_failed }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            runCatching { backupRepository.importFrom(uri) }
                .onSuccess {
                    val imported = settingsStore.get()
                    _settings.value = imported
                    val current = _saveFeedback.value
                    _saveFeedback.value = current.copy(
                        revision = current.revision + 1,
                        savedFields = SettingsRuleField.entries.toSet(),
                        savedSettings = imported,
                    )
                    _message.value = com.evolo.app.R.string.backup_imported
                }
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

    private companion object {
        const val RULE_SAVE_DEBOUNCE_MILLIS = 450L
    }
}
