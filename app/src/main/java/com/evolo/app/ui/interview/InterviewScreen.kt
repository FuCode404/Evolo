package com.evolo.app.ui.interview

import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.evolo.app.R
import com.evolo.app.data.db.ScheduleType
import com.evolo.app.ui.theme.EvoloCorner
import com.evolo.app.ui.theme.EvoloTheme
import com.evolo.app.ui.theme.EvoloSpacing
import com.evolo.app.ui.theme.LocalMotionEnabled
import com.evolo.app.ui.theme.Motion
import com.evolo.app.ui.theme.pressScale
import com.evolo.app.ui.theme.rememberPressScaleInteractionSource
import com.evolo.app.ui.theme.ThinkingDots
import com.evolo.app.ui.theme.enterQuietly
import com.evolo.app.ui.theme.screenContentPadding
import com.evolo.app.ui.components.EvoloCard
import com.evolo.app.ui.components.EvoloPrimaryButton
import com.evolo.app.ui.components.EvoloSegmented
import com.evolo.app.ui.components.EvoloTextButton
import com.evolo.app.ui.components.EvoloTextField
import com.evolo.app.ui.components.EvoloTimeField
import com.evolo.app.ui.components.validateTaskEditor
import com.evolo.app.domain.ai.TaskUpdateField
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.imePadding

@Composable
fun InterviewScreen(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: InterviewViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    Column(
        modifier = Modifier.fillMaxSize().padding(screenContentPadding()).imePadding(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val interactionSource = rememberPressScaleInteractionSource()
            IconButton(onClick = onBack, modifier = Modifier.pressScale(interactionSource), interactionSource = interactionSource) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.back))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(EvoloSpacing.xs)) {
                Text(stringResource(if (state.preview == null) R.string.ai_interview_title else R.string.ai_plan_preview), style = EvoloTheme.typography.title)
            }
            if (state.messages.isNotEmpty() || state.preview != null) {
                EvoloTextButton(stringResource(R.string.ai_new_conversation), viewModel::requestNewConversation)
            }
        }

        val preview = state.preview
        if (preview == null) {
            ChatContent(state, viewModel, onOpenSettings)
        } else {
            PlanPreviewContent(state, preview, viewModel)
        }
    }
    if (state.newConversationConfirmationPending) {
        AlertDialog(
            onDismissRequest = viewModel::cancelNewConversation,
            title = { Text(stringResource(R.string.new_interview_confirm_title), style = EvoloTheme.typography.title) },
            text = { Text(stringResource(R.string.new_interview_confirm_body), style = EvoloTheme.typography.body) },
            confirmButton = { EvoloPrimaryButton(stringResource(R.string.ai_new_conversation), viewModel::confirmNewConversation) },
            dismissButton = { EvoloTextButton(stringResource(R.string.cancel), viewModel::cancelNewConversation) },
            containerColor = EvoloTheme.colors.surface,
        )
    }
}

@Composable
private fun ColumnScope.ChatContent(
    state: InterviewUiState,
    viewModel: InterviewViewModel,
    onOpenSettings: () -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(state.messages.size, state.isLoading) {
        val targetIndex = (state.messages.size + (if (state.isLoading) 1 else 0) - 1).coerceAtLeast(0)
        listState.animateScrollToItem(targetIndex)
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(bottom = EvoloSpacing.md),
        verticalArrangement = Arrangement.spacedBy(EvoloSpacing.md),
    ) {
        items(state.messages, key = InterviewMessage::id) { message ->
            ChatBubble(message, viewModel::sendAnswer)
        }
        if (state.isLoading) {
            item { ThinkingDots(stringResource(R.string.ai_thinking)) }
        }
    }
    state.errorMessage?.let { error ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(stringResource(error), modifier = Modifier.weight(1f), color = EvoloTheme.colors.inkSecondary)
            EvoloTextButton(
                text = stringResource(if (error == R.string.ai_config_required) R.string.ai_open_settings else R.string.ai_retry),
                onClick = if (error == R.string.ai_config_required) onOpenSettings else viewModel::retry,
            )
        }
    }
    InterviewComposer(state.input, viewModel::updateInput, state.isLoading, viewModel::sendAnswer)
}

