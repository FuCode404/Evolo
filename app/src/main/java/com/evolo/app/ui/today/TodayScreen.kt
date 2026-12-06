package com.evolo.app.ui.today
import com.evolo.app.ui.components.EvoloTag
import com.evolo.app.ui.theme.enterQuietly
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.evolo.app.R
import com.evolo.app.data.db.CheckInStatus
import com.evolo.app.ui.theme.EvoloTheme
import com.evolo.app.ui.theme.EvoloSpacing
import com.evolo.app.ui.theme.EvoloCorner
import com.evolo.app.ui.theme.pressScale
import com.evolo.app.ui.theme.rememberPressScaleInteractionSource
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.evolo.app.ui.theme.CompletionMark
import com.evolo.app.ui.theme.RollingNumber
import com.evolo.app.ui.theme.rememberHapticAction
import com.evolo.app.ui.theme.screenContentPadding
import com.evolo.app.ui.theme.LocalMotionEnabled
import com.evolo.app.ui.theme.Motion
import com.evolo.app.ui.components.EvoloCard
import com.evolo.app.ui.components.EvoloPrimaryButton
import com.evolo.app.ui.components.EvoloDropdownMenu
import com.evolo.app.ui.components.EvoloDropdownMenuItem
import com.evolo.app.ui.components.EvoloTextButton
import com.evolo.app.ui.components.EvoloTextField
import com.evolo.app.ui.components.EvoloPageHeader
import androidx.compose.ui.text.style.TextDecoration

