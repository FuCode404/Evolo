package com.evolo.app.data.backup

import com.evolo.app.data.db.CheckInEntity
import com.evolo.app.data.db.CheckInStatus
import com.evolo.app.data.db.LedgerReason
import com.evolo.app.data.db.PointsLedgerEntity
import com.evolo.app.data.db.RedemptionEntity
import com.evolo.app.data.db.ReviewAdjustmentEntity
import com.evolo.app.data.db.ReviewStatus
import com.evolo.app.data.db.RewardEntity
import com.evolo.app.data.db.ScheduleType
import com.evolo.app.data.db.TaskEntity
import com.evolo.app.data.db.WeeklyReviewEntity
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupArchiveCodecTest {
    @Test
    fun `round trips every database table without secret fields`() {
        val monday = LocalDate.parse("2026-11-30").toEpochDay()
        val archive = BackupArchive(
            tasks = listOf(TaskEntity(id = 1, title = "Read", scheduleType = ScheduleType.WEEKDAYS, weekdayMask = 5, createdAt = 1)),
            checkIns = listOf(CheckInEntity(id = 2, taskId = 1, epochDay = monday, status = CheckInStatus.DONE, actualMinutes = 8, createdAt = 2)),
            pointsLedger = listOf(PointsLedgerEntity(id = 3, delta = 10, reason = LedgerReason.TASK_DONE, refId = 2, epochDay = monday, createdAt = 3)),
            rewards = listOf(RewardEntity(id = 4, name = "Rest", cost = 50, createdAt = 4)),
            redemptions = listOf(RedemptionEntity(id = 5, rewardId = 4, cost = 50, redeemedAt = 5)),
            weeklyReviews = listOf(WeeklyReviewEntity(id = 6, weekStartEpochDay = monday, overallRate = 0.5, summary = "Summary", encouragement = "Keep going", status = ReviewStatus.PENDING, createdAt = 6)),
            reviewAdjustments = listOf(ReviewAdjustmentEntity(id = 7, reviewId = 6, taskId = 1, taskTitle = "Read", action = "DECREASE_TARGET", currentValue = 10, newValue = 8, reason = "Easier", selected = true)),
        )

        val encoded = BackupArchiveCodec.encode(archive)
        val decoded = BackupArchiveCodec.decode(encoded)

        assertEquals(archive, decoded)
        assertFalse(encoded.contains("apiKey"))
        assertFalse(encoded.contains("encrypted_api_key"))
    }

    @Test
    fun `rejects unsupported versions and broken relationships`() {
        assertThrows(IllegalArgumentException::class.java) {
            BackupArchiveCodec.decode("""{"schemaVersion":99,"tasks":[],"checkIns":[],"pointsLedger":[],"rewards":[],"redemptions":[],"weeklyReviews":[],"reviewAdjustments":[]}""")
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupArchiveCodec.encode(
                BackupArchive(
                    tasks = emptyList(),
                    checkIns = listOf(CheckInEntity(id = 1, taskId = 999, epochDay = 1, status = CheckInStatus.DONE, createdAt = 1)),
                    pointsLedger = emptyList(),
                    rewards = emptyList(),
                    redemptions = emptyList(),
                ),
            )
        }
    }
}
