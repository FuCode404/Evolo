package com.evolo.app.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.evolo.app.data.repo.StatsRepository
import com.evolo.app.data.repo.StatsSnapshot
import com.evolo.app.domain.review.DayStats
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class StatsUiState(
    val snapshot: StatsSnapshot? = null,
    val selectedDay: DayStats? = null,
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
)

@HiltViewModel
class StatsViewModel @Inject constructor(
    private val statsRepository: StatsRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(StatsUiState())
    val state: StateFlow<StatsUiState> = _state

    fun refresh() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, hasError = false)
            runCatching { statsRepository.load() }
                .onSuccess { snapshot ->
                    val previousSelection = _state.value.selectedDay?.epochDay
                    _state.value = StatsUiState(
                        snapshot = snapshot,
                        selectedDay = snapshot.days.firstOrNull { it.epochDay == previousSelection },
                        isLoading = false,
                    )
                }
                .onFailure { _state.value = _state.value.copy(isLoading = false, hasError = true) }
        }
    }

    fun selectDay(day: DayStats) {
        _state.value = _state.value.copy(selectedDay = day)
    }
}
