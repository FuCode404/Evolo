package com.evolo.app.ui.plan

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.evolo.app.ui.theme.EvoloSpacing
import com.evolo.app.ui.theme.LocalMotionEnabled
import com.evolo.app.ui.theme.Motion
import com.evolo.app.ui.theme.pressScale
import com.evolo.app.ui.theme.rememberPressScaleInteractionSource
import com.evolo.app.ui.theme.screenContentPadding
import com.evolo.app.ui.components.EvoloCard
import com.evolo.app.ui.components.EvoloPageHeader
import com.evolo.app.ui.components.EvoloAddButton
import com.evolo.app.ui.components.EvoloDropdownMenu
import com.evolo.app.ui.components.EvoloDropdownMenuItem
import com.evolo.app.ui.components.EvoloPrimaryButton
import com.evolo.app.ui.components.EvoloSecondaryButton
import com.evolo.app.ui.components.EvoloSegmented
import com.evolo.app.ui.components.EvoloSectionTitle
import com.evolo.app.ui.components.EvoloTextButton
import com.evolo.app.ui.components.EvoloTextField
import com.evolo.app.ui.components.EvoloTimeField
import com.evolo.app.ui.components.validateTaskEditor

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
    val saving by viewModel.saving.collectAsState()
    val displayedMessage = message?.let { stringResource(it) }
    val snackbarHostState = remember { SnackbarHostState() }
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var showTaskDialog by remember { mutableStateOf(false) }
    var sortingMode by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.tasks.size) {
        if (state.tasks.size <= 1) sortingMode = false
    }

    LaunchedEffect(displayedMessage) {
        displayedMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.archivedTasks.collect { taskId ->
            if (snackbarHostState.showSnackbar(context.getString(R.string.archived), context.getString(R.string.undo)) == SnackbarResult.ActionPerformed) {
                viewModel.restore(taskId)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = screenContentPadding(),
            verticalArrangement = Arrangement.spacedBy(EvoloSpacing.md),
        ) {
            item(key = "plan-header") {
                EvoloPageHeader(stringResource(R.string.tab_plan), modifier = Modifier.padding(bottom = EvoloSpacing.xl)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(EvoloSpacing.xs), verticalAlignment = Alignment.CenterVertically) {
                        EvoloSecondaryButton(stringResource(R.string.ai_plan), onStartInterview)
                        if (state.tasks.size > 1) EvoloTextButton(
                            stringResource(if (sortingMode) R.string.sort_done else R.string.sort_tasks),
                            { sortingMode = !sortingMode },
                        )
                        EvoloAddButton(stringResource(R.string.task_add)) { editingTask = null; showTaskDialog = true }
                    }
                }
            }
            if (state.tasks.isEmpty() && !state.isLoading) {
                item(key = "plan-empty") {
                    Text(stringResource(R.string.task_empty), color = EvoloTheme.colors.inkSecondary)
                }
            } else {
                items(state.tasks, key = TaskEntity::id) { task ->
                    Box(Modifier.animateItem()) {
                        TaskPlanCard(
                            task = task,
                            onEdit = { editingTask = task; showTaskDialog = true },
                            onArchive = { viewModel.archive(task.id) },
                            sortingMode = sortingMode,
                            canMoveUp = task.id != state.tasks.firstOrNull()?.id,
                            canMoveDown = task.id != state.tasks.lastOrNull()?.id,
                            onMoveUp = { viewModel.move(task.id, -1) },
                            onMoveDown = { viewModel.move(task.id, 1) },
                        )
                    }
                }
            }
        }
    SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.align(Alignment.BottomCenter).imePadding(),
    )
    }

    if (showTaskDialog) {
        TaskEditorSheet(
            task = editingTask,
            saving = saving,
            onDismiss = { if (!saving) showTaskDialog = false },
            onSave = { title, note, schedule, weekdays, minutes, points, reminder ->
                viewModel.save(editingTask?.id, title, note, schedule, weekdays, minutes, points, reminder) { success ->
                    if (success) showTaskDialog = false
                }
            },
        )
    }
}

