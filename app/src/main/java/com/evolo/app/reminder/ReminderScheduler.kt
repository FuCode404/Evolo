package com.evolo.app.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.evolo.app.data.db.TaskDao
import com.evolo.app.data.settings.SettingsStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val taskDao: TaskDao,
    private val settingsStore: SettingsStore,
) {
    private val alarmManager: AlarmManager =
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    suspend fun scheduleNext() {
        val settings = settingsStore.get()
        val allTaskTimes = taskDao.getAll().mapNotNull { it.reminderTime }
        val taskTimes = taskDao.getActive().mapNotNull { it.reminderTime }
        val times = ReminderScheduleRules.select(settings.reminderTimes, taskTimes)
        (settings.reminderTimes + allTaskTimes).distinct().forEach(::cancelTime)
        if (!canScheduleExactAlarms()) return
        times.forEach { scheduleTime(it, nextTrigger(it)) }
    }

    fun canScheduleExactAlarms(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    suspend fun configuredReminderTimes(): List<String> {
        val settings = settingsStore.get()
        val taskTimes = taskDao.getActive().mapNotNull { it.reminderTime }
        return ReminderScheduleRules.select(settings.reminderTimes, taskTimes)
    }

    suspend fun replaceSchedule(previousTimes: Collection<String>) {
        previousTimes.distinct().forEach(::cancelTime)
        scheduleNext()
    }

    fun scheduleTest() {
        if (!canScheduleExactAlarms()) {
            throw SecurityException("Exact alarm permission is not granted")
        }
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(ACTION_REMINDER)
            .putExtra(EXTRA_TEST, true)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            TEST_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarmManager.setExactAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            System.currentTimeMillis() + TEST_DELAY_MILLIS,
            pendingIntent,
        )
    }

    private fun scheduleTime(time: String, triggerAt: Instant) {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(ACTION_REMINDER)
            .putExtra(EXTRA_TIME, time)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            time.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        check(canScheduleExactAlarms())
        alarmManager.setExactAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAt.toEpochMilli(),
            pendingIntent,
        )
    }

    private fun cancelTime(time: String) {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(ACTION_REMINDER)
            .putExtra(EXTRA_TIME, time)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            time.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    private fun nextTrigger(time: String): Instant {
        val zoneId = ZoneId.systemDefault()
        val localTime = LocalTime.parse(time)
        val now = LocalDateTime.now(zoneId)
        var next = LocalDate.now(zoneId).atTime(localTime)
        if (!next.isAfter(now)) next = next.plusDays(1)
        return next.atZone(zoneId).toInstant()
    }

    companion object {
        const val ACTION_REMINDER = "com.evolo.app.action.REMINDER"
        const val EXTRA_TIME = "reminder_time"
        const val EXTRA_TEST = "test_reminder"
        const val TEST_REQUEST_CODE = 0xE701
        const val TEST_DELAY_MILLIS = 60_000L
    }
}

internal object ReminderScheduleRules {
    fun select(settingsTimes: Collection<String>, taskTimes: Collection<String>): List<String> =
        (settingsTimes + taskTimes).map(String::trim).filter(String::isNotEmpty).distinct().sorted().take(2)
}
