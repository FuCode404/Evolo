package com.evolo.app.ui.settings

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.evolo.app.reminder.ReminderReceiver

data class ReminderStatus(
    val notificationsEnabled: Boolean,
    val exactAlarmEnabled: Boolean,
    val batteryUnrestricted: Boolean,
) {
    val readyCount: Int get() = listOf(notificationsEnabled, exactAlarmEnabled, batteryUnrestricted).count { it }
    val allReady: Boolean get() = readyCount == 3
}

@Composable
fun rememberReminderStatus(refreshKey: Any? = Unit): ReminderStatus? {
    val context = LocalContext.current
    var status by remember(context) { mutableStateOf<ReminderStatus?>(null) }
    fun refresh() {
        status = readReminderStatus(context)
    }
    LifecycleResumeEffect(context, refreshKey) {
        refresh()
        onPauseOrDispose { }
    }
    LaunchedEffect(context, refreshKey) { refresh() }
    return status
}

private fun readReminderStatus(context: Context): ReminderStatus {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    val channelEnabled = Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .getNotificationChannel(ReminderReceiver.CHANNEL_ID)?.importance != NotificationManager.IMPORTANCE_NONE
    val notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled() && channelEnabled &&
        (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
    val exactAlarmEnabled = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
    return ReminderStatus(
        notificationsEnabled = notificationsEnabled,
        exactAlarmEnabled = exactAlarmEnabled,
        batteryUnrestricted = powerManager.isIgnoringBatteryOptimizations(context.packageName),
    )
}
