package com.evolo.app.ui.interview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.SavedStateHandle
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.Serializable
import com.evolo.app.R
import com.evolo.app.data.ai.AiChatMessage
import com.evolo.app.data.ai.AiClient
import com.evolo.app.data.ai.AiClientException
import com.evolo.app.data.ai.AiConfig
import com.evolo.app.data.ai.AiFailure
import com.evolo.app.data.ai.SecretStore
import com.evolo.app.data.repo.AdoptAiPlanUseCase
import com.evolo.app.data.repo.ApplyAiTaskUpdatesUseCase
import com.evolo.app.data.db.TaskEntity
import com.evolo.app.data.settings.SettingsStore
import com.evolo.app.data.db.ScheduleType
import com.evolo.app.domain.ai.Prompts
import com.evolo.app.domain.ai.InterviewReply
import com.evolo.app.domain.ai.InterviewResponseParser
import com.evolo.app.domain.ai.ProposedPlan
import com.evolo.app.domain.ai.ProposedReward
import com.evolo.app.domain.ai.ProposedTask
import com.evolo.app.domain.ai.ValidatedPlan
import com.evolo.app.domain.ai.ValidatedTaskUpdate
import com.evolo.app.domain.ai.ValidatedTaskUpdates
import com.evolo.app.ui.settings.SettingsInputRules
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

@Serializable
data class InterviewMessage(
    val id: Int,
    val isUser: Boolean,
    val text: String,
    val options: List<String> = emptyList(),
)

@Serializable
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

@Serializable
data class EditablePlanReward(
    val name: String,
    val cost: String,
    val selected: Boolean = true,
)

@Serializable
data class InterviewPlanPreview(
    val summary: String,
    val tasks: List<EditablePlanTask>,
    val rewards: List<EditablePlanReward>,
    val needsFirstWeekLimitNotice: Boolean,
    val updates: List<EditableTaskUpdate> = emptyList(),
)

@Serializable
data class EditableTaskUpdate(
    val taskId: Long,
    val title: String,
    val oldReminderTime: String?,
    val reminderTime: String,
    val selected: Boolean = true,
)

@Serializable
data class InterviewUiState(
    val messages: List<InterviewMessage> = emptyList(),
    val input: String = "",
    val isLoading: Boolean = false,
    val isAdopting: Boolean = false,
    val adopted: Boolean = false,
    val errorMessage: Int? = null,
    val preview: InterviewPlanPreview? = null,
    val newConversationConfirmationPending: Boolean = false,
    val questionsAsked: Int = 0,
    val questionNumber: Int = 0,
    val maxQuestions: Int = 8,
    val expandedTaskIndices: Set<Int> = emptySet(),
)

internal fun normalizeChinesePunctuation(value: String): String =
    Regex("(?<=[\\p{IsHan}])[?!:;，,]").replace(value) { match ->
        when (match.value) {
            "?" -> "？"
            "!" -> "！"
            ":" -> "："
            ";" -> "；"
            "," -> "，"
            else -> match.value
        }
    }

internal fun InterviewUiState.restoreQuestionProgress(questionsAsked: Int, maxQuestions: Int = 8) = copy(
    questionsAsked = questionsAsked,
    questionNumber = questionsAsked,
    maxQuestions = maxQuestions,
)

@Serializable
data class InterviewDraft(
    val formatVersion: Int = 1,
    val messages: List<AiChatMessage>,
    val state: InterviewUiState,
    val nextMessageId: Int,
    val questionsAsked: Int,
)

