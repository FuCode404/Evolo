package com.evolo.app.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `weekly_reviews` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `weekStartEpochDay` INTEGER NOT NULL,
                `overallRate` REAL NOT NULL,
                `summary` TEXT NOT NULL,
                `encouragement` TEXT NOT NULL,
                `status` TEXT NOT NULL DEFAULT 'PENDING',
                `createdAt` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_weekly_reviews_weekStartEpochDay` " +
                "ON `weekly_reviews` (`weekStartEpochDay`)",
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `review_adjustments` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `reviewId` INTEGER NOT NULL,
                `taskId` INTEGER NOT NULL,
                `taskTitle` TEXT NOT NULL,
                `action` TEXT NOT NULL,
                `currentValue` INTEGER NOT NULL,
                `newValue` INTEGER NOT NULL,
                `reason` TEXT NOT NULL,
                `selected` INTEGER NOT NULL DEFAULT 0,
                `applied` INTEGER NOT NULL DEFAULT 0,
                FOREIGN KEY(`reviewId`) REFERENCES `weekly_reviews`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_review_adjustments_reviewId` ON `review_adjustments` (`reviewId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_review_adjustments_taskId` ON `review_adjustments` (`taskId`)")
    }
}
