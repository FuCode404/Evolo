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
import com.evolo.app.domain.ai.PlanRequestConstraints
import com.evolo.app.domain.ai.TaskUpdateField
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
import kotlinx.serialization.json.JsonPrimitive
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
enum class InterviewMode {
    USER_IDEA,
    AI_GUIDED,
}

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
    val changes: List<EditableTaskChange> = emptyList(),
    val updatedTask: TaskEntity? = null,
    val reminderChanged: Boolean = oldReminderTime != reminderTime,
)

@Serializable
data class EditableTaskChange(
    val field: TaskUpdateField,
    val oldValue: String,
    val newValue: String,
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
    val maxQuestions: Int = 0,
    val interviewMode: InterviewMode? = null,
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

internal fun InterviewUiState.restoreQuestionProgress(questionsAsked: Int, maxQuestions: Int = 0) = copy(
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
            val restoredMode = draft.state.interviewMode ?: if (draft.state.isModeChoice(context)) null else InterviewMode.AI_GUIDED
            _state.value = draft.state.restoreQuestionProgress(
                questionsAsked = questionsAsked,
                maxQuestions = 0,
            ).copy(
                interviewMode = restoredMode,
                isAdopting = false,
                adopted = false,
            )
            startDraftPersistence()
            if (draft.state.isLoading) requestReply()
            return
        }

        settingsStore.setAiInterviewDraft(null)
        val task = if (taskId != null && taskId != 0L) taskRepository.getById(taskId) else null
        if (task != null) {
            conversation.clear()
            conversation += AiChatMessage("user", Prompts.lowValleyStart(task.title))
            _state.value = InterviewUiState(interviewMode = InterviewMode.AI_GUIDED)
            startDraftPersistence()
            requestReply()
        } else {
            showStartChoices()
        }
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
        currentTasks = taskRepository.getActive()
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
            nextMessageId = 0
            questionsAsked = 0
            currentTasks = taskRepository.getActive()
            showStartChoices()
        }
    }

    private fun showStartChoices() {
        conversation.clear()
        conversation += AiChatMessage("user", Prompts.START)
        val opening = context.getString(R.string.ai_interview_start_prompt)
        _state.value = InterviewUiState(
            messages = listOf(
                InterviewMessage(
                    id = nextMessageId++,
                    isUser = false,
                    text = opening,
                    options = listOf(
                        context.getString(R.string.ai_interview_mode_own_idea),
                        context.getString(R.string.ai_interview_mode_guided),
                    ),
                ),
            ),
        )
        startDraftPersistence()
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
        if (current.interviewMode == null && current.messages.size == 1 && !current.messages.single().isUser) {
            val ideaMode = text == context.getString(R.string.ai_interview_mode_own_idea)
            val guidedMode = text == context.getString(R.string.ai_interview_mode_guided)
            val mode = if (guidedMode) InterviewMode.AI_GUIDED else InterviewMode.USER_IDEA
            if (ideaMode || guidedMode || text !in current.messages.single().options) {
                val modeInstruction = when (mode) {
                    InterviewMode.USER_IDEA -> "用户选择直接描述计划想法。严格按用户给出的需求生成计划，不主动追问已明确的信息。"
                    InterviewMode.AI_GUIDED -> "用户选择由你通过提问梳理需求。每轮只问一个必要问题，不设固定问题数量；足够制定计划时立即输出计划。"
                }
                conversation += AiChatMessage("user", modeInstruction)
                if (text !in current.messages.single().options) {
                    conversation += AiChatMessage("user", text)
                }
                val selected = current.messages.single().copy(options = emptyList())
                val selectedState = current.copy(
                    interviewMode = mode,
                    messages = listOf(selected, InterviewMessage(nextMessageId++, true, text)),
                    input = "",
                    errorMessage = null,
                )
                _state.value = selectedState
                if (mode == InterviewMode.AI_GUIDED || text !in current.messages.single().options) requestReply()
                return
            }
        }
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
        it.copy(
            reminderTime = value.filter { character -> character.isDigit() || character == ':' }.take(5),
            reminderChanged = true,
        )
    }

    fun adopt() {
        val preview = _state.value.preview ?: return
        if (_state.value.isAdopting) return
        if (preview.updates.isNotEmpty()) {
            val updates = runCatching {
                val selected = preview.updates.filter(EditableTaskUpdate::selected).map { update ->
                    val task = currentTasks.first { it.id == update.taskId }
                    val reminder = if (update.reminderChanged) {
                        update.reminderTime.takeIf(String::isNotBlank)?.let {
                            requireNotNull(SettingsInputRules.normalizeReminderTime(it))
                        }
                    } else task.reminderTime
                    val updatedTask = (update.updatedTask ?: task).copy(reminderTime = reminder)
                    ValidatedTaskUpdate(task.id, task.title, task.reminderTime, reminder, task, updatedTask)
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
                val requestConstraints = PlanRequestConstraints.fromUserMessages(
                    conversation.filter { it.role == "user" }.map(AiChatMessage::content),
                )
                val raw = aiClient.completeJson(
                    config,
                    listOf(
                        AiChatMessage("system", Prompts.SYSTEM),
                        AiChatMessage("system", interviewModePrompt()),
                        AiChatMessage("system", currentTasksPrompt()),
                    ) + conversation,
                ) { response ->
                    val reply = InterviewResponseParser.parse(response, currentTasks)
                    if (reply is InterviewReply.Plan) requestConstraints.validate(reply.value)
                }
                val parsedReply = InterviewResponseParser.parse(raw, currentTasks)
                val reply = if (parsedReply is InterviewReply.Plan) {
                    parsedReply.copy(value = requestConstraints.apply(parsedReply.value))
                } else parsedReply
                conversation += AiChatMessage("assistant", raw)
                when (reply) {
                    is InterviewReply.Question -> {
                        questionsAsked++
                        _state.value = _state.value.copy(
                            isLoading = false,
                            questionsAsked = questionsAsked,
                            questionNumber = questionsAsked,
                            maxQuestions = 0,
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
                    is InterviewReply.Message -> {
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
                reminderTime = update.newReminderTime.orEmpty(),
                changes = update.toEditableChanges(),
                updatedTask = update.updatedTask,
                reminderChanged = TaskUpdateField.REMINDER in update.changedFields(),
            )
        },
    )

    private fun ValidatedTaskUpdate.changedFields(): Set<TaskUpdateField> = buildSet {
        if (originalTask.title != updatedTask.title) add(TaskUpdateField.TITLE)
        if (originalTask.note != updatedTask.note) add(TaskUpdateField.NOTE)
        if (originalTask.scheduleType != updatedTask.scheduleType || originalTask.weekdayMask != updatedTask.weekdayMask) add(TaskUpdateField.SCHEDULE)
        if (originalTask.targetMinutes != updatedTask.targetMinutes) add(TaskUpdateField.MINUTES)
        if (originalTask.points != updatedTask.points) add(TaskUpdateField.POINTS)
        if (originalTask.reminderTime != updatedTask.reminderTime) add(TaskUpdateField.REMINDER)
    }

    private fun ValidatedTaskUpdate.toEditableChanges(): List<EditableTaskChange> = changedFields().map { field ->
        val oldValue = when (field) {
            TaskUpdateField.TITLE -> originalTask.title
            TaskUpdateField.NOTE -> originalTask.note.orEmpty()
            TaskUpdateField.SCHEDULE -> "${originalTask.scheduleType.name}|${originalTask.weekdayMask}"
            TaskUpdateField.MINUTES -> originalTask.targetMinutes?.toString().orEmpty()
            TaskUpdateField.POINTS -> originalTask.points.toString()
            TaskUpdateField.REMINDER -> originalTask.reminderTime.orEmpty()
        }
        val newValue = when (field) {
            TaskUpdateField.TITLE -> updatedTask.title
            TaskUpdateField.NOTE -> updatedTask.note.orEmpty()
            TaskUpdateField.SCHEDULE -> "${updatedTask.scheduleType.name}|${updatedTask.weekdayMask}"
            TaskUpdateField.MINUTES -> updatedTask.targetMinutes?.toString().orEmpty()
            TaskUpdateField.POINTS -> updatedTask.points.toString()
            TaskUpdateField.REMINDER -> updatedTask.reminderTime.orEmpty()
        }
        EditableTaskChange(field, oldValue, newValue)
    }

    private fun currentTasksPrompt(): String {
        val taskJson = buildJsonArray {
            currentTasks.forEach { task ->
                add(buildJsonObject {
                    put("taskId", task.id)
                    put("title", task.title)
                    task.note?.let { put("note", it) }
                    put("scheduleType", task.scheduleType.name)
                    put("weekdays", buildJsonArray {
                        (0..6).forEach { day -> if (task.weekdayMask and (1 shl day) != 0) add(JsonPrimitive(day)) }
                    })
                    task.targetMinutes?.let { put("targetMinutes", it) }
                    put("points", task.points)
                    task.reminderTime?.let { put("reminderTime", it) }
                })
            }
        }
        return "当前任务上下文 JSON：$taskJson。用户要求修改已有任务时，按用户明确提出的字段返回 updates，可修改 title、note、scheduleType、weekdays、targetMinutes、points、reminderTime；未要求改动的字段不要输出。返回 updates 表示修改现有任务，绝对不要用新建任务代替。"
    }

    private fun interviewModePrompt(): String = when (_state.value.interviewMode) {
        InterviewMode.USER_IDEA -> "访谈模式：用户直接描述计划想法。把用户明确要求当作硬约束，尽可能直接生成计划；只有缺少必要信息时才追问。"
        InterviewMode.AI_GUIDED -> "访谈模式：用户希望 AI 通过提问梳理。按需提问，不限制问题总数；不要重复询问用户已经说明的信息。"
        null -> "访谈模式尚未选择。先询问用户选择哪种方式，不能自行假设。"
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
        private const val MAX_SAVED_MESSAGES = 200
        private const val DRAFT_SAVE_DEBOUNCE_MILLIS = 250L
        private const val DRAFT_FORMAT_VERSION = 1
    }
}

private fun InterviewUiState.isModeChoice(context: Context): Boolean {
    val opening = messages.singleOrNull() ?: return false
    return !opening.isUser && opening.options == listOf(
        context.getString(R.string.ai_interview_mode_own_idea),
        context.getString(R.string.ai_interview_mode_guided),
    )
}
