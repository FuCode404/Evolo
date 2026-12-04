package com.evolo.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class RedemptionHistoryEntry(
    @androidx.room.Embedded val redemption: RedemptionEntity,
    val rewardName: String?,
)

@Dao
interface RedemptionDao {
    @Query(
        """
        SELECT redemptions.*, rewards.name AS rewardName
        FROM redemptions
        LEFT JOIN rewards ON rewards.id = redemptions.rewardId
        ORDER BY redeemedAt DESC, redemptions.id DESC
        """,
    )
    fun observeHistory(): Flow<List<RedemptionHistoryEntry>>

    @Query("SELECT * FROM redemptions ORDER BY redeemedAt, id")
    suspend fun getAll(): List<RedemptionEntity>

    @Query("DELETE FROM redemptions")
    suspend fun deleteAll()

    @Insert
    suspend fun insert(redemption: RedemptionEntity): Long

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun insertAll(redemptions: List<RedemptionEntity>)
}
