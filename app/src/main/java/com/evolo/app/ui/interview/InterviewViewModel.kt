package com.evolo.app.ui.interview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.SavedStateHandle
import com.evolo.app.R
import com.evolo.app.data.ai.AiChatMessage
import com.evolo.app.data.ai.AiClient
import com.evolo.app.data.ai.AiClientException
import com.evolo.app.data.ai.AiConfig
import com.evolo.app.data.ai.AiFailure
import com.evolo.app.data.ai.SecretStore
import com.evolo.app.data.repo.AdoptAiPlanUseCase
import com.evolo.app.data.settings.SettingsStore
import com.evolo.app.data.db.ScheduleType
import com.evolo.app.domain.ai.Prompts
import com.evolo.app.domain.ai.InterviewReply
import com.evolo.app.domain.ai.InterviewResponseParser
import com.evolo.app.domain.ai.ProposedPlan
import com.evolo.app.domain.ai.ProposedReward
import com.evolo.app.domain.ai.ProposedTask
import com.evolo.app.domain.ai.ValidatedPlan
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

data class InterviewMessage(
    val id: Int,
    val isUser: Boolean,
    val text: String,
    val options: List<String> = emptyList(),
)

data class EditablePlanTask(
    val title: String,
    val note: String,
    val scheduleType: ScheduleType,
    val weekdays: Set<Int>,
    val targetMinutes: String,
    val points: String,
    val reminderTime: String,
    val selected: Boolean,
)

data class EditablePlanReward(
    val name: String,
    val cost: String,
    val selected: Boolean = true,
)

data class InterviewPlanPreview(
    val summary: String,
    val tasks: List<EditablePlanTask>,
    val rewards: List<EditablePlanReward>,
    val needsFirstWeekLimitNotice: Boolean,
)

data class InterviewUiState(
    val messages: List<InterviewMessage> = emptyList(),
    val input: String = "",
    val isLoading: Boolean = false,
    val isAdopting: Boolean = false,
    val adopted: Boolean = false,
    val errorMessage: Int? = null,
    val preview: InterviewPlanPreview? = null,
)

