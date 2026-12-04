package com.evolo.app.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class ScheduleType {
    DAILY,
    WEEKDAYS,
}

enum class CheckInStatus {
    DONE,
    LEAVE,
}

enum class LedgerReason {
    TASK_DONE,
    DAY_BONUS,
    STREAK_BONUS,
    REDEEM,
    REVOKE,
}

@Entity(
    tableName = "tasks",
    indices = [Index("archived"), Index("sortOrder")],
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val note: String? = null,
    val scheduleType: ScheduleType = ScheduleType.DAILY,
    val weekdayMask: Int = 0x7f,
    val targetMinutes: Int? = null,
    val points: Int = 10,
    val reminderTime: String? = null,
    val archived: Boolean = false,
    val archivedAtEpochDay: Long? = null,
    val sortOrder: Int = 0,
    val createdAt: Long,
)

@Entity(
    tableName = "check_ins",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["taskId", "epochDay"], unique = true),
        Index("epochDay"),
    ],
)
data class CheckInEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val epochDay: Long,
    val status: CheckInStatus,
    val actualMinutes: Int? = null,
    val note: String? = null,
    val createdAt: Long,
)

@Entity(
    tableName = "points_ledger",
    indices = [Index("epochDay"), Index("reason")],
)
data class PointsLedgerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val delta: Int,
    val reason: LedgerReason,
    val refId: Long? = null,
    val epochDay: Long,
    val createdAt: Long,
)

@Entity(tableName = "rewards", indices = [Index("active")])
data class RewardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val cost: Int,
    val note: String? = null,
    val active: Boolean = true,
    val createdAt: Long,
)

@Entity(
    tableName = "redemptions",
    foreignKeys = [
        ForeignKey(
            entity = RewardEntity::class,
            parentColumns = ["id"],
            childColumns = ["rewardId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("rewardId"), Index("redeemedAt")],
)
data class RedemptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rewardId: Long,
    val cost: Int,
    val redeemedAt: Long,
)
