package com.evolo.app.ui.plan

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.evolo.app.R
import com.evolo.app.data.db.ScheduleType
import com.evolo.app.data.db.TaskEntity
import com.evolo.app.ui.theme.EvoloCorner
import com.evolo.app.ui.theme.EvoloTheme
import com.evolo.app.ui.theme.pressScale
import com.evolo.app.ui.theme.rememberPressScaleInteractionSource
import java.time.LocalTime

private val weekdayLabels = listOf(
    R.string.week_mon,
    R.string.week_tue,
    R.string.week_wed,
    R.string.week_thu,
    R.string.week_fri,
    R.string.week_sat,
    R.string.week_sun,
)

@Composable
fun PlanScreen(
    onStartInterview: () -> Unit,
    viewModel: PlanViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val message by viewModel.message.collectAsState()
    val displayedMessage = message?.let { stringResource(it) }
    val snackbarHostState = remember { SnackbarHostState() }
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var showTaskDialog by remember { mutableStateOf(false) }

    LaunchedEffect(displayedMessage) {
        displayedMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(stringResource(R.string.tab_plan), style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val aiInteraction = rememberPressScaleInteractionSource()
                OutlinedButton(
                    onClick = onStartInterview,
                    modifier = Modifier.pressScale(aiInteraction),
                    interactionSource = aiInteraction,
                    shape = EvoloCorner.Control,
                    border = BorderStroke(1.dp, EvoloTheme.colors.line),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = EvoloTheme.colors.ink),
                ) { Text(stringResource(R.string.ai_plan)) }
                val addInteraction = rememberPressScaleInteractionSource()
                IconButton(
                    onClick = { editingTask = null; showTaskDialog = true },
                    modifier = Modifier.pressScale(addInteraction),
                    interactionSource = addInteraction,
                ) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.task_add))
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        if (state.tasks.isEmpty() && !state.isLoading) {
            Text(stringResource(R.string.task_empty), color = EvoloTheme.colors.inkSecondary)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(state.tasks, key = TaskEntity::id) { task ->
                    Box(Modifier.animateItem()) {
                    TaskPlanCard(
                        task = task,
                        onEdit = { editingTask = task; showTaskDialog = true },
                        onArchive = { viewModel.archive(task.id) },
                        onMoveUp = { viewModel.move(task.id, -1) },
                        onMoveDown = { viewModel.move(task.id, 1) },
                    )
                    }
                }
            }
        }
    }

    SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.align(Alignment.BottomCenter),
    )
    }

    if (showTaskDialog) {
        TaskEditorDialog(
            task = editingTask,
            onDismiss = { showTaskDialog = false },
            onSave = { title, note, schedule, weekdays, minutes, points, reminder ->
                viewModel.save(editingTask?.id, title, note, schedule, weekdays, minutes, points, reminder)
                showTaskDialog = false
            },
        )
    }
}

@Composable
private fun TaskPlanCard(
    task: TaskEntity,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    val schedule = if (task.scheduleType == ScheduleType.DAILY) {
        stringResource(R.string.schedule_daily)
    } else {
        listOf(
            if (task.weekdayMask and 1 != 0) stringResource(R.string.week_mon) else null,
            if (task.weekdayMask and 2 != 0) stringResource(R.string.week_tue) else null,
            if (task.weekdayMask and 4 != 0) stringResource(R.string.week_wed) else null,
            if (task.weekdayMask and 8 != 0) stringResource(R.string.week_thu) else null,
            if (task.weekdayMask and 16 != 0) stringResource(R.string.week_fri) else null,
            if (task.weekdayMask and 32 != 0) stringResource(R.string.week_sat) else null,
            if (task.weekdayMask and 64 != 0) stringResource(R.string.week_sun) else null,
        ).filterNotNull().joinToString("、")
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = EvoloCorner.Card,
        colors = CardDefaults.cardColors(containerColor = EvoloTheme.colors.surface),
        border = BorderStroke(1.dp, EvoloTheme.colors.line),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(task.title, style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(3.dp))
                    val minuteText = task.targetMinutes?.let { stringResource(R.string.task_minutes_value, it) }
                    val pointsText = stringResource(R.string.points_value, task.points)
                    val details = listOfNotNull(schedule, minuteText, pointsText).joinToString(" · ")
                    Text(details, style = MaterialTheme.typography.labelSmall, color = EvoloTheme.colors.inkSecondary)
                }
                val editInteraction = rememberPressScaleInteractionSource()
                IconButton(onClick = onEdit, modifier = Modifier.pressScale(editInteraction), interactionSource = editInteraction) {
                    Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.task_edit))
                }
            }
            Row(modifier = Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                val moveUpInteraction = rememberPressScaleInteractionSource()
                IconButton(onClick = onMoveUp, modifier = Modifier.pressScale(moveUpInteraction), interactionSource = moveUpInteraction) {
                    Icon(Icons.Filled.ArrowUpward, contentDescription = stringResource(R.string.move_up))
                }
                val moveDownInteraction = rememberPressScaleInteractionSource()
                IconButton(onClick = onMoveDown, modifier = Modifier.pressScale(moveDownInteraction), interactionSource = moveDownInteraction) {
                    Icon(Icons.Filled.ArrowDownward, contentDescription = stringResource(R.string.move_down))
                }
                val archiveInteraction = rememberPressScaleInteractionSource()
                TextButton(onClick = onArchive, modifier = Modifier.pressScale(archiveInteraction), interactionSource = archiveInteraction) {
                    Icon(Icons.Filled.Archive, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                    Text(stringResource(R.string.archive))
                }
            }
        }
    }
}

