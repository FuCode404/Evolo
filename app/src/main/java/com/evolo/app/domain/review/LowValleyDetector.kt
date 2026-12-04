package com.evolo.app.domain.review

import com.evolo.app.data.db.CheckInEntity
import com.evolo.app.data.db.TaskEntity
import com.evolo.app.domain.TaskSchedule
import java.time.ZoneId

data class LowValleyCandidate(
    val taskId: Long,
    val title: String,
    val firstMissedEpochDay: Long,
    val secondMissedEpochDay: Long,
)

object LowValleyDetector {
    fun find(
        todayEpochDay: Long,
        tasks: List<TaskEntity>,
        checkIns: List<CheckInEntity>,
        zoneId: ZoneId,
        dayStartHour: Int,
    ): LowValleyCandidate? {
        val checkInsByTaskAndDay = checkIns.associateBy { it.taskId to it.epochDay }
        return tasks.mapNotNull { task ->
            val missed = (1L..14L).asSequence()
                .map { todayEpochDay - it }
                .filter { epochDay ->
                    TaskSchedule.wasActiveOn(task, epochDay, zoneId, dayStartHour) &&
                        TaskSchedule.isScheduled(task.scheduleType, task.weekdayMask, epochDay)
                }
                .takeWhile { epochDay -> checkInsByTaskAndDay[task.id to epochDay] == null }
                .take(2)
                .toList()
            if (missed.size < 2) null else LowValleyCandidate(
                taskId = task.id,
                title = task.title,
                firstMissedEpochDay = missed[1],
                secondMissedEpochDay = missed[0],
            )
        }.maxByOrNull(LowValleyCandidate::secondMissedEpochDay)
    }
}
