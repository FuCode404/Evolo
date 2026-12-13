package com.evolo.app.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.evolo.app.MainActivity
import com.evolo.app.R
import com.evolo.app.data.db.CheckInStatus
import com.evolo.app.data.db.EvoloDatabase
import com.evolo.app.data.settings.SettingsStore
import com.evolo.app.domain.DayClock
import com.evolo.app.domain.TaskSchedule
import dagger.hilt.android.AndroidEntryPoint
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ReminderReceiver : BroadcastReceiver() {
    @Inject lateinit var database: EvoloDatabase
    @Inject lateinit var settingsStore: SettingsStore
    @Inject lateinit var reminderScheduler: ReminderScheduler

    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val isTest = intent?.getBooleanExtra(ReminderScheduler.EXTRA_TEST, false) == true
                val pendingCount = if (isTest) 0 else pendingTaskCount()
                if (isTest || pendingCount > 0) showNotification(appContext, pendingCount, isTest)
                reminderScheduler.scheduleNext()
            } catch (error: Exception) {
                Log.e(TAG, "Could not deliver or reschedule a reminder", error)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun pendingTaskCount(): Int {
        val settings = settingsStore.get()
        val now = Instant.now()
        val zoneId = ZoneId.systemDefault()
        val epochDay = DayClock.todayEpochDay(now, zoneId, settings.dayStartHour)
        val tasks = TaskSchedule.dueTasks(database.taskDao().getActive(), epochDay)
        if (tasks.isEmpty()) return 0
        val checkedIds = database.checkInDao().getForDay(epochDay)
            .filter { it.status == CheckInStatus.DONE || it.status == CheckInStatus.LEAVE }
            .mapTo(mutableSetOf()) { it.taskId }
        return tasks.count { it.id !in checkedIds }
    }

    private fun showNotification(context: Context, pendingCount: Int, isTest: Boolean) {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notification_channel),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = context.getString(R.string.notification_channel_description)
                },
            )
        }
        val openToday = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val body = if (isTest) context.getString(R.string.test_reminder_notification)
        else context.getString(R.string.app_today_notification, pendingCount)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setLargeIcon(createNotificationAppIcon(context))
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(body)
            .setContentIntent(openToday)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification) }
    }

    private fun createNotificationAppIcon(context: Context): Bitmap {
        val size = (48 * context.resources.displayMetrics.density).toInt().coerceAtLeast(1)
        return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { bitmap ->
            val icon = checkNotNull(ContextCompat.getDrawable(context, R.mipmap.ic_launcher))
            icon.setBounds(0, 0, size, size)
            icon.draw(Canvas(bitmap))
        }
    }

    companion object {
        private const val TAG = "EvoloReminder"
        const val CHANNEL_ID = "daily_reminders"
        const val NOTIFICATION_ID = 701
    }
}
