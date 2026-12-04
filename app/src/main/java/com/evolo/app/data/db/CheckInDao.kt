package com.evolo.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CheckInDao {
    @Query("SELECT * FROM check_ins WHERE epochDay = :epochDay ORDER BY createdAt, id")
    fun observeForDay(epochDay: Long): Flow<List<CheckInEntity>>

    @Query("SELECT * FROM check_ins WHERE epochDay = :epochDay ORDER BY createdAt, id")
    suspend fun getForDay(epochDay: Long): List<CheckInEntity>

    @Query("SELECT * FROM check_ins WHERE taskId = :taskId AND epochDay = :epochDay LIMIT 1")
    suspend fun getForTaskAndDay(taskId: Long, epochDay: Long): CheckInEntity?

    @Query("SELECT * FROM check_ins WHERE epochDay BETWEEN :fromEpochDay AND :toEpochDay")
    suspend fun getBetweenDays(fromEpochDay: Long, toEpochDay: Long): List<CheckInEntity>

    @Query("SELECT COUNT(*) FROM check_ins WHERE status = 'LEAVE' AND epochDay BETWEEN :fromEpochDay AND :toEpochDay")
    suspend fun countLeaves(fromEpochDay: Long, toEpochDay: Long): Int

    @Insert
    suspend fun insert(checkIn: CheckInEntity): Long

    @Update
    suspend fun update(checkIn: CheckInEntity)

    @Delete
    suspend fun delete(checkIn: CheckInEntity)
}
