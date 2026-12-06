package com.evolo.app.data.repo

import com.evolo.app.data.db.ScheduleType
import com.evolo.app.data.db.TaskDao
import com.evolo.app.data.db.TaskEntity
import com.evolo.app.reminder.ReminderScheduler
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

data class TaskInput(
    val id: Long? = null,
    val title: String,
    val note: String? = null,
    val scheduleType: ScheduleType = ScheduleType.DAILY,
    val weekdayMask: Int = 0x7f,
    val targetMinutes: Int? = null,
    val points: Int = 10,
    val reminderTime: String? = null,
)

@Singleton
class TaskRepository @Inject constructor(
    private val taskDao: TaskDao,
    private val reminderScheduler: ReminderScheduler,
) {
    fun observeActive(): Flow<List<TaskEntity>> = taskDao.observeActive()

    suspend fun getActive(): List<TaskEntity> = taskDao.getActive()

    suspend fun getById(taskId: Long): TaskEntity? = taskDao.getById(taskId)

    suspend fun save(input: TaskInput): Long {
        val previousReminderTimes = taskDao.getActive().mapNotNull(TaskEntity::reminderTime)
        val title = input.title.trim()
        require(title.isNotEmpty()) { "任务名称不能为空" }
        require(input.points in 1..50) { "积分须为 1 到 50" }
        require(input.targetMinutes == null || input.targetMinutes in 1..180) {
            "目标时长须为 1 到 180 分钟"
        }
        require(input.weekdayMask in 0..0x7f) { "星期选择无效" }
        if (input.scheduleType == ScheduleType.WEEKDAYS) {
            require(input.weekdayMask != 0) { "至少选择一天" }
        }
        val reminderTime = input.reminderTime
            ?.trim()
            ?.takeIf(String::isNotEmpty)
            ?.let { LocalTime.parse(it).format(DateTimeFormatter.ofPattern("HH:mm")) }

        val current = input.id?.let { taskDao.getById(it) }
        if (input.id != null) require(current != null && !current.archived) { "任务已归档" }
        val task = TaskEntity(
            id = current?.id ?: 0,
            title = title,
            note = input.note?.trim()?.takeIf(String::isNotEmpty),
            scheduleType = input.scheduleType,
            weekdayMask = if (input.scheduleType == ScheduleType.DAILY) 0x7f else input.weekdayMask,
            targetMinutes = input.targetMinutes,
            points = input.points,
            reminderTime = reminderTime,
            archived = false,
            archivedAtEpochDay = null,
            sortOrder = current?.sortOrder ?: (taskDao.getActive().maxOfOrNull(TaskEntity::sortOrder)?.plus(1) ?: 0),
            createdAt = current?.createdAt ?: System.currentTimeMillis(),
        )

        val savedId = if (current == null) {
            taskDao.insert(task)
        } else {
            taskDao.update(task)
            task.id
        }
        reminderScheduler.replaceSchedule(previousReminderTimes)
        return savedId
    }

    suspend fun archive(taskId: Long, epochDay: Long) {
        val previousReminderTimes = taskDao.getActive().mapNotNull(TaskEntity::reminderTime)
        val task = taskDao.getById(taskId) ?: return
        if (task.archived) return
        taskDao.update(task.copy(archived = true, archivedAtEpochDay = epochDay))
        reminderScheduler.replaceSchedule(previousReminderTimes)
    }

    suspend fun restore(taskId: Long) = restore(taskId, taskDao, reminderScheduler::replaceSchedule)

    suspend fun move(taskId: Long, offset: Int) {
        val tasks = taskDao.getActive()
        val from = tasks.indexOfFirst { it.id == taskId }
        val to = from + offset.coerceIn(-1, 1)
        if (from < 0 || to !in tasks.indices) return

        val reordered = tasks.toMutableList().apply {
            add(to, removeAt(from))
        }
        reordered.forEachIndexed { index, task ->
            if (task.sortOrder != index) taskDao.update(task.copy(sortOrder = index))
        }
    }

    companion object {
        internal suspend fun restore(taskId: Long, taskDao: TaskDao, reschedule: suspend (Collection<String>) -> Unit) {
            val task = taskDao.getById(taskId) ?: return
            if (!task.archived) return
            val previousTimes = taskDao.getActive().mapNotNull(TaskEntity::reminderTime)
            taskDao.update(restoredTask(task))
            reschedule(previousTimes)
        }

        internal fun restoredTask(task: TaskEntity): TaskEntity = task.copy(archived = false, archivedAtEpochDay = null)
    }
}