@Composable
private fun ChatBubble(message: InterviewMessage, onOption: (String) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().enterQuietly()) {
        val bubbleMaxWidth = maxWidth * if (message.isUser) 0.8f else 0.9f
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = if (message.isUser) Alignment.End else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(EvoloSpacing.sm),
        ) {
            EvoloCard(
                modifier = Modifier.widthIn(max = bubbleMaxWidth),
                containerColor = if (message.isUser) EvoloTheme.colors.ink else EvoloTheme.colors.surface,
                borderColor = if (message.isUser) null else EvoloTheme.colors.line,
                fillWidth = false,
            ) {
                Text(
                    if (message.isUser) message.text else normalizeChinesePunctuation(message.text),
                    modifier = Modifier.padding(EvoloSpacing.lg),
                    color = if (message.isUser) EvoloTheme.colors.background else EvoloTheme.colors.ink,
                    style = EvoloTheme.typography.body,
                )
            }
            if (!message.isUser && message.options.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(EvoloSpacing.sm), verticalArrangement = Arrangement.spacedBy(EvoloSpacing.xs)) {
                    message.options.forEach { option ->
                        val interactionSource = rememberPressScaleInteractionSource()
                        Box(
                            Modifier.defaultMinSize(minHeight = 40.dp)
                                .border(1.dp, EvoloTheme.colors.line, CircleShape)
                                .pressScale(interactionSource)
                                .clickable(interactionSource = interactionSource, indication = null, onClick = { onOption(option) })
                                .padding(horizontal = EvoloSpacing.md, vertical = EvoloSpacing.sm),
                            contentAlignment = Alignment.Center,
                        ) { Text(normalizeChinesePunctuation(option), style = EvoloTheme.typography.labelMedium, color = EvoloTheme.colors.ink) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.PlanPreviewContent(
    state: InterviewUiState,
    preview: InterviewPlanPreview,
    viewModel: InterviewViewModel,
) {
    LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(bottom = EvoloSpacing.xxl),
        verticalArrangement = Arrangement.spacedBy(EvoloSpacing.md),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.ai_plan_summary), style = EvoloTheme.typography.labelLarge)
                Text(preview.summary, color = EvoloTheme.colors.inkSecondary)
            }
        }
        if (preview.needsFirstWeekLimitNotice) {
            item { Text(stringResource(R.string.ai_plan_first_week_limit), color = EvoloTheme.colors.inkSecondary) }
        }
        if (preview.updates.isNotEmpty()) {
            item { Text(stringResource(R.string.ai_existing_task_changes), style = EvoloTheme.typography.titleMedium) }
            itemsIndexed(preview.updates, key = { _, update -> "task_update_${update.taskId}" }) { index, update ->
                ExistingTaskUpdateCard(update, index, viewModel)
            }
        }
        itemsIndexed(preview.tasks, key = { index, _ -> "plan_task_$index" }) { index, task ->
                PlanTaskEditor(task, index, index in state.expandedTaskIndices, viewModel)
        }
        if (preview.rewards.isNotEmpty()) {
            item { Text(stringResource(R.string.ai_plan_rewards), style = EvoloTheme.typography.titleMedium) }
        }
        itemsIndexed(preview.rewards, key = { index, _ -> "plan_reward_$index" }) { index, reward ->
            PlanRewardEditor(reward, index, viewModel)
        }
    }
    state.errorMessage?.let { Text(stringResource(it), color = EvoloTheme.colors.inkSecondary) }
    EvoloPrimaryButton(
        text = stringResource(if (state.isAdopting) R.string.ai_plan_adopting else if (preview.updates.isNotEmpty()) R.string.ai_apply_task_updates else R.string.ai_plan_adopt),
        onClick = viewModel::adopt,
        modifier = Modifier.fillMaxWidth().padding(top = EvoloSpacing.sm),
        enabled = !state.isAdopting && (preview.tasks.any(EditablePlanTask::selected) || preview.updates.any(EditableTaskUpdate::selected)),
    )
}