@HiltViewModel
class InterviewViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val settingsStore: SettingsStore,
    private val secretStore: SecretStore,
    private val aiClient: AiClient,
    private val adoptAiPlan: AdoptAiPlanUseCase,
    private val taskRepository: com.evolo.app.data.repo.TaskRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(InterviewUiState(isLoading = true))
    val state: StateFlow<InterviewUiState> = _state
    private val conversation = mutableListOf(AiChatMessage("user", Prompts.START))
    private var nextMessageId = 0
    private var questionsAsked = 0

    init {
        val taskId = savedStateHandle.get<String>("lowValleyTaskId")?.toLongOrNull()
        if (taskId == null || taskId == 0L) {
            requestReply()
        } else {
            viewModelScope.launch {
                val task = taskRepository.getById(taskId)
                if (task != null) conversation[0] = AiChatMessage("user", Prompts.lowValleyStart(task.title))
                requestReply()
            }
        }
    }

    fun updateInput(value: String) {
        _state.value = _state.value.copy(input = value)
    }

    fun sendAnswer(answer: String = _state.value.input) {
        val text = answer.trim()
        val current = _state.value
        if (text.isEmpty() || current.isLoading || current.preview != null) return
        conversation += AiChatMessage("user", text)
        _state.value = current.copy(
            messages = current.messages
                .map { if (!it.isUser && it.options.isNotEmpty()) it.copy(options = emptyList()) else it } +
                InterviewMessage(nextMessageId++, isUser = true, text = text),
            input = "",
            errorMessage = null,
        )
        requestReply()
    }

    fun retry() {
        if (_state.value.errorMessage != null) requestReply()
    }

    fun setTaskSelected(index: Int, selected: Boolean) = updateTask(index) { it.copy(selected = selected) }
    fun setTaskTitle(index: Int, value: String) = updateTask(index) { it.copy(title = value) }
    fun setTaskNote(index: Int, value: String) = updateTask(index) { it.copy(note = value) }
    fun setTaskMinutes(index: Int, value: String) = updateTask(index) {
        it.copy(targetMinutes = value.filter(Char::isDigit).take(3))
    }
    fun setTaskPoints(index: Int, value: String) = updateTask(index) {
        it.copy(points = value.filter(Char::isDigit).take(2))
    }
    fun setTaskReminder(index: Int, value: String) = updateTask(index) {
        it.copy(reminderTime = value.filter { character -> character.isDigit() || character == ':' }.take(5))
    }
    fun setTaskSchedule(index: Int, scheduleType: ScheduleType) = updateTask(index) {
        it.copy(scheduleType = scheduleType, weekdays = if (scheduleType == ScheduleType.DAILY) emptySet() else it.weekdays.ifEmpty { setOf(0) })
    }
    fun toggleWeekday(index: Int, day: Int) = updateTask(index) {
        val updated = it.weekdays.toMutableSet().apply { if (!add(day)) remove(day) }
        it.copy(weekdays = updated.ifEmpty { it.weekdays })
    }

    fun setRewardSelected(index: Int, selected: Boolean) = updateReward(index) { it.copy(selected = selected) }
    fun setRewardName(index: Int, value: String) = updateReward(index) { it.copy(name = value) }
    fun setRewardCost(index: Int, value: String) = updateReward(index) {
        it.copy(cost = value.filter(Char::isDigit).take(6))
    }

    fun adopt() {
        val preview = _state.value.preview ?: return
        if (_state.value.isAdopting) return
        val proposed = runCatching {
            ProposedPlan(
                summary = preview.summary,
                tasks = preview.tasks.filter(EditablePlanTask::selected).map { task ->
                    val minutes = task.targetMinutes.toIntOrNull() ?: error("Missing task duration")
                    val points = task.points.toIntOrNull() ?: error("Missing task points")
                    require(minutes in 1..180 && points in 1..50)
                    ProposedTask(
                        title = task.title,
                        note = task.note,
                        scheduleType = task.scheduleType,
                        weekdays = task.weekdays,
                        targetMinutes = minutes,
                        points = points,
                        reminderTime = task.reminderTime,
                    )
                },
                rewards = preview.rewards.filter(EditablePlanReward::selected).map { reward ->
                    val cost = reward.cost.toIntOrNull() ?: error("Missing reward cost")
                    require(cost > 0)
                    ProposedReward(reward.name, cost)
                },
            )
        }.getOrElse {
            _state.value = _state.value.copy(errorMessage = R.string.ai_plan_invalid)
            return
        }
        _state.value = _state.value.copy(isAdopting = true, errorMessage = null)
        viewModelScope.launch {
            runCatching { adoptAiPlan(proposed, proposed.tasks.indices.toSet()) }
                .onSuccess { _state.value = _state.value.copy(isAdopting = false, adopted = true) }
                .onFailure {
                    _state.value = _state.value.copy(isAdopting = false, errorMessage = R.string.ai_plan_invalid)
                }
        }
    }

    private fun updateTask(index: Int, transform: (EditablePlanTask) -> EditablePlanTask) {
        val preview = _state.value.preview ?: return
        if (index !in preview.tasks.indices) return
        _state.value = _state.value.copy(
            preview = preview.copy(tasks = preview.tasks.toMutableList().apply {
                this[index] = transform(this[index])
            }),
            errorMessage = null,
        )
    }

    private fun updateReward(index: Int, transform: (EditablePlanReward) -> EditablePlanReward) {
        val preview = _state.value.preview ?: return
        if (index !in preview.rewards.indices) return
        _state.value = _state.value.copy(
            preview = preview.copy(rewards = preview.rewards.toMutableList().apply {
                this[index] = transform(this[index])
            }),
            errorMessage = null,
        )
    }

    private fun requestReply() {
        if (_state.value.isLoading || _state.value.preview != null) return
        _state.value = _state.value.copy(isLoading = true, errorMessage = null)
        viewModelScope.launch {
            try {
                val settings = settingsStore.get()
                val key = secretStore.read() ?: throw AiClientException(AiFailure.CONFIGURATION)
                val config = AiConfig(settings.aiBaseUrl, settings.aiModel, key)
                val raw = aiClient.completeJson(
                    config,
                    listOf(AiChatMessage("system", Prompts.SYSTEM)) + conversation,
                ) { response ->
                    val reply = InterviewResponseParser.parse(response)
                    require(reply !is InterviewReply.Question || questionsAsked < MAX_QUESTIONS)
                }
                val reply = InterviewResponseParser.parse(raw)
                conversation += AiChatMessage("assistant", raw)
                when (reply) {
                    is InterviewReply.Question -> {
                        questionsAsked++
                        _state.value = _state.value.copy(
                            isLoading = false,
                            messages = _state.value.messages + InterviewMessage(
                                id = nextMessageId++,
                                isUser = false,
                                text = reply.text,
                                options = reply.options,
                            ),
                        )
                    }
                    is InterviewReply.Plan -> {
                        _state.value = _state.value.copy(isLoading = false, preview = reply.value.toPreview())
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    errorMessage = aiFailureMessage(error),
                )
            }
        }
    }

    private fun ValidatedPlan.toPreview() = InterviewPlanPreview(
        summary = summary,
        tasks = tasks.mapIndexed { index, task ->
            EditablePlanTask(
                title = task.title,
                note = task.note.orEmpty(),
                scheduleType = task.scheduleType,
                weekdays = task.weekdays,
                targetMinutes = task.targetMinutes.toString(),
                points = task.points.toString(),
                reminderTime = task.reminderTime.orEmpty(),
                selected = index in initiallySelectedTaskIndices,
            )
        },
        rewards = rewards.map { EditablePlanReward(it.name, it.cost.toString()) },
        needsFirstWeekLimitNotice = needsFirstWeekLimitNotice,
    )

    private fun aiFailureMessage(error: Throwable): Int = when ((error as? AiClientException)?.failure) {
        AiFailure.CONFIGURATION -> R.string.ai_config_required
        AiFailure.AUTHENTICATION -> R.string.ai_auth_error
        AiFailure.ENDPOINT -> R.string.ai_endpoint_error
        AiFailure.SERVICE -> R.string.ai_service_error
        AiFailure.NETWORK -> R.string.ai_network_error
        AiFailure.RESPONSE_FORMAT -> R.string.ai_response_error
        null -> R.string.ai_service_error
    }

    companion object {
        private const val MAX_QUESTIONS = 8
    }
}
