package com.evolo.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.evolo.app.data.settings.SettingsStore
import com.evolo.app.data.settings.UserSettings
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

    fun clearMessage() {
        _message.value = null
    }
}