@Composable
private fun ExistingTaskUpdateCard(update: EditableTaskUpdate, index: Int, viewModel: InterviewViewModel) {
    EvoloCard {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val interactionSource = rememberPressScaleInteractionSource()
            Checkbox(
                checked = update.selected,
                onCheckedChange = { viewModel.setTaskUpdateSelected(index, it) },
                modifier = Modifier.pressScale(interactionSource),
                interactionSource = interactionSource,
                colors = CheckboxDefaults.colors(
                    checkedColor = EvoloTheme.colors.ink,
                    uncheckedColor = EvoloTheme.colors.inkSecondary,
                    checkmarkColor = EvoloTheme.colors.background,
                ),
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(update.title, style = EvoloTheme.typography.body)
                update.changes.filterNot { it.field == TaskUpdateField.REMINDER }.forEach { change ->
                    val label = when (change.field) {
                        TaskUpdateField.TITLE -> stringResource(R.string.task_title)
                        TaskUpdateField.NOTE -> stringResource(R.string.task_note)
                        TaskUpdateField.SCHEDULE -> stringResource(R.string.task_schedule)
                        TaskUpdateField.MINUTES -> stringResource(R.string.task_minutes)
                        TaskUpdateField.POINTS -> stringResource(R.string.task_points)
                        TaskUpdateField.REMINDER -> stringResource(R.string.task_reminder)
                    }
                    Text(
                        stringResource(R.string.ai_task_change, label, updateChangeValue(change, change.oldValue), updateChangeValue(change, change.newValue)),
                        color = EvoloTheme.colors.inkSecondary,
                    )
                }
                if (update.reminderChanged) {
                    Text(
                        stringResource(R.string.ai_reminder_change, update.oldReminderTime ?: stringResource(R.string.not_set), update.reminderTime.ifBlank { stringResource(R.string.not_set) }),
                        color = EvoloTheme.colors.inkSecondary,
                    )
                    EvoloTimeField(
                        update.reminderTime,
                        { viewModel.setTaskUpdateTime(index, it) },
                        stringResource(R.string.task_reminder),
                        error = com.evolo.app.ui.components.reminderError(update.reminderTime)?.let { stringResource(it) },
                    )
                }
            }
        }
    }
}

@Composable
private fun updateChangeValue(change: EditableTaskChange, value: String): String = when (change.field) {
    TaskUpdateField.TITLE, TaskUpdateField.NOTE -> value.ifBlank { stringResource(R.string.not_set) }
    TaskUpdateField.MINUTES -> value.toIntOrNull()?.let { stringResource(R.string.task_minutes_value, it) } ?: stringResource(R.string.not_set)
    TaskUpdateField.POINTS -> value.toIntOrNull()?.let { stringResource(R.string.points_value, it) } ?: stringResource(R.string.not_set)
    TaskUpdateField.REMINDER -> value.ifBlank { stringResource(R.string.not_set) }
    TaskUpdateField.SCHEDULE -> {
        val parts = value.split('|', limit = 2)
        val scheduleType = parts.firstOrNull()
        val weekdaysMask = parts.getOrNull(1)?.toIntOrNull() ?: 0
        if (scheduleType == ScheduleType.DAILY.name) stringResource(R.string.schedule_daily)
        else {
            val labels = listOf(
                R.string.week_mon, R.string.week_tue, R.string.week_wed, R.string.week_thu,
                R.string.week_fri, R.string.week_sat, R.string.week_sun,
            )
            labels.mapIndexedNotNull { day, resource -> if (weekdaysMask and (1 shl day) != 0) stringResource(resource) else null }
                .joinToString("、")
                .ifBlank { stringResource(R.string.schedule_weekly) }
        }
    }
}