@Composable
private fun TaskEditorDialog(
    task: TaskEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, ScheduleType, Set<Int>, Int?, Int, String) -> Unit,
) {
    var title by remember(task?.id) { mutableStateOf(task?.title.orEmpty()) }
    var note by remember(task?.id) { mutableStateOf(task?.note.orEmpty()) }
    var schedule by remember(task?.id) { mutableStateOf(task?.scheduleType ?: ScheduleType.DAILY) }
    var weekdays by remember(task?.id) {
        mutableStateOf((0..6).filterTo(mutableSetOf()) { task == null || task.weekdayMask and (1 shl it) != 0 })
    }
    var minutes by remember(task?.id) { mutableStateOf(task?.targetMinutes?.toString().orEmpty()) }
    var points by remember(task?.id) { mutableStateOf(task?.points?.toString() ?: "10") }
    var reminder by remember(task?.id) { mutableStateOf(task?.reminderTime.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (task == null) R.string.task_add else R.string.task_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text(stringResource(R.string.task_title)) }, singleLine = true)
                OutlinedTextField(note, { note = it }, label = { Text(stringResource(R.string.task_note)) }, minLines = 2)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val dailyInteraction = rememberPressScaleInteractionSource()
                    RadioButton(selected = schedule == ScheduleType.DAILY, onClick = { schedule = ScheduleType.DAILY }, modifier = Modifier.pressScale(dailyInteraction), interactionSource = dailyInteraction)
                    Text(stringResource(R.string.schedule_daily))
                    Spacer(Modifier.width(8.dp))
                    val weekdaysInteraction = rememberPressScaleInteractionSource()
                    RadioButton(selected = schedule == ScheduleType.WEEKDAYS, onClick = { schedule = ScheduleType.WEEKDAYS }, modifier = Modifier.pressScale(weekdaysInteraction), interactionSource = weekdaysInteraction)
                    Text(stringResource(R.string.schedule_weekly))
                }
                if (schedule == ScheduleType.WEEKDAYS) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        weekdayLabels.forEachIndexed { day, label ->
                            val interactionSource = rememberPressScaleInteractionSource()
                            FilterChip(
                                selected = day in weekdays,
                                onClick = {
                                    weekdays = weekdays.toMutableSet().apply {
                                        if (!add(day)) remove(day)
                                    }
                                },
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
                        value = minutes,
                        onValueChange = { minutes = it.filter(Char::isDigit).take(3) },
                        label = { Text(stringResource(R.string.task_minutes)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = points,
                        onValueChange = { points = it.filter(Char::isDigit).take(2) },
                        label = { Text(stringResource(R.string.task_points)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = reminder,
                    onValueChange = { reminder = it.filter { ch -> ch.isDigit() || ch == ':' }.take(5) },
                    label = { Text(stringResource(R.string.task_reminder)) },
                    placeholder = { Text(stringResource(R.string.time_example_reminder)) },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            val saveInteraction = rememberPressScaleInteractionSource()
            TextButton(
                onClick = {
                    val normalizedReminder = reminder.trim().takeIf(String::isNotEmpty)?.let {
                        runCatching { LocalTime.parse(it).toString().take(5) }.getOrDefault(it)
                    }.orEmpty()
                    onSave(title, note, schedule, weekdays, minutes.toIntOrNull(), points.toIntOrNull() ?: 10, normalizedReminder)
                },
                modifier = Modifier.pressScale(saveInteraction),
                interactionSource = saveInteraction,
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            val cancelInteraction = rememberPressScaleInteractionSource()
            TextButton(onClick = onDismiss, modifier = Modifier.pressScale(cancelInteraction), interactionSource = cancelInteraction) { Text(stringResource(R.string.cancel)) }
        },
        containerColor = EvoloTheme.colors.surface,
    )
}
