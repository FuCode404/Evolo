package com.evolo.app.domain

import com.evolo.app.data.db.ScheduleType
import com.evolo.app.data.db.TaskEntity
import java.time.LocalDate
import java.time.ZoneId
import java.time.Instant

object TaskSchedule {
    fun isScheduled(scheduleType: ScheduleType, weekdayMask: Int, epochDay: Long): Boolean =
        when (scheduleType) {
            ScheduleType.DAILY -> true
            ScheduleType.WEEKDAYS -> {
                val dayBit = 1 shl (LocalDate.ofEpochDay(epochDay).dayOfWeek.value - 1)
                weekdayMask and dayBit != 0
            }
        }

    fun dueTasks(tasks: List<TaskEntity>, epochDay: Long): List<TaskEntity> =
        tasks.filter { task ->
            !task.archived && isScheduled(task.scheduleType, task.weekdayMask, epochDay)
        }

    fun wasActiveOn(
        task: TaskEntity,
        epochDay: Long,
        zoneId: ZoneId,
        dayStartHour: Int,
    ): Boolean {
        val createdDay = DayClock.todayEpochDay(
            Instant.ofEpochMilli(task.createdAt),
            zoneId,
            dayStartHour,
        )
        return createdDay <= epochDay &&
            (task.archivedAtEpochDay == null || epochDay < task.archivedAtEpochDay)
    }
}
