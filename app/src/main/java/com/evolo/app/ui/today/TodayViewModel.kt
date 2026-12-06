package com.evolo.app.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.evolo.app.data.db.CheckInStatus
import com.evolo.app.data.db.TaskEntity
import com.evolo.app.data.repo.CheckInRepository
import com.evolo.app.data.repo.LeaveQuotaExceededException
import com.evolo.app.data.repo.PointsRepository
import com.evolo.app.data.repo.TaskRepository
import com.evolo.app.data.repo.WeeklyReviewRepository
import com.evolo.app.domain.review.LowValleyCandidate
import com.evolo.app.domain.review.LowValleyDetector
import com.evolo.app.domain.review.WeeklyStatsCalculator
import com.evolo.app.data.settings.SettingsStore
import com.evolo.app.data.settings.UserSettings
import com.evolo.app.domain.DayClock
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TodayTask(
    val task: TaskEntity,
    val status: CheckInStatus?,
    val actualMinutes: Int?,
    val note: String?,
)

data class TodayUiState(
    val epochDay: Long = 0,
    val date: LocalDate = LocalDate.ofEpochDay(0),
    val tasks: List<TodayTask> = emptyList(),
    val points: Int = 0,
    val dailyBonusPointsAwarded: Int? = null,
    val streak: Int = 0,
    val reviewWeekStartEpochDay: Long? = null,
    val lowValley: LowValleyCandidate? = null,
    val showWeeklyBackupReminder: Boolean = false,
    val isLoading: Boolean = true,
)

@HiltViewModel
class TodayViewModel @Inject constructor(
    private val taskRepository: TaskRepository,
    private val checkInRepository: CheckInRepository,
    private val pointsRepository: PointsRepository,
    private val settingsStore: SettingsStore,
    private val weeklyReviewRepository: WeeklyReviewRepository,
) : ViewModel() {
    private val refresh = MutableStateFlow(0)
    private val _message = MutableStateFlow<Int?>(null)
    val message: StateFlow<Int?> = _message
    private var presentedLowValleyKey: Pair<Long, Long>? = null

    val state: StateFlow<TodayUiState> = combine(settingsStore.settings, refresh) { settings, _ -> settings }
        .flatMapLatest { settings ->
            val now = Instant.now()
            val today = DayClock.today(now, ZoneId.systemDefault(), settings.dayStartHour)
            val epochDay = today.toEpochDay()
            combine(
                taskRepository.observeActive(),
                checkInRepository.observeForDay(epochDay),
                combine(pointsRepository.balance, pointsRepository.observeDailyBonus(epochDay)) { balance, bonus -> balance to bonus },
            ) { tasks, checkIns, points -> Triple(tasks, checkIns, points) }
                .mapLatest { (tasks, checkIns, pointValues) ->
                    val (points, dailyBonus) = pointValues
                    val dueTasks = tasks.filter { task ->
                        !task.archived && com.evolo.app.domain.TaskSchedule.isScheduled(
                            task.scheduleType,
                            task.weekdayMask,
                            epochDay,
                        )
                    }.sortedWith(
                        compareBy<TaskEntity> { it.reminderTime == null }
                            .thenBy { it.reminderTime ?: "" }
                            .thenBy(TaskEntity::sortOrder)
                            .thenBy(TaskEntity::id),
                    )
                    val checkInsByTask = checkIns.associateBy { it.taskId }
                    val previousCheckIns = checkInRepository.getBetweenDays(epochDay - 14, epochDay - 1)
                    val lowValleyCandidate = LowValleyDetector.find(
                        todayEpochDay = epochDay,
                        tasks = tasks,
                        checkIns = previousCheckIns,
                        zoneId = ZoneId.systemDefault(),
                        dayStartHour = settings.dayStartHour,
                    )
                    val candidateKey = lowValleyCandidate?.let {
                        it.taskId to it.secondMissedEpochDay
                    }
                    if (lowValleyCandidate != null && candidateKey != presentedLowValleyKey &&
                        (settings.lowValleyShownTaskId != lowValleyCandidate.taskId ||
                            settings.lowValleyShownSecondMissDay != lowValleyCandidate.secondMissedEpochDay)
                    ) {
                        presentedLowValleyKey = candidateKey
                        viewModelScope.launch {
                            settingsStore.markLowValleyPrompt(
                                lowValleyCandidate.taskId,
                                lowValleyCandidate.secondMissedEpochDay,
                            )
                        }
                    }
                    val showLowValley = lowValleyCandidate?.takeIf {
                        candidateKey == presentedLowValleyKey
                    }
                    val reviewWeekStart = WeeklyStatsCalculator.previousWeekStart(epochDay)
                        .takeIf { today.dayOfWeek == java.time.DayOfWeek.MONDAY }
                        ?.takeUnless { weeklyReviewRepository.isReviewApplied(it) }
                    TodayUiState(
                        epochDay = epochDay,
                        date = today,
                        tasks = dueTasks.map { task ->
                            val checkIn = checkInsByTask[task.id]
                            TodayTask(task, checkIn?.status, checkIn?.actualMinutes, checkIn?.note)
                        },
                        points = points,
                        dailyBonusPointsAwarded = dailyBonus.takeIf { it > 0 },
                        streak = checkInRepository.currentStreak(epochDay, settings),
                        reviewWeekStartEpochDay = reviewWeekStart,
                        lowValley = showLowValley,
                        showWeeklyBackupReminder = settings.weeklyBackupReminderEnabled &&
                            today.dayOfWeek == java.time.DayOfWeek.MONDAY,
                        isLoading = false,
                    )
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUiState())

    fun toggleDone(taskId: Long, epochDay: Long, done: Boolean) {
        viewModelScope.launch {
            _message.value = null
            runCatching {
                if (done) checkInRepository.cancel(taskId, epochDay)
                else checkInRepository.setDone(taskId, epochDay)
            }.onFailure { error ->
                _message.value = if (error is LeaveQuotaExceededException) {
                    com.evolo.app.R.string.leave_quota_used
                } else {
                    com.evolo.app.R.string.action_failed
                }
            }
        }
    }

    fun leave(taskId: Long, epochDay: Long) {
        viewModelScope.launch {
            _message.value = null
            runCatching { checkInRepository.leave(taskId, epochDay) }
                .onFailure { error ->
                    _message.value = if (error is LeaveQuotaExceededException) {
                        com.evolo.app.R.string.leave_quota_used
                    } else {
                        com.evolo.app.R.string.action_failed
                    }
                }
        }
    }

    fun updateCheckIn(taskId: Long, epochDay: Long, minutes: Int?, note: String?) {
        viewModelScope.launch {
            runCatching { checkInRepository.setDone(taskId, epochDay, minutes, note) }
                .onFailure { _message.value = com.evolo.app.R.string.action_failed }
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    fun refresh() {
        refresh.value++
    }

    fun handleLowValleyPrompt() {
        presentedLowValleyKey = null
        refresh.value++
    }
}