@Composable
private fun TaskPlanCard(
    task: TaskEntity,
    sortingMode: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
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
    EvoloCard(onClick = if (sortingMode) null else onEdit) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = EvoloSpacing.lg, vertical = EvoloSpacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(task.title, style = EvoloTheme.typography.headline, color = EvoloTheme.colors.ink)
                    Spacer(Modifier.height(EvoloSpacing.xs))
                    val minuteText = task.targetMinutes?.let { stringResource(R.string.task_minutes_value, it) }
                    val pointsText = stringResource(R.string.points_earned_short, task.points)
                    val reminderText = task.reminderTime?.let { stringResource(R.string.task_reminder_at, it) }
                    val details = listOfNotNull(schedule, minuteText, pointsText).joinToString(" · ")
                    Text(details, style = EvoloTheme.typography.caption, color = EvoloTheme.colors.inkSecondary)
                    reminderText?.let { Text(it, style = EvoloTheme.typography.caption, color = EvoloTheme.colors.inkSecondary) }
                }
                if (sortingMode) {
                    Column {
                        val upInteraction = rememberPressScaleInteractionSource()
                        IconButton(onClick = onMoveUp, enabled = canMoveUp, modifier = Modifier.pressScale(upInteraction), interactionSource = upInteraction) {
                            Icon(Icons.Outlined.ArrowUpward, contentDescription = stringResource(R.string.move_up))
                        }
                        val downInteraction = rememberPressScaleInteractionSource()
                        IconButton(onClick = onMoveDown, enabled = canMoveDown, modifier = Modifier.pressScale(downInteraction), interactionSource = downInteraction) {
                            Icon(Icons.Outlined.ArrowDownward, contentDescription = stringResource(R.string.move_down))
                        }
                    }
                } else {
                    Box {
                        val menuInteraction = rememberPressScaleInteractionSource()
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.pressScale(menuInteraction),
                            interactionSource = menuInteraction,
                        ) { Icon(Icons.Outlined.MoreHoriz, contentDescription = stringResource(R.string.task_options)) }
                        EvoloDropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            EvoloDropdownMenuItem(stringResource(R.string.archive), {
                                menuExpanded = false
                                onArchive()
                            }, leadingIcon = { Icon(Icons.Outlined.Archive, contentDescription = null) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun TaskEditorSheet(
    task: TaskEntity?,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, ScheduleType, Set<Int>, Int?, Int, String) -> Unit,
) {
    var title by rememberSaveable(task?.id) { mutableStateOf(task?.title.orEmpty()) }
    var note by rememberSaveable(task?.id) { mutableStateOf(task?.note.orEmpty()) }
    var schedule by rememberSaveable(task?.id) { mutableStateOf(task?.scheduleType ?: ScheduleType.DAILY) }
    var weekdays by rememberSaveable(task?.id) {
        mutableStateOf((0..6).filterTo(mutableSetOf()) {
            task?.scheduleType == ScheduleType.WEEKDAYS && task.weekdayMask and (1 shl it) != 0
        })
    }
    var minutes by rememberSaveable(task?.id) { mutableStateOf(task?.targetMinutes?.toString().orEmpty()) }
    var points by rememberSaveable(task?.id) { mutableStateOf(task?.points?.toString() ?: "10") }
    var reminder by rememberSaveable(task?.id) { mutableStateOf(task?.reminderTime.orEmpty()) }
    var hasEdited by rememberSaveable(task?.id) { mutableStateOf(false) }
    val errors = validateTaskEditor(title, schedule, weekdays, minutes, points, reminder)
    val visibleErrors = hasEdited
    val motionEnabled = LocalMotionEnabled.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = EvoloTheme.colors.surface,
        contentWindowInsets = { androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0) },
    ) {
        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = EvoloSpacing.xl, vertical = EvoloSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(EvoloSpacing.md),
        ) {
            Text(stringResource(if (task == null) R.string.task_add else R.string.task_edit), style = EvoloTheme.typography.title)
            EvoloTextField(title, { title = it; hasEdited = true }, stringResource(R.string.task_title), enabled = !saving,
                supportingText = errors.title?.takeIf { visibleErrors }?.let { stringResource(it) }, isError = visibleErrors && errors.title != null)
            EvoloTextField(note, { note = it; hasEdited = true }, stringResource(R.string.task_note), enabled = !saving, singleLine = false, minLines = 2)
            EvoloSegmented(
                options = listOf(stringResource(R.string.schedule_daily), stringResource(R.string.schedule_weekly)),
                selectedIndex = if (schedule == ScheduleType.DAILY) 0 else 1,
                onSelected = { if (!saving) { schedule = if (it == 0) ScheduleType.DAILY else ScheduleType.WEEKDAYS; hasEdited = true } },
            )
            AnimatedVisibility(
                schedule == ScheduleType.WEEKDAYS,
                enter = if (motionEnabled) expandVertically(Motion.standardSpec()) + fadeIn(Motion.Fade) else EnterTransition.None,
                exit = if (motionEnabled) shrinkVertically(Motion.standardSpec()) + fadeOut(Motion.Fade) else ExitTransition.None,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(EvoloSpacing.xs)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(EvoloSpacing.xs), verticalArrangement = Arrangement.spacedBy(EvoloSpacing.xs)) {
                    weekdayLabels.forEachIndexed { day, label ->
                        val selected = day in weekdays
                        val interaction = rememberPressScaleInteractionSource()
                        Box(
                            Modifier.defaultMinSize(minHeight = 48.dp).clip(RoundedCornerShape(24.dp))
                                .then(if (selected) Modifier.background(EvoloTheme.colors.ink) else Modifier.border(1.dp, EvoloTheme.colors.line, RoundedCornerShape(24.dp)))
                                .pressScale(interaction)
                                .clickable(enabled = !saving, interactionSource = interaction, indication = null) {
                                    weekdays = weekdays.toMutableSet().apply { if (!add(day)) remove(day) }
                                    hasEdited = true
                                }
                                .padding(horizontal = EvoloSpacing.md),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(stringResource(label), style = EvoloTheme.typography.labelMedium, color = if (selected) EvoloTheme.colors.background else EvoloTheme.colors.inkSecondary)
                        }
                    }
                }
                errors.weekdays?.takeIf { visibleErrors }?.let { Text(stringResource(it), style = EvoloTheme.typography.caption, color = EvoloTheme.colors.inkSecondary) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(EvoloSpacing.md)) {
                EvoloTextField(minutes, { minutes = it.filter(Char::isDigit).take(3); hasEdited = true }, stringResource(R.string.task_minutes),
                    modifier = Modifier.weight(1f), enabled = !saving, suffix = stringResource(R.string.minutes_suffix),
                    supportingText = errors.minutes?.takeIf { visibleErrors }?.let { stringResource(it) }, isError = visibleErrors && errors.minutes != null)
                EvoloTextField(points, { points = it.filter(Char::isDigit).take(2); hasEdited = true }, stringResource(R.string.task_points),
                    modifier = Modifier.weight(1f), enabled = !saving, suffix = stringResource(R.string.points_unit),
                    supportingText = errors.points?.takeIf { visibleErrors }?.let { stringResource(it) }, isError = visibleErrors && errors.points != null)
            }
            EvoloTimeField(reminder, { reminder = it; hasEdited = true }, stringResource(R.string.task_reminder), enabled = !saving,
                error = errors.reminder?.takeIf { visibleErrors }?.let { stringResource(it) })
                    Row(horizontalArrangement = Arrangement.spacedBy(EvoloSpacing.sm)) {
                        EvoloPrimaryButton(
                            stringResource(R.string.save),
                            onClick = {
                                if (errors.isValid && !saving) {
                                    onSave(title, note, schedule, weekdays, minutes.toIntOrNull(), points.toInt(), reminder)
                                }
                            },
                            modifier = Modifier.weight(1f),
                            enabled = errors.isValid && !saving,
                        )
                        EvoloTextButton(stringResource(R.string.cancel), onDismiss, enabled = !saving)
                    }
        }
    }
}
