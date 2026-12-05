package com.evolo.app.ui.interview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.evolo.app.R
import com.evolo.app.data.db.ScheduleType
import com.evolo.app.ui.theme.EvoloCorner
import com.evolo.app.ui.theme.EvoloTheme
import com.evolo.app.ui.theme.pressScale
import com.evolo.app.ui.theme.rememberPressScaleInteractionSource
import com.evolo.app.ui.theme.ThinkingDots
import com.evolo.app.ui.theme.enterQuietly
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.imePadding

@Composable
fun InterviewScreen(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onAdopted: () -> Unit,
    viewModel: InterviewViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(state.adopted) {
        if (state.adopted) onAdopted()
    }

    Column(
        modifier = Modifier.fillMaxSize().imePadding().padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val interactionSource = rememberPressScaleInteractionSource()
            IconButton(onClick = onBack, modifier = Modifier.pressScale(interactionSource), interactionSource = interactionSource) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
            Text(
                stringResource(if (state.preview == null) R.string.ai_interview_title else R.string.ai_plan_preview),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
            )
            if (state.messages.isNotEmpty() || state.preview != null) {
                val newConversationInteraction = rememberPressScaleInteractionSource()
                TextButton(
                    onClick = viewModel::startNewConversation,
                    modifier = Modifier.pressScale(newConversationInteraction),
                    interactionSource = newConversationInteraction,
                ) { Text(stringResource(R.string.ai_new_conversation)) }
            }
        }

        val preview = state.preview
        if (preview == null) {
            ChatContent(state, viewModel, onOpenSettings)
        } else {
            PlanPreviewContent(state, preview, viewModel)
        }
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
        if (listState.layoutInfo.totalItemsCount > 0) listState.scrollToItem(listState.layoutInfo.totalItemsCount - 1)
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.weight(1f).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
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
            val interactionSource = rememberPressScaleInteractionSource()
            TextButton(
                onClick = if (error == R.string.ai_config_required) onOpenSettings else viewModel::retry,
                modifier = Modifier.pressScale(interactionSource),
                interactionSource = interactionSource,
            ) {
                Text(stringResource(if (error == R.string.ai_config_required) R.string.ai_open_settings else R.string.ai_retry))
            }
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = state.input,
            onValueChange = viewModel::updateInput,
            modifier = Modifier.weight(1f),
            placeholder = { Text(stringResource(R.string.ai_answer_placeholder)) },
            singleLine = true,
            enabled = !state.isLoading,
        )
        val interactionSource = rememberPressScaleInteractionSource()
        IconButton(
            onClick = viewModel::sendAnswer,
            modifier = Modifier.size(48.dp).pressScale(interactionSource),
            interactionSource = interactionSource,
            enabled = !state.isLoading && state.input.isNotBlank(),
        ) {
            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.ai_send))
        }
    }
}

@Composable
private fun ChatBubble(message: InterviewMessage, onOption: (String) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().enterQuietly(),
        shape = EvoloCorner.Card,
        colors = CardDefaults.cardColors(
            containerColor = if (message.isUser) EvoloTheme.colors.ink else EvoloTheme.colors.surface,
        ),
        border = if (message.isUser) null else BorderStroke(1.dp, EvoloTheme.colors.line),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                message.text,
                color = if (message.isUser) EvoloTheme.colors.background else EvoloTheme.colors.ink,
            )
            if (message.options.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    message.options.forEach { option ->
                        val interactionSource = rememberPressScaleInteractionSource()
                        FilterChip(
                            selected = false,
                            onClick = { onOption(option) },
                            modifier = Modifier.pressScale(interactionSource),
                            interactionSource = interactionSource,
                            label = { Text(option) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = EvoloTheme.colors.surface,
                                labelColor = EvoloTheme.colors.ink,
                                selectedContainerColor = EvoloTheme.colors.ink,
                                selectedLabelColor = EvoloTheme.colors.background,
                            ),
                        )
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
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.ai_plan_summary), style = MaterialTheme.typography.labelLarge)
                Text(preview.summary, color = EvoloTheme.colors.inkSecondary)
            }
        }
        if (preview.needsFirstWeekLimitNotice) {
            item { Text(stringResource(R.string.ai_plan_first_week_limit), color = EvoloTheme.colors.inkSecondary) }
        }
        if (preview.updates.isNotEmpty()) {
            item { Text(stringResource(R.string.ai_existing_task_changes), style = MaterialTheme.typography.titleMedium) }
            itemsIndexed(preview.updates, key = { _, update -> "task_update_${update.taskId}" }) { index, update ->
                ExistingTaskUpdateCard(update, index, viewModel)
            }
        }
        itemsIndexed(preview.tasks, key = { index, _ -> "plan_task_$index" }) { index, task ->
            PlanTaskEditor(task, index, viewModel)
        }
        if (preview.rewards.isNotEmpty()) {
            item { Text(stringResource(R.string.ai_plan_rewards), style = MaterialTheme.typography.titleMedium) }
        }
        itemsIndexed(preview.rewards, key = { index, _ -> "plan_reward_$index" }) { index, reward ->
            PlanRewardEditor(reward, index, viewModel)
        }
    }
    state.errorMessage?.let { Text(stringResource(it), color = EvoloTheme.colors.inkSecondary) }
    val interactionSource = rememberPressScaleInteractionSource()
    Button(
        onClick = viewModel::adopt,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).pressScale(interactionSource),
        interactionSource = interactionSource,
        enabled = !state.isAdopting && (preview.tasks.any(EditablePlanTask::selected) || preview.updates.any(EditableTaskUpdate::selected)),
        shape = EvoloCorner.Control,
        colors = ButtonDefaults.buttonColors(
            containerColor = EvoloTheme.colors.ink,
            contentColor = EvoloTheme.colors.background,
        ),
    ) {
        Text(stringResource(if (state.isAdopting) R.string.ai_plan_adopting else if (preview.updates.isNotEmpty()) R.string.ai_apply_task_updates else R.string.ai_plan_adopt))
    }
}

