package com.evolo.app.ui.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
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
import com.evolo.app.ui.theme.EvoloCorner
import com.evolo.app.ui.theme.pressScale
import com.evolo.app.ui.theme.rememberPressScaleInteractionSource
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.evolo.app.ui.theme.CompletionMark
import com.evolo.app.ui.theme.RollingNumber
import com.evolo.app.ui.theme.rememberHapticAction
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    state.date.format(DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.SIMPLIFIED_CHINESE)),
                    style = MaterialTheme.typography.labelSmall,
                    color = EvoloTheme.colors.inkSecondary,
                )
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(stringResource(R.string.points_label), style = MaterialTheme.typography.labelSmall, color = EvoloTheme.colors.inkSecondary)
                        RollingNumber(state.points)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(stringResource(R.string.streak_label), style = MaterialTheme.typography.labelSmall, color = EvoloTheme.colors.inkSecondary)
                        Row(verticalAlignment = Alignment.Bottom) {
                            RollingNumber(state.streak, style = MaterialTheme.typography.headlineSmall)
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.days_unit), style = MaterialTheme.typography.labelSmall, color = EvoloTheme.colors.inkSecondary)
                        }
                    }
                }
            }
            state.lowValley?.let { candidate ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = EvoloCorner.Card,
                    colors = CardDefaults.cardColors(containerColor = EvoloTheme.colors.surfaceHigh),
                    border = BorderStroke(1.dp, EvoloTheme.colors.line),
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                        Text(stringResource(R.string.low_valley_title), style = MaterialTheme.typography.headlineSmall)
                        Text(
                            stringResource(R.string.low_valley_body, candidate.title),
                            color = EvoloTheme.colors.inkSecondary,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val chatInteraction = rememberPressScaleInteractionSource()
                            TextButton(onClick = {
                                viewModel.handleLowValleyPrompt()
                                onOpenInterview(candidate.taskId)
                            }, modifier = Modifier.pressScale(chatInteraction), interactionSource = chatInteraction) { Text(stringResource(R.string.low_valley_chat)) }
                            val dismissInteraction = rememberPressScaleInteractionSource()
                            TextButton(onClick = viewModel::handleLowValleyPrompt, modifier = Modifier.pressScale(dismissInteraction), interactionSource = dismissInteraction) {
                                Text(stringResource(R.string.low_valley_dismiss))
                            }
                        }
                    }
                }
            }
            state.reviewWeekStartEpochDay?.let { weekStart ->
                val interactionSource = rememberPressScaleInteractionSource()
                TextButton(onClick = { onOpenReview(weekStart) }, modifier = Modifier.pressScale(interactionSource), interactionSource = interactionSource) {
                    Text(stringResource(R.string.review_last_week))
                }
            }
            if (state.showWeeklyBackupReminder) {
                val interactionSource = rememberPressScaleInteractionSource()
                TextButton(onClick = onOpenSettings, modifier = Modifier.pressScale(interactionSource), interactionSource = interactionSource) {
                    Text(stringResource(R.string.backup_monday_prompt))
                }
            }
            Spacer(Modifier.height(24.dp))

            when {
                state.isLoading -> Unit
                state.tasks.isEmpty() -> EmptyToday(onOpenPlan)
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(state.tasks, key = { it.task.id }) { item ->
                            Box(Modifier.animateItem()) {
                            TodayTaskCard(
                                item = item,
                                onToggle = { viewModel.toggleDone(item.task.id, state.epochDay, item.status == CheckInStatus.DONE) },
                                onDetails = { detailsTask = item },
                                onLeave = { viewModel.leave(item.task.id, state.epochDay) },
                            )
                            }
                        }
                        if (state.tasks.all { it.status != null }) {
                            item(key = "all-done") {
                                Text(
                                    text = stringResource(R.string.today_done),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = EvoloTheme.colors.inkSecondary,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                                )
                            }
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
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.task_empty), color = EvoloTheme.colors.inkSecondary)
        Spacer(Modifier.height(16.dp))
        val interactionSource = rememberPressScaleInteractionSource()
        TextButton(onClick = onOpenPlan, modifier = Modifier.pressScale(interactionSource), interactionSource = interactionSource) { Text(stringResource(R.string.task_add)) }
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

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = EvoloCorner.Card,
        colors = CardDefaults.cardColors(containerColor = EvoloTheme.colors.surface),
        border = BorderStroke(1.dp, EvoloTheme.colors.line),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .semantics {
                        contentDescription = accessibleToggleDescription
                        toggleableState = if (done) ToggleableState.On else ToggleableState.Off
                    }
                    .pressScale(role = Role.Checkbox, onClick = toggle),
                contentAlignment = Alignment.Center,
            ) {
                CompletionMark(done)
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.task.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = if (completed) EvoloTheme.colors.inkSecondary else EvoloTheme.colors.ink,
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                )
                val details = listOfNotNull(
                    item.task.targetMinutes?.let { stringResource(R.string.task_minutes_value, it) },
                    stringResource(R.string.points_value, item.task.points),
                    if (item.status == CheckInStatus.LEAVE) stringResource(R.string.leave) else null,
                ).joinToString(" · ")
                if (details.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(details, style = MaterialTheme.typography.labelSmall, color = EvoloTheme.colors.inkSecondary)
                }
            }
            Box {
                val menuInteraction = rememberPressScaleInteractionSource()
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.pressScale(menuInteraction), interactionSource = menuInteraction) {
                    Icon(Icons.Filled.MoreHoriz, contentDescription = stringResource(R.string.checkin_options))
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    if (item.status == null) {
                        val leaveInteraction = rememberPressScaleInteractionSource()
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.leave)) },
                            onClick = { menuExpanded = false; onLeave() },
                            modifier = Modifier.pressScale(leaveInteraction),
                            interactionSource = leaveInteraction,
                        )
                    }
                    val detailsInteraction = rememberPressScaleInteractionSource()
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.checkin_note)) },
                        onClick = { menuExpanded = false; onDetails() },
                        modifier = Modifier.pressScale(detailsInteraction),
                        interactionSource = detailsInteraction,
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
        title = { Text(item.task.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = minutes,
                    onValueChange = { value -> minutes = value.filter(Char::isDigit).take(3) },
                    label = { Text(stringResource(R.string.actual_minutes)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.checkin_note)) },
                    minLines = 2,
                )
            }
        },
        confirmButton = {
            val saveInteraction = rememberPressScaleInteractionSource()
            TextButton(onClick = { onSave(minutes.toIntOrNull(), note) }, modifier = Modifier.pressScale(saveInteraction), interactionSource = saveInteraction) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            val cancelInteraction = rememberPressScaleInteractionSource()
            TextButton(onClick = onDismiss, modifier = Modifier.pressScale(cancelInteraction), interactionSource = cancelInteraction) { Text(stringResource(R.string.cancel)) }
        },
        containerColor = EvoloTheme.colors.surface,
        titleContentColor = EvoloTheme.colors.ink,
        textContentColor = EvoloTheme.colors.inkSecondary,
    )
}
