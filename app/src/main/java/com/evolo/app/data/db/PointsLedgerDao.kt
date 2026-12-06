package com.evolo.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PointsLedgerDao {
    @Query("SELECT COALESCE(SUM(delta), 0) FROM points_ledger")
    fun observeBalance(): Flow<Int>

    @Query("SELECT COALESCE(SUM(delta), 0) FROM points_ledger")
    suspend fun getBalance(): Int

    @Query("SELECT * FROM points_ledger WHERE reason = :reason AND epochDay = :epochDay LIMIT 1")
    suspend fun getForReasonAndDay(reason: LedgerReason, epochDay: Long): PointsLedgerEntity?

    @Query("SELECT * FROM points_ledger WHERE reason = :reason AND refId = :refId LIMIT 1")
    suspend fun getForReasonAndReference(reason: LedgerReason, refId: Long): PointsLedgerEntity?

    @Query("SELECT * FROM points_ledger WHERE epochDay = :epochDay ORDER BY createdAt, id")
    suspend fun getForDay(epochDay: Long): List<PointsLedgerEntity>

    @Query("SELECT * FROM points_ledger WHERE epochDay = :epochDay ORDER BY createdAt, id")
    fun observeForDay(epochDay: Long): Flow<List<PointsLedgerEntity>>

    @Query("SELECT * FROM points_ledger ORDER BY createdAt, id")
    suspend fun getAll(): List<PointsLedgerEntity>

    @Query("SELECT * FROM points_ledger WHERE epochDay BETWEEN :fromEpochDay AND :toEpochDay ORDER BY epochDay, createdAt, id")
    suspend fun getBetweenDays(fromEpochDay: Long, toEpochDay: Long): List<PointsLedgerEntity>

    @Query("DELETE FROM points_ledger")
    suspend fun deleteAll()

    @Query("SELECT * FROM points_ledger ORDER BY createdAt DESC, id DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<PointsLedgerEntity>>

    @Insert
    suspend fun insert(entry: PointsLedgerEntity): Long

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<PointsLedgerEntity>)
}
