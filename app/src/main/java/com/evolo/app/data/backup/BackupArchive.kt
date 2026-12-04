package com.evolo.app.data.backup

import com.evolo.app.data.db.CheckInEntity
import com.evolo.app.data.db.PointsLedgerEntity
import com.evolo.app.data.db.RedemptionEntity
import com.evolo.app.data.db.ReviewAdjustmentEntity
import com.evolo.app.data.db.RewardEntity
import com.evolo.app.data.db.TaskEntity
import com.evolo.app.data.db.WeeklyReviewEntity
import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

@Serializable
data class BackupArchive(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val tasks: List<TaskEntity>,
    val checkIns: List<CheckInEntity>,
    val pointsLedger: List<PointsLedgerEntity>,
    val rewards: List<RewardEntity>,
    val redemptions: List<RedemptionEntity>,
    val weeklyReviews: List<WeeklyReviewEntity> = emptyList(),
    val reviewAdjustments: List<ReviewAdjustmentEntity> = emptyList(),
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
        val json = Json {
            encodeDefaults = true
            explicitNulls = true
            prettyPrint = true
            ignoreUnknownKeys = false
        }
    }
}

object BackupArchiveCodec {
    fun encode(archive: BackupArchive): String {
        validate(archive)
        return BackupArchive.json.encodeToString(BackupArchive.serializer(), archive)
    }

    fun decode(text: String): BackupArchive {
        val archive = try {
            BackupArchive.json.decodeFromString(BackupArchive.serializer(), text)
        } catch (error: SerializationException) {
            throw IllegalArgumentException("Backup JSON is invalid", error)
        }
        validate(archive)
        return archive
    }

    fun validate(archive: BackupArchive) {
        require(archive.schemaVersion == BackupArchive.CURRENT_SCHEMA_VERSION) { "Unsupported backup version" }
        requireUniqueIds(archive.tasks.map(TaskEntity::id))
        requireUniqueIds(archive.checkIns.map(CheckInEntity::id))
        requireUniqueIds(archive.pointsLedger.map(PointsLedgerEntity::id))
        requireUniqueIds(archive.rewards.map(RewardEntity::id))
        requireUniqueIds(archive.redemptions.map(RedemptionEntity::id))
        requireUniqueIds(archive.weeklyReviews.map(WeeklyReviewEntity::id))
        requireUniqueIds(archive.reviewAdjustments.map(ReviewAdjustmentEntity::id))
        val taskIds = archive.tasks.mapTo(mutableSetOf(), TaskEntity::id)
        val rewardIds = archive.rewards.mapTo(mutableSetOf(), RewardEntity::id)
        val reviewIds = archive.weeklyReviews.mapTo(mutableSetOf(), WeeklyReviewEntity::id)
        require(archive.tasks.all { it.id > 0 && it.title.isNotBlank() && it.points in 1..50 })
        require(archive.checkIns.all { it.taskId in taskIds })
        require(archive.checkIns.map { it.taskId to it.epochDay }.distinct().size == archive.checkIns.size)
        require(archive.rewards.all { it.id > 0 && it.name.isNotBlank() && it.cost > 0 })
        require(archive.redemptions.all { it.rewardId in rewardIds && it.cost > 0 })
        require(archive.weeklyReviews.all {
            it.id > 0 && it.overallRate in 0.0..1.0 && it.summary.isNotBlank() &&
                LocalDate.ofEpochDay(it.weekStartEpochDay).dayOfWeek == DayOfWeek.MONDAY
        })
        require(archive.reviewAdjustments.all { it.reviewId in reviewIds && it.taskId in taskIds })
    }

    private fun requireUniqueIds(ids: List<Long>) {
        require(ids.all { it > 0 } && ids.distinct().size == ids.size) { "Backup contains invalid IDs" }
    }
}
