package com.evolo.app.data.repo

import androidx.room.withTransaction
import com.evolo.app.data.db.EvoloDatabase
import com.evolo.app.data.db.LedgerReason
import com.evolo.app.data.db.PointsLedgerDao
import com.evolo.app.data.db.PointsLedgerEntity
import com.evolo.app.data.db.RedemptionDao
import com.evolo.app.data.db.RedemptionHistoryEntry
import com.evolo.app.data.db.RedemptionEntity
import com.evolo.app.data.db.RewardDao
import com.evolo.app.data.db.RewardEntity
import com.evolo.app.data.settings.SettingsStore
import com.evolo.app.domain.DayClock
import com.evolo.app.domain.PointsRules
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

class InsufficientPointsException : IllegalStateException("积分不足，暂时无法兑换")

data class RewardInput(
    val id: Long? = null,
    val name: String,
    val cost: Int,
    val note: String? = null,
)

@Singleton
class RewardRepository @Inject constructor(
    private val database: EvoloDatabase,
    private val rewardDao: RewardDao,
    private val redemptionDao: RedemptionDao,
    private val pointsLedgerDao: PointsLedgerDao,
    private val settingsStore: SettingsStore,
) {
    fun observeActive(): Flow<List<RewardEntity>> = rewardDao.observeActive()

    fun observeHistory(): Flow<List<RedemptionHistoryEntry>> = redemptionDao.observeHistory()

    suspend fun save(input: RewardInput): Long {
        val name = input.name.trim()
        require(name.isNotEmpty()) { "奖励名称不能为空" }
        require(input.cost > 0) { "兑换积分须大于 0" }
        val current = input.id?.let { rewardDao.getById(it) }
        if (input.id != null) require(current != null) { "奖励不存在" }
        val entity = RewardEntity(
            id = current?.id ?: 0,
            name = name,
            cost = input.cost,
            note = input.note?.trim()?.takeIf(String::isNotEmpty),
            active = true,
            createdAt = current?.createdAt ?: System.currentTimeMillis(),
        )
        return if (current == null) {
            rewardDao.insert(entity)
        } else {
            rewardDao.update(entity)
            entity.id
        }
    }

    suspend fun deactivate(rewardId: Long) {
        val reward = rewardDao.getById(rewardId) ?: return
        if (reward.active) rewardDao.update(reward.copy(active = false))
    }

    suspend fun restore(rewardId: Long) = restore(rewardId, rewardDao)

    suspend fun redeem(rewardId: Long) {
        val now = Instant.now()
        val settings = settingsStore.get()
        val epochDay = DayClock.todayEpochDay(now, ZoneId.systemDefault(), settings.dayStartHour)
        database.withTransaction {
            val reward = requireNotNull(rewardDao.getById(rewardId)) { "奖励不存在" }
            require(reward.active) { "该奖励已停用" }
            val balance = pointsLedgerDao.getBalance()
            if (!PointsRules.canRedeem(balance, reward.cost)) throw InsufficientPointsException()

            val redemptionId = redemptionDao.insert(
                RedemptionEntity(
                    rewardId = reward.id,
                    cost = reward.cost,
                    redeemedAt = now.toEpochMilli(),
                ),
            )
            pointsLedgerDao.insert(
                PointsLedgerEntity(
                    delta = PointsRules.redemptionDelta(reward.cost),
                    reason = LedgerReason.REDEEM,
                    refId = redemptionId,
                    epochDay = epochDay,
                    createdAt = now.toEpochMilli(),
                ),
            )
        }
    }

    companion object {
        internal suspend fun restore(rewardId: Long, rewardDao: RewardDao) {
            val reward = rewardDao.getById(rewardId) ?: return
            if (!reward.active) rewardDao.update(restoredReward(reward))
        }

        internal fun restoredReward(reward: RewardEntity): RewardEntity = reward.copy(active = true)
    }
}
