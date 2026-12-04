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

    @Insert
    suspend fun insert(redemption: RedemptionEntity): Long
}
