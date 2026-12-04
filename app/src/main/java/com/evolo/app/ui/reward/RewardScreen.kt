package com.evolo.app.ui.reward

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.evolo.app.data.db.RewardEntity
import com.evolo.app.ui.theme.EvoloCorner
import com.evolo.app.ui.theme.EvoloTheme
import com.evolo.app.ui.theme.pressScale
import com.evolo.app.ui.theme.rememberPressScaleInteractionSource
import com.evolo.app.ui.theme.RollingNumber
import com.evolo.app.ui.theme.rememberHapticAction

@Composable
fun RewardScreen(viewModel: RewardViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    val message by viewModel.message.collectAsState()
    val displayedMessage = message?.let { stringResource(it) }
    val snackbarHostState = remember { SnackbarHostState() }
    var editingReward by remember { mutableStateOf<RewardEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var redeemingReward by remember { mutableStateOf<RewardEntity?>(null) }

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
            Column {
                Text(stringResource(R.string.points_label), style = MaterialTheme.typography.labelSmall, color = EvoloTheme.colors.inkSecondary)
                RollingNumber(state.balance)
            }
            val addInteraction = rememberPressScaleInteractionSource()
            OutlinedButton(
                onClick = { editingReward = null; showEditor = true },
                modifier = Modifier.pressScale(addInteraction),
                interactionSource = addInteraction,
                shape = EvoloCorner.Control,
                border = BorderStroke(1.dp, EvoloTheme.colors.line),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = EvoloTheme.colors.ink),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.reward_add))
            }
        }
        Spacer(Modifier.height(20.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (state.rewards.isEmpty()) {
                item(key = "reward-empty") {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp)) {
                        Text(stringResource(R.string.reward_empty), color = EvoloTheme.colors.inkSecondary)
                        Spacer(Modifier.height(8.dp))
                        val emptyAddInteraction = rememberPressScaleInteractionSource()
                        OutlinedButton(
                            onClick = { editingReward = null; showEditor = true },
                            modifier = Modifier.pressScale(emptyAddInteraction),
                            interactionSource = emptyAddInteraction,
                            shape = EvoloCorner.Control,
                            border = BorderStroke(1.dp, EvoloTheme.colors.line),
                        ) { Text(stringResource(R.string.reward_add)) }
                    }
                }
            }
            items(state.rewards, key = RewardEntity::id) { reward ->
                androidx.compose.foundation.layout.Box(Modifier.animateItem()) {
                RewardCard(
                    reward = reward,
                    balance = state.balance,
                    onRedeem = { redeemingReward = reward },
                    onEdit = { editingReward = reward; showEditor = true },
                    onDeactivate = { viewModel.deactivate(reward.id) },
                )
                }
            }
            if (state.history.isNotEmpty()) {
                item(key = "history-title") {
                    Text(
                        stringResource(R.string.redemption_history),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(top = 18.dp, bottom = 4.dp),
                    )
                }
            items(state.history, key = { "redemption-${it.redemption.id}" }) { entry ->
                val redemption = entry.redemption
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.rewardName.orEmpty(), style = MaterialTheme.typography.bodyLarge)
                            Text(stringResource(R.string.points_value, redemption.cost), style = MaterialTheme.typography.labelSmall, color = EvoloTheme.colors.inkSecondary)
                            Text(
                                java.time.Instant.ofEpochMilli(redemption.redeemedAt)
                                    .atZone(java.time.ZoneId.systemDefault())
                                    .format(java.time.format.DateTimeFormatter.ofPattern("M月d日")),
                                style = MaterialTheme.typography.labelSmall,
                                color = EvoloTheme.colors.inkSecondary,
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

    if (showEditor) {
        RewardEditorDialog(
            reward = editingReward,
            onDismiss = { showEditor = false },
            onSave = { name, cost, note ->
                viewModel.save(editingReward?.id, name, cost, note)
                showEditor = false
            },
        )
    }
    redeemingReward?.let { reward ->
        AlertDialog(
            onDismissRequest = { redeemingReward = null },
            title = { Text(stringResource(R.string.redeem_confirm, reward.name)) },
            confirmButton = {
                val redeemInteraction = rememberPressScaleInteractionSource()
                TextButton(onClick = rememberHapticAction { viewModel.redeem(reward.id); redeemingReward = null }, modifier = Modifier.pressScale(redeemInteraction), interactionSource = redeemInteraction) {
                    Text(stringResource(R.string.redeem))
                }
            },
            dismissButton = {
                val cancelInteraction = rememberPressScaleInteractionSource()
                TextButton(onClick = { redeemingReward = null }, modifier = Modifier.pressScale(cancelInteraction), interactionSource = cancelInteraction) { Text(stringResource(R.string.cancel)) }
            },
            containerColor = EvoloTheme.colors.surface,
        )
    }
}

@Composable
private fun RewardCard(
    reward: RewardEntity,
    balance: Int,
    onRedeem: () -> Unit,
    onEdit: () -> Unit,
    onDeactivate: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val affordable = balance >= reward.cost
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = EvoloCorner.Card,
        colors = CardDefaults.cardColors(containerColor = EvoloTheme.colors.surface),
        border = BorderStroke(1.dp, EvoloTheme.colors.line),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(reward.name, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(2.dp))
                Text(stringResource(R.string.points_value, reward.cost), style = MaterialTheme.typography.labelSmall, color = EvoloTheme.colors.inkSecondary)
                if (!affordable) {
                    Text(
                        stringResource(R.string.not_enough_points, reward.cost - balance),
                        style = MaterialTheme.typography.labelSmall,
                        color = EvoloTheme.colors.inkSecondary,
                    )
                }
            }
            val redeemInteraction = rememberPressScaleInteractionSource()
            TextButton(onClick = onRedeem, modifier = Modifier.pressScale(redeemInteraction), interactionSource = redeemInteraction, enabled = affordable) {
                Text(stringResource(R.string.redeem))
            }
            androidx.compose.foundation.layout.Box {
                val menuInteraction = rememberPressScaleInteractionSource()
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.pressScale(menuInteraction), interactionSource = menuInteraction) {
                    Icon(Icons.Filled.MoreHoriz, contentDescription = stringResource(R.string.reward_options))
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    val editInteraction = rememberPressScaleInteractionSource()
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.reward_edit)) },
                        leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                        onClick = { menuExpanded = false; onEdit() },
                        modifier = Modifier.pressScale(editInteraction),
                        interactionSource = editInteraction,
                    )
                    val archiveInteraction = rememberPressScaleInteractionSource()
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.archive)) },
                        onClick = { menuExpanded = false; onDeactivate() },
                        modifier = Modifier.pressScale(archiveInteraction),
                        interactionSource = archiveInteraction,
                    )
                }
            }
        }
    }
}

