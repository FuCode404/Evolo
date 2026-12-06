package com.evolo.app.ui.settings

import android.Manifest
import android.app.AlarmManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.evolo.app.R
import com.evolo.app.ui.theme.EvoloCorner
import com.evolo.app.ui.theme.EvoloTheme
import com.evolo.app.ui.theme.pressScale
import com.evolo.app.ui.theme.rememberPressScaleInteractionSource
import com.evolo.app.ui.theme.screenContentPadding

@Composable
fun SettingsScreen(
    onOpenBatteryGuide: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val settingsLoaded by viewModel.settingsLoaded.collectAsState()
    val saveFeedback by viewModel.saveFeedback.collectAsState()
    var permissionRefresh by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        permissionRefresh++
        onPauseOrDispose { }
    }
    val alarmManager = remember(context) { context.getSystemService(android.content.Context.ALARM_SERVICE) as AlarmManager }
    val exactAlarmsAllowed = remember(context, permissionRefresh) { Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms() }
    val channelEnabled = remember(context, permissionRefresh) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            (context.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager)
                .getNotificationChannel(com.evolo.app.reminder.ReminderReceiver.CHANNEL_ID)
                ?.importance != android.app.NotificationManager.IMPORTANCE_NONE
    }
    val notificationsAllowed = remember(context, permissionRefresh) { NotificationManagerCompat.from(context).areNotificationsEnabled() && channelEnabled &&
        (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
    }
    val message by viewModel.message.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var dayStartHour by rememberSaveable { mutableStateOf("4") }
    var leaveQuota by rememberSaveable { mutableStateOf("2") }
    var dailyBonus by rememberSaveable { mutableStateOf("5") }
    var reminder1 by rememberSaveable { mutableStateOf("") }
    var reminder2 by rememberSaveable { mutableStateOf("") }
    var aiBaseUrl by rememberSaveable { mutableStateOf("") }
    var aiModel by rememberSaveable { mutableStateOf("") }
    var aiApiKey by rememberSaveable { mutableStateOf("") }
    var draftsInitialized by rememberSaveable { mutableStateOf(false) }
    var appliedRuleRevision by rememberSaveable { mutableIntStateOf(0) }
    var appliedAiRevision by rememberSaveable { mutableIntStateOf(0) }
    var importUri by remember { mutableStateOf<Uri?>(null) }

    val exportBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let(viewModel::exportBackup)
    }
    val importBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        importUri = uri
    }

    LaunchedEffect(settingsLoaded, settings) {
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
    LaunchedEffect(saveFeedback.revision, draftsInitialized) {
        val savedSettings = saveFeedback.savedSettings ?: return@LaunchedEffect
        if (!draftsInitialized || saveFeedback.revision == appliedRuleRevision) return@LaunchedEffect
        if (SettingsRuleField.DAY_START in saveFeedback.savedFields) dayStartHour = savedSettings.dayStartHour.toString()
        if (SettingsRuleField.LEAVE_QUOTA in saveFeedback.savedFields) leaveQuota = savedSettings.monthlyLeaveQuota.toString()
        if (SettingsRuleField.DAILY_BONUS in saveFeedback.savedFields) dailyBonus = savedSettings.dailyBonusPoints.toString()
        if (SettingsRuleField.REMINDERS in saveFeedback.savedFields) {
            reminder1 = savedSettings.reminderTimes.getOrNull(0).orEmpty()
            reminder2 = savedSettings.reminderTimes.getOrNull(1).orEmpty()
        }
        appliedRuleRevision = saveFeedback.revision
    }
    LaunchedEffect(saveFeedback.aiConfigRevision, draftsInitialized) {
        if (!draftsInitialized || saveFeedback.aiConfigRevision == appliedAiRevision) return@LaunchedEffect
        saveFeedback.savedAiBaseUrl?.let { aiBaseUrl = it }
        saveFeedback.savedAiModel?.let { aiModel = it }
        aiApiKey = ""
        appliedAiRevision = saveFeedback.aiConfigRevision
    }
    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(context.getString(it))
            viewModel.clearMessage()
        }
    }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) viewModel.clearMessage()
    }

    Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().imePadding(),
        contentPadding = screenContentPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(stringResource(R.string.tab_settings), style = MaterialTheme.typography.titleLarge)
        }
        item {
            SettingsGroup {
                Text(stringResource(R.string.backup_title), style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.backup_weekly_reminder))
                    val reminderInteraction = rememberPressScaleInteractionSource()
                    OutlinedButton(
                        onClick = { viewModel.setWeeklyBackupReminder(!settings.weeklyBackupReminderEnabled) },
                        modifier = Modifier.pressScale(reminderInteraction),
                        interactionSource = reminderInteraction,
                        shape = EvoloCorner.Control,
                        border = BorderStroke(1.dp, EvoloTheme.colors.line),
                    ) {
                        Text(stringResource(if (settings.weeklyBackupReminderEnabled) R.string.enabled else R.string.enable))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val exportInteraction = rememberPressScaleInteractionSource()
                    OutlinedButton(
                        onClick = { exportBackup.launch("evolo-backup.json") },
                        modifier = Modifier.pressScale(exportInteraction),
                        interactionSource = exportInteraction,
                        shape = EvoloCorner.Control,
                        border = BorderStroke(1.dp, EvoloTheme.colors.line),
                    ) { Text(stringResource(R.string.backup_export)) }
                    val importInteraction = rememberPressScaleInteractionSource()
                    OutlinedButton(
                        onClick = { importBackup.launch(arrayOf("application/json", "text/json")) },
                        modifier = Modifier.pressScale(importInteraction),
                        interactionSource = importInteraction,
                        shape = EvoloCorner.Control,
                        border = BorderStroke(1.dp, EvoloTheme.colors.line),
                    ) { Text(stringResource(R.string.backup_import)) }
                }
            }
        }
        item {
            SettingsGroup {
                Text(stringResource(R.string.appearance_title), style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.theme_mode))
                    val themeInteraction = rememberPressScaleInteractionSource()
                    OutlinedButton(
                        onClick = { viewModel.setDarkTheme(!settings.darkTheme) },
                        modifier = Modifier.pressScale(themeInteraction),
                        interactionSource = themeInteraction,
                        shape = EvoloCorner.Control,
                        border = BorderStroke(1.dp, EvoloTheme.colors.line),
                    ) {
                        Text(stringResource(if (settings.darkTheme) R.string.theme_dark else R.string.theme_light))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.haptic_feedback))
                    val interaction = rememberPressScaleInteractionSource()
                    OutlinedButton(
                        onClick = { viewModel.setHapticsEnabled(!settings.hapticsEnabled) },
                        modifier = Modifier.pressScale(interaction),
                        interactionSource = interaction,
                        shape = EvoloCorner.Control,
                    ) { Text(stringResource(if (settings.hapticsEnabled) R.string.enabled else R.string.disabled)) }
                }
            }
        }
        item {
            SettingsGroup {
                Text(stringResource(R.string.ai_settings_title), style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(
                    value = aiBaseUrl,
                    onValueChange = { aiBaseUrl = it },
                    label = { Text(stringResource(R.string.ai_base_url)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = aiModel,
                    onValueChange = { aiModel = it },
                    label = { Text(stringResource(R.string.ai_model)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = aiApiKey,
                    onValueChange = { aiApiKey = it },
                    label = { Text(stringResource(R.string.ai_api_key)) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val saveInteraction = rememberPressScaleInteractionSource()
                    OutlinedButton(
                        onClick = { viewModel.saveAiConfig(aiBaseUrl, aiModel, aiApiKey) },
                        modifier = Modifier.pressScale(saveInteraction),
                        interactionSource = saveInteraction,
                        shape = EvoloCorner.Control,
                        border = BorderStroke(1.dp, EvoloTheme.colors.line),
                    ) { Text(stringResource(R.string.save)) }
                    val testInteraction = rememberPressScaleInteractionSource()
                    OutlinedButton(
                        onClick = { viewModel.testAiConnection(aiBaseUrl, aiModel, aiApiKey) },
                        modifier = Modifier.pressScale(testInteraction),
                        interactionSource = testInteraction,
                        shape = EvoloCorner.Control,
                        border = BorderStroke(1.dp, EvoloTheme.colors.line),
                    ) { Text(stringResource(R.string.ai_test_connection)) }
                }
            }
        }
        item {
            SettingsGroup {
                Text(stringResource(R.string.reminder_status_title), style = MaterialTheme.typography.labelLarge)
                val statusText = when {
                    !notificationsAllowed -> R.string.reminder_status_notifications_off
                    !exactAlarmsAllowed -> R.string.reminder_status_alarm_off
                    else -> R.string.reminder_status_ready
                }
                Text(stringResource(statusText), color = EvoloTheme.colors.inkSecondary)
                OutlinedTextField(
                    value = reminder1,
                    onValueChange = { reminder1 = it.filter { ch -> ch.isDigit() || ch == ':' }.take(5) },
                    label = { Text(stringResource(R.string.reminder_times)) },
                    placeholder = { Text(stringResource(R.string.time_example_morning)) },
                    singleLine = true,
                )
                saveFeedback.fieldErrors[SettingsRuleField.REMINDERS]?.let { Text(stringResource(it), color = EvoloTheme.colors.inkSecondary) }
                OutlinedTextField(
                    value = reminder2,
                    onValueChange = { reminder2 = it.filter { ch -> ch.isDigit() || ch == ':' }.take(5) },
                    label = { Text(stringResource(R.string.reminder_second_time)) },
                    placeholder = { Text(stringResource(R.string.time_example_evening)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = dayStartHour,
                    onValueChange = { dayStartHour = it.filter(Char::isDigit).take(2) },
                    label = { Text(stringResource(R.string.day_start_hour)) },
                    singleLine = true,
                )
                saveFeedback.fieldErrors[SettingsRuleField.DAY_START]?.let { Text(stringResource(it), color = EvoloTheme.colors.inkSecondary) }
                OutlinedTextField(
                    value = leaveQuota,
                    onValueChange = { leaveQuota = it.filter(Char::isDigit).take(2) },
                    label = { Text(stringResource(R.string.monthly_leave_quota)) },
                    singleLine = true,
                )
                saveFeedback.fieldErrors[SettingsRuleField.LEAVE_QUOTA]?.let { Text(stringResource(it), color = EvoloTheme.colors.inkSecondary) }
                OutlinedTextField(
                    value = dailyBonus,
                    onValueChange = { dailyBonus = it.filter(Char::isDigit).take(4) },
                    label = { Text(stringResource(R.string.daily_bonus_points)) },
                    singleLine = true,
                )
                saveFeedback.fieldErrors[SettingsRuleField.DAILY_BONUS]?.let { Text(stringResource(it), color = EvoloTheme.colors.inkSecondary) }
                val saveSettingsInteraction = rememberPressScaleInteractionSource()
                OutlinedButton(
                    onClick = {
                        viewModel.save(
                            dayStartHour.toIntOrNull() ?: -1,
                            leaveQuota.toIntOrNull() ?: -1,
                            dailyBonus.toIntOrNull() ?: -1,
                            listOf(reminder1, reminder2),
                        )
                    },
                    modifier = Modifier.pressScale(saveSettingsInteraction),
                    interactionSource = saveSettingsInteraction,
                    shape = EvoloCorner.Control,
                    border = BorderStroke(1.dp, EvoloTheme.colors.line),
                ) { Text(stringResource(R.string.save)) }
            }
        }
        item {
            SettingsGroup {
                val notificationInteraction = rememberPressScaleInteractionSource()
                OutlinedButton(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                        }
                    },
                    modifier = Modifier.pressScale(notificationInteraction),
                    interactionSource = notificationInteraction,
                    shape = EvoloCorner.Control,
                    border = BorderStroke(1.dp, EvoloTheme.colors.line),
                ) { Text(stringResource(R.string.enable_notifications)) }
                val alarmInteraction = rememberPressScaleInteractionSource()
                OutlinedButton(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            context.startActivity(
                                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                                    .setData(Uri.parse("package:${context.packageName}")),
                            )
                        }
                    },
                    modifier = Modifier.pressScale(alarmInteraction),
                    interactionSource = alarmInteraction,
                    shape = EvoloCorner.Control,
                    border = BorderStroke(1.dp, EvoloTheme.colors.line),
                ) { Text(stringResource(R.string.allow_exact_alarm)) }
                val batteryInteraction = rememberPressScaleInteractionSource()
                OutlinedButton(
                    onClick = {
                        try {
                            context.startActivity(
                                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                                    .setData(Uri.parse("package:${context.packageName}")),
                            )
                        } catch (_: Exception) {
                            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(Uri.parse("package:${context.packageName}")))
                        }
                    },
                    modifier = Modifier.pressScale(batteryInteraction),
                    interactionSource = batteryInteraction,
                    shape = EvoloCorner.Control,
                    border = BorderStroke(1.dp, EvoloTheme.colors.line),
                ) { Text(stringResource(R.string.ignore_battery_optimization)) }
                val guideInteraction = rememberPressScaleInteractionSource()
                OutlinedButton(
                    onClick = onOpenBatteryGuide,
                    modifier = Modifier.pressScale(guideInteraction),
                    interactionSource = guideInteraction,
                    shape = EvoloCorner.Control,
                    border = BorderStroke(1.dp, EvoloTheme.colors.line),
                ) { Text(stringResource(R.string.battery_guide_title)) }
                val testReminderInteraction = rememberPressScaleInteractionSource()
                OutlinedButton(
                    onClick = { viewModel.scheduleTestReminder() },
                    modifier = Modifier.pressScale(testReminderInteraction),
                    interactionSource = testReminderInteraction,
                    shape = EvoloCorner.Control,
                    border = BorderStroke(1.dp, EvoloTheme.colors.line),
                ) { Text(stringResource(R.string.test_reminder)) }
            }
        }
        item {
            Text(stringResource(R.string.app_version, "1.0"), style = MaterialTheme.typography.labelSmall, color = EvoloTheme.colors.inkSecondary)
        }
        item { Spacer(Modifier.height(8.dp)) }
    }

    SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter),
    )
    }
    importUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { importUri = null },
            title = { Text(stringResource(R.string.backup_confirm_title)) },
            text = { Text(stringResource(R.string.backup_confirm_body)) },
            confirmButton = {
                val confirmInteraction = rememberPressScaleInteractionSource()
                TextButton(onClick = { viewModel.importBackup(uri); importUri = null }, modifier = Modifier.pressScale(confirmInteraction), interactionSource = confirmInteraction) {
                    Text(stringResource(R.string.backup_confirm_apply))
                }
            },
            dismissButton = {
                val cancelInteraction = rememberPressScaleInteractionSource()
                TextButton(onClick = { importUri = null }, modifier = Modifier.pressScale(cancelInteraction), interactionSource = cancelInteraction) { Text(stringResource(R.string.cancel)) }
            },
            containerColor = EvoloTheme.colors.surface,
        )
    }
}

@Composable
private fun SettingsGroup(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = EvoloCorner.Card,
        colors = CardDefaults.cardColors(containerColor = EvoloTheme.colors.surface),
        border = BorderStroke(1.dp, EvoloTheme.colors.line),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}
