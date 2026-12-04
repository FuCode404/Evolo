package com.evolo.app.ui.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.evolo.app.data.db.ScheduleType
import com.evolo.app.data.db.TaskEntity
import com.evolo.app.data.repo.TaskInput
import com.evolo.app.data.repo.TaskRepository
import com.evolo.app.data.settings.SettingsStore
import com.evolo.app.domain.DayClock
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PlanUiState(
    val tasks: List<TaskEntity> = emptyList(),
    val isLoading: Boolean = true,
)

@HiltViewModel
class PlanViewModel @Inject constructor(
    private val taskRepository: TaskRepository,
    private val settingsStore: SettingsStore,
) : ViewModel() {
    private val _message = MutableStateFlow<Int?>(null)
    val message: StateFlow<Int?> = _message

    val state: StateFlow<PlanUiState> = taskRepository.observeActive()
        .combine(settingsStore.settings) { tasks, _ -> PlanUiState(tasks, false) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlanUiState())

    fun save(
        id: Long?,
        title: String,
        note: String,
        scheduleType: ScheduleType,
        weekdays: Set<Int>,
        targetMinutes: Int?,
        points: Int,
        reminderTime: String,
    ) {
        viewModelScope.launch {
            _message.value = null
            runCatching {
                taskRepository.save(
                    TaskInput(
                        id = id,
                        title = title,
                        note = note,
                        scheduleType = scheduleType,
                        weekdayMask = weekdays.fold(0) { mask, day -> mask or (1 shl day) },
                        targetMinutes = targetMinutes,
                        points = points,
                        reminderTime = reminderTime,
                    ),
                )
            }.onFailure {
                _message.value = if (title.isBlank()) {
                    com.evolo.app.R.string.task_title_required
                } else {
                    com.evolo.app.R.string.action_failed
                }
            }
        }
    }

    fun archive(taskId: Long) {
        viewModelScope.launch {
            val settings = settingsStore.get()
            val epochDay = DayClock.todayEpochDay(
                Instant.now(),
                ZoneId.systemDefault(),
                settings.dayStartHour,
            )
            runCatching { taskRepository.archive(taskId, epochDay) }
                .onFailure { _message.value = com.evolo.app.R.string.action_failed }
        }
    }

    fun move(taskId: Long, offset: Int) {
        viewModelScope.launch {
            runCatching { taskRepository.move(taskId, offset) }
                .onFailure { _message.value = com.evolo.app.R.string.action_failed }
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}
