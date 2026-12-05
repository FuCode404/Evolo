package com.evolo.app.ui.settings

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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

@Composable
fun BatteryGuideScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val message by viewModel.message.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    var notificationsEnabled by remember { mutableStateOf(false) }
    var exactAlarmEnabled by remember { mutableStateOf(true) }
    var batteryUnrestricted by remember { mutableStateOf(false) }

    fun refreshStatus() {
        val manager = context.getSystemService(android.content.Context.ALARM_SERVICE) as AlarmManager
        val power = context.getSystemService(android.content.Context.POWER_SERVICE) as PowerManager
        val channelEnabled = Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            (context.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as NotificationManager)
                .getNotificationChannel(com.evolo.app.reminder.ReminderReceiver.CHANNEL_ID)
                ?.importance != NotificationManager.IMPORTANCE_NONE
        notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled() && channelEnabled &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED)
        exactAlarmEnabled = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()
        batteryUnrestricted = power.isIgnoringBatteryOptimizations(context.packageName)
    }

    LifecycleResumeEffect(Unit) {
        refreshStatus()
        onPauseOrDispose { }
    }
    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(context.getString(it))
            viewModel.clearMessage()
        }
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        refreshStatus()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 20.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val backInteraction = rememberPressScaleInteractionSource()
            IconButton(onClick = onBack, modifier = Modifier.pressScale(backInteraction), interactionSource = backInteraction) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
            Text(stringResource(R.string.battery_guide_title), style = MaterialTheme.typography.titleLarge)
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                GuideCard(
                    title = stringResource(R.string.battery_guide_battery),
                    status = if (batteryUnrestricted) R.string.guide_status_ready else R.string.guide_status_needed,
                    body = stringResource(R.string.battery_guide_battery_body),
                    action = stringResource(R.string.ignore_battery_optimization),
                    onAction = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                                    .setData(Uri.parse("package:${context.packageName}")),
                            )
                        }.onFailure {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                    .setData(Uri.parse("package:${context.packageName}")),
                            )
                        }
                    },
                )
            }
            item {
                GuideCard(
                    title = stringResource(R.string.battery_guide_notifications),
                    status = if (notificationsEnabled) R.string.guide_status_ready else R.string.guide_status_needed,
                    body = stringResource(R.string.battery_guide_notifications_body),
                    action = stringResource(R.string.enable_notifications),
                    onAction = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            context.startActivity(
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                            )
                        }
                    },
                )
            }
            item {
                GuideCard(
                    title = stringResource(R.string.exact_alarm_title),
                    status = if (exactAlarmEnabled) R.string.guide_status_ready else R.string.guide_status_needed,
                    body = stringResource(R.string.exact_alarm_body),
                    action = stringResource(R.string.allow_exact_alarm),
                    onAction = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            context.startActivity(
                                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                                    .setData(Uri.parse("package:${context.packageName}")),
                            )
                        }
                    },
                )
            }
            item {
                GuideCard(
                    title = stringResource(R.string.battery_guide_magic_title),
                    body = stringResource(R.string.battery_guide_magic_path),
                )
            }
            item {
                val testInteraction = rememberPressScaleInteractionSource()
                OutlinedButton(
                    onClick = viewModel::scheduleTestReminder,
                    modifier = Modifier.fillMaxWidth().pressScale(testInteraction),
                    interactionSource = testInteraction,
                    shape = EvoloCorner.Control,
                    border = BorderStroke(1.dp, EvoloTheme.colors.line),
                ) { Text(stringResource(R.string.test_reminder)) }
                Spacer(Modifier.height(8.dp))
            }
        }
        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
private fun GuideCard(
    title: String,
    status: Int? = null,
    body: String,
    action: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = EvoloCorner.Card,
        colors = CardDefaults.cardColors(containerColor = EvoloTheme.colors.surface),
        border = BorderStroke(1.dp, EvoloTheme.colors.line),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                status?.let { Text(stringResource(it), color = EvoloTheme.colors.inkSecondary) }
            }
            Text(body, color = EvoloTheme.colors.inkSecondary)
            if (action != null && onAction != null) {
                val actionInteraction = rememberPressScaleInteractionSource()
                OutlinedButton(
                    onClick = onAction,
                    modifier = Modifier.pressScale(actionInteraction),
                    interactionSource = actionInteraction,
                    shape = EvoloCorner.Control,
                    border = BorderStroke(1.dp, EvoloTheme.colors.line),
                ) { Text(action) }
            }
        }
    }
}
