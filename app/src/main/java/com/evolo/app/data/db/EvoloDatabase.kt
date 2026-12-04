package com.evolo.app.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        TaskEntity::class,
        CheckInEntity::class,
        PointsLedgerEntity::class,
        RewardEntity::class,
        RedemptionEntity::class,
        WeeklyReviewEntity::class,
        ReviewAdjustmentEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class EvoloDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun checkInDao(): CheckInDao
    abstract fun pointsLedgerDao(): PointsLedgerDao
    abstract fun rewardDao(): RewardDao
    abstract fun redemptionDao(): RedemptionDao
    abstract fun reviewDao(): ReviewDao
}