@Composable
private fun RewardEditorDialog(
    reward: RewardEntity?,
    onDismiss: () -> Unit,
    onSave: (String, Int?, String) -> Unit,
) {
    var name by remember(reward?.id) { mutableStateOf(reward?.name.orEmpty()) }
    var cost by remember(reward?.id) { mutableStateOf(reward?.cost?.toString().orEmpty()) }
    var note by remember(reward?.id) { mutableStateOf(reward?.note.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (reward == null) R.string.reward_add else R.string.reward_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.reward_name)) }, singleLine = true)
                OutlinedTextField(
                    value = cost,
                    onValueChange = { cost = it.filter(Char::isDigit).take(7) },
                    label = { Text(stringResource(R.string.reward_cost)) },
                    singleLine = true,
                )
                OutlinedTextField(note, { note = it }, label = { Text(stringResource(R.string.task_note)) }, minLines = 2)
            }
        },
        confirmButton = {
            val saveInteraction = rememberPressScaleInteractionSource()
            TextButton(onClick = { onSave(name, cost.toIntOrNull(), note) }, modifier = Modifier.pressScale(saveInteraction), interactionSource = saveInteraction) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            val cancelInteraction = rememberPressScaleInteractionSource()
            TextButton(onClick = onDismiss, modifier = Modifier.pressScale(cancelInteraction), interactionSource = cancelInteraction) { Text(stringResource(R.string.cancel)) }
        },
        containerColor = EvoloTheme.colors.surface,
    )
}
