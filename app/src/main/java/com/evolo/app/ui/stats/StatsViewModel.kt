package com.evolo.app.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.evolo.app.data.db.CheckInStatus
import com.evolo.app.data.repo.StatsRepository
import com.evolo.app.data.repo.StatsSnapshot
import com.evolo.app.data.repo.StatsTimeline
import com.evolo.app.data.repo.TaskCompletionRate
import com.evolo.app.data.repo.StatsDayTask
import com.evolo.app.data.repo.StatsChartPoint
import com.evolo.app.data.repo.StatsPeriod
import com.evolo.app.domain.review.DayStats
import com.evolo.app.domain.review.WeeklyStatsCalculator
import com.evolo.app.data.settings.SettingsStore
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

enum class StatsRange { WEEK, MONTH, YEAR }
enum class StatsSelectionUnit { DAY, MONTH }

data class StatsSelectionSummary(
    val startEpochDay: Long,
    val endEpochDay: Long,
    val scheduledTasks: Int,
    val completedTasks: Int,
    val leaveTasks: Int,
    val dayTasks: List<StatsDayTask>,
    val taskRates: List<TaskCompletionRate>,
)

data class StatsUiState(
    val snapshot: StatsSnapshot? = null,
    val range: StatsRange = StatsRange.WEEK,
    val selectedEpochDay: Long? = null,
    val heatmapSelectedEpochDay: Long? = null,
    val selectionUnit: StatsSelectionUnit = StatsSelectionUnit.DAY,
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
) {
    val selectedDay: DayStats?
        get() = snapshot?.days?.firstOrNull { it.epochDay == selectedEpochDay }

    val chartPoints: List<StatsChartPoint>
        get() = when (range) {
            StatsRange.WEEK -> snapshot?.weeklyPoints.orEmpty()
            StatsRange.MONTH -> snapshot?.monthlyPoints.orEmpty()
            StatsRange.YEAR -> snapshot?.yearlyPoints.orEmpty()
        }

    val taskCompletionRates: List<TaskCompletionRate>
        get() = when (range) {
            StatsRange.WEEK -> snapshot?.weeklyTaskRates.orEmpty()
            StatsRange.MONTH -> snapshot?.monthlyTaskRates.orEmpty()
            StatsRange.YEAR -> snapshot?.yearlyTaskRates.orEmpty()
        }

    val selectionSummary: StatsSelectionSummary?
        get() {
            val current = snapshot ?: return null
            val selected = selectedEpochDay ?: return null
            val selectedDate = LocalDate.ofEpochDay(selected)
            val start = if (selectionUnit == StatsSelectionUnit.MONTH) {
                selectedDate.withDayOfMonth(1).toEpochDay()
            } else selected
            val end = if (selectionUnit == StatsSelectionUnit.MONTH) {
                minOf(selectedDate.withDayOfMonth(selectedDate.lengthOfMonth()).toEpochDay(), current.todayEpochDay)
            } else selected
            val periodDays = current.days.filter { it.epochDay in start..end }
            val zoneId = runCatching { ZoneId.of(current.zoneId) }.getOrDefault(ZoneId.systemDefault())
            val taskRates = StatsTimeline.taskCompletionRates(
                current.tasks,
                current.checkIns,
                start,
                end,
                zoneId,
                current.dayStartHour,
            )
            return StatsSelectionSummary(
                startEpochDay = start,
                endEpochDay = end,
                scheduledTasks = periodDays.sumOf(DayStats::scheduledTasks),
                completedTasks = periodDays.sumOf(DayStats::completedTasks),
                leaveTasks = current.checkIns.count { it.epochDay in start..end && it.status == CheckInStatus.LEAVE },
                dayTasks = if (selectionUnit == StatsSelectionUnit.DAY) {
                    StatsTimeline.tasksForDay(current.tasks, current.checkIns, selected, zoneId, current.dayStartHour)
                } else emptyList(),
                taskRates = if (selectionUnit == StatsSelectionUnit.MONTH) taskRates else emptyList(),
            )
        }
}

@HiltViewModel
class StatsViewModel @Inject constructor(
    private val statsRepository: StatsRepository,
    private val settingsStore: SettingsStore,
) : ViewModel() {
    private val _state = MutableStateFlow(StatsUiState())
    val state: StateFlow<StatsUiState> = _state
    private var refreshJob: Job? = null

    fun refresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            val beforeLoad = _state.value
            if (beforeLoad.snapshot == null) {
                _state.value = beforeLoad.copy(isLoading = true, hasError = false)
            }
            runCatching { statsRepository.load() }
                .onSuccess { snapshot ->
                    val current = _state.value
                    if (current.snapshot == snapshot && !current.isLoading && !current.hasError) return@onSuccess
                    val previousToday = current.snapshot?.todayEpochDay
                    val selected = current.selectedEpochDay
                        ?.let { selectedDay ->
                            if (selectedDay == previousToday) snapshot.todayEpochDay
                            else selectedDay.coerceAtMost(snapshot.todayEpochDay)
                        }
                        ?: snapshot.todayEpochDay
                    val candidate = current.copy(
                        snapshot = snapshot,
                        selectedEpochDay = selected,
                        heatmapSelectedEpochDay = current.heatmapSelectedEpochDay?.let {
                            if (it == previousToday) snapshot.todayEpochDay else it.coerceAtMost(snapshot.todayEpochDay)
                        } ?: snapshot.todayEpochDay,
                        isLoading = false,
                        hasError = false,
                    )
                    if (candidate != current) _state.value = candidate
                }
                .onFailure {
                    val current = _state.value
                    val candidate = current.copy(isLoading = false, hasError = true)
                    if (candidate != current) _state.value = candidate
                }
        }
    }

    fun setRange(range: StatsRange) {
        _state.value = _state.value.copy(range = range)
    }

    fun selectDay(epochDay: Long) {
        _state.value = _state.value.copy(
            selectedEpochDay = epochDay,
            heatmapSelectedEpochDay = epochDay,
            selectionUnit = StatsSelectionUnit.DAY,
        )
    }

    fun selectChartPoint(point: StatsChartPoint) {
        _state.value = _state.value.copy(
            selectedEpochDay = point.periodStartEpochDay,
            heatmapSelectedEpochDay = point.periodStartEpochDay,
            selectionUnit = if (_state.value.range == StatsRange.YEAR) {
                StatsSelectionUnit.MONTH
            } else StatsSelectionUnit.DAY,
        )
    }

    fun markPreviousWeekReviewViewed() {
        val snapshot = _state.value.snapshot ?: return
        val weekStart = snapshot.previousWeekStartEpochDay
        viewModelScope.launch {
            settingsStore.markReviewViewed(weekStart)
            val current = _state.value
            val updated = current.snapshot?.copy(hasUnviewedPreviousWeekReview = false)
            if (updated != current.snapshot) _state.value = current.copy(snapshot = updated)
        }
    }
}
