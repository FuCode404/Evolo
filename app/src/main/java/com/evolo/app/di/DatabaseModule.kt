package com.evolo.app.di

import android.content.Context
import androidx.room.Room
import com.evolo.app.data.db.CheckInDao
import com.evolo.app.data.db.EvoloDatabase
import com.evolo.app.data.db.PointsLedgerDao
import com.evolo.app.data.db.RedemptionDao
import com.evolo.app.data.db.RewardDao
import com.evolo.app.data.db.TaskDao
import com.evolo.app.data.db.MIGRATION_1_2
import com.evolo.app.data.db.ReviewDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): EvoloDatabase =
        Room.databaseBuilder(context, EvoloDatabase::class.java, "evolo.db")
            .addMigrations(MIGRATION_1_2)
            .build()

    @Provides
    fun provideTaskDao(database: EvoloDatabase): TaskDao = database.taskDao()

    @Provides
    fun provideCheckInDao(database: EvoloDatabase): CheckInDao = database.checkInDao()

    @Provides
    fun providePointsLedgerDao(database: EvoloDatabase): PointsLedgerDao = database.pointsLedgerDao()

    @Provides
    fun provideRewardDao(database: EvoloDatabase): RewardDao = database.rewardDao()

    @Provides
    fun provideRedemptionDao(database: EvoloDatabase): RedemptionDao = database.redemptionDao()

    @Provides
    fun provideReviewDao(database: EvoloDatabase): ReviewDao = database.reviewDao()
}
