package com.evolo.app.ui.settings

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.evolo.app.R
import com.evolo.app.data.settings.UserSettings
import com.evolo.app.ui.components.EvoloCard
import com.evolo.app.ui.components.EvoloPrimaryButton
import com.evolo.app.ui.components.EvoloSecondaryButton
import com.evolo.app.ui.components.EvoloSectionTitle
import com.evolo.app.ui.components.EvoloSegmented
import com.evolo.app.ui.components.EvoloSwitch
import com.evolo.app.ui.components.EvoloTextButton
import com.evolo.app.ui.components.EvoloTextField
import com.evolo.app.ui.theme.EvoloSpacing
import com.evolo.app.ui.theme.EvoloTheme
import com.evolo.app.ui.theme.Motion
import com.evolo.app.ui.theme.screenContentPadding
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun SettingsScreen(
    onOpenBatteryGuide: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val settingsLoaded by viewModel.settingsLoaded.collectAsState()
    val feedback by viewModel.saveFeedback.collectAsState()
    val message by viewModel.message.collectAsState()
    val reminderStatus = rememberReminderStatus()
    val snackbar = remember { SnackbarHostState() }

    var dayStartHour by rememberSaveable { mutableStateOf("") }
    var leaveQuota by rememberSaveable { mutableStateOf("") }
    var dailyBonus by rememberSaveable { mutableStateOf("") }
    var reminder1 by rememberSaveable { mutableStateOf("") }
    var reminder2 by rememberSaveable { mutableStateOf("") }
    var aiBaseUrl by rememberSaveable { mutableStateOf("") }
    var aiModel by rememberSaveable { mutableStateOf("") }
    var aiApiKey by rememberSaveable { mutableStateOf("") }
    var draftsInitialized by rememberSaveable { mutableStateOf(false) }
    var appliedRuleRevision by rememberSaveable { mutableIntStateOf(0) }
    var appliedAiRevision by rememberSaveable { mutableIntStateOf(0) }
    var showImportConfirmation by remember { mutableStateOf<Uri?>(null) }
    var editingReminder by remember { mutableStateOf<Int?>(null) }

    val exportBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let(viewModel::exportBackup)
    }
    val importBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        showImportConfirmation = uri
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    LaunchedEffect(settingsLoaded) {
        if (settingsLoaded && !draftsInitialized) {
            dayStartHour = settings.dayStartHour.toString()
            leaveQuota = settings.monthlyLeaveQuota.toString()
            dailyBonus = settings.dailyBonusPoints.toString()
            reminder1 = settings.reminderTimes.getOrNull(0).orEmpty()
            reminder2 = settings.reminderTimes.getOrNull(1).orEmpty()
            aiBaseUrl = settings.aiBaseUrl
            aiModel = settings.aiModel
            draftsInitialized = true
        }
    }
    LaunchedEffect(feedback.revision, draftsInitialized) {
        val saved = feedback.savedSettings ?: return@LaunchedEffect
        if (!draftsInitialized || feedback.revision == appliedRuleRevision) return@LaunchedEffect
        if (SettingsRuleField.DAY_START in feedback.savedFields) dayStartHour = saved.dayStartHour.toString()
        if (SettingsRuleField.LEAVE_QUOTA in feedback.savedFields) leaveQuota = saved.monthlyLeaveQuota.toString()
        if (SettingsRuleField.DAILY_BONUS in feedback.savedFields) dailyBonus = saved.dailyBonusPoints.toString()
        if (SettingsRuleField.REMINDERS in feedback.savedFields) {
            reminder1 = saved.reminderTimes.getOrNull(0).orEmpty()
            reminder2 = saved.reminderTimes.getOrNull(1).orEmpty()
        }
        appliedRuleRevision = feedback.revision
    }
    LaunchedEffect(feedback.aiConfigRevision, draftsInitialized) {
        if (!draftsInitialized || feedback.aiConfigRevision == appliedAiRevision) return@LaunchedEffect
        feedback.savedAiBaseUrl?.let { aiBaseUrl = it }
        feedback.savedAiModel?.let { aiModel = it }
        aiApiKey = ""
        appliedAiRevision = feedback.aiConfigRevision
    }
    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(context.getString(it))
            viewModel.clearMessage()
        }
    }

    val reminderTimes = listOf(reminder1, reminder2)
    val normalizedReminderDraft = SettingsInputRules.normalizeReminderTimes(reminderTimes) ?: reminderTimes
    val ruleDirty = settingsLoaded && (
        dayStartHour.toIntOrNull() != settings.dayStartHour ||
            leaveQuota.toIntOrNull() != settings.monthlyLeaveQuota ||
            dailyBonus.toIntOrNull() != settings.dailyBonusPoints ||
            normalizedReminderDraft != settings.reminderTimes
        )
    val aiDirty = settingsLoaded && (
        aiBaseUrl != settings.aiBaseUrl || aiModel != settings.aiModel || aiApiKey.isNotBlank()
        )
    val statusSummary = when {
        reminderStatus == null -> stringResource(R.string.reminder_status_checking)
        reminderStatus.allReady -> stringResource(R.string.reminder_status_ready)
        else -> stringResource(R.string.reminder_status_needs_attention, 3 - reminderStatus.readyCount)
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().imePadding(),
            contentPadding = screenContentPadding(),
            verticalArrangement = Arrangement.spacedBy(EvoloSpacing.section),
        ) {
            item { Text(stringResource(R.string.tab_settings), style = EvoloTheme.typography.title, color = EvoloTheme.colors.ink) }
            item {
                SettingsGroup(stringResource(R.string.backup_title)) {
                    SettingsRow(stringResource(R.string.backup_weekly_reminder)) {
                        EvoloSwitch(settings.weeklyBackupReminderEnabled, viewModel::setWeeklyBackupReminder)
                    }
                        Text(
                        stringResource(R.string.backup_last_export, settings.lastBackupAtEpochMillis?.let { formatBackupDate(it) }
                            ?: stringResource(R.string.backup_never)),
                        style = EvoloTheme.typography.caption,
                        color = EvoloTheme.colors.inkSecondary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(EvoloSpacing.sm)) {
                        EvoloSecondaryButton(stringResource(R.string.backup_export), { exportBackup.launch("evolo-backup.json") })
                        EvoloSecondaryButton(stringResource(R.string.backup_import), { importBackup.launch(arrayOf("application/json", "text/json")) })
                    }
                }
            }
            item {
                SettingsGroup(stringResource(R.string.appearance_title)) {
                    SettingsRow(stringResource(R.string.theme_mode)) {
                        EvoloSegmented(
                            options = listOf(stringResource(R.string.theme_light), stringResource(R.string.theme_dark)),
                            selectedIndex = if (settings.darkTheme) 1 else 0,
                            onSelected = { viewModel.setDarkTheme(it == 1) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    SettingsRow(stringResource(R.string.haptic_feedback)) {
                        EvoloSwitch(settings.hapticsEnabled, viewModel::setHapticsEnabled)
                    }
                }
            }
            item {
                SettingsGroup(stringResource(R.string.ai_settings_title)) {
                    EvoloTextField(aiBaseUrl, { aiBaseUrl = it }, stringResource(R.string.ai_base_url))
                    EvoloTextField(aiModel, { aiModel = it }, stringResource(R.string.ai_model))
                    EvoloTextField(
                        aiApiKey, { aiApiKey = it }, stringResource(R.string.ai_api_key),
                        visualTransformation = PasswordVisualTransformation(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(EvoloSpacing.sm)) {
                        EvoloPrimaryButton(stringResource(R.string.save), { viewModel.saveAiConfig(aiBaseUrl, aiModel, aiApiKey) }, enabled = aiDirty)
                        EvoloSecondaryButton(stringResource(R.string.ai_test_connection), { viewModel.testAiConnection(aiBaseUrl, aiModel, aiApiKey) })
                    }
                }
            }
            item {
                SettingsGroup(stringResource(R.string.rules_title)) {
                    EvoloTextField(
                        dayStartHour, { dayStartHour = it.filter(Char::isDigit).take(2) },
                        stringResource(R.string.day_start_hour), suffix = stringResource(R.string.hours_suffix),
                    )
                    feedback.fieldErrors[SettingsRuleField.DAY_START]?.let { InlineError(it) }
                    EvoloTextField(
                        leaveQuota, { leaveQuota = it.filter(Char::isDigit).take(2) },
                        stringResource(R.string.monthly_leave_quota), suffix = stringResource(R.string.count_suffix),
                    )
                    feedback.fieldErrors[SettingsRuleField.LEAVE_QUOTA]?.let { InlineError(it) }
                    EvoloTextField(
                        dailyBonus, { dailyBonus = it.filter(Char::isDigit).take(4) },
                        stringResource(R.string.daily_bonus_points), suffix = stringResource(R.string.points_unit),
                    )
                    feedback.fieldErrors[SettingsRuleField.DAILY_BONUS]?.let { InlineError(it) }
                    EvoloPrimaryButton(
                        stringResource(R.string.save),
                        onClick = {
                            viewModel.save(
                                dayStartHour.toIntOrNull() ?: -1,
                                leaveQuota.toIntOrNull() ?: -1,
                                dailyBonus.toIntOrNull() ?: -1,
                                reminderTimes,
                            )
                        },
                        enabled = ruleDirty,
                    )
                }
            }
            item {
                SettingsGroup(stringResource(R.string.reminder_background_title)) {
                    SettingsRow(stringResource(R.string.reminder_times)) {
                        ReminderTimeRow(reminder1, R.string.time_example_morning, onPick = { editingReminder = 0 }) {
                            reminder1 = ""
                        }
                    }
                    SettingsRow(stringResource(R.string.reminder_second_time)) {
                        ReminderTimeRow(reminder2, R.string.time_example_evening, onPick = { editingReminder = 1 }) {
                            reminder2 = ""
                        }
                    }
                    feedback.fieldErrors[SettingsRuleField.REMINDERS]?.let { InlineError(it) }
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenBatteryGuide),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(stringResource(R.string.reminder_guide_entry), style = EvoloTheme.typography.body, color = EvoloTheme.colors.ink)
                        AnimatedContent(statusSummary, label = "reminderStatusSummary") { label ->
                            Text(label, style = EvoloTheme.typography.caption, color = EvoloTheme.colors.inkSecondary)
                        }
                    }
                }
            }
        }
        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.BottomCenter))
    }

    LaunchedEffect(editingReminder) {
        val index = editingReminder ?: return@LaunchedEffect
        val current = if (index == 0) reminder1 else reminder2
        val parsed = SettingsInputRules.normalizeReminderTime(current)?.let(LocalTime::parse)
            ?: LocalTime.of(if (index == 0) 9 else 20, 0)
        TimePickerDialog(
            context,
            { _, hour, minute ->
                val value = "%02d:%02d".format(hour, minute)
                if (index == 0) reminder1 = value else reminder2 = value
                editingReminder = null
            },
            parsed.hour,
            parsed.minute,
            true,
        ).apply { setOnDismissListener { editingReminder = null } }.show()
    }
    showImportConfirmation?.let { uri ->
        AlertDialog(
            onDismissRequest = { showImportConfirmation = null },
            title = { Text(stringResource(R.string.backup_confirm_title), style = EvoloTheme.typography.title) },
            text = { Text(stringResource(R.string.backup_confirm_body), style = EvoloTheme.typography.body) },
            confirmButton = {
                EvoloPrimaryButton(stringResource(R.string.backup_confirm_apply), {
                    viewModel.importBackup(uri)
                    showImportConfirmation = null
                })
            },
            dismissButton = { EvoloTextButton(stringResource(R.string.cancel), { showImportConfirmation = null }) },
            containerColor = EvoloTheme.colors.surface,
        )
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    EvoloCard {
        Column(
            Modifier.fillMaxWidth().padding(EvoloSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(EvoloSpacing.md),
        ) {
            EvoloSectionTitle(title)
            content()
        }
    }
}

@Composable
private fun SettingsRow(label: String, control: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), style = EvoloTheme.typography.body, color = EvoloTheme.colors.ink)
        Spacer(Modifier.width(EvoloSpacing.sm))
        control()
    }
}

@Composable
private fun ReminderTimeRow(value: String, placeholder: Int, onPick: () -> Unit, onClear: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(EvoloSpacing.xs)) {
        EvoloSecondaryButton(
            text = value.ifBlank { stringResource(placeholder) },
            onClick = onPick,
            modifier = Modifier.width(104.dp),
        )
        if (value.isNotBlank()) EvoloTextButton(stringResource(R.string.clear), onClear)
    }
}

@Composable
private fun InlineError(resource: Int) {
    Text(stringResource(resource), style = EvoloTheme.typography.caption, color = EvoloTheme.colors.inkSecondary)
}

@Composable
private fun formatBackupDate(epochMillis: Long): String {
    val date = java.time.Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    return stringResource(R.string.backup_date, date.year, date.monthValue, date.dayOfMonth)
}