@Composable
private fun ExistingTaskUpdateCard(update: EditableTaskUpdate, index: Int, viewModel: InterviewViewModel) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = EvoloCorner.Card,
        colors = CardDefaults.cardColors(containerColor = EvoloTheme.colors.surface),
        border = BorderStroke(1.dp, EvoloTheme.colors.line),
    ) {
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
                Text(update.title, style = MaterialTheme.typography.bodyLarge)
                Text(
                    stringResource(R.string.ai_reminder_change, update.oldReminderTime ?: stringResource(R.string.not_set), update.reminderTime),
                    color = EvoloTheme.colors.inkSecondary,
                )
                OutlinedTextField(
                    value = update.reminderTime,
                    onValueChange = { viewModel.setTaskUpdateTime(index, it) },
                    label = { Text(stringResource(R.string.task_reminder)) },
                    singleLine = true,
                )
            }
        }
    }
}

@Composable
private fun PlanTaskEditor(task: EditablePlanTask, index: Int, viewModel: InterviewViewModel) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = EvoloCorner.Card,
        colors = CardDefaults.cardColors(containerColor = EvoloTheme.colors.surface),
        border = BorderStroke(1.dp, EvoloTheme.colors.line),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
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
                OutlinedTextField(
                    value = task.title,
                    onValueChange = { viewModel.setTaskTitle(index, it) },
                    modifier = Modifier.weight(1f),
                    label = { Text(stringResource(R.string.task_title)) },
                    singleLine = true,
                )
            }
            OutlinedTextField(
                value = task.note,
                onValueChange = { viewModel.setTaskNote(index, it) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.task_note)) },
                singleLine = true,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                val dailyInteraction = rememberPressScaleInteractionSource()
                RadioButton(
                    selected = task.scheduleType == ScheduleType.DAILY,
                    onClick = { viewModel.setTaskSchedule(index, ScheduleType.DAILY) },
                    modifier = Modifier.pressScale(dailyInteraction),
                    interactionSource = dailyInteraction,
                )
                Text(stringResource(R.string.schedule_daily))
                Spacer(Modifier.width(8.dp))
                val weeklyInteraction = rememberPressScaleInteractionSource()
                RadioButton(
                    selected = task.scheduleType == ScheduleType.WEEKDAYS,
                    onClick = { viewModel.setTaskSchedule(index, ScheduleType.WEEKDAYS) },
                    modifier = Modifier.pressScale(weeklyInteraction),
                    interactionSource = weeklyInteraction,
                )
                Text(stringResource(R.string.schedule_weekly))
            }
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = task.targetMinutes,
                    onValueChange = { viewModel.setTaskMinutes(index, it) },
                    modifier = Modifier.weight(1f),
                    label = { Text(stringResource(R.string.task_minutes)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = task.points,
                    onValueChange = { viewModel.setTaskPoints(index, it) },
                    modifier = Modifier.weight(1f),
                    label = { Text(stringResource(R.string.task_points)) },
                    singleLine = true,
                )
            }
            OutlinedTextField(
                value = task.reminderTime,
                onValueChange = { viewModel.setTaskReminder(index, it) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.task_reminder)) },
                placeholder = { Text(stringResource(R.string.time_example_reminder)) },
                singleLine = true,
            )
        }
    }
}

@Composable
private fun PlanRewardEditor(reward: EditablePlanReward, index: Int, viewModel: InterviewViewModel) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = EvoloCorner.Card,
        colors = CardDefaults.cardColors(containerColor = EvoloTheme.colors.surface),
        border = BorderStroke(1.dp, EvoloTheme.colors.line),
    ) {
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
            OutlinedTextField(
                value = reward.name,
                onValueChange = { viewModel.setRewardName(index, it) },
                modifier = Modifier.weight(1f),
                label = { Text(stringResource(R.string.reward_name)) },
                singleLine = true,
            )
            OutlinedTextField(
                value = reward.cost,
                onValueChange = { viewModel.setRewardCost(index, it) },
                modifier = Modifier.weight(1f),
                label = { Text(stringResource(R.string.ai_plan_reward_cost)) },
                singleLine = true,
            )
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
