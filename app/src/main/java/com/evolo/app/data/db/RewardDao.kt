package com.evolo.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RewardDao {
    @Query("SELECT * FROM rewards WHERE active = 1 ORDER BY cost, createdAt, id")
    fun observeActive(): Flow<List<RewardEntity>>

    @Query("SELECT * FROM rewards WHERE id = :rewardId LIMIT 1")
    suspend fun getById(rewardId: Long): RewardEntity?

    @Query("SELECT * FROM rewards ORDER BY createdAt, id")
    suspend fun getAll(): List<RewardEntity>

    @Query("DELETE FROM rewards")
    suspend fun deleteAll()

    @Insert
    suspend fun insert(reward: RewardEntity): Long

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun insertAll(rewards: List<RewardEntity>)

    @Update
    suspend fun update(reward: RewardEntity)
}
