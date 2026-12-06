package com.evolo.app.ui.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.evolo.app.R
import com.evolo.app.ui.components.EvoloCard
import com.evolo.app.ui.components.EvoloSecondaryButton
import com.evolo.app.ui.components.EvoloSectionTitle
import com.evolo.app.ui.theme.EvoloSpacing
import com.evolo.app.ui.theme.EvoloTheme
import com.evolo.app.ui.theme.pressScale
import com.evolo.app.ui.theme.rememberPressScaleInteractionSource
import com.evolo.app.ui.theme.screenContentPadding

@Composable
fun BatteryGuideScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val message by viewModel.message.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val status = rememberReminderStatus()
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(context.getString(it))
            viewModel.clearMessage()
        }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = screenContentPadding(),
            verticalArrangement = Arrangement.spacedBy(EvoloSpacing.md),
        ) {
            item(key = "guide-header") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val interaction = rememberPressScaleInteractionSource()
                    IconButton(onClick = onBack, modifier = Modifier.pressScale(interaction), interactionSource = interaction) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                    Text(stringResource(R.string.battery_guide_title), style = EvoloTheme.typography.title, color = EvoloTheme.colors.ink)
                }
            }
            item {
                EvoloSectionTitle(stringResource(R.string.reminder_background_title))
            }
            item {
                ReminderStatusRow(
                    title = stringResource(R.string.battery_guide_notifications),
                    ready = status?.notificationsEnabled,
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && status?.notificationsEnabled != true) {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                        }
                    },
                )
            }
            item {
                ReminderStatusRow(
                    title = stringResource(R.string.exact_alarm_title),
                    ready = status?.exactAlarmEnabled,
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).setData(Uri.parse("package:${context.packageName}")))
                        }
                    },
                )
            }
            item {
                ReminderStatusRow(
                    title = stringResource(R.string.battery_guide_battery),
                    ready = status?.batteryUnrestricted,
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).setData(Uri.parse("package:${context.packageName}")))
                        }.onFailure {
                            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(Uri.parse("package:${context.packageName}")))
                        }
                    },
                )
            }
            item {
                EvoloSecondaryButton(
                    stringResource(R.string.test_reminder),
                    viewModel::scheduleTestReminder,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun ReminderStatusRow(title: String, ready: Boolean?, onClick: () -> Unit) {
    val interaction = rememberPressScaleInteractionSource()
    EvoloCard(
        modifier = Modifier.fillMaxWidth().pressScale(interaction).clickable(interactionSource = interaction, indication = null, onClick = onClick),
    ) {
        Row(
            Modifier.fillMaxWidth().height(64.dp).padding(horizontal = EvoloSpacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(EvoloSpacing.sm),
        ) {
            val stateText = when (ready) {
                true -> stringResource(R.string.guide_status_ready)
                false -> stringResource(R.string.guide_status_needed)
                null -> stringResource(R.string.reminder_status_checking)
            }
            Box(Modifier.size(8.dp).background(if (ready == true) EvoloTheme.colors.ink else EvoloTheme.colors.ink.copy(alpha = 0.24f), CircleShape))
            Text(title, modifier = Modifier.weight(1f), style = EvoloTheme.typography.body, color = EvoloTheme.colors.ink)
            Text(stateText, style = EvoloTheme.typography.caption, color = EvoloTheme.colors.inkSecondary)
        }
    }
}