@HiltViewModel
class InterviewViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val settingsStore: SettingsStore,
    private val secretStore: SecretStore,
    private val aiClient: AiClient,
    private val adoptAiPlan: AdoptAiPlanUseCase,
    private val taskRepository: com.evolo.app.data.repo.TaskRepository,
    private val applyTaskUpdates: ApplyAiTaskUpdatesUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(InterviewUiState())
    val state: StateFlow<InterviewUiState> = _state
    private val conversation = mutableListOf(AiChatMessage("user", Prompts.START))
    private var nextMessageId = 0
    private var questionsAsked = 0
    private var currentTasks: List<TaskEntity> = emptyList()
    private var replyJob: Job? = null
    private var draftPersistenceJob: Job? = null
    private var draftPersistenceEnabled = false
    private val draftJson = Json { ignoreUnknownKeys = true }

    init {
        val taskId = savedStateHandle.get<String>("lowValleyTaskId")?.toLongOrNull()
        viewModelScope.launch { restoreOrStart(taskId) }
    }

    private suspend fun restoreOrStart(taskId: Long?) {
        val savedDraft = runCatching { settingsStore.getAiInterviewDraft() }.getOrNull()
        val draft = savedDraft?.let { runCatching { draftJson.decodeFromString<InterviewDraft>(it) }.getOrNull() }
            ?.takeIf { it.formatVersion == DRAFT_FORMAT_VERSION && it.messages.isNotEmpty() }
        currentTasks = taskRepository.getActive()
        if (draft != null) {
            conversation.clear()
            conversation.addAll(draft.messages.takeLast(MAX_SAVED_MESSAGES))
            nextMessageId = draft.nextMessageId
            questionsAsked = draft.questionsAsked
            _state.value = draft.state.restoreQuestionProgress(
                questionsAsked = questionsAsked,
                maxQuestions = MAX_QUESTIONS,
            ).copy(
                isAdopting = false,
                adopted = false,
            )
            startDraftPersistence()
            if (draft.state.isLoading) requestReply()
            return
        }

        settingsStore.setAiInterviewDraft(null)
        val task = if (taskId != null && taskId != 0L) taskRepository.getById(taskId) else null
        conversation.clear()
        conversation += AiChatMessage("user", task?.let { Prompts.lowValleyStart(it.title) } ?: Prompts.START)
        _state.value = InterviewUiState()
        startDraftPersistence()
        requestReply()
    }

    private fun startDraftPersistence() {
        draftPersistenceEnabled = true
        if (draftPersistenceJob?.isActive == true) return
        draftPersistenceJob = viewModelScope.launch {
            state.collectLatest { current ->
                delay(DRAFT_SAVE_DEBOUNCE_MILLIS)
                if (!draftPersistenceEnabled || conversation.isEmpty()) return@collectLatest
                val draft = InterviewDraft(
                    messages = conversation.toList().takeLast(MAX_SAVED_MESSAGES),
                    state = current.copy(adopted = false, isAdopting = false),
                    nextMessageId = nextMessageId,
                    questionsAsked = questionsAsked,
                )
                runCatching { settingsStore.setAiInterviewDraft(draftJson.encodeToString(draft)) }
            }
        }
    }

    private suspend fun clearSavedDraft() {
        draftPersistenceEnabled = false
        draftPersistenceJob?.cancelAndJoin()
        draftPersistenceJob = null
        settingsStore.setAiInterviewDraft(null)
    }

    private suspend fun completeAdoption() {
        val text = context.getString(R.string.ai_plan_adopted_continue)
        val acknowledgement = buildJsonObject {
            put("type", "status")
            put("text", text)
        }.toString()
        conversation += AiChatMessage("assistant", acknowledgement)
        val message = InterviewMessage(
            id = nextMessageId++,
            isUser = false,
            text = text,
        )
        val updated = _state.value.copy(
            isAdopting = false,
            adopted = false,
            errorMessage = null,
            preview = null,
            messages = _state.value.messages + message,
        )
        _state.value = updated
        saveDraftNow(updated)
    }

    private suspend fun saveDraftNow(current: InterviewUiState) {
        if (!draftPersistenceEnabled || conversation.isEmpty()) return
        val draft = InterviewDraft(
            messages = conversation.toList().takeLast(MAX_SAVED_MESSAGES),
            state = current.copy(adopted = false, isAdopting = false),
            nextMessageId = nextMessageId,
            questionsAsked = questionsAsked,
        )
        settingsStore.setAiInterviewDraft(draftJson.encodeToString(draft))
    }

    fun startNewConversation() {
        replyJob?.cancel()
        viewModelScope.launch {
            clearSavedDraft()
            conversation.clear()
            conversation += AiChatMessage("user", Prompts.START)
            nextMessageId = 0
            questionsAsked = 0
            currentTasks = taskRepository.getActive()
            _state.value = InterviewUiState()
            startDraftPersistence()
            requestReply()
        }
    }

    fun requestNewConversation() {
        if (_state.value.messages.isEmpty() && _state.value.preview == null) startNewConversation()
        else _state.value = _state.value.copy(newConversationConfirmationPending = true)
    }

    fun cancelNewConversation() {
        _state.value = _state.value.copy(newConversationConfirmationPending = false)
    }

    fun confirmNewConversation() {
        if (!_state.value.newConversationConfirmationPending) return
        _state.value = _state.value.copy(newConversationConfirmationPending = false)
        startNewConversation()
    }

    fun updateInput(value: String) {
        _state.value = _state.value.copy(input = value)
    }

    fun toggleTaskExpanded(index: Int) {
        val current = _state.value
        val expanded = current.expandedTaskIndices.toMutableSet().apply {
            if (!add(index)) remove(index)
        }
        _state.value = current.copy(expandedTaskIndices = expanded)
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
    fun setTaskUpdateSelected(index: Int, selected: Boolean) = updateTaskUpdate(index) { it.copy(selected = selected) }
    fun setTaskUpdateTime(index: Int, value: String) = updateTaskUpdate(index) {
        it.copy(reminderTime = value.filter { character -> character.isDigit() || character == ':' }.take(5))
    }

    fun adopt() {
        val preview = _state.value.preview ?: return
        if (_state.value.isAdopting) return
        if (preview.updates.isNotEmpty()) {
            val updates = runCatching {
                val selected = preview.updates.filter(EditableTaskUpdate::selected).map { update ->
                    val reminder = requireNotNull(SettingsInputRules.normalizeReminderTime(update.reminderTime))
                    currentTasks.first { it.id == update.taskId }.let { task ->
                        ValidatedTaskUpdate(task.id, task.title, task.reminderTime, reminder)
                    }
                }
                require(selected.isNotEmpty())
                ValidatedTaskUpdates(preview.summary, selected)
            }.getOrElse {
                _state.value = _state.value.copy(errorMessage = R.string.ai_plan_invalid)
                return
            }
            _state.value = _state.value.copy(isAdopting = true, errorMessage = null)
            viewModelScope.launch {
                try {
                    applyTaskUpdates(updates)
                    completeAdoption()
                } catch (_: Exception) {
                    _state.value = _state.value.copy(isAdopting = false, errorMessage = R.string.ai_plan_invalid)
                }
            }
            return
        }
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
                        reminderTime = task.reminderTime.takeIf(String::isNotBlank)?.let(SettingsInputRules::normalizeReminderTime),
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
            try {
                adoptAiPlan(proposed, proposed.tasks.indices.toSet())
                completeAdoption()
            } catch (_: Exception) {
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

    private fun updateTaskUpdate(index: Int, transform: (EditableTaskUpdate) -> EditableTaskUpdate) {
        val preview = _state.value.preview ?: return
        if (index !in preview.updates.indices) return
        _state.value = _state.value.copy(
            preview = preview.copy(updates = preview.updates.toMutableList().apply {
                this[index] = transform(this[index])
            }),
            errorMessage = null,
        )
    }

    private fun requestReply() {
        if (_state.value.isLoading || _state.value.preview != null) return
        _state.value = _state.value.copy(isLoading = true, errorMessage = null)
        replyJob?.cancel()
        replyJob = viewModelScope.launch {
            try {
                val settings = settingsStore.get()
                val key = secretStore.read() ?: throw AiClientException(AiFailure.CONFIGURATION)
                currentTasks = taskRepository.getActive()
                val config = AiConfig(settings.aiBaseUrl, settings.aiModel, key)
                val raw = aiClient.completeJson(
                    config,
                    listOf(
                        AiChatMessage("system", Prompts.SYSTEM),
                        AiChatMessage("system", currentTasksPrompt()),
                    ) + conversation,
                ) { response ->
                    val reply = InterviewResponseParser.parse(response, currentTasks)
                    require(reply !is InterviewReply.Question || questionsAsked < MAX_QUESTIONS)
                }
                val reply = InterviewResponseParser.parse(raw, currentTasks)
                conversation += AiChatMessage("assistant", raw)
                when (reply) {
                    is InterviewReply.Question -> {
                        questionsAsked++
                        _state.value = _state.value.copy(
                            isLoading = false,
                            questionsAsked = questionsAsked,
                            questionNumber = questionsAsked,
                            maxQuestions = MAX_QUESTIONS,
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
                    is InterviewReply.Updates -> {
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

    private fun ValidatedTaskUpdates.toPreview() = InterviewPlanPreview(
        summary = summary,
        tasks = emptyList(),
        rewards = emptyList(),
        needsFirstWeekLimitNotice = false,
        updates = updates.map { update ->
            EditableTaskUpdate(
                taskId = update.taskId,
                title = update.taskTitle,
                oldReminderTime = update.oldReminderTime,
                reminderTime = update.newReminderTime,
            )
        },
    )

    private fun currentTasksPrompt(): String {
        val taskJson = buildJsonArray {
            currentTasks.forEach { task ->
                add(buildJsonObject {
                    put("taskId", task.id)
                    put("title", task.title)
                    put("scheduleType", task.scheduleType.name)
                    put("weekdays", task.weekdayMask)
                    task.targetMinutes?.let { put("targetMinutes", it) }
                    put("points", task.points)
                    task.reminderTime?.let { put("reminderTime", it) }
                })
            }
        }
        return "当前任务上下文 JSON：$taskJson。用户要求调整已有任务时，直接使用这里的任务名称、taskId 和提醒时间；不要声称看不到，也不要让用户重复提供。只有匹配不到目标任务时才追问。"
    }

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
        private const val MAX_SAVED_MESSAGES = 200
        private const val DRAFT_SAVE_DEBOUNCE_MILLIS = 250L
        private const val DRAFT_FORMAT_VERSION = 1
    }
}
