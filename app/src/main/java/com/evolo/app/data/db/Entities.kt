package com.evolo.app.data.db

import androidx.room.Entity
import androidx.room.ColumnInfo
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
enum class ScheduleType {
    DAILY,
    WEEKDAYS,
}

@Serializable
enum class CheckInStatus {
    DONE,
    LEAVE,
}

@Serializable
enum class LedgerReason {
    TASK_DONE,
    DAY_BONUS,
    STREAK_BONUS,
    REDEEM,
    REVOKE,
}

@Serializable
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

@Serializable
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

@Serializable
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

@Serializable
@Entity(tableName = "rewards", indices = [Index("active")])
data class RewardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val cost: Int,
    val note: String? = null,
    val active: Boolean = true,
    val createdAt: Long,
)

@Serializable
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

@Serializable
enum class ReviewStatus {
    PENDING,
    APPLIED,
}

@Serializable
@Entity(
    tableName = "weekly_reviews",
    indices = [Index(value = ["weekStartEpochDay"], unique = true)],
)
data class WeeklyReviewEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val weekStartEpochDay: Long,
    val overallRate: Double,
    val summary: String,
    val encouragement: String,
    @ColumnInfo(defaultValue = "'PENDING'") val status: ReviewStatus = ReviewStatus.PENDING,
    val createdAt: Long,
)

@Serializable
@Entity(
    tableName = "review_adjustments",
    foreignKeys = [
        ForeignKey(
            entity = WeeklyReviewEntity::class,
            parentColumns = ["id"],
            childColumns = ["reviewId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("reviewId"), Index("taskId")],
)
data class ReviewAdjustmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val reviewId: Long,
    val taskId: Long,
    val taskTitle: String,
    val action: String,
    val currentValue: Int,
    val newValue: Int,
    val reason: String,
    @ColumnInfo(defaultValue = "0") val selected: Boolean = false,
    @ColumnInfo(defaultValue = "0") val applied: Boolean = false,
)