@Composable
fun TodayScreen(
    viewModel: TodayViewModel = hiltViewModel(),
    onOpenPlan: () -> Unit,
    onOpenReview: (Long) -> Unit,
    onOpenInterview: (Long) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val message by viewModel.message.collectAsState()
    val displayedMessage = message?.let { stringResource(it) }
    val snackbarHostState = remember { SnackbarHostState() }
    var detailsTask by remember { mutableStateOf<TodayTask?>(null) }
    val completedTasks = state.tasks.count { it.status != null }
    val taskCount = state.tasks.size
    val progress = if (taskCount == 0) 0f else completedTasks.toFloat() / taskCount
    val motionEnabled = LocalMotionEnabled.current
    val promptEnter = if (motionEnabled) expandVertically(Motion.standardSpec()) + fadeIn(Motion.Fade) else EnterTransition.None
    val promptExit = if (motionEnabled) shrinkVertically(Motion.standardSpec()) + fadeOut(Motion.Fade) else ExitTransition.None

    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    LaunchedEffect(displayedMessage) {
        displayedMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().imePadding(),
            contentPadding = screenContentPadding(),
            verticalArrangement = Arrangement.spacedBy(EvoloSpacing.md),
        ) {
            item(key = "today-overview") {
                Column(
                    modifier = Modifier.padding(bottom = EvoloSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(EvoloSpacing.lg),
                ) {
                    EvoloPageHeader(
                        title = state.date.format(DateTimeFormatter.ofPattern("M月d日", Locale.SIMPLIFIED_CHINESE)),
                        titleSuffix = state.date.format(DateTimeFormatter.ofPattern("EEEE", Locale.SIMPLIFIED_CHINESE)),
                        balance = state.points,
                    ) {
                        EvoloTag(stringResource(R.string.streak_value, state.streak))
                    }
                    if (state.tasks.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(EvoloSpacing.sm)) {
                            Text(stringResource(R.string.today_progress, completedTasks, taskCount), style = EvoloTheme.typography.caption, color = EvoloTheme.colors.inkSecondary)
                            val animatedProgress by animateFloatAsState(
                                progress,
                                animationSpec = if (LocalMotionEnabled.current) Motion.standardSpec() else snap(),
                                label = "todayProgress",
                            )
                            Box(Modifier.weight(1f).height(EvoloSpacing.xs).clip(CircleShape).background(EvoloTheme.colors.ink.copy(alpha = 0.08f))) {
                                Box(Modifier.fillMaxWidth(animatedProgress).fillMaxSize().clip(CircleShape).background(EvoloTheme.colors.ink))
                            }
                        }
                    }
                }
            }
                item(key = "today-prompts") {
                    AnimatedVisibility(
                        state.lowValley != null || state.reviewWeekStartEpochDay != null || state.showWeeklyBackupReminder,
                        enter = promptEnter, exit = promptExit,
                    ) {
                    Column(verticalArrangement = Arrangement.spacedBy(EvoloSpacing.sm)) {
                        AnimatedVisibility(state.lowValley != null, enter = promptEnter, exit = promptExit) {
                            state.lowValley?.let { candidate ->
                                EvoloCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(EvoloSpacing.lg), verticalArrangement = Arrangement.spacedBy(EvoloSpacing.sm)) {
                                        Text(stringResource(R.string.low_valley_title), style = EvoloTheme.typography.headline)
                                        Text(stringResource(R.string.low_valley_body, candidate.title), color = EvoloTheme.colors.inkSecondary)
                                        Row(horizontalArrangement = Arrangement.spacedBy(EvoloSpacing.sm)) {
                                            EvoloTextButton(stringResource(R.string.low_valley_chat), onClick = {
                                                viewModel.handleLowValleyPrompt()
                                                onOpenInterview(candidate.taskId)
                                            })
                                            EvoloTextButton(stringResource(R.string.low_valley_dismiss), viewModel::handleLowValleyPrompt)
                                        }
                                    }
                                }
                            }
                        }
            AnimatedVisibility(state.reviewWeekStartEpochDay != null, enter = promptEnter, exit = promptExit) {
                state.reviewWeekStartEpochDay?.let { weekStart -> EvoloTextButton(stringResource(R.string.review_last_week), { onOpenReview(weekStart) }) }
            }
            AnimatedVisibility(state.showWeeklyBackupReminder, enter = promptEnter, exit = promptExit) {
                EvoloTextButton(stringResource(R.string.backup_monday_prompt), onOpenSettings)
            }
                    }
                }
            }
            when {
                state.isLoading -> Unit
                state.tasks.isEmpty() -> item(key = "today-empty") { EmptyToday(onOpenPlan) }
                else -> items(state.tasks, key = { it.task.id }) { item ->
                    Box(Modifier.animateItem()) {
                        TodayTaskCard(
                            item = item,
                            onToggle = { viewModel.toggleDone(item.task.id, state.epochDay, item.status == CheckInStatus.DONE) },
                            onDetails = { detailsTask = item },
                            onLeave = { viewModel.leave(item.task.id, state.epochDay) },
                        )
                    }
                }
            }
            item(key = "all-done") {
                AnimatedVisibility(
                    state.tasks.isNotEmpty() && state.tasks.all { it.status != null },
                    enter = promptEnter, exit = promptExit,
                ) {
                Row(
                    modifier = Modifier.enterQuietly(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(EvoloSpacing.sm),
                ) {
                    Text(stringResource(R.string.today_done), style = EvoloTheme.typography.body, color = EvoloTheme.colors.inkSecondary)
                    state.dailyBonusPointsAwarded?.takeIf { it > 0 }?.let {
                        EvoloTag(stringResource(R.string.today_daily_bonus, it))
                    }
                }
                }
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).imePadding(),
        )
    }

    detailsTask?.let { item ->
        CheckInDetailsDialog(
            item = item,
            onDismiss = { detailsTask = null },
            onSave = { minutes, note ->
                viewModel.updateCheckIn(item.task.id, state.epochDay, minutes, note)
                detailsTask = null
            },
        )
    }
}

@Composable
private fun EmptyToday(onOpenPlan: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().height(180.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.task_empty), color = EvoloTheme.colors.inkSecondary)
        Spacer(Modifier.height(16.dp))
        EvoloPrimaryButton(stringResource(R.string.task_add), onOpenPlan)
    }
}