@Composable
private fun PlanTaskEditor(task: EditablePlanTask, index: Int, expanded: Boolean, viewModel: InterviewViewModel) {
    val scheduleLabel = if (task.scheduleType == ScheduleType.DAILY) stringResource(R.string.schedule_daily) else stringResource(R.string.schedule_weekly)
    val summary = stringResource(R.string.preview_task_summary, scheduleLabel, task.targetMinutes.ifBlank { "—" }, task.points.ifBlank { "—" })
    val errors = validateTaskEditor(task.title, task.scheduleType, task.weekdays, task.targetMinutes, task.points, task.reminderTime, requireMinutes = true)
    EvoloCard {
        Column(
            modifier = Modifier.fillMaxWidth()
                .animateContentSize(if (LocalMotionEnabled.current) Motion.standardSpec() else snap())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { viewModel.toggleTaskExpanded(index) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(EvoloSpacing.sm),
            ) {
                val selectionInteraction = rememberPressScaleInteractionSource()
                Checkbox(
                    checked = task.selected,
                    onCheckedChange = { viewModel.setTaskSelected(index, it) },
                    modifier = Modifier.pressScale(selectionInteraction),
                    interactionSource = selectionInteraction,
                    colors = CheckboxDefaults.colors(
                        checkedColor = EvoloTheme.colors.ink,
                        uncheckedColor = EvoloTheme.colors.inkSecondary,
                        checkmarkColor = EvoloTheme.colors.background,
                    ),
                )
                Column(Modifier.weight(1f)) {
                    Text(task.title, style = EvoloTheme.typography.titleMedium, color = EvoloTheme.colors.ink)
                    if (!expanded) Text(summary, style = EvoloTheme.typography.caption, color = EvoloTheme.colors.inkSecondary)
                }
            }
            if (expanded) {
            EvoloTextField(task.title, { viewModel.setTaskTitle(index, it) }, stringResource(R.string.task_title),
                supportingText = errors.title?.let { stringResource(it) }, isError = errors.title != null)
            EvoloTextField(task.note, { viewModel.setTaskNote(index, it) }, stringResource(R.string.task_note))
            EvoloSegmented(
                listOf(stringResource(R.string.schedule_daily), stringResource(R.string.schedule_weekly)),
                if (task.scheduleType == ScheduleType.DAILY) 0 else 1,
                { viewModel.setTaskSchedule(index, if (it == 0) ScheduleType.DAILY else ScheduleType.WEEKDAYS) },
            )
            if (task.scheduleType == ScheduleType.WEEKDAYS) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    WEEKDAY_LABELS.forEachIndexed { day, label ->
                        val interactionSource = rememberPressScaleInteractionSource()
                        FilterChip(
                            selected = day in task.weekdays,
                            onClick = { viewModel.toggleWeekday(index, day) },
                            modifier = Modifier.pressScale(interactionSource),
                            interactionSource = interactionSource,
                            label = { Text(stringResource(label)) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = EvoloTheme.colors.surface,
                                labelColor = EvoloTheme.colors.inkSecondary,
                                selectedContainerColor = EvoloTheme.colors.ink,
                                selectedLabelColor = EvoloTheme.colors.background,
                            ),
                        )
                    }
                }
            }
            EvoloTextField(task.targetMinutes, { viewModel.setTaskMinutes(index, it) }, stringResource(R.string.task_minutes), suffix = stringResource(R.string.minutes_suffix),
                supportingText = errors.minutes?.let { stringResource(it) }, isError = errors.minutes != null)
            EvoloTextField(task.points, { viewModel.setTaskPoints(index, it) }, stringResource(R.string.task_points), suffix = stringResource(R.string.points_unit),
                supportingText = errors.points?.let { stringResource(it) }, isError = errors.points != null)
            EvoloTimeField(
                task.reminderTime,
                { viewModel.setTaskReminder(index, it) },
                stringResource(R.string.task_reminder),
                error = com.evolo.app.ui.components.reminderError(task.reminderTime)?.let { stringResource(it) },
            )
            }
        }
    }
}

@Composable
private fun PlanRewardEditor(reward: EditablePlanReward, index: Int, viewModel: InterviewViewModel) {
    EvoloCard {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val interactionSource = rememberPressScaleInteractionSource()
            Checkbox(
                checked = reward.selected,
                onCheckedChange = { viewModel.setRewardSelected(index, it) },
                modifier = Modifier.pressScale(interactionSource),
                interactionSource = interactionSource,
                colors = CheckboxDefaults.colors(
                    checkedColor = EvoloTheme.colors.ink,
                    uncheckedColor = EvoloTheme.colors.inkSecondary,
                    checkmarkColor = EvoloTheme.colors.background,
                ),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(EvoloSpacing.sm)) {
                EvoloTextField(reward.name, { viewModel.setRewardName(index, it) }, stringResource(R.string.reward_name))
                EvoloTextField(reward.cost, { viewModel.setRewardCost(index, it) }, stringResource(R.string.ai_plan_reward_cost), suffix = stringResource(R.string.points_unit))
            }
        }
    }
}

private val WEEKDAY_LABELS = listOf(
    R.string.week_mon,
    R.string.week_tue,
    R.string.week_wed,
    R.string.week_thu,
    R.string.week_fri,
    R.string.week_sat,
    R.string.week_sun,
)
