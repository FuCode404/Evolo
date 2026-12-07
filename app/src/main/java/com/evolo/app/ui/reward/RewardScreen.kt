package com.evolo.app.ui.reward

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.material3.Text
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.evolo.app.R
import com.evolo.app.data.db.RewardEntity
import com.evolo.app.ui.components.EvoloCard
import com.evolo.app.ui.components.EvoloDropdownMenu
import com.evolo.app.ui.components.EvoloDropdownMenuItem
import com.evolo.app.ui.components.EvoloPrimaryButton
import com.evolo.app.ui.components.EvoloButtonPair
import com.evolo.app.ui.components.EvoloSecondaryButton
import com.evolo.app.ui.components.EvoloSectionTitle
import com.evolo.app.ui.components.EvoloTextButton
import com.evolo.app.ui.components.EvoloTextField
import com.evolo.app.ui.components.EvoloTimeField
import com.evolo.app.ui.components.EvoloPageHeader
import com.evolo.app.ui.components.EvoloAddButton
import com.evolo.app.ui.components.validateRewardEditor
import com.evolo.app.ui.theme.EvoloSpacing
import com.evolo.app.ui.theme.EvoloTheme
import com.evolo.app.ui.theme.RollingNumber
import com.evolo.app.ui.theme.Motion
import com.evolo.app.ui.theme.LocalMotionEnabled
import com.evolo.app.ui.theme.pressScale
import com.evolo.app.ui.theme.rememberHapticAction
import com.evolo.app.ui.theme.rememberPressScaleInteractionSource
import com.evolo.app.ui.theme.screenContentPadding
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.ExperimentalMaterial3Api
import com.evolo.app.ui.components.EvoloBlockTitle
@Composable
fun RewardScreen(viewModel: RewardViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    val saving by viewModel.saving.collectAsState()
    val message by viewModel.message.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    var editingReward by remember { mutableStateOf<RewardEntity?>(null) }
    var editorOpen by rememberSaveable { mutableStateOf(false) }
    var redeemingReward by remember { mutableStateOf<RewardEntity?>(null) }
    var balanceBeforeRedeem by remember { mutableIntStateOf(0) }
    val messageText = message?.let { stringResource(it) }
    val archivedText = stringResource(R.string.archived)
    val undoText = stringResource(R.string.undo)
    LaunchedEffect(messageText) {
        messageText?.let { snackbar.showSnackbar(it); viewModel.clearMessage() }
    }
    LaunchedEffect(viewModel, archivedText, undoText) {
        viewModel.archivedRewards.collect { rewardId ->
            if (snackbar.showSnackbar(archivedText, undoText) == SnackbarResult.ActionPerformed) {
                viewModel.restore(rewardId)
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = screenContentPadding(),
            verticalArrangement = Arrangement.spacedBy(EvoloSpacing.md),
        ) {
            item(key = "reward-header") {
                Row(
                    Modifier.fillMaxWidth().padding(bottom = EvoloSpacing.xl),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.points_label), style = EvoloTheme.typography.caption, color = EvoloTheme.colors.inkSecondary)
                        RollingNumber(state.balance)
                    }
                    EvoloPrimaryButton(
                        text = stringResource(R.string.reward_add),
                        onClick = { editingReward = null; editorOpen = true },
                        leading = { Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    )
                }
            }
            if (state.rewards.isEmpty()) item(key = "reward-empty") {
                Text(stringResource(R.string.reward_empty), style = EvoloTheme.typography.body, color = EvoloTheme.colors.inkSecondary)
            }
            items(state.rewards.sortedWith(compareBy<RewardEntity> { state.balance < it.cost }.thenBy { it.cost }), key = RewardEntity::id) { reward ->
                Box(Modifier.animateItem()) {
                    RewardCard(
                        reward = reward,
                        balance = state.balance,
                        onRedeem = { balanceBeforeRedeem = state.balance; redeemingReward = reward },
                        onEdit = { editingReward = reward; editorOpen = true },
                        onDeactivate = { viewModel.deactivate(reward.id) },
                    )
                }
            }
            item(key = "history-title") {
                Column(Modifier.padding(top = EvoloSpacing.xl), verticalArrangement = Arrangement.spacedBy(EvoloSpacing.sm)) {
                    EvoloBlockTitle(stringResource(R.string.redemption_history))
                    if (state.history.isEmpty()) Text(stringResource(R.string.reward_empty_history), style = EvoloTheme.typography.body, color = EvoloTheme.colors.inkSecondary)
                }
            }
            items(state.history, key = { "redemption-${it.redemption.id}" }) { entry ->
                Column {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(EvoloTheme.colors.line))
                    Column(Modifier.fillMaxWidth().padding(vertical = EvoloSpacing.md), verticalArrangement = Arrangement.spacedBy(EvoloSpacing.xs)) {
                        Text(entry.rewardName.orEmpty(), style = EvoloTheme.typography.body, color = EvoloTheme.colors.ink)
                        Text(stringResource(R.string.points_spent, entry.redemption.cost), style = EvoloTheme.typography.caption, color = EvoloTheme.colors.inkSecondary)
                        Text(
                            java.time.Instant.ofEpochMilli(entry.redemption.redeemedAt).atZone(java.time.ZoneId.systemDefault())
                                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy年M月d日")),
                            style = EvoloTheme.typography.caption,
                            color = EvoloTheme.colors.inkSecondary,
                        )
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).imePadding())
    }
    if (editorOpen) RewardEditorSheet(editingReward, saving, onDismiss = { if (!saving) editorOpen = false }) { name, cost, note ->
        viewModel.save(editingReward?.id, name, cost, note) { success ->
            if (success) editorOpen = false
        }
    }
    redeemingReward?.let { reward ->
        AlertDialog(
            onDismissRequest = { redeemingReward = null },
            title = { Text(stringResource(R.string.redeem_confirmation_title), style = EvoloTheme.typography.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(EvoloSpacing.sm)) {
                    Text(stringResource(R.string.redeem_balance_change, reward.cost, reward.name), style = EvoloTheme.typography.body)
                    Text(stringResource(R.string.redeem_balance_values, balanceBeforeRedeem, (balanceBeforeRedeem - reward.cost).coerceAtLeast(0)), style = EvoloTheme.typography.caption, color = EvoloTheme.colors.inkSecondary)
                }
            },
            confirmButton = {
                EvoloPrimaryButton(stringResource(R.string.redeem), rememberHapticAction(HapticFeedbackType.Confirm) {
                    viewModel.redeem(reward.id) { success -> if (success) redeemingReward = null }
                })
            },
            dismissButton = { EvoloTextButton(stringResource(R.string.cancel), { redeemingReward = null }) },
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
    EvoloCard {
        Column(Modifier.fillMaxWidth().padding(EvoloSpacing.lg), verticalArrangement = Arrangement.spacedBy(EvoloSpacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(reward.name, modifier = Modifier.weight(1f), style = EvoloTheme.typography.headline, color = EvoloTheme.colors.ink)
                Box {
                    val interaction = rememberPressScaleInteractionSource()
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.pressScale(interaction), interactionSource = interaction) {
                Icon(Icons.Outlined.MoreHoriz, contentDescription = stringResource(R.string.reward_options))
                    }
                    EvoloDropdownMenu(menuExpanded, { menuExpanded = false }) {
                        EvoloDropdownMenuItem(stringResource(R.string.reward_edit), { menuExpanded = false; onEdit() }, leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) })
                        EvoloDropdownMenuItem(
                            stringResource(R.string.archive),
                            { menuExpanded = false; onDeactivate() },
                            leadingIcon = { Icon(Icons.Outlined.Archive, contentDescription = null) },
                        )
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(EvoloTheme.colors.ink.copy(alpha = 0.08f))) {
                val progress by animateFloatAsState(
                    (balance.toFloat() / reward.cost).coerceIn(0f, 1f),
                    animationSpec = if (LocalMotionEnabled.current) Motion.standardSpec<Float>() else androidx.compose.animation.core.snap(),
                    label = "rewardProgress",
                )
                Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxSize().clip(CircleShape).background(EvoloTheme.colors.ink))
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (affordable) stringResource(R.string.redeemable_progress, balance, reward.cost)
                    else stringResource(R.string.reward_progress_remaining, balance, reward.cost, reward.cost - balance),
                    modifier = Modifier.weight(1f),
                    style = EvoloTheme.typography.caption,
                    color = EvoloTheme.colors.inkSecondary,
                )
                if (affordable) EvoloPrimaryButton(stringResource(R.string.redeem), onRedeem, minHeight = 40.dp)
                else EvoloSecondaryButton(stringResource(R.string.redeem), onRedeem, enabled = false, minHeight = 40.dp)
            }
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun RewardEditorSheet(reward: RewardEntity?, saving: Boolean, onDismiss: () -> Unit, onSave: (String, Int?, String) -> Unit) {
    var name by rememberSaveable(reward?.id) { mutableStateOf(reward?.name.orEmpty()) }
    var cost by rememberSaveable(reward?.id) { mutableStateOf(reward?.cost?.toString().orEmpty()) }
    var note by rememberSaveable(reward?.id) { mutableStateOf(reward?.note.orEmpty()) }
    val errors = validateRewardEditor(name, cost)
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = EvoloTheme.colors.surface) {
        Column(Modifier.fillMaxWidth().imePadding().padding(horizontal = EvoloSpacing.xl, vertical = EvoloSpacing.lg), verticalArrangement = Arrangement.spacedBy(EvoloSpacing.md)) {
            Text(stringResource(if (reward == null) R.string.reward_add else R.string.reward_edit), style = EvoloTheme.typography.title)
            EvoloTextField(name, { name = it }, stringResource(R.string.reward_name), enabled = !saving,
                supportingText = errors.name?.let { stringResource(it) }, isError = errors.name != null)
            EvoloTextField(cost, { cost = it.filter(Char::isDigit).take(7) }, stringResource(R.string.reward_cost), enabled = !saving,
                suffix = stringResource(R.string.points_unit), supportingText = errors.cost?.let { stringResource(it) }, isError = errors.cost != null)
            EvoloTextField(note, { note = it }, stringResource(R.string.task_note), enabled = !saving, singleLine = false, minLines = 2)
            EvoloButtonPair(
                primaryText = stringResource(R.string.save),
                onPrimary = { onSave(name, cost.toIntOrNull(), note) },
                secondaryText = stringResource(R.string.cancel),
                onSecondary = onDismiss,
                primaryEnabled = errors.isValid && !saving,
                secondaryEnabled = !saving,
            )
        }
    }
}