@Composable
private fun TodayTaskCard(
    item: TodayTask,
    onToggle: () -> Unit,
    onDetails: () -> Unit,
    onLeave: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val done = item.status == CheckInStatus.DONE
    val completed = item.status != null
    val accessibleToggleDescription = stringResource(
        if (done) R.string.task_undone_description else R.string.task_done_description,
        item.task.title,
    )
    val toggle = rememberHapticAction(onToggle)

    EvoloCard(onClick = toggle, onClickRole = Role.Checkbox) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(EvoloSpacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .semantics {
                        contentDescription = accessibleToggleDescription
                        toggleableState = if (done) ToggleableState.On else ToggleableState.Off
                    },
                contentAlignment = Alignment.Center,
            ) {
                CompletionMark(done)
            }
            Spacer(Modifier.width(EvoloSpacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.task.title,
                    style = EvoloTheme.typography.headline,
                    color = if (completed) EvoloTheme.colors.inkSecondary else EvoloTheme.colors.ink,
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                )
                val details = listOfNotNull(
                    item.task.reminderTime?.let { stringResource(R.string.task_reminder_at, it) },
                    item.task.targetMinutes?.let { stringResource(R.string.task_minutes_value, it) },
                    stringResource(R.string.points_earned_short, item.task.points),
                    if (item.status == CheckInStatus.LEAVE) stringResource(R.string.leave) else null,
                ).joinToString(" · ")
                if (details.isNotBlank()) {
                    Spacer(Modifier.height(EvoloSpacing.xs))
                    Text(details, style = EvoloTheme.typography.caption, color = EvoloTheme.colors.inkSecondary)
                }
            }
            Box {
                val menuInteraction = rememberPressScaleInteractionSource()
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.pressScale(menuInteraction), interactionSource = menuInteraction) {
                    Icon(Icons.Outlined.MoreHoriz, contentDescription = stringResource(R.string.checkin_options))
                }
                EvoloDropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    if (item.status == null) {
                        EvoloDropdownMenuItem(
                            text = stringResource(R.string.leave),
                            onClick = { menuExpanded = false; onLeave() },
                        )
                    }
                    EvoloDropdownMenuItem(
                        text = stringResource(R.string.checkin_note),
                        onClick = { menuExpanded = false; onDetails() },
                    )
                }
            }
        }
    }
}

@Composable
private fun CheckInDetailsDialog(
    item: TodayTask,
    onDismiss: () -> Unit,
    onSave: (Int?, String) -> Unit,
) {
    var minutes by remember(item.task.id, item.actualMinutes) { mutableStateOf(item.actualMinutes?.toString().orEmpty()) }
    var note by remember(item.task.id, item.note) { mutableStateOf(item.note.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(item.task.title, style = EvoloTheme.typography.title, color = EvoloTheme.colors.ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EvoloTextField(minutes, { value -> minutes = value.filter(Char::isDigit).take(3) }, stringResource(R.string.actual_minutes), suffix = stringResource(R.string.minutes_suffix))
                EvoloTextField(note, { note = it }, stringResource(R.string.checkin_note), singleLine = false, minLines = 2)
            }
        },
        confirmButton = {
            val saveInteraction = rememberPressScaleInteractionSource()
            EvoloPrimaryButton(stringResource(R.string.save), { onSave(minutes.toIntOrNull(), note) }, modifier = Modifier.pressScale(saveInteraction))
        },
        dismissButton = {
            val cancelInteraction = rememberPressScaleInteractionSource()
            EvoloTextButton(stringResource(R.string.cancel), onDismiss, modifier = Modifier.pressScale(cancelInteraction))
        },
        containerColor = EvoloTheme.colors.surface,
        titleContentColor = EvoloTheme.colors.ink,
        textContentColor = EvoloTheme.colors.inkSecondary,
    )
}
